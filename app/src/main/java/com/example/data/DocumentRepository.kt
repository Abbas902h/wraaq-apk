package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.core.docx.DocBlock
import com.example.core.docx.DocumentTemplate
import com.example.core.docx.DocxDocumentModel
import com.example.core.docx.DocxExporter
import com.example.core.docx.DocxParser
import com.example.core.docx.DocxTemplates
import com.example.core.font.FontManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class DocumentRepository(
    private val context: Context,
    private val dao: DocumentDao,
    private val fontManager: FontManager,
) {
    private val docsDir: File = File(context.filesDir, "documents").apply { mkdirs() }
    val exportsDir: File = File(context.cacheDir, "exports").apply { mkdirs() }

    private val prefs = context.getSharedPreferences("warraq_prefs", Context.MODE_PRIVATE)

    val allDocuments: Flow<List<DocumentEntity>> = dao.getAllDocuments()

    suspend fun seedSampleDocumentOnce() = withContext(Dispatchers.IO) {
        if (prefs.getBoolean(KEY_SAMPLE_SEEDED, false)) return@withContext
        val existingCount = dao.countDocuments()
        if (existingCount == 0 && dao.getDocumentById(SAMPLE_DOC_ID) == null) {
            createFromTemplate(
                template = DocumentTemplate.ARTICLE,
                defaultFont = "Amiri",
                fixedId = SAMPLE_DOC_ID,
            )
        }
        prefs.edit().putBoolean(KEY_SAMPLE_SEEDED, true).apply()
    }

    suspend fun createFromTemplate(
        template: DocumentTemplate,
        defaultFont: String = "Cairo",
        fixedId: String? = null,
    ): Pair<DocumentEntity, DocxDocumentModel> = withContext(Dispatchers.IO) {
        val model = DocxTemplates.create(template, defaultFont)
        val id = fixedId ?: "doc_${UUID.randomUUID().toString().take(8)}"
        val fonts = fontManager.getAllFontsSnapshot()
        val bytes = DocxExporter.export(
            doc = model,
            embedCustomFonts = false,
            fontManager = fontManager,
            availableFonts = fonts,
        )
        val file = File(docsDir, "$id.docx")
        file.writeBytes(bytes)
        val entity = model.toEntity(id, file, isImported = false)
        dao.insertOrUpdate(entity)
        entity to model
    }

    private companion object {
        const val KEY_SAMPLE_SEEDED = "sample_article_seeded_v1"
        const val SAMPLE_DOC_ID = "doc_sample_article"
    }

    suspend fun importDocxFromUri(uri: Uri): Result<Pair<DocumentEntity, DocxDocumentModel>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val rawName = resolveFileName(uri) ?: "مستند مستورد.docx"
                val cleanTitle = rawName.substringBeforeLast('.').ifBlank { "مستند مستورد" }
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("تعذّر قراءة ملف DOCX المحدد.")
                require(bytes.isNotEmpty()) { "الملف المحدد فارغ." }
                val model = DocxParser.parse(bytes, cleanTitle)
                val id = "doc_${UUID.randomUUID().toString().take(8)}"
                val file = File(docsDir, "$id.docx")
                file.writeBytes(bytes)
                val entity = model.toEntity(id, file, isImported = true)
                dao.insertOrUpdate(entity)
                entity to model
            }
        }

    suspend fun openDocument(entity: DocumentEntity): Result<DocxDocumentModel> =
        withContext(Dispatchers.IO) {
            runCatching {
                val file = File(entity.filePath)
                require(file.exists()) { "ملف المستند غير موجود على الجهاز." }
                DocxParser.parse(file.readBytes(), entity.title)
            }
        }

    suspend fun saveDocument(
        id: String,
        model: DocxDocumentModel,
        embedFonts: Boolean = true,
    ): Result<DocumentEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val existing = dao.getDocumentById(id)
            val fonts = fontManager.getAllFontsSnapshot()
            val bytes = DocxExporter.export(
                doc = model,
                embedCustomFonts = embedFonts,
                fontManager = fontManager,
                availableFonts = fonts,
            )
            val file = File(docsDir, "$id.docx")
            file.writeBytes(bytes)
            val entity = model.toEntity(id, file, isImported = existing?.isImported ?: false)
            dao.insertOrUpdate(entity)
            entity
        }
    }

    suspend fun deleteDocument(entity: DocumentEntity) = withContext(Dispatchers.IO) {
        File(entity.filePath).delete()
        dao.deleteById(entity.id)
    }

    suspend fun duplicateDocument(entity: DocumentEntity): Result<DocumentEntity> =
        withContext(Dispatchers.IO) {
            runCatching {
                val src = File(entity.filePath)
                require(src.exists()) { "الملف الأصلي غير موجود." }
                val newId = "doc_${UUID.randomUUID().toString().take(8)}"
                val dst = File(docsDir, "$newId.docx")
                src.copyTo(dst, overwrite = true)
                val copy = entity.copy(
                    id = newId,
                    title = "${entity.title} (نسخة)",
                    filePath = dst.absolutePath,
                    lastModifiedAt = System.currentTimeMillis(),
                )
                dao.insertOrUpdate(copy)
                copy
            }
        }

    fun writeTempExport(fileName: String, bytes: ByteArray): File {
        val safeName = fileName.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().ifBlank { "warraq_export" }
        val file = File(exportsDir, safeName)
        file.writeBytes(bytes)
        return file
    }

    private fun DocxDocumentModel.toEntity(
        id: String,
        file: File,
        isImported: Boolean,
    ): DocumentEntity {
        val snippet = blocks.filterIsInstance<DocBlock.Paragraph>()
            .map { it.plainText.trim() }
            .firstOrNull { it.isNotEmpty() }
            ?.take(110)
            .orEmpty()
        return DocumentEntity(
            id = id,
            title = title,
            filePath = file.absolutePath,
            primaryFont = usedFonts.firstOrNull() ?: lastKnownDefaultFont,
            wordCount = wordCount,
            pageSizeLabel = pageSetup.presetLabel,
            isImported = isImported,
            fileSizeBytes = file.length(),
            previewSnippet = snippet,
            lastModifiedAt = System.currentTimeMillis(),
        )
    }

    private fun resolveFileName(uri: Uri): String? {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                return cursor.getString(idx)
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')
    }
}
