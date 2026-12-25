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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.FormatAlignLeft
import androidx.compose.material.icons.automirrored.outlined.FormatAlignRight
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FindReplace
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.FormatAlignJustify
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatColorText
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatLineSpacing
import androidx.compose.material.icons.outlined.FormatStrikethrough
import androidx.compose.material.icons.automirrored.outlined.FormatTextdirectionLToR
import androidx.compose.material.icons.automirrored.outlined.FormatTextdirectionRToL
import androidx.compose.material.icons.outlined.FormatUnderlined
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewStream
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.core.docx.DocBlock
import com.example.core.docx.ListType
import com.example.core.docx.ParagraphAlignment
import com.example.core.docx.ParagraphStyle
import com.example.core.docx.TextRun
import com.example.core.font.FontManager
import com.example.core.font.ResolvedFont
import com.example.ui.components.parseHexColorSafe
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
    onPickImage: () -> Unit,
    onSaveDocxExport: (fileName: String, embedFonts: Boolean) -> Unit,
    onShareDocxExport: (fileName: String, embedFonts: Boolean) -> Unit,
    onSavePdfExport: (fileName: String, includePageNumbers: Boolean) -> Unit,
    onSharePdfExport: (fileName: String, includePageNumbers: Boolean) -> Unit,
) {
    BackHandler { onBack() }

    val doc = uiState.document ?: return
    val activeParagraph = remember(uiState.document, uiState.selectedBlockId, uiState.activeCell) {
        viewModel.getSelectedParagraph()
    }
    val activeFontName = activeParagraph?.dominantFont ?: doc.lastKnownDefaultFont
    val activeSizePt = activeParagraph?.dominantSizePt ?: 14f
    val activeRun = activeParagraph?.runs?.firstOrNull { it.embeddedImagePath == null }

    var showFontSheet by remember { mutableStateOf(false) }
    var showColorSheet by remember { mutableStateOf(false) }
    var showStyleSheet by remember { mutableStateOf(false) }
    var showPageSetupSheet by remember { mutableStateOf(false) }
    var showInsertSheet by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .imePadding()
            .navigationBarsPadding(),
    ) {
        // ---- Top Editor App Bar ----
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
                        else "محفوظ · ${doc.wordCount} كلمة · ${doc.pageSetup.presetLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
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

                // Prominent Export button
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
                            Icons.Outlined.FileDownload,
                            contentDescription = "تصدير",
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
                            text = { Text("حفظ الآن") },
                            leadingIcon = { Icon(Icons.Outlined.Save, contentDescription = null) },
                            onClick = {
                                showMoreMenu = false
                                viewModel.saveCurrentDocument(embedFonts = true)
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
                                Text(if (uiState.pageViewMode) "وضع القراءة المرن" else "وضع الورقة (A4)")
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
                    }
                }
            }
        }

        // ---- Inline Find & Replace Strip ----
        AnimatedVisibility(visible = uiState.showFindReplace) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = uiState.findQuery,
                        onValueChange = viewModel::setFindQuery,
                        placeholder = { Text("بحث…") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = uiState.replaceQuery,
                        onValueChange = viewModel::setReplaceQuery,
                        placeholder = { Text("استبدال بـ…") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = viewModel::replaceAllMatches,
                        modifier = Modifier.height(48.dp),
                    ) { Text("استبدال") }
                    IconButton(onClick = viewModel::toggleFindReplace) {
                        Icon(Icons.Outlined.Close, contentDescription = "إغلاق البحث")
                    }
                }
            }
        }

        // ---- WYSIWYG Paper Document Canvas ----
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.TopCenter,
        ) {
            val horizontalOuterPad = if (uiState.pageViewMode) 12.dp else 0.dp
            val paperInnerHPad = if (uiState.pageViewMode) {
                (doc.pageSetup.marginLeftPt * 0.4f).coerceIn(16f, 34f).dp
            } else {
                16.dp
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = if (uiState.pageViewMode) 680.dp else 820.dp),
                contentPadding = PaddingValues(
                    start = horizontalOuterPad,
                    end = horizontalOuterPad,
                    top = 14.dp,
                    bottom = 48.dp,
                ),
            ) {
                item {
                    // Single crisp elevated sheet simulating printed paper for true WYSIWYG parity
                    Surface(
                        color = Color.White,
                        shape = if (uiState.pageViewMode) RoundedCornerShape(10.dp) else RoundedCornerShape(0.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (uiState.pageViewMode) {
                                    Modifier
                                        .shadow(4.dp, RoundedCornerShape(10.dp))
                                        .border(
                                            1.dp,
                                            Color(0xFFDFDAD0),
                                            RoundedCornerShape(10.dp),
                                        )
                                } else Modifier
                            )
                            .padding(horizontal = paperInnerHPad, vertical = 22.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            // Subtle paper header showing active page preset & RTL indicator
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = doc.pageSetup.presetLabel,
                                    fontSize = 10.sp,
                                    color = Color(0xFF9AA2A6),
                                )
                                Text(
                                    text = "${doc.usedFonts.size} خط مستخدم",
                                    fontSize = 10.sp,
                                    color = Color(0xFF9AA2A6),
                                )
                            }

                            var listNumCounter = 0
                            doc.blocks.forEachIndexed { idx, block ->
                                val isSelected = block.id == uiState.selectedBlockId
                                when (block) {
                                    is DocBlock.PageBreak -> {
                                        listNumCounter = 0
                                        PageBreakBlockView(
                                            isSelected = isSelected,
                                            onSelect = { viewModel.selectBlock(block.id) },
                                            onDelete = { viewModel.deleteBlock(block.id) },
                                        )
                                    }

                                    is DocBlock.Paragraph -> {
                                        val numPrefix = when (block.listType) {
                                            ListType.NUMBERED -> {
                                                listNumCounter++
                                                "$listNumCounter."
                                            }
                                            ListType.BULLET -> {
                                                listNumCounter = 0
                                                "•"
                                            }
                                            ListType.NONE -> {
                                                listNumCounter = 0
                                                null
                                            }
                                        }

                                        RichParagraphBlockEditor(
                                            block = block,
                                            listPrefix = numPrefix,
                                            isSelected = isSelected,
                                            docMediaLookup = { path -> doc.getMediaBytes(path) },
                                            fonts = fonts,
                                            fontManager = fontManager,
                                            onFocusOrTap = { viewModel.selectBlock(block.id) },
                                            onTextChange = { viewModel.updateParagraphText(block.id, it) },
                                            onSelectionChange = { viewModel.updateSelection(it) },
                                            onMoveUp = if (idx > 0) {
                                                { viewModel.moveBlock(block.id, -1) }
                                            } else null,
                                            onMoveDown = if (idx < doc.blocks.lastIndex) {
                                                { viewModel.moveBlock(block.id, +1) }
                                            } else null,
                                            onDelete = { viewModel.deleteBlock(block.id) },
                                        )
                                    }

                                    is DocBlock.Table -> {
                                        listNumCounter = 0
                                        InteractiveTableBlockEditor(
                                            table = block,
                                            isSelected = isSelected,
                                            activeCell = uiState.activeCell,
                                            fonts = fonts,
                                            fontManager = fontManager,
                                            onSelectCell = { r, c -> viewModel.selectTableCell(block.id, r, c) },
                                            onCellTextChange = { r, c, txt ->
                                                viewModel.updateTableCellText(block.id, r, c, txt)
                                            },
                                            onAddRow = { viewModel.addTableRow(block.id) },
                                            onAddCol = { viewModel.addTableColumn(block.id) },
                                            onDeleteTable = { viewModel.deleteBlock(block.id) },
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(16.dp))
                            // Gentle tap-to-append-paragraph area at the bottom of the page
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, Color(0xFFEAE5DB), RoundedCornerShape(10.dp))
                                    .clickable { viewModel.insertParagraph() }
                                    .padding(vertical = 10.dp, horizontal = 14.dp)
                                    .testTag("editor_append_paragraph_area"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Icon(
                                    Icons.Outlined.Add,
                                    contentDescription = null,
                                    tint = Color(0xFF7B878C),
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "إضافة فقرة جديدة",
                                    fontSize = 13.sp,
                                    color = Color(0xFF7B878C),
                                )
                            }
                            Spacer(Modifier.height(44.dp))
                        }
                    }
                }
            }
        }

        // ---- Docked Formatting Toolbar (Google Docs Style) ----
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
            hasRangeSelection = uiState.activeSelection.start != uiState.activeSelection.end,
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
            onOpenParagraphStyle = { showStyleSheet = true },
            onOpenInsert = { showInsertSheet = true },
        )
    }

    // ---- Modal Sheets ----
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

    if (showStyleSheet && activeParagraph != null) {
        ParagraphStyleSheet(
            paragraph = activeParagraph,
            onSelectStyle = viewModel::setParagraphStyle,
            onLineSpacingChange = viewModel::setLineSpacing,
            onSpaceAfterChange = viewModel::setSpaceAfter,
            onToggleShading = viewModel::toggleParagraphShading,
            onToggleBottomBorder = viewModel::toggleParagraphBottomBorder,
            onDismiss = { showStyleSheet = false },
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
            onInsertParagraph = { viewModel.insertParagraph() },
            onInsertHeading = { viewModel.insertParagraph(style = ParagraphStyle.HEADING_2) },
            onInsertBullet = { viewModel.insertParagraph(listType = ListType.BULLET) },
            onInsertNumbered = { viewModel.insertParagraph(listType = ListType.NUMBERED) },
            onInsertTable = { viewModel.insertTable(3, 3) },
            onInsertImage = onPickImage,
            onInsertPageBreak = viewModel::insertPageBreak,
            onDismiss = { showInsertSheet = false },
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

@Composable
private fun RichParagraphBlockEditor(
    block: DocBlock.Paragraph,
    listPrefix: String?,
    isSelected: Boolean,
    docMediaLookup: (String) -> ByteArray?,
    fonts: List<ResolvedFont>,
    fontManager: FontManager,
    onFocusOrTap: () -> Unit,
    onTextChange: (String) -> Unit,
    onSelectionChange: (androidx.compose.ui.text.TextRange) -> Unit,
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
    onDelete: () -> Unit,
) {
    val textRuns = remember(block.runs) {
        block.runs.filter { it.embeddedImagePath == null && !it.isPageBreak }
    }
    val imageRuns = remember(block.runs) {
        block.runs.filter { it.embeddedImagePath != null }
    }
    val combinedText = remember(textRuns) { textRuns.joinToString("") { it.text } }

    var tfv by remember(block.id) { mutableStateOf(TextFieldValue(combinedText)) }
    LaunchedEffect(combinedText) {
        if (tfv.text != combinedText) {
            val safeStart = tfv.selection.start.coerceIn(0, combinedText.length)
            val safeEnd = tfv.selection.end.coerceIn(0, combinedText.length)
            tfv = tfv.copy(
                text = combinedText,
                selection = androidx.compose.ui.text.TextRange(safeStart, safeEnd),
            )
        }
    }

    val runVisualTransformation = remember(textRuns, fonts) {
        MultiRunVisualTransformation(textRuns, fontManager, fonts)
    }

    val textAlign = when (block.alignment) {
        ParagraphAlignment.RIGHT -> TextAlign.Right
        ParagraphAlignment.LEFT -> TextAlign.Left
        ParagraphAlignment.CENTER -> TextAlign.Center
        ParagraphAlignment.JUSTIFY -> TextAlign.Justify
    }
    val layoutDir = if (block.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    val bgColor = block.shadingHex?.let { parseHexColorSafe(it, Color.Transparent) } ?: Color.Transparent
    val dominantFamily = fontManager.getComposeFontFamily(block.dominantFont, fonts)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = block.spaceBeforePt.coerceAtMost(20f).dp, bottom = block.spaceAfterPt.coerceAtMost(20f).dp),
    ) {
        // Subtle block quick-actions when selected
        AnimatedVisibility(visible = isSelected) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 2.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFF0ECE3),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (onMoveUp != null) {
                            IconButton(onClick = onMoveUp) {
                                Icon(Icons.Outlined.ArrowUpward, contentDescription = "لأعلى", modifier = Modifier.size(18.dp), tint = Color(0xFF425056))
                            }
                        }
                        if (onMoveDown != null) {
                            IconButton(onClick = onMoveDown) {
                                Icon(Icons.Outlined.ArrowDownward, contentDescription = "لأسفل", modifier = Modifier.size(18.dp), tint = Color(0xFF425056))
                            }
                        }
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف الفقرة", modifier = Modifier.size(18.dp), tint = Color(0xFFB3261E))
                        }
                    }
                }
            }
        }

        // Embedded images inside this paragraph
        imageRuns.forEach { imgRun ->
            val path = imgRun.embeddedImagePath ?: return@forEach
            val imgBytes = remember(path) { docMediaLookup(path) }
            if (imgBytes != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .clickable(onClick = onFocusOrTap),
                    contentAlignment = when (block.alignment) {
                        ParagraphAlignment.CENTER -> Alignment.Center
                        ParagraphAlignment.LEFT -> Alignment.CenterStart
                        else -> Alignment.CenterEnd
                    },
                ) {
                    AsyncImage(
                        model = imgBytes,
                        contentDescription = "صورة مضمّنة في المستند",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth(0.92f)
                            .clip(RoundedCornerShape(6.dp))
                            .border(
                                width = if (isSelected) 2.dp else 0.dp,
                                color = if (isSelected) Color(0xFF1B4D5C) else Color.Transparent,
                                shape = RoundedCornerShape(6.dp),
                            ),
                    )
                }
            }
        }

        if (textRuns.isNotEmpty() || imageRuns.isEmpty()) {
            CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(bgColor)
                        .then(
                            if (block.hasStartAccentBorder) {
                                Modifier.border(
                                    width = 0.dp,
                                    color = Color.Transparent,
                                )
                            } else Modifier
                        )
                        .then(
                            if (isSelected) {
                                Modifier.border(
                                    1.dp,
                                    Color(0xFF1B4D5C).copy(alpha = 0.25f),
                                    RoundedCornerShape(6.dp),
                                )
                            } else Modifier
                        )
                        .padding(
                            horizontal = if (bgColor != Color.Transparent) 10.dp else 4.dp,
                            vertical = if (bgColor != Color.Transparent) 8.dp else 3.dp,
                        ),
                    verticalAlignment = Alignment.Top,
                ) {
                    if (block.hasStartAccentBorder) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(26.dp)
                                .background(Color(0xFF1B4D5C), RoundedCornerShape(2.dp))
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    if (listPrefix != null) {
                        Text(
                            text = listPrefix,
                            style = TextStyle(
                                fontFamily = dominantFamily,
                                fontSize = block.dominantSizePt.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1B4D5C),
                            ),
                            modifier = Modifier.padding(end = 8.dp),
                        )
                    }
                    BasicTextField(
                        value = tfv,
                        onValueChange = { updated ->
                            val textChanged = updated.text != tfv.text
                            tfv = updated
                            onSelectionChange(updated.selection)
                            if (textChanged) onTextChange(updated.text)
                        },
                        textStyle = TextStyle(
                            fontFamily = dominantFamily,
                            fontSize = block.dominantSizePt.sp,
                            lineHeight = (block.dominantSizePt * block.lineSpacingMultiplier).sp,
                            textAlign = textAlign,
                            textDirection = if (block.isRtl) TextDirection.Rtl else TextDirection.Ltr,
                            color = parseHexColorSafe(textRuns.firstOrNull()?.textColorHex, Color(0xFF1A2124)),
                        ),
                        visualTransformation = runVisualTransformation,
                        cursorBrush = SolidColor(Color(0xFF1B4D5C)),
                        modifier = Modifier
                            .weight(1f)
                            .onFocusChanged { if (it.isFocused) onFocusOrTap() },
                        decorationBox = { inner ->
                            Box {
                                if (tfv.text.isEmpty() && imageRuns.isEmpty()) {
                                    Text(
                                        text = if (block.style == ParagraphStyle.HEADING_1 || block.style == ParagraphStyle.TITLE) {
                                            "اكتب العنوان هنا…"
                                        } else {
                                            "ابدأ الكتابة هنا…"
                                        },
                                        style = TextStyle(
                                            fontFamily = dominantFamily,
                                            fontSize = block.dominantSizePt.sp,
                                            color = Color(0xFFA8AFB3),
                                            textAlign = textAlign,
                                        ),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                inner()
                            }
                        },
                    )
                }
            }
        }

        if (block.hasBottomBorder) {
            HorizontalDivider(
                modifier = Modifier.padding(top = 6.dp),
                thickness = 1.dp,
                color = Color(0xFFC8C2B4),
            )
        }
    }
}

private class MultiRunVisualTransformation(
    private val runs: List<TextRun>,
    private val fontManager: FontManager,
    private val fonts: List<ResolvedFont>,
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val styled = buildAnnotatedString {
            val raw = text.text
            if (runs.isEmpty() || raw.isEmpty()) {
                append(raw)
                return@buildAnnotatedString
            }
            var cursor = 0
            runs.forEach { run ->
                val len = run.text.length
                if (len <= 0 || cursor >= raw.length) return@forEach
                val end = (cursor + len).coerceAtMost(raw.length)
                val slice = raw.substring(cursor, end)
                cursor = end
                val dec = when {
                    run.isUnderline && run.isStrikethrough ->
                        TextDecoration.combine(listOf(TextDecoration.Underline, TextDecoration.LineThrough))
                    run.isUnderline -> TextDecoration.Underline
                    run.isStrikethrough -> TextDecoration.LineThrough
                    else -> TextDecoration.None
                }
                pushStyle(
                    SpanStyle(
                        fontFamily = fontManager.getComposeFontFamily(run.fontFamily, fonts),
                        fontSize = run.fontSizePt.sp,
                        fontWeight = if (run.isBold) FontWeight.Bold else FontWeight.Normal,
                        fontStyle = if (run.isItalic) FontStyle.Italic else FontStyle.Normal,
                        textDecoration = dec,
                        color = parseHexColorSafe(run.textColorHex, Color(0xFF1A2124)),
                        background = run.highlightColorHex?.let {
                            parseHexColorSafe(it, Color.Transparent)
                        } ?: Color.Unspecified,
                    )
                )
                append(slice)
                pop()
            }
            if (cursor < raw.length) {
                append(raw.substring(cursor))
            }
        }
        return TransformedText(styled, OffsetMapping.Identity)
    }
}

@Composable
private fun InteractiveTableBlockEditor(
    table: DocBlock.Table,
    isSelected: Boolean,
    activeCell: com.example.viewmodel.ActiveCellRef?,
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
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        AnimatedVisibility(visible = isSelected) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFF0ECE3),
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
                        IconButton(onClick = onDeleteTable, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "حذف الجدول", modifier = Modifier.size(16.dp), tint = Color(0xFFB3261E))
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        row.cells.forEachIndexed { cIdx, cell ->
                            val isCellActive = activeCell?.tableId == table.id &&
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
                                        color = if (isCellActive) Color(0xFFD68C4E) else borderColor,
                                    )
                                    .padding(horizontal = 6.dp, vertical = 7.dp),
                            ) {
                                BasicTextField(
                                    value = cell.plainText,
                                    onValueChange = { onCellTextChange(rIdx, cIdx, it) },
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
                    Icon(
                        Icons.Outlined.Close,
                        contentDescription = "حذف فاصل الصفحة",
                        modifier = Modifier
                            .size(16.dp)
                            .clickable(onClick = onDelete),
                        tint = Color(0xFFB3261E),
                    )
                }
            }
        }
        HorizontalDivider(modifier = Modifier.weight(1f), color = Color(0xFFB7B1A3))
    }
}

@Composable
private fun EditorFormattingToolbar(
    activeFontName: String,
    activeFontFamily: androidx.compose.ui.text.font.FontFamily,
    activeSizePt: Float,
    isBold: Boolean,
    isItalic: Boolean,
    isUnderline: Boolean,
    isStrike: Boolean,
    textColorHex: String,
    alignment: ParagraphAlignment,
    isRtl: Boolean,
    listType: ListType,
    hasRangeSelection: Boolean,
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
    onOpenParagraphStyle: () -> Unit,
    onOpenInsert: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            if (hasRangeSelection) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(horizontal = 12.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = "وضع تحديد النص: أي تنسيق الآن يُطبَّق على الكلمات المحددة فقط",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                // Insert button
                IconButton(
                    onClick = onOpenInsert,
                    modifier = Modifier.testTag("toolbar_insert_button"),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "إدراج عنصر", tint = MaterialTheme.colorScheme.primary)
                }

                VerticalDivider(modifier = Modifier.height(26.dp).padding(horizontal = 2.dp))

                // Font Selector Pill showing live font preview
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .height(40.dp)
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

                // Size stepper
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

                IconButton(onClick = onOpenParagraphStyle, modifier = Modifier.testTag("toolbar_style_button")) {
                    Icon(Icons.Outlined.FormatLineSpacing, contentDescription = "نمط وتباعد الفقرة")
                }
            }
        }
    }
}

@Composable
private fun ToolbarToggleIcon(
    active: Boolean,
    onClick: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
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
