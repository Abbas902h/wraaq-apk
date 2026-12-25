package com.example.core.font

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.Charset
import kotlin.math.floor
import kotlin.math.log2

data class SfntTableInput(
    val tag: String,
    val data: ByteArray,
    val checksum: Int = 0,
)

/**
 * Builds valid SFNT (TTF/OTF) binaries with recalculated checksums and
 * extracts OpenType `name` table metadata (supporting Arabic & English UTF-16BE).
 */
object SfntWriterAndMeta {

    fun detectFormat(bytes: ByteArray, fileName: String): FontFormat {
        if (bytes.size >= 4) {
            val sig = ByteBuffer.wrap(bytes, 0, 4).order(ByteOrder.BIG_ENDIAN).int
            when (sig) {
                0x774F4646 -> return FontFormat.WOFF
                0x774F4632 -> return FontFormat.WOFF2
                0x4F54544F -> return FontFormat.OTF
                0x00010000, 0x74727565 -> return FontFormat.TTF
            }
        }
        val lower = fileName.lowercase()
        return when {
            lower.endsWith(".woff2") -> FontFormat.WOFF2
            lower.endsWith(".woff") -> FontFormat.WOFF
            lower.endsWith(".otf") -> FontFormat.OTF
            lower.endsWith(".ttf") -> FontFormat.TTF
            else -> FontFormat.UNKNOWN
        }
    }

    fun convertToSfnt(bytes: ByteArray, originalFormat: FontFormat): ByteArray {
        return when (originalFormat) {
            FontFormat.WOFF -> Woff1Decoder.decode(bytes)
            FontFormat.WOFF2 -> Woff2Decoder.decode(bytes)
            FontFormat.TTF, FontFormat.OTF -> bytes
            FontFormat.UNKNOWN -> error("صيغة الخط غير مدعومة. الصيغ المدعومة: TTF, OTF, WOFF, WOFF2.")
        }
    }

    fun buildSfnt(flavor: Int, inputTables: List<SfntTableInput>): ByteArray {
        // SFNT requires table directory entries sorted strictly ascending by tag bytes.
        val tables = inputTables.sortedBy { it.tag }
        val numTables = tables.size

        val maxPow2 = if (numTables > 0) 1 shl floor(log2(numTables.toDouble())).toInt() else 1
        val searchRange = maxPow2 * 16
        val entrySelector = floor(log2(numTables.coerceAtLeast(1).toDouble())).toInt()
        val rangeShift = numTables * 16 - searchRange

        val headerSize = 12
        val dirSize = numTables * 16
        var dataOffset = headerSize + dirSize
        val alignedOffsets = IntArray(numTables)
        val paddedSizes = IntArray(numTables)
        val checksums = IntArray(numTables)

        var headTableIndex = -1
        for (i in tables.indices) {
            val t = tables[i]
            val cleanData = if (t.tag == "head" && t.data.size >= 12) {
                headTableIndex = i
                t.data.copyOf().also {
                    // Zero out checkSumAdjustment before computing checksums
                    it[8] = 0; it[9] = 0; it[10] = 0; it[11] = 0
                }
            } else {
                t.data
            }
            alignedOffsets[i] = dataOffset
            val pad = (4 - (cleanData.size % 4)) % 4
            paddedSizes[i] = cleanData.size + pad
            checksums[i] = computeChecksum(cleanData)
            dataOffset += paddedSizes[i]
        }

        val out = ByteArray(dataOffset)
        val buf = ByteBuffer.wrap(out).order(ByteOrder.BIG_ENDIAN)

        // SFNT Offset Table
        buf.putInt(flavor)
        buf.putShort(numTables.toShort())
        buf.putShort(searchRange.toShort())
        buf.putShort(entrySelector.toShort())
        buf.putShort(rangeShift.toShort())

        // Table Directory
        for (i in tables.indices) {
            val tagBytes = tables[i].tag.padEnd(4, ' ').substring(0, 4).toByteArray(Charsets.ISO_8859_1)
            buf.put(tagBytes)
            buf.putInt(checksums[i])
            buf.putInt(alignedOffsets[i])
            buf.putInt(tables[i].data.size)
        }

        // Table Payloads
        for (i in tables.indices) {
            val src = if (i == headTableIndex && tables[i].data.size >= 12) {
                tables[i].data.copyOf().also {
                    it[8] = 0; it[9] = 0; it[10] = 0; it[11] = 0
                }
            } else {
                tables[i].data
            }
            System.arraycopy(src, 0, out, alignedOffsets[i], src.size)
        }

        // Compute head.checkSumAdjustment = 0xB1B0AFBA - wholeFileChecksum
        if (headTableIndex >= 0) {
            val wholeChecksum = computeChecksum(out)
            val adjustment = (0xB1B0AFBBL - (wholeChecksum.toLong() and 0xFFFFFFFFL)).toInt()
            val adjPos = alignedOffsets[headTableIndex] + 8
            buf.putInt(adjPos, adjustment)
        }

        return out
    }

    fun computeChecksum(data: ByteArray): Int {
        var sum = 0L
        var i = 0
        while (i + 3 < data.size) {
            val v = ((data[i].toLong() and 0xFF) shl 24) or
                ((data[i + 1].toLong() and 0xFF) shl 16) or
                ((data[i + 2].toLong() and 0xFF) shl 8) or
                (data[i + 3].toLong() and 0xFF)
            sum = (sum + v) and 0xFFFFFFFFL
            i += 4
        }
        if (i < data.size) {
            var v = 0L
            var shift = 24
            while (i < data.size) {
                v = v or ((data[i].toLong() and 0xFF) shl shift)
                shift -= 8
                i++
            }
            sum = (sum + v) and 0xFFFFFFFFL
        }
        return sum.toInt()
    }

    fun extractMetadata(sfntBytes: ByteArray, fallbackFileName: String): FontMetadata {
        val cleanFallback = fallbackFileName
            .substringBeforeLast('.')
            .replace('_', ' ')
            .replace('-', ' ')
            .trim()
            .ifBlank { "Custom Font" }

        var hasCff = false
        val names = HashMap<Int, Pair<Int, String>>() // nameID -> (priority, value)

        runCatching {
            val buf = ByteBuffer.wrap(sfntBytes).order(ByteOrder.BIG_ENDIAN)
            val sfntVersion = buf.getInt(0)
            hasCff = (sfntVersion == 0x4F54544F)
            val numTables = buf.getShort(4).toInt() and 0xFFFF
            var nameOffset = -1
            var nameLength = 0
            for (i in 0 until numTables) {
                val entryOff = 12 + i * 16
                if (entryOff + 16 > sfntBytes.size) break
                val tag = String(sfntBytes, entryOff, 4, Charsets.ISO_8859_1)
                if (tag == "name") {
                    nameOffset = buf.getInt(entryOff + 8)
                    nameLength = buf.getInt(entryOff + 12)
                } else if (tag == "CFF " || tag == "CFF2") {
                    hasCff = true
                }
            }
            if (nameOffset >= 0 && nameOffset + 6 <= sfntBytes.size && nameLength >= 6) {
                val count = buf.getShort(nameOffset + 2).toInt() and 0xFFFF
                val stringStorageOff = nameOffset + (buf.getShort(nameOffset + 4).toInt() and 0xFFFF)
                for (i in 0 until count) {
                    val recOff = nameOffset + 6 + i * 12
                    if (recOff + 12 > sfntBytes.size) break
                    val platformId = buf.getShort(recOff).toInt() and 0xFFFF
                    val encodingId = buf.getShort(recOff + 2).toInt() and 0xFFFF
                    val langId = buf.getShort(recOff + 4).toInt() and 0xFFFF
                    val nameId = buf.getShort(recOff + 6).toInt() and 0xFFFF
                    val length = buf.getShort(recOff + 8).toInt() and 0xFFFF
                    val strOff = stringStorageOff + (buf.getShort(recOff + 10).toInt() and 0xFFFF)
                    if (strOff < 0 || strOff + length > sfntBytes.size || length == 0) continue

                    val decoded = when (platformId) {
                        3 -> String(sfntBytes, strOff, length, Charset.forName("UTF-16BE"))
                        0 -> String(sfntBytes, strOff, length, Charset.forName("UTF-16BE"))
                        1 -> String(sfntBytes, strOff, length, Charsets.ISO_8859_1)
                        else -> continue
                    }.trim()
                    if (decoded.isBlank()) continue

                    val priority = when {
                        platformId == 3 && langId == 0x0409 -> 100 // US English Windows BMP
                        platformId == 3 && (langId and 0xFF) == 0x01 -> 95 // Arabic Windows BMP
                        platformId == 3 && encodingId == 1 -> 80
                        platformId == 0 -> 70
                        platformId == 1 && langId == 0 -> 50
                        else -> 20
                    }
                    val existing = names[nameId]
                    if (existing == null || priority > existing.first) {
                        names[nameId] = priority to decoded
                    }
                }
            }
        }

        val family = names[16]?.second ?: names[1]?.second ?: cleanFallback
        val subfamily = names[17]?.second ?: names[2]?.second ?: "Regular"
        val fullName = names[4]?.second ?: family
        val postScript = names[6]?.second ?: family.replace(" ", "")
        val lowerSub = subfamily.lowercase()
        return FontMetadata(
            familyName = family,
            subfamilyName = subfamily,
            fullName = fullName,
            postScriptName = postScript,
            isBold = "bold" in lowerSub || "black" in lowerSub || "heavy" in lowerSub,
            isItalic = "italic" in lowerSub || "oblique" in lowerSub,
            isCffOutlines = hasCff,
        )
    }
}
