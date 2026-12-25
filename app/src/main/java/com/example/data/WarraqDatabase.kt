package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "custom_fonts")
data class CustomFontEntity(
    @PrimaryKey val id: String,
    val familyName: String,
    val displayName: String,
    val originalFormat: String,
    val sfntFilePath: String,
    val supportsArabic: Boolean,
    val isBold: Boolean,
    val isItalic: Boolean,
    val fileSizeBytes: Long,
    val addedAt: Long,
)

@Entity(tableName = "documents")
data class DocumentEntity(
    @PrimaryKey val id: String,
    val title: String,
    val filePath: String,
    val primaryFont: String,
    val wordCount: Int,
    val pageSizeLabel: String,
    val isImported: Boolean,
    val fileSizeBytes: Long,
    val previewSnippet: String,
    val lastModifiedAt: Long,
)

@Dao
interface FontDao {
    @Query("SELECT * FROM custom_fonts ORDER BY addedAt DESC")
    fun getAllFonts(): Flow<List<CustomFontEntity>>

    @Query("SELECT * FROM custom_fonts ORDER BY addedAt DESC")
    suspend fun getAllFontsSnapshot(): List<CustomFontEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFont(font: CustomFontEntity)

    @Query("DELETE FROM custom_fonts WHERE id = :id")
    suspend fun deleteFontById(id: String)
}

@Dao
interface DocumentDao {
    @Query("SELECT * FROM documents ORDER BY lastModifiedAt DESC")
    fun getAllDocuments(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE id = :id LIMIT 1")
    suspend fun getDocumentById(id: String): DocumentEntity?

    @Query("SELECT COUNT(*) FROM documents")
    suspend fun countDocuments(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(doc: DocumentEntity)

    @Query("DELETE FROM documents WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Database(
    entities = [CustomFontEntity::class, DocumentEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class WarraqDatabase : RoomDatabase() {
    abstract fun fontDao(): FontDao
    abstract fun documentDao(): DocumentDao

    companion object {
        @Volatile
        private var instance: WarraqDatabase? = null

        fun getInstance(context: Context): WarraqDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    WarraqDatabase::class.java,
                    "warraq_local.db",
                ).build().also { instance = it }
            }
        }
    }
}
