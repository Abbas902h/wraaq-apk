package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FontDownload
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.docx.DocumentTemplate
import com.example.ui.screens.EditorScreen
import com.example.ui.screens.FontsScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.theme.WarraqTheme
import com.example.viewmodel.AppScreen
import com.example.viewmodel.ExportResult
import com.example.viewmodel.WarraqViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val viewModel: WarraqViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingDocxIntent(intent)

        setContent {
            WarraqTheme {
                WarraqRootApp(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingDocxIntent(intent)
    }

    private fun handleIncomingDocxIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            intent.data?.let { uri ->
                viewModel.importDocx(uri)
            }
        }
    }
}

@Composable
private fun WarraqRootApp(viewModel: WarraqViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val documents by viewModel.allDocuments.collectAsStateWithLifecycle()
    val fonts by viewModel.allFonts.collectAsStateWithLifecycle()
    val librarySearch by viewModel.librarySearch.collectAsStateWithLifecycle()
    val fontSearch by viewModel.fontSearch.collectAsStateWithLifecycle()
    val fontSampleText by viewModel.fontSampleText.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val snackbarMsg by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val errorDialogMsg by viewModel.errorDialogMessage.collectAsStateWithLifecycle()
    val editorState by viewModel.editorState.collectAsStateWithLifecycle()
    var lastCrashReport by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val app = context.applicationContext as? WarraqApp
        lastCrashReport = app?.consumeLastCrashReport()
    }

    LaunchedEffect(snackbarMsg) {
        snackbarMsg?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    // Pending export file awaiting SAF CreateDocument destination
    var pendingSaveExport by remember { mutableStateOf<ExportResult?>(null) }

    // Zero-permission SAF pickers (Play Policy compliant!)
    val docxPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importDocx(uri)
    }

    val fontPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importFont(uri)
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.insertImageFromUri(uri)
    }

    val createDocxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        )
    ) { destUri ->
        val pending = pendingSaveExport
        pendingSaveExport = null
        if (destUri != null && pending != null) {
            scope.launch(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(destUri)?.use { out ->
                        pending.file.inputStream().use { inp -> inp.copyTo(out) }
                    }
                }.onSuccess {
                    withContext(Dispatchers.Main) {
                        viewModel.showMessage("تم حفظ الملف: ${pending.displayName}")
                    }
                }.onFailure {
                    withContext(Dispatchers.Main) {
                        viewModel.showMessage("تعذّر حفظ الملف على الجهاز.")
                    }
                }
            }
        }
    }

    val createPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { destUri ->
        val pending = pendingSaveExport
        pendingSaveExport = null
        if (destUri != null && pending != null) {
            scope.launch(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(destUri)?.use { out ->
                        pending.file.inputStream().use { inp -> inp.copyTo(out) }
                    }
                }.onSuccess {
                    withContext(Dispatchers.Main) {
                        viewModel.showMessage("تم حفظ ملف PDF: ${pending.displayName}")
                    }
                }.onFailure {
                    withContext(Dispatchers.Main) {
                        viewModel.showMessage("تعذّر حفظ ملف PDF على الجهاز.")
                    }
                }
            }
        }
    }

    fun launchFontPicker() {
        // Broad MIME list so Android file managers always show .ttf, .otf, .woff, and .woff2 files
        fontPicker.launch(
            arrayOf(
                "font/*",
                "application/font-woff",
                "application/font-woff2",
                "application/x-font-ttf",
                "application/x-font-truetype",
                "application/x-font-opentype",
                "application/vnd.ms-fontobject",
                "application/octet-stream",
                "*/*",
            )
        )
    }

    fun launchDocxPicker() {
        docxPicker.launch(
            arrayOf(
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "application/octet-stream",
                "*/*",
            )
        )
    }

    fun shareExportFile(result: ExportResult) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            result.file,
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = result.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, result.displayName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "مشاركة ${result.displayName}"))
    }

    val isInEditor = currentScreen is AppScreen.Editor

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (!isInEditor) {
                NavigationBar {
                    NavigationBarItem(
                        selected = currentScreen is AppScreen.Library,
                        onClick = { viewModel.navigateTo(AppScreen.Library) },
                        icon = {
                            Icon(
                                if (currentScreen is AppScreen.Library) Icons.Filled.Description
                                else Icons.Outlined.Description,
                                contentDescription = stringResource(R.string.nav_documents),
                            )
                        },
                        label = { Text(stringResource(R.string.nav_documents)) },
                        modifier = Modifier.testTag("nav_documents_tab"),
                    )
                    NavigationBarItem(
                        selected = currentScreen is AppScreen.Fonts,
                        onClick = { viewModel.navigateTo(AppScreen.Fonts) },
                        icon = {
                            Icon(
                                if (currentScreen is AppScreen.Fonts) Icons.Filled.FontDownload
                                else Icons.Outlined.FontDownload,
                                contentDescription = stringResource(R.string.nav_fonts),
                            )
                        },
                        label = { Text(stringResource(R.string.nav_fonts)) },
                        modifier = Modifier.testTag("nav_fonts_tab"),
                    )
                }
            }
        },
        floatingActionButton = {
            if (currentScreen is AppScreen.Library) {
                FloatingActionButton(
                    onClick = { viewModel.createNewDocument(DocumentTemplate.BLANK) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("fab_new_document"),
                ) {
                    Icon(Icons.Outlined.NoteAdd, contentDescription = stringResource(R.string.action_new_document))
                }
            }
        },
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = currentScreen,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "screen_transition",
            ) { screen ->
                when (screen) {
                    is AppScreen.Library -> LibraryScreen(
                        documents = documents,
                        fonts = fonts,
                        fontManager = viewModel.fontManager,
                        searchQuery = librarySearch,
                        onSearchChange = viewModel::setLibrarySearch,
                        onCreateTemplate = viewModel::createNewDocument,
                        onImportDocx = ::launchDocxPicker,
                        onOpenDocument = viewModel::openDocument,
                        onDuplicateDocument = viewModel::duplicateDocument,
                        onDeleteDocument = viewModel::deleteDocument,
                        onGoToFonts = { viewModel.navigateTo(AppScreen.Fonts) },
                        contentPadding = innerPadding,
                    )

                    is AppScreen.Fonts -> FontsScreen(
                        fonts = fonts,
                        fontManager = viewModel.fontManager,
                        searchQuery = fontSearch,
                        sampleText = fontSampleText,
                        onSearchChange = viewModel::setFontSearch,
                        onSampleTextChange = viewModel::setFontSampleText,
                        onImportFont = ::launchFontPicker,
                        onDeleteFont = viewModel::deleteFont,
                        contentPadding = innerPadding,
                    )

                    is AppScreen.Editor -> EditorScreen(
                        uiState = editorState,
                        fonts = fonts,
                        fontManager = viewModel.fontManager,
                        viewModel = viewModel,
                        onBack = { viewModel.navigateTo(AppScreen.Library) },
                        onImportFont = ::launchFontPicker,
                        onOpenFonts = { viewModel.navigateTo(AppScreen.Fonts) },
                        onPickImage = {
                            imagePicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onSaveDocxExport = { name, embed ->
                            scope.launch {
                                val res = viewModel.buildDocxExport(name, embed)
                                if (res != null) {
                                    pendingSaveExport = res
                                    createDocxLauncher.launch(res.displayName)
                                }
                            }
                        },
                        onShareDocxExport = { name, embed ->
                            scope.launch {
                                viewModel.buildDocxExport(name, embed)?.let(::shareExportFile)
                            }
                        },
                        onSavePdfExport = { name, nums ->
                            scope.launch {
                                val res = viewModel.buildPdfExport(name, nums)
                                if (res != null) {
                                    pendingSaveExport = res
                                    createPdfLauncher.launch(res.displayName)
                                }
                            }
                        },
                        onSharePdfExport = { name, nums ->
                            scope.launch {
                                viewModel.buildPdfExport(name, nums)?.let(::shareExportFile)
                            }
                        },
                    )
                }
            }

            if (isBusy) {
                Surface(
                    color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.25f),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(44.dp))
                    }
                }
            }
        }
    }

    if (errorDialogMsg != null) {
        AlertDialog(
            onDismissRequest = viewModel::clearErrorDialog,
            icon = {
                Icon(
                    Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                )
            },
            title = { Text("تعذّر فتح الملف") },
            text = { Text(errorDialogMsg.orEmpty()) },
            confirmButton = {
                TextButton(
                    onClick = viewModel::clearErrorDialog,
                    modifier = Modifier.testTag("error_dialog_dismiss_button"),
                ) { Text("حسناً") }
            },
        )
    }

    if (lastCrashReport != null) {
        val report = lastCrashReport.orEmpty()
        AlertDialog(
            onDismissRequest = { lastCrashReport = null },
            icon = {
                Icon(
                    Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                )
            },
            title = { Text("تقرير الإغلاق السابق") },
            text = {
                Text(
                    text = report,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .heightIn(max = 260.dp)
                        .verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("warraq_crash", report))
                        viewModel.showMessage("تم نسخ تقرير الخطأ")
                        lastCrashReport = null
                    }
                ) { Text("نسخ وإغلاق") }
            },
            dismissButton = {
                TextButton(onClick = { lastCrashReport = null }) { Text("إغلاق") }
            },
        )
    }
}
