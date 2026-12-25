package com.example

import android.app.Application
import com.example.core.font.FontManager
import com.example.data.DocumentRepository
import com.example.data.WarraqDatabase

class WarraqApp : Application() {
    lateinit var database: WarraqDatabase
        private set
    lateinit var fontManager: FontManager
        private set
    lateinit var documentRepository: DocumentRepository
        private set

    override fun onCreate() {
        super.onCreate()
        database = WarraqDatabase.getInstance(this)
        fontManager = FontManager(this, database)
        documentRepository = DocumentRepository(this, database.documentDao(), fontManager)
    }
}
