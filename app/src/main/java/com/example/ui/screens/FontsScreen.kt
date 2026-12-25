package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FontDownload
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.font.FontFormat
import com.example.core.font.FontManager
import com.example.core.font.ResolvedFont
import com.example.ui.components.FormatBadge
import com.example.ui.components.fontFormatColor
import com.example.ui.components.formatBytes
import com.example.ui.theme.BadgeOtf
import com.example.ui.theme.BadgeTtf
import com.example.ui.theme.BadgeWoff
import com.example.ui.theme.BadgeWoff2

private enum class FontFilter(val labelAr: String) {
    ALL("الكل"),
    CUSTOM("المضافة"),
    WEB("WOFF / WOFF2"),
    DESKTOP("TTF / OTF"),
    ARABIC("يدعم العربية"),
}

@Composable
fun FontsScreen(
    fonts: List<ResolvedFont>,
    fontManager: FontManager,
    searchQuery: String,
    sampleText: String,
    onSearchChange: (String) -> Unit,
    onSampleTextChange: (String) -> Unit,
    onImportFont: () -> Unit,
    onDeleteFont: (ResolvedFont) -> Unit,
    contentPadding: PaddingValues,
) {
    var activeFilter by remember { mutableStateOf(FontFilter.ALL) }

    val filteredFonts = remember(fonts, searchQuery, activeFilter) {
        fonts.filter { f ->
            val matchesQuery = searchQuery.isBlank() ||
                f.displayName.contains(searchQuery, ignoreCase = true) ||
                f.familyName.contains(searchQuery, ignoreCase = true) ||
                f.originalFormat.label.contains(searchQuery, ignoreCase = true)
            val matchesFilter = when (activeFilter) {
                FontFilter.ALL -> true
                FontFilter.CUSTOM -> !f.isBuiltIn
                FontFilter.WEB -> f.originalFormat == FontFormat.WOFF || f.originalFormat == FontFormat.WOFF2
                FontFilter.DESKTOP -> f.originalFormat == FontFormat.TTF || f.originalFormat == FontFormat.OTF
                FontFilter.ARABIC -> f.supportsArabic
            }
            matchesQuery && matchesFilter
        }
    }

    val customCount = remember(fonts) { fonts.count { !it.isBuiltIn } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = contentPadding.calculateTopPadding() + 12.dp,
                bottom = contentPadding.calculateBottomPadding() + 96.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "استوديو الخطوط",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "$customCount خط مخصص · ${fonts.size} إجمالاً",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Button(
                        onClick = onImportFont,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("import_font_top_button"),
                    ) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("استيراد خط")
                    }
                }
            }

            // Supported Formats Showcase / Empty Banner when no custom fonts imported yet
            item {
                ImportFormatsBanner(
                    hasCustomFonts = customCount > 0,
                    onImportFont = onImportFont,
                )
            }

            // Live Editable Specimen Sentence
            item {
                OutlinedTextField(
                    value = sampleText,
                    onValueChange = onSampleTextChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("font_specimen_input"),
                    label = { Text("جملة المعاينة المباشرة") },
                    leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    ),
                )
            }

            // Search & Filters
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("fonts_search_input"),
                        placeholder = { Text("ابحث عن اسم الخط أو الصيغة…") },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        ),
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(FontFilter.entries) { filter ->
                            FilterChip(
                                selected = activeFilter == filter,
                                onClick = { activeFilter = filter },
                                label = { Text(filter.labelAr) },
                                modifier = Modifier.testTag("font_filter_${filter.name.lowercase()}"),
                            )
                        }
                    }
                }
            }

            if (filteredFonts.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                Icons.Outlined.FontDownload,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(32.dp),
                            )
                            Text(
                                text = "لا توجد خطوط مطابقة للفلتر المحدد",
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                    }
                }
            } else {
                items(filteredFonts, key = { it.id }) { font ->
                    FontSpecimenCard(
                        font = font,
                        composeFontFamily = fontManager.getComposeFontFamily(font.familyName, fonts),
                        sampleText = sampleText.ifBlank { "أبجد هوز حطي كلمن — Sample 123" },
                        onDelete = { onDeleteFont(font) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ImportFormatsBanner(
    hasCustomFonts: Boolean,
    onImportFont: () -> Unit,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_fonts_empty_1798171431922)
    } else null

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onImportFont),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        if (!hasCustomFonts) {
            Column(modifier = Modifier.fillMaxWidth()) {
                AsyncImage(
                    model = R.drawable.img_fonts_empty_1798171431922,
                    contentDescription = stringResource(R.string.cd_fonts_illustration),
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 7.5f),
                )
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "أضف أي خط من جهازك للكتابة والتصدير",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "يقوم وراق تلقائياً بتحويل خطوط الويب WOFF و WOFF2 إلى صيغة قياسية قابلة للكتابة والتضمين داخل ملفات DOCX و PDF دون فقدان الجودة.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FormatBadge("TTF", BadgeTtf)
                        FormatBadge("OTF", BadgeOtf)
                        FormatBadge("WOFF", BadgeWoff)
                        FormatBadge("WOFF2", BadgeWoff2)
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "استيراد خط جديد وتضمينه تلقائياً",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FormatBadge("TTF", BadgeTtf)
                        FormatBadge("OTF", BadgeOtf)
                        FormatBadge("WOFF", BadgeWoff)
                        FormatBadge("WOFF2", BadgeWoff2)
                    }
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Outlined.Add,
                        contentDescription = "إضافة خط",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }
    }
}

@Composable
private fun FontSpecimenCard(
    font: ResolvedFont,
    composeFontFamily: androidx.compose.ui.text.font.FontFamily,
    sampleText: String,
    onDelete: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            .testTag("font_card_${font.id}"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = font.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        modifier = Modifier.padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FormatBadge(
                            label = font.originalFormat.label,
                            color = fontFormatColor(font.originalFormat),
                        )
                        if (font.isBuiltIn) {
                            FormatBadge("مُدمج", MaterialTheme.colorScheme.tertiary)
                        } else {
                            FormatBadge("مضاف", MaterialTheme.colorScheme.secondary)
                        }
                        if (font.supportsArabic) {
                            FormatBadge("عربي", MaterialTheme.colorScheme.primary)
                        }
                        if (font.fileSizeBytes > 0L) {
                            Text(
                                text = formatBytes(font.fileSizeBytes),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (!font.isBuiltIn) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_font_${font.id}"),
                    ) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = "حذف الخط",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                } else {
                    Spacer(Modifier.width(12.dp))
                }
            }

            // Live Specimen Rendered Directly in the Imported Font!
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 8.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Text(
                    text = sampleText,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = composeFontFamily,
                        fontSize = 19.sp,
                        lineHeight = 30.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
