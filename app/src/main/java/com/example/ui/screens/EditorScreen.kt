package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Comment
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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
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
import androidx.compose.material.icons.outlined.FormatPaint
import androidx.compose.material.icons.outlined.FormatStrikethrough
import androidx.compose.material.icons.outlined.FormatUnderlined
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Toc
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.outlined.ViewStream
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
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
import coil.request.ImageRequest
import com.example.core.docx.DocBlock
import com.example.core.docx.DocumentSegment
import com.example.core.docx.DocxDocumentModel
import com.example.core.docx.ListType
import com.example.core.docx.PaginatedPage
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

    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val doc = uiState.document ?: return
    val activeParagraph = remember(
        uiState.document,
        uiState.activeFlowKey,
        uiState.activeSelection,
        uiState.activeCell,
    ) { viewModel.getSelectedParagraph() }
    val activeFontName = activeParagraph?.dominantFont ?: doc.lastKnownDefaultFont
    val activeSizePt = activeParagraph?.dominantSizePt ?: 14f
    val activeRun = activeParagraph?.runs?.firstOrNull { it.embeddedImagePath == null && !it.isPageBreak }
    val openCommentsCount = remember(doc.comments) { doc.comments.count { !it.isResolved } }
    val paperTintColor = remember(doc.pageSetup.pageColorHex) {
        parseHexColorSafe(doc.pageSetup.pageColorHex, Color.White)
    }

    var showFormatSheet by remember { mutableStateOf(false) }
    var showFontSheet by remember { mutableStateOf(false) }
    var showColorSheet by remember { mutableStateOf(false) }
    var showPageSetupSheet by remember { mutableStateOf(false) }
    var showInsertSheet by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    var showOutlineSheet by remember { mutableStateOf(false) }
    var showWordCountDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showLinkDialog by remember { mutableStateOf(false) }
    var showTableSizeDialog by remember { mutableStateOf(false) }
    var showHeaderFooterDialog by remember { mutableStateOf(false) }
    var showCommentsSheet by remember { mutableStateOf(false) }
    var showSymbolsSheet by remember { mutableStateOf(false) }
    var showJumpPageDialog by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var selectedImageBlockIndex by remember { mutableStateOf<Int?>(null) }
    var selectedBreakBlockIndex by remember { mutableStateOf<Int?>(null) }

    val listState = rememberLazyListState()
    val currentVisiblePage by remember {
        derivedStateOf { (listState.firstVisibleItemIndex + 1).coerceIn(1, uiState.totalPages) }
    }

    // Handle programmatic scroll requests (Find Next/Prev, Outline Jump, Jump to Page)
    LaunchedEffect(uiState.pendingScrollItemIndex) {
        val target = uiState.pendingScrollItemIndex ?: return@LaunchedEffect
        runCatching {
            val maxIdx = if (uiState.pageViewMode) (uiState.pages.size - 1) else (uiState.segments.size - 1)
            if (maxIdx >= 0) {
                listState.animateScrollToItem(target.coerceIn(0, maxIdx))
            }
        }
        viewModel.consumeScrollRequest()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .imePadding()
            .navigationBarsPadding(),
    ) {
        // ---- Google Docs–Style Top App Bar ----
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
                    IconButton(
                        onClick = {
                            focusManager.clearFocus(force = true)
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
                    ) { Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "تراجع") }

                    IconButton(
                        onClick = viewModel::redo,
                        enabled = uiState.canRedo,
                        modifier = Modifier.testTag("editor_redo_button"),
                    ) { Icon(Icons.AutoMirrored.Outlined.Redo, contentDescription = "إعادة") }

                    Spacer(Modifier.weight(1f))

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

                    IconButton(
                        onClick = {
                            focusManager.clearFocus(force = true)
                            showInsertSheet = true
                        },
                        modifier = Modifier.testTag("editor_insert_button"),
                    ) { Icon(Icons.Outlined.Add, contentDescription = "إدراج") }

                    IconButton(
                        onClick = { showCommentsSheet = true },
                        modifier = Modifier.testTag("editor_comments_button"),
                    ) {
                        BadgedBox(
                            badge = {
                                if (openCommentsCount > 0) {
                                    Badge { Text("$openCommentsCount") }
                                }
                            }
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Comment, contentDescription = "التعليقات")
                        }
                    }
                } else {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("editor_back_button"),
                    ) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "رجوع") }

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
                            else if (uiState.hasUnsavedChanges) "غير محفوظ · ${uiState.wordCount} كلمة"
                            else "ص ${currentVisiblePage}/${uiState.totalPages} · ${uiState.wordCount} كلمة",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    IconButton(
                        onClick = viewModel::toggleFindReplace,
                        modifier = Modifier.testTag("editor_find_button"),
                    ) { Icon(Icons.Outlined.Search, contentDescription = "بحث") }

                    IconButton(
                        onClick = { showCommentsSheet = true },
                        modifier = Modifier.testTag("editor_comments_button"),
                    ) {
                        BadgedBox(
                            badge = {
                                if (openCommentsCount > 0) {
                                    Badge { Text("$openCommentsCount") }
                                }
                            }
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Comment, contentDescription = "التعليقات")
                        }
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
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                Icons.Outlined.Share,
                                contentDescription = "تصدير ومشاركة",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text("تصدير", color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                Box {
                    IconButton(
                        onClick = { showMoreMenu = true },
                        modifier = Modifier.testTag("editor_more_button"),
                    ) { Icon(Icons.Outlined.MoreVert, contentDescription = "المزيد") }
                    DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                        DropdownMenuItem(
                            text = { Text(if (uiState.pageViewMode) "إيقاف تخطيط الطباعة" else "تفعيل تخطيط الطباعة (صفحات)") },
                            leadingIcon = {
                                Icon(
                                    if (uiState.pageViewMode) Icons.Outlined.ViewStream else Icons.Outlined.Description,
                                    contentDescription = null,
                                )
                            },
                            onClick = { showMoreMenu = false; viewModel.togglePageViewMode() },
                        )
                        DropdownMenuItem(
                            text = { Text("الانتقال إلى صفحة… (${uiState.totalPages})") },
                            leadingIcon = { Icon(Icons.Outlined.Description, contentDescription = null) },
                            onClick = { showMoreMenu = false; showJumpPageDialog = true },
                        )
                        DropdownMenuItem(
                            text = { Text("مخطط المستند") },
                            leadingIcon = { Icon(Icons.Outlined.Toc, contentDescription = null) },
                            onClick = { showMoreMenu = false; showOutlineSheet = true },
                        )
                        DropdownMenuItem(
                            text = { Text("بحث واستبدال") },
                            leadingIcon = { Icon(Icons.Outlined.FindReplace, contentDescription = null) },
                            onClick = { showMoreMenu = false; viewModel.toggleFindReplace() },
                        )
                        DropdownMenuItem(
                            text = { Text("عدد الكلمات والإحصاءات") },
                            leadingIcon = { Icon(Icons.Outlined.TextFields, contentDescription = null) },
                            onClick = { showMoreMenu = false; showWordCountDialog = true },
                        )
                        DropdownMenuItem(
                            text = { Text("رأس وتذييل الصفحة") },
                            leadingIcon = { Icon(Icons.Outlined.ViewAgenda, contentDescription = null) },
                            onClick = { showMoreMenu = false; showHeaderFooterDialog = true },
                        )
                        DropdownMenuItem(
                            text = { Text("إعداد الصفحة ولون الورقة") },
                            leadingIcon = { Icon(Icons.Outlined.Tune, contentDescription = null) },
                            onClick = { showMoreMenu = false; showPageSetupSheet = true },
                        )
                        DropdownMenuItem(
                            text = { Text("التكبير (${(uiState.zoomScale * 100).roundToInt()}%) +") },
                            leadingIcon = { Icon(Icons.Outlined.ZoomIn, contentDescription = null) },
                            onClick = { viewModel.setZoomScale(uiState.zoomScale + 0.15f) },
                        )
                        DropdownMenuItem(
                            text = { Text("التصغير (${(uiState.zoomScale * 100).roundToInt()}%) −") },
                            leadingIcon = { Icon(Icons.Outlined.ZoomOut, contentDescription = null) },
                            onClick = { viewModel.setZoomScale(uiState.zoomScale - 0.15f) },
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("تطبيق «$activeFontName» على المستند كله") },
                            leadingIcon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null) },
                            onClick = { showMoreMenu = false; viewModel.applyFontToEntireDocument(activeFontName) },
                        )
                        DropdownMenuItem(
                            text = { Text("استوديو الخطوط") },
                            leadingIcon = { Icon(Icons.Outlined.FontDownload, contentDescription = null) },
                            onClick = { showMoreMenu = false; onOpenFonts() },
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("إعادة تسمية المستند") },
                            leadingIcon = { Icon(Icons.Outlined.DriveFileRenameOutline, contentDescription = null) },
                            onClick = { showMoreMenu = false; showRenameDialog = true },
                        )
                        DropdownMenuItem(
                            text = { Text("حفظ الآن") },
                            leadingIcon = { Icon(Icons.Outlined.Save, contentDescription = null) },
                            onClick = { showMoreMenu = false; viewModel.saveCurrentDocument(embedFonts = true) },
                        )
                        DropdownMenuItem(
                            text = { Text("معاينة وتصدير PDF / DOCX") },
                            leadingIcon = { Icon(Icons.Outlined.FileDownload, contentDescription = null) },
                            onClick = { showMoreMenu = false; showExportSheet = true },
                        )
                    }
                }
            }
        }

        // ---- Find & Replace Bar with Prev/Next navigation, Match Case & Live Counter ----
        AnimatedVisibility(visible = uiState.showFindReplace) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        OutlinedTextField(
                            value = uiState.findQuery,
                            onValueChange = viewModel::setFindQuery,
                            placeholder = { Text("بحث…") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            suffix = {
                                if (uiState.findQuery.isNotEmpty()) {
                                    Text(
                                        text = if (uiState.findMatchCount > 0) {
                                            "${uiState.activeFindMatchIndex + 1}/${uiState.findMatchCount}"
                                        } else "0/0",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (uiState.findMatchCount > 0) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.error,
                                    )
                                }
                            },
                        )
                        IconButton(onClick = viewModel::prevFindMatch, enabled = uiState.findMatchCount > 0) {
                            Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = "النتيجة السابقة")
                        }
                        IconButton(onClick = viewModel::nextFindMatch, enabled = uiState.findMatchCount > 0) {
                            Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = "النتيجة التالية")
                        }
                        IconButton(
                            onClick = { viewModel.setFindMatchCase(!uiState.findMatchCase) },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (uiState.findMatchCase) MaterialTheme.colorScheme.primaryContainer
                                    else Color.Transparent
                                ),
                        ) {
                            Text(
                                "Aa",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (uiState.findMatchCase) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = viewModel::toggleFindReplace) {
                            Icon(Icons.Outlined.Close, contentDescription = "إغلاق البحث")
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        OutlinedTextField(
                            value = uiState.replaceQuery,
                            onValueChange = viewModel::setReplaceQuery,
                            placeholder = { Text("استبدال بـ…") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = viewModel::replaceCurrentMatch,
                            enabled = uiState.findMatchCount > 0,
                        ) { Text("استبدال") }
                        Button(
                            onClick = viewModel::replaceAllMatches,
                            enabled = uiState.findMatchCount > 0,
                            modifier = Modifier.height(48.dp),
                        ) { Text("الكل") }
                    }
                }
            }
        }

        // ---- Virtualized LazyColumn Document Canvas (TRUE Paginated Print Layout or Smooth Mobile Flow!) ----
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(if (uiState.pageViewMode) MaterialTheme.colorScheme.background else paperTintColor),
        ) {
            val safeContainerWidth = maxWidth.value.takeIf { it.isFinite() && it > 0f } ?: 360f
            val ps = doc.pageSetup
            val paperWidthPt = ps.effectiveWidthPt.takeIf { it.isFinite() && it >= 200f } ?: 595f
            val paperHeightPt = ps.effectiveHeightPt.takeIf { it.isFinite() && it >= 280f } ?: 842f
            val safeZoom = uiState.zoomScale.takeIf { it.isFinite() }?.coerceIn(0.6f, 2.0f) ?: 1.0f
            val baseFitScale = ((safeContainerWidth - 24f).coerceAtLeast(180f) / paperWidthPt)
            val displayScale = (baseFitScale * safeZoom).coerceIn(0.35f, 1.55f)
            val maxAllowedSheetWidth = (safeContainerWidth - 12f).coerceAtLeast(180f)
            val sheetWidthDp = (paperWidthPt * displayScale).coerceIn(180f, maxAllowedSheetWidth).dp
            val sheetMinHeightDp = (paperHeightPt * displayScale).coerceAtLeast(220f).dp
            val marginTopDp = (ps.marginTopPt * displayScale).coerceIn(16f, 64f).dp
            val marginBottomDp = (ps.marginBottomPt * displayScale).coerceIn(20f, 64f).dp
            val marginLeftDp = (ps.marginLeftPt * displayScale).coerceIn(14f, 52f).dp
            val marginRightDp = (ps.marginRightPt * displayScale).coerceIn(14f, 52f).dp

            if (uiState.pageViewMode) {
                // ---- TRUE GOOGLE DOCS PAGINATED PRINT LAYOUT (Real A4/Letter/A5 Pages!) ----
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        top = 14.dp,
                        bottom = if (uiState.isEditMode) 56.dp else 96.dp,
                        start = 6.dp,
                        end = 6.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    itemsIndexed(
                        items = uiState.pages,
                        key = { _, page -> "page_${page.pageNumber}" },
                    ) { _, page ->
                        PrintedPaperPageCard(
                            page = page,
                            doc = doc,
                            paperTintColor = paperTintColor,
                            sheetWidthDp = sheetWidthDp,
                            sheetMinHeightDp = sheetMinHeightDp,
                            marginTopDp = marginTopDp,
                            marginBottomDp = marginBottomDp,
                            marginStartDp = if (ps.rtlSection) marginRightDp else marginLeftDp,
                            marginEndDp = if (ps.rtlSection) marginLeftDp else marginRightDp,
                            zoomScale = uiState.zoomScale,
                            isEditMode = uiState.isEditMode,
                            activeFlowKey = uiState.activeFlowKey,
                            activeSelection = uiState.activeSelection,
                            selectionSyncToken = uiState.selectionSyncToken,
                            activeCell = uiState.activeCell,
                            selectedTableId = uiState.selectedTableId,
                            selectedImageBlockIndex = selectedImageBlockIndex,
                            selectedBreakBlockIndex = selectedBreakBlockIndex,
                            findQuery = uiState.findQuery,
                            findMatchCase = uiState.findMatchCase,
                            fonts = fonts,
                            fontManager = fontManager,
                            onEditHeaderFooter = { showHeaderFooterDialog = true },
                            onJumpPage = { showJumpPageDialog = true },
                            onFocusFlow = { key, sel ->
                                selectedImageBlockIndex = null
                                selectedBreakBlockIndex = null
                                viewModel.focusFlow(key, sel)
                            },
                            onFlowChange = viewModel::updateFlowText,
                            onToggleChecklist = viewModel::toggleChecklistItem,
                            onOpenLink = { url ->
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                }
                            },
                            onSelectImage = { idx ->
                                selectedImageBlockIndex = if (selectedImageBlockIndex == idx) null else idx
                            },
                            onDeleteBlock = { idx ->
                                viewModel.deleteBlockByIndex(idx)
                                selectedImageBlockIndex = null
                                selectedBreakBlockIndex = null
                            },
                            onSelectBreak = { idx ->
                                selectedBreakBlockIndex = if (selectedBreakBlockIndex == idx) null else idx
                            },
                            onSelectTableCell = { tblId, r, c ->
                                selectedImageBlockIndex = null
                                selectedBreakBlockIndex = null
                                viewModel.selectTableCell(tblId, r, c)
                            },
                            onCellTextChange = viewModel::updateTableCellText,
                            onAddRow = viewModel::addTableRow,
                            onDeleteRow = viewModel::deleteTableRow,
                            onAddCol = viewModel::addTableColumn,
                            onDeleteCol = viewModel::deleteTableColumn,
                            onToggleHeaderRow = viewModel::toggleTableHeaderRow,
                        )
                    }
                }

                // Subtle Floating Page Pill (tap to jump to any page!)
                if (uiState.totalPages > 1) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 14.dp, bottom = if (uiState.isEditMode) 12.dp else 26.dp)
                            .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { showJumpPageDialog = true }
                            .testTag("editor_page_pill"),
                    ) {
                        Text(
                            text = "صفحة $currentVisiblePage من ${uiState.totalPages}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
            } else {
                // ---- SEAMLESS MOBILE CONTINUOUS FLOW (Virtualized LazyColumn, Zero Lag!) ----
                val safeSegments = remember(uiState.segments) {
                    uiState.segments.distinctBy { it.key }
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(paperTintColor),
                    contentPadding = PaddingValues(
                        start = 18.dp,
                        end = 18.dp,
                        top = 16.dp,
                        bottom = if (uiState.isEditMode) 56.dp else 96.dp,
                    ),
                ) {
                    itemsIndexed(
                        items = safeSegments,
                        key = { _, seg -> seg.key },
                    ) { _, seg ->
                        RenderDocumentSegment(
                            seg = seg,
                            doc = doc,
                            listNumberOffsets = emptyMap(),
                            zoomScale = uiState.zoomScale,
                            isEditMode = uiState.isEditMode,
                            activeFlowKey = uiState.activeFlowKey,
                            activeSelection = uiState.activeSelection,
                            selectionSyncToken = uiState.selectionSyncToken,
                            activeCell = uiState.activeCell,
                            selectedTableId = uiState.selectedTableId,
                            selectedImageBlockIndex = selectedImageBlockIndex,
                            selectedBreakBlockIndex = selectedBreakBlockIndex,
                            findQuery = uiState.findQuery,
                            findMatchCase = uiState.findMatchCase,
                            fonts = fonts,
                            fontManager = fontManager,
                            onFocusFlow = { key, sel ->
                                selectedImageBlockIndex = null
                                selectedBreakBlockIndex = null
                                viewModel.focusFlow(key, sel)
                            },
                            onFlowChange = viewModel::updateFlowText,
                            onToggleChecklist = viewModel::toggleChecklistItem,
                            onOpenLink = { url ->
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                }
                            },
                            onSelectImage = { idx ->
                                selectedImageBlockIndex = if (selectedImageBlockIndex == idx) null else idx
                            },
                            onDeleteBlock = { idx ->
                                viewModel.deleteBlockByIndex(idx)
                                selectedImageBlockIndex = null
                                selectedBreakBlockIndex = null
                            },
                            onSelectBreak = { idx ->
                                selectedBreakBlockIndex = if (selectedBreakBlockIndex == idx) null else idx
                            },
                            onSelectTableCell = { tblId, r, c ->
                                selectedImageBlockIndex = null
                                selectedBreakBlockIndex = null
                                viewModel.selectTableCell(tblId, r, c)
                            },
                            onCellTextChange = viewModel::updateTableCellText,
                            onAddRow = viewModel::addTableRow,
                            onDeleteRow = viewModel::deleteTableRow,
                            onAddCol = viewModel::addTableColumn,
                            onDeleteCol = viewModel::deleteTableColumn,
                            onToggleHeaderRow = viewModel::toggleTableHeaderRow,
                        )
                    }
                }
            }

            // Floating Google Docs Pencil Edit FAB in Read Mode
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
                ) { Icon(Icons.Outlined.Edit, contentDescription = "تحرير المستند") }
            }
        }

        // ---- Docked Quick Formatting Toolbar (Edit Mode) ----
        AnimatedVisibility(visible = uiState.isEditMode) {
            EditorFormattingToolbar(
                activeFontName = activeFontName,
                activeFontFamily = fontManager.getComposeFontFamily(activeFontName, fonts),
                activeSizePt = activeSizePt,
                isBold = activeRun?.isBold == true,
                isItalic = activeRun?.isItalic == true,
                isUnderline = activeRun?.isUnderline == true,
                isStrike = activeRun?.isStrikethrough == true,
                hasCopiedStyle = uiState.copiedStyle != null,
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
                onOpenLink = { showLinkDialog = true },
                onCopyOrApplyStyle = {
                    if (uiState.copiedStyle != null) viewModel.applyCopiedStyle()
                    else viewModel.copyActiveStyle()
                },
                onCancelCopiedStyle = viewModel::clearCopiedStyle,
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
                onToggleChecklist = { viewModel.setListType(ListType.CHECKLIST) },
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
            hasCopiedStyle = uiState.copiedStyle != null,
            fonts = fonts,
            fontManager = fontManager,
            onToggleBold = viewModel::toggleBold,
            onToggleItalic = viewModel::toggleItalic,
            onToggleUnderline = viewModel::toggleUnderline,
            onToggleStrike = viewModel::toggleStrikethrough,
            onToggleSubscript = viewModel::toggleSubscript,
            onToggleSuperscript = viewModel::toggleSuperscript,
            onOpenLinkEditor = {
                showFormatSheet = false
                showLinkDialog = true
            },
            onCopyOrApplyStyle = {
                if (uiState.copiedStyle != null) viewModel.applyCopiedStyle()
                else viewModel.copyActiveStyle()
            },
            onTransformCase = viewModel::transformTextCase,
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
            onToggleChecklist = { viewModel.setListType(ListType.CHECKLIST) },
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
            onOpenHeaderFooter = { showHeaderFooterDialog = true },
            onDismiss = { showPageSetupSheet = false },
        )
    }

    if (showInsertSheet) {
        InsertBlockSheet(
            onInsertImage = onPickImage,
            onInsertTableCustom = {
                focusManager.clearFocus(force = true)
                showTableSizeDialog = true
            },
            onInsertHorizontalRule = {
                focusManager.clearFocus(force = true)
                viewModel.insertHorizontalRule()
            },
            onInsertPageBreak = {
                focusManager.clearFocus(force = true)
                viewModel.insertPageBreak()
            },
            onInsertLink = { showLinkDialog = true },
            onInsertComment = { showCommentsSheet = true },
            onOpenHeaderFooter = { showHeaderFooterDialog = true },
            onOpenSymbolsAndDate = { showSymbolsSheet = true },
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
            onToggleChecklist = {
                viewModel.setEditMode(true)
                viewModel.setListType(ListType.CHECKLIST)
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
            words = uiState.wordCount,
            chars = uiState.characterCount,
            paragraphs = uiState.paragraphCount,
            totalPages = uiState.totalPages,
            pagePresetLabel = doc.pageSetup.presetLabel,
            usedFonts = uiState.usedFonts,
            onDismiss = { showWordCountDialog = false },
        )
    }

    if (showLinkDialog) {
        LinkEditorDialog(
            initialUrl = activeRun?.linkUrl,
            onSave = viewModel::applyLinkToSelection,
            onDismiss = { showLinkDialog = false },
        )
    }

    if (showTableSizeDialog) {
        TableSizeDialog(
            onConfirm = { r, c -> viewModel.insertTable(r, c) },
            onDismiss = { showTableSizeDialog = false },
        )
    }

    if (showHeaderFooterDialog) {
        HeaderFooterDialog(
            initialHeader = doc.pageSetup.headerText,
            initialFooter = doc.pageSetup.footerText,
            initialShowNumbers = doc.pageSetup.showPageNumbers,
            onSave = viewModel::updateHeaderFooter,
            onDismiss = { showHeaderFooterDialog = false },
        )
    }

    if (showCommentsSheet) {
        CommentsSheet(
            comments = doc.comments,
            quotePreview = viewModel.getSelectedTextSnippet(),
            onAddComment = viewModel::addComment,
            onToggleResolve = viewModel::toggleResolveComment,
            onDelete = viewModel::deleteComment,
            onDismiss = { showCommentsSheet = false },
        )
    }

    if (showSymbolsSheet) {
        SpecialSymbolsSheet(
            onInsertText = viewModel::insertTextAtCursor,
            onDismiss = { showSymbolsSheet = false },
        )
    }

    if (showJumpPageDialog) {
        JumpToPageDialog(
            totalPages = uiState.totalPages,
            onJump = viewModel::jumpToPage,
            onDismiss = { showJumpPageDialog = false },
        )
    }

    if (showExportSheet) {
        ExportAndPreviewSheet(
            documentTitle = doc.title,
            usedFonts = uiState.usedFonts,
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

@Composable
private fun PrintedPaperPageCard(
    page: PaginatedPage,
    doc: DocxDocumentModel,
    paperTintColor: Color,
    sheetWidthDp: androidx.compose.ui.unit.Dp,
    sheetMinHeightDp: androidx.compose.ui.unit.Dp,
    marginTopDp: androidx.compose.ui.unit.Dp,
    marginBottomDp: androidx.compose.ui.unit.Dp,
    marginStartDp: androidx.compose.ui.unit.Dp,
    marginEndDp: androidx.compose.ui.unit.Dp,
    zoomScale: Float,
    isEditMode: Boolean,
    activeFlowKey: String?,
    activeSelection: TextRange,
    selectionSyncToken: Long,
    activeCell: ActiveCellRef?,
    selectedTableId: String?,
    selectedImageBlockIndex: Int?,
    selectedBreakBlockIndex: Int?,
    findQuery: String,
    findMatchCase: Boolean,
    fonts: List<ResolvedFont>,
    fontManager: FontManager,
    onEditHeaderFooter: () -> Unit,
    onJumpPage: () -> Unit,
    onFocusFlow: (String, TextRange) -> Unit,
    onFlowChange: (String, String, TextRange) -> Unit,
    onToggleChecklist: (String) -> Unit,
    onOpenLink: (String) -> Unit,
    onSelectImage: (Int) -> Unit,
    onDeleteBlock: (Int) -> Unit,
    onSelectBreak: (Int) -> Unit,
    onSelectTableCell: (String, Int, Int) -> Unit,
    onCellTextChange: (String, Int, Int, String) -> Unit,
    onAddRow: (String) -> Unit,
    onDeleteRow: (String, Int) -> Unit,
    onAddCol: (String) -> Unit,
    onDeleteCol: (String, Int) -> Unit,
    onToggleHeaderRow: (String) -> Unit,
) {
    Surface(
        color = paperTintColor,
        shape = RoundedCornerShape(4.dp),
        modifier = Modifier
            .width(sheetWidthDp)
            .heightIn(min = sheetMinHeightDp)
            .shadow(4.dp, RoundedCornerShape(4.dp))
            .border(0.75.dp, Color(0xFFDCD6C9), RoundedCornerShape(4.dp)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = sheetMinHeightDp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header Margin Area
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = marginTopDp)
                        .clickable(enabled = isEditMode, onClick = onEditHeaderFooter)
                        .padding(start = marginStartDp, end = marginEndDp, top = 8.dp, bottom = 4.dp),
                    contentAlignment = Alignment.BottomStart,
                ) {
                    if (doc.pageSetup.headerText.isNotBlank()) {
                        Text(
                            text = doc.pageSetup.headerText,
                            fontSize = 10.sp,
                            color = Color(0xFF7D888E),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                // Printable Body Segments for this specific paper page
                val safePageSegments = remember(page.segments) {
                    page.segments.distinctBy { it.key }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = marginStartDp, end = marginEndDp),
                ) {
                    safePageSegments.forEach { seg ->
                        key(seg.key) {
                            RenderDocumentSegment(
                                seg = seg,
                                doc = doc,
                                listNumberOffsets = page.listNumberOffsetByBlockId,
                                zoomScale = zoomScale,
                                isEditMode = isEditMode,
                                activeFlowKey = activeFlowKey,
                                activeSelection = activeSelection,
                                selectionSyncToken = selectionSyncToken,
                                activeCell = activeCell,
                                selectedTableId = selectedTableId,
                                selectedImageBlockIndex = selectedImageBlockIndex,
                                selectedBreakBlockIndex = selectedBreakBlockIndex,
                                findQuery = findQuery,
                                findMatchCase = findMatchCase,
                                fonts = fonts,
                                fontManager = fontManager,
                                onFocusFlow = onFocusFlow,
                                onFlowChange = onFlowChange,
                                onToggleChecklist = onToggleChecklist,
                                onOpenLink = onOpenLink,
                                onSelectImage = onSelectImage,
                                onDeleteBlock = onDeleteBlock,
                                onSelectBreak = onSelectBreak,
                                onSelectTableCell = onSelectTableCell,
                                onCellTextChange = onCellTextChange,
                                onAddRow = onAddRow,
                                onDeleteRow = onDeleteRow,
                                onAddCol = onAddCol,
                                onDeleteCol = onDeleteCol,
                                onToggleHeaderRow = onToggleHeaderRow,
                            )
                        }
                    }
                }
            }

            // Footer Margin Area with live page number
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = marginBottomDp)
                    .clickable(onClick = { if (isEditMode) onEditHeaderFooter() else onJumpPage() })
                    .padding(start = marginStartDp, end = marginEndDp, top = 6.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    text = doc.pageSetup.footerText,
                    fontSize = 9.5.sp,
                    color = Color(0xFF8C969B),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (doc.pageSetup.showPageNumbers) {
                    Text(
                        text = "${page.pageNumber} / ${page.totalPages}",
                        fontSize = 9.5.sp,
                        color = Color(0xFF8C969B),
                    )
                }
            }
        }
    }
}

@Composable
private fun RenderDocumentSegment(
    seg: DocumentSegment,
    doc: DocxDocumentModel,
    listNumberOffsets: Map<String, Int>,
    zoomScale: Float,
    isEditMode: Boolean,
    activeFlowKey: String?,
    activeSelection: TextRange,
    selectionSyncToken: Long,
    activeCell: ActiveCellRef?,
    selectedTableId: String?,
    selectedImageBlockIndex: Int?,
    selectedBreakBlockIndex: Int?,
    findQuery: String,
    findMatchCase: Boolean,
    fonts: List<ResolvedFont>,
    fontManager: FontManager,
    onFocusFlow: (String, TextRange) -> Unit,
    onFlowChange: (String, String, TextRange) -> Unit,
    onToggleChecklist: (String) -> Unit,
    onOpenLink: (String) -> Unit,
    onSelectImage: (Int) -> Unit,
    onDeleteBlock: (Int) -> Unit,
    onSelectBreak: (Int) -> Unit,
    onSelectTableCell: (String, Int, Int) -> Unit,
    onCellTextChange: (String, Int, Int, String) -> Unit,
    onAddRow: (String) -> Unit,
    onDeleteRow: (String, Int) -> Unit,
    onAddCol: (String) -> Unit,
    onDeleteCol: (String, Int) -> Unit,
    onToggleHeaderRow: (String) -> Unit,
) {
    val context = LocalContext.current

    when (seg) {
        is DocumentSegment.TextFlow -> {
            UnifiedTextFlowEditor(
                flow = seg,
                listNumberOffsets = listNumberOffsets,
                zoomScale = zoomScale,
                isEditMode = isEditMode,
                isActiveFlow = activeFlowKey == seg.key,
                externalSelection = if (activeFlowKey == seg.key) activeSelection else null,
                selectionSyncToken = selectionSyncToken,
                findQuery = findQuery,
                findMatchCase = findMatchCase,
                fonts = fonts,
                fontManager = fontManager,
                onFocus = { sel -> onFocusFlow(seg.key, sel) },
                onTextAndSelectionChange = { newText, newSel -> onFlowChange(seg.key, newText, newSel) },
                onSelectionOnlyChange = { sel -> onFocusFlow(seg.key, sel) },
                onToggleChecklist = onToggleChecklist,
                onOpenLink = onOpenLink,
            )
        }

        is DocumentSegment.InlineImage -> {
            val imgBytes = remember(seg.imageRun.embeddedImagePath, doc.addedMedia) {
                seg.imageRun.embeddedImagePath?.let { doc.getMediaBytes(it) }
            }
            if (imgBytes != null) {
                val isImgSelected = isEditMode && selectedImageBlockIndex == seg.blockIndex
                val imgReq = remember(imgBytes) {
                    ImageRequest.Builder(context)
                        .data(imgBytes)
                        .size(1200) // Downsample huge DOCX photos to prevent OOM crashes!
                        .crossfade(false)
                        .build()
                }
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
                            IconButton(onClick = { onDeleteBlock(seg.blockIndex) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف الصورة", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                    AsyncImage(
                        model = imgReq,
                        contentDescription = "صورة مضمّنة في المستند",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth(0.94f)
                            .clip(RoundedCornerShape(4.dp))
                            .border(
                                width = if (isImgSelected) 2.dp else 0.dp,
                                color = if (isImgSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                shape = RoundedCornerShape(4.dp),
                            )
                            .clickable(enabled = isEditMode) { onSelectImage(seg.blockIndex) },
                    )
                }
            }
        }

        is DocumentSegment.TableBlock -> {
            InteractiveTableBlockEditor(
                table = seg.table,
                zoomScale = zoomScale,
                isEditMode = isEditMode,
                isSelected = isEditMode && selectedTableId == seg.table.id,
                activeCell = activeCell,
                fonts = fonts,
                fontManager = fontManager,
                onSelectCell = { r, c -> onSelectTableCell(seg.table.id, r, c) },
                onCellTextChange = { r, c, txt -> onCellTextChange(seg.table.id, r, c, txt) },
                onAddRow = { onAddRow(seg.table.id) },
                onDeleteRow = {
                    val rowIdx = activeCell?.takeIf { it.tableId == seg.table.id }?.rowIndex ?: seg.table.rows.lastIndex
                    onDeleteRow(seg.table.id, rowIdx)
                },
                onAddCol = { onAddCol(seg.table.id) },
                onDeleteCol = {
                    val colIdx = activeCell?.takeIf { it.tableId == seg.table.id }?.colIndex ?: 0
                    onDeleteCol(seg.table.id, colIdx)
                },
                onToggleHeader = { onToggleHeaderRow(seg.table.id) },
                onDeleteTable = { onDeleteBlock(seg.blockIndex) },
            )
        }

        is DocumentSegment.PageBreakBlock -> {
            if (isEditMode) {
                val isBreakSel = selectedBreakBlockIndex == seg.blockIndex
                PageBreakBlockView(
                    isSelected = isBreakSel,
                    onSelect = { onSelectBreak(seg.blockIndex) },
                    onDelete = { onDeleteBlock(seg.blockIndex) },
                )
            }
        }
    }
}

@Composable
private fun UnifiedTextFlowEditor(
    flow: DocumentSegment.TextFlow,
    listNumberOffsets: Map<String, Int>,
    zoomScale: Float,
    isEditMode: Boolean,
    isActiveFlow: Boolean,
    externalSelection: TextRange?,
    selectionSyncToken: Long,
    findQuery: String,
    findMatchCase: Boolean,
    fonts: List<ResolvedFont>,
    fontManager: FontManager,
    onFocus: (TextRange) -> Unit,
    onTextAndSelectionChange: (String, TextRange) -> Unit,
    onSelectionOnlyChange: (TextRange) -> Unit,
    onToggleChecklist: (String) -> Unit,
    onOpenLink: (String) -> Unit,
) {
    val combinedText = flow.combinedText
    var tfv by remember(flow.key) {
        mutableStateOf(
            TextFieldValue(
                text = combinedText,
                selection = externalSelection?.let {
                    TextRange(it.start.coerceIn(0, combinedText.length), it.end.coerceIn(0, combinedText.length))
                } ?: TextRange.Zero,
            )
        )
    }
    var lastAppliedSyncToken by remember(flow.key) { mutableLongStateOf(selectionSyncToken) }

    // Sync text only when the underlying model truly diverges from local buffer (e.g. Undo/Redo/Insert/Replace)
    LaunchedEffect(combinedText, selectionSyncToken) {
        val syncRequested = selectionSyncToken != lastAppliedSyncToken
        if (tfv.text != combinedText) {
            val baseStart = if (isActiveFlow && syncRequested && externalSelection != null) {
                externalSelection.start
            } else tfv.selection.start
            val baseEnd = if (isActiveFlow && syncRequested && externalSelection != null) {
                externalSelection.end
            } else tfv.selection.end
            tfv = TextFieldValue(
                text = combinedText,
                selection = TextRange(
                    baseStart.coerceIn(0, combinedText.length),
                    baseEnd.coerceIn(0, combinedText.length),
                ),
                composition = null,
            )
            lastAppliedSyncToken = selectionSyncToken
        } else if (syncRequested) {
            if (isActiveFlow && externalSelection != null) {
                val clamped = TextRange(
                    externalSelection.start.coerceIn(0, tfv.text.length),
                    externalSelection.end.coerceIn(0, tfv.text.length),
                )
                if (tfv.selection != clamped || tfv.composition != null) {
                    tfv = tfv.copy(selection = clamped, composition = null)
                }
            }
            lastAppliedSyncToken = selectionSyncToken
        }
    }

    var textLayout by remember(flow.key, isEditMode) { mutableStateOf<TextLayoutResult?>(null) }

    val safeZoom = zoomScale.takeIf { it.isFinite() }?.coerceIn(0.6f, 2.0f) ?: 1.0f

    // Content-based signature (ignores regenerated TextRun UUIDs so VisualTransformation never thrashes while typing!)
    val styleSignature = remember(flow.paragraphs) {
        buildString(flow.paragraphs.size * 32) {
            flow.paragraphs.forEach { p ->
                append(p.alignment.ordinal).append(',')
                append(if (p.isRtl) '1' else '0').append(',')
                append(p.listType.ordinal).append(',')
                append(if (p.isChecked) '1' else '0').append(',')
                append(p.indentStartPt.toInt()).append(',')
                append(p.lineSpacingMultiplier).append(',')
                append(p.shadingHex.orEmpty()).append(',')
                append(if (p.hasBottomBorder) '1' else '0').append(',')
                append(if (p.hasStartAccentBorder) '1' else '0').append('|')
                p.textRunsOnly().forEach { r ->
                    append(r.text.length).append(':')
                    append(r.fontFamily).append(':')
                    append(r.fontSizePt).append(':')
                    append(if (r.isBold) 'B' else '_')
                    append(if (r.isItalic) 'I' else '_')
                    append(if (r.isUnderline) 'U' else '_')
                    append(if (r.isStrikethrough) 'S' else '_')
                    append(if (r.isSubscript) 'b' else '_')
                    append(if (r.isSuperscript) 'p' else '_')
                    append(r.textColorHex).append(':')
                    append(r.highlightColorHex.orEmpty()).append(':')
                    append(if (!r.linkUrl.isNullOrBlank()) 'L' else '_')
                    append(';')
                }
                append('\n')
            }
        }
    }

    // Full AnnotatedString (with ParagraphStyle) for lightweight Read-mode Text rendering
    val readStyledAnnotated = remember(combinedText, styleSignature, findQuery, findMatchCase, fonts, safeZoom) {
        runCatching {
            buildStyledFlowAnnotatedString(
                raw = combinedText,
                paragraphs = flow.paragraphs,
                findQuery = findQuery,
                findMatchCase = findMatchCase,
                zoomScale = safeZoom,
                fontManager = fontManager,
                fonts = fonts,
                includeParagraphStyles = true,
            )
        }.getOrElse { AnnotatedString(combinedText) }
    }

    // Crash-proof VisualTransformation for BasicTextField:
    // Keyed on UUID-free styleSignature so IME composing & word deletion stay silky and rock-solid!
    val latestParagraphs = androidx.compose.runtime.rememberUpdatedState(flow.paragraphs)
    val latestCombinedText = androidx.compose.runtime.rememberUpdatedState(combinedText)
    val visualTransformation = remember(styleSignature, findQuery, findMatchCase, fonts, safeZoom) {
        VisualTransformation { input ->
            val rawInput = input.text
            val currentCombined = latestCombinedText.value
            if (rawInput.isEmpty() || rawInput != currentCombined) {
                return@VisualTransformation TransformedText(AnnotatedString(rawInput), OffsetMapping.Identity)
            }
            val transformed = runCatching {
                buildStyledFlowAnnotatedString(
                    raw = rawInput,
                    paragraphs = latestParagraphs.value,
                    findQuery = findQuery,
                    findMatchCase = findMatchCase,
                    zoomScale = safeZoom,
                    fontManager = fontManager,
                    fonts = fonts,
                    includeParagraphStyles = false,
                )
            }.getOrElse { AnnotatedString(rawInput) }
            if (transformed.length != rawInput.length) {
                TransformedText(AnnotatedString(rawInput), OffsetMapping.Identity)
            } else {
                TransformedText(transformed, OffsetMapping.Identity)
            }
        }
    }

    val firstParagraph = flow.paragraphs.firstOrNull()
    val layoutDir = if (firstParagraph?.isRtl != false) LayoutDirection.Rtl else LayoutDirection.Ltr
    val baseFontFamily = fontManager.getComposeFontFamily(firstParagraph?.dominantFont ?: "Cairo", fonts)
    val baseFontSize = ((firstParagraph?.dominantSizePt ?: 14f) * safeZoom).takeIf { it.isFinite() }?.coerceIn(8f, 72f) ?: 14f
    val baseLineHeight = (baseFontSize * ((firstParagraph?.lineSpacingMultiplier ?: 1.35f).coerceIn(1.0f, 2.5f)))
        .takeIf { it.isFinite() }?.coerceIn(baseFontSize + 2f, 120f) ?: (baseFontSize * 1.35f)
    val density = LocalDensity.current
    val accentColor = MaterialTheme.colorScheme.primary
    val ruleColor = Color(0xFFC8C2B4)

    val listMarkers = remember(flow.paragraphs, listNumberOffsets) {
        var counter = 0
        flow.paragraphs.map { p ->
            when (p.listType) {
                ListType.NUMBERED -> {
                    counter = listNumberOffsets[p.id] ?: (counter + 1)
                    "$counter."
                }
                ListType.BULLET -> {
                    counter = 0
                    "•"
                }
                ListType.CHECKLIST -> {
                    counter = 0
                    null // rendered as interactive checkbox icon!
                }
                ListType.NONE -> {
                    counter = 0
                    null
                }
            }
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
        Box(modifier = Modifier.fillMaxWidth()) {
            val layout = textLayout
            val decoModifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    val activeLayout = layout ?: return@drawBehind
                    if (activeLayout.lineCount <= 0) return@drawBehind
                    val expectedText = if (isEditMode) tfv.text else readStyledAnnotated.text
                    if (activeLayout.layoutInput.text.text != expectedText) return@drawBehind
                    val docLen = activeLayout.layoutInput.text.length
                    val maxLineIdx = activeLayout.lineCount - 1
                    runCatching {
                        flow.paragraphs.forEachIndexed { pIdx, p ->
                            val range = flow.paragraphRanges.getOrNull(pIdx) ?: return@forEachIndexed
                            if (p.shadingHex == null && !p.hasStartAccentBorder && !p.hasBottomBorder) return@forEachIndexed
                            if (range.first > docLen) return@forEachIndexed

                            val safeStart = range.first.coerceIn(0, docLen)
                            val safeEnd = (if (range.isEmpty()) range.first else range.last).coerceIn(safeStart, docLen)
                            val startLine = activeLayout.getLineForOffset(safeStart).coerceIn(0, maxLineIdx)
                            val endLine = activeLayout.getLineForOffset(safeEnd).coerceIn(startLine, maxLineIdx)
                            val topY = activeLayout.getLineTop(startLine)
                            val bottomY = activeLayout.getLineBottom(endLine)
                            if (!topY.isFinite() || !bottomY.isFinite()) return@forEachIndexed

                            p.shadingHex?.let { hex ->
                                val shade = parseHexColorSafe(hex, Color.Transparent)
                                if (shade != Color.Transparent) {
                                    drawRect(
                                        color = shade,
                                        topLeft = Offset(-6f, topY - 2f),
                                        size = Size(size.width + 12f, (bottomY - topY).coerceAtLeast(4f) + 4f),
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
                                drawLine(
                                    color = ruleColor,
                                    start = Offset(0f, lineY),
                                    end = Offset(size.width, lineY),
                                    strokeWidth = with(density) { if (isRuleOnly) 1.25.dp.toPx() else 1.dp.toPx() },
                                )
                            }
                        }
                    }
                }

            val baseTextStyle = TextStyle(
                fontFamily = baseFontFamily,
                fontSize = baseFontSize.sp,
                lineHeight = baseLineHeight.sp,
                textAlign = when (firstParagraph?.alignment) {
                    ParagraphAlignment.CENTER -> TextAlign.Center
                    ParagraphAlignment.LEFT -> TextAlign.Left
                    ParagraphAlignment.JUSTIFY -> if (isEditMode) {
                        if (firstParagraph.isRtl) TextAlign.Right else TextAlign.Left
                    } else TextAlign.Justify
                    else -> TextAlign.Right
                },
                textDirection = if (firstParagraph?.isRtl != false) TextDirection.Rtl else TextDirection.Ltr,
                color = Color(0xFF1A2124),
            )

            if (!isEditMode) {
                // Lightweight Text rendering in Read Mode -> instant 120 fps scrolling on massive files!
                val firstLinkUrl = remember(flow.paragraphs) {
                    flow.paragraphs.flatMap { it.runs }.firstOrNull { !it.linkUrl.isNullOrBlank() }?.linkUrl
                }
                Text(
                    text = readStyledAnnotated,
                    style = baseTextStyle,
                    onTextLayout = { textLayout = it },
                    modifier = decoModifier.then(
                        if (firstLinkUrl != null) Modifier.clickable { onOpenLink(firstLinkUrl) }
                        else Modifier
                    ),
                )
            } else {
                val hasListItems = remember(flow.paragraphs) {
                    flow.paragraphs.any { it.listType != ListType.NONE }
                }
                BasicTextField(
                    value = tfv,
                    onValueChange = { updated ->
                        val textChanged = updated.text != tfv.text
                        tfv = updated
                        if (textChanged) onTextAndSelectionChange(updated.text, updated.selection)
                        else onSelectionOnlyChange(updated.selection)
                    },
                    textStyle = baseTextStyle,
                    visualTransformation = visualTransformation,
                    cursorBrush = SolidColor(accentColor),
                    onTextLayout = { textLayout = it },
                    modifier = decoModifier
                        .padding(start = if (hasListItems) 24.dp else 0.dp)
                        .onFocusChanged { if (it.isFocused) onFocus(tfv.selection) }
                        .testTag("editor_unified_text_field"),
                    decorationBox = { inner ->
                        Box(modifier = Modifier.fillMaxWidth()) {
                            if (tfv.text.isEmpty() && flow.paragraphs.size == 1) {
                                Text(
                                    text = "ابدأ الكتابة هنا…",
                                    style = TextStyle(
                                        fontFamily = baseFontFamily,
                                        fontSize = (15f * safeZoom).coerceIn(10f, 36f).sp,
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
            }

            // Bullet/Number labels & interactive Checklist checkboxes aligned via TextLayoutResult
            if (layout != null && layout.lineCount > 0 && !isEditMode && layout.layoutInput.text.text == readStyledAnnotated.text) {
                val docLen = layout.layoutInput.text.length
                val maxLineIdx = layout.lineCount - 1
                flow.paragraphs.forEachIndexed { pIdx, p ->
                    val range = flow.paragraphRanges.getOrNull(pIdx) ?: return@forEachIndexed
                    if (range.first > docLen) return@forEachIndexed
                    val lineTopPx = runCatching {
                        val safeOffset = range.first.coerceIn(0, docLen)
                        val lineIdx = layout.getLineForOffset(safeOffset).coerceIn(0, maxLineIdx)
                        layout.getLineTop(lineIdx)
                    }.getOrNull() ?: return@forEachIndexed
                    if (!lineTopPx.isFinite()) return@forEachIndexed
                    val indentOffsetPx = with(density) { (p.indentStartPt.coerceIn(0f, 96f) * 0.65f * safeZoom).dp.roundToPx() }

                    if (p.listType == ListType.CHECKLIST) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .offset { IntOffset(x = (indentOffsetPx - 6).coerceAtLeast(0), y = (lineTopPx.roundToInt() - 4).coerceAtLeast(0)) }
                                .clip(CircleShape)
                                .clickable { onToggleChecklist(p.id) }
                                .padding(2.dp),
                        ) {
                            Icon(
                                imageVector = if (p.isChecked) Icons.Outlined.CheckBox
                                else Icons.Outlined.CheckBoxOutlineBlank,
                                contentDescription = if (p.isChecked) "مهمة مكتملة" else "مهمة غير مكتملة",
                                tint = accentColor,
                                modifier = Modifier.size((18f * safeZoom).coerceIn(15f, 24f).dp),
                            )
                        }
                    } else {
                        val marker = listMarkers.getOrNull(pIdx) ?: return@forEachIndexed
                        val markerFont = fontManager.getComposeFontFamily(p.dominantFont, fonts)
                        Text(
                            text = marker,
                            style = TextStyle(
                                fontFamily = markerFont,
                                fontSize = (p.dominantSizePt * safeZoom).coerceIn(8f, 72f).sp,
                                fontWeight = FontWeight.Bold,
                                color = accentColor,
                            ),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .offset { IntOffset(x = indentOffsetPx.coerceAtLeast(0), y = lineTopPx.roundToInt().coerceAtLeast(0)) },
                        )
                    }
                }
            } else if (layout != null && layout.lineCount > 0 && isEditMode && layout.layoutInput.text.text == tfv.text) {
                // In Edit Mode only show checklist toggle chips / bullets safely without crashing on transient text changes
                val docLen = layout.layoutInput.text.length
                val maxLineIdx = layout.lineCount - 1
                flow.paragraphs.forEachIndexed { pIdx, p ->
                    if (p.listType == ListType.NONE) return@forEachIndexed
                    val range = flow.paragraphRanges.getOrNull(pIdx) ?: return@forEachIndexed
                    if (range.first > docLen) return@forEachIndexed
                    val lineTopPx = runCatching {
                        val safeOffset = range.first.coerceIn(0, docLen)
                        val lineIdx = layout.getLineForOffset(safeOffset).coerceIn(0, maxLineIdx)
                        layout.getLineTop(lineIdx)
                    }.getOrNull() ?: return@forEachIndexed
                    if (!lineTopPx.isFinite()) return@forEachIndexed
                    if (p.listType == ListType.CHECKLIST) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .offset { IntOffset(x = 0, y = lineTopPx.roundToInt().coerceAtLeast(0)) }
                                .clip(CircleShape)
                                .clickable { onToggleChecklist(p.id) }
                                .padding(2.dp),
                        ) {
                            Icon(
                                imageVector = if (p.isChecked) Icons.Outlined.CheckBox
                                else Icons.Outlined.CheckBoxOutlineBlank,
                                contentDescription = if (p.isChecked) "مهمة مكتملة" else "مهمة غير مكتملة",
                                tint = accentColor,
                                modifier = Modifier.size((18f * safeZoom).coerceIn(15f, 24f).dp),
                            )
                        }
                    } else {
                        val marker = listMarkers.getOrNull(pIdx) ?: return@forEachIndexed
                        Text(
                            text = marker,
                            style = TextStyle(
                                fontFamily = baseFontFamily,
                                fontSize = baseFontSize.sp,
                                fontWeight = FontWeight.Bold,
                                color = accentColor,
                            ),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .offset { IntOffset(x = 0, y = lineTopPx.roundToInt().coerceAtLeast(0)) },
                        )
                    }
                }
            }
        }
    }
}

private fun buildStyledFlowAnnotatedString(
    raw: String,
    paragraphs: List<DocBlock.Paragraph>,
    findQuery: String,
    findMatchCase: Boolean,
    zoomScale: Float,
    fontManager: FontManager,
    fonts: List<ResolvedFont>,
    includeParagraphStyles: Boolean,
): AnnotatedString {
    if (raw.isEmpty() || paragraphs.isEmpty()) return AnnotatedString(raw)
    val safeZoom = zoomScale.takeIf { it.isFinite() }?.coerceIn(0.6f, 2.0f) ?: 1.0f

    return buildAnnotatedString {
        append(raw)
        var cursor = 0
        paragraphs.forEachIndexed { pIdx, p ->
            val tRuns = p.textRunsOnly()
            val pTextLen = tRuns.sumOf { it.text.length }
            val pStart = cursor.coerceIn(0, raw.length)
            val pEnd = if (pIdx < paragraphs.lastIndex) {
                (cursor + pTextLen + 1).coerceIn(pStart, raw.length)
            } else {
                (cursor + pTextLen).coerceIn(pStart, raw.length)
            }

            if (includeParagraphStyles && pEnd > pStart) {
                val baseIndentSp = (p.indentStartPt.coerceIn(0f, 96f) * 0.65f * safeZoom).sp
                val listGutterSp = when (p.listType) {
                    ListType.CHECKLIST -> (24f * safeZoom).sp
                    ListType.BULLET, ListType.NUMBERED -> (22f * safeZoom).sp
                    ListType.NONE -> 0.sp
                }
                val accentPadSp = if (p.hasStartAccentBorder) 10.sp else 0.sp
                val totalIndent = (baseIndentSp.value + listGutterSp.value + accentPadSp.value).coerceIn(0f, 120f).sp
                val safeLineH = (p.dominantSizePt.coerceIn(8f, 72f) * p.lineSpacingMultiplier.coerceIn(1.0f, 2.5f) * safeZoom)
                    .takeIf { it.isFinite() }?.coerceIn(10f, 140f) ?: 20f

                addStyle(
                    ComposeParagraphStyle(
                        textAlign = when (p.alignment) {
                            ParagraphAlignment.CENTER -> TextAlign.Center
                            ParagraphAlignment.LEFT -> TextAlign.Left
                            ParagraphAlignment.JUSTIFY -> TextAlign.Justify
                            ParagraphAlignment.RIGHT -> TextAlign.Right
                        },
                        textDirection = if (p.isRtl) TextDirection.Rtl else TextDirection.Ltr,
                        lineHeight = safeLineH.sp,
                        textIndent = if (totalIndent.value > 0f) {
                            TextIndent(firstLine = totalIndent, restLine = totalIndent)
                        } else TextIndent.None,
                    ),
                    pStart,
                    pEnd,
                )
            }

            var runCursor = cursor
            tRuns.forEach { run ->
                val len = run.text.length
                if (len <= 0 || runCursor >= raw.length) return@forEach
                var rStart = runCursor.coerceIn(0, raw.length)
                var rEnd = (runCursor + len).coerceIn(rStart, raw.length)
                runCursor = rEnd
                // Never split UTF-16 surrogate pairs
                if (rStart > 0 && rStart < raw.length && Character.isLowSurrogate(raw[rStart]) && Character.isHighSurrogate(raw[rStart - 1])) {
                    rStart--
                }
                if (rEnd > 0 && rEnd < raw.length && Character.isLowSurrogate(raw[rEnd]) && Character.isHighSurrogate(raw[rEnd - 1])) {
                    rEnd++
                }
                if (rEnd <= rStart) return@forEach

                val isLink = !run.linkUrl.isNullOrBlank()
                val isCheckedStrike = p.listType == ListType.CHECKLIST && p.isChecked
                val dec = when {
                    (run.isUnderline || isLink) && (run.isStrikethrough || isCheckedStrike) ->
                        TextDecoration.combine(listOf(TextDecoration.Underline, TextDecoration.LineThrough))
                    run.isUnderline || isLink -> TextDecoration.Underline
                    run.isStrikethrough || isCheckedStrike -> TextDecoration.LineThrough
                    else -> TextDecoration.None
                }
                val baseline = when {
                    run.isSuperscript -> BaselineShift.Superscript
                    run.isSubscript -> BaselineShift.Subscript
                    else -> BaselineShift.None
                }
                val effectiveSize = (if (run.isSuperscript || run.isSubscript) {
                    run.fontSizePt * 0.72f * safeZoom
                } else {
                    run.fontSizePt * safeZoom
                }).takeIf { it.isFinite() }?.coerceIn(8f, 72f) ?: 14f

                addStyle(
                    SpanStyle(
                        fontFamily = fontManager.getComposeFontFamily(run.fontFamily, fonts),
                        fontSize = effectiveSize.sp,
                        fontWeight = if (run.isBold) FontWeight.Bold else FontWeight.Normal,
                        fontStyle = if (run.isItalic) FontStyle.Italic else FontStyle.Normal,
                        textDecoration = dec,
                        baselineShift = baseline,
                        color = when {
                            isLink -> Color(0xFF1B4D5C)
                            isCheckedStrike -> Color(0xFF7D888E)
                            else -> parseHexColorSafe(run.textColorHex, Color(0xFF1A2124))
                        },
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

        if (findQuery.isNotEmpty()) {
            var searchIdx = 0
            while (true) {
                val found = raw.indexOf(findQuery, searchIdx, ignoreCase = !findMatchCase)
                if (found < 0) break
                val end = (found + findQuery.length).coerceAtMost(raw.length)
                if (end > found) {
                    addStyle(
                        SpanStyle(background = Color(0xFFFFD54F), color = Color(0xFF1A2124)),
                        found,
                        end,
                    )
                }
                searchIdx = found + findQuery.length
            }
        }
    }
}

@Composable
private fun InteractiveTableBlockEditor(
    table: DocBlock.Table,
    zoomScale: Float,
    isEditMode: Boolean,
    isSelected: Boolean,
    activeCell: ActiveCellRef?,
    fonts: List<ResolvedFont>,
    fontManager: FontManager,
    onSelectCell: (Int, Int) -> Unit,
    onCellTextChange: (Int, Int, String) -> Unit,
    onAddRow: () -> Unit,
    onDeleteRow: () -> Unit,
    onAddCol: () -> Unit,
    onDeleteCol: () -> Unit,
    onToggleHeader: () -> Unit,
    onDeleteTable: () -> Unit,
) {
    val borderColor = parseHexColorSafe(table.borderColorHex, Color(0xFFC8C2B4))
    val dir = if (table.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        AnimatedVisibility(visible = isSelected) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = onAddRow) { Text("+ صف", fontSize = 12.sp) }
                        TextButton(onClick = onDeleteRow) { Text("− صف", fontSize = 12.sp) }
                        TextButton(onClick = onAddCol) { Text("+ عمود", fontSize = 12.sp) }
                        TextButton(onClick = onDeleteCol) { Text("− عمود", fontSize = 12.sp) }
                        TextButton(onClick = onToggleHeader) { Text("ترويسة", fontSize = 12.sp) }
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

                            val safeTableZoom = zoomScale.takeIf { it.isFinite() }?.coerceIn(0.6f, 2.0f) ?: 1.0f
                            val safeCellFontSp = ((firstRun?.fontSizePt ?: 12f) * safeTableZoom).takeIf { it.isFinite() }?.coerceIn(8f, 48f) ?: 12f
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
                                if (!isEditMode) {
                                    Text(
                                        text = cell.plainText,
                                        style = TextStyle(
                                            fontFamily = cellFont,
                                            fontSize = safeCellFontSp.sp,
                                            fontWeight = if (firstRun?.isBold == true || row.isHeader) FontWeight.Bold else FontWeight.Normal,
                                            color = cellTextColor,
                                            textAlign = when (firstP?.alignment) {
                                                ParagraphAlignment.RIGHT -> TextAlign.Right
                                                ParagraphAlignment.LEFT -> TextAlign.Left
                                                else -> TextAlign.Center
                                            },
                                        ),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                } else {
                                    BasicTextField(
                                        value = cell.plainText,
                                        onValueChange = { onCellTextChange(rIdx, cIdx, it) },
                                        textStyle = TextStyle(
                                            fontFamily = cellFont,
                                            fontSize = safeCellFontSp.sp,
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
                                            .onFocusChanged { if (it.isFocused) onSelectCell(rIdx, cIdx) },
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

@Composable
private fun PageBreakBlockView(
    isSelected: Boolean,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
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
                        Icon(Icons.Outlined.Close, contentDescription = "حذف فاصل الصفحة", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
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
    hasCopiedStyle: Boolean,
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
    onOpenLink: () -> Unit,
    onCopyOrApplyStyle: () -> Unit,
    onCancelCopiedStyle: () -> Unit,
    onOpenColors: () -> Unit,
    onCycleAlignment: () -> Unit,
    onToggleDirection: () -> Unit,
    onToggleBullet: () -> Unit,
    onToggleNumbered: () -> Unit,
    onToggleChecklist: () -> Unit,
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
            if (hasCopiedStyle) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.secondaryContainer)
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        "التنسيق منسوخ — حدد نصاً واضغط تطبيق",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    Row {
                        TextButton(onClick = onCopyOrApplyStyle) { Text("تطبيق") }
                        TextButton(onClick = onCancelCopiedStyle) { Text("إلغاء") }
                    }
                }
            } else if (selectedCharCount > 0) {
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

                IconButton(onClick = onOpenColors, modifier = Modifier.testTag("toolbar_color_button")) {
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

                IconButton(onClick = onOpenLink, modifier = Modifier.testTag("toolbar_link_button")) {
                    Icon(Icons.Outlined.Link, contentDescription = "إضافة رابط")
                }
                ToolbarToggleIcon(hasCopiedStyle, onCopyOrApplyStyle, Icons.Outlined.FormatPaint, "نسخ التنسيق", "toolbar_format_painter")

                VerticalDivider(modifier = Modifier.height(26.dp).padding(horizontal = 2.dp))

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
                    Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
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
                Text("${activeSizePt.roundToInt()}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 2.dp))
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
                ToolbarToggleIcon(listType == ListType.CHECKLIST, onToggleChecklist, Icons.Outlined.CheckBox, "قائمة مهام", "toolbar_checklist")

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
            .background(if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent),
    ) {
        Icon(
            icon,
            contentDescription = contentDescription,
            tint = if (active) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
