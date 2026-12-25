package com.example.core.docx

import androidx.compose.ui.text.TextRange
import java.util.UUID

/**
 * Groups consecutive text-only paragraphs into a single continuous editable Google Docs section.
 * Tables, embedded images, and page breaks sit inline between text sections so the entire
 * document flows naturally without boxed paragraph cards.
 */
sealed class DocumentSegment {
    abstract val key: String

    data class TextFlow(
        override val key: String,
        val blockIndices: List<Int>,
        val paragraphs: List<DocBlock.Paragraph>,
    ) : DocumentSegment() {
        val combinedText: String = buildString {
            paragraphs.forEachIndexed { idx, p ->
                if (idx > 0) append('\n')
                append(p.textOnly())
            }
        }

        /** Start (inclusive) and end (exclusive) char range of each paragraph in [combinedText]. */
        val paragraphRanges: List<IntRange> = buildList {
            var cursor = 0
            paragraphs.forEach { p ->
                val len = p.textOnly().length
                add(cursor until (cursor + len))
                cursor += len + 1 // +1 for joining '\n'
            }
        }

        fun paragraphIndexAt(charOffset: Int): Int {
            val safe = charOffset.coerceIn(0, combinedText.length)
            paragraphRanges.forEachIndexed { idx, range ->
                if (safe <= range.last + 1 || idx == paragraphRanges.lastIndex) {
                    return idx
                }
            }
            return 0
        }

        fun touchedParagraphIndices(selection: TextRange): IntRange {
            val startIdx = paragraphIndexAt(selection.min)
            val endIdx = paragraphIndexAt(
                if (selection.min == selection.max) selection.max
                else (selection.max - 1).coerceAtLeast(selection.min)
            )
            return startIdx..endIdx
        }
    }

    data class InlineImage(
        override val key: String,
        val blockIndex: Int,
        val paragraph: DocBlock.Paragraph,
        val imageRun: TextRun,
    ) : DocumentSegment()

    data class TableBlock(
        override val key: String,
        val blockIndex: Int,
        val table: DocBlock.Table,
    ) : DocumentSegment()

    data class PageBreakBlock(
        override val key: String,
        val blockIndex: Int,
        val breakBlock: DocBlock.PageBreak,
    ) : DocumentSegment()
}

data class OutlineEntry(
    val blockId: String,
    val segmentKey: String,
    val charOffsetInSegment: Int,
    val title: String,
    val style: ParagraphStyle,
)

fun DocBlock.Paragraph.textRunsOnly(): List<TextRun> =
    runs.filter { it.embeddedImagePath == null && !it.isPageBreak }

fun DocBlock.Paragraph.textOnly(): String =
    textRunsOnly().joinToString("") { it.text }

object UnifiedDocumentEngine {

    /**
     * Converts flat [blocks] into continuous Google Docs flow segments.
     * Caps each TextFlow chunk at [maxParagraphsPerFlow] paragraphs and [maxCharsPerFlow] chars
     * so even 200+ page documents render and edit at 60/120 fps in LazyColumn without OOM/ANR.
     */
    fun segmentize(
        blocks: List<DocBlock>,
        maxParagraphsPerFlow: Int = 18,
        maxCharsPerFlow: Int = 2400,
    ): List<DocumentSegment> {
        val segments = mutableListOf<DocumentSegment>()
        val pendingIndices = mutableListOf<Int>()
        val pendingParagraphs = mutableListOf<DocBlock.Paragraph>()
        var pendingChars = 0

        var chunkCounter = 0

        val usedKeys = HashSet<String>()

        fun flushTextFlow() {
            if (pendingParagraphs.isNotEmpty()) {
                val firstId = pendingParagraphs.first().id
                val cIdx = chunkCounter++
                var key = "flow_${cIdx}_$firstId"
                if (!usedKeys.add(key)) {
                    key = "flow_${cIdx}_${firstId}_${UUID.randomUUID().toString().take(6)}"
                    usedKeys.add(key)
                }
                segments.add(
                    DocumentSegment.TextFlow(
                        key = key,
                        blockIndices = pendingIndices.toList(),
                        paragraphs = pendingParagraphs.toList(),
                    )
                )
                pendingIndices.clear()
                pendingParagraphs.clear()
                pendingChars = 0
            }
        }

        blocks.forEachIndexed { idx, block ->
            when (block) {
                is DocBlock.Paragraph -> {
                    val imgRuns = block.runs.filter { it.embeddedImagePath != null }
                    if (imgRuns.isEmpty()) {
                        val len = block.textOnly().length + 1
                        if (pendingParagraphs.isNotEmpty() &&
                            (pendingParagraphs.size >= maxParagraphsPerFlow ||
                                (pendingChars + len > maxCharsPerFlow))
                        ) {
                            flushTextFlow()
                        }
                        pendingIndices.add(idx)
                        pendingParagraphs.add(block)
                        pendingChars += len
                    } else {
                        flushTextFlow()
                        imgRuns.forEachIndexed { iIdx, img ->
                            segments.add(
                                DocumentSegment.InlineImage(
                                    key = "img_${idx}_${block.id}_$iIdx",
                                    blockIndex = idx,
                                    paragraph = block,
                                    imageRun = img,
                                )
                            )
                        }
                        if (block.textOnly().isNotEmpty()) {
                            pendingIndices.add(idx)
                            pendingParagraphs.add(block)
                        }
                    }
                }
                is DocBlock.Table -> {
                    flushTextFlow()
                    segments.add(DocumentSegment.TableBlock("tbl_${idx}_${block.id}", idx, block))
                }
                is DocBlock.PageBreak -> {
                    flushTextFlow()
                    segments.add(DocumentSegment.PageBreakBlock("brk_${idx}_${block.id}", idx, block))
                }
            }
        }
        flushTextFlow()
        return segments
    }

    /**
     * Segmentizes only a specific list of `(originalBlockIndex, DocBlock)` entries (used by DocumentPaginator
     * so each printed page contains its own fast, editable flow chunks!).
     */
    fun segmentizeIndexed(
        indexedBlocks: List<Pair<Int, DocBlock>>,
        maxParagraphsPerFlow: Int = 18,
        maxCharsPerFlow: Int = 2400,
    ): List<DocumentSegment> {
        val segments = mutableListOf<DocumentSegment>()
        val pendingIndices = mutableListOf<Int>()
        val pendingParagraphs = mutableListOf<DocBlock.Paragraph>()
        var pendingChars = 0

        var chunkCounter = 0

        val usedKeys = HashSet<String>()

        fun flushTextFlow() {
            if (pendingParagraphs.isNotEmpty()) {
                val firstId = pendingParagraphs.first().id
                val cIdx = chunkCounter++
                var key = "flow_${cIdx}_$firstId"
                if (!usedKeys.add(key)) {
                    key = "flow_${cIdx}_${firstId}_${UUID.randomUUID().toString().take(6)}"
                    usedKeys.add(key)
                }
                segments.add(
                    DocumentSegment.TextFlow(
                        key = key,
                        blockIndices = pendingIndices.toList(),
                        paragraphs = pendingParagraphs.toList(),
                    )
                )
                pendingIndices.clear()
                pendingParagraphs.clear()
                pendingChars = 0
            }
        }

        indexedBlocks.forEach { (idx, block) ->
            when (block) {
                is DocBlock.Paragraph -> {
                    val imgRuns = block.runs.filter { it.embeddedImagePath != null }
                    if (imgRuns.isEmpty()) {
                        val len = block.textOnly().length + 1
                        if (pendingParagraphs.isNotEmpty() &&
                            (pendingParagraphs.size >= maxParagraphsPerFlow ||
                                (pendingChars + len > maxCharsPerFlow))
                        ) {
                            flushTextFlow()
                        }
                        pendingIndices.add(idx)
                        pendingParagraphs.add(block)
                        pendingChars += len
                    } else {
                        flushTextFlow()
                        imgRuns.forEachIndexed { iIdx, img ->
                            segments.add(
                                DocumentSegment.InlineImage(
                                    key = "img_${idx}_${block.id}_$iIdx",
                                    blockIndex = idx,
                                    paragraph = block,
                                    imageRun = img,
                                )
                            )
                        }
                        if (block.textOnly().isNotEmpty()) {
                            pendingIndices.add(idx)
                            pendingParagraphs.add(block)
                            pendingChars += block.textOnly().length + 1
                        }
                    }
                }
                is DocBlock.Table -> {
                    flushTextFlow()
                    segments.add(DocumentSegment.TableBlock("tbl_${idx}_${block.id}", idx, block))
                }
                is DocBlock.PageBreak -> {
                    flushTextFlow()
                    segments.add(DocumentSegment.PageBreakBlock("brk_${idx}_${block.id}", idx, block))
                }
            }
        }
        flushTextFlow()
        return segments
    }

    fun extractOutline(blocks: List<DocBlock>): List<OutlineEntry> {
        val segments = segmentize(blocks)
        val out = mutableListOf<OutlineEntry>()
        segments.forEach { seg ->
            if (seg is DocumentSegment.TextFlow) {
                seg.paragraphs.forEachIndexed { pIdx, p ->
                    val isHeading = p.style in listOf(
                        ParagraphStyle.TITLE,
                        ParagraphStyle.SUBTITLE,
                        ParagraphStyle.HEADING_1,
                        ParagraphStyle.HEADING_2,
                        ParagraphStyle.HEADING_3,
                    )
                    val title = p.textOnly().trim()
                    if (isHeading && title.isNotEmpty()) {
                        val range = seg.paragraphRanges.getOrNull(pIdx)
                        out.add(
                            OutlineEntry(
                                blockId = p.id,
                                segmentKey = seg.key,
                                charOffsetInSegment = range?.first ?: 0,
                                title = title,
                                style = p.style,
                            )
                        )
                    }
                }
            }
        }
        return out
    }

    /**
     * Applies any continuous edit inside a [DocumentSegment.TextFlow] back into [doc.blocks]:
     * - Typing / deleting inside a paragraph updates only the touched run (preserves all formatting).
     * - Pressing Enter splits into real DocBlock.Paragraphs and auto-continues Bullet/Numbered lists.
     * - Pressing Backspace across a newline merges paragraphs cleanly preserving runs on both sides.
     * - Pasting multi-line text splits lines cleanly into formatted paragraphs.
     */
    fun applyFlowEdit(
        doc: DocxDocumentModel,
        flow: DocumentSegment.TextFlow,
        newText: String,
    ): DocxDocumentModel {
        val oldText = flow.combinedText
        if (oldText == newText) return doc
        if (flow.paragraphs.isEmpty() || flow.blockIndices.isEmpty()) return doc

        // Flatten all old runs with their owning paragraph index so formatting follows text accurately
        data class IndexedCharStyle(
            val runTemplate: TextRun,
        )

        val charStyles = ArrayList<IndexedCharStyle>(oldText.length)
        val oldParagraphMeta = flow.paragraphs
        val oldLineBoundaries = mutableListOf<Int>() // indices in oldText where '\n' separates paragraphs

        flow.paragraphs.forEachIndexed { pIdx, p ->
            if (pIdx > 0) {
                oldLineBoundaries.add(charStyles.size)
                val sepTemplate = p.textRunsOnly().firstOrNull() ?: TextRun(fontFamily = doc.lastKnownDefaultFont)
                charStyles.add(IndexedCharStyle(sepTemplate))
            }
            val tRuns = p.textRunsOnly()
            if (tRuns.isEmpty()) {
                // Nothing to append
            } else {
                tRuns.forEach { r ->
                    val tpl = r.copy(text = "")
                    repeat(r.text.length) {
                        charStyles.add(IndexedCharStyle(tpl))
                    }
                }
            }
        }

        // Longest common prefix & suffix diff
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

        // Determine style inherited by newly inserted characters
        val inheritTemplate = when {
            prefix > 0 && prefix - 1 < charStyles.size && oldText[prefix - 1] != '\n' ->
                charStyles[prefix - 1].runTemplate
            prefix < charStyles.size -> charStyles[prefix].runTemplate
            oldParagraphMeta.isNotEmpty() -> {
                val lastP = oldParagraphMeta.last()
                lastP.textRunsOnly().lastOrNull()?.copy(text = "")
                    ?: TextRun(text = "", fontFamily = doc.lastKnownDefaultFont)
            }
            else -> TextRun(text = "", fontFamily = doc.lastKnownDefaultFont)
        }

        // Determine which old paragraph each character in newText belongs to (for metadata inheritance)
        val oldParaIndexPerOldChar = IntArray(oldText.length)
        var curP = 0
        for (i in oldText.indices) {
            oldParaIndexPerOldChar[i] = curP
            if (oldText[i] == '\n') curP++
        }

        val insertedLen = newSuffix - prefix
        val newStyles = ArrayList<TextRun>(newText.length)
        val newParaSource = IntArray(newText.length)

        val originParaForInsert = when {
            prefix > 0 && prefix - 1 < oldParaIndexPerOldChar.size -> oldParaIndexPerOldChar[prefix - 1]
            prefix < oldParaIndexPerOldChar.size -> oldParaIndexPerOldChar[prefix]
            else -> (oldParagraphMeta.lastIndex).coerceAtLeast(0)
        }

        for (i in 0 until prefix) {
            newStyles.add(charStyles[i].runTemplate)
            newParaSource[i] = oldParaIndexPerOldChar[i]
        }
        for (i in 0 until insertedLen) {
            newStyles.add(inheritTemplate)
            newParaSource[prefix + i] = originParaForInsert
        }
        for (i in oldSuffix until oldText.length) {
            newStyles.add(charStyles[i].runTemplate)
            newParaSource[prefix + insertedLen + (i - oldSuffix)] = oldParaIndexPerOldChar[i]
        }

        // Check if user hit Enter on an empty bullet/numbered line -> auto-exit list!
        val isSingleNewlineInsert = insertedLen == 1 && oldSuffix == prefix && newText[prefix] == '\n'

        // Reconstruct DocBlock.Paragraphs split by '\n'
        val rebuilt = mutableListOf<DocBlock.Paragraph>()
        val usedMetaIndices = mutableSetOf<Int>()
        var lineStart = 0
        var lineIdx = 0

        while (lineStart <= newText.length) {
            val nlPos = newText.indexOf('\n', lineStart)
            val lineEnd = if (nlPos == -1) newText.length else nlPos
            val lineText = newText.substring(lineStart, lineEnd)

            // Inherit paragraph metadata from the first char on this line (or previous line on fresh Enter)
            val sourceMetaIdx = when {
                lineEnd > lineStart -> newParaSource[lineStart]
                lineStart > 0 && lineStart - 1 < newParaSource.size -> newParaSource[lineStart - 1]
                lineIdx < oldParagraphMeta.size -> lineIdx
                else -> oldParagraphMeta.lastIndex
            }.coerceIn(0, oldParagraphMeta.lastIndex.coerceAtLeast(0))

            val baseMeta = oldParagraphMeta[sourceMetaIdx]
            val isFreshSplit = !usedMetaIndices.add(sourceMetaIdx)

            // Build merged TextRuns for this line
            val lineRuns = mutableListOf<TextRun>()
            var runStart = lineStart
            while (runStart < lineEnd) {
                val style = newStyles[runStart]
                var runEnd = runStart + 1
                while (runEnd < lineEnd && sameRunStyle(newStyles[runEnd], style)) {
                    runEnd++
                }
                lineRuns.add(
                    style.copy(
                        id = UUID.randomUUID().toString(),
                        text = newText.substring(runStart, runEnd),
                    )
                )
                runStart = runEnd
            }

            // Preserve any embedded image runs attached to the original non-split paragraph
            val preservedImages = if (!isFreshSplit) {
                baseMeta.runs.filter { it.embeddedImagePath != null || it.isPageBreak }
            } else emptyList()

            val finalRuns = if (lineRuns.isEmpty()) {
                listOf(
                    (baseMeta.textRunsOnly().firstOrNull() ?: TextRun(fontFamily = doc.lastKnownDefaultFont))
                        .copy(id = UUID.randomUUID().toString(), text = "")
                ) + preservedImages
            } else {
                lineRuns + preservedImages
            }

            // Auto-continue list on Enter, or exit list if previous line was empty bullet/number
            val newListType = if (isFreshSplit && isSingleNewlineInsert) {
                val prevLineText = rebuilt.lastOrNull()?.textOnly().orEmpty()
                if (prevLineText.isEmpty() && baseMeta.listType != ListType.NONE) {
                    // Exit list cleanly on double-Enter
                    rebuilt[rebuilt.lastIndex] = rebuilt.last().copy(listType = ListType.NONE)
                    ListType.NONE
                } else {
                    baseMeta.listType
                }
            } else {
                baseMeta.listType
            }

            // When splitting a Heading with Enter at the end of line, switch new empty line to Normal
            val newStyle = if (isFreshSplit && lineText.isEmpty() &&
                baseMeta.style in listOf(
                    ParagraphStyle.TITLE,
                    ParagraphStyle.SUBTITLE,
                    ParagraphStyle.HEADING_1,
                    ParagraphStyle.HEADING_2,
                    ParagraphStyle.HEADING_3,
                )
            ) {
                ParagraphStyle.NORMAL
            } else {
                baseMeta.style
            }

            rebuilt.add(
                baseMeta.copy(
                    id = if (!isFreshSplit) baseMeta.id else UUID.randomUUID().toString(),
                    runs = finalRuns,
                    style = newStyle,
                    listType = newListType,
                    isChecked = if (isFreshSplit) false else baseMeta.isChecked,
                    shadingHex = if (isFreshSplit && newStyle == ParagraphStyle.NORMAL) null else baseMeta.shadingHex,
                    hasBottomBorder = if (isFreshSplit) false else baseMeta.hasBottomBorder,
                    hasStartAccentBorder = if (isFreshSplit && newStyle == ParagraphStyle.NORMAL) false else baseMeta.hasStartAccentBorder,
                )
            )

            if (nlPos == -1) break
            lineStart = nlPos + 1
            lineIdx++
        }

        // Replace ONLY the slice of blocks owned by this flow (preserving tables/images elsewhere!)
        val mutableBlocks = doc.blocks.toMutableList()
        if (flow.blockIndices.isEmpty()) return doc
        val firstBlockIdx = flow.blockIndices.first().coerceIn(0, mutableBlocks.size)
        val lastBlockIdx = flow.blockIndices.last().coerceIn(firstBlockIdx, (mutableBlocks.size - 1).coerceAtLeast(firstBlockIdx))
        val before = if (firstBlockIdx > 0) mutableBlocks.subList(0, firstBlockIdx).toList() else emptyList()
        val after = if (mutableBlocks.isNotEmpty() && lastBlockIdx + 1 < mutableBlocks.size) {
            mutableBlocks.subList(lastBlockIdx + 1, mutableBlocks.size).toList()
        } else emptyList()
        return doc.copy(blocks = before + rebuilt + after)
    }

    /**
     * Patches a single [DocumentSegment.TextFlow] in-place after an edit without waiting for full
     * document re-pagination, keeping `segments` and `pages` 100% synchronized with `doc.blocks`.
     * Returns null if structural boundaries shifted and a full recompute is required.
     */
    fun applyFlowEditReturningFlow(
        doc: DocxDocumentModel,
        flow: DocumentSegment.TextFlow,
        newText: String,
    ): Pair<DocxDocumentModel, DocumentSegment.TextFlow?> {
        val updatedDoc = applyFlowEdit(doc, flow, newText)
        if (updatedDoc === doc) return doc to flow
        val deltaBlocks = updatedDoc.blocks.size - doc.blocks.size
        val firstIdx = flow.blockIndices.firstOrNull() ?: return updatedDoc to null
        val newCount = flow.blockIndices.size + deltaBlocks
        if (newCount <= 0 || firstIdx < 0 || firstIdx + newCount > updatedDoc.blocks.size) {
            return updatedDoc to null
        }
        val newIndices = (firstIdx until (firstIdx + newCount)).toList()
        val newParagraphs = newIndices.mapNotNull { updatedDoc.blocks.getOrNull(it) as? DocBlock.Paragraph }
        if (newParagraphs.size != newCount) {
            return updatedDoc to null
        }
        val updatedFlow = DocumentSegment.TextFlow(
            key = flow.key,
            blockIndices = newIndices,
            paragraphs = newParagraphs,
        )
        return updatedDoc to updatedFlow
    }

    /**
     * Applies a run-level formatting transform across a character range inside a [DocumentSegment.TextFlow]
     * (supports single words, partial sentences, AND multi-paragraph selections!).
     */
    fun applyRunTransformInFlow(
        doc: DocxDocumentModel,
        flow: DocumentSegment.TextFlow,
        selection: TextRange,
        transform: (TextRun) -> TextRun,
    ): DocxDocumentModel {
        val hasRange = selection.min != selection.max
        val mutableBlocks = doc.blocks.toMutableList()

        if (!hasRange) {
            // Apply to the entire paragraph containing the cursor
            val pIdx = flow.paragraphIndexAt(selection.start)
            val blockIdx = flow.blockIndices.getOrNull(pIdx) ?: return doc
            val p = mutableBlocks.getOrNull(blockIdx) as? DocBlock.Paragraph ?: return doc
            mutableBlocks[blockIdx] = p.copy(
                runs = p.runs.map { r ->
                    if (r.embeddedImagePath == null && !r.isPageBreak) transform(r) else r
                }
            )
            return doc.copy(blocks = mutableBlocks)
        }

        // Apply only to exact character slices inside [selection.min, selection.max)
        flow.paragraphs.forEachIndexed { pIdx, p ->
            val pRange = flow.paragraphRanges.getOrNull(pIdx) ?: return@forEachIndexed
            val overlapStart = maxOf(selection.min, pRange.first)
            val overlapEnd = minOf(selection.max, pRange.last + 1)
            if (overlapStart >= overlapEnd) return@forEachIndexed

            val localStart = (overlapStart - pRange.first).coerceAtLeast(0)
            val localEnd = (overlapEnd - pRange.first).coerceAtLeast(localStart)
            val blockIdx = flow.blockIndices.getOrNull(pIdx) ?: return@forEachIndexed
            if (blockIdx !in mutableBlocks.indices) return@forEachIndexed
            mutableBlocks[blockIdx] = p.copy(
                runs = transformRunsSlice(p.runs, localStart, localEnd, transform)
            )
        }
        return doc.copy(blocks = mutableBlocks)
    }

    fun applyParagraphTransformInFlow(
        doc: DocxDocumentModel,
        flow: DocumentSegment.TextFlow,
        selection: TextRange,
        transform: (DocBlock.Paragraph) -> DocBlock.Paragraph,
    ): DocxDocumentModel {
        val touched = flow.touchedParagraphIndices(selection)
        val mutableBlocks = doc.blocks.toMutableList()
        for (pIdx in touched) {
            val blockIdx = flow.blockIndices.getOrNull(pIdx) ?: continue
            if (blockIdx !in mutableBlocks.indices) continue
            val p = mutableBlocks[blockIdx] as? DocBlock.Paragraph ?: continue
            mutableBlocks[blockIdx] = transform(p)
        }
        return doc.copy(blocks = mutableBlocks)
    }

    private fun transformRunsSlice(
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
                val ls = (startOffset - runStart).coerceIn(0, run.text.length)
                val le = (endOffset - runStart).coerceIn(0, run.text.length)
                if (ls > 0) out.add(run.copy(id = UUID.randomUUID().toString(), text = run.text.substring(0, ls)))
                if (le > ls) {
                    out.add(transform(run.copy(id = UUID.randomUUID().toString(), text = run.text.substring(ls, le))))
                }
                if (le < run.text.length) out.add(run.copy(id = UUID.randomUUID().toString(), text = run.text.substring(le)))
            }
        }
        return out.ifEmpty { runs }
    }

    private fun sameRunStyle(a: TextRun, b: TextRun): Boolean =
        a.fontFamily == b.fontFamily &&
            a.fontSizePt == b.fontSizePt &&
            a.isBold == b.isBold &&
            a.isItalic == b.isItalic &&
            a.isUnderline == b.isUnderline &&
            a.isStrikethrough == b.isStrikethrough &&
            a.isSubscript == b.isSubscript &&
            a.isSuperscript == b.isSuperscript &&
            a.textColorHex == b.textColorHex &&
            a.highlightColorHex == b.highlightColorHex &&
            a.linkUrl == b.linkUrl

    data class FindMatchRef(
        val blockIndex: Int,
        val startOffset: Int,
        val endOffset: Int,
        val isTableCell: Boolean = false,
        val tableId: String? = null,
        val rowIndex: Int = -1,
        val colIndex: Int = -1,
    )

    fun findAllMatches(
        blocks: List<DocBlock>,
        query: String,
        matchCase: Boolean,
    ): List<FindMatchRef> {
        if (query.isEmpty()) return emptyList()
        val out = mutableListOf<FindMatchRef>()
        blocks.forEachIndexed { bIdx, block ->
            when (block) {
                is DocBlock.Paragraph -> {
                    val txt = block.textOnly()
                    var start = 0
                    while (true) {
                        val found = txt.indexOf(query, start, ignoreCase = !matchCase)
                        if (found < 0) break
                        out.add(FindMatchRef(bIdx, found, found + query.length))
                        start = found + query.length
                    }
                }
                is DocBlock.Table -> {
                    block.rows.forEachIndexed { rIdx, row ->
                        row.cells.forEachIndexed { cIdx, cell ->
                            val txt = cell.plainText
                            var start = 0
                            while (true) {
                                val found = txt.indexOf(query, start, ignoreCase = !matchCase)
                                if (found < 0) break
                                out.add(
                                    FindMatchRef(
                                        blockIndex = bIdx,
                                        startOffset = found,
                                        endOffset = found + query.length,
                                        isTableCell = true,
                                        tableId = block.id,
                                        rowIndex = rIdx,
                                        colIndex = cIdx,
                                    )
                                )
                                start = found + query.length
                            }
                        }
                    }
                }
                is DocBlock.PageBreak -> {}
            }
        }
        return out
    }
}
