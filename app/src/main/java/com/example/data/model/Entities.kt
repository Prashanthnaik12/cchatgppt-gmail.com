package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "commands_history")
data class CommandEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val rawText: String,
    val category: String,
    val actionSummary: String,
    val responseSpeech: String,
    val isSuccess: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val content: String,
    val category: String = "General Note", // General Note, Shopping List, Remember
    val isPinned: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "contacts_cache")
data class ContactCacheEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phoneNumber: String,
    val relationshipTag: String = "", // Dad, Mom, Wife, Boss, Office
    val callCount: Int = 0,
    val lastCalledTimestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "voice_shortcuts")
data class VoiceShortcutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val triggerPhrase: String,
    val actionType: String, // OPEN_APP, CALL, FLASH_LIGHT, MUSIC_PLAY, SET_BRIGHTNESS, SOS
    val actionParameter: String,
    val isEnabled: Boolean = true
)

data class UserSettings(
    val wakeWord: String = "Hi Mama",
    val wakeWordSensitivity: Float = 0.7f,
    val voiceFeedbackEnabled: Boolean = true,
    val voiceSpeed: Float = 1.0f,
    val voicePitch: Float = 1.0f,
    val offlineOnlyMode: Boolean = true,
    val autoStartOnBoot: Boolean = true,
    val language: String = "English",
    val darkTheme: Boolean = true,
    val emergencyContactName: String = "",
    val emergencyContactNumber: String = "",
    val voskModelId: String = "en-us",
    val voskEnabled: Boolean = true
)

enum class AssistantState {
    IDLE,               // Standing by, listening for "Hi Mama"
    WAKE_WORD_DETECTED, // Wake word recognized! Play chime & haptic
    LISTENING,          // Receiving active speech command
    PROCESSING,         // Parsing command offline
    SPEAKING            // TTS voice response feedback
}

enum class CommandCategory(val label: String, val iconName: String) {
    MUSIC("Music", "MusicNote"),
    CALL("Phone Call", "Call"),
    SMS("SMS Message", "Message"),
    WHATSAPP("WhatsApp", "Chat"),
    NAVIGATION("Navigation", "Map"),
    ALARM("Alarm", "Alarm"),
    TIMER("Timer", "Timer"),
    FLASHLIGHT("Flashlight", "FlashlightOn"),
    BLUETOOTH("Bluetooth", "Bluetooth"),
    WIFI("Wi-Fi", "Wifi"),
    BRIGHTNESS("Brightness", "BrightnessHigh"),
    BATTERY("Battery", "BatteryFull"),
    TIME_DATE("Time & Date", "Schedule"),
    WEATHER("Weather", "WbSunny"),
    CAMERA("Camera", "PhotoCamera"),
    CALCULATOR("Calculator", "Calculate"),
    NOTES("Notes", "EditNote"),
    CALENDAR("Calendar", "CalendarToday"),
    DEVICE_CONTROL("Device Controls", "Settings"),
    LAUNCH_APP("App Launcher", "Apps"),
    AI_CHAT("Offline AI Chat", "SmartToy"),
    EMERGENCY("Emergency SOS", "Warning"),
    SMART_CONVERSATION("Smart Conversation", "RecordVoiceOver")
}
