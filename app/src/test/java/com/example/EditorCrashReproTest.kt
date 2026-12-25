package com.example

import androidx.compose.runtime.getValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextRange
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import com.example.core.docx.DocBlock
import com.example.core.docx.DocumentTemplate
import com.example.core.docx.DocxTemplates
import com.example.core.docx.ListType
import com.example.core.docx.TextRun
import com.example.ui.screens.EditorScreen
import com.example.ui.theme.WarraqTheme
import com.example.viewmodel.WarraqViewModel
import kotlinx.coroutines.runBlocking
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
    fun liveViewModelTypingDeletingWordAndInsertingPageBreakOnArticle() {
        val app = ApplicationProvider.getApplicationContext<WarraqApp>()
        val vm = WarraqViewModel(app)
        val (entity, _) = runBlocking {
            app.documentRepository.createFromTemplate(DocumentTemplate.ARTICLE, "Amiri")
        }
        vm.openDocument(entity)

        composeTestRule.setContent {
            val st by vm.editorState.collectAsStateWithLifecycle()
            val fonts by vm.allFonts.collectAsStateWithLifecycle()
            WarraqTheme {
                EditorScreen(
                    uiState = st,
                    fonts = fonts,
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
        composeTestRule.waitUntil(timeoutMillis = 5000) {
            vm.editorState.value.document != null
        }
        composeTestRule.waitForIdle()

        // Enter Edit Mode via FAB
        composeTestRule.onNodeWithTag("editor_edit_fab").performClick()
        composeTestRule.waitForIdle()

        // 1. Type text
        val field = composeTestRule.onAllNodesWithTag("editor_unified_text_field").onFirst()
        field.performClick()
        composeTestRule.waitForIdle()
        field.performTextInput(" كلمة جديدة")
        composeTestRule.waitForIdle()

        // 2. Delete text
        val currentText = vm.editorState.value.segments
            .filterIsInstance<com.example.core.docx.DocumentSegment.TextFlow>()
            .first().combinedText
        val activeKey = vm.editorState.value.activeFlowKey!!
        vm.updateFlowText(activeKey, currentText.dropLast(6), TextRange((currentText.length - 6).coerceAtLeast(0)))
        composeTestRule.waitForIdle()

        // 3. Insert Page Break
        vm.insertPageBreak()
        composeTestRule.waitForIdle()

        // 4. Insert Table
        vm.insertTable(2, 2)
        composeTestRule.waitForIdle()

        // 5. Undo twice & Redo
        vm.undo()
        composeTestRule.waitForIdle()
        vm.undo()
        composeTestRule.waitForIdle()
        vm.redo()
        composeTestRule.waitForIdle()

        // 6. Toggle Print Layout off and back on
        vm.togglePageViewMode()
        composeTestRule.waitForIdle()
        vm.togglePageViewMode()
        composeTestRule.waitForIdle()
    }

    @Test
    fun liveViewModelLargeDocAsyncMutationsDoNotCrash() {
        val app = ApplicationProvider.getApplicationContext<WarraqApp>()
        val vm = WarraqViewModel(app)
        val (entity, _) = runBlocking {
            app.documentRepository.createFromTemplate(DocumentTemplate.REPORT, "Cairo")
        }
        val bigDoc = DocxTemplates.create(DocumentTemplate.ARTICLE, "Amiri").let { base ->
            base.copy(
                blocks = List(80) { idx ->
                    DocBlock.Paragraph(
                        id = "big_p_$idx",
                        listType = when (idx % 5) {
                            1 -> ListType.BULLET
                            2 -> ListType.NUMBERED
                            3 -> ListType.CHECKLIST
                            else -> ListType.NONE
                        },
                        runs = listOf(TextRun(text = "هذه فقرة عربية رقم $idx لاختبار التعديل السريع وحذف الكلمات وإضافة فاصل الصفحات في المستندات الكبيرة.", fontFamily = "Amiri")),
                    )
                }
            )
        }
        runBlocking { app.documentRepository.saveDocument(entity.id, bigDoc, embedFonts = false) }
        vm.openDocument(entity)

        composeTestRule.setContent {
            val st by vm.editorState.collectAsStateWithLifecycle()
            val fonts by vm.allFonts.collectAsStateWithLifecycle()
            WarraqTheme {
                EditorScreen(
                    uiState = st,
                    fonts = fonts,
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
        composeTestRule.waitUntil(timeoutMillis = 5000) {
            vm.editorState.value.document != null
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("editor_edit_fab").performClick()
        composeTestRule.waitForIdle()

        // Rapid delete + insert + page break while async recompute is running
        repeat(5) {
            val flow = vm.editorState.value.pages.firstOrNull()?.segments
                ?.filterIsInstance<com.example.core.docx.DocumentSegment.TextFlow>()
                ?.firstOrNull() ?: return@repeat
            val shortened = flow.combinedText.dropLast(5)
            vm.updateFlowText(flow.key, shortened, TextRange(shortened.length))
        }
        vm.insertPageBreak()
        composeTestRule.waitForIdle()

        // Wait for async recompute delay (140ms)
        Thread.sleep(300)
        composeTestRule.waitForIdle()

        // Clear all text in first flow
        val field = composeTestRule.onAllNodesWithTag("editor_unified_text_field").onFirst()
        field.performTextClearance()
        composeTestRule.waitForIdle()
        vm.insertPageBreak()
        composeTestRule.waitForIdle()

        // Verify zero duplicate block IDs or segment keys across the entire document
        val finalState = vm.editorState.value
        val blockIds = finalState.document!!.blocks.map { it.id }
        org.junit.Assert.assertEquals("Duplicate block IDs found", blockIds.size, blockIds.toSet().size)
        val segKeys = finalState.segments.map { it.key }
        org.junit.Assert.assertEquals("Duplicate segment keys found", segKeys.size, segKeys.toSet().size)
        val pageSegKeys = finalState.pages.flatMap { it.segments }.map { it.key }
        org.junit.Assert.assertEquals("Duplicate page segment keys found", pageSegKeys.size, pageSegKeys.toSet().size)
    }

    @Test
    fun arabicTashkeelWordDeletionAndInsertSheetPageBreakDoNotCrash() {
        val app = ApplicationProvider.getApplicationContext<WarraqApp>()
        val vm = WarraqViewModel(app)
        val (entity, _) = runBlocking {
            app.documentRepository.createFromTemplate(DocumentTemplate.ARTICLE, "Amiri")
        }
        vm.openDocument(entity)

        composeTestRule.setContent {
            val st by vm.editorState.collectAsStateWithLifecycle()
            val fonts by vm.allFonts.collectAsStateWithLifecycle()
            WarraqTheme {
                EditorScreen(
                    uiState = st,
                    fonts = fonts,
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
        composeTestRule.waitUntil(timeoutMillis = 5000) {
            vm.editorState.value.document != null
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("editor_edit_fab").performClick()
        composeTestRule.waitForIdle()

        // Delete words with Arabic tashkeel (diacritics) and mixed Latin/emoji surrogate pairs
        val initialFlow = vm.editorState.value.pages.first().segments
            .filterIsInstance<com.example.core.docx.DocumentSegment.TextFlow>()
            .first()
        val withEmoji = initialFlow.combinedText + " ✍️ اختبار"
        vm.updateFlowText(initialFlow.key, withEmoji, TextRange(withEmoji.length))
        composeTestRule.waitForIdle()

        val afterWordDelete = withEmoji.substringBeforeLast(" ").trimEnd()
        vm.updateFlowText(initialFlow.key, afterWordDelete, TextRange(afterWordDelete.length))
        composeTestRule.waitForIdle()

        // Split paragraph with Enter then merge back with Backspace
        val withNewline = afterWordDelete + "\nسطر جديد"
        vm.updateFlowText(initialFlow.key, withNewline, TextRange(withNewline.length))
        composeTestRule.waitForIdle()
        val mergedBack = withNewline.replace("\nسطر جديد", " سطر جديد")
        vm.updateFlowText(initialFlow.key, mergedBack, TextRange(mergedBack.length))
        composeTestRule.waitForIdle()

        // Open InsertBlockSheet and click "فاصل صفحة" via actual UI node
        composeTestRule.onNodeWithTag("editor_insert_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNode(
            androidx.compose.ui.test.hasText("فاصل صفحة") and androidx.compose.ui.test.hasClickAction()
        ).performClick()
        composeTestRule.waitForIdle()

        val stAfter = vm.editorState.value
        org.junit.Assert.assertTrue(
            "Expected at least one PageBreak block",
            stAfter.document!!.blocks.any { it is DocBlock.PageBreak }
        )
        org.junit.Assert.assertTrue("Expected at least 2 pages after page break", stAfter.pages.size >= 2)
    }
}
