package com.example.viewmodel

import android.app.Application
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.text.TextRange
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.WarraqApp
import com.example.core.docx.DocBlock
import com.example.core.docx.DocumentTemplate
import com.example.core.docx.DocxDocumentModel
import com.example.core.docx.DocxExporter
import com.example.core.docx.ListType
import com.example.core.docx.PageSetup
import com.example.core.docx.ParagraphAlignment
import com.example.core.docx.ParagraphStyle
import com.example.core.docx.TableCell
import com.example.core.docx.TableRow
import com.example.core.docx.TextRun
import com.example.core.docx.containsArabic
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
    val selectedBlockId: String? = null,
    val activeCell: ActiveCellRef? = null,
    val activeSelection: TextRange = TextRange.Zero,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val isSaving: Boolean = false,
    val hasUnsavedChanges: Boolean = false,
    val lastSavedTimestamp: Long = 0L,
    val pageViewMode: Boolean = true, // true = true-to-paper A4 view, false = wide mobile flow
    val showFindReplace: Boolean = false,
    val findQuery: String = "",
    val replaceQuery: String = "",
    val isExporting: Boolean = false,
    val pdfPreviewBytes: ByteArray? = null,
)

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

    private val _editorState = MutableStateFlow(EditorUiState())
    val editorState: StateFlow<EditorUiState> = _editorState.asStateFlow()

    private val undoStack = ArrayDeque<DocxDocumentModel>()
    private val redoStack = ArrayDeque<DocxDocumentModel>()
    private val maxHistory = 35

    private var seededSampleDoc = false

    init {
        viewModelScope.launch {
            allDocuments.collect { docs ->
                if (!seededSampleDoc && docs.isEmpty()) {
                    seededSampleDoc = true
                    // Seed one welcoming Arabic showcase document on very first launch so users can explore right away.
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
                _snackbarMessage.value = err.message ?: "فشل استيراد ملف الخط."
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
            openEditorWithModel(entity.id, model)
        }
    }

    fun importDocx(uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = documentRepo.importDocxFromUri(uri)
            _isBusy.value = false
            result.onSuccess { (entity, model) ->
                openEditorWithModel(entity.id, model)
                _snackbarMessage.value = "تم فتح المستند: ${entity.title}"
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "تعذّر فتح ملف DOCX."
            }
        }
    }

    fun openDocument(entity: DocumentEntity) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = documentRepo.openDocument(entity)
            _isBusy.value = false
            result.onSuccess { model ->
                openEditorWithModel(entity.id, model)
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "تعذّر فتح المستند."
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

    private fun openEditorWithModel(docId: String, model: DocxDocumentModel) {
        undoStack.clear()
        redoStack.clear()
        val firstBlockId = model.blocks.firstOrNull()?.id
        _editorState.value = EditorUiState(
            docId = docId,
            document = model,
            selectedBlockId = firstBlockId,
            activeCell = null,
            canUndo = false,
            canRedo = false,
            hasUnsavedChanges = false,
            lastSavedTimestamp = System.currentTimeMillis(),
        )
        _currentScreen.value = AppScreen.Editor(docId)
    }

    // ---- Editor History & Saving ----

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
                _snackbarMessage.value = err.message ?: "تعذّر حفظ المستند."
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

    fun selectBlock(blockId: String) {
        _editorState.update {
            it.copy(
                selectedBlockId = blockId,
                activeCell = null,
                activeSelection = TextRange.Zero,
            )
        }
    }

    fun selectTableCell(tableId: String, rowIndex: Int, colIndex: Int) {
        _editorState.update {
            it.copy(
                selectedBlockId = tableId,
                activeCell = ActiveCellRef(tableId, rowIndex, colIndex),
                activeSelection = TextRange.Zero,
            )
        }
    }

    fun updateSelection(range: TextRange) {
        _editorState.update { it.copy(activeSelection = range) }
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
                            if (run.text.contains(find, ignoreCase = false)) {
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

    // ---- Paragraph & Run Editing ----

    fun updateParagraphText(blockId: String, newText: String) {
        mutateDocument(recordUndo = true) { doc ->
            val newBlocks = doc.blocks.map { block ->
                if (block is DocBlock.Paragraph && block.id == blockId) {
                    val updatedRuns = updateRunsTextPreservingFormatting(block.runs, newText)
                    block.copy(runs = updatedRuns)
                } else {
                    block
                }
            }
            doc.copy(blocks = newBlocks)
        }
    }

    fun updateTableCellText(tableId: String, rowIndex: Int, colIndex: Int, newText: String) {
        mutateDocument(recordUndo = true) { doc ->
            val newBlocks = doc.blocks.map { block ->
                if (block is DocBlock.Table && block.id == tableId) {
                    val newRows = block.rows.mapIndexed { rIdx, row ->
                        if (rIdx != rowIndex) row
                        else row.copy(
                            cells = row.cells.mapIndexed { cIdx, cell ->
                                if (cIdx != colIndex) cell
                                else {
                                    val firstP = cell.paragraphs.firstOrNull()
                                        ?: DocBlock.Paragraph()
                                    val updatedRuns = updateRunsTextPreservingFormatting(firstP.runs, newText)
                                    cell.copy(paragraphs = listOf(firstP.copy(runs = updatedRuns)))
                                }
                            }
                        )
                    }
                    block.copy(rows = newRows)
                } else block
            }
            doc.copy(blocks = newBlocks)
        }
    }

    /**
     * Preserves inline formatting across multi-run paragraphs by applying the user's
     * text delta only inside the run(s) touched by the edit.
     */
    private fun updateRunsTextPreservingFormatting(
        runs: List<TextRun>,
        newText: String,
    ): List<TextRun> {
        val textRuns = runs.filter { it.embeddedImagePath == null && !it.isPageBreak }
        val nonTextRuns = runs.filter { it.embeddedImagePath != null || it.isPageBreak }
        if (textRuns.isEmpty()) {
            return listOf(TextRun(text = newText)) + nonTextRuns
        }
        if (textRuns.size == 1) {
            return listOf(textRuns.first().copy(text = newText)) + nonTextRuns
        }

        val oldText = textRuns.joinToString("") { it.text }
        if (oldText == newText) return runs

        var prefix = 0
        val minLen = minOf(oldText.length, newText.length)
        while (prefix < minLen && oldText[prefix] == newText[prefix]) prefix++

        var oldSuffix = oldText.length
        var newSuffix = newText.length
        while (oldSuffix > prefix && newSuffix > prefix &&
            oldText[oldSuffix - 1] == newText[newSuffix - 1]
        ) {
            oldSuffix--
            newSuffix--
        }

        val inserted = newText.substring(prefix, newSuffix)
        val result = mutableListOf<TextRun>()
        var cursor = 0
        var insertedDone = false

        for (run in textRuns) {
            val runStart = cursor
            val runEnd = cursor + run.text.length
            cursor = runEnd

            if (runEnd <= prefix) {
                result.add(run)
            } else if (runStart >= oldSuffix) {
                if (!insertedDone && inserted.isNotEmpty()) {
                    result.add(run.copy(text = inserted + run.text))
                    insertedDone = true
                } else {
                    result.add(run)
                }
            } else {
                val keepBefore = if (prefix > runStart) run.text.substring(0, prefix - runStart) else ""
                val keepAfter = if (oldSuffix < runEnd) run.text.substring(oldSuffix - runStart) else ""
                val mid = if (!insertedDone) {
                    insertedDone = true
                    inserted
                } else ""
                val combined = keepBefore + mid + keepAfter
                if (combined.isNotEmpty() || textRuns.size == 1) {
                    result.add(run.copy(text = combined))
                }
            }
        }
        if (!insertedDone && inserted.isNotEmpty()) {
            val last = result.lastOrNull() ?: textRuns.last()
            if (result.isEmpty()) result.add(last.copy(text = inserted))
            else result[result.lastIndex] = last.copy(text = last.text + inserted)
        }
        val finalRuns = if (result.isEmpty()) listOf(textRuns.first().copy(text = "")) else result
        return finalRuns + nonTextRuns
    }

    /**
     * Applies a TextRun formatter either to the active selection slice (inline span formatting!)
     * or to all runs in the currently selected paragraph/cell.
     */
    private fun applyRunFormat(transform: (TextRun) -> TextRun) {
        val st = _editorState.value
        val activeCell = st.activeCell
        val sel = st.activeSelection
        val hasRangeSelection = sel.start != sel.end

        if (activeCell != null) {
            mutateDocument { doc ->
                val newBlocks = doc.blocks.map { block ->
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
                doc.copy(blocks = newBlocks)
            }
            return
        }

        val targetId = st.selectedBlockId ?: return
        mutateDocument { doc ->
            val newBlocks = doc.blocks.map { block ->
                if (block is DocBlock.Paragraph && block.id == targetId) {
                    if (hasRangeSelection) {
                        block.copy(
                            runs = applyTransformToRange(block.runs, sel.min, sel.max, transform)
                        )
                    } else {
                        block.copy(runs = block.runs.map(transform))
                    }
                } else block
            }
            doc.copy(blocks = newBlocks)
        }
    }

    private fun applyTransformToRange(
        runs: List<TextRun>,
        startOffset: Int,
        endOffset: Int,
        transform: (TextRun) -> TextRun,
    ): List<TextRun> {
        val out = mutableListOf<TextRun>()
        var cursor = 0
        for (run in runs) {
            if (run.embeddedImagePath != null || run.isPageBreak) {
                out.add(run)
                continue
            }
            val runStart = cursor
            val runEnd = cursor + run.text.length
            cursor = runEnd

            if (runEnd <= startOffset || runStart >= endOffset) {
                out.add(run)
            } else {
                val localStart = (startOffset - runStart).coerceIn(0, run.text.length)
                val localEnd = (endOffset - runStart).coerceIn(0, run.text.length)
                if (localStart > 0) {
                    out.add(run.copy(id = UUID.randomUUID().toString(), text = run.text.substring(0, localStart)))
                }
                if (localEnd > localStart) {
                    out.add(
                        transform(
                            run.copy(
                                id = UUID.randomUUID().toString(),
                                text = run.text.substring(localStart, localEnd),
                            )
                        )
                    )
                }
                if (localEnd < run.text.length) {
                    out.add(run.copy(id = UUID.randomUUID().toString(), text = run.text.substring(localEnd)))
                }
            }
        }
        return out.ifEmpty { runs }
    }

    private fun applyParagraphFormat(transform: (DocBlock.Paragraph) -> DocBlock.Paragraph) {
        val st = _editorState.value
        val activeCell = st.activeCell
        if (activeCell != null) {
            mutateDocument { doc ->
                val newBlocks = doc.blocks.map { block ->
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
                doc.copy(blocks = newBlocks)
            }
            return
        }
        val targetId = st.selectedBlockId ?: return
        mutateDocument { doc ->
            doc.copy(
                blocks = doc.blocks.map { block ->
                    if (block is DocBlock.Paragraph && block.id == targetId) transform(block) else block
                }
            )
        }
    }

    fun getSelectedParagraph(): DocBlock.Paragraph? {
        val st = _editorState.value
        val doc = st.document ?: return null
        st.activeCell?.let { cellRef ->
            val tbl = doc.blocks.firstOrNull { it.id == cellRef.tableId } as? DocBlock.Table
            return tbl?.rows?.getOrNull(cellRef.rowIndex)?.cells?.getOrNull(cellRef.colIndex)
                ?.paragraphs?.firstOrNull()
        }
        return doc.blocks.firstOrNull { it.id == st.selectedBlockId } as? DocBlock.Paragraph
            ?: doc.blocks.filterIsInstance<DocBlock.Paragraph>().firstOrNull()
    }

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
        val p = getSelectedParagraph()
        val newVal = !(p?.runs?.firstOrNull()?.isBold ?: false)
        applyRunFormat { it.copy(isBold = newVal) }
    }

    fun toggleItalic() {
        val p = getSelectedParagraph()
        val newVal = !(p?.runs?.firstOrNull()?.isItalic ?: false)
        applyRunFormat { it.copy(isItalic = newVal) }
    }

    fun toggleUnderline() {
        val p = getSelectedParagraph()
        val newVal = !(p?.runs?.firstOrNull()?.isUnderline ?: false)
        applyRunFormat { it.copy(isUnderline = newVal) }
    }

    fun toggleStrikethrough() {
        val p = getSelectedParagraph()
        val newVal = !(p?.runs?.firstOrNull()?.isStrikethrough ?: false)
        applyRunFormat { it.copy(isStrikethrough = newVal) }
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
                            else -> run.textColorHex
                        },
                    )
                },
            )
        }
    }

    fun setLineSpacing(multiplier: Float) {
        applyParagraphFormat { it.copy(lineSpacingMultiplier = multiplier.coerceIn(1.0f, 2.5f)) }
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

    // ---- Insert / Block Actions ----

    private fun insertAfterSelected(newBlock: DocBlock) {
        val selectedId = _editorState.value.selectedBlockId
        mutateDocument { doc ->
            val list = doc.blocks.toMutableList()
            val idx = list.indexOfFirst { it.id == selectedId }
            if (idx >= 0) list.add(idx + 1, newBlock) else list.add(newBlock)
            doc.copy(blocks = list)
        }
        _editorState.update { it.copy(selectedBlockId = newBlock.id, activeCell = null) }
    }

    fun insertParagraph(style: ParagraphStyle = ParagraphStyle.NORMAL, listType: ListType = ListType.NONE) {
        val currentFont = getSelectedParagraph()?.dominantFont
            ?: _editorState.value.document?.lastKnownDefaultFont
            ?: "Cairo"
        val p = DocBlock.Paragraph(
            runs = listOf(
                TextRun(
                    text = "",
                    fontFamily = currentFont,
                    fontSizePt = style.defaultSizePt,
                    isBold = style.defaultBold,
                    textColorHex = if (style == ParagraphStyle.HEADING_1 || style == ParagraphStyle.HEADING_2) "1B4D5C" else "1A2124",
                )
            ),
            style = style,
            listType = listType,
            alignment = ParagraphAlignment.RIGHT,
            isRtl = true,
        )
        insertAfterSelected(p)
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
        insertAfterSelected(DocBlock.Table(rows = rows, isRtl = true))
    }

    fun insertPageBreak() {
        insertAfterSelected(DocBlock.PageBreak())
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
                        val idx = list.indexOfFirst { it.id == _editorState.value.selectedBlockId }
                        if (idx >= 0) list.add(idx + 1, block) else list.add(block)
                        doc.copy(blocks = list, addedMedia = updatedMedia)
                    }
                    _snackbarMessage.value = "تم إدراج الصورة داخل المستند"
                }
            }.onFailure {
                _snackbarMessage.value = it.message ?: "تعذّر إدراج الصورة."
            }
        }
    }

    fun deleteBlock(blockId: String) {
        mutateDocument { doc ->
            val filtered = doc.blocks.filterNot { it.id == blockId }
            doc.copy(
                blocks = filtered.ifEmpty {
                    listOf(DocBlock.Paragraph(runs = listOf(TextRun(text = "", fontFamily = doc.lastKnownDefaultFont))))
                }
            )
        }
        val firstId = _editorState.value.document?.blocks?.firstOrNull()?.id
        _editorState.update { it.copy(selectedBlockId = firstId, activeCell = null) }
    }

    fun moveBlock(blockId: String, delta: Int) {
        mutateDocument { doc ->
            val list = doc.blocks.toMutableList()
            val idx = list.indexOfFirst { it.id == blockId }
            val target = idx + delta
            if (idx !in list.indices || target !in list.indices) return@mutateDocument doc
            val item = list.removeAt(idx)
            list.add(target, item)
            doc.copy(blocks = list)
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
            _snackbarMessage.value = e.message ?: "تعذّر تصدير ملف DOCX."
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
            _snackbarMessage.value = e.message ?: "تعذّر تصدير ملف PDF."
            null
        } finally {
            _editorState.update { it.copy(isExporting = false) }
        }
    }
}
