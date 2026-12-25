package com.example.core.font

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.CustomFontEntity
import com.example.data.WarraqDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Central Font Registry & Runtime Typeface Cache.
 * Supports built-in Arabic Google Fonts plus any user-imported TTF, OTF, WOFF, or WOFF2 font.
 */
class FontManager(
    private val context: Context,
    private val database: WarraqDatabase,
) {
    private val fontsDir: File = File(context.filesDir, "custom_fonts").apply { mkdirs() }
    private val typefaceCache = ConcurrentHashMap<String, Typeface>()
    private val composeFontFamilyCache = ConcurrentHashMap<String, FontFamily>()

    val builtInFonts: List<ResolvedFont> = listOf(
        ResolvedFont(
            id = "builtin_cairo",
            familyName = "Cairo",
            displayName = "Cairo (كايرو)",
            originalFormat = FontFormat.TTF,
            sfntFilePath = "",
            bundledResId = R.font.cairo,
            isBuiltIn = true,
            supportsArabic = true,
        ),
        ResolvedFont(
            id = "builtin_amiri",
            familyName = "Amiri",
            displayName = "Amiri (أميري)",
            originalFormat = FontFormat.TTF,
            sfntFilePath = "",
            bundledResId = R.font.amiri,
            isBuiltIn = true,
            supportsArabic = true,
        ),
        ResolvedFont(
            id = "builtin_tajawal",
            familyName = "Tajawal",
            displayName = "Tajawal (تجوال)",
            originalFormat = FontFormat.TTF,
            sfntFilePath = "",
            bundledResId = R.font.tajawal,
            isBuiltIn = true,
            supportsArabic = true,
        ),
    )

    val allFontsFlow: Flow<List<ResolvedFont>> = database.fontDao().getAllFonts().map { entities ->
        val custom = entities.mapNotNull { entity ->
            val f = File(entity.sfntFilePath)
            if (!f.exists()) null
            else ResolvedFont(
                id = entity.id,
                familyName = entity.familyName,
                displayName = entity.displayName,
                originalFormat = runCatching { FontFormat.valueOf(entity.originalFormat) }
                    .getOrDefault(FontFormat.TTF),
                sfntFilePath = entity.sfntFilePath,
                isBuiltIn = false,
                supportsArabic = entity.supportsArabic,
                isBold = entity.isBold,
                isItalic = entity.isItalic,
                fileSizeBytes = entity.fileSizeBytes,
                addedAt = entity.addedAt,
            )
        }
        custom + builtInFonts
    }

    suspend fun importFontFromUri(uri: Uri): Result<ResolvedFont> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = resolveFileName(uri) ?: "custom_font.ttf"
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("تعذّر قراءة ملف الخط المحدد.")
            require(rawBytes.isNotEmpty()) { "ملف الخط فارغ." }
            importFontBytes(rawBytes, fileName)
        }
    }

    suspend fun importFontBytes(rawBytes: ByteArray, fileName: String): ResolvedFont =
        withContext(Dispatchers.IO) {
            val format = SfntWriterAndMeta.detectFormat(rawBytes, fileName)
            val sfntBytes = SfntWriterAndMeta.convertToSfnt(rawBytes, format)
            val meta = SfntWriterAndMeta.extractMetadata(sfntBytes, fileName)

            val outExt = if (meta.isCffOutlines) "otf" else "ttf"
            val id = "font_${UUID.randomUUID().toString().take(8)}"
            val destFile = File(fontsDir, "$id.$outExt")
            destFile.writeBytes(sfntBytes)

            // Validate the decoded font loads natively on Android HarfBuzz/Skia
            val typeface = runCatching { Typeface.createFromFile(destFile) }.getOrNull()
            if (typeface == null || typeface == Typeface.DEFAULT) {
                destFile.delete()
                error("تعذّر تحميل هذا الخط على النظام. تأكد من سلامة الملف (TTF / OTF / WOFF / WOFF2).")
            }

            val paint = Paint().apply { this.typeface = typeface }
            val supportsArabic = paint.hasGlyph("\u0627") && paint.hasGlyph("\u0645")

            val entity = CustomFontEntity(
                id = id,
                familyName = meta.familyName,
                displayName = if (meta.subfamilyName.equals("Regular", true)) {
                    meta.familyName
                } else {
                    "${meta.familyName} ${meta.subfamilyName}"
                },
                originalFormat = format.name,
                sfntFilePath = destFile.absolutePath,
                supportsArabic = supportsArabic,
                isBold = meta.isBold,
                isItalic = meta.isItalic,
                fileSizeBytes = destFile.length(),
                addedAt = System.currentTimeMillis(),
            )
            database.fontDao().insertFont(entity)
            typefaceCache[entity.familyName.lowercase()] = typeface
            composeFontFamilyCache[entity.familyName.lowercase()] = FontFamily(typeface)

            ResolvedFont(
                id = entity.id,
                familyName = entity.familyName,
                displayName = entity.displayName,
                originalFormat = format,
                sfntFilePath = entity.sfntFilePath,
                isBuiltIn = false,
                supportsArabic = supportsArabic,
                isBold = meta.isBold,
                isItalic = meta.isItalic,
                fileSizeBytes = entity.fileSizeBytes,
                addedAt = entity.addedAt,
            )
        }

    suspend fun deleteCustomFont(font: ResolvedFont) = withContext(Dispatchers.IO) {
        if (font.isBuiltIn) return@withContext
        File(font.sfntFilePath).delete()
        typefaceCache.remove(font.familyName.lowercase())
        composeFontFamilyCache.remove(font.familyName.lowercase())
        database.fontDao().deleteFontById(font.id)
    }

    suspend fun getAllFontsSnapshot(): List<ResolvedFont> = withContext(Dispatchers.IO) {
        val custom = database.fontDao().getAllFontsSnapshot().mapNotNull { entity ->
            val f = File(entity.sfntFilePath)
            if (!f.exists()) null
            else ResolvedFont(
                id = entity.id,
                familyName = entity.familyName,
                displayName = entity.displayName,
                originalFormat = runCatching { FontFormat.valueOf(entity.originalFormat) }
                    .getOrDefault(FontFormat.TTF),
                sfntFilePath = entity.sfntFilePath,
                isBuiltIn = false,
                supportsArabic = entity.supportsArabic,
                isBold = entity.isBold,
                isItalic = entity.isItalic,
                fileSizeBytes = entity.fileSizeBytes,
                addedAt = entity.addedAt,
            )
        }
        custom + builtInFonts
    }

    fun getTypeface(familyName: String?, allFonts: List<ResolvedFont> = emptyList()): Typeface {
        val key = familyName?.trim()?.lowercase().orEmpty()
        if (key.isBlank()) {
            return getBuiltInTypeface(R.font.cairo)
        }
        typefaceCache[key]?.let { return it }

        val match = (allFonts + builtInFonts).firstOrNull {
            it.familyName.equals(familyName, ignoreCase = true) ||
                it.displayName.equals(familyName, ignoreCase = true)
        }
        if (match != null) {
            val tf = if (match.isBuiltIn && match.bundledResId != null) {
                getBuiltInTypeface(match.bundledResId)
            } else {
                runCatching { Typeface.createFromFile(match.sfntFilePath) }.getOrNull()
                    ?: getBuiltInTypeface(R.font.cairo)
            }
            typefaceCache[key] = tf
            return tf
        }
        return when {
            key.contains("amiri") -> getBuiltInTypeface(R.font.amiri)
            key.contains("tajawal") -> getBuiltInTypeface(R.font.tajawal)
            key.contains("cairo") -> getBuiltInTypeface(R.font.cairo)
            key.contains("serif") || key.contains("times") -> Typeface.SERIF
            key.contains("mono") || key.contains("courier") -> Typeface.MONOSPACE
            else -> getBuiltInTypeface(R.font.cairo)
        }
    }

    fun getComposeFontFamily(
        familyName: String?,
        allFonts: List<ResolvedFont> = emptyList(),
    ): FontFamily {
        val key = familyName?.trim()?.lowercase().orEmpty()
        if (key.isBlank()) {
            return composeFontFamilyCache.getOrPut("cairo") {
                FontFamily(Font(R.font.cairo, FontWeight.Normal))
            }
        }
        composeFontFamilyCache[key]?.let { return it }

        val match = (allFonts + builtInFonts).firstOrNull {
            it.familyName.equals(familyName, ignoreCase = true) ||
                it.displayName.equals(familyName, ignoreCase = true)
        }
        val defaultCairo: () -> FontFamily = {
            composeFontFamilyCache.getOrPut("cairo") {
                runCatching { FontFamily(Font(R.font.cairo, FontWeight.Normal)) }
                    .getOrDefault(FontFamily.SansSerif)
            }
        }
        val ff = runCatching {
            when {
                match?.isBuiltIn == true && match.bundledResId != null -> {
                    FontFamily(Font(match.bundledResId, FontWeight.Normal))
                }
                match != null -> {
                    val tf = runCatching { Typeface.createFromFile(match.sfntFilePath) }.getOrNull()
                    if (tf != null) FontFamily(tf) else defaultCairo()
                }
                key.contains("amiri") -> composeFontFamilyCache.getOrPut("amiri") {
                    runCatching { FontFamily(Font(R.font.amiri)) }.getOrDefault(defaultCairo())
                }
                key.contains("tajawal") -> composeFontFamilyCache.getOrPut("tajawal") {
                    runCatching { FontFamily(Font(R.font.tajawal)) }.getOrDefault(defaultCairo())
                }
                key.contains("cairo") -> defaultCairo()
                key.contains("serif") || key.contains("times") -> FontFamily.Serif
                key.contains("mono") || key.contains("courier") -> FontFamily.Monospace
                else -> defaultCairo()
            }
        }.getOrDefault(FontFamily.SansSerif)
        composeFontFamilyCache[key] = ff
        return ff
    }

    /**
     * Reads raw SFNT bytes for embedding a font directly into exported DOCX files.
     */
    fun getFontBytesForEmbedding(familyName: String, allFonts: List<ResolvedFont>): ByteArray? {
        val match = (allFonts + builtInFonts).firstOrNull {
            it.familyName.equals(familyName, ignoreCase = true) ||
                it.displayName.equals(familyName, ignoreCase = true)
        } ?: return null
        return runCatching {
            if (match.isBuiltIn && match.bundledResId != null) {
                context.resources.openRawResource(match.bundledResId).use { it.readBytes() }
            } else {
                File(match.sfntFilePath).readBytes()
            }
        }.getOrNull()
    }

    private fun getBuiltInTypeface(resId: Int): Typeface {
        return ResourcesCompat.getFont(context, resId) ?: Typeface.DEFAULT
    }

    private fun resolveFileName(uri: Uri): String? {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                return cursor.getString(idx)
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')
    }
}
