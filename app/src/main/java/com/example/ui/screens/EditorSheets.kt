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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InsertPageBreak
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.docx.DocBlock
import com.example.core.docx.ListType
import com.example.core.docx.PageSetup
import com.example.core.docx.PageSizePreset
import com.example.core.docx.ParagraphStyle
import com.example.core.font.FontManager
import com.example.core.font.ResolvedFont
import com.example.ui.components.FormatBadge
import com.example.ui.components.docxBadgeColor
import com.example.ui.components.fontFormatColor
import com.example.ui.components.pdfBadgeColor
import com.example.ui.theme.DocumentHighlightColors
import com.example.ui.theme.DocumentTextColors
import java.io.File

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
                        .height(44.dp)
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
fun ParagraphStyleSheet(
    paragraph: DocBlock.Paragraph,
    onSelectStyle: (ParagraphStyle) -> Unit,
    onLineSpacingChange: (Float) -> Unit,
    onSpaceAfterChange: (Float) -> Unit,
    onToggleShading: () -> Unit,
    onToggleBottomBorder: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("نمط وتباعد الفقرة", style = MaterialTheme.typography.titleLarge)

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

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("تباعد الأسطر", style = MaterialTheme.typography.titleSmall)
                    Text("%.2f×".format(paragraph.lineSpacingMultiplier), style = MaterialTheme.typography.labelLarge)
                }
                Slider(
                    value = paragraph.lineSpacingMultiplier,
                    onValueChange = onLineSpacingChange,
                    valueRange = 1.0f..2.2f,
                )
            }

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("المسافة بعد الفقرة", style = MaterialTheme.typography.titleSmall)
                    Text("${paragraph.spaceAfterPt.toInt()} pt", style = MaterialTheme.typography.labelLarge)
                }
                Slider(
                    value = paragraph.spaceAfterPt,
                    onValueChange = onSpaceAfterChange,
                    valueRange = 0f..28f,
                )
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PageSetupSheet(
    pageSetup: PageSetup,
    onUpdatePageSetup: (PageSetup) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("إعداد الصفحة والهوامش", style = MaterialTheme.typography.titleLarge)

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
                        ) {
                            Text(preset.labelAr)
                        }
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
    onInsertParagraph: () -> Unit,
    onInsertHeading: () -> Unit,
    onInsertBullet: () -> Unit,
    onInsertNumbered: () -> Unit,
    onInsertTable: () -> Unit,
    onInsertImage: () -> Unit,
    onInsertPageBreak: () -> Unit,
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
            Text("إدراج عنصر جديد", style = MaterialTheme.typography.titleLarge)
            val items = listOf(
                Triple("فقرة نصية", Icons.Outlined.Description, onInsertParagraph),
                Triple("عنوان جديد", Icons.Outlined.Title, onInsertHeading),
                Triple("قائمة نقطية", Icons.Outlined.FormatListBulleted, onInsertBullet),
                Triple("قائمة مرقمة", Icons.Outlined.FormatListNumbered, onInsertNumbered),
                Triple("جدول (3×3)", Icons.Outlined.TableChart, onInsertTable),
                Triple("صورة من الجهاز", Icons.Outlined.Image, onInsertImage),
                Triple("فاصل صفحة", Icons.Outlined.InsertPageBreak, onInsertPageBreak),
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
                                .height(58.dp)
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
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = PDF, 1 = DOCX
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

            // Active Fonts Included Badge Row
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

                // Live Real PDF Preview via Android PdfRenderer!
                LivePdfPreviewBox(
                    pdfBytes = pdfPreviewBytes,
                    isLoading = isExporting,
                )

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
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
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
                ) {
                    CircularProgressIndicator()
                }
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
