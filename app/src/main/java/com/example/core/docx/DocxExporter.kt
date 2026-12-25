package com.example.core.docx

import com.example.core.font.FontManager
import com.example.core.font.ResolvedFont
import java.io.ByteArrayOutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Lossless-preserving OOXML (.docx) exporter with ECMA-376 font embedding.
 * - Keeps all original ZIP parts (headers, footers, media, themes, styles, footnotes) untouched.
 * - Rewrites word/document.xml faithfully with full Arabic/CS run formatting (`w:rFonts`, `w:szCs`, `w:bCs`, `w:bidi`, etc.).
 * - Embeds custom imported fonts (TTF / OTF / converted WOFF & WOFF2) as obfuscated `.odttf` entries
 *   inside `word/fonts/`, wires `word/fontTable.xml`, `word/_rels/fontTable.xml.rels`,
 *   `[Content_Types].xml`, and `word/settings.xml` (`w:embedTrueTypeFonts`) so Word/LibreOffice
 *   display the exact custom font!
 */
object DocxExporter {

    private data class EmbeddedFontRecord(
        val familyName: String,
        val rId: String,
        val partName: String, // e.g. "word/fonts/font_1.odttf"
        val relTarget: String, // e.g. "fonts/font_1.odttf"
        val fontKeyGuid: String, // e.g. "{12345678-...}"
        val obfuscatedBytes: ByteArray,
    )

    fun export(
        doc: DocxDocumentModel,
        embedCustomFonts: Boolean,
        fontManager: FontManager? = null,
        availableFonts: List<ResolvedFont> = emptyList(),
    ): ByteArray {
        val entries = LinkedHashMap<String, ByteArray>(doc.originalZipEntries)

        // Ensure essential OOXML scaffold exists for brand-new documents
        if (!entries.containsKey("[Content_Types].xml")) {
            entries["[Content_Types].xml"] = defaultContentTypesXml().toByteArray(Charsets.UTF_8)
        }
        if (!entries.containsKey("_rels/.rels")) {
            entries["_rels/.rels"] = defaultRootRelsXml().toByteArray(Charsets.UTF_8)
        }
        if (!entries.containsKey("word/_rels/document.xml.rels")) {
            entries["word/_rels/document.xml.rels"] = defaultDocumentRelsXml().toByteArray(Charsets.UTF_8)
        }
        if (!entries.containsKey("word/styles.xml")) {
            entries["word/styles.xml"] = defaultStylesXml(doc.lastKnownDefaultFont).toByteArray(Charsets.UTF_8)
        }
        if (!entries.containsKey("word/numbering.xml")) {
            entries["word/numbering.xml"] = defaultNumberingXml().toByteArray(Charsets.UTF_8)
        }
        if (!entries.containsKey("word/settings.xml")) {
            entries["word/settings.xml"] = defaultSettingsXml().toByteArray(Charsets.UTF_8)
        }
        if (!entries.containsKey("word/fontTable.xml")) {
            entries["word/fontTable.xml"] = defaultFontTableXml().toByteArray(Charsets.UTF_8)
        }

        // Copy newly added media and build image relationship map
        val mediaRelMap = LinkedHashMap<String, String>() // zipPath -> rId
        var docRelsXml = entries["word/_rels/document.xml.rels"]?.toString(Charsets.UTF_8)
            ?: defaultDocumentRelsXml()

        // Ensure numbering & settings & fontTable rels exist
        docRelsXml = ensureRel(
            docRelsXml,
            "rIdWarraqNum",
            "http://schemas.openxmlformats.org/officeDocument/2006/relationships/numbering",
            "numbering.xml",
        )
        docRelsXml = ensureRel(
            docRelsXml,
            "rIdWarraqSettings",
            "http://schemas.openxmlformats.org/officeDocument/2006/relationships/settings",
            "settings.xml",
        )
        docRelsXml = ensureRel(
            docRelsXml,
            "rIdWarraqStyles",
            "http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles",
            "styles.xml",
        )
        docRelsXml = ensureRel(
            docRelsXml,
            "rIdWarraqFontTable",
            "http://schemas.openxmlformats.org/officeDocument/2006/relationships/fontTable",
            "fontTable.xml",
        )

        // Parse existing image relationships so preserved images reuse their original rIds
        val existingImageRelRegex = Regex("""Id="([^"]+)"[^>]*Target="([^"]+)"|Target="([^"]+)"[^>]*Id="([^"]+)"""")
        existingImageRelRegex.findAll(docRelsXml).forEach { m ->
            val id = m.groupValues[1].ifBlank { m.groupValues[4] }
            val target = m.groupValues[2].ifBlank { m.groupValues[3] }
            val normalized = if (target.startsWith("word/")) target else "word/${target.removePrefix("/")}"
            mediaRelMap[normalized] = id
        }

        var nextImgNum = 1
        doc.addedMedia.forEach { (zipPath, bytes) ->
            entries[zipPath] = bytes
            val relTarget = zipPath.removePrefix("word/")
            val rId = mediaRelMap[zipPath] ?: "rIdWarraqImg${nextImgNum++}".also {
                mediaRelMap[zipPath] = it
                docRelsXml = ensureRel(
                    docRelsXml,
                    it,
                    "http://schemas.openxmlformats.org/officeDocument/2006/relationships/image",
                    relTarget,
                )
            }
            // Ensure image extension exists in [Content_Types].xml
            val ext = zipPath.substringAfterLast('.', "png").lowercase()
            val mime = when (ext) {
                "jpg", "jpeg" -> "image/jpeg"
                "webp" -> "image/webp"
                else -> "image/png"
            }
            val ct = entries["[Content_Types].xml"]!!.toString(Charsets.UTF_8)
            entries["[Content_Types].xml"] = ensureContentTypeExtension(ct, ext, mime)
                .toByteArray(Charsets.UTF_8)
            // Keep unused variable suppressed cleanly
            rId.length
        }

        // Embed custom fonts using standard ECMA-376 obfuscated font embedding (.odttf)
        val embeddedFonts = mutableListOf<EmbeddedFontRecord>()
        if (embedCustomFonts && fontManager != null) {
            val used = doc.usedFonts
            var fontIndex = 1
            for (familyName in used) {
                val rawFontBytes = fontManager.getFontBytesForEmbedding(familyName, availableFonts)
                    ?: continue
                val guid = UUID.randomUUID()
                val fontKeyStr = "{${guid.toString().uppercase()}}"
                val obfuscated = obfuscateOdttf(rawFontBytes, fontKeyStr)
                val partName = "word/fonts/warraq_font_$fontIndex.odttf"
                val relTarget = "fonts/warraq_font_$fontIndex.odttf"
                val rId = "rIdWarraqFont$fontIndex"
                embeddedFonts.add(
                    EmbeddedFontRecord(
                        familyName = familyName,
                        rId = rId,
                        partName = partName,
                        relTarget = relTarget,
                        fontKeyGuid = fontKeyStr,
                        obfuscatedBytes = obfuscated,
                    )
                )
                entries[partName] = obfuscated
                fontIndex++
            }
        }

        if (embeddedFonts.isNotEmpty()) {
            // Update [Content_Types].xml with odttf extension
            val ct = entries["[Content_Types].xml"]!!.toString(Charsets.UTF_8)
            entries["[Content_Types].xml"] = ensureContentTypeExtension(
                ct,
                "odttf",
                "application/vnd.openxmlformats-officedocument.obfuscatedFont",
            ).toByteArray(Charsets.UTF_8)

            // Update word/settings.xml to enable font embedding
            val settingsXml = entries["word/settings.xml"]!!.toString(Charsets.UTF_8)
            entries["word/settings.xml"] = ensureEmbedTrueTypeFonts(settingsXml)
                .toByteArray(Charsets.UTF_8)

            // Update word/fontTable.xml and word/_rels/fontTable.xml.rels
            entries["word/fontTable.xml"] = buildFontTableXml(embeddedFonts)
                .toByteArray(Charsets.UTF_8)
            entries["word/_rels/fontTable.xml.rels"] = buildFontTableRelsXml(embeddedFonts)
                .toByteArray(Charsets.UTF_8)
        }

        // Write updated document relationships & main document XML
        entries["word/_rels/document.xml.rels"] = docRelsXml.toByteArray(Charsets.UTF_8)
        entries["word/document.xml"] = buildDocumentXml(doc, mediaRelMap)
            .toByteArray(Charsets.UTF_8)

        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zos ->
            entries.forEach { (name, data) ->
                val ze = ZipEntry(name)
                zos.putNextEntry(ze)
                zos.write(data)
                zos.closeEntry()
            }
        }
        return out.toByteArray()
    }

    /**
     * ECMA-376 Part 1 §17.8.1 font obfuscation:
     * XOR first 32 bytes of SFNT font binary with reversed-byte 16-byte GUID key repeated twice.
     */
    fun obfuscateOdttf(fontBytes: ByteArray, guidWithBraces: String): ByteArray {
        val hex = guidWithBraces.replace("{", "").replace("}", "").replace("-", "")
        val keyBytes = ByteArray(16)
        for (i in 0 until 16) {
            keyBytes[15 - i] = hex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
        val out = fontBytes.copyOf()
        val limit = minOf(32, out.size)
        for (i in 0 until limit) {
            out[i] = (out[i].toInt() xor keyBytes[i % 16].toInt()).toByte()
        }
        return out
    }

    private fun buildDocumentXml(
        doc: DocxDocumentModel,
        mediaRelMap: Map<String, String>,
    ): String {
        val sb = StringBuilder(4096)
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append(
            """<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main" """ +
                """xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" """ +
                """xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing" """ +
                """xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" """ +
                """xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture">"""
        )
        sb.append("<w:body>")

        var imageDocPrId = 1
        doc.blocks.forEach { block ->
            when (block) {
                is DocBlock.Paragraph -> appendParagraphXml(sb, block, mediaRelMap) { imageDocPrId++ }
                is DocBlock.Table -> appendTableXml(sb, block, mediaRelMap) { imageDocPrId++ }
                is DocBlock.PageBreak -> {
                    sb.append("""<w:p><w:r><w:br w:type="page"/></w:r></w:p>""")
                }
            }
        }

        // Section properties (exact page size, orientation, margins, RTL section, preserved headers/footers)
        val ps = doc.pageSetup
        val w = if (ps.isLandscape) maxOf(ps.widthTwips, ps.heightTwips) else minOf(ps.widthTwips, ps.heightTwips)
        val h = if (ps.isLandscape) minOf(ps.widthTwips, ps.heightTwips) else maxOf(ps.widthTwips, ps.heightTwips)
        val orientAttr = if (ps.isLandscape) """ w:orient="landscape"""" else ""
        sb.append("<w:sectPr>")
        doc.preservedSectPrExtraXml?.let { sb.append(it) }
        sb.append("""<w:pgSz w:w="$w" w:h="$h"$orientAttr/>""")
        sb.append(
            """<w:pgMar w:top="${ps.marginTopTwips}" w:right="${ps.marginRightTwips}" """ +
                """w:bottom="${ps.marginBottomTwips}" w:left="${ps.marginLeftTwips}" """ +
                """w:header="708" w:footer="708" w:gutter="0"/>"""
        )
        if (ps.rtlSection) sb.append("<w:bidi/>")
        sb.append("</w:sectPr>")

        sb.append("</w:body></w:document>")
        return sb.toString()
    }

    private fun appendParagraphXml(
        sb: StringBuilder,
        p: DocBlock.Paragraph,
        mediaRelMap: Map<String, String>,
        nextDocPrId: () -> Int,
    ) {
        sb.append("<w:p><w:pPr>")
        if (p.style != ParagraphStyle.NORMAL) {
            sb.append("""<w:pStyle w:val="${p.style.styleId}"/>""")
        }
        if (p.hasPageBreakBefore) {
            sb.append("<w:pageBreakBefore/>")
        }
        if (p.listType == ListType.BULLET || p.listType == ListType.NUMBERED) {
            val numId = if (p.listType == ListType.BULLET) "1" else "2"
            sb.append("""<w:numPr><w:ilvl w:val="${p.listLevel}"/><w:numId w:val="$numId"/></w:numPr>""")
        }
        val beforeTw = (p.spaceBeforePt * 20f).toInt().coerceAtLeast(0)
        val afterTw = (p.spaceAfterPt * 20f).toInt().coerceAtLeast(0)
        val lineTw = (p.lineSpacingMultiplier * 240f).toInt().coerceIn(240, 720)
        sb.append("""<w:spacing w:before="$beforeTw" w:after="$afterTw" w:line="$lineTw" w:lineRule="auto"/>""")
        if (p.indentStartPt > 0f) {
            val indTw = (p.indentStartPt * 20f).toInt()
            sb.append("""<w:ind w:start="$indTw"/>""")
        }
        if (p.shadingHex != null) {
            sb.append("""<w:shd w:val="clear" w:color="auto" w:fill="${p.shadingHex}"/>""")
        }
        if (p.hasBottomBorder || p.hasStartAccentBorder) {
            sb.append("<w:pBdr>")
            if (p.hasBottomBorder) {
                sb.append("""<w:bottom w:val="single" w:sz="6" w:space="4" w:color="C8C2B4"/>""")
            }
            if (p.hasStartAccentBorder) {
                val side = if (p.isRtl) "right" else "left"
                sb.append("""<w:$side w:val="single" w:sz="18" w:space="8" w:color="1B4D5C"/>""")
            }
            sb.append("</w:pBdr>")
        }
        if (p.isRtl) {
            sb.append("<w:bidi/>")
        }
        sb.append("""<w:jc w:val="${p.alignment.ooxmlValue}"/>""")
        sb.append("</w:pPr>")

        if (p.listType == ListType.CHECKLIST) {
            val box = if (p.isChecked) "☑ " else "☐ "
            sb.append("""<w:r><w:rPr><w:color w:val="1B4D5C"/></w:rPr><w:t xml:space="preserve">$box</w:t></w:r>""")
        }

        p.runs.forEach { run ->
            if (run.isPageBreak) {
                sb.append("""<w:r><w:br w:type="page"/></w:r>""")
            }
            if (run.embeddedImagePath != null) {
                val rId = mediaRelMap[run.embeddedImagePath]
                if (rId != null) {
                    val cx = (run.imageWidthPt * 12700f).toLong()
                    val cy = (run.imageHeightPt * 12700f).toLong()
                    val docPrId = nextDocPrId()
                    sb.append(
                        """<w:r><w:drawing><wp:inline distT="0" distB="0" distL="0" distR="0">""" +
                            """<wp:extent cx="$cx" cy="$cy"/>""" +
                            """<wp:docPr id="$docPrId" name="Image $docPrId"/>""" +
                            """<a:graphic><a:graphicData uri="http://schemas.openxmlformats.org/drawingml/2006/picture">""" +
                            """<pic:pic><pic:nvPicPr><pic:cNvPr id="$docPrId" name="img$docPrId"/><pic:cNvPicPr/></pic:nvPicPr>""" +
                            """<pic:blipFill><a:blip r:embed="$rId"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill>""" +
                            """<pic:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="$cx" cy="$cy"/></a:xfrm>""" +
                            """<a:prstGeom prst="rect"><a:avLst/></a:prstGeom></pic:spPr></pic:pic>""" +
                            """</a:graphicData></a:graphic></wp:inline></w:drawing></w:r>"""
                    )
                }
            }
            if (run.text.isNotEmpty() || (run.embeddedImagePath == null && !run.isPageBreak)) {
                sb.append("<w:r><w:rPr>")
                val fontEsc = escapeXml(run.fontFamily)
                sb.append(
                    """<w:rFonts w:ascii="$fontEsc" w:hAnsi="$fontEsc" w:cs="$fontEsc" w:eastAsia="$fontEsc"/>"""
                )
                if (run.isBold) sb.append("<w:b/><w:bCs/>")
                if (run.isItalic) sb.append("<w:i/><w:iCs/>")
                if (run.isUnderline) sb.append("""<w:u w:val="single"/>""")
                if (run.isStrikethrough) sb.append("<w:strike/>")
                if (run.isSubscript) sb.append("""<w:vertAlign w:val="subscript"/>""")
                else if (run.isSuperscript) sb.append("""<w:vertAlign w:val="superscript"/>""")
                sb.append("""<w:color w:val="${run.textColorHex}"/>""")
                val szHalf = (run.fontSizePt * 2f).toInt().coerceIn(12, 192)
                sb.append("""<w:sz w:val="$szHalf"/><w:szCs w:val="$szHalf"/>""")
                if (run.highlightColorHex != null) {
                    sb.append("""<w:shd w:val="clear" w:color="auto" w:fill="${run.highlightColorHex}"/>""")
                }
                if (p.isRtl) sb.append("<w:rtl/>")
                sb.append("</w:rPr>")

                val lines = run.text.split("\n")
                lines.forEachIndexed { lineIdx, segment ->
                    if (lineIdx > 0) sb.append("<w:br/>")
                    val tabs = segment.split("\t")
                    tabs.forEachIndexed { tabIdx, chunk ->
                        if (tabIdx > 0) sb.append("<w:tab/>")
                        if (chunk.isNotEmpty()) {
                            sb.append("""<w:t xml:space="preserve">${escapeXml(chunk)}</w:t>""")
                        }
                    }
                }
                sb.append("</w:r>")
            }
        }
        sb.append("</w:p>")
    }

    private fun appendTableXml(
        sb: StringBuilder,
        table: DocBlock.Table,
        mediaRelMap: Map<String, String>,
        nextDocPrId: () -> Int,
    ) {
        sb.append("<w:tbl><w:tblPr>")
        sb.append("""<w:tblW w:w="5000" w:type="pct"/>""")
        if (table.isRtl) sb.append("<w:bidiVisual/>")
        val bc = table.borderColorHex
        sb.append(
            """<w:tblBorders>""" +
                """<w:top w:val="single" w:sz="4" w:space="0" w:color="$bc"/>""" +
                """<w:left w:val="single" w:sz="4" w:space="0" w:color="$bc"/>""" +
                """<w:bottom w:val="single" w:sz="4" w:space="0" w:color="$bc"/>""" +
                """<w:right w:val="single" w:sz="4" w:space="0" w:color="$bc"/>""" +
                """<w:insideH w:val="single" w:sz="4" w:space="0" w:color="$bc"/>""" +
                """<w:insideV w:val="single" w:sz="4" w:space="0" w:color="$bc"/>""" +
                """</w:tblBorders>"""
        )
        sb.append("</w:tblPr>")

        val colCount = table.rows.maxOfOrNull { it.cells.size } ?: 1
        sb.append("<w:tblGrid>")
        val weights = if (table.columnWeights.size == colCount) {
            table.columnWeights
        } else {
            List(colCount) { 1f }
        }
        val totalW = weights.sum().coerceAtLeast(1f)
        weights.forEach { w ->
            val colTw = ((w / totalW) * 9000f).toInt().coerceAtLeast(400)
            sb.append("""<w:gridCol w:w="$colTw"/>""")
        }
        sb.append("</w:tblGrid>")

        table.rows.forEach { row ->
            sb.append("<w:tr>")
            if (row.isHeader) sb.append("<w:trPr><w:tblHeader/></w:trPr>")
            row.cells.forEach { cell ->
                sb.append("<w:tc><w:tcPr>")
                if (cell.shadingHex != null) {
                    sb.append("""<w:shd w:val="clear" w:color="auto" w:fill="${cell.shadingHex}"/>""")
                }
                sb.append(
                    """<w:tcMar><w:top w:w="90" w:type="dxa"/><w:bottom w:w="90" w:type="dxa"/>""" +
                        """<w:left w:w="130" w:type="dxa"/><w:right w:w="130" w:type="dxa"/></w:tcMar>"""
                )
                sb.append("</w:tcPr>")
                cell.paragraphs.forEach { p ->
                    appendParagraphXml(sb, p, mediaRelMap, nextDocPrId)
                }
                sb.append("</w:tc>")
            }
            sb.append("</w:tr>")
        }
        sb.append("</w:tbl>")
    }

    private fun ensureRel(relsXml: String, id: String, type: String, target: String): String {
        if (relsXml.contains("""Target="$target"""") || relsXml.contains("""Id="$id"""")) {
            return relsXml
        }
        val tag = """<Relationship Id="$id" Type="$type" Target="$target"/>"""
        return relsXml.replace("</Relationships>", "$tag</Relationships>")
    }

    private fun ensureContentTypeExtension(ctXml: String, ext: String, contentType: String): String {
        if (ctXml.contains("""Extension="$ext"""")) return ctXml
        val tag = """<Default Extension="$ext" ContentType="$contentType"/>"""
        return ctXml.replace("</Types>", "$tag</Types>")
    }

    private fun ensureEmbedTrueTypeFonts(settingsXml: String): String {
        var result = settingsXml
        if (!result.contains("embedTrueTypeFonts")) {
            result = result.replace(
                "</w:settings>",
                """<w:embedTrueTypeFonts/><w:saveSubsetFonts w:val="0"/></w:settings>"""
            )
        }
        return result
    }

    private fun buildFontTableXml(embeddedFonts: List<EmbeddedFontRecord>): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append(
            """<w:fonts xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main" """ +
                """xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">"""
        )
        embeddedFonts.forEach { ef ->
            sb.append("""<w:font w:name="${escapeXml(ef.familyName)}">""")
            sb.append("""<w:charset w:val="B2"/>""")
            sb.append("""<w:family w:val="auto"/>""")
            sb.append("""<w:pitch w:val="variable"/>""")
            sb.append("""<w:embedRegular r:id="${ef.rId}" w:fontKey="${ef.fontKeyGuid}"/>""")
            sb.append("</w:font>")
        }
        sb.append("</w:fonts>")
        return sb.toString()
    }

    private fun buildFontTableRelsXml(embeddedFonts: List<EmbeddedFontRecord>): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        embeddedFonts.forEach { ef ->
            sb.append(
                """<Relationship Id="${ef.rId}" """ +
                    """Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/font" """ +
                    """Target="${ef.relTarget}"/>"""
            )
        }
        sb.append("</Relationships>")
        return sb.toString()
    }

    private fun escapeXml(input: String): String = buildString(input.length) {
        for (ch in input) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> if (ch.code >= 0x20 || ch == '\n' || ch == '\t' || ch == '\r') append(ch)
            }
        }
    }

    private fun defaultContentTypesXml() =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""" +
            """<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""" +
            """<Default Extension="xml" ContentType="application/xml"/>""" +
            """<Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>""" +
            """<Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/>""" +
            """<Override PartName="/word/numbering.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.numbering+xml"/>""" +
            """<Override PartName="/word/settings.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.settings+xml"/>""" +
            """<Override PartName="/word/fontTable.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.fontTable+xml"/>""" +
            """</Types>"""

    private fun defaultRootRelsXml() =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
            """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>""" +
            """</Relationships>"""

    private fun defaultDocumentRelsXml() =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
            """</Relationships>"""

    private fun defaultSettingsXml() =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<w:settings xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">""" +
            """<w:defaultTabStop w:val="720"/></w:settings>"""

    private fun defaultFontTableXml() =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<w:fonts xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"/>"""

    private fun defaultStylesXml(defaultFont: String): String {
        val f = escapeXml(defaultFont)
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">""" +
            """<w:docDefaults><w:rPrDefault><w:rPr>""" +
            """<w:rFonts w:ascii="$f" w:hAnsi="$f" w:cs="$f" w:eastAsia="$f"/>""" +
            """<w:sz w:val="28"/><w:szCs w:val="28"/></w:rPr></w:rPrDefault></w:docDefaults>""" +
            """<w:style w:type="paragraph" w:default="1" w:styleId="Normal"><w:name w:val="Normal"/></w:style>""" +
            """<w:style w:type="paragraph" w:styleId="Title"><w:name w:val="Title"/><w:rPr><w:b/><w:bCs/><w:sz w:val="52"/><w:szCs w:val="52"/></w:rPr></w:style>""" +
            """<w:style w:type="paragraph" w:styleId="Subtitle"><w:name w:val="Subtitle"/><w:rPr><w:sz w:val="36"/><w:szCs w:val="36"/><w:color w:val="536066"/></w:rPr></w:style>""" +
            """<w:style w:type="paragraph" w:styleId="Heading1"><w:name w:val="heading 1"/><w:rPr><w:b/><w:bCs/><w:sz w:val="44"/><w:szCs w:val="44"/><w:color w:val="1B4D5C"/></w:rPr></w:style>""" +
            """<w:style w:type="paragraph" w:styleId="Heading2"><w:name w:val="heading 2"/><w:rPr><w:b/><w:bCs/><w:sz w:val="36"/><w:szCs w:val="36"/><w:color w:val="1B4D5C"/></w:rPr></w:style>""" +
            """<w:style w:type="paragraph" w:styleId="Heading3"><w:name w:val="heading 3"/><w:rPr><w:b/><w:bCs/><w:sz w:val="32"/><w:szCs w:val="32"/></w:rPr></w:style>""" +
            """<w:style w:type="paragraph" w:styleId="Quote"><w:name w:val="Quote"/><w:rPr><w:i/><w:iCs/><w:color w:val="536066"/></w:rPr></w:style>""" +
            """</w:styles>"""
    }

    private fun defaultNumberingXml() =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<w:numbering xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">""" +
            """<w:abstractNum w:abstractNumId="0"><w:lvl w:ilvl="0"><w:start w:val="1"/>""" +
            """<w:numFmt w:val="bullet"/><w:lvlText w:val="•"/><w:lvlJc w:val="left"/>""" +
            """<w:pPr><w:ind w:left="540" w:hanging="260"/></w:pPr></w:lvl></w:abstractNum>""" +
            """<w:abstractNum w:abstractNumId="1"><w:lvl w:ilvl="0"><w:start w:val="1"/>""" +
            """<w:numFmt w:val="decimal"/><w:lvlText w:val="%1."/><w:lvlJc w:val="left"/>""" +
            """<w:pPr><w:ind w:left="540" w:hanging="280"/></w:pPr></w:lvl></w:abstractNum>""" +
            """<w:num w:numId="1"><w:abstractNumId w:val="0"/></w:num>""" +
            """<w:num w:numId="2"><w:abstractNumId w:val="1"/></w:num>""" +
            """</w:numbering>"""
}
