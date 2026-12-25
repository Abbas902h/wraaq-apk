package com.example.core.font

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.Inflater

/**
 * Pure-Kotlin spec-compliant WOFF 1.0 -> SFNT (TTF/OTF) decoder.
 * Ref: W3C WOFF File Format 1.0.
 */
object Woff1Decoder {
    private const val WOFF1_SIGNATURE = 0x774F4646 // 'wOFF'
    private const val HEADER_SIZE = 44
    private const val ENTRY_SIZE = 20

    fun decode(woffBytes: ByteArray): ByteArray {
        require(woffBytes.size >= HEADER_SIZE) { "ملف WOFF تالف أو غير مكتمل." }
        val buf = ByteBuffer.wrap(woffBytes).order(ByteOrder.BIG_ENDIAN)

        val signature = buf.getInt(0)
        require(signature == WOFF1_SIGNATURE) { "توقيع ملف WOFF غير صالح." }

        val flavor = buf.getInt(4)
        val numTables = buf.getShort(12).toInt() and 0xFFFF
        require(numTables in 1..256) { "عدد جداول الخط في ملف WOFF غير صالح." }
        require(woffBytes.size >= HEADER_SIZE + numTables * ENTRY_SIZE) {
            "فهرس جداول ملف WOFF غير مكتمل."
        }

        val tables = ArrayList<SfntTableInput>(numTables)
        var pos = HEADER_SIZE
        for (i in 0 until numTables) {
            val tag = woffBytes.copyOfRange(pos, pos + 4)
            val offset = buf.getInt(pos + 4).toLong() and 0xFFFFFFFFL
            val compLength = buf.getInt(pos + 8).toLong() and 0xFFFFFFFFL
            val origLength = buf.getInt(pos + 12).toLong() and 0xFFFFFFFFL
            val origChecksum = buf.getInt(pos + 16)
            pos += ENTRY_SIZE

            require(offset + compLength <= woffBytes.size) {
                "بيانات جدول الخط تتجاوز حجم ملف WOFF."
            }

            val compData = woffBytes.copyOfRange(offset.toInt(), (offset + compLength).toInt())
            val origData = if (compLength < origLength) {
                inflateZlib(compData, origLength.toInt())
            } else {
                compData
            }
            require(origData.size == origLength.toInt()) {
                "فشل فك ضغط جدول الخط في ملف WOFF."
            }

            tables.add(
                SfntTableInput(
                    tag = String(tag, Charsets.ISO_8859_1),
                    data = origData,
                    checksum = origChecksum,
                )
            )
        }

        return SfntWriterAndMeta.buildSfnt(flavor, tables)
    }

    private fun inflateZlib(compressed: ByteArray, expectedSize: Int): ByteArray {
        val inflater = Inflater()
        return try {
            inflater.setInput(compressed)
            val out = ByteArrayOutputStream(expectedSize.coerceAtLeast(256))
            val tmp = ByteArray(8192)
            while (!inflater.finished()) {
                val count = inflater.inflate(tmp)
                if (count > 0) {
                    out.write(tmp, 0, count)
                } else if (inflater.needsDictionary() || inflater.needsInput()) {
                    break
                }
            }
            out.toByteArray()
        } finally {
            inflater.end()
        }
    }
}
