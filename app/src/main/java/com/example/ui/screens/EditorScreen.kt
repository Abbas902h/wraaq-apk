package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.FormatAlignRight
import androidx.compose.material.icons.automirrored.outlined.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.outlined.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.FormatTextdirectionLToR
import androidx.compose.material.icons.automirrored.outlined.FormatTextdirectionRToL
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FindReplace
import androidx.compose.material.icons.outlined.FontDownload
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.FormatAlignJustify
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatClear
import androidx.compose.material.icons.outlined.FormatColorText
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.FormatStrikethrough
import androidx.compose.material.icons.outlined.FormatUnderlined
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Toc
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewStream
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle as ComposeParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.core.docx.DocBlock
import com.example.core.docx.DocumentSegment
import com.example.core.docx.ListType
import com.example.core.docx.ParagraphAlignment
import com.example.core.docx.ParagraphStyle
import com.example.core.docx.TextRun
import com.example.core.docx.textRunsOnly
import com.example.core.font.FontManager
import com.example.core.font.ResolvedFont
import com.example.ui.components.parseHexColorSafe
import com.example.viewmodel.ActiveCellRef
import com.example.viewmodel.EditorUiState
import com.example.viewmodel.WarraqViewModel
import kotlin.math.roundToInt

@Composable
fun EditorScreen(
    uiState: EditorUiState,
    fonts: List<ResolvedFont>,
    fontManager: FontManager,
    viewModel: WarraqViewModel,
    onBack: () -> Unit,
    onImportFont: () -> Unit,
    onOpenFonts: () -> Unit,
    onPickImage: () -> Unit,
    onSaveDocxExport: (fileName: String, embedFonts: Boolean) -> Unit,
    onShareDocxExport: (fileName: String, embedFonts: Boolean) -> Unit,
    onSavePdfExport: (fileName: String, includePageNumbers: Boolean) -> Unit,
    onSharePdfExport: (fileName: String, includePageNumbers: Boolean) -> Unit,
) {
    BackHandler { onBack() }

    val doc = uiState.document ?: return
    val segments = uiState.segments
    val activeParagraph = remember(
        uiState.document,
        uiState.activeFlowKey,
        uiState.activeSelection,
        uiState.activeCell,
    ) {
        viewModel.getSelectedParagraph()
    }
    val activeFontName = activeParagraph?.dominantFont ?: doc.lastKnownDefaultFont
    val activeSizePt = activeParagraph?.dominantSizePt ?: 14f
    val activeRun = activeParagraph?.runs?.firstOrNull { it.embeddedImagePath == null && !it.isPageBreak }

    var showFormatSheet by remember { mutableStateOf(false) }
    var showFontSheet by remember { mutableStateOf(false) }
    var showColorSheet by remember { mutableStateOf(false) }
    var showPageSetupSheet by remember { mutableStateOf(false) }
    var showInsertSheet by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    var showOutlineSheet by remember { mutableStateOf(false) }
    var showWordCountDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var selectedImageBlockIndex by remember { mutableStateOf<Int?>(null) }
    var selectedBreakBlockIndex by remember { mutableStateOf<Int?>(null) }

    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .imePadding()
            .navigationBarsPadding(),
    ) {
        // ---- Google Docs–Style Top App Bar (adapts between Read & Edit modes) ----
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (uiState.isEditMode) {
                    // Done Checkmark exits Edit mode & saves document
                    IconButton(
                        onClick = {
                            viewModel.saveCurrentDocument(embedFonts = true)
                            viewModel.setEditMode(false)
                            selectedImageBlockIndex = null
                            selectedBreakBlockIndex = null
                        },
                        modifier = Modifier.testTag("editor_done_button"),
                    ) {
                        Icon(
                            Icons.Outlined.Check,
                            contentDescription = "إنهاء التحرير وحفظ",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }

                    IconButton(
                        onClick = viewModel::undo,
                        enabled = uiState.canUndo,
                        modifier = Modifier.testTag("editor_undo_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "تراجع")
                    }
                    IconButton(
                        onClick = viewModel::redo,
                        enabled = uiState.canRedo,
                        modifier = Modifier.testTag("editor_redo_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Redo, contentDescription = "إعادة")
                    }

                    Spacer(Modifier.weight(1f))

                    // Google Docs iconic "A" Format button
                    IconButton(
                        onClick = { showFormatSheet = true },
                        modifier = Modifier.testTag("editor_format_sheet_button"),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Outlined.FormatColorText,
                                contentDescription = "تنسيق النص والفقرة",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(22.dp),
                            )
                            Box(
                                modifier = Modifier
                                    .width(18.dp)
                                    .height(2.5.dp)
                                    .background(
                                        parseHexColorSafe(activeRun?.textColorHex, MaterialTheme.colorScheme.primary),
                                        RoundedCornerShape(1.dp),
                                    )
                            )
                        }
                    }

                    // Google Docs "+" Insert button
                    IconButton(
                        onClick = { showInsertSheet = true },
                        modifier = Modifier.testTag("editor_insert_button"),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = "إدراج")
                    }

                    // Quick Export button
                    IconButton(
                        onClick = { showExportSheet = true },
                        modifier = Modifier.testTag("editor_export_button"),
                    ) {
                        Icon(
                            Icons.Outlined.FileDownload,
                            contentDescription = "معاينة وتصدير",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                } else {
                    // Read Mode top bar
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("editor_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "رجوع")
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showRenameDialog = true }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .testTag("editor_title_button"),
                    ) {
                        Text(
                            text = doc.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (uiState.isSaving) "جاري الحفظ…"
                            else if (uiState.hasUnsavedChanges) "تعديلات غير محفوظة · ${doc.wordCount} كلمة"
                            else "${doc.wordCount} كلمة · ${doc.pageSetup.presetLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    IconButton(
                        onClick = viewModel::toggleFindReplace,
                        modifier = Modifier.testTag("editor_find_button"),
                    ) {
                        Icon(Icons.Outlined.Search, contentDescription = "بحث")
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .height(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showExportSheet = true }
                            .testTag("editor_export_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                Icons.Outlined.Share,
                                contentDescription = "تصدير ومشاركة",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                "تصدير",
                                color = MaterialTheme.colorScheme.onPrimary,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }

                Box {
                    IconButton(
                        onClick = { showMoreMenu = true },
                        modifier = Modifier.testTag("editor_more_button"),
                    ) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = "المزيد")
                    }
                    DropdownMenu(
                        expanded = showMoreMenu,
                        onDismissRequest = { showMoreMenu = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("مخطط المستند") },
                            leadingIcon = { Icon(Icons.Outlined.Toc, contentDescription = null) },
                            onClick = {
                                showMoreMenu = false
                                showOutlineSheet = true
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("عدد الكلمات والإحصاءات") },
                            leadingIcon = { Icon(Icons.Outlined.TextFields, contentDescription = null) },
                            onClick = {
                                showMoreMenu = false
                                showWordCountDialog = true
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("بحث واستبدال") },
                            leadingIcon = { Icon(Icons.Outlined.FindReplace, contentDescription = null) },
                            onClick = {
                                showMoreMenu = false
                                viewModel.toggleFindReplace()
                            },
                        )
                        DropdownMenuItem(
                            text = {
                                Text(if (uiState.pageViewMode) "عرض الهاتف المرن" else "تخطيط الطباعة (ورقة)")
                            },
                            leadingIcon = {
                                Icon(
                                    if (uiState.pageViewMode) Icons.Outlined.ViewStream else Icons.Outlined.Description,
                                    contentDescription = null,
                                )
                            },
                            onClick = {
                                showMoreMenu = false
                                viewModel.togglePageViewMode()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("إعداد الصفحة والهوامش") },
                            leadingIcon = { Icon(Icons.Outlined.Tune, contentDescription = null) },
                            onClick = {
                                showMoreMenu = false
                                showPageSetupSheet = true
                            },
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("تطبيق «$activeFontName» على المستند كله") },
                            leadingIcon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null) },
                            onClick = {
                                showMoreMenu = false
                                viewModel.applyFontToEntireDocument(activeFontName)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("استوديو الخطوط") },
                            leadingIcon = { Icon(Icons.Outlined.FontDownload, contentDescription = null) },
                            onClick = {
                                showMoreMenu = false
                                onOpenFonts()
                            },
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("إعادة تسمية المستند") },
                            leadingIcon = { Icon(Icons.Outlined.DriveFileRenameOutline, contentDescription = null) },
                            onClick = {
                                showMoreMenu = false
                                showRenameDialog = true
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("حفظ الآن") },
                            leadingIcon = { Icon(Icons.Outlined.Save, contentDescription = null) },
                            onClick = {
                                showMoreMenu = false
                                viewModel.saveCurrentDocument(embedFonts = true)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("معاينة وتصدير PDF / DOCX") },
                            leadingIcon = { Icon(Icons.Outlined.FileDownload, contentDescription = null) },
                            onClick = {
                                showMoreMenu = false
                                showExportSheet = true
                            },
                        )
                    }
                }
            }
        }

        // ---- Inline Find & Replace Strip with live match count ----
        AnimatedVisibility(visible = uiState.showFindReplace) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = uiState.findQuery,
                            onValueChange = viewModel::setFindQuery,
                            placeholder = { Text("بحث في المستند…") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            suffix = {
                                if (uiState.findQuery.isNotEmpty()) {
                                    Text(
                                        text = "${uiState.findMatchCount}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (uiState.findMatchCount > 0) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.error,
                                    )
                                }
                            },
                        )
                        IconButton(onClick = viewModel::toggleFindReplace) {
                            Icon(Icons.Outlined.Close, contentDescription = "إغلاق البحث")
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = uiState.replaceQuery,
                            onValueChange = viewModel::setReplaceQuery,
                            placeholder = { Text("استبدال بـ…") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = viewModel::replaceAllMatches,
                            enabled = uiState.findQuery.isNotEmpty() && uiState.findMatchCount > 0,
                            modifier = Modifier.height(48.dp),
                        ) { Text("استبدال الكل") }
                    }
                }
            }
        }

        // ---- Seamless Google Docs Paper Canvas ----
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(
                    if (uiState.pageViewMode) MaterialTheme.colorScheme.background
                    else Color.White
                ),
            contentAlignment = Alignment.TopCenter,
        ) {
            val horizontalOuterPad = if (uiState.pageViewMode) 12.dp else 0.dp
            val paperInnerHPad = if (uiState.pageViewMode) {
                (doc.pageSetup.marginLeftPt * 0.42f).coerceIn(18f, 34f).dp
            } else {
                18.dp
            }
            val paperInnerVPad = if (uiState.pageViewMode) 28.dp else 18.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(
                        start = horizontalOuterPad,
                        end = horizontalOuterPad,
                        top = if (uiState.pageViewMode) 14.dp else 0.dp,
                        bottom = if (uiState.isEditMode) 48.dp else 96.dp,
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    color = Color.White,
                    shape = if (uiState.pageViewMode) RoundedCornerShape(6.dp) else RoundedCornerShape(0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = if (uiState.pageViewMode) 720.dp else 860.dp)
                        .then(
                            if (uiState.pageViewMode) {
                                Modifier
                                    .shadow(4.dp, RoundedCornerShape(6.dp))
                                    .border(
                                        0.75.dp,
                                        Color(0xFFDFDAD0),
                                        RoundedCornerShape(6.dp),
                                    )
                            } else Modifier
                        ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = paperInnerHPad, vertical = paperInnerVPad),
                    ) {
                        // Continuous inline flow of text sections, images, tables, and page breaks
                        segments.forEach { seg ->
                            when (seg) {
                                is DocumentSegment.TextFlow -> {
                                    UnifiedTextFlowEditor(
                                        flow = seg,
                                        isEditMode = uiState.isEditMode,
                                        isActiveFlow = uiState.activeFlowKey == seg.key,
                                        externalSelection = if (uiState.activeFlowKey == seg.key) uiState.activeSelection else null,
                                        findQuery = uiState.findQuery,
                                        fonts = fonts,
                                        fontManager = fontManager,
                                        onFocus = { sel ->
                                            selectedImageBlockIndex = null
                                            selectedBreakBlockIndex = null
                                            viewModel.focusFlow(seg.key, sel)
                                        },
                                        onTextAndSelectionChange = { newText, newSel ->
                                            viewModel.updateFlowText(seg.key, newText, newSel)
                                        },
                                        onSelectionOnlyChange = { sel ->
                                            viewModel.focusFlow(seg.key, sel)
                                        },
                                    )
                                }

                                is DocumentSegment.InlineImage -> {
                                    val imgBytes = remember(seg.imageRun.embeddedImagePath, doc.addedMedia) {
                                        seg.imageRun.embeddedImagePath?.let { doc.getMediaBytes(it) }
                                    }
                                    if (imgBytes != null) {
                                        val isImgSelected = uiState.isEditMode && selectedImageBlockIndex == seg.blockIndex
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 8.dp),
                                            horizontalAlignment = when (seg.paragraph.alignment) {
                                                ParagraphAlignment.CENTER -> Alignment.CenterHorizontally
                                                ParagraphAlignment.LEFT -> Alignment.Start
                                                else -> Alignment.End
                                            },
                                        ) {
                                            if (isImgSelected) {
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                                    modifier = Modifier.padding(bottom = 4.dp),
                                                ) {
                                                    IconButton(
                                                        onClick = {
                                                            viewModel.deleteBlockByIndex(seg.blockIndex)
                                                            selectedImageBlockIndex = null
                                                        },
                                                    ) {
                                                        Icon(
                                                            Icons.Outlined.DeleteOutline,
                                                            contentDescription = "حذف الصورة",
                                                            tint = MaterialTheme.colorScheme.error,
                                                        )
                                                    }
                                                }
                                            }
                                            AsyncImage(
                                                model = imgBytes,
                                                contentDescription = "صورة مضمّنة في المستند",
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier
                                                    .fillMaxWidth(0.94f)
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .border(
                                                        width = if (isImgSelected) 2.dp else 0.dp,
                                                        color = if (isImgSelected) MaterialTheme.colorScheme.primary
                                                        else Color.Transparent,
                                                        shape = RoundedCornerShape(4.dp),
                                                    )
                                                    .clickable(enabled = uiState.isEditMode) {
                                                        selectedImageBlockIndex =
                                                            if (isImgSelected) null else seg.blockIndex
                                                    },
                                            )
                                        }
                                    }
                                }

                                is DocumentSegment.TableBlock -> {
                                    InteractiveTableBlockEditor(
                                        table = seg.table,
                                        isEditMode = uiState.isEditMode,
                                        isSelected = uiState.isEditMode && uiState.selectedTableId == seg.table.id,
                                        activeCell = uiState.activeCell,
                                        fonts = fonts,
                                        fontManager = fontManager,
                                        onSelectCell = { r, c ->
                                            selectedImageBlockIndex = null
                                            selectedBreakBlockIndex = null
                                            viewModel.selectTableCell(seg.table.id, r, c)
                                        },
                                        onCellTextChange = { r, c, txt ->
                                            viewModel.updateTableCellText(seg.table.id, r, c, txt)
                                        },
                                        onAddRow = { viewModel.addTableRow(seg.table.id) },
                                        onAddCol = { viewModel.addTableColumn(seg.table.id) },
                                        onDeleteTable = { viewModel.deleteBlockByIndex(seg.blockIndex) },
                                    )
                                }

                                is DocumentSegment.PageBreakBlock -> {
                                    val isBreakSel = uiState.isEditMode && selectedBreakBlockIndex == seg.blockIndex
                                    PageBreakBlockView(
                                        isSelected = isBreakSel,
                                        onSelect = {
                                            if (uiState.isEditMode) {
                                                selectedBreakBlockIndex =
                                                    if (isBreakSel) null else seg.blockIndex
                                            }
                                        },
                                        onDelete = {
                                            viewModel.deleteBlockByIndex(seg.blockIndex)
                                            selectedBreakBlockIndex = null
                                        },
                                    )
                                }
                            }
                        }

                        // Paper footer for Print Layout mode
                        if (uiState.pageViewMode) {
                            Spacer(Modifier.height(32.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = doc.pageSetup.presetLabel,
                                    fontSize = 10.sp,
                                    color = Color(0xFFA0A7AB),
                                )
                                Text(
                                    text = "${doc.wordCount} كلمة · ${doc.usedFonts.size} خط",
                                    fontSize = 10.sp,
                                    color = Color(0xFFA0A7AB),
                                )
                            }
                        }
                    }
                }
            }

            // Floating Pencil Edit FAB (Google Docs Read Mode)
            if (!uiState.isEditMode) {
                FloatingActionButton(
                    onClick = { viewModel.setEditMode(true) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 20.dp, bottom = 24.dp)
                        .testTag("editor_edit_fab"),
                ) {
                    Icon(Icons.Outlined.Edit, contentDescription = "تحرير المستند")
                }
            }
        }

        // ---- Google Docs Docked Quick Formatting Bar (visible in Edit Mode above keyboard) ----
        AnimatedVisibility(visible = uiState.isEditMode) {
            EditorFormattingToolbar(
                activeFontName = activeFontName,
                activeFontFamily = fontManager.getComposeFontFamily(activeFontName, fonts),
                activeSizePt = activeSizePt,
                isBold = activeRun?.isBold == true,
                isItalic = activeRun?.isItalic == true,
                isUnderline = activeRun?.isUnderline == true,
                isStrike = activeRun?.isStrikethrough == true,
                textColorHex = activeRun?.textColorHex ?: "1A2124",
                alignment = activeParagraph?.alignment ?: ParagraphAlignment.RIGHT,
                isRtl = activeParagraph?.isRtl ?: true,
                listType = activeParagraph?.listType ?: ListType.NONE,
                selectedCharCount = kotlin.math.abs(uiState.activeSelection.end - uiState.activeSelection.start),
                onOpenFontPicker = { showFontSheet = true },
                onDecreaseSize = { viewModel.adjustFontSize(-1f) },
                onIncreaseSize = { viewModel.adjustFontSize(+1f) },
                onToggleBold = viewModel::toggleBold,
                onToggleItalic = viewModel::toggleItalic,
                onToggleUnderline = viewModel::toggleUnderline,
                onToggleStrike = viewModel::toggleStrikethrough,
                onOpenColors = { showColorSheet = true },
                onCycleAlignment = {
                    val next = when (activeParagraph?.alignment) {
                        ParagraphAlignment.RIGHT -> ParagraphAlignment.CENTER
                        ParagraphAlignment.CENTER -> ParagraphAlignment.LEFT
                        ParagraphAlignment.LEFT -> ParagraphAlignment.JUSTIFY
                        else -> ParagraphAlignment.RIGHT
                    }
                    viewModel.setAlignment(next)
                },
                onToggleDirection = viewModel::toggleDirection,
                onToggleBullet = { viewModel.setListType(ListType.BULLET) },
                onToggleNumbered = { viewModel.setListType(ListType.NUMBERED) },
                onDecreaseIndent = { viewModel.adjustIndent(-14f) },
                onIncreaseIndent = { viewModel.adjustIndent(+14f) },
                onClearFormatting = viewModel::clearFormatting,
                onOpenFormatSheet = { showFormatSheet = true },
            )
        }
    }

    // ---- Modal Sheets & Dialogs ----
    if (showFormatSheet && activeParagraph != null) {
        GoogleDocsFormatSheet(
            paragraph = activeParagraph,
            activeRun = activeRun,
            activeFontName = activeFontName,
            activeSizePt = activeSizePt,
            fonts = fonts,
            fontManager = fontManager,
            onToggleBold = viewModel::toggleBold,
            onToggleItalic = viewModel::toggleItalic,
            onToggleUnderline = viewModel::toggleUnderline,
            onToggleStrike = viewModel::toggleStrikethrough,
            onToggleSubscript = viewModel::toggleSubscript,
            onToggleSuperscript = viewModel::toggleSuperscript,
            onSelectStyle = viewModel::setParagraphStyle,
            onOpenFontPicker = {
                showFormatSheet = false
                showFontSheet = true
            },
            onSetFontSize = viewModel::setFontSize,
            onAdjustFontSize = viewModel::adjustFontSize,
            onSelectTextColor = viewModel::setTextColor,
            onSelectHighlight = viewModel::setHighlightColor,
            onOpenFullColorPicker = {
                showFormatSheet = false
                showColorSheet = true
            },
            onClearFormatting = viewModel::clearFormatting,
            onSelectAlignment = viewModel::setAlignment,
            onToggleDirection = viewModel::toggleDirection,
            onToggleBullet = { viewModel.setListType(ListType.BULLET) },
            onToggleNumbered = { viewModel.setListType(ListType.NUMBERED) },
            onAdjustIndent = viewModel::adjustIndent,
            onLineSpacingChange = viewModel::setLineSpacing,
            onSpaceBeforeChange = viewModel::setSpaceBefore,
            onSpaceAfterChange = viewModel::setSpaceAfter,
            onToggleShading = viewModel::toggleParagraphShading,
            onToggleBottomBorder = viewModel::toggleParagraphBottomBorder,
            onDismiss = { showFormatSheet = false },
        )
    }

    if (showFontSheet) {
        FontPickerSheet(
            fonts = fonts,
            fontManager = fontManager,
            selectedFontName = activeFontName,
            onSelectFont = viewModel::setFontFamily,
            onApplyToEntireDoc = viewModel::applyFontToEntireDocument,
            onImportNewFont = {
                showFontSheet = false
                onImportFont()
            },
            onDismiss = { showFontSheet = false },
        )
    }

    if (showColorSheet) {
        ColorPickerSheet(
            currentTextColorHex = activeRun?.textColorHex ?: "1A2124",
            currentHighlightHex = activeRun?.highlightColorHex,
            onSelectTextColor = viewModel::setTextColor,
            onSelectHighlight = viewModel::setHighlightColor,
            onDismiss = { showColorSheet = false },
        )
    }

    if (showPageSetupSheet) {
        PageSetupSheet(
            pageSetup = doc.pageSetup,
            onUpdatePageSetup = viewModel::updatePageSetup,
            onDismiss = { showPageSetupSheet = false },
        )
    }

    if (showInsertSheet) {
        InsertBlockSheet(
            onInsertImage = onPickImage,
            onInsertTable = { viewModel.insertTable(3, 3) },
            onInsertHorizontalRule = { viewModel.insertHorizontalRule() },
            onInsertPageBreak = viewModel::insertPageBreak,
            onSetHeading = {
                viewModel.setEditMode(true)
                viewModel.setParagraphStyle(ParagraphStyle.HEADING_2)
            },
            onSetQuote = {
                viewModel.setEditMode(true)
                viewModel.setParagraphStyle(ParagraphStyle.QUOTE)
            },
            onToggleBullet = {
                viewModel.setEditMode(true)
                viewModel.setListType(ListType.BULLET)
            },
            onToggleNumbered = {
                viewModel.setEditMode(true)
                viewModel.setListType(ListType.NUMBERED)
            },
            onDismiss = { showInsertSheet = false },
        )
    }

    if (showOutlineSheet) {
        DocumentOutlineSheet(
            entries = uiState.outlineEntries,
            onJumpToEntry = viewModel::jumpToOutlineEntry,
            onDismiss = { showOutlineSheet = false },
        )
    }

    if (showWordCountDialog) {
        WordCountDialog(
            doc = doc,
            onDismiss = { showWordCountDialog = false },
        )
    }

    if (showExportSheet) {
        ExportAndPreviewSheet(
            documentTitle = doc.title,
            usedFonts = doc.usedFonts,
            pdfPreviewBytes = uiState.pdfPreviewBytes,
            isExporting = uiState.isExporting,
            onRequestPdfPreview = viewModel::generatePdfPreview,
            onSaveDocx = { name, embed ->
                showExportSheet = false
                onSaveDocxExport(name, embed)
            },
            onShareDocx = { name, embed ->
                showExportSheet = false
                onShareDocxExport(name, embed)
            },
            onSavePdf = { name, nums ->
                showExportSheet = false
                onSavePdfExport(name, nums)
            },
            onSharePdf = { name, nums ->
                showExportSheet = false
                onSharePdfExport(name, nums)
            },
            onDismiss = { showExportSheet = false },
        )
    }

    if (showRenameDialog) {
        var newName by remember(doc.title) { mutableStateOf(doc.title) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("إعادة تسمية المستند") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    singleLine = true,
                    label = { Text("عنوان المستند") },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.renameDocument(newName)
                        showRenameDialog = false
                    }
                ) { Text("حفظ") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("إلغاء") }
            },
        )
    }
}

/**
 * Single seamless Google Docs–style BasicTextField spanning all consecutive paragraphs.
 * Uses OffsetMapping.Identity for rock-solid Arabic Gboard IME, cursor movement, and cross-paragraph selection.
 * Renders list markers (• / 1.), quote accent bars, callout shading, and horizontal rules cleanly via onTextLayout.
 */
@Composable
private fun UnifiedTextFlowEditor(
    flow: DocumentSegment.TextFlow,
    isEditMode: Boolean,
    isActiveFlow: Boolean,
    externalSelection: TextRange?,
    findQuery: String,
    fonts: List<ResolvedFont>,
    fontManager: FontManager,
    onFocus: (TextRange) -> Unit,
    onTextAndSelectionChange: (String, TextRange) -> Unit,
    onSelectionOnlyChange: (TextRange) -> Unit,
) {
    val combinedText = flow.combinedText
    var tfv by remember(flow.key) {
        mutableStateOf(
            TextFieldValue(
                text = combinedText,
                selection = externalSelection?.let {
                    TextRange(
                        it.start.coerceIn(0, combinedText.length),
                        it.end.coerceIn(0, combinedText.length),
                    )
                } ?: TextRange.Zero,
            )
        )
    }

    // Keep local TextFieldValue synced when undo/redo/find-replace/formatting mutates the document
    LaunchedEffect(combinedText) {
        if (tfv.text != combinedText) {
            val safeStart = tfv.selection.start.coerceIn(0, combinedText.length)
            val safeEnd = tfv.selection.end.coerceIn(0, combinedText.length)
            tfv = tfv.copy(text = combinedText, selection = TextRange(safeStart, safeEnd))
        }
    }

    // Sync selection when jumping from Document Outline
    LaunchedEffect(isActiveFlow, externalSelection) {
        if (isActiveFlow && externalSelection != null && tfv.selection != externalSelection) {
            val clamped = TextRange(
                externalSelection.start.coerceIn(0, tfv.text.length),
                externalSelection.end.coerceIn(0, tfv.text.length),
            )
            if (tfv.selection != clamped) {
                tfv = tfv.copy(selection = clamped)
            }
        }
    }

    var textLayout by remember(flow.key) { mutableStateOf<TextLayoutResult?>(null) }

    val visualTransformation = remember(flow.paragraphs, findQuery, fonts) {
        UnifiedFlowVisualTransformation(
            paragraphs = flow.paragraphs,
            findQuery = findQuery,
            fontManager = fontManager,
            fonts = fonts,
        )
    }

    val firstParagraph = flow.paragraphs.firstOrNull()
    val layoutDir = if (firstParagraph?.isRtl != false) LayoutDirection.Rtl else LayoutDirection.Ltr
    val baseFontFamily = fontManager.getComposeFontFamily(firstParagraph?.dominantFont ?: "Cairo", fonts)
    val density = LocalDensity.current

    // Precompute list marker labels ("•" or "1.", "2.") for each paragraph in this flow
    val listMarkers = remember(flow.paragraphs) {
        var counter = 0
        flow.paragraphs.map { p ->
            when (p.listType) {
                ListType.NUMBERED -> {
                    counter++
                    "$counter."
                }
                ListType.BULLET -> {
                    counter = 0
                    "•"
                }
                ListType.NONE -> {
                    counter = 0
                    null
                }
            }
        }
    }

    val accentColor = MaterialTheme.colorScheme.primary
    val ruleColor = Color(0xFFC8C2B4)

    CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Draw paragraph background shading, quote accent bars, and bottom borders / horizontal rules
            val layout = textLayout
            val fieldModifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    if (layout == null) return@drawBehind
                    val docLen = layout.layoutInput.text.length
                    flow.paragraphs.forEachIndexed { pIdx, p ->
                        val range = flow.paragraphRanges.getOrNull(pIdx) ?: return@forEachIndexed
                        val hasDecoration = p.shadingHex != null || p.hasStartAccentBorder || p.hasBottomBorder
                        if (!hasDecoration) return@forEachIndexed

                        val safeStart = range.first.coerceIn(0, docLen)
                        val safeEnd = (if (range.isEmpty()) range.first else range.last).coerceIn(0, docLen)
                        val startLine = layout.getLineForOffset(safeStart)
                        val endLine = layout.getLineForOffset(safeEnd)
                        val topY = layout.getLineTop(startLine)
                        val bottomY = layout.getLineBottom(endLine)

                        p.shadingHex?.let { hex ->
                            val shade = parseHexColorSafe(hex, Color.Transparent)
                            if (shade != Color.Transparent) {
                                drawRect(
                                    color = shade,
                                    topLeft = Offset(-6f, topY - 2f),
                                    size = Size(size.width + 12f, (bottomY - topY) + 4f),
                                )
                            }
                        }
                        if (p.hasStartAccentBorder) {
                            val barW = with(density) { 3.dp.toPx() }
                            val barX = if (p.isRtl) size.width - barW else 0f
                            drawRect(
                                color = accentColor,
                                topLeft = Offset(barX, topY + 2f),
                                size = Size(barW, (bottomY - topY - 4f).coerceAtLeast(10f)),
                            )
                        }
                        if (p.hasBottomBorder) {
                            val isRuleOnly = p.textRunsOnly().all { it.text.isEmpty() }
                            val lineY = if (isRuleOnly) (topY + bottomY) / 2f else bottomY + 3f
                            val strokeW = with(density) { if (isRuleOnly) 1.25.dp.toPx() else 1.dp.toPx() }
                            drawLine(
                                color = ruleColor,
                                start = Offset(0f, lineY),
                                end = Offset(size.width, lineY),
                                strokeWidth = strokeW,
                            )
                        }
                    }
                }
                .onFocusChanged { if (it.isFocused) onFocus(tfv.selection) }

            BasicTextField(
                value = tfv,
                onValueChange = { updated ->
                    if (!isEditMode) {
                        // In Read Mode allow selection/copy without mutating text
                        tfv = tfv.copy(selection = updated.selection)
                        onSelectionOnlyChange(updated.selection)
                        return@BasicTextField
                    }
                    val textChanged = updated.text != tfv.text
                    tfv = updated
                    if (textChanged) {
                        onTextAndSelectionChange(updated.text, updated.selection)
                    } else {
                        onSelectionOnlyChange(updated.selection)
                    }
                },
                readOnly = !isEditMode,
                textStyle = TextStyle(
                    fontFamily = baseFontFamily,
                    fontSize = (firstParagraph?.dominantSizePt ?: 14f).sp,
                    lineHeight = ((firstParagraph?.dominantSizePt ?: 14f) * (firstParagraph?.lineSpacingMultiplier ?: 1.35f)).sp,
                    textAlign = when (firstParagraph?.alignment) {
                        ParagraphAlignment.CENTER -> TextAlign.Center
                        ParagraphAlignment.LEFT -> TextAlign.Left
                        ParagraphAlignment.JUSTIFY -> TextAlign.Justify
                        else -> TextAlign.Right
                    },
                    textDirection = if (firstParagraph?.isRtl != false) TextDirection.Rtl else TextDirection.Ltr,
                    color = Color(0xFF1A2124),
                ),
                visualTransformation = visualTransformation,
                cursorBrush = SolidColor(accentColor),
                onTextLayout = { textLayout = it },
                modifier = fieldModifier.testTag("editor_unified_text_field"),
                decorationBox = { inner ->
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (tfv.text.isEmpty() && flow.paragraphs.size == 1) {
                            Text(
                                text = "ابدأ الكتابة هنا…",
                                style = TextStyle(
                                    fontFamily = baseFontFamily,
                                    fontSize = 15.sp,
                                    color = Color(0xFFA0A7AB),
                                    textAlign = if (firstParagraph?.isRtl != false) TextAlign.Right else TextAlign.Left,
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        inner()
                    }
                },
            )

            // Crisp bullet/number marker overlay aligned accurately to each list paragraph's first line
            if (layout != null) {
                val docLen = layout.layoutInput.text.length
                flow.paragraphs.forEachIndexed { pIdx, p ->
                    val marker = listMarkers.getOrNull(pIdx) ?: return@forEachIndexed
                    val range = flow.paragraphRanges.getOrNull(pIdx) ?: return@forEachIndexed
                    val safeOffset = range.first.coerceIn(0, docLen)
                    val lineIdx = layout.getLineForOffset(safeOffset)
                    val lineTopPx = layout.getLineTop(lineIdx)
                    val indentOffsetPx = with(density) { (p.indentStartPt.coerceIn(0f, 96f) * 0.65f).dp.roundToPx() }
                    val markerFont = fontManager.getComposeFontFamily(p.dominantFont, fonts)

                    Text(
                        text = marker,
                        style = TextStyle(
                            fontFamily = markerFont,
                            fontSize = p.dominantSizePt.sp,
                            fontWeight = FontWeight.Bold,
                            color = accentColor,
                        ),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset { IntOffset(x = indentOffsetPx, y = lineTopPx.roundToInt()) },
                    )
                }
            }
        }
    }
}

private class UnifiedFlowVisualTransformation(
    private val paragraphs: List<DocBlock.Paragraph>,
    private val findQuery: String,
    private val fontManager: FontManager,
    private val fonts: List<ResolvedFont>,
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        if (raw.isEmpty() || paragraphs.isEmpty()) {
            return TransformedText(text, OffsetMapping.Identity)
        }

        val styled = buildAnnotatedString {
            append(raw)
            var cursor = 0
            paragraphs.forEachIndexed { pIdx, p ->
                val tRuns = p.textRunsOnly()
                val pTextLen = tRuns.sumOf { it.text.length }
                val pStart = cursor.coerceAtMost(raw.length)
                val pEnd = if (pIdx < paragraphs.lastIndex) {
                    (cursor + pTextLen + 1).coerceAtMost(raw.length) // include joining '\n'
                } else {
                    (cursor + pTextLen).coerceAtMost(raw.length)
                }

                // Paragraph-level style (alignment, direction, line height, indent)
                if (pEnd > pStart) {
                    val baseIndentSp = (p.indentStartPt.coerceIn(0f, 96f) * 0.65f).sp
                    val listGutterSp = if (p.listType != ListType.NONE) 22.sp else 0.sp
                    val accentPadSp = if (p.hasStartAccentBorder) 10.sp else 0.sp
                    val totalIndent = (baseIndentSp.value + listGutterSp.value + accentPadSp.value).sp

                    addStyle(
                        ComposeParagraphStyle(
                            textAlign = when (p.alignment) {
                                ParagraphAlignment.CENTER -> TextAlign.Center
                                ParagraphAlignment.LEFT -> TextAlign.Left
                                ParagraphAlignment.JUSTIFY -> TextAlign.Justify
                                ParagraphAlignment.RIGHT -> TextAlign.Right
                            },
                            textDirection = if (p.isRtl) TextDirection.Rtl else TextDirection.Ltr,
                            lineHeight = (p.dominantSizePt * p.lineSpacingMultiplier).sp,
                            textIndent = if (totalIndent.value > 0f) {
                                TextIndent(firstLine = totalIndent, restLine = totalIndent)
                            } else {
                                TextIndent.None
                            },
                        ),
                        pStart,
                        pEnd,
                    )
                }

                // Character/run-level styles (custom font family, size, bold/italic/underline/strike/sub/sup, colors)
                var runCursor = cursor
                tRuns.forEach { run ->
                    val len = run.text.length
                    if (len <= 0 || runCursor >= raw.length) return@forEach
                    val rStart = runCursor
                    val rEnd = (runCursor + len).coerceAtMost(raw.length)
                    runCursor = rEnd

                    val dec = when {
                        run.isUnderline && run.isStrikethrough ->
                            TextDecoration.combine(listOf(TextDecoration.Underline, TextDecoration.LineThrough))
                        run.isUnderline -> TextDecoration.Underline
                        run.isStrikethrough -> TextDecoration.LineThrough
                        else -> TextDecoration.None
                    }
                    val baseline = when {
                        run.isSuperscript -> BaselineShift.Superscript
                        run.isSubscript -> BaselineShift.Subscript
                        else -> BaselineShift.None
                    }
                    val effectiveSize = if (run.isSuperscript || run.isSubscript) {
                        (run.fontSizePt * 0.72f).coerceAtLeast(8f)
                    } else {
                        run.fontSizePt
                    }

                    addStyle(
                        SpanStyle(
                            fontFamily = fontManager.getComposeFontFamily(run.fontFamily, fonts),
                            fontSize = effectiveSize.sp,
                            fontWeight = if (run.isBold) FontWeight.Bold else FontWeight.Normal,
                            fontStyle = if (run.isItalic) FontStyle.Italic else FontStyle.Normal,
                            textDecoration = dec,
                            baselineShift = baseline,
                            color = parseHexColorSafe(run.textColorHex, Color(0xFF1A2124)),
                            background = run.highlightColorHex?.let {
                                parseHexColorSafe(it, Color.Transparent)
                            } ?: Color.Unspecified,
                        ),
                        rStart,
                        rEnd,
                    )
                }

                cursor += pTextLen + if (pIdx < paragraphs.lastIndex) 1 else 0
            }

            // Live search highlight overlay
            if (findQuery.isNotEmpty()) {
                var searchIdx = 0
                while (true) {
                    val found = raw.indexOf(findQuery, searchIdx, ignoreCase = false)
                    if (found < 0) break
                    addStyle(
                        SpanStyle(
                            background = Color(0xFFFFD54F),
                            color = Color(0xFF1A2124),
                        ),
                        found,
                        (found + findQuery.length).coerceAtMost(raw.length),
                    )
                    searchIdx = found + findQuery.length
                }
            }
        }
        return TransformedText(styled, OffsetMapping.Identity)
    }
}

@Composable
private fun InteractiveTableBlockEditor(
    table: DocBlock.Table,
    isEditMode: Boolean,
    isSelected: Boolean,
    activeCell: ActiveCellRef?,
    fonts: List<ResolvedFont>,
    fontManager: FontManager,
    onSelectCell: (Int, Int) -> Unit,
    onCellTextChange: (Int, Int, String) -> Unit,
    onAddRow: () -> Unit,
    onAddCol: () -> Unit,
    onDeleteTable: () -> Unit,
) {
    val borderColor = parseHexColorSafe(table.borderColorHex, Color(0xFFC8C2B4))
    val dir = if (table.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        AnimatedVisibility(visible = isSelected) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = onAddRow) {
                            Icon(Icons.Outlined.AddBox, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("+ صف", fontSize = 12.sp)
                        }
                        TextButton(onClick = onAddCol) {
                            Icon(Icons.Outlined.AddBox, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("+ عمود", fontSize = 12.sp)
                        }
                        IconButton(onClick = onDeleteTable) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = "حذف الجدول",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }

        CompositionLocalProvider(LocalLayoutDirection provides dir) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, borderColor),
            ) {
                table.rows.forEachIndexed { rIdx, row ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        row.cells.forEachIndexed { cIdx, cell ->
                            val isCellActive = isEditMode &&
                                activeCell?.tableId == table.id &&
                                activeCell.rowIndex == rIdx &&
                                activeCell.colIndex == cIdx
                            val firstP = cell.paragraphs.firstOrNull()
                            val firstRun = firstP?.runs?.firstOrNull()
                            val bg = cell.shadingHex?.let { parseHexColorSafe(it, Color.White) }
                                ?: if (row.isHeader) Color(0xFFEAE5DB) else Color.White
                            val cellTextColor = parseHexColorSafe(firstRun?.textColorHex, Color(0xFF1A2124))
                            val cellFont = fontManager.getComposeFontFamily(firstRun?.fontFamily, fonts)

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(bg)
                                    .border(
                                        width = if (isCellActive) 1.5.dp else 0.5.dp,
                                        color = if (isCellActive) MaterialTheme.colorScheme.secondary else borderColor,
                                    )
                                    .padding(horizontal = 6.dp, vertical = 7.dp),
                            ) {
                                BasicTextField(
                                    value = cell.plainText,
                                    onValueChange = { if (isEditMode) onCellTextChange(rIdx, cIdx, it) },
                                    readOnly = !isEditMode,
                                    textStyle = TextStyle(
                                        fontFamily = cellFont,
                                        fontSize = (firstRun?.fontSizePt ?: 12f).sp,
                                        fontWeight = if (firstRun?.isBold == true || row.isHeader) FontWeight.Bold else FontWeight.Normal,
                                        color = cellTextColor,
                                        textAlign = when (firstP?.alignment) {
                                            ParagraphAlignment.RIGHT -> TextAlign.Right
                                            ParagraphAlignment.LEFT -> TextAlign.Left
                                            else -> TextAlign.Center
                                        },
                                    ),
                                    cursorBrush = SolidColor(cellTextColor),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onFocusChanged { if (it.isFocused && isEditMode) onSelectCell(rIdx, cIdx) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PageBreakBlockView(
    isSelected: Boolean,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp)
            .clickable(onClick = onSelect),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        HorizontalDivider(modifier = Modifier.weight(1f), color = Color(0xFFB7B1A3))
        Surface(
            color = if (isSelected) Color(0xFFD0E8EF) else Color(0xFFF0ECE3),
            shape = RoundedCornerShape(10.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text("فاصل صفحة", fontSize = 11.sp, color = Color(0xFF4F5C62))
                if (isSelected) {
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Outlined.Close,
                            contentDescription = "حذف فاصل الصفحة",
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
        HorizontalDivider(modifier = Modifier.weight(1f), color = Color(0xFFB7B1A3))
    }
}

@Composable
private fun EditorFormattingToolbar(
    activeFontName: String,
    activeFontFamily: FontFamily,
    activeSizePt: Float,
    isBold: Boolean,
    isItalic: Boolean,
    isUnderline: Boolean,
    isStrike: Boolean,
    textColorHex: String,
    alignment: ParagraphAlignment,
    isRtl: Boolean,
    listType: ListType,
    selectedCharCount: Int,
    onOpenFontPicker: () -> Unit,
    onDecreaseSize: () -> Unit,
    onIncreaseSize: () -> Unit,
    onToggleBold: () -> Unit,
    onToggleItalic: () -> Unit,
    onToggleUnderline: () -> Unit,
    onToggleStrike: () -> Unit,
    onOpenColors: () -> Unit,
    onCycleAlignment: () -> Unit,
    onToggleDirection: () -> Unit,
    onToggleBullet: () -> Unit,
    onToggleNumbered: () -> Unit,
    onDecreaseIndent: () -> Unit,
    onIncreaseIndent: () -> Unit,
    onClearFormatting: () -> Unit,
    onOpenFormatSheet: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            if (selectedCharCount > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "تم تحديد $selectedCharCount حرف — التنسيق يُطبَّق على النص المحدد فقط",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                ToolbarToggleIcon(isBold, onToggleBold, Icons.Outlined.FormatBold, "غامق", "toolbar_bold")
                ToolbarToggleIcon(isItalic, onToggleItalic, Icons.Outlined.FormatItalic, "مائل", "toolbar_italic")
                ToolbarToggleIcon(isUnderline, onToggleUnderline, Icons.Outlined.FormatUnderlined, "تسطير", "toolbar_underline")
                ToolbarToggleIcon(isStrike, onToggleStrike, Icons.Outlined.FormatStrikethrough, "يتوسطه خط", "toolbar_strike")

                IconButton(
                    onClick = onOpenColors,
                    modifier = Modifier.testTag("toolbar_color_button"),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Outlined.FormatColorText, contentDescription = "اللون والتظليل", modifier = Modifier.size(20.dp))
                        Box(
                            modifier = Modifier
                                .width(18.dp)
                                .height(3.dp)
                                .background(parseHexColorSafe(textColorHex, Color.Black), RoundedCornerShape(1.dp))
                        )
                    }
                }

                VerticalDivider(modifier = Modifier.height(26.dp).padding(horizontal = 2.dp))

                // Font Selector Pill showing live font preview
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .height(48.dp)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenFontPicker)
                        .testTag("toolbar_font_picker_button"),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = activeFontName.take(14),
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = activeFontFamily),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                IconButton(onClick = onDecreaseSize, modifier = Modifier.testTag("toolbar_font_minus")) {
                    Text("−", style = MaterialTheme.typography.titleLarge)
                }
                Text(
                    text = "${activeSizePt.roundToInt()}",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 2.dp),
                )
                IconButton(onClick = onIncreaseSize, modifier = Modifier.testTag("toolbar_font_plus")) {
                    Text("+", style = MaterialTheme.typography.titleLarge)
                }

                VerticalDivider(modifier = Modifier.height(26.dp).padding(horizontal = 2.dp))

                IconButton(onClick = onCycleAlignment, modifier = Modifier.testTag("toolbar_align_button")) {
                    val alignIcon = when (alignment) {
                        ParagraphAlignment.CENTER -> Icons.Outlined.FormatAlignCenter
                        ParagraphAlignment.LEFT -> Icons.AutoMirrored.Outlined.FormatAlignLeft
                        ParagraphAlignment.JUSTIFY -> Icons.Outlined.FormatAlignJustify
                        else -> Icons.AutoMirrored.Outlined.FormatAlignRight
                    }
                    Icon(alignIcon, contentDescription = "محاذاة: ${alignment.labelAr}")
                }
                IconButton(onClick = onToggleDirection, modifier = Modifier.testTag("toolbar_dir_button")) {
                    Icon(
                        if (isRtl) Icons.AutoMirrored.Outlined.FormatTextdirectionRToL
                        else Icons.AutoMirrored.Outlined.FormatTextdirectionLToR,
                        contentDescription = if (isRtl) "من اليمين لليسار" else "من اليسار لليمين",
                    )
                }

                ToolbarToggleIcon(listType == ListType.BULLET, onToggleBullet, Icons.AutoMirrored.Outlined.FormatListBulleted, "قائمة نقطية", "toolbar_bullet")
                ToolbarToggleIcon(listType == ListType.NUMBERED, onToggleNumbered, Icons.Outlined.FormatListNumbered, "قائمة مرقمة", "toolbar_numbered")

                IconButton(onClick = onDecreaseIndent, modifier = Modifier.testTag("toolbar_indent_decrease")) {
                    Icon(Icons.AutoMirrored.Outlined.FormatIndentDecrease, contentDescription = "تقليل الإزاحة")
                }
                IconButton(onClick = onIncreaseIndent, modifier = Modifier.testTag("toolbar_indent_increase")) {
                    Icon(Icons.AutoMirrored.Outlined.FormatIndentIncrease, contentDescription = "زيادة الإزاحة")
                }

                IconButton(onClick = onClearFormatting, modifier = Modifier.testTag("toolbar_clear_format")) {
                    Icon(Icons.Outlined.FormatClear, contentDescription = "مسح التنسيق")
                }

                IconButton(onClick = onOpenFormatSheet, modifier = Modifier.testTag("toolbar_more_format")) {
                    Icon(Icons.Outlined.Tune, contentDescription = "خيارات تنسيق إضافية")
                }
            }
        }
    }
}

@Composable
private fun ToolbarToggleIcon(
    active: Boolean,
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String,
    tag: String,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .testTag(tag)
            .clip(CircleShape)
            .background(
                if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
            ),
    ) {
        Icon(
            icon,
            contentDescription = contentDescription,
            tint = if (active) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
