package com.example.data.db

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import com.example.data.model.CommandEntity
import com.example.data.model.ContactCacheEntity
import com.example.data.model.NoteEntity
import com.example.data.model.VoiceShortcutEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CommandDao {
    @Query("SELECT * FROM commands_history ORDER BY timestamp DESC LIMIT 100")
    fun getAllCommands(): Flow<List<CommandEntity>>

    @Query("SELECT * FROM commands_history WHERE category = :category ORDER BY timestamp DESC")
    fun getCommandsByCategory(category: String): Flow<List<CommandEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCommand(command: CommandEntity): Long

    @Query("DELETE FROM commands_history")
    suspend fun clearHistory()

    @Query("DELETE FROM commands_history WHERE id = :id")
    suspend fun deleteCommandById(id: Long)
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes ORDER BY isPinned DESC, timestamp DESC")
    fun getAllNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE category = :category ORDER BY timestamp DESC")
    fun getNotesByCategory(category: String): Flow<List<NoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: NoteEntity): Long

    @Update
    suspend fun updateNote(note: NoteEntity)

    @Delete
    suspend fun deleteNote(note: NoteEntity)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteNoteById(id: Long)
}

@Dao
interface ContactDao {
    @Query("SELECT * FROM contacts_cache ORDER BY callCount DESC, lastCalledTimestamp DESC")
    fun getAllContacts(): Flow<List<ContactCacheEntity>>

    @Query("SELECT * FROM contacts_cache WHERE name LIKE '%' || :query || '%' OR relationshipTag LIKE '%' || :query || '%' LIMIT 1")
    suspend fun findContactByNameOrTag(query: String): ContactCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateContact(contact: ContactCacheEntity): Long

    @Query("DELETE FROM contacts_cache WHERE id = :id")
    suspend fun deleteContactById(id: Long)
}

@Dao
interface ShortcutDao {
    @Query("SELECT * FROM voice_shortcuts WHERE isEnabled = 1")
    fun getEnabledShortcuts(): Flow<List<VoiceShortcutEntity>>

    @Query("SELECT * FROM voice_shortcuts WHERE isEnabled = 1")
    suspend fun getEnabledShortcutsList(): List<VoiceShortcutEntity>

    @Query("SELECT * FROM voice_shortcuts ORDER BY id DESC")
    fun getAllShortcuts(): Flow<List<VoiceShortcutEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShortcut(shortcut: VoiceShortcutEntity): Long

    @Delete
    suspend fun deleteShortcut(shortcut: VoiceShortcutEntity)
}

@Database(
    entities = [
        CommandEntity::class,
        NoteEntity::class,
        ContactCacheEntity::class,
        VoiceShortcutEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun commandDao(): CommandDao
    abstract fun noteDao(): NoteDao
    abstract fun contactDao(): ContactDao
    abstract fun shortcutDao(): ShortcutDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "hi_mama_assistant_db"
                ).fallbackToDestructiveMigration().build()
                INSTANCE = instance
                instance
            }
        }
    }
}
