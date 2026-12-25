package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.font.FontFormat
import com.example.ui.theme.BadgeDocx
import com.example.ui.theme.BadgeOtf
import com.example.ui.theme.BadgePdf
import com.example.ui.theme.BadgeTtf
import com.example.ui.theme.BadgeWoff
import com.example.ui.theme.BadgeWoff2
import java.util.Locale

@Composable
fun FormatBadge(
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            color = color,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp,
            ),
            maxLines = 1,
        )
    }
}

fun fontFormatColor(format: FontFormat): Color = when (format) {
    FontFormat.TTF -> BadgeTtf
    FontFormat.OTF -> BadgeOtf
    FontFormat.WOFF -> BadgeWoff
    FontFormat.WOFF2 -> BadgeWoff2
    FontFormat.UNKNOWN -> BadgeTtf
}

fun docxBadgeColor(): Color = BadgeDocx
fun pdfBadgeColor(): Color = BadgePdf

fun formatBytes(bytes: Long): String = when {
    bytes <= 0L -> "—"
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> String.format(Locale.US, "%.0f KB", bytes / 1024f)
    else -> String.format(Locale.US, "%.2f MB", bytes / (1024f * 1024f))
}

fun formatRelativeArabic(timestampMs: Long): String {
    val diffSec = ((System.currentTimeMillis() - timestampMs) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60L -> "الآن"
        diffSec < 3600L -> "منذ ${diffSec / 60L} د"
        diffSec < 86400L -> "منذ ${diffSec / 3600L} س"
        diffSec < 604800L -> "منذ ${diffSec / 86400L} يوم"
        else -> {
            val sdf = java.text.SimpleDateFormat("yyyy/MM/dd", Locale.US)
            sdf.format(java.util.Date(timestampMs))
        }
    }
}

fun parseHexColorSafe(hex: String?, fallback: Color = Color(0xFF1A2124)): Color {
    if (hex.isNullOrBlank()) return fallback
    return runCatching {
        Color(android.graphics.Color.parseColor("#${hex.removePrefix("#")}"))
    }.getOrDefault(fallback)
}
