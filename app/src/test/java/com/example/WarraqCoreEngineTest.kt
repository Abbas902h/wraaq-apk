package com.example

import com.example.core.docx.DocBlock
import com.example.core.docx.DocxExporter
import com.example.core.docx.DocxParser
import com.example.core.docx.DocxTemplates
import com.example.core.docx.DocumentTemplate
import com.example.core.docx.ListType
import com.example.core.docx.ParagraphAlignment
import com.example.core.docx.TableCell
import com.example.core.docx.TableRow
import com.example.core.docx.TextRun
import com.example.core.font.FontFormat
import com.example.core.font.SfntTableInput
import com.example.core.font.SfntWriterAndMeta
import com.example.core.font.Woff1Decoder
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.Deflater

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
