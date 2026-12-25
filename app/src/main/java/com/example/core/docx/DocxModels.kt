package com.example.core.docx

import java.util.UUID

enum class ParagraphAlignment(val ooxmlValue: String, val labelAr: String) {
    RIGHT("right", "يمين"),
    CENTER("center", "توسيط"),
    LEFT("left", "يسار"),
    JUSTIFY("both", "ضبط"),
}

enum class ParagraphStyle(
    val styleId: String,
    val labelAr: String,
    val defaultSizePt: Float,
    val defaultBold: Boolean = false,
) {
    NORMAL("Normal", "نص عادي", 14f, false),
    TITLE("Title", "عنوان رئيسي", 26f, true),
    SUBTITLE("Subtitle", "عنوان فرعي", 18f, false),
    HEADING_1("Heading1", "عنوان 1", 22f, true),
    HEADING_2("Heading2", "عنوان 2", 18f, true),
    HEADING_3("Heading3", "عنوان 3", 16f, true),
    QUOTE("Quote", "اقتباس", 14f, false),
}

enum class ListType {
    NONE,
    BULLET,
    NUMBERED,
    CHECKLIST,
}

enum class PageSizePreset(val labelAr: String, val widthTwips: Int, val heightTwips: Int) {
    A4("A4", 11906, 16838),
    LETTER("Letter", 12240, 15840),
    A5("A5", 8391, 11906),
}

data class PageSetup(
    val widthTwips: Int = PageSizePreset.A4.widthTwips,
    val heightTwips: Int = PageSizePreset.A4.heightTwips,
    val isLandscape: Boolean = false,
    val marginTopTwips: Int = 1134,    // ~2.0 cm
    val marginBottomTwips: Int = 1134, // ~2.0 cm
    val marginLeftTwips: Int = 1134,   // ~2.0 cm
    val marginRightTwips: Int = 1134,  // ~2.0 cm
    val rtlSection: Boolean = true,
    val headerText: String = "",
    val footerText: String = "",
    val showPageNumbers: Boolean = true,
    val pageColorHex: String = "FFFFFF",
) {
    val effectiveWidthPt: Float
        get() = (if (isLandscape) maxOf(widthTwips, heightTwips) else minOf(widthTwips, heightTwips)) / 20f

    val effectiveHeightPt: Float
        get() = (if (isLandscape) minOf(widthTwips, heightTwips) else maxOf(widthTwips, heightTwips)) / 20f

    val marginTopPt: Float get() = marginTopTwips / 20f
    val marginBottomPt: Float get() = marginBottomTwips / 20f
    val marginLeftPt: Float get() = marginLeftTwips / 20f
    val marginRightPt: Float get() = marginRightTwips / 20f

    val presetLabel: String
        get() {
            val base = PageSizePreset.entries.firstOrNull {
                val minW = minOf(widthTwips, heightTwips)
                val maxH = maxOf(widthTwips, heightTwips)
                kotlin.math.abs(it.widthTwips - minW) < 120 && kotlin.math.abs(it.heightTwips - maxH) < 120
            }?.labelAr ?: "مخصص"
            return if (isLandscape) "$base أفقي" else "$base عمودي"
        }
}

data class TextRun(
    val id: String = UUID.randomUUID().toString(),
    val text: String = "",
    val fontFamily: String = "Cairo",
    val fontSizePt: Float = 14f,
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val isUnderline: Boolean = false,
    val isStrikethrough: Boolean = false,
    val textColorHex: String = "1A2124",      // RRGGBB
    val highlightColorHex: String? = null,    // RRGGBB or null
    val isSubscript: Boolean = false,
    val isSuperscript: Boolean = false,
    val linkUrl: String? = null,
    val hasTabBefore: Boolean = false,
    val hasBreakBefore: Boolean = false,
    val isLineBreakOnly: Boolean = false,
    val isPageBreak: Boolean = false,
    val embeddedImagePath: String? = null,    // e.g. word/media/image1.png
    val imageWidthPt: Float = 260f,
    val imageHeightPt: Float = 160f,
    val originalDrawingXml: String? = null,   // Preserved verbatim on DOCX export
)

sealed class DocBlock {
    abstract val id: String

    data class Paragraph(
        override val id: String = UUID.randomUUID().toString(),
        val runs: List<TextRun> = listOf(TextRun()),
        val style: ParagraphStyle = ParagraphStyle.NORMAL,
        val alignment: ParagraphAlignment = ParagraphAlignment.RIGHT,
        val isRtl: Boolean = true,
        val listType: ListType = ListType.NONE,
        val listLevel: Int = 0,
        val isChecked: Boolean = false,
        val lineSpacingMultiplier: Float = 1.35f,
        val spaceBeforePt: Float = 0f,
        val spaceAfterPt: Float = 6f,
        val indentStartPt: Float = 0f,
        val shadingHex: String? = null,
        val hasBottomBorder: Boolean = false,
        val hasStartAccentBorder: Boolean = false,
        val hasPageBreakBefore: Boolean = false,
    ) : DocBlock() {
        val plainText: String get() = runs.joinToString("") { it.text }

        val dominantFont: String
            get() = runs.firstOrNull { it.text.isNotBlank() }?.fontFamily
                ?: runs.firstOrNull()?.fontFamily
                ?: "Cairo"

        val dominantSizePt: Float
            get() = runs.firstOrNull { it.text.isNotBlank() }?.fontSizePt
                ?: runs.firstOrNull()?.fontSizePt
                ?: style.defaultSizePt
    }

    data class Table(
        override val id: String = UUID.randomUUID().toString(),
        val rows: List<TableRow>,
        val isRtl: Boolean = true,
        val borderColorHex: String = "C8C2B4",
        val columnWeights: List<Float> = emptyList(),
    ) : DocBlock()

    data class PageBreak(
        override val id: String = UUID.randomUUID().toString(),
    ) : DocBlock()
}

data class TableRow(
    val id: String = UUID.randomUUID().toString(),
    val cells: List<TableCell>,
    val isHeader: Boolean = false,
)

data class TableCell(
    val id: String = UUID.randomUUID().toString(),
    val paragraphs: List<DocBlock.Paragraph> = listOf(
        DocBlock.Paragraph(
            runs = listOf(TextRun(text = "", fontSizePt = 12f)),
            spaceAfterPt = 2f,
            lineSpacingMultiplier = 1.2f,
        )
    ),
    val shadingHex: String? = null,
) {
    val plainText: String get() = paragraphs.joinToString("\n") { it.plainText }
}

data class DocumentComment(
    val id: String = UUID.randomUUID().toString(),
    val quoteSnippet: String = "",
    val text: String,
    val createdAt: Long = System.currentTimeMillis(),
    val isResolved: Boolean = false,
)

data class DocxDocumentModel(
    val title: String,
    val blocks: List<DocBlock>,
    val pageSetup: PageSetup = PageSetup(),
    /** Preserves every ZIP entry from the original .docx byte-for-byte on export. */
    val originalZipEntries: Map<String, ByteArray> = emptyMap(),
    /** Tracks newly inserted images (zipPath -> bytes) to bundle on export. */
    val addedMedia: Map<String, ByteArray> = emptyMap(),
    /** Preserves raw w:sectPr inner attributes/children like headerReference & footerReference. */
    val preservedSectPrExtraXml: String? = null,
    val lastKnownDefaultFont: String = "Cairo",
    val comments: List<DocumentComment> = emptyList(),
) {
    val wordCount: Int
        get() = blocks.sumOf { block ->
            when (block) {
                is DocBlock.Paragraph -> block.plainText.split(Regex("\\s+")).count { it.isNotBlank() }
                is DocBlock.Table -> block.rows.sumOf { r ->
                    r.cells.sumOf { c ->
                        c.plainText.split(Regex("\\s+")).count { it.isNotBlank() }
                    }
                }
                is DocBlock.PageBreak -> 0
            }
        }

    val characterCount: Int
        get() = blocks.sumOf { block ->
            when (block) {
                is DocBlock.Paragraph -> block.plainText.length
                is DocBlock.Table -> block.rows.sumOf { r -> r.cells.sumOf { it.plainText.length } }
                is DocBlock.PageBreak -> 0
            }
        }

    val paragraphCount: Int
        get() = blocks.count { it is DocBlock.Paragraph && it.plainText.isNotBlank() }

    val usedFonts: Set<String>
        get() {
            val result = linkedSetOf<String>()
            blocks.forEach { block ->
                when (block) {
                    is DocBlock.Paragraph -> block.runs.forEach { if (it.fontFamily.isNotBlank()) result.add(it.fontFamily) }
                    is DocBlock.Table -> block.rows.forEach { r ->
                        r.cells.forEach { c ->
                            c.paragraphs.forEach { p ->
                                p.runs.forEach { if (it.fontFamily.isNotBlank()) result.add(it.fontFamily) }
                            }
                        }
                    }
                    is DocBlock.PageBreak -> {}
                }
            }
            if (result.isEmpty()) result.add(lastKnownDefaultFont)
            return result
        }

    fun getMediaBytes(path: String): ByteArray? {
        return addedMedia[path] ?: originalZipEntries[path]
    }
}

fun containsArabic(text: String): Boolean {
    return text.any { ch ->
        val code = ch.code
        code in 0x0600..0x06FF ||
            code in 0x0750..0x077F ||
            code in 0x08A0..0x08FF ||
            code in 0xFB50..0xFDFF ||
            code in 0xFE70..0xFEFF
    }
}
