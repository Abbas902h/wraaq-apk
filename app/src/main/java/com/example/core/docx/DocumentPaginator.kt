package com.example.core.docx

import kotlin.math.ceil

/**
 * Represents one discrete printed paper sheet (A4 / Letter / A5) matching Google Docs Print Layout.
 * Each page holds its own lightweight, chunked editable segments so LazyColumn only composes the
 * visible page(s) even for 200+ page documents!
 */
data class PaginatedPage(
    val pageNumber: Int,
    val totalPages: Int,
    val blockRange: IntRange,
    val segments: List<DocumentSegment>,
    val listNumberOffsetByBlockId: Map<String, Int>,
)

/**
 * Deterministic, fast pure-Kotlin paginator that splits any [DocxDocumentModel] into real paper pages
 * based on `pageSetup` width, height, orientation, and margins — honoring explicit page breaks,
 * `hasPageBreakBefore`, wrapped Arabic/Latin line estimates, images, and tables.
 */
object DocumentPaginator {

    fun paginate(doc: DocxDocumentModel): List<PaginatedPage> {
        val ps = doc.pageSetup
        val pageWidthPt = ps.effectiveWidthPt.coerceAtLeast(200f)
        val pageHeightPt = ps.effectiveHeightPt.coerceAtLeast(280f)
        val marginH = (ps.marginLeftPt + ps.marginRightPt).coerceIn(36f, pageWidthPt * 0.65f)
        val marginV = (ps.marginTopPt + ps.marginBottomPt).coerceIn(48f, pageHeightPt * 0.55f)
        val usableWidthPt = (pageWidthPt - marginH).coerceAtLeast(100f)
        val usableHeightPt = (pageHeightPt - marginV).coerceAtLeast(120f)

        val blocks = doc.blocks
        if (blocks.isEmpty()) {
            return listOf(
                PaginatedPage(
                    pageNumber = 1,
                    totalPages = 1,
                    blockRange = 0..0,
                    segments = emptyList(),
                    listNumberOffsetByBlockId = emptyMap(),
                )
            )
        }

        val rawPages = mutableListOf<MutableList<Pair<Int, DocBlock>>>()
        var currentPage = mutableListOf<Pair<Int, DocBlock>>()
        var usedHeight = 0f

        val listOffsets = HashMap<String, Int>()
        var runningListNumber = 0

        fun flushPage() {
            if (currentPage.isNotEmpty()) {
                rawPages.add(currentPage)
                currentPage = mutableListOf()
                usedHeight = 0f
            }
        }

        blocks.forEachIndexed { idx, block ->
            when (block) {
                is DocBlock.PageBreak -> {
                    runningListNumber = 0
                    if (currentPage.isNotEmpty()) {
                        flushPage()
                    } else {
                        // Empty page followed by explicit break: still emit blank page slot
                        rawPages.add(mutableListOf(idx to block))
                    }
                }

                is DocBlock.Paragraph -> {
                    if (block.listType == ListType.NUMBERED) {
                        runningListNumber++
                        listOffsets[block.id] = runningListNumber
                    } else if (block.listType == ListType.NONE) {
                        runningListNumber = 0
                    }

                    if (block.hasPageBreakBefore && currentPage.isNotEmpty()) {
                        flushPage()
                    }

                    val h = estimateParagraphHeightPt(block, usableWidthPt, usableHeightPt)
                    if (currentPage.isNotEmpty() && usedHeight + h > usableHeightPt) {
                        flushPage()
                    }
                    currentPage.add(idx to block)
                    usedHeight += h
                }

                is DocBlock.Table -> {
                    runningListNumber = 0
                    val h = estimateTableHeightPt(block, usableWidthPt)
                    if (currentPage.isNotEmpty() && usedHeight + h > usableHeightPt) {
                        flushPage()
                    }
                    currentPage.add(idx to block)
                    usedHeight += h
                }
            }
        }
        flushPage()

        if (rawPages.isEmpty()) {
            rawPages.add(mutableListOf())
        }

        val total = rawPages.size
        return rawPages.mapIndexed { pIdx, indexedBlocks ->
            val firstIdx = indexedBlocks.firstOrNull()?.first ?: 0
            val lastIdx = indexedBlocks.lastOrNull()?.first ?: firstIdx
            PaginatedPage(
                pageNumber = pIdx + 1,
                totalPages = total,
                blockRange = firstIdx..lastIdx,
                segments = UnifiedDocumentEngine.segmentizeIndexed(
                    indexedBlocks = indexedBlocks,
                    maxParagraphsPerFlow = 16,
                    maxCharsPerFlow = 2200,
                ),
                listNumberOffsetByBlockId = listOffsets,
            )
        }
    }

    /**
     * Fast line-wrap & height estimator calibrated for Arabic + Latin fonts at 72pt = 1in.
     */
    fun estimateParagraphHeightPt(
        p: DocBlock.Paragraph,
        usableWidthPt: Float,
        usableHeightPt: Float,
    ): Float {
        var total = p.spaceBeforePt + p.spaceAfterPt

        val imgRuns = p.runs.filter { it.embeddedImagePath != null }
        imgRuns.forEach { img ->
            val w = img.imageWidthPt.coerceIn(32f, usableWidthPt)
            val aspect = if (img.imageWidthPt > 0f) img.imageHeightPt / img.imageWidthPt else 0.65f
            val h = (w * aspect).coerceIn(36f, usableHeightPt * 0.78f)
            total += h + 10f
        }

        val text = p.textOnly()
        val fontSize = p.dominantSizePt.coerceIn(8f, 72f)
        val lineHeight = fontSize * p.lineSpacingMultiplier.coerceIn(1.0f, 2.5f) * 1.18f

        if (text.isEmpty() && imgRuns.isEmpty()) {
            return total + lineHeight * 0.85f
        }
        if (text.isNotEmpty()) {
            val extraIndent = p.indentStartPt.coerceAtLeast(0f) +
                (if (p.listType != ListType.NONE) 22f else 0f) +
                (if (p.hasStartAccentBorder || p.shadingHex != null) 14f else 0f)
            val effectiveWidth = (usableWidthPt - extraIndent).coerceAtLeast(80f)
            // Arabic glyphs average ~0.48× fontSize width; Latin ~0.50× fontSize
            val avgCharWidth = fontSize * if (containsArabic(text)) 0.49f else 0.51f
            val charsPerLine = (effectiveWidth / avgCharWidth).coerceAtLeast(10f)

            var lines = 0
            text.split('\n').forEach { segment ->
                lines += if (segment.isEmpty()) 1
                else ceil(segment.length / charsPerLine).toInt().coerceAtLeast(1)
            }
            total += (lines * lineHeight) + (if (p.shadingHex != null) 10f else 0f)
            if (p.hasBottomBorder) total += 8f
        }

        return total
    }

    fun estimateTableHeightPt(table: DocBlock.Table, usableWidthPt: Float): Float {
        val colCount = table.rows.maxOfOrNull { it.cells.size } ?: 1
        val cellWidth = (usableWidthPt / colCount).coerceAtLeast(48f)
        var height = 14f // outer vertical margin
        table.rows.forEach { row ->
            var maxCellH = 24f
            row.cells.forEach { cell ->
                val txt = cell.plainText
                val fontSize = cell.paragraphs.firstOrNull()?.dominantSizePt ?: 12f
                val charsPerLine = (cellWidth / (fontSize * 0.52f)).coerceAtLeast(6f)
                val lines = if (txt.isEmpty()) 1
                else txt.split('\n').sumOf { line ->
                    if (line.isEmpty()) 1 else ceil(line.length / charsPerLine).toInt().coerceAtLeast(1)
                }
                val ch = lines * (fontSize * 1.45f) + 12f
                if (ch > maxCellH) maxCellH = ch
            }
            height += maxCellH
        }
        return height
    }
}
