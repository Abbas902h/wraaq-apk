package com.example.core.font

import org.brotli.dec.BrotliInputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Pure-Kotlin spec-compliant WOFF 2.0 -> SFNT (TTF/OTF) decoder.
 * Uses org.brotli:dec for Brotli stream decompression and implements
 * W3C WOFF2 table directory, glyf/loca transform v0, and hmtx transform v1 reconstruction.
 */
object Woff2Decoder {
    private const val WOFF2_SIGNATURE = 0x774F4632 // 'wOF2'
    private const val HEADER_SIZE = 48

    // Exact 63 known table tags per W3C WOFF2 specification §4.1
    private val KNOWN_TAGS = arrayOf(
        "cmap", "head", "hhea", "hmtx", "maxp", "name", "OS/2", "post",
        "cvt ", "fpgm", "glyf", "loca", "prep", "CFF ", "VORG", "EBDT",
        "EBLC", "gasp", "hdmx", "kern", "LTSH", "PCLT", "VDMX", "vhea",
        "vmtx", "BASE", "GDEF", "GPOS", "GSUB", "EBSC", "JSTF", "MATH",
        "CBDT", "CBLC", "COLR", "CPAL", "SVG ", "sbix", "acnt", "avar",
        "bdat", "bloc", "bsln", "cvar", "fdsc", "feat", "fmtx", "fvar",
        "gvar", "hsty", "just", "lcar", "mort", "morx", "opbd", "prop",
        "trak", "Zapf", "Silf", "Glat", "Gloc", "Feat", "Sill",
    )

    private const val FLAG_MORE_COMPONENTS = 0x0020
    private const val FLAG_WE_HAVE_INSTRUCTIONS = 0x0100
    private const val FLAG_ARG_1_AND_2_ARE_WORDS = 0x0001
    private const val FLAG_WE_HAVE_A_SCALE = 0x0008
    private const val FLAG_WE_HAVE_AN_X_AND_Y_SCALE = 0x0040
    private const val FLAG_WE_HAVE_A_TWO_BY_TWO = 0x0080

    private data class DirectoryEntry(
        val tag: String,
        val transformVersion: Int,
        val origLength: Int,
        val transformLength: Int,
        val isTransformed: Boolean,
    )

    private class Cursor(val data: ByteArray, var pos: Int = 0) {
        fun remaining(): Int = data.size - pos
        fun u8(): Int {
            check(pos < data.size) { "بيانات WOFF2 انتهت بشكل غير متوقع." }
            return data[pos++].toInt() and 0xFF
        }

        fun i8(): Int {
            val v = u8()
            return if (v >= 128) v - 256 else v
        }

        fun u16(): Int {
            val b0 = u8()
            val b1 = u8()
            return (b0 shl 8) or b1
        }

        fun i16(): Int {
            val v = u16()
            return if (v >= 32768) v - 65536 else v
        }

        fun u32(): Long {
            val b0 = u8().toLong()
            val b1 = u8().toLong()
            val b2 = u8().toLong()
            val b3 = u8().toLong()
            return (b0 shl 24) or (b1 shl 16) or (b2 shl 8) or b3
        }

        fun bytes(count: Int): ByteArray {
            check(count >= 0 && pos + count <= data.size) { "حجم بيانات جدول WOFF2 غير صالح." }
            val slice = data.copyOfRange(pos, pos + count)
            pos += count
            return slice
        }

        fun skip(count: Int) {
            check(count >= 0 && pos + count <= data.size) { "إزاحة غير صالحة في WOFF2." }
            pos += count
        }

        fun readUIntBase128(): Int {
            var accum = 0L
            for (i in 0 until 5) {
                val b = u8()
                if (i == 0 && b == 0x80) error("ترميز UIntBase128 غير صالح في WOFF2.")
                if ((accum and 0xFE000000L) != 0L) error("تجاوز قيمة UIntBase128 في WOFF2.")
                accum = (accum shl 7) or (b and 0x7F).toLong()
                if ((b and 0x80) == 0) return accum.toInt()
            }
            error("ترميز UIntBase128 يتجاوز 5 بايت.")
        }

        fun read255UShort(): Int {
            val code = u8()
            return when (code) {
                253 -> u16()
                255 -> u8() + 253
                254 -> u8() + 506
                else -> code
            }
        }
    }

    fun decode(woff2Bytes: ByteArray): ByteArray {
        require(woff2Bytes.size >= HEADER_SIZE) { "ملف WOFF2 تالف أو غير مكتمل." }
        val buf = ByteBuffer.wrap(woff2Bytes).order(ByteOrder.BIG_ENDIAN)

        val signature = buf.getInt(0)
        require(signature == WOFF2_SIGNATURE) { "توقيع ملف WOFF2 غير صالح." }

        val flavor = buf.getInt(4)
        require(flavor != 0x74746366) { "مجموعات خطوط TTC داخل WOFF2 غير مدعومة حالياً." }

        val numTables = buf.getShort(12).toInt() and 0xFFFF
        val totalCompressedSize = buf.getInt(20).toLong() and 0xFFFFFFFFL
        require(numTables in 1..256) { "عدد الجداول في ملف WOFF2 غير صالح." }

        val dirCursor = Cursor(woff2Bytes, HEADER_SIZE)
        val entries = ArrayList<DirectoryEntry>(numTables)
        for (i in 0 until numTables) {
            val flags = dirCursor.u8()
            val tagIndex = flags and 0x3F
            val transformVersion = (flags ushr 6) and 0x03
            val tag = if (tagIndex == 63) {
                String(dirCursor.bytes(4), Charsets.ISO_8859_1)
            } else {
                KNOWN_TAGS[tagIndex]
            }
            val origLength = dirCursor.readUIntBase128()

            // Spec §4.1 quirk: for glyf/loca, version 0 = transformed, version 3 = null.
            // For all other tables (including hmtx), version 0 = null.
            val isTransformed = when (tag) {
                "glyf", "loca" -> transformVersion != 3
                else -> transformVersion != 0
            }
            val transformLength = if (isTransformed) {
                dirCursor.readUIntBase128()
            } else {
                origLength
            }
            entries.add(
                DirectoryEntry(
                    tag = tag,
                    transformVersion = transformVersion,
                    origLength = origLength,
                    transformLength = transformLength,
                    isTransformed = isTransformed,
                )
            )
        }

        val streamStart = dirCursor.pos
        require(streamStart + totalCompressedSize <= woff2Bytes.size) {
            "حجم البيانات المضغوطة في ملف WOFF2 غير مطابق."
        }

        val compressedStream = woff2Bytes.copyOfRange(
            streamStart,
            (streamStart + totalCompressedSize).toInt(),
        )
        val uncompressed = decompressBrotli(compressedStream)
        val streamCursor = Cursor(uncompressed, 0)

        // Read raw slices in directory order
        val rawSlices = LinkedHashMap<String, ByteArray>(numTables)
        val entryByTag = HashMap<String, DirectoryEntry>(numTables)
        for (entry in entries) {
            val len = if (entry.isTransformed) entry.transformLength else entry.origLength
            val data = if (entry.tag == "loca" && entry.isTransformed) {
                ByteArray(0) // Reconstructed alongside glyf
            } else {
                streamCursor.bytes(len)
            }
            rawSlices[entry.tag] = data
            entryByTag[entry.tag] = entry
        }

        // Reconstruct glyf + loca if transformed
        val finalTables = LinkedHashMap<String, ByteArray>(numTables)
        val headData = rawSlices["head"]?.copyOf()
        val glyfEntry = entryByTag["glyf"]
        var indexToLocFormatOverride: Int? = null

        if (glyfEntry != null && glyfEntry.isTransformed && glyfEntry.transformVersion == 0) {
            val (rebuiltGlyf, rebuiltLoca, idxFormat) = reconstructGlyfAndLoca(rawSlices["glyf"]!!)
            finalTables["glyf"] = rebuiltGlyf
            finalTables["loca"] = rebuiltLoca
            indexToLocFormatOverride = idxFormat
        }

        if (headData != null && indexToLocFormatOverride != null && headData.size >= 52) {
            // Update head.indexToLocFormat (offset 50)
            headData[50] = ((indexToLocFormatOverride ushr 8) and 0xFF).toByte()
            headData[51] = (indexToLocFormatOverride and 0xFF).toByte()
            finalTables["head"] = headData
        }

        // Copy all remaining non-transformed tables
        for (entry in entries) {
            if (finalTables.containsKey(entry.tag)) continue
            if (entry.tag == "hmtx" && entry.isTransformed && entry.transformVersion == 1) {
                val maxp = finalTables["maxp"] ?: rawSlices["maxp"]
                val hhea = finalTables["hhea"] ?: rawSlices["hhea"]
                val glyf = finalTables["glyf"] ?: rawSlices["glyf"]
                val loca = finalTables["loca"] ?: rawSlices["loca"]
                val head = finalTables["head"] ?: rawSlices["head"]
                require(maxp != null && hhea != null && glyf != null && loca != null && head != null) {
                    "جداول الخط المطلوبة لإعادة بناء hmtx مفقودة."
                }
                finalTables["hmtx"] = reconstructHmtx(
                    transformed = rawSlices["hmtx"]!!,
                    maxp = maxp,
                    hhea = hhea,
                    glyf = glyf,
                    loca = loca,
                    head = head,
                )
            } else {
                finalTables[entry.tag] = rawSlices[entry.tag] ?: ByteArray(0)
            }
        }

        val sfntTables = finalTables.map { (tag, data) ->
            SfntTableInput(tag = tag, data = data, checksum = 0)
        }
        return SfntWriterAndMeta.buildSfnt(flavor, sfntTables)
    }

    private fun decompressBrotli(compressed: ByteArray): ByteArray {
        BrotliInputStream(ByteArrayInputStream(compressed)).use { bis ->
            val out = ByteArrayOutputStream(compressed.size * 3)
            val buffer = ByteArray(16384)
            while (true) {
                val read = bis.read(buffer)
                if (read <= 0) break
                out.write(buffer, 0, read)
            }
            return out.toByteArray()
        }
    }

    private fun reconstructGlyfAndLoca(transformed: ByteArray): Triple<ByteArray, ByteArray, Int> {
        val hdr = ByteBuffer.wrap(transformed).order(ByteOrder.BIG_ENDIAN)
        // Header is 36 bytes
        val numGlyphs = hdr.getShort(6).toInt() and 0xFFFF
        val indexFormat = hdr.getShort(8).toInt() and 0xFFFF
        val nContourStreamSize = hdr.getInt(10)
        val nPointsStreamSize = hdr.getInt(14)
        val flagStreamSize = hdr.getInt(18)
        val glyphStreamSize = hdr.getInt(22)
        val compositeStreamSize = hdr.getInt(26)
        val bboxStreamSize = hdr.getInt(30)
        val instructionStreamSize = hdr.getInt(34)

        var offset = 36
        val nContourCur = Cursor(transformed.copyOfRange(offset, offset + nContourStreamSize))
        offset += nContourStreamSize
        val nPointsCur = Cursor(transformed.copyOfRange(offset, offset + nPointsStreamSize))
        offset += nPointsStreamSize
        val flagCur = Cursor(transformed.copyOfRange(offset, offset + flagStreamSize))
        offset += flagStreamSize
        val glyphCur = Cursor(transformed.copyOfRange(offset, offset + glyphStreamSize))
        offset += glyphStreamSize
        val compositeCur = Cursor(transformed.copyOfRange(offset, offset + compositeStreamSize))
        offset += compositeStreamSize
        val bboxData = transformed.copyOfRange(offset, offset + bboxStreamSize)
        offset += bboxStreamSize
        val instrCur = Cursor(transformed.copyOfRange(offset, offset + instructionStreamSize))

        val bitmapSize = ((numGlyphs + 31) / 32) * 4
        val bboxBitmap = bboxData.copyOfRange(0, bitmapSize)
        val bboxCur = Cursor(bboxData, bitmapSize)

        val glyfOut = ByteArrayOutputStream(transformed.size * 2)
        val locaOffsets = IntArray(numGlyphs + 1)

        for (i in 0 until numGlyphs) {
            locaOffsets[i] = glyfOut.size()
            val hasBbox = ((bboxBitmap[i ushr 3].toInt() and 0xFF) and (0x80 ushr (i and 7))) != 0
            val nContours = nContourCur.i16()

            if (nContours == 0) {
                // Empty glyph
                continue
            } else if (nContours == -1) {
                // Composite glyph
                check(hasBbox) { "محرف مركب بدون إحاطة bbox في WOFF2." }
                val xMin = bboxCur.i16()
                val yMin = bboxCur.i16()
                val xMax = bboxCur.i16()
                val yMax = bboxCur.i16()

                val compStart = compositeCur.pos
                var hasInstructions = false
                var moreComponents = true
                while (moreComponents) {
                    val flags = compositeCur.u16()
                    compositeCur.skip(2) // glyphIndex
                    var argSize = if ((flags and FLAG_ARG_1_AND_2_ARE_WORDS) != 0) 4 else 2
                    if ((flags and FLAG_WE_HAVE_A_SCALE) != 0) {
                        argSize += 2
                    } else if ((flags and FLAG_WE_HAVE_AN_X_AND_Y_SCALE) != 0) {
                        argSize += 4
                    } else if ((flags and FLAG_WE_HAVE_A_TWO_BY_TWO) != 0) {
                        argSize += 8
                    }
                    compositeCur.skip(argSize)
                    if ((flags and FLAG_WE_HAVE_INSTRUCTIONS) != 0) {
                        hasInstructions = true
                    }
                    moreComponents = (flags and FLAG_MORE_COMPONENTS) != 0
                }
                val compBytes = compositeCur.data.copyOfRange(compStart, compositeCur.pos)
                val instrLen = if (hasInstructions) glyphCur.read255UShort() else 0
                val instrBytes = if (instrLen > 0) instrCur.bytes(instrLen) else ByteArray(0)

                val glyphBuf = ByteArrayOutputStream(10 + compBytes.size + 2 + instrBytes.size)
                writeI16(glyphBuf, -1)
                writeI16(glyphBuf, xMin)
                writeI16(glyphBuf, yMin)
                writeI16(glyphBuf, xMax)
                writeI16(glyphBuf, yMax)
                glyphBuf.write(compBytes)
                if (hasInstructions) {
                    writeU16(glyphBuf, instrLen)
                    glyphBuf.write(instrBytes)
                }
                writePadded4(glyfOut, glyphBuf.toByteArray())
            } else if (nContours > 0) {
                // Simple glyph
                val endPtsOfContours = IntArray(nContours)
                var totalPoints = 0
                for (c in 0 until nContours) {
                    val nPts = nPointsCur.read255UShort()
                    totalPoints += nPts
                    endPtsOfContours[c] = totalPoints - 1
                }

                val xs = IntArray(totalPoints)
                val ys = IntArray(totalPoints)
                val onCurve = BooleanArray(totalPoints)
                var curX = 0
                var curY = 0

                for (p in 0 until totalPoints) {
                    val flagByte = flagCur.u8()
                    onCurve[p] = (flagByte and 0x80) == 0
                    val f = flagByte and 0x7F
                    val dx: Int
                    val dy: Int
                    when {
                        f < 10 -> {
                            dx = 0
                            val b0 = glyphCur.u8()
                            val mag = (((f and 0x0E) shl 7) or b0)
                            dy = if ((f and 1) == 0) -mag else mag
                        }
                        f < 20 -> {
                            val b0 = glyphCur.u8()
                            val mag = ((((f - 10) and 0x0E) shl 7) or b0)
                            dx = if ((f and 1) == 0) -mag else mag
                            dy = 0
                        }
                        f < 84 -> {
                            val b0 = glyphCur.u8()
                            val f2 = f - 20
                            val xMag = 1 + (f2 and 0x30) + (b0 ushr 4)
                            val yMag = 1 + ((f2 and 0x0C) shl 2) + (b0 and 0x0F)
                            dx = if ((f and 1) == 0) -xMag else xMag
                            dy = if ((f and 2) == 0) -yMag else yMag
                        }
                        f < 120 -> {
                            val b0 = glyphCur.u8()
                            val b1 = glyphCur.u8()
                            val f2 = f - 84
                            val xMag = 1 + b0 + ((f2 / 12) shl 8)
                            val yMag = 1 + b1 + (((f2 % 12) shr 2) shl 8)
                            dx = if ((f2 and 1) == 0) -xMag else xMag
                            dy = if ((f2 and 2) == 0) -yMag else yMag
                        }
                        f < 124 -> {
                            val b0 = glyphCur.u8()
                            val b1 = glyphCur.u8()
                            val b2 = glyphCur.u8()
                            val f2 = f - 120
                            val xMag = (b0 shl 4) or (b1 ushr 4)
                            val yMag = ((b1 and 0x0F) shl 8) or b2
                            dx = if ((f2 and 1) == 0) -xMag else xMag
                            dy = if ((f2 and 2) == 0) -yMag else yMag
                        }
                        else -> {
                            val b0 = glyphCur.u8()
                            val b1 = glyphCur.u8()
                            val b2 = glyphCur.u8()
                            val b3 = glyphCur.u8()
                            val f2 = f - 124
                            val xMag = (b0 shl 8) or b1
                            val yMag = (b2 shl 8) or b3
                            dx = if ((f2 and 1) == 0) -xMag else xMag
                            dy = if ((f2 and 2) == 0) -yMag else yMag
                        }
                    }
                    curX += dx
                    curY += dy
                    xs[p] = curX
                    ys[p] = curY
                }

                val instrLen = glyphCur.read255UShort()
                val instrBytes = if (instrLen > 0) instrCur.bytes(instrLen) else ByteArray(0)

                val xMin: Int
                val yMin: Int
                val xMax: Int
                val yMax: Int
                if (hasBbox) {
                    xMin = bboxCur.i16()
                    yMin = bboxCur.i16()
                    xMax = bboxCur.i16()
                    yMax = bboxCur.i16()
                } else {
                    var minX = if (totalPoints > 0) xs[0] else 0
                    var maxX = minX
                    var minY = if (totalPoints > 0) ys[0] else 0
                    var maxY = minY
                    for (p in 1 until totalPoints) {
                        if (xs[p] < minX) minX = xs[p]
                        if (xs[p] > maxX) maxX = xs[p]
                        if (ys[p] < minY) minY = ys[p]
                        if (ys[p] > maxY) maxY = ys[p]
                    }
                    xMin = minX
                    yMin = minY
                    xMax = maxX
                    yMax = maxY
                }

                val glyphBuf = ByteArrayOutputStream(12 + nContours * 2 + instrLen + totalPoints * 5)
                writeI16(glyphBuf, nContours)
                writeI16(glyphBuf, xMin)
                writeI16(glyphBuf, yMin)
                writeI16(glyphBuf, xMax)
                writeI16(glyphBuf, yMax)
                for (endPt in endPtsOfContours) {
                    writeU16(glyphBuf, endPt)
                }
                writeU16(glyphBuf, instrLen)
                glyphBuf.write(instrBytes)

                // Encode simple glyph flags & coordinates (non-RLE for simplicity & exactness)
                val xDeltas = IntArray(totalPoints)
                val yDeltas = IntArray(totalPoints)
                var prevX = 0
                var prevY = 0
                for (p in 0 until totalPoints) {
                    val dx = xs[p] - prevX
                    val dy = ys[p] - prevY
                    prevX = xs[p]
                    prevY = ys[p]
                    xDeltas[p] = dx
                    yDeltas[p] = dy

                    var f = if (onCurve[p]) 0x01 else 0x00
                    f = f or when {
                        dx == 0 -> 0x10 // X_IS_SAME_OR_POSITIVE_X_SHORT_VECTOR
                        dx in -255..255 -> if (dx > 0) 0x12 else 0x02
                        else -> 0x00
                    }
                    f = f or when {
                        dy == 0 -> 0x20 // Y_IS_SAME_OR_POSITIVE_Y_SHORT_VECTOR
                        dy in -255..255 -> if (dy > 0) 0x24 else 0x04
                        else -> 0x00
                    }
                    glyphBuf.write(f)
                }
                for (dx in xDeltas) {
                    when {
                        dx == 0 -> {}
                        dx in -255..255 -> glyphBuf.write(kotlin.math.abs(dx))
                        else -> writeI16(glyphBuf, dx)
                    }
                }
                for (dy in yDeltas) {
                    when {
                        dy == 0 -> {}
                        dy in -255..255 -> glyphBuf.write(kotlin.math.abs(dy))
                        else -> writeI16(glyphBuf, dy)
                    }
                }
                writePadded4(glyfOut, glyphBuf.toByteArray())
            } else {
                error("قيمة nContours غير صالحة في WOFF2: $nContours")
            }
        }
        locaOffsets[numGlyphs] = glyfOut.size()

        val useShortLoca = indexFormat == 0 && (glyfOut.size() <= 0x1FFFE)
        val locaOut = ByteArrayOutputStream(
            if (useShortLoca) (numGlyphs + 1) * 2 else (numGlyphs + 1) * 4
        )
        for (off in locaOffsets) {
            if (useShortLoca) {
                writeU16(locaOut, off ushr 1)
            } else {
                writeU32(locaOut, off)
            }
        }
        return Triple(glyfOut.toByteArray(), locaOut.toByteArray(), if (useShortLoca) 0 else 1)
    }

    private fun reconstructHmtx(
        transformed: ByteArray,
        maxp: ByteArray,
        hhea: ByteArray,
        glyf: ByteArray,
        loca: ByteArray,
        head: ByteArray,
    ): ByteArray {
        val cur = Cursor(transformed, 0)
        val flags = cur.u8()
        val hasProportionalLsb = (flags and 0x01) == 0
        val hasMonospaceLsb = (flags and 0x02) == 0

        val numGlyphs = ByteBuffer.wrap(maxp).order(ByteOrder.BIG_ENDIAN).getShort(4).toInt() and 0xFFFF
        val numHMetrics = ByteBuffer.wrap(hhea).order(ByteOrder.BIG_ENDIAN).getShort(34).toInt() and 0xFFFF
        val indexToLocFormat = ByteBuffer.wrap(head).order(ByteOrder.BIG_ENDIAN).getShort(50).toInt()

        val advanceWidths = IntArray(numHMetrics)
        for (i in 0 until numHMetrics) {
            advanceWidths[i] = cur.u16()
        }

        val lsbs = IntArray(numGlyphs)
        if (hasProportionalLsb) {
            for (i in 0 until numHMetrics) {
                lsbs[i] = cur.i16()
            }
        } else {
            val locaBuf = ByteBuffer.wrap(loca).order(ByteOrder.BIG_ENDIAN)
            val glyfBuf = ByteBuffer.wrap(glyf).order(ByteOrder.BIG_ENDIAN)
            for (i in 0 until numHMetrics) {
                val startOff: Int
                val endOff: Int
                if (indexToLocFormat == 0) {
                    startOff = (locaBuf.getShort(i * 2).toInt() and 0xFFFF) * 2
                    endOff = (locaBuf.getShort((i + 1) * 2).toInt() and 0xFFFF) * 2
                } else {
                    startOff = locaBuf.getInt(i * 4)
                    endOff = locaBuf.getInt((i + 1) * 4)
                }
                lsbs[i] = if (endOff > startOff && startOff + 4 <= glyf.size) {
                    glyfBuf.getShort(startOff + 2).toInt()
                } else {
                    0
                }
            }
        }

        if (hasMonospaceLsb) {
            for (i in numHMetrics until numGlyphs) {
                lsbs[i] = cur.i16()
            }
        } else {
            val locaBuf = ByteBuffer.wrap(loca).order(ByteOrder.BIG_ENDIAN)
            val glyfBuf = ByteBuffer.wrap(glyf).order(ByteOrder.BIG_ENDIAN)
            for (i in numHMetrics until numGlyphs) {
                val startOff: Int
                val endOff: Int
                if (indexToLocFormat == 0) {
                    startOff = (locaBuf.getShort(i * 2).toInt() and 0xFFFF) * 2
                    endOff = (locaBuf.getShort((i + 1) * 2).toInt() and 0xFFFF) * 2
                } else {
                    startOff = locaBuf.getInt(i * 4)
                    endOff = locaBuf.getInt((i + 1) * 4)
                }
                lsbs[i] = if (endOff > startOff && startOff + 4 <= glyf.size) {
                    glyfBuf.getShort(startOff + 2).toInt()
                } else {
                    0
                }
            }
        }

        val out = ByteArrayOutputStream(numHMetrics * 4 + (numGlyphs - numHMetrics) * 2)
        for (i in 0 until numHMetrics) {
            writeU16(out, advanceWidths[i])
            writeI16(out, lsbs[i])
        }
        for (i in numHMetrics until numGlyphs) {
            writeI16(out, lsbs[i])
        }
        return out.toByteArray()
    }

    private fun writeU16(out: ByteArrayOutputStream, v: Int) {
        out.write((v ushr 8) and 0xFF)
        out.write(v and 0xFF)
    }

    private fun writeI16(out: ByteArrayOutputStream, v: Int) = writeU16(out, v and 0xFFFF)

    private fun writeU32(out: ByteArrayOutputStream, v: Int) {
        out.write((v ushr 24) and 0xFF)
        out.write((v ushr 16) and 0xFF)
        out.write((v ushr 8) and 0xFF)
        out.write(v and 0xFF)
    }

    private fun writePadded4(out: ByteArrayOutputStream, bytes: ByteArray) {
        out.write(bytes)
        val rem = bytes.size % 4
        if (rem != 0) {
            repeat(4 - rem) { out.write(0) }
        }
    }
}
