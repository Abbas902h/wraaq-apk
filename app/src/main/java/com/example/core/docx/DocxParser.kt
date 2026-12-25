package com.example.core.docx

import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Safe, lossless-preserving OOXML (.docx) parser.
 * - Disables external entities (XXE protection).
 * - Preserves EVERY ZIP entry (images, headers, footers, styles, themes, footnotes, numbering).
 * - Resolves inherited font/size/style/color from word/styles.xml (docDefaults & style chains).
 * - Parses paragraphs, rich multi-run formatting, lists, tables, images, and section page setup.
 */
object DocxParser {

    private data class StyleDefaults(
        var fontFamily: String? = null,
        var fontSizePt: Float? = null,
        var isBold: Boolean? = null,
        var isItalic: Boolean? = null,
        var textColorHex: String? = null,
        var alignment: ParagraphAlignment? = null,
        var isRtl: Boolean? = null,
        var spaceBeforePt: Float? = null,
        var spaceAfterPt: Float? = null,
        var lineSpacing: Float? = null,
        var basedOn: String? = null,
    )

    fun parse(docxBytes: ByteArray, title: String): DocxDocumentModel {
        val entries = LinkedHashMap<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(docxBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val out = ByteArrayOutputStream()
                    zis.copyTo(out)
                    entries[entry.name] = out.toByteArray()
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val docXmlBytes = entries["word/document.xml"]
            ?: error("الملف المحدد ليس مستند DOCX صالحاً (word/document.xml مفقود).")

        val relsMap = entries["word/_rels/document.xml.rels"]?.let(::parseRels).orEmpty()
        val (docDefaults, styleMap) = entries["word/styles.xml"]?.let(::parseStyles)
            ?: (StyleDefaults(fontFamily = "Cairo", fontSizePt = 14f) to emptyMap())
        val numberingTypes = entries["word/numbering.xml"]?.let(::parseNumbering).orEmpty()

        val document = parseXmlSafely(docXmlBytes)
        val bodyEl = document.getElementsByTagNameNS("*", "body").item(0) as? Element
            ?: error("تعذّر قراءة محتوى المستند (w:body مفقود).")

        val blocks = mutableListOf<DocBlock>()
        var pageSetup = PageSetup()
        var preservedSectExtras: String? = null

        val children = bodyEl.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            if (node.nodeType != Node.ELEMENT_NODE) continue
            val el = node as Element
            when (el.localName) {
                "p" -> {
                    val p = parseParagraph(el, docDefaults, styleMap, numberingTypes, relsMap)
                    blocks.add(p)
                }
                "tbl" -> {
                    val tbl = parseTable(el, docDefaults, styleMap, numberingTypes, relsMap)
                    blocks.add(tbl)
                }
                "sectPr" -> {
                    pageSetup = parseSectPr(el)
                    preservedSectExtras = extractSectPrReferencesXml(el)
                }
            }
        }

        if (blocks.isEmpty()) {
            blocks.add(
                DocBlock.Paragraph(
                    runs = listOf(TextRun(text = "", fontFamily = docDefaults.fontFamily ?: "Cairo"))
                )
            )
        }

        val defaultFont = docDefaults.fontFamily
            ?: blocks.filterIsInstance<DocBlock.Paragraph>().firstOrNull()?.dominantFont
            ?: "Cairo"

        return DocxDocumentModel(
            title = title,
            blocks = blocks,
            pageSetup = pageSetup,
            originalZipEntries = entries,
            preservedSectPrExtraXml = preservedSectExtras,
            lastKnownDefaultFont = defaultFont,
        )
    }

    private fun parseXmlSafely(bytes: ByteArray): Document {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            isValidating = false
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            runCatching { isExpandEntityReferences = false }
        }
        return factory.newDocumentBuilder().parse(ByteArrayInputStream(bytes))
    }

    private fun parseRels(bytes: ByteArray): Map<String, String> {
        val map = HashMap<String, String>()
        runCatching {
            val doc = parseXmlSafely(bytes)
            val rels = doc.getElementsByTagNameNS("*", "Relationship")
            for (i in 0 until rels.length) {
                val el = rels.item(i) as? Element ?: continue
                val id = el.getAttribute("Id")
                val target = el.getAttribute("Target")
                if (id.isNotBlank() && target.isNotBlank()) {
                    val normalized = when {
                        target.startsWith("/word/") -> target.removePrefix("/")
                        target.startsWith("word/") -> target
                        target.startsWith("../") -> target.removePrefix("../")
                        else -> "word/$target"
                    }
                    map[id] = normalized
                }
            }
        }
        return map
    }

    private fun parseStyles(bytes: ByteArray): Pair<StyleDefaults, Map<String, StyleDefaults>> {
        val docDefaults = StyleDefaults(fontFamily = "Cairo", fontSizePt = 14f)
        val styles = HashMap<String, StyleDefaults>()
        runCatching {
            val doc = parseXmlSafely(bytes)
            val dd = doc.getElementsByTagNameNS("*", "docDefaults").item(0) as? Element
            dd?.firstChildElement("rPrDefault")?.firstChildElement("rPr")?.let { rPr ->
                applyRPrToDefaults(rPr, docDefaults)
            }
            dd?.firstChildElement("pPrDefault")?.firstChildElement("pPr")?.let { pPr ->
                applyPPrToDefaults(pPr, docDefaults)
            }

            val styleNodes = doc.getElementsByTagNameNS("*", "style")
            for (i in 0 until styleNodes.length) {
                val el = styleNodes.item(i) as? Element ?: continue
                val id = el.attr("styleId") ?: continue
                val sd = StyleDefaults()
                sd.basedOn = el.firstChildElement("basedOn")?.attr("val")
                el.firstChildElement("rPr")?.let { applyRPrToDefaults(it, sd) }
                el.firstChildElement("pPr")?.let { applyPPrToDefaults(it, sd) }
                styles[id] = sd
            }
        }
        return docDefaults to styles
    }

    private fun resolveStyleChain(
        styleId: String?,
        docDefaults: StyleDefaults,
        styleMap: Map<String, StyleDefaults>,
    ): StyleDefaults {
        val out = docDefaults.copy()
        if (styleId.isNullOrBlank()) return out
        val chain = mutableListOf<StyleDefaults>()
        val visited = mutableSetOf<String>()
        var curId: String? = styleId
        while (curId != null && curId !in visited) {
            visited.add(curId)
            val s = styleMap[curId] ?: break
            chain.add(s)
            curId = s.basedOn
        }
        chain.reversed().forEach { s ->
            s.fontFamily?.let { out.fontFamily = it }
            s.fontSizePt?.let { out.fontSizePt = it }
            s.isBold?.let { out.isBold = it }
            s.isItalic?.let { out.isItalic = it }
            s.textColorHex?.let { out.textColorHex = it }
            s.alignment?.let { out.alignment = it }
            s.isRtl?.let { out.isRtl = it }
            s.spaceBeforePt?.let { out.spaceBeforePt = it }
            s.spaceAfterPt?.let { out.spaceAfterPt = it }
            s.lineSpacing?.let { out.lineSpacing = it }
        }
        return out
    }

    private fun parseNumbering(bytes: ByteArray): Map<String, ListType> {
        val numIdToType = HashMap<String, ListType>()
        runCatching {
            val doc = parseXmlSafely(bytes)
            val abstractTypes = HashMap<String, ListType>()
            val abstracts = doc.getElementsByTagNameNS("*", "abstractNum")
            for (i in 0 until abstracts.length) {
                val el = abstracts.item(i) as? Element ?: continue
                val absId = el.attr("abstractNumId") ?: continue
                val lvl0 = el.firstChildElement("lvl")
                val fmt = lvl0?.firstChildElement("numFmt")?.attr("val")?.lowercase().orEmpty()
                abstractTypes[absId] = if (fmt == "bullet") ListType.BULLET else ListType.NUMBERED
            }
            val nums = doc.getElementsByTagNameNS("*", "num")
            for (i in 0 until nums.length) {
                val el = nums.item(i) as? Element ?: continue
                val numId = el.attr("numId") ?: continue
                val absRef = el.firstChildElement("abstractNumId")?.attr("val") ?: continue
                numIdToType[numId] = abstractTypes[absRef] ?: ListType.BULLET
            }
        }
        return numIdToType
    }

    private fun parseParagraph(
        pEl: Element,
        docDefaults: StyleDefaults,
        styleMap: Map<String, StyleDefaults>,
        numberingTypes: Map<String, ListType>,
        relsMap: Map<String, String>,
    ): DocBlock.Paragraph {
        val pPr = pEl.firstChildElement("pPr")
        val pStyleId = pPr?.firstChildElement("pStyle")?.attr("val")
        val resolvedDefaults = resolveStyleChain(pStyleId, docDefaults, styleMap)

        val pStyle = when {
            pStyleId == null -> ParagraphStyle.NORMAL
            pStyleId.equals("Title", true) -> ParagraphStyle.TITLE
            pStyleId.equals("Subtitle", true) -> ParagraphStyle.SUBTITLE
            pStyleId.equals("Heading1", true) || pStyleId.equals("1", true) -> ParagraphStyle.HEADING_1
            pStyleId.equals("Heading2", true) || pStyleId.equals("2", true) -> ParagraphStyle.HEADING_2
            pStyleId.equals("Heading3", true) || pStyleId.equals("3", true) -> ParagraphStyle.HEADING_3
            pStyleId.contains("Quote", true) -> ParagraphStyle.QUOTE
            else -> ParagraphStyle.NORMAL
        }

        val jcVal = pPr?.firstChildElement("jc")?.attr("val")?.lowercase()
        val alignment = when (jcVal) {
            "center" -> ParagraphAlignment.CENTER
            "left", "start" -> ParagraphAlignment.LEFT
            "right", "end" -> ParagraphAlignment.RIGHT
            "both", "distribute" -> ParagraphAlignment.JUSTIFY
            else -> resolvedDefaults.alignment
        }

        val bidiEl = pPr?.firstChildElement("bidi")
        val explicitRtl = if (bidiEl != null) {
            val v = bidiEl.attr("val")?.lowercase()
            v != "0" && v != "false" && v != "off"
        } else {
            resolvedDefaults.isRtl
        }

        val numPr = pPr?.firstChildElement("numPr")
        val numId = numPr?.firstChildElement("numId")?.attr("val")
        val listLevel = numPr?.firstChildElement("ilvl")?.attr("val")?.toIntOrNull() ?: 0
        val listType = if (numId != null && numId != "0") {
            numberingTypes[numId] ?: ListType.BULLET
        } else {
            ListType.NONE
        }

        val spacing = pPr?.firstChildElement("spacing")
        val spaceBeforePt = spacing?.attr("before")?.toFloatOrNull()?.div(20f)
            ?: resolvedDefaults.spaceBeforePt ?: 0f
        val spaceAfterPt = spacing?.attr("after")?.toFloatOrNull()?.div(20f)
            ?: resolvedDefaults.spaceAfterPt ?: 6f
        val lineVal = spacing?.attr("line")?.toFloatOrNull()
        val lineRule = spacing?.attr("lineRule")?.lowercase()
        val lineSpacing = if (lineVal != null && (lineRule == null || lineRule == "auto")) {
            (lineVal / 240f).coerceIn(1.0f, 2.5f)
        } else {
            resolvedDefaults.lineSpacing ?: 1.35f
        }

        val indEl = pPr?.firstChildElement("ind")
        val indentPt = (indEl?.attr("start") ?: indEl?.attr("left"))?.toFloatOrNull()?.div(20f) ?: 0f

        val shadingHex = pPr?.firstChildElement("shd")?.attr("fill")?.takeIf {
            it.isNotBlank() && !it.equals("auto", true) && it.length == 6
        }?.uppercase()

        val pBdr = pPr?.firstChildElement("pBdr")
        val hasBottomBorder = pBdr?.firstChildElement("bottom")?.attr("val")
            ?.let { it.isNotBlank() && !it.equals("none", true) } == true
        val hasStartAccent = pBdr?.firstChildElement("right")?.attr("val")
            ?.let { it.isNotBlank() && !it.equals("none", true) } == true ||
            pBdr?.firstChildElement("left")?.attr("val")
                ?.let { it.isNotBlank() && !it.equals("none", true) } == true
        val hasPageBreakBefore = pPr?.firstChildElement("pageBreakBefore") != null

        val runs = mutableListOf<TextRun>()
        val children = pEl.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            if (node.nodeType != Node.ELEMENT_NODE) continue
            val el = node as Element
            when (el.localName) {
                "r" -> parseRun(el, resolvedDefaults, pStyle, relsMap)?.let { runs.add(it) }
                "hyperlink" -> {
                    val hChildren = el.childNodes
                    for (j in 0 until hChildren.length) {
                        val hNode = hChildren.item(j)
                        if (hNode.nodeType == Node.ELEMENT_NODE && hNode.localName == "r") {
                            parseRun(hNode as Element, resolvedDefaults, pStyle, relsMap)?.let {
                                runs.add(it.copy(isUnderline = true, textColorHex = "1F4E79"))
                            }
                        }
                    }
                }
            }
        }

        val combinedText = runs.joinToString("") { it.text }
        val isRtl = explicitRtl ?: (containsArabic(combinedText) || combinedText.isBlank())
        val finalAlignment = alignment ?: if (isRtl) ParagraphAlignment.RIGHT else ParagraphAlignment.LEFT

        val finalRuns = if (runs.isEmpty()) {
            listOf(
                TextRun(
                    text = "",
                    fontFamily = resolvedDefaults.fontFamily ?: "Cairo",
                    fontSizePt = resolvedDefaults.fontSizePt ?: pStyle.defaultSizePt,
                    isBold = resolvedDefaults.isBold ?: pStyle.defaultBold,
                    isItalic = resolvedDefaults.isItalic ?: false,
                    textColorHex = resolvedDefaults.textColorHex ?: "1A2124",
                )
            )
        } else {
            runs
        }

        return DocBlock.Paragraph(
            runs = finalRuns,
            style = pStyle,
            alignment = finalAlignment,
            isRtl = isRtl,
            listType = listType,
            listLevel = listLevel,
            lineSpacingMultiplier = lineSpacing,
            spaceBeforePt = spaceBeforePt,
            spaceAfterPt = spaceAfterPt,
            indentStartPt = indentPt,
            shadingHex = shadingHex,
            hasBottomBorder = hasBottomBorder,
            hasStartAccentBorder = hasStartAccent,
            hasPageBreakBefore = hasPageBreakBefore,
        )
    }

    private fun parseRun(
        rEl: Element,
        defaults: StyleDefaults,
        pStyle: ParagraphStyle,
        relsMap: Map<String, String>,
    ): TextRun? {
        val rPr = rEl.firstChildElement("rPr")
        val rFonts = rPr?.firstChildElement("rFonts")
        val fontFamily = rFonts?.attr("cs")
            ?.takeIf { it.isNotBlank() }
            ?: rFonts?.attr("ascii")?.takeIf { it.isNotBlank() }
            ?: rFonts?.attr("hAnsi")?.takeIf { it.isNotBlank() }
            ?: defaults.fontFamily
            ?: "Cairo"

        val szHalfPts = rPr?.firstChildElement("szCs")?.attr("val")?.toFloatOrNull()
            ?: rPr?.firstChildElement("sz")?.attr("val")?.toFloatOrNull()
        val fontSizePt = szHalfPts?.div(2f)?.coerceIn(6f, 96f)
            ?: defaults.fontSizePt
            ?: pStyle.defaultSizePt

        val isBold = parseToggle(rPr?.firstChildElement("b"))
            ?: parseToggle(rPr?.firstChildElement("bCs"))
            ?: defaults.isBold
            ?: pStyle.defaultBold
        val isItalic = parseToggle(rPr?.firstChildElement("i"))
            ?: parseToggle(rPr?.firstChildElement("iCs"))
            ?: defaults.isItalic
            ?: false
        val uVal = rPr?.firstChildElement("u")?.attr("val")?.lowercase()
        val isUnderline = rPr?.firstChildElement("u") != null && uVal != "none"
        val isStrike = parseToggle(rPr?.firstChildElement("strike")) == true

        val colorHex = rPr?.firstChildElement("color")?.attr("val")
            ?.takeIf { it.isNotBlank() && !it.equals("auto", true) && it.length == 6 }
            ?.uppercase()
            ?: defaults.textColorHex
            ?: "1A2124"

        val highlightHex = rPr?.firstChildElement("highlight")?.attr("val")
            ?.let(::highlightNameToHex)
            ?: rPr?.firstChildElement("shd")?.attr("fill")
                ?.takeIf { it.isNotBlank() && !it.equals("auto", true) && it.length == 6 }
                ?.uppercase()

        val textBuilder = StringBuilder()
        var imagePath: String? = null
        var imgWidthPt = 260f
        var imgHeightPt = 160f
        var isPageBreak = false

        val children = rEl.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            if (node.nodeType != Node.ELEMENT_NODE) continue
            val el = node as Element
            when (el.localName) {
                "t" -> textBuilder.append(el.textContent)
                "tab" -> textBuilder.append("\t")
                "br" -> {
                    val brType = el.attr("type")?.lowercase()
                    if (brType == "page") {
                        isPageBreak = true
                    } else {
                        textBuilder.append("\n")
                    }
                }
                "drawing" -> {
                    val blip = el.getElementsByTagNameNS("*", "blip").item(0) as? Element
                    val embedId = blip?.getAttributeNS(
                        "http://schemas.openxmlformats.org/officeDocument/2006/relationships",
                        "embed"
                    )?.ifBlank { blip.attr("embed") }
                    if (!embedId.isNullOrBlank()) {
                        imagePath = relsMap[embedId]
                    }
                    val extent = el.getElementsByTagNameNS("*", "extent").item(0) as? Element
                    val cx = extent?.getAttribute("cx")?.toFloatOrNull()
                    val cy = extent?.getAttribute("cy")?.toFloatOrNull()
                    if (cx != null && cy != null && cx > 0f && cy > 0f) {
                        // 1 pt = 12700 EMU
                        imgWidthPt = (cx / 12700f).coerceIn(24f, 540f)
                        imgHeightPt = (cy / 12700f).coerceIn(24f, 700f)
                    }
                }
            }
        }

        val text = textBuilder.toString()
        if (text.isEmpty() && imagePath == null && !isPageBreak) return null

        return TextRun(
            text = text,
            fontFamily = fontFamily,
            fontSizePt = fontSizePt,
            isBold = isBold,
            isItalic = isItalic,
            isUnderline = isUnderline,
            isStrikethrough = isStrike,
            textColorHex = colorHex,
            highlightColorHex = highlightHex,
            isPageBreak = isPageBreak,
            embeddedImagePath = imagePath,
            imageWidthPt = imgWidthPt,
            imageHeightPt = imgHeightPt,
        )
    }

    private fun parseTable(
        tblEl: Element,
        docDefaults: StyleDefaults,
        styleMap: Map<String, StyleDefaults>,
        numberingTypes: Map<String, ListType>,
        relsMap: Map<String, String>,
    ): DocBlock.Table {
        val tblPr = tblEl.firstChildElement("tblPr")
        val isRtl = tblPr?.firstChildElement("bidiVisual") != null
        val rows = mutableListOf<TableRow>()

        val colWeights = mutableListOf<Float>()
        val tblGrid = tblEl.firstChildElement("tblGrid")
        if (tblGrid != null) {
            val gridCols = tblGrid.childNodes
            for (g in 0 until gridCols.length) {
                val gc = gridCols.item(g) as? Element ?: continue
                if (gc.localName == "gridCol") {
                    colWeights.add(gc.attr("w")?.toFloatOrNull()?.coerceAtLeast(100f) ?: 1000f)
                }
            }
        }

        val trChildren = tblEl.childNodes
        var rowIndex = 0
        for (i in 0 until trChildren.length) {
            val node = trChildren.item(i)
            if (node.nodeType != Node.ELEMENT_NODE || node.localName != "tr") continue
            val trEl = node as Element
            val trPr = trEl.firstChildElement("trPr")
            val isHeader = trPr?.firstChildElement("tblHeader") != null || rowIndex == 0
            val cells = mutableListOf<TableCell>()
            val tcChildren = trEl.childNodes
            for (j in 0 until tcChildren.length) {
                val cNode = tcChildren.item(j)
                if (cNode.nodeType != Node.ELEMENT_NODE || cNode.localName != "tc") continue
                val tcEl = cNode as Element
                val tcPr = tcEl.firstChildElement("tcPr")
                val shadingHex = tcPr?.firstChildElement("shd")?.attr("fill")
                    ?.takeIf { it.isNotBlank() && !it.equals("auto", true) && it.length == 6 }
                    ?.uppercase()
                val cellParagraphs = mutableListOf<DocBlock.Paragraph>()
                val pNodes = tcEl.childNodes
                for (k in 0 until pNodes.length) {
                    val pNode = pNodes.item(k)
                    if (pNode.nodeType == Node.ELEMENT_NODE && pNode.localName == "p") {
                        cellParagraphs.add(
                            parseParagraph(pNode as Element, docDefaults, styleMap, numberingTypes, relsMap)
                        )
                    }
                }
                if (cellParagraphs.isEmpty()) {
                    cellParagraphs.add(DocBlock.Paragraph(runs = listOf(TextRun(text = "", fontSizePt = 12f))))
                }
                cells.add(TableCell(paragraphs = cellParagraphs, shadingHex = shadingHex))
            }
            if (cells.isNotEmpty()) {
                rows.add(TableRow(cells = cells, isHeader = isHeader))
                rowIndex++
            }
        }

        return DocBlock.Table(
            rows = rows.ifEmpty {
                listOf(TableRow(cells = listOf(TableCell())))
            },
            isRtl = isRtl,
            columnWeights = colWeights,
        )
    }

    private fun parseSectPr(sectEl: Element): PageSetup {
        val pgSz = sectEl.firstChildElement("pgSz")
        val pgMar = sectEl.firstChildElement("pgMar")
        val w = pgSz?.attr("w")?.toIntOrNull() ?: PageSizePreset.A4.widthTwips
        val h = pgSz?.attr("h")?.toIntOrNull() ?: PageSizePreset.A4.heightTwips
        val orient = pgSz?.attr("orient")?.lowercase()
        val isLandscape = orient == "landscape" || w > h
        val rtl = sectEl.firstChildElement("bidi") != null
        return PageSetup(
            widthTwips = minOf(w, h),
            heightTwips = maxOf(w, h),
            isLandscape = isLandscape,
            marginTopTwips = pgMar?.attr("top")?.toIntOrNull() ?: 1134,
            marginBottomTwips = pgMar?.attr("bottom")?.toIntOrNull() ?: 1134,
            marginLeftTwips = pgMar?.attr("left")?.toIntOrNull() ?: 1134,
            marginRightTwips = pgMar?.attr("right")?.toIntOrNull() ?: 1134,
            rtlSection = rtl,
        )
    }

    private fun extractSectPrReferencesXml(sectEl: Element): String {
        val sb = StringBuilder()
        val children = sectEl.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            if (node.nodeType != Node.ELEMENT_NODE) continue
            val el = node as Element
            if (el.localName == "headerReference" || el.localName == "footerReference") {
                val type = el.attr("type") ?: "default"
                val rId = el.getAttributeNS(
                    "http://schemas.openxmlformats.org/officeDocument/2006/relationships", "id"
                ).ifBlank { el.attr("id").orEmpty() }
                if (rId.isNotBlank()) {
                    sb.append("<w:${el.localName} w:type=\"$type\" r:id=\"$rId\"/>")
                }
            }
        }
        return sb.toString()
    }

    private fun applyRPrToDefaults(rPr: Element, target: StyleDefaults) {
        rPr.firstChildElement("rFonts")?.let { rf ->
            val name = rf.attr("cs")?.takeIf { it.isNotBlank() }
                ?: rf.attr("ascii")?.takeIf { it.isNotBlank() }
                ?: rf.attr("hAnsi")?.takeIf { it.isNotBlank() }
            if (name != null) target.fontFamily = name
        }
        (rPr.firstChildElement("szCs")?.attr("val")?.toFloatOrNull()
            ?: rPr.firstChildElement("sz")?.attr("val")?.toFloatOrNull())?.let {
            target.fontSizePt = (it / 2f).coerceIn(6f, 96f)
        }
        parseToggle(rPr.firstChildElement("b"))?.let { target.isBold = it }
        parseToggle(rPr.firstChildElement("i"))?.let { target.isItalic = it }
        rPr.firstChildElement("color")?.attr("val")
            ?.takeIf { it.isNotBlank() && !it.equals("auto", true) && it.length == 6 }
            ?.let { target.textColorHex = it.uppercase() }
    }

    private fun applyPPrToDefaults(pPr: Element, target: StyleDefaults) {
        pPr.firstChildElement("jc")?.attr("val")?.lowercase()?.let { jc ->
            target.alignment = when (jc) {
                "center" -> ParagraphAlignment.CENTER
                "left", "start" -> ParagraphAlignment.LEFT
                "right", "end" -> ParagraphAlignment.RIGHT
                "both", "distribute" -> ParagraphAlignment.JUSTIFY
                else -> target.alignment
            }
        }
        pPr.firstChildElement("bidi")?.let { el ->
            val v = el.attr("val")?.lowercase()
            target.isRtl = v != "0" && v != "false" && v != "off"
        }
        pPr.firstChildElement("spacing")?.let { sp ->
            sp.attr("before")?.toFloatOrNull()?.let { target.spaceBeforePt = it / 20f }
            sp.attr("after")?.toFloatOrNull()?.let { target.spaceAfterPt = it / 20f }
            sp.attr("line")?.toFloatOrNull()?.let { lv ->
                if (sp.attr("lineRule")?.lowercase() in listOf(null, "auto")) {
                    target.lineSpacing = (lv / 240f).coerceIn(1.0f, 2.5f)
                }
            }
        }
    }

    private fun parseToggle(el: Element?): Boolean? {
        if (el == null) return null
        val v = el.attr("val")?.lowercase()
        return v != "0" && v != "false" && v != "off"
    }

    private fun highlightNameToHex(name: String): String? = when (name.lowercase()) {
        "yellow" -> "FFF3B0"
        "green" -> "D4F5DC"
        "cyan" -> "D4EBF8"
        "magenta" -> "FDE0D9"
        "blue" -> "CFE2FF"
        "red" -> "FADBD8"
        "lightgray", "lightGray" -> "E5E7E9"
        else -> null
    }

    private fun Element.firstChildElement(localName: String): Element? {
        val children = childNodes
        for (i in 0 until children.length) {
            val n = children.item(i)
            if (n.nodeType == Node.ELEMENT_NODE && n.localName == localName) {
                return n as Element
            }
        }
        return null
    }

    private fun Element.attr(localName: String): String? {
        val wAttr = getAttributeNS(
            "http://schemas.openxmlformats.org/wordprocessingml/2006/main",
            localName
        )
        if (wAttr.isNotEmpty()) return wAttr
        val plain = getAttribute(localName)
        if (plain.isNotEmpty()) return plain
        val named = getAttribute("w:$localName")
        return named.ifEmpty { null }
    }
}
