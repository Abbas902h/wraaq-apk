package com.example

import com.example.core.docx.DocBlock
import com.example.core.docx.DocumentPaginator
import com.example.core.docx.DocumentSegment
import com.example.core.docx.DocxDocumentModel
import com.example.core.docx.DocxExporter
import com.example.core.docx.DocxParser
import com.example.core.docx.DocxTemplates
import com.example.core.docx.DocumentTemplate
import com.example.core.docx.ListType
import com.example.core.docx.PageSetup
import com.example.core.docx.ParagraphAlignment
import com.example.core.docx.ParagraphStyle
import com.example.core.docx.TableCell
import com.example.core.docx.TableRow
import com.example.core.docx.TextRun
import com.example.core.docx.UnifiedDocumentEngine
import com.example.core.font.FontFormat
import com.example.core.font.SfntTableInput
import com.example.core.font.SfntWriterAndMeta
import com.example.core.font.Woff1Decoder
import androidx.compose.ui.text.TextRange
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class WarraqCoreEngineTest {

    @Test
    fun docxRoundTripPreservesArabicFormattingTablesAndPageSetup() {
        val templateDoc = DocxTemplates.create(DocumentTemplate.REPORT, defaultFont = "Amiri")
        val customDoc = templateDoc.copy(
            blocks = templateDoc.blocks + listOf(
                DocBlock.Paragraph(
                    runs = listOf(
                        TextRun(
                            text = "نص عربي ملوّن ",
                            fontFamily = "Tajawal",
                            fontSizePt = 16f,
                            isBold = true,
                            isUnderline = true,
                            textColorHex = "B86B35",
                            highlightColorHex = "FFF3B0",
                        ),
                        TextRun(
                            text = "CustomFont",
                            fontFamily = "Cairo",
                            fontSizePt = 14f,
                            isItalic = true,
                            textColorHex = "1B4D5C",
                        ),
                    ),
                    alignment = ParagraphAlignment.JUSTIFY,
                    isRtl = true,
                    listType = ListType.NUMBERED,
                ),
                DocBlock.Table(
                    isRtl = true,
                    rows = listOf(
                        TableRow(
                            isHeader = true,
                            cells = listOf(TableCell(paragraphs = listOf(DocBlock.Paragraph(runs = listOf(TextRun(text = "الاسم", fontFamily = "Amiri")))))),
                        ),
                        TableRow(
                            cells = listOf(TableCell(paragraphs = listOf(DocBlock.Paragraph(runs = listOf(TextRun(text = "وراق", fontFamily = "Amiri")))))),
                        ),
                    ),
                ),
            )
        )

        val exportedBytes = DocxExporter.export(customDoc, embedCustomFonts = false)
        assertTrue(exportedBytes.isNotEmpty())

        val parsed = DocxParser.parse(exportedBytes, customDoc.title)
        assertEquals(customDoc.pageSetup.widthTwips, parsed.pageSetup.widthTwips)
        assertTrue(parsed.blocks.any { it is DocBlock.Table })

        val coloredParagraph = parsed.blocks
            .filterIsInstance<DocBlock.Paragraph>()
            .firstOrNull { it.plainText.contains("نص عربي ملوّن") }
        assertTrue("Expected multi-run Arabic paragraph to round-trip", coloredParagraph != null)
        assertEquals(ParagraphAlignment.JUSTIFY, coloredParagraph!!.alignment)
        assertTrue(coloredParagraph.isRtl)
        assertEquals(ListType.NUMBERED, coloredParagraph.listType)

        val firstRun = coloredParagraph.runs.first()
        assertEquals("Tajawal", firstRun.fontFamily)
        assertEquals(16f, firstRun.fontSizePt, 0.1f)
        assertTrue(firstRun.isBold)
        assertTrue(firstRun.isUnderline)
        assertEquals("B86B35", firstRun.textColorHex)
        assertEquals("FFF3B0", firstRun.highlightColorHex)
    }

    @Test
    fun odttfObfuscationIsSymmetric() {
        val sampleFontBytes = ByteArray(128) { idx -> (idx * 7 + 3).toByte() }
        val guid = "{A1B2C3D4-E5F6-4789-90AB-CDEF01234567}"
        val obfuscated = DocxExporter.obfuscateOdttf(sampleFontBytes, guid)
        val restored = DocxExporter.obfuscateOdttf(obfuscated, guid)
        assertArrayEquals(sampleFontBytes, restored)
    }

    @Test
    fun woff1DecoderRestoresSfntAndExtractsMetadata() {
        // Use a realistic compressible string inside the `name` table so zlib shrinks it
        val familyNameBytes = "Warraq Arabic Warraq Arabic Warraq Arabic".toByteArray(Charsets.UTF_16BE)
        val nameTable = ByteBuffer.allocate(6 + 12 + familyNameBytes.size).order(ByteOrder.BIG_ENDIAN).apply {
            putShort(0) // format
            putShort(1) // count
            putShort((6 + 12).toShort()) // stringOffset
            // NameRecord (platform 3, encoding 1, lang 0x0409, nameID 1)
            putShort(3)
            putShort(1)
            putShort(0x0409)
            putShort(1)
            putShort(familyNameBytes.size.toShort())
            putShort(0)
            put(familyNameBytes)
        }.array()

        val headTable = ByteArray(54)
        val origSfnt = SfntWriterAndMeta.buildSfnt(
            flavor = 0x00010000,
            inputTables = listOf(
                SfntTableInput("head", headTable),
                SfntTableInput("name", nameTable),
            ),
        )

        // Wrap `name` compressed with zlib per WOFF 1.0 spec (store compressed only if smaller)
        val deflated = deflateZlib(nameTable)
        val storedName = if (deflated.size < nameTable.size) deflated else nameTable
        val tableDirSize = 2 * 20
        val headOffset = 44 + tableDirSize
        val nameOffset = headOffset + headTable.size
        val totalLen = nameOffset + storedName.size

        val woffOut = ByteArrayOutputStream()
        val hdr = ByteBuffer.allocate(44).order(ByteOrder.BIG_ENDIAN).apply {
            putInt(0x774F4646) // 'wOFF'
            putInt(0x00010000) // flavor
            putInt(totalLen)
            putShort(2) // numTables
            putShort(0) // reserved
            putInt(origSfnt.size)
            putShort(1); putShort(0) // version
            putInt(0); putInt(0); putInt(0) // meta
            putInt(0); putInt(0) // priv
        }.array()
        woffOut.write(hdr)

        fun writeEntry(tag: String, offset: Int, compLen: Int, origLen: Int, csum: Int) {
            val e = ByteBuffer.allocate(20).order(ByteOrder.BIG_ENDIAN).apply {
                put(tag.toByteArray(Charsets.ISO_8859_1))
                putInt(offset)
                putInt(compLen)
                putInt(origLen)
                putInt(csum)
            }.array()
            woffOut.write(e)
        }

        writeEntry("head", headOffset, headTable.size, headTable.size, SfntWriterAndMeta.computeChecksum(headTable))
        writeEntry("name", nameOffset, storedName.size, nameTable.size, SfntWriterAndMeta.computeChecksum(nameTable))
        woffOut.write(headTable)
        woffOut.write(storedName)

        val woffBytes = woffOut.toByteArray()
        assertEquals(FontFormat.WOFF, SfntWriterAndMeta.detectFormat(woffBytes, "test.bin"))

        val decodedSfnt = Woff1Decoder.decode(woffBytes)
        assertEquals(FontFormat.TTF, SfntWriterAndMeta.detectFormat(decodedSfnt, "out.ttf"))

        val meta = SfntWriterAndMeta.extractMetadata(decodedSfnt, "fallback.woff")
        assertEquals("Warraq Arabic Warraq Arabic Warraq Arabic", meta.familyName)
    }

    @Test
    fun detectFontFormatRecognizesMagicSignatures() {
        assertEquals(FontFormat.WOFF2, SfntWriterAndMeta.detectFormat("wOF2\u0000\u0001\u0000\u0000".toByteArray(), "x"))
        assertEquals(FontFormat.WOFF, SfntWriterAndMeta.detectFormat("wOFF\u0000\u0001\u0000\u0000".toByteArray(), "x"))
        assertEquals(FontFormat.OTF, SfntWriterAndMeta.detectFormat("OTTO\u0000\u000C\u0000\u0000".toByteArray(), "x"))
        assertEquals(FontFormat.TTF, SfntWriterAndMeta.detectFormat(byteArrayOf(0, 1, 0, 0), "x"))
    }

    @Test
    fun docxParserHandlesBomBackslashRelsSdtInsAlternateContentAndVertAlign() {
        val relsXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
              <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word\document2.xml"/>
            </Relationships>
        """.trimIndent()

        val docXml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"
                        xmlns:mc="http://schemas.openxmlformats.org/markup-compatibility/2006">
              <w:body>
                <w:sdt>
                  <w:sdtContent>
                    <w:p><w:r><w:t>محتوى SDT</w:t></w:r></w:p>
                  </w:sdtContent>
                </w:sdt>
                <w:p>
                  <w:r><w:t>بداية </w:t></w:r>
                  <w:ins><w:r><w:t>مُدرج</w:t></w:r></w:ins>
                  <w:del><w:r><w:delText>محذوف</w:delText></w:r></w:del>
                  <w:r><w:rPr><w:vertAlign w:val="superscript"/></w:rPr><w:t>2</w:t></w:r>
                </w:p>
                <mc:AlternateContent>
                  <mc:Choice Requires="wps">
                    <w:p><w:r><w:t>اختيار أساسي</w:t></w:r></w:p>
                  </mc:Choice>
                  <mc:Fallback>
                    <w:p><w:r><w:t>بديل مكرر</w:t></w:r></w:p>
                  </mc:Fallback>
                </mc:AlternateContent>
                <w:sectPr/>
              </w:body>
            </w:document>
        """.trimIndent()

        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
        val zipBytes = ByteArrayOutputStream().use { baos ->
            ZipOutputStream(baos).use { zos ->
                zos.putNextEntry(ZipEntry("_rels\\.rels"))
                zos.write(relsXml.toByteArray(Charsets.UTF_8))
                zos.closeEntry()

                zos.putNextEntry(ZipEntry("word\\document2.xml"))
                zos.write(bom + docXml.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            baos.toByteArray()
        }

        val parsed = DocxParser.parse(zipBytes, "RealWorld")
        val paragraphs = parsed.blocks.filterIsInstance<DocBlock.Paragraph>()
        val allText = paragraphs.joinToString("\n") { it.plainText }

        assertTrue("Should unwrap w:sdt content", allText.contains("محتوى SDT"))
        assertTrue("Should include w:ins text", allText.contains("مُدرج"))
        assertFalse("Should skip w:del text", allText.contains("محذوف"))
        assertTrue("Should include mc:Choice", allText.contains("اختيار أساسي"))
        assertFalse("Should skip mc:Fallback duplicate", allText.contains("بديل مكرر"))

        val supRun = paragraphs.flatMap { it.runs }.firstOrNull { it.text == "2" }
        assertTrue("Should parse superscript vertAlign", supRun?.isSuperscript == true)
    }

    @Test
    fun docxParserReportsClearArabicErrorForLegacyOleDocAndPdf() {
        val oleBytes = byteArrayOf(0xD0.toByte(), 0xCF.toByte(), 0x11, 0xE0.toByte(), 0, 0, 0, 0)
        val oleErr = runCatching { DocxParser.parse(oleBytes, "legacy") }.exceptionOrNull()
        assertTrue(oleErr?.message?.contains("DOC القديمة") == true)

        val pdfBytes = "%PDF-1.7\n...".toByteArray(Charsets.US_ASCII)
        val pdfErr = runCatching { DocxParser.parse(pdfBytes, "fake") }.exceptionOrNull()
        assertTrue(pdfErr?.message?.contains("PDF") == true)
    }

    @Test
    fun unifiedDocumentEngineSplitsMergesListsAndTransformsCrossParagraph() {
        val baseDoc = DocxDocumentModel(
            title = "Unified",
            blocks = listOf(
                DocBlock.Paragraph(
                    style = ParagraphStyle.HEADING_1,
                    runs = listOf(TextRun(text = "عنوان", fontFamily = "Cairo", fontSizePt = 22f, isBold = true)),
                ),
                DocBlock.Paragraph(
                    listType = ListType.BULLET,
                    runs = listOf(TextRun(text = "بند أول", fontFamily = "Cairo", fontSizePt = 14f)),
                ),
                DocBlock.Table(
                    rows = listOf(TableRow(cells = listOf(TableCell()))),
                ),
                DocBlock.Paragraph(
                    runs = listOf(TextRun(text = "بعد الجدول", fontFamily = "Cairo", fontSizePt = 14f)),
                ),
            ),
        )

        val segments = UnifiedDocumentEngine.segmentize(baseDoc.blocks)
        assertEquals(3, segments.size) // TextFlow, TableBlock, TextFlow
        val firstFlow = segments.first() as DocumentSegment.TextFlow
        assertEquals("عنوان\nبند أول", firstFlow.combinedText)

        // Heading Enter switches new line to NORMAL
        val headingSplit = UnifiedDocumentEngine.applyFlowEdit(baseDoc, firstFlow, "عنوان\n\nبند أول")
        val splitParas = headingSplit.blocks.filterIsInstance<DocBlock.Paragraph>()
        assertEquals(ParagraphStyle.HEADING_1, splitParas[0].style)
        assertEquals(ParagraphStyle.NORMAL, splitParas[1].style)

        // Bullet Enter auto-continues BULLET
        val bulletContinued = UnifiedDocumentEngine.applyFlowEdit(baseDoc, firstFlow, "عنوان\nبند أول\nبند ثان")
        val bulletParas = bulletContinued.blocks.filterIsInstance<DocBlock.Paragraph>()
        assertEquals(ListType.BULLET, bulletParas[1].listType)
        assertEquals(ListType.BULLET, bulletParas[2].listType)

        // Backspace across newline merges paragraphs seamlessly
        val merged = UnifiedDocumentEngine.applyFlowEdit(baseDoc, firstFlow, "عنوانبند أول")
        val mergedFlow = UnifiedDocumentEngine.segmentize(merged.blocks).first() as DocumentSegment.TextFlow
        assertEquals(1, mergedFlow.paragraphs.size)
        assertEquals("عنوانبند أول", mergedFlow.combinedText)

        // Cross-paragraph run transform (bold part of para 0 + para 1)
        val crossTransformed = UnifiedDocumentEngine.applyRunTransformInFlow(
            doc = baseDoc,
            flow = firstFlow,
            selection = TextRange(3, 9), // spans across '\n'
        ) { it.copy(isUnderline = true) }
        val cf = UnifiedDocumentEngine.segmentize(crossTransformed.blocks).first() as DocumentSegment.TextFlow
        assertTrue(cf.paragraphs[0].runs.any { it.isUnderline })
        assertTrue(cf.paragraphs[1].runs.any { it.isUnderline })
        assertTrue(cf.paragraphs[1].runs.any { !it.isUnderline })
    }

    @Test
    fun documentPaginatorSplitsPagesByHeightPageBreakAndTracksListNumbers() {
        val longLine = "هذه فقرة عربية طويلة لاختبار تقسيم الصفحات تلقائياً حسب حجم الورقة والهوامش في وضع تخطيط الطباعة. ".repeat(4)
        val blocks = buildList {
            repeat(12) { idx ->
                add(
                    DocBlock.Paragraph(
                        id = "p_$idx",
                        listType = ListType.NUMBERED,
                        runs = listOf(TextRun(text = longLine, fontFamily = "Cairo", fontSizePt = 14f)),
                        spaceAfterPt = 10f,
                    )
                )
            }
            add(DocBlock.PageBreak(id = "pb_1"))
            add(
                DocBlock.Paragraph(
                    id = "p_after_break",
                    runs = listOf(TextRun(text = "صفحة جديدة بعد الفاصل", fontFamily = "Cairo", fontSizePt = 14f)),
                )
            )
        }
        val doc = DocxDocumentModel(
            title = "Paginated",
            pageSetup = PageSetup(),
            blocks = blocks,
        )

        val pages = DocumentPaginator.paginate(doc)
        assertTrue("Expected at least 3 pages including explicit break, got ${pages.size}", pages.size >= 3)
        assertTrue(pages.all { it.totalPages == pages.size })
        assertEquals(1, pages.first().pageNumber)
        assertEquals(pages.size, pages.last().pageNumber)

        val lastPageText = pages.last().segments
            .filterIsInstance<DocumentSegment.TextFlow>()
            .joinToString("\n") { it.combinedText }
        assertTrue(lastPageText.contains("صفحة جديدة بعد الفاصل"))

        val listOffsets = pages.first().listNumberOffsetByBlockId
        assertEquals(1, listOffsets["p_0"])
        assertEquals(12, listOffsets["p_11"])
    }

    @Test
    fun unifiedEngineChunksLargeDocumentsAndFindsMatchesWithCaseSensitivity() {
        val manyParagraphs = List(45) { idx ->
            DocBlock.Paragraph(
                id = "blk_$idx",
                runs = listOf(
                    TextRun(
                        text = if (idx % 2 == 0) "Hello Warraq $idx" else "hello warraq $idx",
                        fontFamily = "Cairo",
                    )
                ),
            )
        }

        val segments = UnifiedDocumentEngine.segmentize(
            blocks = manyParagraphs,
            maxParagraphsPerFlow = 18,
            maxCharsPerFlow = 2400,
        )
        assertEquals(3, segments.size)
        val flows = segments.filterIsInstance<DocumentSegment.TextFlow>()
        assertEquals(45, flows.sumOf { it.paragraphs.size })

        val caseInsensitive = UnifiedDocumentEngine.findAllMatches(manyParagraphs, "Hello", matchCase = false)
        val caseSensitive = UnifiedDocumentEngine.findAllMatches(manyParagraphs, "Hello", matchCase = true)
        assertEquals(45, caseInsensitive.size)
        assertEquals(23, caseSensitive.size)
    }

    private fun deflateZlib(data: ByteArray): ByteArray {
        val deflater = Deflater()
        return try {
            deflater.setInput(data)
            deflater.finish()
            val out = ByteArrayOutputStream()
            val buf = ByteArray(1024)
            while (!deflater.finished()) {
                val n = deflater.deflate(buf)
                if (n > 0) out.write(buf, 0, n)
            }
            out.toByteArray()
        } finally {
            deflater.end()
        }
    }
}
