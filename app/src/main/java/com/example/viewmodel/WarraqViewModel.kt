package com.example.viewmodel

import android.app.Application
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.text.TextRange
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.WarraqApp
import com.example.core.docx.DocBlock
import com.example.core.docx.DocumentSegment
import com.example.core.docx.DocumentTemplate
import com.example.core.docx.DocxDocumentModel
import com.example.core.docx.DocxExporter
import com.example.core.docx.ListType
import com.example.core.docx.OutlineEntry
import com.example.core.docx.PageSetup
import com.example.core.docx.ParagraphAlignment
import com.example.core.docx.ParagraphStyle
import com.example.core.docx.TableCell
import com.example.core.docx.TableRow
import com.example.core.docx.TextRun
import com.example.core.docx.UnifiedDocumentEngine
import com.example.core.font.ResolvedFont
import com.example.core.pdf.PdfExporter
import com.example.data.DocumentEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

sealed interface AppScreen {
    data object Library : AppScreen
    data object Fonts : AppScreen
    data class Editor(val docId: String) : AppScreen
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

data class EditorUiState(
    val docId: String = "",
    val document: DocxDocumentModel? = null,
    val activeFlowKey: String? = null,
    val activeSelection: TextRange = TextRange.Zero,
    val activeCell: ActiveCellRef? = null,
    val selectedTableId: String? = null,
    val isEditMode: Boolean = true,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val isSaving: Boolean = false,
    val hasUnsavedChanges: Boolean = false,
    val lastSavedTimestamp: Long = 0L,
    val pageViewMode: Boolean = true, // Print Layout (A4 paper) vs Mobile Continuous Flow
    val showFindReplace: Boolean = false,
    val findQuery: String = "",
    val replaceQuery: String = "",
    val isExporting: Boolean = false,
    val pdfPreviewBytes: ByteArray? = null,
) {
    val segments: List<DocumentSegment>
        get() = document?.let { UnifiedDocumentEngine.segmentize(it.blocks) }.orEmpty()

    val outlineEntries: List<OutlineEntry>
        get() = document?.let { UnifiedDocumentEngine.extractOutline(it.blocks) }.orEmpty()

    val findMatchCount: Int
        get() {
            val q = findQuery
            val doc = document ?: return 0
            if (q.isEmpty()) return 0
            var count = 0
            doc.blocks.forEach { block ->
                when (block) {
                    is DocBlock.Paragraph -> count += countOccurrences(block.plainText, q)
                    is DocBlock.Table -> block.rows.forEach { r ->
                        r.cells.forEach { c -> count += countOccurrences(c.plainText, q) }
                    }
                    is DocBlock.PageBreak -> {}
                }
            }
            return count
        }

    private fun countOccurrences(haystack: String, needle: String): Int {
        var idx = 0
        var c = 0
        while (true) {
            val found = haystack.indexOf(needle, idx, ignoreCase = false)
            if (found < 0) break
            c++
            idx = found + needle.length
        }
        return c
    }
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
    private val maxHistory = 40

    private var seededSampleDoc = false

    init {
        viewModelScope.launch {
            allDocuments.collect { docs ->
                if (!seededSampleDoc && docs.isEmpty()) {
                    seededSampleDoc = true
                    documentRepo.createFromTemplate(DocumentTemplate.ARTICLE, defaultFont = "Amiri")
                } else {
                    seededSampleDoc = true
                }
            }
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
            _isBusy.value = false
            openEditorWithModel(entity.id, model, startInEditMode = true)
        }
    }

    fun importDocx(uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = documentRepo.importDocxFromUri(uri)
            _isBusy.value = false
            result.onSuccess { (entity, model) ->
                // Open imported DOCX smoothly in Read/Print layout mode like Google Docs (tap pencil or text to edit)
                openEditorWithModel(entity.id, model, startInEditMode = false)
                _snackbarMessage.value = "تم فتح المستند: ${entity.title}"
            }.onFailure { err ->
                _errorDialogMessage.value = err.message
                    ?: "تعذّر قراءة ملف DOCX المحدد. تأكد أنه ملف DOCX غير محمي بكلمة مرور وغير تالف."
            }
        }
    }

    fun openDocument(entity: DocumentEntity) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = documentRepo.openDocument(entity)
            _isBusy.value = false
            result.onSuccess { model ->
                openEditorWithModel(entity.id, model, startInEditMode = false)
            }.onFailure { err ->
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

    private fun openEditorWithModel(
        docId: String,
        model: DocxDocumentModel,
        startInEditMode: Boolean,
    ) {
        undoStack.clear()
        redoStack.clear()
        val firstFlow = UnifiedDocumentEngine.segmentize(model.blocks)
            .filterIsInstance<DocumentSegment.TextFlow>()
            .firstOrNull()
        _editorState.value = EditorUiState(
            docId = docId,
            document = model,
            activeFlowKey = firstFlow?.key,
            activeSelection = TextRange.Zero,
            activeCell = null,
            selectedTableId = null,
            isEditMode = startInEditMode,
            canUndo = false,
            canRedo = false,
            hasUnsavedChanges = false,
            lastSavedTimestamp = System.currentTimeMillis(),
        )
        _currentScreen.value = AppScreen.Editor(docId)
    }

    // ---- Editor Mode & History ----

    fun setEditMode(enabled: Boolean) {
        _editorState.update { it.copy(isEditMode = enabled) }
    }

    private fun mutateDocument(
        recordUndo: Boolean = true,
        transform: (DocxDocumentModel) -> DocxDocumentModel,
    ) {
        val current = _editorState.value.document ?: return
        val updated = transform(current)
        if (updated === current) return
        if (recordUndo) {
            undoStack.addLast(current)
            if (undoStack.size > maxHistory) undoStack.removeFirst()
            redoStack.clear()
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
    }

    fun undo() {
        val prev = undoStack.removeLastOrNull() ?: return
        val current = _editorState.value.document
        if (current != null) redoStack.addLast(current)
        _editorState.update {
            it.copy(
                document = prev,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                hasUnsavedChanges = true,
                pdfPreviewBytes = null,
            )
        }
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        val current = _editorState.value.document
        if (current != null) undoStack.addLast(current)
        _editorState.update {
            it.copy(
                document = next,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                hasUnsavedChanges = true,
                pdfPreviewBytes = null,
            )
        }
    }

    fun saveCurrentDocument(embedFonts: Boolean = true) {
        val st = _editorState.value
        val doc = st.document ?: return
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
            _editorState.update { it.copy(hasUnsavedChanges = false) }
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

    fun toggleFindReplace() {
        _editorState.update { it.copy(showFindReplace = !it.showFindReplace) }
    }

    fun setFindQuery(q: String) {
        _editorState.update { it.copy(findQuery = q) }
    }

    fun setReplaceQuery(q: String) {
        _editorState.update { it.copy(replaceQuery = q) }
    }

    fun replaceAllMatches() {
        val find = _editorState.value.findQuery
        val repl = _editorState.value.replaceQuery
        if (find.isEmpty()) return
        var count = 0
        mutateDocument { doc ->
            val newBlocks = doc.blocks.map { block ->
                when (block) {
                    is DocBlock.Paragraph -> block.copy(
                        runs = block.runs.map { run ->
                            if (run.text.contains(find)) {
                                count += run.text.split(find).size - 1
                                run.copy(text = run.text.replace(find, repl))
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
                                                    if (run.text.contains(find)) {
                                                        count += run.text.split(find).size - 1
                                                        run.copy(text = run.text.replace(find, repl))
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

    fun jumpToOutlineEntry(entry: OutlineEntry) {
        _editorState.update {
            it.copy(
                activeFlowKey = entry.segmentKey,
                activeSelection = TextRange(entry.charOffsetInSegment),
                activeCell = null,
                isEditMode = true,
            )
        }
    }

    // ---- Continuous Unified Flow Editing ----

    fun updateFlowText(flowKey: String, newText: String, newSelection: TextRange) {
        val st = _editorState.value
        val doc = st.document ?: return
        val flow = st.segments.filterIsInstance<DocumentSegment.TextFlow>()
            .firstOrNull { it.key == flowKey } ?: return
        val updatedDoc = UnifiedDocumentEngine.applyFlowEdit(doc, flow, newText)
        if (updatedDoc !== doc) {
            undoStack.addLast(doc)
            if (undoStack.size > maxHistory) undoStack.removeFirst()
            redoStack.clear()
        }
        // Keep activeFlowKey pointing to the flow containing the updated first paragraph
        val newFirstKey = if (flow.blockIndices.isNotEmpty()) {
            val idx = flow.blockIndices.first()
            (updatedDoc.blocks.getOrNull(idx) as? DocBlock.Paragraph)?.let { "flow_${it.id}" } ?: flowKey
        } else flowKey

        _editorState.update {
            it.copy(
                document = updatedDoc,
                activeFlowKey = newFirstKey,
                activeSelection = newSelection,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                hasUnsavedChanges = updatedDoc !== doc || it.hasUnsavedChanges,
                pdfPreviewBytes = null,
            )
        }
    }

    fun updateTableCellText(tableId: String, rowIndex: Int, colIndex: Int, newText: String) {
        mutateDocument { doc ->
            doc.copy(
                blocks = doc.blocks.map { block ->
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
        }
    }

    private fun resolveActiveFlow(st: EditorUiState = _editorState.value): DocumentSegment.TextFlow? {
        val flows = st.segments.filterIsInstance<DocumentSegment.TextFlow>()
        return flows.firstOrNull { it.key == st.activeFlowKey } ?: flows.firstOrNull()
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

    private fun applyRunFormat(transform: (TextRun) -> TextRun) {
        val st = _editorState.value
        val activeCell = st.activeCell
        if (activeCell != null) {
            mutateDocument { doc ->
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
        mutateDocument { doc ->
            UnifiedDocumentEngine.applyRunTransformInFlow(doc, flow, st.activeSelection, transform)
        }
    }

    private fun applyParagraphFormat(transform: (DocBlock.Paragraph) -> DocBlock.Paragraph) {
        val st = _editorState.value
        val activeCell = st.activeCell
        if (activeCell != null) {
            mutateDocument { doc ->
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
        mutateDocument { doc ->
            UnifiedDocumentEngine.applyParagraphTransformInFlow(doc, flow, st.activeSelection, transform)
        }
    }

    // ---- Formatting Controls ----

    fun setFontFamily(familyName: String) {
        applyRunFormat { it.copy(fontFamily = familyName) }
    }

    fun applyFontToEntireDocument(familyName: String) {
        mutateDocument { doc ->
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
        val target = (currentSize + deltaPt).coerceIn(8f, 72f)
        applyRunFormat { it.copy(fontSizePt = target) }
    }

    fun setFontSize(sizePt: Float) {
        val target = sizePt.coerceIn(8f, 72f)
        applyRunFormat { it.copy(fontSizePt = target) }
    }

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

    fun clearFormatting() {
        applyRunFormat {
            it.copy(
                isBold = false,
                isItalic = false,
                isUnderline = false,
                isStrikethrough = false,
                isSubscript = false,
                isSuperscript = false,
                textColorHex = "1A2124",
                highlightColorHex = null,
                fontSizePt = 14f,
            )
        }
        _snackbarMessage.value = "تم مسح تنسيق النص المحدد"
    }

    fun setTextColor(hex: String) {
        applyRunFormat { it.copy(textColorHex = hex.removePrefix("#").uppercase()) }
    }

    fun setHighlightColor(hex: String?) {
        applyRunFormat { it.copy(highlightColorHex = hex?.removePrefix("#")?.uppercase()) }
    }

    fun setAlignment(alignment: ParagraphAlignment) {
        applyParagraphFormat { it.copy(alignment = alignment) }
    }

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
            p.copy(listType = next)
        }
    }

    fun adjustIndent(deltaPt: Float) {
        applyParagraphFormat { p ->
            p.copy(indentStartPt = (p.indentStartPt + deltaPt).coerceIn(0f, 120f))
        }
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

    fun setLineSpacing(multiplier: Float) {
        applyParagraphFormat { it.copy(lineSpacingMultiplier = multiplier.coerceIn(1.0f, 2.5f)) }
    }

    fun setSpaceBefore(pt: Float) {
        applyParagraphFormat { it.copy(spaceBeforePt = pt.coerceIn(0f, 36f)) }
    }

    fun setSpaceAfter(pt: Float) {
        applyParagraphFormat { it.copy(spaceAfterPt = pt.coerceIn(0f, 36f)) }
    }

    fun toggleParagraphShading() {
        applyParagraphFormat { p ->
            p.copy(
                shadingHex = if (p.shadingHex == null) "F2EFE8" else null,
                hasStartAccentBorder = p.shadingHex == null,
            )
        }
    }

    fun toggleParagraphBottomBorder() {
        applyParagraphFormat { p -> p.copy(hasBottomBorder = !p.hasBottomBorder) }
    }

    // ---- Insert Operations ----

    private fun insertBlockAfterCursor(newBlock: DocBlock) {
        val st = _editorState.value
        mutateDocument { doc ->
            val list = doc.blocks.toMutableList()
            val flow = resolveActiveFlow(st)
            val insertAt = if (flow != null) {
                val pIdx = flow.paragraphIndexAt(st.activeSelection.end)
                (flow.blockIndices.getOrNull(pIdx) ?: list.lastIndex) + 1
            } else {
                list.size
            }
            list.add(insertAt.coerceIn(0, list.size), newBlock)
            // Ensure there is always an editable trailing paragraph after a table/page break
            if (newBlock is DocBlock.Table || newBlock is DocBlock.PageBreak) {
                if (insertAt + 1 >= list.size || list[insertAt + 1] !is DocBlock.Paragraph) {
                    val font = doc.lastKnownDefaultFont
                    list.add(
                        insertAt + 1,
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
        val currentFont = getSelectedParagraph()?.dominantFont ?: "Cairo"
        val rows = List(rowsCount) { r ->
            TableRow(
                isHeader = r == 0,
                cells = List(colsCount) { c ->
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

    fun insertPageBreak() {
        insertBlockAfterCursor(DocBlock.PageBreak())
    }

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
                    mutateDocument { doc ->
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
        mutateDocument { doc ->
            val list = doc.blocks.toMutableList()
            if (blockIndex in list.indices) list.removeAt(blockIndex)
            doc.copy(
                blocks = list.ifEmpty {
                    listOf(DocBlock.Paragraph(runs = listOf(TextRun(text = "", fontFamily = doc.lastKnownDefaultFont))))
                }
            )
        }
    }

    // ---- Table Row / Col Operations ----

    fun addTableRow(tableId: String) {
        val currentFont = getSelectedParagraph()?.dominantFont ?: "Cairo"
        mutateDocument { doc ->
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

    fun addTableColumn(tableId: String) {
        val currentFont = getSelectedParagraph()?.dominantFont ?: "Cairo"
        mutateDocument { doc ->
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

    fun updatePageSetup(newSetup: PageSetup) {
        mutateDocument { it.copy(pageSetup = newSetup) }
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
