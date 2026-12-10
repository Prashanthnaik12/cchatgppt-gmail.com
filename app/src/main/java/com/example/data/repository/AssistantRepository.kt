package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.data.db.AppDatabase
import com.example.data.model.CommandEntity
import com.example.data.model.ContactCacheEntity
import com.example.data.model.NoteEntity
import com.example.data.model.UserSettings
import com.example.data.model.VoiceShortcutEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AssistantRepository(private val context: Context) {
    private val db = AppDatabase.getDatabase(context)
    private val commandDao = db.commandDao()
    private val noteDao = db.noteDao()
    private val contactDao = db.contactDao()
    private val shortcutDao = db.shortcutDao()

    private val prefs: SharedPreferences = context.getSharedPreferences("hi_mama_prefs", Context.MODE_PRIVATE)

    private val _userSettings = MutableStateFlow(loadSettings())
    val userSettings: StateFlow<UserSettings> = _userSettings.asStateFlow()

    // History
    val allHistory: Flow<List<CommandEntity>> = commandDao.getAllCommands()

    suspend fun logCommand(
        rawText: String,
        category: String,
        actionSummary: String,
        responseSpeech: String,
        isSuccess: Boolean
    ) {
        val entity = CommandEntity(
            rawText = rawText,
            category = category,
            actionSummary = actionSummary,
            responseSpeech = responseSpeech,
            isSuccess = isSuccess
        )
        commandDao.insertCommand(entity)
    }

    suspend fun clearHistory() = commandDao.clearHistory()
    suspend fun deleteHistoryItem(id: Long) = commandDao.deleteCommandById(id)

    // Notes
    val allNotes: Flow<List<NoteEntity>> = noteDao.getAllNotes()

    suspend fun addNote(title: String, content: String, category: String = "General Note"): Long {
        return noteDao.insertNote(NoteEntity(title = title, content = content, category = category))
    }

    suspend fun updateNote(note: NoteEntity) = noteDao.updateNote(note)
    suspend fun deleteNote(id: Long) = noteDao.deleteNoteById(id)

    // Contacts
    val allContacts: Flow<List<ContactCacheEntity>> = contactDao.getAllContacts()

    suspend fun findContact(query: String): ContactCacheEntity? = contactDao.findContactByNameOrTag(query)

    suspend fun saveContact(name: String, phoneNumber: String, tag: String = "") {
        contactDao.insertOrUpdateContact(ContactCacheEntity(name = name, phoneNumber = phoneNumber, relationshipTag = tag))
    }

    // Shortcuts
    val enabledShortcuts: Flow<List<VoiceShortcutEntity>> = shortcutDao.getEnabledShortcuts()
    val allShortcuts: Flow<List<VoiceShortcutEntity>> = shortcutDao.getAllShortcuts()

    suspend fun getEnabledShortcutsList(): List<VoiceShortcutEntity> = shortcutDao.getEnabledShortcutsList()

    suspend fun addShortcut(triggerPhrase: String, actionType: String, parameter: String) {
        shortcutDao.insertShortcut(VoiceShortcutEntity(triggerPhrase = triggerPhrase, actionType = actionType, actionParameter = parameter))
    }

    suspend fun deleteShortcut(shortcut: VoiceShortcutEntity) = shortcutDao.deleteShortcut(shortcut)

    // Settings
    private fun loadSettings(): UserSettings {
        return UserSettings(
            wakeWord = prefs.getString("wake_word", "Hi Mama") ?: "Hi Mama",
            wakeWordSensitivity = prefs.getFloat("wake_sensitivity", 0.7f),
            voiceFeedbackEnabled = prefs.getBoolean("voice_feedback", true),
            voiceSpeed = prefs.getFloat("voice_speed", 1.0f),
            voicePitch = prefs.getFloat("voice_pitch", 1.0f),
            offlineOnlyMode = prefs.getBoolean("offline_only", true),
            autoStartOnBoot = prefs.getBoolean("auto_boot", true),
            language = prefs.getString("language", "English") ?: "English",
            darkTheme = prefs.getBoolean("dark_theme", true),
            emergencyContactName = prefs.getString("emergency_name", "Mom") ?: "Mom",
            emergencyContactNumber = prefs.getString("emergency_number", "911") ?: "911",
            voskModelId = prefs.getString("vosk_model_id", "en-us") ?: "en-us",
            voskEnabled = prefs.getBoolean("vosk_enabled", true)
        )
    }

    fun updateSettings(newSettings: UserSettings) {
        prefs.edit().apply {
            putString("wake_word", newSettings.wakeWord)
            putFloat("wake_sensitivity", newSettings.wakeWordSensitivity)
            putBoolean("voice_feedback", newSettings.voiceFeedbackEnabled)
            putFloat("voice_speed", newSettings.voiceSpeed)
            putFloat("voice_pitch", newSettings.voicePitch)
            putBoolean("offline_only", newSettings.offlineOnlyMode)
            putBoolean("auto_boot", newSettings.autoStartOnBoot)
            putString("language", newSettings.language)
            putBoolean("dark_theme", newSettings.darkTheme)
            putString("emergency_name", newSettings.emergencyContactName)
            putString("emergency_number", newSettings.emergencyContactNumber)
            putString("vosk_model_id", newSettings.voskModelId)
            putBoolean("vosk_enabled", newSettings.voskEnabled)
            apply()
        }
        _userSettings.value = newSettings
    }
}
