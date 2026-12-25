package com.example.core.docx

import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.StringReader
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Bulletproof, lossless-preserving OOXML (.docx) parser.
 * Handles real-world Word, Google Docs, WPS Office, and LibreOffice exports:
 * - Detects legacy binary .doc / encrypted OLE files and non-DOCX PDFs with clear Arabic diagnostics.
 * - Normalizes Windows backslashes and case-insensitive ZIP paths.
 * - Dynamically resolves main document part via `_rels/.rels` (supports word/document2.xml, etc.).
 * - Strips UTF-8 BOM and falls back to XmlPullParser if DOM encounters malformed quirks.
 * - Recursively unwraps `w:sdt` content controls, `w:ins`, `w:smartTag`, `w:fldSimple`,
 *   `w:customXml`, `mc:AlternateContent/mc:Choice`, and `w:txbxContent` text boxes.
 * - Supports both DrawingML (`w:drawing` / `a:blip`) and legacy VML (`w:pict` / `v:imagedata`).
 */
object DocxParser {

    private val OLE_MAGIC = byteArrayOf(0xD0.toByte(), 0xCF.toByte(), 0x11, 0xE0.toByte())
    private val ZIP_MAGIC = byteArrayOf(0x50, 0x4B) // "PK"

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
        require(docxBytes.size >= 4) { "الملف المحدد فارغ أو تالف." }

        // Diagnose common non-DOCX file formats explicitly in Arabic
        if (docxBytes.copyOfRange(0, 4).contentEquals(OLE_MAGIC)) {
            error("هذا الملف بصيغة DOC القديمة (Word 97–2003) أو مشفّر بكلمة مرور. يرجى حفظه كملف DOCX عادي غير محمي ثم إعادة فتحه.")
        }
        if (docxBytes[0] == '%'.code.toByte() && docxBytes[1] == 'P'.code.toByte() &&
            docxBytes[2] == 'D'.code.toByte() && docxBytes[3] == 'F'.code.toByte()
        ) {
            error("الملف المحدد هو PDF وليس مستند DOCX. اختر ملفاً بامتداد .docx.")
        }
        if (docxBytes[0] != ZIP_MAGIC[0] || docxBytes[1] != ZIP_MAGIC[1]) {
            error("تعذّر فتح الملف لأنه ليس أرشيف DOCX صالحاً (قد يكون تالفاً أو غير مدعوم).")
        }

        val entries = LinkedHashMap<String, ByteArray>()
        val lowerToActual = HashMap<String, String>()
        runCatching {
            ZipInputStream(ByteArrayInputStream(docxBytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val normalizedName = entry.name.replace('\\', '/').trimStart('/')
                        val out = ByteArrayOutputStream()
                        zis.copyTo(out)
                        entries[normalizedName] = out.toByteArray()
                        lowerToActual[normalizedName.lowercase()] = normalizedName
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        }.getOrElse {
            error("تعذّر فك ضغط ملف DOCX. تأكد أن الملف مكتمل التحميل وغير تالف.")
        }

        fun findEntry(path: String): ByteArray? {
            val norm = path.replace('\\', '/').trimStart('/')
            return entries[norm] ?: lowerToActual[norm.lowercase()]?.let { entries[it] }
        }

        // Dynamically resolve main document path from _rels/.rels
        val rootRels = findEntry("_rels/.rels")?.let(::parseRootDocumentTarget)
        val mainDocPath = sequenceOf(
            rootRels,
            "word/document.xml",
            "word/document2.xml",
            entries.keys.firstOrNull { it.startsWith("word/document", true) && it.endsWith(".xml", true) },
            entries.keys.firstOrNull { it.endsWith("/document.xml", true) },
        ).filterNotNull().firstOrNull { findEntry(it) != null }
            ?: error("الملف لا يحتوي على نص مستند DOCX (word/document.xml غير موجود).")

        val docXmlBytes = findEntry(mainDocPath)!!
        val mainDocDir = mainDocPath.substringBeforeLast('/', "word")
        val mainDocFile = mainDocPath.substringAfterLast('/', "document.xml")
        val relsPath = "$mainDocDir/_rels/$mainDocFile.rels"

        val relsMap = (findEntry(relsPath) ?: findEntry("word/_rels/document.xml.rels"))
            ?.let { parseRels(it, mainDocDir) }
            .orEmpty()

        val (docDefaults, styleMap) = findEntry("word/styles.xml")?.let(::parseStyles)
            ?: (StyleDefaults(fontFamily = "Cairo", fontSizePt = 14f) to emptyMap())
        val numberingTypes = findEntry("word/numbering.xml")?.let(::parseNumbering).orEmpty()

        val blocks = mutableListOf<DocBlock>()
        var pageSetup = PageSetup()
        var preservedSectExtras: String? = null

        val domResult = runCatching {
            val document = parseXmlSafely(docXmlBytes)
            val bodyEl = document.getElementsByTagNameNS("*", "body").item(0) as? Element
                ?: document.getElementsByTagName("w:body").item(0) as? Element
                ?: error("تعذّر العثور على w:body")

            val (parsedBlocks, parsedSect, sectExtras) = parseBodyContainer(
                container = bodyEl,
                docDefaults = docDefaults,
                styleMap = styleMap,
                numberingTypes = numberingTypes,
                relsMap = relsMap,
                lowerToActual = lowerToActual,
            )
            blocks.addAll(parsedBlocks)
            pageSetup = parsedSect
            preservedSectExtras = sectExtras
        }

        // Resilient fallback using XmlPullParser if DOM parser hits malformed vendor XML
        if (domResult.isFailure && blocks.isEmpty()) {
            blocks.addAll(parseFallbackWithPullParser(docXmlBytes, docDefaults.fontFamily ?: "Cairo"))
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

    private fun stripBomAndInvalidChars(bytes: ByteArray): ByteArray {
        var offset = 0
        if (bytes.size >= 3 &&
            bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()
        ) {
            offset = 3
        }
        val raw = String(bytes, offset, bytes.size - offset, Charsets.UTF_8)
        val cleaned = buildString(raw.length) {
            for (ch in raw) {
                val c = ch.code
                if (c == 0x9 || c == 0xA || c == 0xD ||
                    c in 0x20..0xD7FF || c in 0xE000..0xFFFD
                ) {
                    append(ch)
                }
            }
        }.trimStart()
        return cleaned.toByteArray(Charsets.UTF_8)
    }

    private fun parseXmlSafely(bytes: ByteArray): Document {
        val cleanBytes = stripBomAndInvalidChars(bytes)
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            isValidating = false
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            runCatching { isExpandEntityReferences = false }
        }
        return factory.newDocumentBuilder().parse(ByteArrayInputStream(cleanBytes))
    }

    private fun parseRootDocumentTarget(bytes: ByteArray): String? {
        return runCatching {
            val doc = parseXmlSafely(bytes)
            val rels = doc.getElementsByTagNameNS("*", "Relationship")
            for (i in 0 until rels.length) {
                val el = rels.item(i) as? Element ?: continue
                val type = el.getAttribute("Type")
                if (type.endsWith("/officeDocument", ignoreCase = true)) {
                    val target = el.getAttribute("Target").replace('\\', '/').trimStart('/')
                    if (target.isNotBlank()) return@runCatching target
                }
            }
            null
        }.getOrNull()
    }

    private fun parseRels(bytes: ByteArray, baseDir: String): Map<String, String> {
        val map = HashMap<String, String>()
        runCatching {
            val doc = parseXmlSafely(bytes)
            val rels = doc.getElementsByTagNameNS("*", "Relationship")
            for (i in 0 until rels.length) {
                val el = rels.item(i) as? Element ?: continue
                val id = el.getAttribute("Id")
                val target = el.getAttribute("Target").replace('\\', '/')
                if (id.isNotBlank() && target.isNotBlank() && !target.startsWith("http", true)) {
                    val normalized = when {
                        target.startsWith("/") -> target.removePrefix("/")
                        target.startsWith("word/") -> target
                        target.startsWith("../") -> target.removePrefix("../")
                        else -> "$baseDir/$target"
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

    private fun parseBodyContainer(
        container: Element,
        docDefaults: StyleDefaults,
        styleMap: Map<String, StyleDefaults>,
        numberingTypes: Map<String, ListType>,
        relsMap: Map<String, String>,
        lowerToActual: Map<String, String>,
    ): Triple<List<DocBlock>, PageSetup, String?> {
        val blocks = mutableListOf<DocBlock>()
        var pageSetup = PageSetup()
        var sectExtras: String? = null

        fun visit(el: Element) {
            when (el.elementName()) {
                "p" -> {
                    val p = parseParagraph(el, docDefaults, styleMap, numberingTypes, relsMap, lowerToActual)
                    blocks.add(p)
                }
                "tbl" -> {
                    val tbl = parseTable(el, docDefaults, styleMap, numberingTypes, relsMap, lowerToActual)
                    blocks.add(tbl)
                }
                "sectPr" -> {
                    pageSetup = parseSectPr(el)
                    sectExtras = extractSectPrReferencesXml(el)
                }
                "sdt" -> {
                    el.firstChildElement("sdtContent")?.let { visitChildren(it, ::visit) }
                }
                "ins", "smartTag", "customXml", "moveTo", "body" -> {
                    visitChildren(el, ::visit)
                }
                "AlternateContent" -> {
                    val choice = el.firstChildElement("Choice")
                    val fallback = el.firstChildElement("Fallback")
                    (choice ?: fallback)?.let { visitChildren(it, ::visit) }
                }
                "del", "moveFrom" -> { /* Ignore deleted tracked-change markup */ }
            }
        }

        visitChildren(container, ::visit)
        return Triple(blocks, pageSetup, sectExtras)
    }

    private fun parseParagraph(
        pEl: Element,
        docDefaults: StyleDefaults,
        styleMap: Map<String, StyleDefaults>,
        numberingTypes: Map<String, ListType>,
        relsMap: Map<String, String>,
        lowerToActual: Map<String, String>,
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

        val shadingHex = pPr?.firstChildElement("shd")?.attr("fill")?.let(::normalizeHexColor)
        val pBdr = pPr?.firstChildElement("pBdr")
        val hasBottomBorder = pBdr?.firstChildElement("bottom")?.attr("val")
            ?.let { it.isNotBlank() && !it.equals("none", true) } == true
        val hasStartAccent = pBdr?.firstChildElement("right")?.attr("val")
            ?.let { it.isNotBlank() && !it.equals("none", true) } == true ||
            pBdr?.firstChildElement("left")?.attr("val")
                ?.let { it.isNotBlank() && !it.equals("none", true) } == true
        val hasPageBreakBefore = pPr?.firstChildElement("pageBreakBefore") != null

        val runs = mutableListOf<TextRun>()

        fun visitInline(el: Element, forceLinkStyle: Boolean = false) {
            when (el.elementName()) {
                "r" -> {
                    val parsed = parseRun(el, resolvedDefaults, pStyle, relsMap, lowerToActual)
                    if (parsed != null) {
                        runs.add(
                            if (forceLinkStyle) parsed.copy(isUnderline = true, textColorHex = "1F4E79")
                            else parsed
                        )
                    }
                }
                "hyperlink" -> visitChildren(el) { visitInline(it, forceLinkStyle = true) }
                "sdt" -> el.firstChildElement("sdtContent")?.let { sc -> visitChildren(sc) { visitInline(it, forceLinkStyle) } }
                "ins", "smartTag", "customXml", "fldSimple", "moveTo" -> {
                    visitChildren(el) { visitInline(it, forceLinkStyle) }
                }
                "AlternateContent" -> {
                    val branch = el.firstChildElement("Choice") ?: el.firstChildElement("Fallback")
                    branch?.let { visitChildren(it) { child -> visitInline(child, forceLinkStyle) } }
                }
                "del", "moveFrom" -> { /* Skip deleted tracked changes */ }
            }
        }

        visitChildren(pEl) { visitInline(it) }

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
        lowerToActual: Map<String, String>,
    ): TextRun? {
        val rPr = rEl.firstChildElement("rPr")
        val rFonts = rPr?.firstChildElement("rFonts")
        val fontFamily = rFonts?.attr("cs")?.takeIf { it.isNotBlank() }
            ?: rFonts?.attr("ascii")?.takeIf { it.isNotBlank() }
            ?: rFonts?.attr("hAnsi")?.takeIf { it.isNotBlank() }
            ?: rFonts?.attr("eastAsia")?.takeIf { it.isNotBlank() }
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
        val isStrike = parseToggle(rPr?.firstChildElement("strike")) == true ||
            parseToggle(rPr?.firstChildElement("dstrike")) == true
        val vertAlign = rPr?.firstChildElement("vertAlign")?.attr("val")?.lowercase()
        val isSub = vertAlign == "subscript"
        val isSup = vertAlign == "superscript"

        val colorHex = rPr?.firstChildElement("color")?.attr("val")?.let(::normalizeHexColor)
            ?: defaults.textColorHex
            ?: "1A2124"

        val highlightHex = rPr?.firstChildElement("highlight")?.attr("val")?.let(::highlightNameToHex)
            ?: rPr?.firstChildElement("shd")?.attr("fill")?.let(::normalizeHexColor)

        val textBuilder = StringBuilder()
        var imagePath: String? = null
        var imgWidthPt = 260f
        var imgHeightPt = 160f
        var isPageBreak = false

        fun resolveMedia(relId: String?): String? {
            if (relId.isNullOrBlank()) return null
            val rawPath = relsMap[relId] ?: return null
            return lowerToActual[rawPath.lowercase()] ?: rawPath
        }

        val children = rEl.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            if (node.nodeType != Node.ELEMENT_NODE) continue
            val el = node as Element
            when (el.elementName()) {
                "t" -> textBuilder.append(el.textContent)
                "tab" -> textBuilder.append("\t")
                "cr" -> textBuilder.append("\n")
                "noBreakHyphen" -> textBuilder.append("-")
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
                        ?.ifBlank { blip.getAttribute("r:embed") }
                    imagePath = resolveMedia(embedId)
                    val extent = el.getElementsByTagNameNS("*", "extent").item(0) as? Element
                    val cx = extent?.getAttribute("cx")?.toFloatOrNull()
                    val cy = extent?.getAttribute("cy")?.toFloatOrNull()
                    if (cx != null && cy != null && cx > 0f && cy > 0f) {
                        imgWidthPt = (cx / 12700f).coerceIn(24f, 540f)
                        imgHeightPt = (cy / 12700f).coerceIn(24f, 700f)
                    }
                    // Also rescue text written inside Word Text Boxes (`w:txbxContent`)
                    if (imagePath == null) {
                        val txbx = el.getElementsByTagNameNS("*", "txbxContent")
                        for (t in 0 until txbx.length) {
                            val box = txbx.item(t) as? Element ?: continue
                            val txtNodes = box.getElementsByTagNameNS("*", "t")
                            for (k in 0 until txtNodes.length) {
                                textBuilder.append(txtNodes.item(k).textContent)
                            }
                            if (textBuilder.isNotEmpty() && t < txbx.length - 1) textBuilder.append("\n")
                        }
                    }
                }
                "pict" -> {
                    val imgData = el.getElementsByTagNameNS("*", "imagedata").item(0) as? Element
                    val relId = imgData?.getAttributeNS(
                        "http://schemas.openxmlformats.org/officeDocument/2006/relationships",
                        "id"
                    )?.ifBlank { imgData.attr("id") }
                        ?.ifBlank { imgData.getAttribute("r:id") }
                    imagePath = resolveMedia(relId)
                    if (imagePath == null) {
                        val txbx = el.getElementsByTagNameNS("*", "txbxContent")
                        for (t in 0 until txbx.length) {
                            val box = txbx.item(t) as? Element ?: continue
                            val txtNodes = box.getElementsByTagNameNS("*", "t")
                            for (k in 0 until txtNodes.length) {
                                textBuilder.append(txtNodes.item(k).textContent)
                            }
                        }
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
            isSubscript = isSub,
            isSuperscript = isSup,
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
        lowerToActual: Map<String, String>,
    ): DocBlock.Table {
        val tblPr = tblEl.firstChildElement("tblPr")
        val isRtl = tblPr?.firstChildElement("bidiVisual") != null
        val rows = mutableListOf<TableRow>()

        val colWeights = mutableListOf<Float>()
        tblEl.firstChildElement("tblGrid")?.let { tblGrid ->
            visitChildren(tblGrid) { gc ->
                if (gc.elementName() == "gridCol") {
                    colWeights.add(gc.attr("w")?.toFloatOrNull()?.coerceAtLeast(100f) ?: 1000f)
                }
            }
        }

        var rowIndex = 0
        fun visitRow(trEl: Element) {
            if (trEl.elementName() == "sdt") {
                trEl.firstChildElement("sdtContent")?.let { visitChildren(it, ::visitRow) }
                return
            }
            if (trEl.elementName() != "tr") return
            val trPr = trEl.firstChildElement("trPr")
            val isHeader = trPr?.firstChildElement("tblHeader") != null || rowIndex == 0
            val cells = mutableListOf<TableCell>()
            visitChildren(trEl) { tcEl ->
                if (tcEl.elementName() != "tc") return@visitChildren
                val tcPr = tcEl.firstChildElement("tcPr")
                val shadingHex = tcPr?.firstChildElement("shd")?.attr("fill")?.let(::normalizeHexColor)
                val cellParagraphs = mutableListOf<DocBlock.Paragraph>()
                fun visitCellChild(child: Element) {
                    when (child.elementName()) {
                        "p" -> cellParagraphs.add(
                            parseParagraph(child, docDefaults, styleMap, numberingTypes, relsMap, lowerToActual)
                        )
                        "sdt" -> child.firstChildElement("sdtContent")?.let { visitChildren(it, ::visitCellChild) }
                        "tbl" -> {
                            // Flatten nested table text cleanly into paragraphs so no data is lost
                            val nestedText = child.getElementsByTagNameNS("*", "t")
                            val sb = StringBuilder()
                            for (k in 0 until nestedText.length) {
                                sb.append(nestedText.item(k).textContent).append(" ")
                            }
                            if (sb.isNotBlank()) {
                                cellParagraphs.add(
                                    DocBlock.Paragraph(
                                        runs = listOf(TextRun(text = sb.toString().trim(), fontSizePt = 11f))
                                    )
                                )
                            }
                        }
                    }
                }
                visitChildren(tcEl, ::visitCellChild)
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
        visitChildren(tblEl, ::visitRow)

        return DocBlock.Table(
            rows = rows.ifEmpty { listOf(TableRow(cells = listOf(TableCell()))) },
            isRtl = isRtl,
            columnWeights = colWeights,
        )
    }

    /** Resilient fallback text extractor if DOM encounters unusual vendor XML. */
    private fun parseFallbackWithPullParser(bytes: ByteArray, defaultFont: String): List<DocBlock> {
        val result = mutableListOf<DocBlock>()
        runCatching {
            val clean = String(stripBomAndInvalidChars(bytes), Charsets.UTF_8)
            val parser = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }.newPullParser()
            parser.setInput(StringReader(clean))
            var inText = false
            var currentParagraph = StringBuilder()
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                val tag = parser.name?.substringAfter(':')
                when (event) {
                    XmlPullParser.START_TAG -> {
                        when (tag) {
                            "p" -> currentParagraph = StringBuilder()
                            "t" -> inText = true
                            "tab" -> currentParagraph.append("\t")
                            "br", "cr" -> currentParagraph.append("\n")
                        }
                    }
                    XmlPullParser.TEXT -> if (inText) currentParagraph.append(parser.text)
                    XmlPullParser.END_TAG -> {
                        when (tag) {
                            "t" -> inText = false
                            "p" -> {
                                val txt = currentParagraph.toString()
                                val rtl = containsArabic(txt) || txt.isBlank()
                                result.add(
                                    DocBlock.Paragraph(
                                        runs = listOf(TextRun(text = txt, fontFamily = defaultFont)),
                                        isRtl = rtl,
                                        alignment = if (rtl) ParagraphAlignment.RIGHT else ParagraphAlignment.LEFT,
                                    )
                                )
                            }
                        }
                    }
                }
                event = parser.next()
            }
        }
        return result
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
        visitChildren(sectEl) { el ->
            val name = el.elementName()
            if (name == "headerReference" || name == "footerReference") {
                val type = el.attr("type") ?: "default"
                val rId = el.getAttributeNS(
                    "http://schemas.openxmlformats.org/officeDocument/2006/relationships", "id"
                ).ifBlank { el.attr("id").orEmpty() }
                    .ifBlank { el.getAttribute("r:id") }
                if (rId.isNotBlank()) {
                    sb.append("<w:$name w:type=\"$type\" r:id=\"$rId\"/>")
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
        rPr.firstChildElement("color")?.attr("val")?.let(::normalizeHexColor)?.let {
            target.textColorHex = it
        }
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

    private fun normalizeHexColor(raw: String?): String? {
        if (raw.isNullOrBlank() || raw.equals("auto", true)) return null
        val clean = raw.removePrefix("#").trim().uppercase()
        return when (clean.length) {
            6 -> if (clean.all { it in '0'..'9' || it in 'A'..'F' }) clean else null
            3 -> "${clean[0]}${clean[0]}${clean[1]}${clean[1]}${clean[2]}${clean[2]}"
            else -> null
        }
    }

    private fun parseToggle(el: Element?): Boolean? {
        if (el == null) return null
        val v = el.attr("val")?.lowercase()
        return v != "0" && v != "false" && v != "off"
    }

    private fun highlightNameToHex(name: String): String? = when (name.lowercase()) {
        "yellow", "darkyellow" -> "FFF3B0"
        "green", "darkgreen" -> "D4F5DC"
        "cyan", "darkcyan" -> "D4EBF8"
        "magenta", "darkmagenta" -> "FDE0D9"
        "blue", "darkblue" -> "CFE2FF"
        "red", "darkred" -> "FADBD8"
        "lightgray", "lightGray", "darkgray" -> "E5E7E9"
        else -> null
    }

    private inline fun visitChildren(parent: Element, action: (Element) -> Unit) {
        val children = parent.childNodes
        for (i in 0 until children.length) {
            val n = children.item(i)
            if (n.nodeType == Node.ELEMENT_NODE) action(n as Element)
        }
    }

    private fun Element.elementName(): String {
        return localName ?: tagName.substringAfter(':')
    }

    private fun Element.firstChildElement(localName: String): Element? {
        val children = childNodes
        for (i in 0 until children.length) {
            val n = children.item(i)
            if (n.nodeType == Node.ELEMENT_NODE && (n as Element).elementName() == localName) {
                return n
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
