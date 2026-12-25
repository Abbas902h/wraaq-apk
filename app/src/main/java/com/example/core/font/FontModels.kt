package com.example.core.font

enum class FontFormat(val label: String, val extension: String) {
    TTF("TTF", "ttf"),
    OTF("OTF", "otf"),
    WOFF("WOFF", "woff"),
    WOFF2("WOFF2", "woff2"),
    UNKNOWN("FONT", "ttf"),
}

data class FontMetadata(
    val familyName: String,
    val subfamilyName: String,
    val fullName: String,
    val postScriptName: String,
    val isBold: Boolean,
    val isItalic: Boolean,
    val isCffOutlines: Boolean,
)

data class ResolvedFont(
    val id: String,
    val familyName: String,
    val displayName: String,
    val originalFormat: FontFormat,
    val sfntFilePath: String, // null/empty if bundled resource
    val bundledResId: Int? = null,
    val isBuiltIn: Boolean = false,
    val supportsArabic: Boolean = true,
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val fileSizeBytes: Long = 0L,
    val addedAt: Long = 0L,
)
