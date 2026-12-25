package com.example.core.pdf

import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.text.style.AbsoluteSizeSpan
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.MetricAffectingSpan
import android.text.style.StrikethroughSpan
import android.text.style.UnderlineSpan
import com.example.core.docx.DocBlock
import com.example.core.docx.DocxDocumentModel
import com.example.core.docx.ListType
import com.example.core.docx.ParagraphAlignment
import com.example.core.docx.TableCell
import com.example.core.font.FontManager
import com.example.core.font.ResolvedFont
import java.io.ByteArrayOutputStream
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * High-fidelity PDF exporter using Android's native Skia PdfDocument + HarfBuzz StaticLayout.
 * - Renders in exact PDF points (72 pt = 1 inch, matching OOXML twips / 20).
 * - Embeds custom imported TTF/OTF/converted-WOFF/WOFF2 typefaces directly with full Arabic shaping.
 * - Preserves page setup, margins, RTL/LTR direction, multi-run formatting, shading, borders,
 *   lists, tables, embedded images, and page breaks.
 */
object PdfExporter {

    private class CustomTypefaceSpan(
        private val typeface: Typeface,
        private val isBold: Boolean,
        private val isItalic: Boolean,
    ) : MetricAffectingSpan() {
        override fun updateDrawState(tp: TextPaint) = apply(tp)
        override fun updateMeasureState(tp: TextPaint) = apply(tp)

        private fun apply(tp: TextPaint) {
            tp.typeface = typeface
            // Enable faux bold/italic gracefully when a custom font ships only Regular weight.
            if (isBold && !typeface.isBold) {
                tp.isFakeBoldText = true
            }
            if (isItalic && !typeface.isItalic) {
                tp.textSkewX = -0.22f
            }
        }
    }

    data class PdfExportOptions(
        val includePageNumbers: Boolean = true,
        val overridePageWidthPt: Float? = null,
        val overridePageHeightPt: Float? = null,
    )

    fun export(
        doc: DocxDocumentModel,
        fontManager: FontManager,
        availableFonts: List<ResolvedFont>,
        options: PdfExportOptions = PdfExportOptions(),
    ): ByteArray {
        val ps = doc.pageSetup
        val pageWidthPt = (options.overridePageWidthPt ?: ps.effectiveWidthPt).roundToInt().coerceAtLeast(200)
        val pageHeightPt = (options.overridePageHeightPt ?: ps.effectiveHeightPt).roundToInt().coerceAtLeast(280)
        val marginLeft = ps.marginLeftPt.coerceIn(18f, pageWidthPt * 0.35f)
        val marginRight = ps.marginRightPt.coerceIn(18f, pageWidthPt * 0.35f)
        val marginTop = ps.marginTopPt.coerceIn(20f, pageHeightPt * 0.3f)
        val marginBottom = ps.marginBottomPt.coerceIn(24f, pageHeightPt * 0.3f)
        val contentWidth = (pageWidthPt - marginLeft - marginRight).coerceAtLeast(100f)
        val contentBottom = pageHeightPt - marginBottom

        val pdf = PdfDocument()
        var pageNumber = 1
        var currentPage = pdf.startPage(
            PdfDocument.PageInfo.Builder(pageWidthPt, pageHeightPt, pageNumber).create()
        )
        var canvas = currentPage.canvas
        val pageTintColor = parseHexColor(ps.pageColorHex, Color.WHITE)
        canvas.drawColor(pageTintColor)
        var cursorY = marginTop

        val pageNumPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 9.5f
            color = Color.parseColor("#6B767B")
            typeface = fontManager.getTypeface(doc.lastKnownDefaultFont, availableFonts)
            textAlign = Paint.Align.CENTER
        }
        val headerFooterPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 9f
            color = Color.parseColor("#6B767B")
            typeface = fontManager.getTypeface(doc.lastKnownDefaultFont, availableFonts)
            textAlign = if (ps.rtlSection) Paint.Align.RIGHT else Paint.Align.LEFT
        }

        fun drawHeaderOnCurrentPage() {
            if (ps.headerText.isNotBlank()) {
                val x = if (ps.rtlSection) pageWidthPt - marginRight else marginLeft
                canvas.drawText(ps.headerText, x, (marginTop * 0.58f).coerceAtLeast(14f), headerFooterPaint)
            }
        }

        fun drawFooterOnCurrentPage() {
            val footerY = pageHeightPt - (marginBottom * 0.42f)
            if (ps.footerText.isNotBlank()) {
                val x = if (ps.rtlSection) pageWidthPt - marginRight else marginLeft
                canvas.drawText(ps.footerText, x, footerY, headerFooterPaint)
            }
            if (options.includePageNumbers && ps.showPageNumbers) {
                canvas.drawText("$pageNumber", pageWidthPt / 2f, footerY, pageNumPaint)
            }
        }

        drawHeaderOnCurrentPage()

        fun finishCurrentPageAndStartNew() {
            drawFooterOnCurrentPage()
            pdf.finishPage(currentPage)
            pageNumber++
            currentPage = pdf.startPage(
                PdfDocument.PageInfo.Builder(pageWidthPt, pageHeightPt, pageNumber).create()
            )
            canvas = currentPage.canvas
            canvas.drawColor(pageTintColor)
            drawHeaderOnCurrentPage()
            cursorY = marginTop
        }

        fun ensureSpace(neededHeight: Float) {
            if (cursorY + neededHeight > contentBottom && cursorY > marginTop + 8f) {
                finishCurrentPageAndStartNew()
            }
        }

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
        }
        val basePaint = TextPaint(Paint.ANTI_ALIAS_FLAG)

        var listCounter = 0

        doc.blocks.forEachIndexed { idx, block ->
            when (block) {
                is DocBlock.PageBreak -> {
                    listCounter = 0
                    finishCurrentPageAndStartNew()
                }

                is DocBlock.Paragraph -> {
                    if (block.hasPageBreakBefore && idx > 0 && cursorY > marginTop + 8f) {
                        finishCurrentPageAndStartNew()
                    }

                    if (block.listType == ListType.NUMBERED) {
                        listCounter++
                    } else if (block.listType == ListType.NONE) {
                        listCounter = 0
                    }

                    cursorY += block.spaceBeforePt

                    // Handle inline images + page breaks + text runs cleanly
                    val textRuns = block.runs.filter { it.embeddedImagePath == null && !it.isPageBreak }
                    val imageRuns = block.runs.filter { it.embeddedImagePath != null }

                    if (block.runs.any { it.isPageBreak } && cursorY > marginTop + 8f) {
                        finishCurrentPageAndStartNew()
                    }

                    // Render paragraph text if non-empty or empty spacing paragraph
                    val listPrefix = when (block.listType) {
                        ListType.BULLET -> "•  "
                        ListType.NUMBERED -> "$listCounter.  "
                        ListType.CHECKLIST -> if (block.isChecked) "☑  " else "☐  "
                        ListType.NONE -> ""
                    }
                    val hasVisibleText = textRuns.any { it.text.isNotEmpty() } || listPrefix.isNotEmpty()

                    if (hasVisibleText) {
                        val ssb = SpannableStringBuilder()
                        val firstRun = textRuns.firstOrNull()
                        if (listPrefix.isNotEmpty()) {
                            ssb.append(listPrefix)
                            val tf = fontManager.getTypeface(firstRun?.fontFamily, availableFonts)
                            ssb.setSpan(
                                CustomTypefaceSpan(tf, isBold = true, isItalic = false),
                                0, listPrefix.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                            )
                            ssb.setSpan(
                                AbsoluteSizeSpan(((firstRun?.fontSizePt ?: 14f)).roundToInt(), false),
                                0, listPrefix.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                            )
                            ssb.setSpan(
                                ForegroundColorSpan(parseHexColor("1B4D5C", Color.BLACK)),
                                0, listPrefix.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                            )
                        }

                        textRuns.forEach { run ->
                            if (run.text.isEmpty()) return@forEach
                            val start = ssb.length
                            ssb.append(run.text)
                            val end = ssb.length
                            val tf = fontManager.getTypeface(run.fontFamily, availableFonts)
                            ssb.setSpan(
                                CustomTypefaceSpan(tf, run.isBold, run.isItalic),
                                start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                            )
                            ssb.setSpan(
                                AbsoluteSizeSpan(run.fontSizePt.roundToInt().coerceAtLeast(6), false),
                                start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                            )
                            ssb.setSpan(
                                ForegroundColorSpan(
                                    if (!run.linkUrl.isNullOrBlank()) Color.parseColor("#1B4D5C")
                                    else parseHexColor(run.textColorHex, Color.BLACK)
                                ),
                                start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                            )
                            run.highlightColorHex?.let { hl ->
                                ssb.setSpan(
                                    BackgroundColorSpan(parseHexColor(hl, Color.YELLOW)),
                                    start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                                )
                            }
                            if (run.isUnderline || !run.linkUrl.isNullOrBlank()) {
                                ssb.setSpan(UnderlineSpan(), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            }
                            if (run.isStrikethrough || (block.listType == ListType.CHECKLIST && block.isChecked)) {
                                ssb.setSpan(StrikethroughSpan(), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            }
                            if (run.isSubscript) {
                                ssb.setSpan(android.text.style.SubscriptSpan(), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            } else if (run.isSuperscript) {
                                ssb.setSpan(android.text.style.SuperscriptSpan(), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            }
                        }

                        val indentPx = block.indentStartPt + (block.listLevel * 14f)
                        val extraSidePad = if (block.shadingHex != null || block.hasStartAccentBorder) 8f else 0f
                        val layoutWidth = (contentWidth - indentPx - extraSidePad * 2f).roundToInt().coerceAtLeast(40)
                        val align = toLayoutAlignment(block.alignment, block.isRtl)
                        val dir = if (block.isRtl) TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR

                        val staticLayout = StaticLayout.Builder
                            .obtain(ssb, 0, ssb.length, basePaint, layoutWidth)
                            .setAlignment(align)
                            .setTextDirection(dir)
                            .setLineSpacing(0f, block.lineSpacingMultiplier.coerceIn(1.0f, 2.5f))
                            .setIncludePad(true)
                            .apply {
                                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O &&
                                    block.alignment == ParagraphAlignment.JUSTIFY
                                ) {
                                    setJustificationMode(Layout.JUSTIFICATION_MODE_INTER_WORD)
                                }
                            }
                            .build()

                        val blockPadV = if (block.shadingHex != null) 6f else 0f
                        val totalH = staticLayout.height + blockPadV * 2f

                        // Paginate line-by-line if paragraph taller than remaining space
                        if (cursorY + totalH > contentBottom && staticLayout.lineCount > 1) {
                            var startLine = 0
                            while (startLine < staticLayout.lineCount) {
                                val remaining = contentBottom - cursorY - blockPadV * 2f
                                if (remaining < 18f) {
                                    finishCurrentPageAndStartNew()
                                    continue
                                }
                                var endLine = startLine
                                val firstLineTop = staticLayout.getLineTop(startLine)
                                while (endLine < staticLayout.lineCount) {
                                    val sliceH = staticLayout.getLineBottom(endLine) - firstLineTop
                                    if (sliceH > remaining && endLine > startLine) break
                                    endLine++
                                }
                                val sliceBottom = staticLayout.getLineBottom(endLine - 1)
                                val sliceH = (sliceBottom - firstLineTop).toFloat()

                                val drawX = if (block.isRtl) marginLeft + extraSidePad
                                else marginLeft + indentPx + extraSidePad

                                if (block.shadingHex != null) {
                                    bgPaint.color = parseHexColor(block.shadingHex, Color.LTGRAY)
                                    canvas.drawRect(
                                        marginLeft, cursorY,
                                        marginLeft + contentWidth, cursorY + sliceH + blockPadV * 2f,
                                        bgPaint,
                                    )
                                }
                                canvas.save()
                                canvas.clipRect(
                                    marginLeft, cursorY + blockPadV,
                                    marginLeft + contentWidth, cursorY + blockPadV + sliceH + 2f
                                )
                                canvas.translate(drawX, cursorY + blockPadV - firstLineTop)
                                staticLayout.draw(canvas)
                                canvas.restore()

                                cursorY += sliceH + blockPadV * 2f
                                startLine = endLine
                                if (startLine < staticLayout.lineCount) {
                                    finishCurrentPageAndStartNew()
                                }
                            }
                        } else {
                            ensureSpace(totalH)
                            val boxTop = cursorY
                            val boxBottom = cursorY + totalH

                            if (block.shadingHex != null) {
                                bgPaint.color = parseHexColor(block.shadingHex, Color.LTGRAY)
                                canvas.drawRect(marginLeft, boxTop, marginLeft + contentWidth, boxBottom, bgPaint)
                            }
                            if (block.hasStartAccentBorder) {
                                borderPaint.color = Color.parseColor("#1B4D5C")
                                borderPaint.strokeWidth = 2.5f
                                val x = if (block.isRtl) marginLeft + contentWidth - 1.5f else marginLeft + 1.5f
                                canvas.drawLine(x, boxTop, x, boxBottom, borderPaint)
                            }

                            val drawX = if (block.isRtl) marginLeft + extraSidePad
                            else marginLeft + indentPx + extraSidePad
                            canvas.save()
                            canvas.translate(drawX, cursorY + blockPadV)
                            staticLayout.draw(canvas)
                            canvas.restore()

                            cursorY += totalH
                        }

                        if (block.hasBottomBorder) {
                            cursorY += 3f
                            borderPaint.color = Color.parseColor("#C8C2B4")
                            borderPaint.strokeWidth = 0.8f
                            canvas.drawLine(marginLeft, cursorY, marginLeft + contentWidth, cursorY, borderPaint)
                            cursorY += 4f
                        }
                    } else if (imageRuns.isEmpty()) {
                        // Preserve blank paragraph spacing faithfully
                        cursorY += (block.dominantSizePt * 0.85f)
                    }

                    // Render embedded images
                    imageRuns.forEach { imgRun ->
                        val bytes = imgRun.embeddedImagePath?.let { doc.getMediaBytes(it) } ?: return@forEach
                        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@forEach
                        val maxW = contentWidth
                        val maxH = (pageHeightPt - marginTop - marginBottom) * 0.78f
                        var targetW = imgRun.imageWidthPt.coerceIn(32f, maxW)
                        var targetH = targetW * (bmp.height.toFloat() / bmp.width.coerceAtLeast(1))
                        if (targetH > maxH) {
                            targetH = maxH
                            targetW = targetH * (bmp.width.toFloat() / bmp.height.coerceAtLeast(1))
                        }
                        ensureSpace(targetH + 6f)
                        val left = when (block.alignment) {
                            ParagraphAlignment.CENTER -> marginLeft + (contentWidth - targetW) / 2f
                            ParagraphAlignment.LEFT -> marginLeft
                            else -> marginLeft + (contentWidth - targetW)
                        }
                        canvas.drawBitmap(
                            bmp,
                            null,
                            RectF(left, cursorY, left + targetW, cursorY + targetH),
                            null,
                        )
                        bmp.recycle()
                        cursorY += targetH + 6f
                    }

                    cursorY += block.spaceAfterPt
                }

                is DocBlock.Table -> {
                    listCounter = 0
                    val colCount = block.rows.maxOfOrNull { it.cells.size } ?: 1
                    val weights = if (block.columnWeights.size == colCount) {
                        block.columnWeights
                    } else {
                        List(colCount) { 1f }
                    }
                    val totalW = weights.sum().coerceAtLeast(1f)
                    val colWidths = weights.map { (it / totalW) * contentWidth }

                    val padH = 6f
                    val padV = 5f
                    borderPaint.color = parseHexColor(block.borderColorHex, Color.parseColor("#C8C2B4"))
                    borderPaint.strokeWidth = 0.65f

                    block.rows.forEach { row ->
                        // Build layouts for each cell to compute row height
                        val cellLayouts = row.cells.mapIndexed { cIdx, cell ->
                            val cw = colWidths.getOrElse(cIdx) { contentWidth / colCount }
                            val innerW = (cw - padH * 2f).roundToInt().coerceAtLeast(24)
                            buildCellLayout(cell, innerW, basePaint, fontManager, availableFonts)
                        }
                        val rowHeight = (cellLayouts.maxOfOrNull { it.height } ?: 16) + padV * 2f
                        ensureSpace(rowHeight + 2f)

                        var cellX = if (block.isRtl) marginLeft + contentWidth else marginLeft
                        row.cells.forEachIndexed { cIdx, cell ->
                            val cw = colWidths.getOrElse(cIdx) { contentWidth / colCount }
                            val left = if (block.isRtl) cellX - cw else cellX
                            val right = left + cw

                            if (cell.shadingHex != null) {
                                bgPaint.color = parseHexColor(cell.shadingHex, Color.LTGRAY)
                                canvas.drawRect(left, cursorY, right, cursorY + rowHeight, bgPaint)
                            } else if (row.isHeader) {
                                bgPaint.color = Color.parseColor("#EAE5DB")
                                canvas.drawRect(left, cursorY, right, cursorY + rowHeight, bgPaint)
                            }

                            canvas.drawRect(left, cursorY, right, cursorY + rowHeight, borderPaint)

                            val layout = cellLayouts[cIdx]
                            canvas.save()
                            canvas.translate(left + padH, cursorY + padV)
                            layout.draw(canvas)
                            canvas.restore()

                            cellX = if (block.isRtl) left else right
                        }
                        cursorY += rowHeight
                    }
                    cursorY += 10f
                }
            }
        }

        drawFooterOnCurrentPage()
        pdf.finishPage(currentPage)

        val out = ByteArrayOutputStream()
        pdf.writeTo(out)
        pdf.close()
        return out.toByteArray()
    }

    private fun buildCellLayout(
        cell: TableCell,
        innerWidth: Int,
        basePaint: TextPaint,
        fontManager: FontManager,
        availableFonts: List<ResolvedFont>,
    ): StaticLayout {
        val ssb = SpannableStringBuilder()
        val firstP = cell.paragraphs.firstOrNull()
        cell.paragraphs.forEachIndexed { pIdx, p ->
            if (pIdx > 0) ssb.append("\n")
            p.runs.forEach { run ->
                val start = ssb.length
                ssb.append(run.text)
                val end = ssb.length
                if (end > start) {
                    val tf = fontManager.getTypeface(run.fontFamily, availableFonts)
                    ssb.setSpan(
                        CustomTypefaceSpan(tf, run.isBold, run.isItalic),
                        start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                    )
                    ssb.setSpan(
                        AbsoluteSizeSpan(run.fontSizePt.roundToInt().coerceAtLeast(6), false),
                        start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                    )
                    ssb.setSpan(
                        ForegroundColorSpan(parseHexColor(run.textColorHex, Color.BLACK)),
                        start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                    )
                    if (run.isUnderline) {
                        ssb.setSpan(UnderlineSpan(), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                }
            }
        }
        val isRtl = firstP?.isRtl ?: true
        val align = toLayoutAlignment(firstP?.alignment ?: ParagraphAlignment.CENTER, isRtl)
        val dir = if (isRtl) TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR
        return StaticLayout.Builder
            .obtain(ssb, 0, ssb.length, basePaint, innerWidth)
            .setAlignment(align)
            .setTextDirection(dir)
            .setLineSpacing(0f, firstP?.lineSpacingMultiplier?.coerceIn(1.0f, 2.0f) ?: 1.2f)
            .setIncludePad(true)
            .build()
    }

    private fun toLayoutAlignment(alignment: ParagraphAlignment, isRtl: Boolean): Layout.Alignment {
        return when (alignment) {
            ParagraphAlignment.CENTER -> Layout.Alignment.ALIGN_CENTER
            ParagraphAlignment.RIGHT -> if (isRtl) Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_OPPOSITE
            ParagraphAlignment.LEFT -> if (isRtl) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL
            ParagraphAlignment.JUSTIFY -> Layout.Alignment.ALIGN_NORMAL
        }
    }

    private fun parseHexColor(hex: String?, fallback: Int): Int {
        if (hex.isNullOrBlank()) return fallback
        val clean = hex.removePrefix("#").trim()
        return runCatching { Color.parseColor("#$clean") }.getOrDefault(fallback)
    }
}
