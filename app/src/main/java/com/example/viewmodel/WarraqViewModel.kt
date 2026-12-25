package com.example.viewmodel

import android.app.Application
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.text.TextRange
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.WarraqApp
import com.example.core.docx.DocBlock
import com.example.core.docx.DocumentComment
import com.example.core.docx.DocumentPaginator
import com.example.core.docx.DocumentSegment
import com.example.core.docx.DocumentTemplate
import com.example.core.docx.DocxDocumentModel
import com.example.core.docx.DocxExporter
import com.example.core.docx.ListType
import com.example.core.docx.OutlineEntry
import com.example.core.docx.PageSetup
import com.example.core.docx.PaginatedPage
import com.example.core.docx.ParagraphAlignment
import com.example.core.docx.ParagraphStyle
import com.example.core.docx.TableCell
import com.example.core.docx.TableRow
import com.example.core.docx.TextRun
import com.example.core.docx.UnifiedDocumentEngine
import com.example.core.docx.textOnly
import com.example.core.docx.textRunsOnly
import com.example.core.font.ResolvedFont
import com.example.core.pdf.PdfExporter
import com.example.data.DocumentEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.UUID

sealed interface AppScreen {
    data object Library : AppScreen
    data object Fonts : AppScreen
    data class Editor(val docId: String) : AppScreen
}

enum class TextCaseMode {
    UPPER,
    LOWER,
    TITLE,
}

data class ActiveCellRef(
    val tableId: String,
    val rowIndex: Int,
    val colIndex: Int,
)

data class ExportResult(
    val file: File,
    val mimeType: String,
    val displayName: String,
    val isPdf: Boolean,
)

/**
 * Heavy derived snapshots (segments, paginated pages, outline, stats, search hits) are cached directly
 * inside [EditorUiState] and computed asynchronously for large documents so typing and scrolling in
 * LazyColumn remain silky smooth at 60/120 fps.
 */
data class EditorUiState(
    val docId: String = "",
    val document: DocxDocumentModel? = null,
    val segments: List<DocumentSegment> = emptyList(),
    val pages: List<PaginatedPage> = emptyList(),
    val outlineEntries: List<OutlineEntry> = emptyList(),
    val wordCount: Int = 0,
    val characterCount: Int = 0,
    val paragraphCount: Int = 0,
    val usedFonts: Set<String> = emptySet(),
    val activeFlowKey: String? = null,
    val activeSelection: TextRange = TextRange.Zero,
    val selectionSyncToken: Long = 0L,
    val activeCell: ActiveCellRef? = null,
    val selectedTableId: String? = null,
    val isEditMode: Boolean = true,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val isSaving: Boolean = false,
    val hasUnsavedChanges: Boolean = false,
    val lastSavedTimestamp: Long = 0L,
    val pageViewMode: Boolean = true, // TRUE = Google Docs Paginated Print Layout; FALSE = Mobile Flow
    val zoomScale: Float = 1.0f,
    val copiedStyle: TextRun? = null, // Format Painter clipboard
    val showFindReplace: Boolean = false,
    val findQuery: String = "",
    val replaceQuery: String = "",
    val findMatchCase: Boolean = false,
    val findMatches: List<UnifiedDocumentEngine.FindMatchRef> = emptyList(),
    val activeFindMatchIndex: Int = 0,
    val pendingScrollItemIndex: Int? = null,
    val isExporting: Boolean = false,
    val pdfPreviewBytes: ByteArray? = null,
) {
    val findMatchCount: Int get() = findMatches.size
    val totalPages: Int get() = pages.size.coerceAtLeast(1)
}

class WarraqViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as WarraqApp
    val fontManager = app.fontManager
    private val documentRepo = app.documentRepository

    val allFonts: StateFlow<List<ResolvedFont>> = fontManager.allFontsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), fontManager.builtInFonts)

    val allDocuments: StateFlow<List<DocumentEntity>> = documentRepo.allDocuments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _currentScreen = MutableStateFlow<AppScreen>(AppScreen.Library)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private val _librarySearch = MutableStateFlow("")
    val librarySearch: StateFlow<String> = _librarySearch.asStateFlow()

    private val _fontSearch = MutableStateFlow("")
    val fontSearch: StateFlow<String> = _fontSearch.asStateFlow()

    private val _fontSampleText = MutableStateFlow("إنّ الخطَّ الجميلَ يزيدُ الحقَّ وضوحاً — The quick brown fox 123")
    val fontSampleText: StateFlow<String> = _fontSampleText.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _errorDialogMessage = MutableStateFlow<String?>(null)
    val errorDialogMessage: StateFlow<String?> = _errorDialogMessage.asStateFlow()

    private val _editorState = MutableStateFlow(EditorUiState())
    val editorState: StateFlow<EditorUiState> = _editorState.asStateFlow()

    private val undoStack = ArrayDeque<DocxDocumentModel>()
    private val redoStack = ArrayDeque<DocxDocumentModel>()
    private val maxHistory = 30
    private var lastTypingUndoTime = 0L
    private var recomputeJob: Job? = null
    private var recomputeGeneration = 0L
    private var autoSaveJob: Job? = null

    init {
        viewModelScope.launch {
            documentRepo.seedSampleDocumentOnce()
        }
    }

    fun navigateTo(screen: AppScreen) {
        if (_currentScreen.value is AppScreen.Editor && screen !is AppScreen.Editor) {
            saveCurrentDocumentQuietly()
        }
        _currentScreen.value = screen
    }

    fun setLibrarySearch(query: String) {
        _librarySearch.value = query
    }

    fun setFontSearch(query: String) {
        _fontSearch.value = query
    }

    fun setFontSampleText(text: String) {
        _fontSampleText.value = text
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun clearErrorDialog() {
        _errorDialogMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun consumeScrollRequest() {
        _editorState.update { it.copy(pendingScrollItemIndex = null) }
    }

    // ---- Font Studio ----

    fun importFont(uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = fontManager.importFontFromUri(uri)
            _isBusy.value = false
            result.onSuccess { font ->
                val formatNote = if (font.originalFormat.name.startsWith("WOFF")) {
                    " (تم تحويل ${font.originalFormat.label} تلقائياً)"
                } else ""
                _snackbarMessage.value = "تم إضافة الخط: ${font.displayName}$formatNote"
            }.onFailure { err ->
                _errorDialogMessage.value = err.message ?: "فشل استيراد ملف الخط."
            }
        }
    }

    fun deleteFont(font: ResolvedFont) {
        viewModelScope.launch {
            fontManager.deleteCustomFont(font)
            _snackbarMessage.value = "تم حذف الخط: ${font.displayName}"
        }
    }

    // ---- Library ----

    fun createNewDocument(template: DocumentTemplate) {
        viewModelScope.launch {
            _isBusy.value = true
            val preferredFont = allFonts.value.firstOrNull { !it.isBuiltIn }?.familyName ?: "Cairo"
            val (entity, model) = documentRepo.createFromTemplate(template, preferredFont)
            openEditorWithModel(entity.id, model, startInEditMode = true)
            _isBusy.value = false
        }
    }

    fun importDocx(uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = documentRepo.importDocxFromUri(uri)
            result.onSuccess { (entity, model) ->
                openEditorWithModel(entity.id, model, startInEditMode = false)
                _isBusy.value = false
                _snackbarMessage.value = "تم فتح المستند: ${entity.title}"
            }.onFailure { err ->
                _isBusy.value = false
                _errorDialogMessage.value = err.message
                    ?: "تعذّر قراءة ملف DOCX المحدد. تأكد أنه ملف DOCX غير محمي بكلمة مرور وغير تالف."
            }
        }
    }

    fun openDocument(entity: DocumentEntity) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = documentRepo.openDocument(entity)
            result.onSuccess { model ->
                openEditorWithModel(entity.id, model, startInEditMode = false)
                _isBusy.value = false
            }.onFailure { err ->
                _isBusy.value = false
                _errorDialogMessage.value = err.message ?: "تعذّر فتح المستند."
            }
        }
    }

    fun deleteDocument(entity: DocumentEntity) {
        viewModelScope.launch {
            documentRepo.deleteDocument(entity)
            _snackbarMessage.value = "تم حذف المستند"
        }
    }

    fun duplicateDocument(entity: DocumentEntity) {
        viewModelScope.launch {
            documentRepo.duplicateDocument(entity).onSuccess {
                _snackbarMessage.value = "تم إنشاء نسخة من المستند"
            }.onFailure {
                _snackbarMessage.value = it.message ?: "تعذّر نسخ المستند."
            }
        }
    }

    private suspend fun openEditorWithModel(
        docId: String,
        model: DocxDocumentModel,
        startInEditMode: Boolean,
    ) {
        undoStack.clear()
        redoStack.clear()
        lastTypingUndoTime = 0L

        // Compute derived segments, pagination, outline, and stats off the main thread!
        val derived = withContext(Dispatchers.Default) {
            runCatching { computeDerivedState(model, findQuery = "", matchCase = false) }
                .getOrElse {
                    val safeSegs = runCatching { UnifiedDocumentEngine.segmentize(model.blocks) }.getOrDefault(emptyList())
                    DerivedDocSnapshot(
                        segments = safeSegs,
                        pages = emptyList(),
                        outline = emptyList(),
                        wordCount = 0,
                        charCount = 0,
                        paraCount = model.blocks.size,
                        usedFonts = setOf(model.lastKnownDefaultFont),
                        findMatches = emptyList(),
                    )
                }
        }
        val firstFlow = derived.segments.filterIsInstance<DocumentSegment.TextFlow>().firstOrNull()

        _editorState.value = EditorUiState(
            docId = docId,
            document = model,
            segments = derived.segments,
            pages = derived.pages,
            outlineEntries = derived.outline,
            wordCount = derived.wordCount,
            characterCount = derived.charCount,
            paragraphCount = derived.paraCount,
            usedFonts = derived.usedFonts,
            activeFlowKey = firstFlow?.key,
            activeSelection = TextRange.Zero,
            activeCell = null,
            selectedTableId = null,
            isEditMode = startInEditMode,
            canUndo = false,
            canRedo = false,
            hasUnsavedChanges = false,
            lastSavedTimestamp = System.currentTimeMillis(),
            zoomScale = 1.0f,
            copiedStyle = null,
        )
        _currentScreen.value = AppScreen.Editor(docId)
    }

    private data class DerivedDocSnapshot(
        val segments: List<DocumentSegment>,
        val pages: List<PaginatedPage>,
        val outline: List<OutlineEntry>,
        val wordCount: Int,
        val charCount: Int,
        val paraCount: Int,
        val usedFonts: Set<String>,
        val findMatches: List<UnifiedDocumentEngine.FindMatchRef>,
    )

    private fun computeDerivedState(
        doc: DocxDocumentModel,
        findQuery: String,
        matchCase: Boolean,
    ): DerivedDocSnapshot {
        val segs = UnifiedDocumentEngine.segmentize(doc.blocks)
        val pages = DocumentPaginator.paginate(doc)
        val outline = UnifiedDocumentEngine.extractOutline(doc.blocks)
        val matches = UnifiedDocumentEngine.findAllMatches(doc.blocks, findQuery, matchCase)
        return DerivedDocSnapshot(
            segments = segs,
            pages = pages,
            outline = outline,
            wordCount = doc.wordCount,
            charCount = doc.characterCount,
            paraCount = doc.paragraphCount,
            usedFonts = doc.usedFonts,
            findMatches = matches,
        )
    }

    private fun computeDerivedStateSafe(
        doc: DocxDocumentModel,
        findQuery: String,
        matchCase: Boolean,
    ): DerivedDocSnapshot = runCatching {
        computeDerivedState(doc, findQuery, matchCase)
    }.getOrElse {
        val safeSegs = runCatching { UnifiedDocumentEngine.segmentize(doc.blocks) }.getOrDefault(emptyList())
        DerivedDocSnapshot(
            segments = safeSegs,
            pages = emptyList(),
            outline = emptyList(),
            wordCount = 0,
            charCount = 0,
            paraCount = doc.blocks.size,
            usedFonts = setOf(doc.lastKnownDefaultFont),
            findMatches = emptyList(),
        )
    }

    private fun resolveSafeActiveFlowAndSelection(
        curFlowKey: String?,
        curSelection: TextRange,
        pageViewMode: Boolean,
        segments: List<DocumentSegment>,
        pages: List<PaginatedPage>,
    ): Pair<String?, TextRange> {
        val allFlows = if (pageViewMode && pages.isNotEmpty()) {
            pages.flatMap { it.segments }.filterIsInstance<DocumentSegment.TextFlow>()
        } else {
            segments.filterIsInstance<DocumentSegment.TextFlow>()
        }
        val matched = allFlows.firstOrNull { it.key == curFlowKey }
            ?: segments.filterIsInstance<DocumentSegment.TextFlow>().firstOrNull { it.key == curFlowKey }
            ?: allFlows.firstOrNull()
        if (matched == null) return null to TextRange.Zero
        val maxLen = matched.combinedText.length
        val safeSel = TextRange(
            curSelection.start.coerceIn(0, maxLen),
            curSelection.end.coerceIn(0, maxLen),
        )
        return matched.key to safeSel
    }

    private fun scheduleDerivedRecompute(
        doc: DocxDocumentModel,
        forceSync: Boolean = false,
        delayMs: Long = 160L,
        bumpSelectionSync: Boolean = false,
    ) {
        val st = _editorState.value
        val q = st.findQuery
        val mc = st.findMatchCase
        val myGen = ++recomputeGeneration
        recomputeJob?.cancel()

        if (forceSync) {
            val d = computeDerivedStateSafe(doc, q, mc)
            _editorState.update { cur ->
                if (cur.document !== doc) cur
                else {
                    val (safeKey, safeSel) = resolveSafeActiveFlowAndSelection(
                        curFlowKey = cur.activeFlowKey,
                        curSelection = cur.activeSelection,
                        pageViewMode = cur.pageViewMode,
                        segments = d.segments,
                        pages = d.pages,
                    )
                    cur.copy(
                        segments = d.segments,
                        pages = d.pages,
                        outlineEntries = d.outline,
                        wordCount = d.wordCount,
                        characterCount = d.charCount,
                        paragraphCount = d.paraCount,
                        usedFonts = d.usedFonts,
                        findMatches = d.findMatches,
                        activeFindMatchIndex = cur.activeFindMatchIndex.coerceIn(0, (d.findMatches.size - 1).coerceAtLeast(0)),
                        activeFlowKey = safeKey,
                        activeSelection = safeSel,
                        selectionSyncToken = if (bumpSelectionSync) cur.selectionSyncToken + 1 else cur.selectionSyncToken,
                    )
                }
            }
            return
        }

        // Defer full pagination/outline/wordcount/search to Default dispatcher so typing stays 60/120fps
        recomputeJob = viewModelScope.launch(Dispatchers.Default) {
            delay(delayMs)
            if (myGen != recomputeGeneration) return@launch
            val d = computeDerivedStateSafe(doc, q, mc)
            _editorState.update { cur ->
                if (myGen != recomputeGeneration || cur.document !== doc) cur
                else {
                    val (safeKey, safeSel) = resolveSafeActiveFlowAndSelection(
                        curFlowKey = cur.activeFlowKey,
                        curSelection = cur.activeSelection,
                        pageViewMode = cur.pageViewMode,
                        segments = d.segments,
                        pages = d.pages,
                    )
                    cur.copy(
                        segments = d.segments,
                        pages = d.pages,
                        outlineEntries = d.outline,
                        wordCount = d.wordCount,
                        characterCount = d.charCount,
                        paragraphCount = d.paraCount,
                        usedFonts = d.usedFonts,
                        findMatches = d.findMatches,
                        activeFindMatchIndex = cur.activeFindMatchIndex.coerceIn(0, (d.findMatches.size - 1).coerceAtLeast(0)),
                        activeFlowKey = safeKey,
                        activeSelection = safeSel,
                    )
                }
            }
        }
    }

    private fun scheduleAutoSave() {
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(3200)
            saveCurrentDocumentQuietly()
        }
    }

    // ---- Editor Mode & History ----

    fun setEditMode(enabled: Boolean) {
        _editorState.update { it.copy(isEditMode = enabled) }
    }

    fun setZoomScale(scale: Float) {
        _editorState.update { it.copy(zoomScale = scale.coerceIn(0.75f, 1.5f)) }
    }

    private fun pushUndo(snapshot: DocxDocumentModel) {
        undoStack.addLast(snapshot)
        if (undoStack.size > maxHistory) undoStack.removeFirst()
        redoStack.clear()
    }

    private fun mutateDocument(
        recordUndo: Boolean = true,
        forceSyncDerived: Boolean = false,
        bumpSelectionSync: Boolean = false,
        transform: (DocxDocumentModel) -> DocxDocumentModel,
    ) {
        val current = _editorState.value.document ?: return
        val updated = runCatching { transform(current) }.getOrNull() ?: return
        if (updated === current) return
        if (recordUndo) {
            lastTypingUndoTime = 0L
            pushUndo(current)
        }
        val myGen = ++recomputeGeneration
        recomputeJob?.cancel()
        if (forceSyncDerived) {
            val st = _editorState.value
            val d = computeDerivedStateSafe(updated, st.findQuery, st.findMatchCase)
            _editorState.update { cur ->
                val (safeKey, safeSel) = resolveSafeActiveFlowAndSelection(
                    curFlowKey = cur.activeFlowKey,
                    curSelection = cur.activeSelection,
                    pageViewMode = cur.pageViewMode,
                    segments = d.segments,
                    pages = d.pages,
                )
                cur.copy(
                    document = updated,
                    segments = d.segments,
                    pages = d.pages,
                    outlineEntries = d.outline,
                    wordCount = d.wordCount,
                    characterCount = d.charCount,
                    paragraphCount = d.paraCount,
                    usedFonts = d.usedFonts,
                    findMatches = d.findMatches,
                    activeFindMatchIndex = cur.activeFindMatchIndex.coerceIn(0, (d.findMatches.size - 1).coerceAtLeast(0)),
                    activeFlowKey = safeKey,
                    activeSelection = safeSel,
                    selectionSyncToken = if (bumpSelectionSync) cur.selectionSyncToken + 1 else cur.selectionSyncToken,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty(),
                    hasUnsavedChanges = true,
                    pdfPreviewBytes = null,
                )
            }
        } else {
            _editorState.update {
                it.copy(
                    document = updated,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty(),
                    hasUnsavedChanges = true,
                    pdfPreviewBytes = null,
                )
            }
            if (myGen == recomputeGeneration) {
                scheduleDerivedRecompute(updated, forceSync = false, bumpSelectionSync = bumpSelectionSync)
            }
        }
        scheduleAutoSave()
    }

    fun undo() {
        val prev = undoStack.removeLastOrNull() ?: return
        val current = _editorState.value.document
        if (current != null) redoStack.addLast(current)
        lastTypingUndoTime = 0L
        recomputeGeneration++
        recomputeJob?.cancel()
        val st = _editorState.value
        val d = computeDerivedStateSafe(prev, st.findQuery, st.findMatchCase)
        _editorState.update { cur ->
            val (safeKey, safeSel) = resolveSafeActiveFlowAndSelection(
                curFlowKey = cur.activeFlowKey,
                curSelection = cur.activeSelection,
                pageViewMode = cur.pageViewMode,
                segments = d.segments,
                pages = d.pages,
            )
            cur.copy(
                document = prev,
                segments = d.segments,
                pages = d.pages,
                outlineEntries = d.outline,
                wordCount = d.wordCount,
                characterCount = d.charCount,
                paragraphCount = d.paraCount,
                usedFonts = d.usedFonts,
                findMatches = d.findMatches,
                activeFindMatchIndex = cur.activeFindMatchIndex.coerceIn(0, (d.findMatches.size - 1).coerceAtLeast(0)),
                activeFlowKey = safeKey,
                activeSelection = safeSel,
                selectionSyncToken = cur.selectionSyncToken + 1,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                hasUnsavedChanges = true,
                pdfPreviewBytes = null,
            )
        }
        scheduleAutoSave()
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        val current = _editorState.value.document
        if (current != null) undoStack.addLast(current)
        lastTypingUndoTime = 0L
        recomputeGeneration++
        recomputeJob?.cancel()
        val st = _editorState.value
        val d = computeDerivedStateSafe(next, st.findQuery, st.findMatchCase)
        _editorState.update { cur ->
            val (safeKey, safeSel) = resolveSafeActiveFlowAndSelection(
                curFlowKey = cur.activeFlowKey,
                curSelection = cur.activeSelection,
                pageViewMode = cur.pageViewMode,
                segments = d.segments,
                pages = d.pages,
            )
            cur.copy(
                document = next,
                segments = d.segments,
                pages = d.pages,
                outlineEntries = d.outline,
                wordCount = d.wordCount,
                characterCount = d.charCount,
                paragraphCount = d.paraCount,
                usedFonts = d.usedFonts,
                findMatches = d.findMatches,
                activeFindMatchIndex = cur.activeFindMatchIndex.coerceIn(0, (d.findMatches.size - 1).coerceAtLeast(0)),
                activeFlowKey = safeKey,
                activeSelection = safeSel,
                selectionSyncToken = cur.selectionSyncToken + 1,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                hasUnsavedChanges = true,
                pdfPreviewBytes = null,
            )
        }
        scheduleAutoSave()
    }

    fun saveCurrentDocument(embedFonts: Boolean = true) {
        val st = _editorState.value
        val doc = st.document ?: return
        autoSaveJob?.cancel()
        viewModelScope.launch {
            _editorState.update { it.copy(isSaving = true) }
            val result = documentRepo.saveDocument(st.docId, doc, embedFonts)
            result.onSuccess {
                _editorState.update {
                    it.copy(
                        isSaving = false,
                        hasUnsavedChanges = false,
                        lastSavedTimestamp = System.currentTimeMillis(),
                    )
                }
                _snackbarMessage.value = "تم حفظ المستند بنجاح"
            }.onFailure { err ->
                _editorState.update { it.copy(isSaving = false) }
                _errorDialogMessage.value = err.message ?: "تعذّر حفظ المستند."
            }
        }
    }

    private fun saveCurrentDocumentQuietly() {
        val st = _editorState.value
        val doc = st.document ?: return
        if (!st.hasUnsavedChanges) return
        viewModelScope.launch {
            documentRepo.saveDocument(st.docId, doc, embedFonts = true)
            _editorState.update {
                it.copy(hasUnsavedChanges = false, lastSavedTimestamp = System.currentTimeMillis())
            }
        }
    }

    fun renameDocument(newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isEmpty()) return
        mutateDocument(recordUndo = false) { it.copy(title = clean) }
        saveCurrentDocumentQuietly()
    }

    fun focusFlow(flowKey: String, selection: TextRange) {
        _editorState.update {
            it.copy(
                activeFlowKey = flowKey,
                activeSelection = selection,
                activeCell = null,
                selectedTableId = null,
            )
        }
    }

    fun selectTableCell(tableId: String, rowIndex: Int, colIndex: Int) {
        _editorState.update {
            it.copy(
                activeCell = ActiveCellRef(tableId, rowIndex, colIndex),
                selectedTableId = tableId,
                activeSelection = TextRange.Zero,
            )
        }
    }

    fun togglePageViewMode() {
        _editorState.update { it.copy(pageViewMode = !it.pageViewMode) }
    }

    // ---- Find & Replace with Next / Prev / Match Case ----

    fun toggleFindReplace() {
        _editorState.update {
            val next = !it.showFindReplace
            it.copy(showFindReplace = next)
        }
    }

    fun setFindQuery(q: String) {
        val st = _editorState.value
        val doc = st.document ?: run {
            _editorState.update { it.copy(findQuery = q, findMatches = emptyList(), activeFindMatchIndex = 0) }
            return
        }
        val matches = UnifiedDocumentEngine.findAllMatches(doc.blocks, q, st.findMatchCase)
        _editorState.update {
            it.copy(
                findQuery = q,
                findMatches = matches,
                activeFindMatchIndex = 0,
                pendingScrollItemIndex = scrollItemIndexForBlock(matches.firstOrNull()?.blockIndex, it),
            )
        }
    }

    fun setFindMatchCase(enabled: Boolean) {
        val st = _editorState.value
        val doc = st.document ?: return
        val matches = UnifiedDocumentEngine.findAllMatches(doc.blocks, st.findQuery, enabled)
        _editorState.update {
            it.copy(
                findMatchCase = enabled,
                findMatches = matches,
                activeFindMatchIndex = 0,
                pendingScrollItemIndex = scrollItemIndexForBlock(matches.firstOrNull()?.blockIndex, it),
            )
        }
    }

    fun nextFindMatch() {
        val st = _editorState.value
        if (st.findMatches.isEmpty()) return
        val nextIdx = (st.activeFindMatchIndex + 1) % st.findMatches.size
        val match = st.findMatches[nextIdx]
        _editorState.update {
            it.copy(
                activeFindMatchIndex = nextIdx,
                pendingScrollItemIndex = scrollItemIndexForBlock(match.blockIndex, it),
            )
        }
    }

    fun prevFindMatch() {
        val st = _editorState.value
        if (st.findMatches.isEmpty()) return
        val prevIdx = if (st.activeFindMatchIndex <= 0) st.findMatches.lastIndex else st.activeFindMatchIndex - 1
        val match = st.findMatches[prevIdx]
        _editorState.update {
            it.copy(
                activeFindMatchIndex = prevIdx,
                pendingScrollItemIndex = scrollItemIndexForBlock(match.blockIndex, it),
            )
        }
    }

    fun setReplaceQuery(q: String) {
        _editorState.update { it.copy(replaceQuery = q) }
    }

    fun replaceCurrentMatch() {
        val st = _editorState.value
        val match = st.findMatches.getOrNull(st.activeFindMatchIndex) ?: return
        val find = st.findQuery
        val repl = st.replaceQuery
        if (find.isEmpty()) return

        mutateDocument(forceSyncDerived = true) { doc ->
            val list = doc.blocks.toMutableList()
            val block = list.getOrNull(match.blockIndex) ?: return@mutateDocument doc
            when (block) {
                is DocBlock.Paragraph -> {
                    val replaced = replaceOneSliceInRuns(block.runs, match.startOffset, match.endOffset, repl)
                    list[match.blockIndex] = block.copy(runs = replaced)
                }
                is DocBlock.Table -> {
                    if (match.isTableCell) {
                        val updatedRows = block.rows.mapIndexed { rIdx, row ->
                            if (rIdx != match.rowIndex) row
                            else row.copy(
                                cells = row.cells.mapIndexed { cIdx, cell ->
                                    if (cIdx != match.colIndex) cell
                                    else {
                                        val p = cell.paragraphs.firstOrNull() ?: return@mapIndexed cell
                                        val newRuns = replaceOneSliceInRuns(p.runs, match.startOffset, match.endOffset, repl)
                                        cell.copy(paragraphs = listOf(p.copy(runs = newRuns)) + cell.paragraphs.drop(1))
                                    }
                                }
                            )
                        }
                        list[match.blockIndex] = block.copy(rows = updatedRows)
                    }
                }
                is DocBlock.PageBreak -> {}
            }
            doc.copy(blocks = list)
        }
    }

    private fun replaceOneSliceInRuns(
        runs: List<TextRun>,
        startOffset: Int,
        endOffset: Int,
        replacement: String,
    ): List<TextRun> {
        val out = mutableListOf<TextRun>()
        var cursor = 0
        var inserted = false
        for (run in runs) {
            if (run.embeddedImagePath != null || run.isPageBreak) {
                out.add(run)
                continue
            }
            val rStart = cursor
            val rEnd = cursor + run.text.length
            cursor = rEnd
            if (rEnd <= startOffset || rStart >= endOffset) {
                out.add(run)
            } else {
                val ls = (startOffset - rStart).coerceIn(0, run.text.length)
                val le = (endOffset - rStart).coerceIn(0, run.text.length)
                val prefix = run.text.substring(0, ls)
                val suffix = run.text.substring(le)
                val mid = if (!inserted) {
                    inserted = true
                    replacement
                } else ""
                val merged = prefix + mid + suffix
                if (merged.isNotEmpty() || runs.size == 1) {
                    out.add(run.copy(id = UUID.randomUUID().toString(), text = merged))
                }
            }
        }
        return out.ifEmpty { runs }
    }

    fun replaceAllMatches() {
        val find = _editorState.value.findQuery
        val repl = _editorState.value.replaceQuery
        val ignoreCase = !_editorState.value.findMatchCase
        if (find.isEmpty()) return
        var count = 0
        mutateDocument(forceSyncDerived = true) { doc ->
            val newBlocks = doc.blocks.map { block ->
                when (block) {
                    is DocBlock.Paragraph -> block.copy(
                        runs = block.runs.map { run ->
                            val replaced = run.text.replace(find, repl, ignoreCase = ignoreCase)
                            if (replaced != run.text) {
                                count += countHits(run.text, find, ignoreCase)
                                run.copy(text = replaced)
                            } else run
                        }
                    )
                    is DocBlock.Table -> block.copy(
                        rows = block.rows.map { row ->
                            row.copy(
                                cells = row.cells.map { cell ->
                                    cell.copy(
                                        paragraphs = cell.paragraphs.map { p ->
                                            p.copy(
                                                runs = p.runs.map { run ->
                                                    val replaced = run.text.replace(find, repl, ignoreCase = ignoreCase)
                                                    if (replaced != run.text) {
                                                        count += countHits(run.text, find, ignoreCase)
                                                        run.copy(text = replaced)
                                                    } else run
                                                }
                                            )
                                        }
                                    )
                                }
                            )
                        }
                    )
                    is DocBlock.PageBreak -> block
                }
            }
            doc.copy(blocks = newBlocks)
        }
        _snackbarMessage.value = if (count > 0) "تم استبدال $count موضعاً" else "لم يتم العثور على مطابقات"
    }

    private fun countHits(haystack: String, needle: String, ignoreCase: Boolean): Int {
        var idx = 0
        var c = 0
        while (true) {
            val found = haystack.indexOf(needle, idx, ignoreCase = ignoreCase)
            if (found < 0) break
            c++
            idx = found + needle.length
        }
        return c
    }

    private fun scrollItemIndexForBlock(blockIndex: Int?, st: EditorUiState): Int? {
        if (blockIndex == null) return null
        return if (st.pageViewMode) {
            st.pages.indexOfFirst { blockIndex in it.blockRange }.takeIf { it >= 0 }
        } else {
            st.segments.indexOfFirst { seg ->
                when (seg) {
                    is DocumentSegment.TextFlow -> blockIndex in seg.blockIndices
                    is DocumentSegment.InlineImage -> seg.blockIndex == blockIndex
                    is DocumentSegment.TableBlock -> seg.blockIndex == blockIndex
                    is DocumentSegment.PageBreakBlock -> seg.blockIndex == blockIndex
                }
            }.takeIf { it >= 0 }
        }
    }

    fun jumpToPage(pageNumber: Int) {
        val st = _editorState.value
        val targetIdx = (pageNumber - 1).coerceIn(0, (st.pages.size - 1).coerceAtLeast(0))
        if (!st.pageViewMode) {
            val firstBlock = st.pages.getOrNull(targetIdx)?.blockRange?.first
            _editorState.update {
                it.copy(
                    pageViewMode = true,
                    pendingScrollItemIndex = targetIdx.takeIf { _ -> firstBlock != null } ?: targetIdx,
                )
            }
        } else {
            _editorState.update { it.copy(pendingScrollItemIndex = targetIdx) }
        }
    }

    fun jumpToOutlineEntry(entry: OutlineEntry) {
        val st = _editorState.value
        val blockIdx = st.document?.blocks?.indexOfFirst { it.id == entry.blockId }
        val scrollIdx = scrollItemIndexForBlock(blockIdx, st)
        _editorState.update {
            it.copy(
                activeFlowKey = entry.segmentKey,
                activeSelection = TextRange(entry.charOffsetInSegment),
                selectionSyncToken = it.selectionSyncToken + 1,
                activeCell = null,
                pendingScrollItemIndex = scrollIdx,
            )
        }
    }

    // ---- Continuous Unified Flow Editing (Coalesced Undo for Zero Lag!) ----

    fun updateFlowText(
        flowKey: String,
        newText: String,
        newSelection: TextRange,
        bumpSelectionSync: Boolean = false,
    ) {
        val st = _editorState.value
        val doc = st.document ?: return
        val flow = findFlowByKey(st, flowKey) ?: return
        val (updatedDoc, patchedFlow) = runCatching {
            UnifiedDocumentEngine.applyFlowEditReturningFlow(doc, flow, newText)
        }.getOrElse { return }

        if (updatedDoc !== doc) {
            val now = System.currentTimeMillis()
            val hasNewlineChange = newText.count { it == '\n' } != flow.combinedText.count { it == '\n' }
            if (hasNewlineChange || now - lastTypingUndoTime > 650L) {
                pushUndo(doc)
                lastTypingUndoTime = now
            }
        }

        val deltaBlocks = updatedDoc.blocks.size - doc.blocks.size
        val editEndIdx = flow.blockIndices.lastOrNull() ?: Int.MAX_VALUE
        val safeSelection = TextRange(
            newSelection.start.coerceIn(0, newText.length),
            newSelection.end.coerceIn(0, newText.length),
        )

        if (patchedFlow != null) {
            // Patch segments & pages in-place atomically so subsequent keystrokes NEVER read stale flow/blockIndices!
            val newSegments = st.segments.map { seg ->
                patchOrShiftSegment(seg, patchedFlow, editEndIdx, deltaBlocks)
            }
            val newPages = st.pages.map { page ->
                val pSegs = page.segments.map { seg ->
                    patchOrShiftSegment(seg, patchedFlow, editEndIdx, deltaBlocks)
                }
                val newFirst = if (page.blockRange.first > editEndIdx) page.blockRange.first + deltaBlocks else page.blockRange.first
                val newLast = if (page.blockRange.last >= editEndIdx) (page.blockRange.last + deltaBlocks).coerceAtLeast(newFirst) else page.blockRange.last
                page.copy(
                    blockRange = newFirst.coerceAtLeast(0)..newLast.coerceAtLeast(0),
                    segments = pSegs,
                )
            }
            _editorState.update {
                it.copy(
                    document = updatedDoc,
                    segments = newSegments,
                    pages = newPages,
                    activeFlowKey = patchedFlow.key,
                    activeSelection = safeSelection,
                    selectionSyncToken = if (bumpSelectionSync) it.selectionSyncToken + 1 else it.selectionSyncToken,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty(),
                    hasUnsavedChanges = updatedDoc !== doc || it.hasUnsavedChanges,
                    pdfPreviewBytes = null,
                )
            }
            // Background pagination/stats refresh after typing pauses (never fights active IME!)
            scheduleDerivedRecompute(updatedDoc, forceSync = false, delayMs = 280L)
        } else {
            _editorState.update {
                it.copy(
                    document = updatedDoc,
                    activeFlowKey = flowKey,
                    activeSelection = safeSelection,
                    selectionSyncToken = if (bumpSelectionSync) it.selectionSyncToken + 1 else it.selectionSyncToken,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty(),
                    hasUnsavedChanges = updatedDoc !== doc || it.hasUnsavedChanges,
                    pdfPreviewBytes = null,
                )
            }
            scheduleDerivedRecompute(updatedDoc, forceSync = true, bumpSelectionSync = bumpSelectionSync)
        }
        scheduleAutoSave()
    }

    private fun patchOrShiftSegment(
        seg: DocumentSegment,
        patchedFlow: DocumentSegment.TextFlow,
        editEndIdx: Int,
        deltaBlocks: Int,
    ): DocumentSegment {
        if (seg is DocumentSegment.TextFlow && seg.key == patchedFlow.key) {
            return patchedFlow
        }
        if (deltaBlocks == 0) return seg
        return when (seg) {
            is DocumentSegment.TextFlow -> {
                if ((seg.blockIndices.firstOrNull() ?: -1) > editEndIdx) {
                    seg.copy(blockIndices = seg.blockIndices.map { (it + deltaBlocks).coerceAtLeast(0) })
                } else seg
            }
            is DocumentSegment.InlineImage -> {
                if (seg.blockIndex > editEndIdx) seg.copy(blockIndex = (seg.blockIndex + deltaBlocks).coerceAtLeast(0)) else seg
            }
            is DocumentSegment.TableBlock -> {
                if (seg.blockIndex > editEndIdx) seg.copy(blockIndex = (seg.blockIndex + deltaBlocks).coerceAtLeast(0)) else seg
            }
            is DocumentSegment.PageBreakBlock -> {
                if (seg.blockIndex > editEndIdx) seg.copy(blockIndex = (seg.blockIndex + deltaBlocks).coerceAtLeast(0)) else seg
            }
        }
    }

    private fun findFlowByKey(st: EditorUiState, key: String?): DocumentSegment.TextFlow? {
        if (key == null) return null
        if (st.pageViewMode) {
            st.pages.forEach { page ->
                page.segments.forEach { seg ->
                    if (seg is DocumentSegment.TextFlow && seg.key == key) return seg
                }
            }
        }
        return st.segments.filterIsInstance<DocumentSegment.TextFlow>().firstOrNull { it.key == key }
    }

    fun toggleChecklistItem(blockId: String) {
        mutateDocument(forceSyncDerived = true) { doc ->
            doc.copy(
                blocks = doc.blocks.map { block ->
                    if (block is DocBlock.Paragraph && block.id == blockId) {
                        block.copy(isChecked = !block.isChecked)
                    } else block
                }
            )
        }
    }

    fun updateTableCellText(tableId: String, rowIndex: Int, colIndex: Int, newText: String) {
        val current = _editorState.value.document ?: return
        val updated = current.copy(
            blocks = current.blocks.map { block ->
                if (block is DocBlock.Table && block.id == tableId) {
                    block.copy(
                        rows = block.rows.mapIndexed { rIdx, row ->
                            if (rIdx != rowIndex) row
                            else row.copy(
                                cells = row.cells.mapIndexed { cIdx, cell ->
                                    if (cIdx != colIndex) cell
                                    else {
                                        val firstP = cell.paragraphs.firstOrNull() ?: DocBlock.Paragraph()
                                        val baseRun = firstP.runs.firstOrNull() ?: TextRun(fontSizePt = 12f)
                                        cell.copy(
                                            paragraphs = listOf(firstP.copy(runs = listOf(baseRun.copy(text = newText))))
                                        )
                                    }
                                }
                            )
                        }
                    )
                } else block
            }
        )
        val now = System.currentTimeMillis()
        if (now - lastTypingUndoTime > 650L) {
            pushUndo(current)
            lastTypingUndoTime = now
        }
        _editorState.update {
            it.copy(
                document = updated,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                hasUnsavedChanges = true,
                pdfPreviewBytes = null,
            )
        }
        scheduleDerivedRecompute(updated, forceSync = false)
        scheduleAutoSave()
    }

    private fun resolveActiveFlow(st: EditorUiState = _editorState.value): DocumentSegment.TextFlow? {
        return findFlowByKey(st, st.activeFlowKey)
            ?: st.segments.filterIsInstance<DocumentSegment.TextFlow>().firstOrNull()
    }

    fun getSelectedParagraph(): DocBlock.Paragraph? {
        val st = _editorState.value
        val doc = st.document ?: return null
        st.activeCell?.let { cellRef ->
            val tbl = doc.blocks.firstOrNull { it.id == cellRef.tableId } as? DocBlock.Table
            return tbl?.rows?.getOrNull(cellRef.rowIndex)?.cells?.getOrNull(cellRef.colIndex)
                ?.paragraphs?.firstOrNull()
        }
        val flow = resolveActiveFlow(st) ?: return doc.blocks.filterIsInstance<DocBlock.Paragraph>().firstOrNull()
        val pIdx = flow.paragraphIndexAt(st.activeSelection.start)
        return flow.paragraphs.getOrNull(pIdx) ?: flow.paragraphs.firstOrNull()
    }

    fun getSelectedTextSnippet(): String {
        val st = _editorState.value
        val flow = resolveActiveFlow(st) ?: return getSelectedParagraph()?.textOnly()?.take(60).orEmpty()
        val min = st.activeSelection.min.coerceIn(0, flow.combinedText.length)
        val max = st.activeSelection.max.coerceIn(min, flow.combinedText.length)
        return if (max > min) flow.combinedText.substring(min, max).take(120)
        else getSelectedParagraph()?.textOnly()?.take(60).orEmpty()
    }

    private fun applyRunFormat(transform: (TextRun) -> TextRun) {
        val st = _editorState.value
        val activeCell = st.activeCell
        if (activeCell != null) {
            mutateDocument(forceSyncDerived = true) { doc ->
                doc.copy(
                    blocks = doc.blocks.map { block ->
                        if (block is DocBlock.Table && block.id == activeCell.tableId) {
                            block.copy(
                                rows = block.rows.mapIndexed { rIdx, row ->
                                    if (rIdx != activeCell.rowIndex) row
                                    else row.copy(
                                        cells = row.cells.mapIndexed { cIdx, cell ->
                                            if (cIdx != activeCell.colIndex) cell
                                            else cell.copy(
                                                paragraphs = cell.paragraphs.map { p ->
                                                    p.copy(runs = p.runs.map(transform))
                                                }
                                            )
                                        }
                                    )
                                }
                            )
                        } else block
                    }
                )
            }
            return
        }
        val flow = resolveActiveFlow(st) ?: return
        mutateDocument(forceSyncDerived = true) { doc ->
            UnifiedDocumentEngine.applyRunTransformInFlow(doc, flow, st.activeSelection, transform)
        }
    }

    private fun applyParagraphFormat(transform: (DocBlock.Paragraph) -> DocBlock.Paragraph) {
        val st = _editorState.value
        val activeCell = st.activeCell
        if (activeCell != null) {
            mutateDocument(forceSyncDerived = true) { doc ->
                doc.copy(
                    blocks = doc.blocks.map { block ->
                        if (block is DocBlock.Table && block.id == activeCell.tableId) {
                            block.copy(
                                rows = block.rows.mapIndexed { rIdx, row ->
                                    if (rIdx != activeCell.rowIndex) row
                                    else row.copy(
                                        cells = row.cells.mapIndexed { cIdx, cell ->
                                            if (cIdx != activeCell.colIndex) cell
                                            else cell.copy(paragraphs = cell.paragraphs.map(transform))
                                        }
                                    )
                                }
                            )
                        } else block
                    }
                )
            }
            return
        }
        val flow = resolveActiveFlow(st) ?: return
        mutateDocument(forceSyncDerived = true) { doc ->
            UnifiedDocumentEngine.applyParagraphTransformInFlow(doc, flow, st.activeSelection, transform)
        }
    }

    // ---- Formatting Controls ----

    fun setFontFamily(familyName: String) = applyRunFormat { it.copy(fontFamily = familyName) }

    fun applyFontToEntireDocument(familyName: String) {
        mutateDocument(forceSyncDerived = true) { doc ->
            val newBlocks = doc.blocks.map { block ->
                when (block) {
                    is DocBlock.Paragraph -> block.copy(runs = block.runs.map { it.copy(fontFamily = familyName) })
                    is DocBlock.Table -> block.copy(
                        rows = block.rows.map { r ->
                            r.copy(
                                cells = r.cells.map { c ->
                                    c.copy(
                                        paragraphs = c.paragraphs.map { p ->
                                            p.copy(runs = p.runs.map { it.copy(fontFamily = familyName) })
                                        }
                                    )
                                }
                            )
                        }
                    )
                    is DocBlock.PageBreak -> block
                }
            }
            doc.copy(blocks = newBlocks, lastKnownDefaultFont = familyName)
        }
        _snackbarMessage.value = "تم تطبيق الخط «$familyName» على المستند بالكامل"
    }

    fun adjustFontSize(deltaPt: Float) {
        val currentSize = getSelectedParagraph()?.dominantSizePt ?: 14f
        applyRunFormat { it.copy(fontSizePt = (currentSize + deltaPt).coerceIn(8f, 72f)) }
    }

    fun setFontSize(sizePt: Float) = applyRunFormat { it.copy(fontSizePt = sizePt.coerceIn(8f, 72f)) }

    fun toggleBold() {
        val newVal = !(getSelectedParagraph()?.runs?.firstOrNull()?.isBold ?: false)
        applyRunFormat { it.copy(isBold = newVal) }
    }

    fun toggleItalic() {
        val newVal = !(getSelectedParagraph()?.runs?.firstOrNull()?.isItalic ?: false)
        applyRunFormat { it.copy(isItalic = newVal) }
    }

    fun toggleUnderline() {
        val newVal = !(getSelectedParagraph()?.runs?.firstOrNull()?.isUnderline ?: false)
        applyRunFormat { it.copy(isUnderline = newVal) }
    }

    fun toggleStrikethrough() {
        val newVal = !(getSelectedParagraph()?.runs?.firstOrNull()?.isStrikethrough ?: false)
        applyRunFormat { it.copy(isStrikethrough = newVal) }
    }

    fun toggleSubscript() {
        val newVal = !(getSelectedParagraph()?.runs?.firstOrNull()?.isSubscript ?: false)
        applyRunFormat { it.copy(isSubscript = newVal, isSuperscript = false) }
    }

    fun toggleSuperscript() {
        val newVal = !(getSelectedParagraph()?.runs?.firstOrNull()?.isSuperscript ?: false)
        applyRunFormat { it.copy(isSuperscript = newVal, isSubscript = false) }
    }

    fun applyLinkToSelection(url: String?) {
        val clean = url?.trim()?.takeIf { it.isNotEmpty() }
            ?.let { if (it.contains("://") || it.startsWith("mailto:")) it else "https://$it" }
        applyRunFormat { it.copy(linkUrl = clean) }
        _snackbarMessage.value = if (clean != null) "تم إضافة الرابط" else "تمت إزالة الرابط"
    }

    fun transformTextCase(mode: TextCaseMode) {
        applyRunFormat { run ->
            val converted = when (mode) {
                TextCaseMode.UPPER -> run.text.uppercase(Locale.getDefault())
                TextCaseMode.LOWER -> run.text.lowercase(Locale.getDefault())
                TextCaseMode.TITLE -> run.text.split(" ").joinToString(" ") { w ->
                    w.lowercase(Locale.getDefault()).replaceFirstChar { c ->
                        if (c.isLowerCase()) c.titlecase(Locale.getDefault()) else c.toString()
                    }
                }
            }
            run.copy(text = converted)
        }
    }

    // ---- Format Painter (Copy Style) ----

    fun copyActiveStyle() {
        val run = getSelectedParagraph()?.textRunsOnly()?.firstOrNull() ?: return
        _editorState.update { it.copy(copiedStyle = run.copy(text = "")) }
        _snackbarMessage.value = "تم نسخ التنسيق — حدد نصاً ثم اضغط تطبيق التنسيق"
    }

    fun applyCopiedStyle() {
        val style = _editorState.value.copiedStyle ?: return
        applyRunFormat { r ->
            r.copy(
                fontFamily = style.fontFamily,
                fontSizePt = style.fontSizePt,
                isBold = style.isBold,
                isItalic = style.isItalic,
                isUnderline = style.isUnderline,
                isStrikethrough = style.isStrikethrough,
                isSubscript = style.isSubscript,
                isSuperscript = style.isSuperscript,
                textColorHex = style.textColorHex,
                highlightColorHex = style.highlightColorHex,
            )
        }
        _editorState.update { it.copy(copiedStyle = null) }
        _snackbarMessage.value = "تم تطبيق التنسيق المنسوخ"
    }

    fun clearCopiedStyle() {
        _editorState.update { it.copy(copiedStyle = null) }
    }

    fun clearFormatting() {
        applyRunFormat {
            it.copy(
                isBold = false,
                isItalic = false,
                isUnderline = false,
                isStrikethrough = false,
                isSubscript = false,
                isSuperscript = false,
                linkUrl = null,
                textColorHex = "1A2124",
                highlightColorHex = null,
                fontSizePt = 14f,
            )
        }
        _snackbarMessage.value = "تم مسح تنسيق النص المحدد"
    }

    fun setTextColor(hex: String) = applyRunFormat { it.copy(textColorHex = hex.removePrefix("#").uppercase()) }

    fun setHighlightColor(hex: String?) = applyRunFormat { it.copy(highlightColorHex = hex?.removePrefix("#")?.uppercase()) }

    fun setAlignment(alignment: ParagraphAlignment) = applyParagraphFormat { it.copy(alignment = alignment) }

    fun toggleDirection() {
        applyParagraphFormat { p ->
            val newRtl = !p.isRtl
            val newAlign = when {
                newRtl && p.alignment == ParagraphAlignment.LEFT -> ParagraphAlignment.RIGHT
                !newRtl && p.alignment == ParagraphAlignment.RIGHT -> ParagraphAlignment.LEFT
                else -> p.alignment
            }
            p.copy(isRtl = newRtl, alignment = newAlign)
        }
    }

    fun setListType(listType: ListType) {
        applyParagraphFormat { p ->
            val next = if (p.listType == listType) ListType.NONE else listType
            p.copy(listType = next, isChecked = if (next != ListType.CHECKLIST) false else p.isChecked)
        }
    }

    fun adjustIndent(deltaPt: Float) = applyParagraphFormat { p ->
        p.copy(indentStartPt = (p.indentStartPt + deltaPt).coerceIn(0f, 120f))
    }

    fun setParagraphStyle(style: ParagraphStyle) {
        applyParagraphFormat { p ->
            val accent = style == ParagraphStyle.QUOTE
            val shade = if (style == ParagraphStyle.QUOTE) "F8F4EC" else null
            val bottomBdr = style == ParagraphStyle.SUBTITLE
            p.copy(
                style = style,
                shadingHex = shade,
                hasStartAccentBorder = accent,
                hasBottomBorder = bottomBdr,
                runs = p.runs.map { run ->
                    run.copy(
                        fontSizePt = style.defaultSizePt,
                        isBold = style.defaultBold,
                        isItalic = style == ParagraphStyle.QUOTE,
                        textColorHex = when (style) {
                            ParagraphStyle.TITLE, ParagraphStyle.HEADING_1, ParagraphStyle.HEADING_2 -> "1B4D5C"
                            ParagraphStyle.SUBTITLE -> "536066"
                            ParagraphStyle.QUOTE -> "7A2E2E"
                            else -> "1A2124"
                        },
                    )
                },
            )
        }
    }

    fun setLineSpacing(multiplier: Float) = applyParagraphFormat {
        it.copy(lineSpacingMultiplier = multiplier.coerceIn(1.0f, 2.5f))
    }

    fun setSpaceBefore(pt: Float) = applyParagraphFormat { it.copy(spaceBeforePt = pt.coerceIn(0f, 36f)) }

    fun setSpaceAfter(pt: Float) = applyParagraphFormat { it.copy(spaceAfterPt = pt.coerceIn(0f, 36f)) }

    fun toggleParagraphShading() = applyParagraphFormat { p ->
        p.copy(
            shadingHex = if (p.shadingHex == null) "F2EFE8" else null,
            hasStartAccentBorder = p.shadingHex == null,
        )
    }

    fun toggleParagraphBottomBorder() = applyParagraphFormat { p -> p.copy(hasBottomBorder = !p.hasBottomBorder) }

    // ---- Comments ----

    fun addComment(commentText: String) {
        val clean = commentText.trim()
        if (clean.isEmpty()) return
        val quote = getSelectedTextSnippet()
        mutateDocument(recordUndo = false, forceSyncDerived = true) { doc ->
            doc.copy(
                comments = listOf(DocumentComment(quoteSnippet = quote, text = clean)) + doc.comments
            )
        }
        _snackbarMessage.value = "تم إضافة التعليق"
    }

    fun toggleResolveComment(commentId: String) {
        mutateDocument(recordUndo = false, forceSyncDerived = true) { doc ->
            doc.copy(
                comments = doc.comments.map {
                    if (it.id == commentId) it.copy(isResolved = !it.isResolved) else it
                }
            )
        }
    }

    fun deleteComment(commentId: String) {
        mutateDocument(recordUndo = false, forceSyncDerived = true) { doc ->
            doc.copy(comments = doc.comments.filterNot { it.id == commentId })
        }
    }

    // ---- Insert Operations ----

    fun insertTextAtCursor(snippet: String) {
        val st = _editorState.value
        val flow = resolveActiveFlow(st) ?: return
        val pos = st.activeSelection.max.coerceIn(0, flow.combinedText.length)
        val minPos = st.activeSelection.min.coerceIn(0, flow.combinedText.length)
        val newText = flow.combinedText.replaceRange(minPos, pos, snippet)
        val newCursor = minPos + snippet.length
        updateFlowText(flow.key, newText, TextRange(newCursor), bumpSelectionSync = true)
        setEditMode(true)
    }

    private fun insertBlockAfterCursor(newBlock: DocBlock) {
        val st = _editorState.value
        mutateDocument(forceSyncDerived = true, bumpSelectionSync = true) { doc ->
            val list = doc.blocks.toMutableList()
            val flow = resolveActiveFlow(st)
            val rawInsertAt = if (flow != null && list.isNotEmpty()) {
                val pIdx = flow.paragraphIndexAt(st.activeSelection.end)
                val targetBlockId = flow.paragraphs.getOrNull(pIdx)?.id
                val byId = if (targetBlockId != null) list.indexOfFirst { it.id == targetBlockId } else -1
                if (byId >= 0) byId + 1
                else (flow.blockIndices.getOrNull(pIdx) ?: list.lastIndex) + 1
            } else {
                list.size
            }
            val safeInsertAt = rawInsertAt.coerceIn(0, list.size)
            list.add(safeInsertAt, newBlock)
            if (newBlock is DocBlock.Table || newBlock is DocBlock.PageBreak) {
                val afterIdx = safeInsertAt + 1
                if (afterIdx >= list.size || list[afterIdx] !is DocBlock.Paragraph) {
                    val font = doc.lastKnownDefaultFont
                    list.add(
                        afterIdx.coerceIn(0, list.size),
                        DocBlock.Paragraph(runs = listOf(TextRun(text = "", fontFamily = font))),
                    )
                }
            }
            doc.copy(blocks = list)
        }
    }

    fun insertHorizontalRule() {
        val font = getSelectedParagraph()?.dominantFont ?: "Cairo"
        insertBlockAfterCursor(
            DocBlock.Paragraph(
                runs = listOf(TextRun(text = "", fontFamily = font, fontSizePt = 8f)),
                hasBottomBorder = true,
                spaceBeforePt = 6f,
                spaceAfterPt = 10f,
            )
        )
    }

    fun insertTable(rowsCount: Int = 3, colsCount: Int = 3) {
        val rCount = rowsCount.coerceIn(1, 8)
        val cCount = colsCount.coerceIn(1, 6)
        val currentFont = getSelectedParagraph()?.dominantFont ?: "Cairo"
        val rows = List(rCount) { r ->
            TableRow(
                isHeader = r == 0,
                cells = List(cCount) { c ->
                    TableCell(
                        shadingHex = if (r == 0) "1B4D5C" else null,
                        paragraphs = listOf(
                            DocBlock.Paragraph(
                                runs = listOf(
                                    TextRun(
                                        text = if (r == 0) "عمود ${c + 1}" else "",
                                        fontFamily = currentFont,
                                        fontSizePt = 12f,
                                        isBold = r == 0,
                                        textColorHex = if (r == 0) "FFFFFF" else "1A2124",
                                    )
                                ),
                                alignment = ParagraphAlignment.CENTER,
                                spaceAfterPt = 2f,
                            )
                        )
                    )
                }
            )
        }
        insertBlockAfterCursor(DocBlock.Table(rows = rows, isRtl = true))
        setEditMode(true)
    }

    fun insertPageBreak() = insertBlockAfterCursor(DocBlock.PageBreak())

    fun insertImageFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val bytes = app.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("تعذّر قراءة الصورة.")
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                val aspect = if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                    bounds.outHeight.toFloat() / bounds.outWidth.toFloat()
                } else 0.65f
                val mime = app.contentResolver.getType(uri).orEmpty()
                val ext = when {
                    mime.contains("png") -> "png"
                    mime.contains("webp") -> "webp"
                    else -> "jpg"
                }
                val zipPath = "word/media/warraq_${UUID.randomUUID().toString().take(8)}.$ext"
                val wPt = 300f
                val hPt = (wPt * aspect).coerceIn(60f, 440f)
                val block = DocBlock.Paragraph(
                    runs = listOf(
                        TextRun(
                            text = "",
                            embeddedImagePath = zipPath,
                            imageWidthPt = wPt,
                            imageHeightPt = hPt,
                        )
                    ),
                    alignment = ParagraphAlignment.CENTER,
                    spaceBeforePt = 6f,
                    spaceAfterPt = 8f,
                )
                withContext(Dispatchers.Main) {
                    mutateDocument(forceSyncDerived = true) { doc ->
                        val updatedMedia = doc.addedMedia.toMutableMap().apply { put(zipPath, bytes) }
                        val list = doc.blocks.toMutableList()
                        list.add(block)
                        doc.copy(blocks = list, addedMedia = updatedMedia)
                    }
                    _snackbarMessage.value = "تم إدراج الصورة داخل المستند"
                }
            }.onFailure {
                _errorDialogMessage.value = it.message ?: "تعذّر إدراج الصورة."
            }
        }
    }

    fun deleteBlockByIndex(blockIndex: Int) {
        mutateDocument(forceSyncDerived = true, bumpSelectionSync = true) { doc ->
            val list = doc.blocks.toMutableList()
            if (blockIndex in list.indices) list.removeAt(blockIndex)
            doc.copy(
                blocks = list.ifEmpty {
                    listOf(DocBlock.Paragraph(runs = listOf(TextRun(text = "", fontFamily = doc.lastKnownDefaultFont))))
                }
            )
        }
    }

    // ---- Table Operations ----

    fun addTableRow(tableId: String) {
        val currentFont = getSelectedParagraph()?.dominantFont ?: "Cairo"
        mutateDocument(forceSyncDerived = true) { doc ->
            doc.copy(
                blocks = doc.blocks.map { block ->
                    if (block is DocBlock.Table && block.id == tableId) {
                        val cols = block.rows.firstOrNull()?.cells?.size ?: 2
                        val newRow = TableRow(
                            cells = List(cols) {
                                TableCell(
                                    paragraphs = listOf(
                                        DocBlock.Paragraph(
                                            runs = listOf(TextRun(text = "", fontFamily = currentFont, fontSizePt = 12f)),
                                            alignment = ParagraphAlignment.CENTER,
                                            spaceAfterPt = 2f,
                                        )
                                    )
                                )
                            }
                        )
                        block.copy(rows = block.rows + newRow)
                    } else block
                }
            )
        }
    }

    fun deleteTableRow(tableId: String, rowIndex: Int) {
        mutateDocument(forceSyncDerived = true) { doc ->
            doc.copy(
                blocks = doc.blocks.map { block ->
                    if (block is DocBlock.Table && block.id == tableId && block.rows.size > 1) {
                        val updated = block.rows.toMutableList().apply {
                            if (rowIndex in indices) removeAt(rowIndex)
                        }
                        block.copy(rows = updated)
                    } else block
                }
            )
        }
    }

    fun addTableColumn(tableId: String) {
        val currentFont = getSelectedParagraph()?.dominantFont ?: "Cairo"
        mutateDocument(forceSyncDerived = true) { doc ->
            doc.copy(
                blocks = doc.blocks.map { block ->
                    if (block is DocBlock.Table && block.id == tableId) {
                        block.copy(
                            rows = block.rows.map { row ->
                                row.copy(
                                    cells = row.cells + TableCell(
                                        shadingHex = if (row.isHeader) "1B4D5C" else null,
                                        paragraphs = listOf(
                                            DocBlock.Paragraph(
                                                runs = listOf(
                                                    TextRun(
                                                        text = if (row.isHeader) "جديد" else "",
                                                        fontFamily = currentFont,
                                                        fontSizePt = 12f,
                                                        isBold = row.isHeader,
                                                        textColorHex = if (row.isHeader) "FFFFFF" else "1A2124",
                                                    )
                                                ),
                                                alignment = ParagraphAlignment.CENTER,
                                                spaceAfterPt = 2f,
                                            )
                                        )
                                    )
                                )
                            }
                        )
                    } else block
                }
            )
        }
    }

    fun deleteTableColumn(tableId: String, colIndex: Int) {
        mutateDocument(forceSyncDerived = true) { doc ->
            doc.copy(
                blocks = doc.blocks.map { block ->
                    if (block is DocBlock.Table && block.id == tableId) {
                        val cols = block.rows.firstOrNull()?.cells?.size ?: 1
                        if (cols <= 1) block
                        else block.copy(
                            rows = block.rows.map { row ->
                                val updated = row.cells.toMutableList().apply {
                                    if (colIndex in indices) removeAt(colIndex)
                                }
                                row.copy(cells = updated)
                            }
                        )
                    } else block
                }
            )
        }
    }

    fun toggleTableHeaderRow(tableId: String) {
        mutateDocument(forceSyncDerived = true) { doc ->
            doc.copy(
                blocks = doc.blocks.map { block ->
                    if (block is DocBlock.Table && block.id == tableId && block.rows.isNotEmpty()) {
                        val first = block.rows.first()
                        val nextHeader = !first.isHeader
                        val updatedFirst = first.copy(
                            isHeader = nextHeader,
                            cells = first.cells.map { c ->
                                c.copy(
                                    shadingHex = if (nextHeader) "1B4D5C" else null,
                                    paragraphs = c.paragraphs.map { p ->
                                        p.copy(
                                            runs = p.runs.map { r ->
                                                r.copy(
                                                    isBold = nextHeader,
                                                    textColorHex = if (nextHeader) "FFFFFF" else "1A2124",
                                                )
                                            }
                                        )
                                    }
                                )
                            }
                        )
                        block.copy(rows = listOf(updatedFirst) + block.rows.drop(1))
                    } else block
                }
            )
        }
    }

    // ---- Page Setup / Color / Header & Footer ----

    fun updatePageSetup(newSetup: PageSetup) = mutateDocument(forceSyncDerived = true) { it.copy(pageSetup = newSetup) }

    fun updateHeaderFooter(header: String, footer: String, showPageNumbers: Boolean) {
        mutateDocument(forceSyncDerived = true) { doc ->
            doc.copy(
                pageSetup = doc.pageSetup.copy(
                    headerText = header,
                    footerText = footer,
                    showPageNumbers = showPageNumbers,
                )
            )
        }
    }

    fun setPageColor(hex: String) {
        val clean = hex.removePrefix("#").uppercase()
        mutateDocument(forceSyncDerived = true) { doc ->
            doc.copy(pageSetup = doc.pageSetup.copy(pageColorHex = clean))
        }
    }

    // ---- Export & Live PDF Preview ----

    fun generatePdfPreview() {
        val doc = _editorState.value.document ?: return
        viewModelScope.launch {
            _editorState.update { it.copy(isExporting = true) }
            val bytes = withContext(Dispatchers.IO) {
                val fonts = fontManager.getAllFontsSnapshot()
                PdfExporter.export(doc, fontManager, fonts)
            }
            _editorState.update { it.copy(isExporting = false, pdfPreviewBytes = bytes) }
        }
    }

    suspend fun buildDocxExport(fileName: String, embedFonts: Boolean): ExportResult? {
        val st = _editorState.value
        val doc = st.document ?: return null
        _editorState.update { it.copy(isExporting = true) }
        return try {
            withContext(Dispatchers.IO) {
                val fonts = fontManager.getAllFontsSnapshot()
                val bytes = DocxExporter.export(
                    doc = doc,
                    embedCustomFonts = embedFonts,
                    fontManager = fontManager,
                    availableFonts = fonts,
                )
                documentRepo.saveDocument(st.docId, doc, embedFonts)
                val finalName = if (fileName.lowercase().endsWith(".docx")) fileName else "$fileName.docx"
                val file = documentRepo.writeTempExport(finalName, bytes)
                ExportResult(
                    file = file,
                    mimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                    displayName = finalName,
                    isPdf = false,
                )
            }
        } catch (e: Exception) {
            _errorDialogMessage.value = e.message ?: "تعذّر تصدير ملف DOCX."
            null
        } finally {
            _editorState.update { it.copy(isExporting = false, hasUnsavedChanges = false) }
        }
    }

    suspend fun buildPdfExport(fileName: String, includePageNumbers: Boolean): ExportResult? {
        val doc = _editorState.value.document ?: return null
        _editorState.update { it.copy(isExporting = true) }
        return try {
            withContext(Dispatchers.IO) {
                val fonts = fontManager.getAllFontsSnapshot()
                val bytes = PdfExporter.export(
                    doc = doc,
                    fontManager = fontManager,
                    availableFonts = fonts,
                    options = PdfExporter.PdfExportOptions(includePageNumbers = includePageNumbers),
                )
                val finalName = if (fileName.lowercase().endsWith(".pdf")) fileName else "$fileName.pdf"
                val file = documentRepo.writeTempExport(finalName, bytes)
                ExportResult(
                    file = file,
                    mimeType = "application/pdf",
                    displayName = finalName,
                    isPdf = true,
                )
            }
        } catch (e: Exception) {
            _errorDialogMessage.value = e.message ?: "تعذّر تصدير ملف PDF."
            null
        } finally {
            _editorState.update { it.copy(isExporting = false) }
        }
    }
}
