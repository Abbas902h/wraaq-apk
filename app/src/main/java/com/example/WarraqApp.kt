package com.example

import android.app.Application
import com.example.core.font.FontManager
import com.example.data.DocumentRepository
import com.example.data.WarraqDatabase
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

class WarraqApp : Application() {
    lateinit var database: WarraqDatabase
        private set
    lateinit var fontManager: FontManager
        private set
    lateinit var documentRepository: DocumentRepository
        private set

    override fun onCreate() {
        super.onCreate()
        installCrashRecorder()
        database = WarraqDatabase.getInstance(this)
        fontManager = FontManager(this, database)
        documentRepository = DocumentRepository(this, database.documentDao(), fontManager)
    }

    private fun installCrashRecorder() {
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                val report = buildString {
                    appendLine("Thread: ${thread.name}")
                    appendLine(throwable::class.java.name + ": " + (throwable.message ?: ""))
                    appendLine()
                    append(sw.toString().take(3500))
                }
                File(filesDir, CRASH_LOG_FILE).writeText(report, Charsets.UTF_8)
            }
            defaultHandler?.uncaughtException(thread, throwable)
        }
    }

    fun consumeLastCrashReport(): String? {
        return runCatching {
            val f = File(filesDir, CRASH_LOG_FILE)
            if (f.exists()) {
                val text = f.readText(Charsets.UTF_8).takeIf { it.isNotBlank() }
                f.delete()
                text
            } else null
        }.getOrNull()
    }

    companion object {
        const val CRASH_LOG_FILE = "last_crash.txt"
    }
}
