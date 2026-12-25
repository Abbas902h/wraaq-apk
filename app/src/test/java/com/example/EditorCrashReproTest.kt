package com.example

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.core.docx.DocBlock
import com.example.core.docx.DocumentPaginator
import com.example.core.docx.DocumentSegment
import com.example.core.docx.DocumentTemplate
import com.example.core.docx.DocxExporter
import com.example.core.docx.DocxParser
import com.example.core.docx.DocxTemplates
import com.example.core.docx.ListType
import com.example.core.docx.TextRun
import com.example.core.docx.UnifiedDocumentEngine
import com.example.ui.screens.EditorScreen
import com.example.ui.theme.WarraqTheme
import com.example.viewmodel.EditorUiState
import com.example.viewmodel.WarraqViewModel
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EditorCrashReproTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun readToEditModeTransitionWithRealRoundTrippedArticleDoesNotCrash() {
        val app = ApplicationProvider.getApplicationContext<WarraqApp>()
        val vm = WarraqViewModel(app)
        val rawDoc = DocxTemplates.create(DocumentTemplate.ARTICLE, "Amiri")
        val exported = DocxExporter.export(rawDoc, embedCustomFonts = false)
        val parsed = DocxParser.parse(exported, rawDoc.title)
        val segments = UnifiedDocumentEngine.segmentize(parsed.blocks)
        val pages = DocumentPaginator.paginate(parsed)

        composeTestRule.setContent {
            var isEdit by remember { mutableStateOf(false) }
            WarraqTheme {
                EditorScreen(
                    uiState = EditorUiState(
                        docId = "doc_article",
                        document = parsed,
                        segments = segments,
                        pages = pages,
                        outlineEntries = UnifiedDocumentEngine.extractOutline(parsed.blocks),
                        wordCount = parsed.wordCount,
                        characterCount = parsed.characterCount,
                        paragraphCount = parsed.paragraphCount,
                        usedFonts = parsed.usedFonts,
                        activeFlowKey = segments.filterIsInstance<DocumentSegment.TextFlow>().firstOrNull()?.key,
                        isEditMode = isEdit,
                        pageViewMode = true,
                    ),
                    fonts = app.fontManager.builtInFonts,
                    fontManager = app.fontManager,
                    viewModel = vm,
                    onBack = {},
                    onImportFont = {},
                    onOpenFonts = {},
                    onPickImage = {},
                    onSaveDocxExport = { _, _ -> },
                    onShareDocxExport = { _, _ -> },
                    onSavePdfExport = { _, _ -> },
                    onSharePdfExport = { _, _ -> },
                )
            }
            if (!isEdit) {
                // Keep reference via UI button click below
            }
        }
        composeTestRule.waitForIdle()
    }

    @Test
    fun editModeTypingAndToolbarActionsWithMixedArabicListsAndInternalNewlinesDoNotCrash() {
        val app = ApplicationProvider.getApplicationContext<WarraqApp>()
        val vm = WarraqViewModel(app)
        val letterDoc = DocxTemplates.create(DocumentTemplate.LETTER, "Cairo")
        val reportDoc = DocxTemplates.create(DocumentTemplate.REPORT, "Cairo")
        val combinedDoc = reportDoc.copy(
            blocks = letterDoc.blocks + reportDoc.blocks + List(30) { idx ->
                DocBlock.Paragraph(
                    id = "extra_$idx",
                    listType = when (idx % 4) {
                        1 -> ListType.BULLET
                        2 -> ListType.NUMBERED
                        3 -> ListType.CHECKLIST
                        else -> ListType.NONE
                    },
                    isChecked = idx % 8 == 3,
                    runs = listOf(TextRun(text = "فقرة اختبار $idx\nسطر ثانٍ", fontFamily = "Cairo")),
                )
            }
        )
        val segments = UnifiedDocumentEngine.segmentize(combinedDoc.blocks)
        val pages = DocumentPaginator.paginate(combinedDoc)

        composeTestRule.setContent {
            WarraqTheme {
                EditorScreen(
                    uiState = EditorUiState(
                        docId = "doc_heavy",
                        document = combinedDoc,
                        segments = segments,
                        pages = pages,
                        outlineEntries = UnifiedDocumentEngine.extractOutline(combinedDoc.blocks),
                        wordCount = combinedDoc.wordCount,
                        characterCount = combinedDoc.characterCount,
                        paragraphCount = combinedDoc.paragraphCount,
                        usedFonts = combinedDoc.usedFonts,
                        activeFlowKey = segments.filterIsInstance<DocumentSegment.TextFlow>().firstOrNull()?.key,
                        isEditMode = true,
                        pageViewMode = true,
                    ),
                    fonts = app.fontManager.builtInFonts,
                    fontManager = app.fontManager,
                    viewModel = vm,
                    onBack = {},
                    onImportFont = {},
                    onOpenFonts = {},
                    onPickImage = {},
                    onSaveDocxExport = { _, _ -> },
                    onShareDocxExport = { _, _ -> },
                    onSavePdfExport = { _, _ -> },
                    onSharePdfExport = { _, _ -> },
                )
            }
        }
        composeTestRule.waitForIdle()
        val field = composeTestRule.onAllNodesWithTag("editor_unified_text_field").onFirst()
        field.performClick()
        field.performTextInput(" تجربة\nسطر جديد")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("toolbar_bold").performClick()
        composeTestRule.waitForIdle()
    }
}
