package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Comment
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.FormatAlignRight
import androidx.compose.material.icons.automirrored.outlined.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.outlined.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.FormatTextdirectionLToR
import androidx.compose.material.icons.automirrored.outlined.FormatTextdirectionRToL
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.FormatAlignJustify
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatClear
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.FormatPaint
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.FormatStrikethrough
import androidx.compose.material.icons.outlined.FormatUnderlined
import androidx.compose.material.icons.outlined.HorizontalRule
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InsertPageBreak
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material.icons.outlined.Toc
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.docx.DocBlock
import com.example.core.docx.DocumentComment
import com.example.core.docx.ListType
import com.example.core.docx.OutlineEntry
import com.example.core.docx.PageSetup
import com.example.core.docx.PageSizePreset
import com.example.core.docx.ParagraphAlignment
import com.example.core.docx.ParagraphStyle
import com.example.core.docx.TextRun
import com.example.core.font.FontManager
import com.example.core.font.ResolvedFont
import com.example.ui.components.FormatBadge
import com.example.ui.components.docxBadgeColor
import com.example.ui.components.fontFormatColor
import com.example.ui.components.pdfBadgeColor
import com.example.ui.theme.DocumentHighlightColors
import com.example.ui.theme.DocumentTextColors
import com.example.viewmodel.TextCaseMode
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

private val DocumentPageColors = listOf(
    "FFFFFF" to "أبيض",
    "FCF9F2" to "كريمي",
    "F7F3E8" to "عاجي",
    "F1F7FC" to "أزرق هادئ",
    "F2F8F3" to "أخضر هادئ",
    "F5EFE4" to "ورق عتيق",
)

private val CuratedSymbols = listOf(
    "«", "»", "—", "–", "…", "•", "✓", "✗",
    "★", "©", "®", "™", "§", "¶", "°", "±",
    "×", "÷", "≠", "≤", "≥", "∞", "٪", "﷼",
    "$", "€", "£", "¥", "→", "←", "↑", "↓",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoogleDocsFormatSheet(
    paragraph: DocBlock.Paragraph,
    activeRun: TextRun?,
    activeFontName: String,
    activeSizePt: Float,
    hasCopiedStyle: Boolean,
    fonts: List<ResolvedFont>,
    fontManager: FontManager,
    onToggleBold: () -> Unit,
    onToggleItalic: () -> Unit,
    onToggleUnderline: () -> Unit,
    onToggleStrike: () -> Unit,
    onToggleSubscript: () -> Unit,
    onToggleSuperscript: () -> Unit,
    onOpenLinkEditor: () -> Unit,
    onCopyOrApplyStyle: () -> Unit,
    onTransformCase: (TextCaseMode) -> Unit,
    onSelectStyle: (ParagraphStyle) -> Unit,
    onOpenFontPicker: () -> Unit,
    onSetFontSize: (Float) -> Unit,
    onAdjustFontSize: (Float) -> Unit,
    onSelectTextColor: (String) -> Unit,
    onSelectHighlight: (String?) -> Unit,
    onOpenFullColorPicker: () -> Unit,
    onClearFormatting: () -> Unit,
    onSelectAlignment: (ParagraphAlignment) -> Unit,
    onToggleDirection: () -> Unit,
    onToggleBullet: () -> Unit,
    onToggleNumbered: () -> Unit,
    onToggleChecklist: () -> Unit,
    onAdjustIndent: (Float) -> Unit,
    onLineSpacingChange: (Float) -> Unit,
    onSpaceBeforeChange: (Float) -> Unit,
    onSpaceAfterChange: (Float) -> Unit,
    onToggleShading: () -> Unit,
    onToggleBottomBorder: () -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val activeFontFamily = remember(activeFontName, fonts) {
        fontManager.getComposeFontFamily(activeFontName, fonts)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
        ) {
            PrimaryTabRow(
                selectedTabIndex = selectedTab,
                containerColor = Color.Transparent,
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("النص", style = MaterialTheme.typography.titleSmall) },
                    modifier = Modifier.testTag("format_tab_text"),
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("الفقرة", style = MaterialTheme.typography.titleSmall) },
                    modifier = Modifier.testTag("format_tab_paragraph"),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (selectedTab == 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FormatChipToggle(activeRun?.isBold == true, onToggleBold, "format_bold") {
                            Icon(Icons.Outlined.FormatBold, contentDescription = "غامق")
                        }
                        FormatChipToggle(activeRun?.isItalic == true, onToggleItalic, "format_italic") {
                            Icon(Icons.Outlined.FormatItalic, contentDescription = "مائل")
                        }
                        FormatChipToggle(activeRun?.isUnderline == true, onToggleUnderline, "format_underline") {
                            Icon(Icons.Outlined.FormatUnderlined, contentDescription = "تسطير")
                        }
                        FormatChipToggle(activeRun?.isStrikethrough == true, onToggleStrike, "format_strike") {
                            Icon(Icons.Outlined.FormatStrikethrough, contentDescription = "يتوسطه خط")
                        }
                        FormatChipToggle(activeRun?.isSubscript == true, onToggleSubscript, "format_subscript") {
                            Text("X₂", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                        }
                        FormatChipToggle(activeRun?.isSuperscript == true, onToggleSuperscript, "format_superscript") {
                            Text("X²", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                        }
                    }

                    // Link & Format Painter & Case Transform quick row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilledTonalButton(
                            onClick = onOpenLinkEditor,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("format_link_button"),
                        ) {
                            Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (!activeRun?.linkUrl.isNullOrBlank()) "تعديل الرابط" else "رابط")
                        }
                        FilledTonalButton(
                            onClick = onCopyOrApplyStyle,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("format_painter_button"),
                        ) {
                            Icon(Icons.Outlined.FormatPaint, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (hasCopiedStyle) "تطبيق التنسيق" else "نسخ التنسيق")
                        }
                    }

                    // Latin text case helper chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("حالة الأحرف", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FilterChip(selected = false, onClick = { onTransformCase(TextCaseMode.UPPER) }, label = { Text("AA") })
                        FilterChip(selected = false, onClick = { onTransformCase(TextCaseMode.LOWER) }, label = { Text("aa") })
                        FilterChip(selected = false, onClick = { onTransformCase(TextCaseMode.TITLE) }, label = { Text("Aa") })
                    }

                    HorizontalDivider()

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("النمط", style = MaterialTheme.typography.titleSmall)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ParagraphStyle.entries) { style ->
                                FilterChip(
                                    selected = paragraph.style == style,
                                    onClick = { onSelectStyle(style) },
                                    label = { Text(style.labelAr) },
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                            .clickable(onClick = onOpenFontPicker)
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("format_open_font_picker"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "الخط",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = activeFontName,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = activeFontFamily,
                                    fontSize = 18.sp,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            Icons.Outlined.ChevronLeft,
                            contentDescription = "تغيير الخط",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("حجم الخط", style = MaterialTheme.typography.titleSmall)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onAdjustFontSize(-1f) },
                                    modifier = Modifier.testTag("format_size_minus"),
                                ) { Text("−", style = MaterialTheme.typography.headlineSmall) }
                                Text(
                                    "${activeSizePt.roundToInt()} pt",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                )
                                IconButton(
                                    onClick = { onAdjustFontSize(+1f) },
                                    modifier = Modifier.testTag("format_size_plus"),
                                ) { Text("+", style = MaterialTheme.typography.headlineSmall) }
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(listOf(9f, 10f, 11f, 12f, 14f, 16f, 18f, 22f, 26f, 32f, 40f)) { pt ->
                                FilterChip(
                                    selected = kotlin.math.abs(activeSizePt - pt) < 0.6f,
                                    onClick = { onSetFontSize(pt) },
                                    label = { Text("${pt.toInt()}") },
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("لون النص", style = MaterialTheme.typography.titleSmall)
                            TextButton(onClick = onOpenFullColorPicker) { Text("ألوان مخصصة") }
                        }
                        val currentTextHex = activeRun?.textColorHex ?: "1A2124"
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(DocumentTextColors) { rgb ->
                                val hex = "%06X".format(rgb)
                                val selected = hex.equals(currentTextHex, ignoreCase = true)
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF000000L or rgb.toLong()))
                                        .border(
                                            width = if (selected) 3.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.outlineVariant,
                                            shape = CircleShape,
                                        )
                                        .clickable { onSelectTextColor(hex) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (selected) {
                                        Icon(
                                            Icons.Outlined.Check,
                                            contentDescription = "مختار",
                                            tint = if (rgb == 0xFFFFFF) Color.Black else Color.White,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("لون التظليل", style = MaterialTheme.typography.titleSmall)
                        val currentHighlightHex = activeRun?.highlightColorHex
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(DocumentHighlightColors) { rgb ->
                                val hex = rgb?.let { "%06X".format(it) }
                                val selected = hex.equals(currentHighlightHex, ignoreCase = true) ||
                                    (hex == null && currentHighlightHex == null)
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (rgb != null) Color(0xFF000000L or rgb.toLong())
                                            else MaterialTheme.colorScheme.surfaceContainer
                                        )
                                        .border(
                                            width = if (selected) 2.5.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.outlineVariant,
                                            shape = RoundedCornerShape(12.dp),
                                        )
                                        .clickable { onSelectHighlight(hex) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (rgb == null) {
                                        Text("بلا", style = MaterialTheme.typography.labelSmall)
                                    } else if (selected) {
                                        Icon(Icons.Outlined.Check, contentDescription = "مختار", tint = Color(0xFF1A2124))
                                    }
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = onClearFormatting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("format_clear_button"),
                    ) {
                        Icon(Icons.Outlined.FormatClear, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("مسح تنسيق النص")
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("المحاذاة", style = MaterialTheme.typography.titleSmall)
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            val alignments = listOf(
                                ParagraphAlignment.RIGHT to Icons.AutoMirrored.Outlined.FormatAlignRight,
                                ParagraphAlignment.CENTER to Icons.Outlined.FormatAlignCenter,
                                ParagraphAlignment.LEFT to Icons.AutoMirrored.Outlined.FormatAlignLeft,
                                ParagraphAlignment.JUSTIFY to Icons.Outlined.FormatAlignJustify,
                            )
                            alignments.forEachIndexed { idx, (align, icon) ->
                                SegmentedButton(
                                    selected = paragraph.alignment == align,
                                    onClick = { onSelectAlignment(align) },
                                    shape = SegmentedButtonDefaults.itemShape(idx, alignments.size),
                                    label = {
                                        Icon(icon, contentDescription = align.labelAr, modifier = Modifier.size(20.dp))
                                    },
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("اتجاه الكتابة", style = MaterialTheme.typography.titleSmall)
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            SegmentedButton(
                                selected = paragraph.isRtl,
                                onClick = { if (!paragraph.isRtl) onToggleDirection() },
                                shape = SegmentedButtonDefaults.itemShape(0, 2),
                                icon = {
                                    Icon(
                                        Icons.AutoMirrored.Outlined.FormatTextdirectionRToL,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                            ) { Text("يمين لليسار") }
                            SegmentedButton(
                                selected = !paragraph.isRtl,
                                onClick = { if (paragraph.isRtl) onToggleDirection() },
                                shape = SegmentedButtonDefaults.itemShape(1, 2),
                                icon = {
                                    Icon(
                                        Icons.AutoMirrored.Outlined.FormatTextdirectionLToR,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                            ) { Text("يسار لليمين") }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("القوائم", style = MaterialTheme.typography.titleSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FormatChipToggle(paragraph.listType == ListType.BULLET, onToggleBullet, "format_bullet_list") {
                                    Icon(Icons.AutoMirrored.Outlined.FormatListBulleted, contentDescription = "قائمة نقطية")
                                }
                                FormatChipToggle(paragraph.listType == ListType.NUMBERED, onToggleNumbered, "format_numbered_list") {
                                    Icon(Icons.Outlined.FormatListNumbered, contentDescription = "قائمة مرقمة")
                                }
                                FormatChipToggle(paragraph.listType == ListType.CHECKLIST, onToggleChecklist, "format_checklist") {
                                    Icon(Icons.Outlined.CheckBox, contentDescription = "قائمة مهام")
                                }
                            }
                        }
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            horizontalAlignment = Alignment.End,
                        ) {
                            Text("المسافة البادئة", style = MaterialTheme.typography.titleSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FormatChipToggle(false, { onAdjustIndent(-14f) }, "format_indent_decrease") {
                                    Icon(Icons.AutoMirrored.Outlined.FormatIndentDecrease, contentDescription = "تقليل الإزاحة")
                                }
                                FormatChipToggle(false, { onAdjustIndent(+14f) }, "format_indent_increase") {
                                    Icon(Icons.AutoMirrored.Outlined.FormatIndentIncrease, contentDescription = "زيادة الإزاحة")
                                }
                            }
                        }
                    }

                    HorizontalDivider()

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("تباعد الأسطر", style = MaterialTheme.typography.titleSmall)
                            Text("%.2f×".format(paragraph.lineSpacingMultiplier), style = MaterialTheme.typography.labelLarge)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(1.0f, 1.15f, 1.5f, 2.0f).forEach { mult ->
                                FilterChip(
                                    selected = kotlin.math.abs(paragraph.lineSpacingMultiplier - mult) < 0.06f,
                                    onClick = { onLineSpacingChange(mult) },
                                    label = { Text("%.2g×".format(mult)) },
                                )
                            }
                        }
                        Slider(
                            value = paragraph.lineSpacingMultiplier,
                            onValueChange = onLineSpacingChange,
                            valueRange = 1.0f..2.5f,
                        )
                    }

                    Column {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("المسافة قبل الفقرة", style = MaterialTheme.typography.titleSmall)
                            Text("${paragraph.spaceBeforePt.toInt()} pt", style = MaterialTheme.typography.labelLarge)
                        }
                        Slider(value = paragraph.spaceBeforePt, onValueChange = onSpaceBeforeChange, valueRange = 0f..36f)
                    }

                    Column {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("المسافة بعد الفقرة", style = MaterialTheme.typography.titleSmall)
                            Text("${paragraph.spaceAfterPt.toInt()} pt", style = MaterialTheme.typography.labelLarge)
                        }
                        Slider(value = paragraph.spaceAfterPt, onValueChange = onSpaceAfterChange, valueRange = 0f..36f)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("صندوق تمييز / اقتباس", style = MaterialTheme.typography.bodyLarge)
                        Switch(checked = paragraph.shadingHex != null, onCheckedChange = { onToggleShading() })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("خط سفلي فاصل", style = MaterialTheme.typography.bodyLarge)
                        Switch(checked = paragraph.hasBottomBorder, onCheckedChange = { onToggleBottomBorder() })
                    }
                }
            }
        }
    }
}

@Composable
private fun FormatChipToggle(
    active: Boolean,
    onClick: () -> Unit,
    tag: String,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (active) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .size(48.dp)
            .border(
                width = if (active) 1.5.dp else 1.dp,
                color = if (active) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(12.dp),
            )
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
    ) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentOutlineSheet(
    entries: List<OutlineEntry>,
    onJumpToEntry: (OutlineEntry) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Outlined.Toc, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("مخطط المستند", style = MaterialTheme.typography.titleLarge)
            }

            if (entries.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "لا توجد عناوين بعد. حدد أي سطر وغيّر نمطه إلى «عنوان رئيسي» أو «عنوان 1–3» من قائمة التنسيق A ليظهر هنا.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(entries, key = { it.blockId }) { entry ->
                        val startIndent = when (entry.style) {
                            ParagraphStyle.TITLE -> 0.dp
                            ParagraphStyle.HEADING_1 -> 6.dp
                            ParagraphStyle.SUBTITLE, ParagraphStyle.HEADING_2 -> 18.dp
                            ParagraphStyle.HEADING_3 -> 30.dp
                            else -> 0.dp
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onJumpToEntry(entry)
                                    onDismiss()
                                },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = startIndent + 8.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = entry.title,
                                    style = if (entry.style == ParagraphStyle.TITLE || entry.style == ParagraphStyle.HEADING_1) {
                                        MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                    } else {
                                        MaterialTheme.typography.bodyLarge
                                    },
                                    color = if (entry.style == ParagraphStyle.TITLE || entry.style == ParagraphStyle.HEADING_1) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                FormatBadge(entry.style.labelAr, MaterialTheme.colorScheme.secondary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WordCountDialog(
    words: Int,
    chars: Int,
    paragraphs: Int,
    totalPages: Int,
    pagePresetLabel: String,
    usedFonts: Set<String>,
    onDismiss: () -> Unit,
) {
    val readMinutes = if (words == 0) 0 else ceil(words / 200.0).toInt().coerceAtLeast(1)

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.TextFields, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("إحصاءات المستند") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                StatRow("عدد الصفحات", "$totalPages")
                StatRow("عدد الكلمات", "$words")
                StatRow("عدد الأحرف", "$chars")
                StatRow("عدد الفقرات", "$paragraphs")
                StatRow("وقت القراءة التقريبي", if (readMinutes == 0) "أقل من دقيقة" else "$readMinutes دقيقة")
                StatRow("حجم الصفحة", pagePresetLabel)
                StatRow("الخطوط المستخدمة", "${usedFonts.size}")
                if (usedFonts.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(usedFonts.toList()) { font ->
                            FormatBadge(font, MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("حسناً") }
        },
    )
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
    }
}

@Composable
fun LinkEditorDialog(
    initialUrl: String?,
    onSave: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var url by remember(initialUrl) { mutableStateOf(initialUrl.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.Link, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text(if (initialUrl.isNullOrBlank()) "إضافة رابط" else "تعديل الرابط") },
        text = {
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                label = { Text("https://example.com") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(url)
                    onDismiss()
                }
            ) { Text("حفظ") }
        },
        dismissButton = {
            Row {
                if (!initialUrl.isNullOrBlank()) {
                    TextButton(
                        onClick = {
                            onSave(null)
                            onDismiss()
                        }
                    ) { Text("إزالة", color = MaterialTheme.colorScheme.error) }
                }
                TextButton(onClick = onDismiss) { Text("إلغاء") }
            }
        },
    )
}

@Composable
fun TableSizeDialog(
    onConfirm: (rows: Int, cols: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var rows by remember { mutableIntStateOf(3) }
    var cols by remember { mutableIntStateOf(3) }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.TableChart, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("إدراج جدول مخصص") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("عدد الصفوف", style = MaterialTheme.typography.titleSmall)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { if (rows > 1) rows-- }) { Text("−", style = MaterialTheme.typography.headlineSmall) }
                        Text("$rows", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        IconButton(onClick = { if (rows < 8) rows++ }) { Text("+", style = MaterialTheme.typography.headlineSmall) }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("عدد الأعمدة", style = MaterialTheme.typography.titleSmall)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { if (cols > 1) cols-- }) { Text("−", style = MaterialTheme.typography.headlineSmall) }
                        Text("$cols", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        IconButton(onClick = { if (cols < 6) cols++ }) { Text("+", style = MaterialTheme.typography.headlineSmall) }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(rows, cols); onDismiss() }) { Text("إدراج") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        },
    )
}

@Composable
fun HeaderFooterDialog(
    initialHeader: String,
    initialFooter: String,
    initialShowNumbers: Boolean,
    onSave: (header: String, footer: String, showNumbers: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var header by remember(initialHeader) { mutableStateOf(initialHeader) }
    var footer by remember(initialFooter) { mutableStateOf(initialFooter) }
    var showNums by remember(initialShowNumbers) { mutableStateOf(initialShowNumbers) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.ViewAgenda, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("رأس وتذييل الصفحة") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = header,
                    onValueChange = { header = it },
                    label = { Text("نص رأس الصفحة") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = footer,
                    onValueChange = { footer = it },
                    label = { Text("نص تذييل الصفحة") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("إظهار أرقام الصفحات", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = showNums, onCheckedChange = { showNums = it })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(header, footer, showNums); onDismiss() }) { Text("حفظ") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        },
    )
}

@Composable
fun JumpToPageDialog(
    totalPages: Int,
    onJump: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var input by remember { mutableStateOf("1") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("الانتقال إلى صفحة") },
        text = {
            OutlinedTextField(
                value = input,
                onValueChange = { v -> input = v.filter { it.isDigit() }.take(4) },
                label = { Text("رقم الصفحة (1 – $totalPages)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val page = input.toIntOrNull()?.coerceIn(1, totalPages) ?: 1
                    onJump(page)
                    onDismiss()
                }
            ) { Text("انتقال") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentsSheet(
    comments: List<DocumentComment>,
    quotePreview: String,
    onAddComment: (String) -> Unit,
    onToggleResolve: (String) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember { mutableStateOf("") }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.AutoMirrored.Outlined.Comment, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("التعليقات والملاحظات (${comments.size})", style = MaterialTheme.typography.titleLarge)
            }

            if (quotePreview.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "«$quotePreview»",
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text("أضف تعليقاً أو ملاحظة…") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = {
                        if (draft.isNotBlank()) {
                            onAddComment(draft)
                            draft = ""
                        }
                    },
                    modifier = Modifier.height(48.dp),
                ) { Text("إضافة") }
            }

            if (comments.isEmpty()) {
                Text(
                    "لا توجد تعليقات على هذا المستند بعد.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(comments, key = { it.id }) { comment ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (comment.quoteSnippet.isNotBlank()) {
                                    Text(
                                        text = "«${comment.quoteSnippet}»",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    text = comment.text,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        textDecoration = if (comment.isResolved) TextDecoration.LineThrough else TextDecoration.None
                                    ),
                                    color = if (comment.isResolved) MaterialTheme.colorScheme.onSurfaceVariant
                                    else MaterialTheme.colorScheme.onSurface,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                ) {
                                    TextButton(onClick = { onToggleResolve(comment.id) }) {
                                        Text(if (comment.isResolved) "إعادة فتح" else "تم الحل")
                                    }
                                    IconButton(onClick = { onDelete(comment.id) }) {
                                        Icon(
                                            Icons.Outlined.DeleteOutline,
                                            contentDescription = "حذف التعليق",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpecialSymbolsSheet(
    onInsertText: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val today = remember {
        SimpleDateFormat("d MMMM yyyy", Locale.forLanguageTag("ar")).format(Date())
    }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("إدراج تاريخ أو رمز خاص", style = MaterialTheme.typography.titleLarge)

            FilledTonalButton(
                onClick = {
                    onInsertText(today)
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("تاريخ اليوم: $today")
            }

            CuratedSymbols.chunked(8).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    rowItems.forEach { sym ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    onInsertText(sym)
                                    onDismiss()
                                },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(sym, fontSize = 18.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FontPickerSheet(
    fonts: List<ResolvedFont>,
    fontManager: FontManager,
    selectedFontName: String,
    onSelectFont: (String) -> Unit,
    onApplyToEntireDoc: (String) -> Unit,
    onImportNewFont: () -> Unit,
    onDismiss: () -> Unit,
) {
    var search by remember { mutableStateOf("") }
    val filtered = remember(fonts, search) {
        if (search.isBlank()) fonts
        else fonts.filter {
            it.displayName.contains(search, ignoreCase = true) ||
                it.familyName.contains(search, ignoreCase = true)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("اختيار الخط", style = MaterialTheme.typography.titleLarge)
                FilledTonalButton(
                    onClick = onImportNewFont,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("sheet_import_font_button"),
                ) {
                    Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("إضافة خط")
                }
            }

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("ابحث بين خطوطك… (TTF / OTF / WOFF / WOFF2)") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
            )

            OutlinedButton(
                onClick = {
                    onApplyToEntireDoc(selectedFontName)
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("apply_font_all_button"),
            ) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("تطبيق «$selectedFontName» على المستند بالكامل")
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(filtered, key = { it.id }) { font ->
                    val isSelected = font.familyName.equals(selectedFontName, ignoreCase = true)
                    val ff = remember(font.id) { fontManager.getComposeFontFamily(font.familyName, fonts) }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(14.dp),
                            )
                            .clickable {
                                onSelectFont(font.familyName)
                                onDismiss()
                            },
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.surface,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = font.displayName,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = ff,
                                        fontSize = 17.sp,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(
                                    modifier = Modifier.padding(top = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    FormatBadge(font.originalFormat.label, fontFormatColor(font.originalFormat))
                                    if (!font.isBuiltIn) FormatBadge("مضاف", MaterialTheme.colorScheme.secondary)
                                    if (font.supportsArabic) FormatBadge("عربي", MaterialTheme.colorScheme.primary)
                                }
                            }
                            if (isSelected) {
                                Icon(
                                    Icons.Outlined.Check,
                                    contentDescription = "مختار",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ColorPickerSheet(
    currentTextColorHex: String,
    currentHighlightHex: String?,
    onSelectTextColor: (String) -> Unit,
    onSelectHighlight: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var customHex by remember { mutableStateOf(currentTextColorHex) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("لون النص والتظليل", style = MaterialTheme.typography.titleLarge)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("لون النص", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(DocumentTextColors) { rgb ->
                        val hex = "%06X".format(rgb)
                        val selected = hex.equals(currentTextColorHex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF000000L or rgb.toLong()))
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline,
                                    shape = CircleShape,
                                )
                                .clickable {
                                    onSelectTextColor(hex)
                                    customHex = hex
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Icon(
                                    Icons.Outlined.Check,
                                    contentDescription = null,
                                    tint = if (rgb == 0xFFFFFF) Color.Black else Color.White,
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = customHex,
                        onValueChange = { customHex = it.filter { c -> c.isLetterOrDigit() }.take(6).uppercase() },
                        label = { Text("كود اللون HEX") },
                        prefix = { Text("#") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            if (customHex.length == 6) {
                                onSelectTextColor(customHex)
                                onDismiss()
                            }
                        },
                        modifier = Modifier.height(48.dp),
                    ) { Text("تطبيق") }
                }
            }

            HorizontalDivider()

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("لون التظليل الخلفي", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(DocumentHighlightColors) { rgb ->
                        val hex = rgb?.let { "%06X".format(it) }
                        val selected = hex.equals(currentHighlightHex, ignoreCase = true) ||
                            (hex == null && currentHighlightHex == null)
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (rgb != null) Color(0xFF000000L or rgb.toLong())
                                    else MaterialTheme.colorScheme.surfaceContainer
                                )
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(12.dp),
                                )
                                .clickable { onSelectHighlight(hex) },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (rgb == null) {
                                Text("بلا", style = MaterialTheme.typography.labelSmall)
                            } else if (selected) {
                                Icon(Icons.Outlined.Check, contentDescription = null, tint = Color(0xFF1A2124))
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PageSetupSheet(
    pageSetup: PageSetup,
    onUpdatePageSetup: (PageSetup) -> Unit,
    onOpenHeaderFooter: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("إعداد الصفحة والمظهر", style = MaterialTheme.typography.titleLarge)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("حجم الورق", style = MaterialTheme.typography.titleSmall)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    PageSizePreset.entries.forEachIndexed { idx, preset ->
                        val selected = kotlin.math.abs(
                            minOf(pageSetup.widthTwips, pageSetup.heightTwips) - preset.widthTwips
                        ) < 120
                        SegmentedButton(
                            selected = selected,
                            onClick = {
                                onUpdatePageSetup(
                                    pageSetup.copy(
                                        widthTwips = preset.widthTwips,
                                        heightTwips = preset.heightTwips,
                                    )
                                )
                            },
                            shape = SegmentedButtonDefaults.itemShape(idx, PageSizePreset.entries.size),
                        ) { Text(preset.labelAr) }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("الاتجاه", style = MaterialTheme.typography.titleSmall)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = !pageSetup.isLandscape,
                        onClick = { onUpdatePageSetup(pageSetup.copy(isLandscape = false)) },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                    ) { Text("عمودي") }
                    SegmentedButton(
                        selected = pageSetup.isLandscape,
                        onClick = { onUpdatePageSetup(pageSetup.copy(isLandscape = true)) },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                    ) { Text("أفقي") }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("الهوامش", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "ضيق (1 سم)" to 567,
                        "قياسي (2 سم)" to 1134,
                        "واسع (3 سم)" to 1701,
                    ).forEach { (label, tw) ->
                        FilterChip(
                            selected = kotlin.math.abs(pageSetup.marginLeftTwips - tw) < 80,
                            onClick = {
                                onUpdatePageSetup(
                                    pageSetup.copy(
                                        marginTopTwips = tw,
                                        marginBottomTwips = tw,
                                        marginLeftTwips = tw,
                                        marginRightTwips = tw,
                                    )
                                )
                            },
                            label = { Text(label) },
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("لون الصفحة", style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(DocumentPageColors) { (hex, label) ->
                        val selected = pageSetup.pageColorHex.equals(hex, ignoreCase = true)
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color(android.graphics.Color.parseColor("#$hex")))
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outlineVariant,
                                        shape = CircleShape,
                                    )
                                    .clickable {
                                        onUpdatePageSetup(pageSetup.copy(pageColorHex = hex))
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (selected) {
                                    Icon(Icons.Outlined.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                            Text(label, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    onDismiss()
                    onOpenHeaderFooter()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Icon(Icons.Outlined.ViewAgenda, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("تعديل رأس وتذييل الصفحة وأرقام الصفحات")
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("اتجاه الصفحة من اليمين إلى اليسار (RTL)", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = pageSetup.rtlSection,
                    onCheckedChange = { onUpdatePageSetup(pageSetup.copy(rtlSection = it)) },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InsertBlockSheet(
    onInsertImage: () -> Unit,
    onInsertTableCustom: () -> Unit,
    onInsertHorizontalRule: () -> Unit,
    onInsertPageBreak: () -> Unit,
    onInsertLink: () -> Unit,
    onInsertComment: () -> Unit,
    onOpenHeaderFooter: () -> Unit,
    onOpenSymbolsAndDate: () -> Unit,
    onSetHeading: () -> Unit,
    onSetQuote: () -> Unit,
    onToggleBullet: () -> Unit,
    onToggleNumbered: () -> Unit,
    onToggleChecklist: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("إدراج داخل المستند", style = MaterialTheme.typography.titleLarge)
            val items = listOf(
                Triple("صورة", Icons.Outlined.Image, onInsertImage),
                Triple("جدول مخصص", Icons.Outlined.TableChart, onInsertTableCustom),
                Triple("رابط", Icons.Outlined.Link, onInsertLink),
                Triple("تعليق", Icons.AutoMirrored.Outlined.Comment, onInsertComment),
                Triple("قائمة مهام", Icons.Outlined.CheckBox, onToggleChecklist),
                Triple("خط فاصل", Icons.Outlined.HorizontalRule, onInsertHorizontalRule),
                Triple("فاصل صفحة", Icons.Outlined.InsertPageBreak, onInsertPageBreak),
                Triple("رأس وتذييل", Icons.Outlined.ViewAgenda, onOpenHeaderFooter),
                Triple("تاريخ / رمز", Icons.Outlined.CalendarToday, onOpenSymbolsAndDate),
                Triple("عنوان فرعي", Icons.Outlined.Title, onSetHeading),
                Triple("اقتباس", Icons.Outlined.FormatQuote, onSetQuote),
                Triple("قائمة نقطية", Icons.AutoMirrored.Outlined.FormatListBulleted, onToggleBullet),
                Triple("قائمة مرقمة", Icons.Outlined.FormatListNumbered, onToggleNumbered),
            )
            items.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    pair.forEach { (label, icon, action) ->
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                                .clickable {
                                    onDismiss()
                                    action()
                                },
                            color = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(label, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportAndPreviewSheet(
    documentTitle: String,
    usedFonts: Set<String>,
    pdfPreviewBytes: ByteArray?,
    isExporting: Boolean,
    onRequestPdfPreview: () -> Unit,
    onSaveDocx: (fileName: String, embedFonts: Boolean) -> Unit,
    onShareDocx: (fileName: String, embedFonts: Boolean) -> Unit,
    onSavePdf: (fileName: String, includePageNumbers: Boolean) -> Unit,
    onSharePdf: (fileName: String, includePageNumbers: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var fileName by remember(documentTitle) { mutableStateOf(documentTitle) }
    var embedFontsInDocx by remember { mutableStateOf(true) }
    var includePageNumbers by remember { mutableStateOf(true) }

    LaunchedEffect(selectedTab) {
        if (selectedTab == 0 && pdfPreviewBytes == null) {
            onRequestPdfPreview()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("معاينة وتصدير المستند", style = MaterialTheme.typography.titleLarge)

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    icon = { Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp)) },
                ) { Text("PDF بالخط المضاف") }
                SegmentedButton(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    icon = { Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(18.dp)) },
                ) { Text("DOCX معدّل") }
            }

            OutlinedTextField(
                value = fileName,
                onValueChange = { fileName = it },
                label = { Text("اسم الملف عند التصدير") },
                suffix = { Text(if (selectedTab == 0) ".pdf" else ".docx") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("الخطوط المستخدمة في التصدير:", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(usedFonts.toList()) { fontName ->
                        FormatBadge(fontName, MaterialTheme.colorScheme.primary)
                    }
                }
            }

            if (selectedTab == 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("إضافة أرقام الصفحات أسفل الورقة", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = includePageNumbers, onCheckedChange = { includePageNumbers = it })
                }

                LivePdfPreviewBox(pdfBytes = pdfPreviewBytes, isLoading = isExporting)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = { onSavePdf(fileName, includePageNumbers) },
                        enabled = !isExporting,
                        colors = ButtonDefaults.buttonColors(containerColor = pdfBadgeColor()),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("export_save_pdf_button"),
                    ) {
                        Icon(Icons.Outlined.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("حفظ PDF")
                    }
                    FilledTonalButton(
                        onClick = { onSharePdf(fileName, includePageNumbers) },
                        enabled = !isExporting,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("export_share_pdf_button"),
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("مشاركة")
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "تضمين الخطوط داخل ملف DOCX",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            )
                            Text(
                                "يُضمّن ملفات TTF/OTF والخطوط المحوّلة من WOFF/WOFF2 داخل المستند ليظهر بنفس الخط على Word وأجهزة أخرى.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = embedFontsInDocx, onCheckedChange = { embedFontsInDocx = it })
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = { onSaveDocx(fileName, embedFontsInDocx) },
                        enabled = !isExporting,
                        colors = ButtonDefaults.buttonColors(containerColor = docxBadgeColor()),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("export_save_docx_button"),
                    ) {
                        Icon(Icons.Outlined.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("حفظ DOCX")
                    }
                    FilledTonalButton(
                        onClick = { onShareDocx(fileName, embedFontsInDocx) },
                        enabled = !isExporting,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("export_share_docx_button"),
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("مشاركة")
                    }
                }
            }
        }
    }
}

@Composable
private fun LivePdfPreviewBox(
    pdfBytes: ByteArray?,
    isLoading: Boolean,
) {
    val context = LocalContext.current
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var totalPages by remember { mutableIntStateOf(0) }
    var currentPage by remember { mutableIntStateOf(0) }

    DisposableEffect(pdfBytes, currentPage) {
        var tempFile: File? = null
        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        if (pdfBytes != null && pdfBytes.isNotEmpty()) {
            runCatching {
                tempFile = File(context.cacheDir, "live_preview.pdf").apply { writeBytes(pdfBytes) }
                pfd = ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY)
                renderer = PdfRenderer(pfd!!)
                totalPages = renderer!!.pageCount
                val safeIdx = currentPage.coerceIn(0, (totalPages - 1).coerceAtLeast(0))
                if (totalPages > 0) {
                    val page = renderer!!.openPage(safeIdx)
                    val scale = 2
                    val bmp = Bitmap.createBitmap(page.width * scale, page.height * scale, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(android.graphics.Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    page.close()
                    previewBitmap = bmp
                }
            }
        }
        onDispose {
            runCatching { renderer?.close() }
            runCatching { pfd?.close() }
            tempFile?.delete()
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (isLoading || (pdfBytes != null && previewBitmap == null)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    contentAlignment = Alignment.Center,
                ) { CircularProgressIndicator() }
            } else if (previewBitmap != null) {
                Image(
                    bitmap = previewBitmap!!.asImageBitmap(),
                    contentDescription = "معاينة صفحة PDF",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.White),
                )
                if (totalPages > 1) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = { if (currentPage > 0) currentPage-- },
                            enabled = currentPage > 0,
                        ) { Text("السابقة") }
                        Text("صفحة ${currentPage + 1} من $totalPages", style = MaterialTheme.typography.labelLarge)
                        OutlinedButton(
                            onClick = { if (currentPage < totalPages - 1) currentPage++ },
                            enabled = currentPage < totalPages - 1,
                        ) { Text("التالية") }
                    }
                }
            } else {
                Text("جاري تجهيز المعاينة الحية…", modifier = Modifier.padding(24.dp))
            }
        }
    }
}
