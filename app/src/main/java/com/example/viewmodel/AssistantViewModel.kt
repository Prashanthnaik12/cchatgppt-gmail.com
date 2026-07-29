package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AssistantState
import com.example.data.model.CommandEntity
import com.example.data.model.NoteEntity
import com.example.data.model.UserSettings
import com.example.data.model.VoiceShortcutEntity
import com.example.data.repository.AssistantRepository
import com.example.engine.CommandExecutionResult
import com.example.engine.VoiceCommandParser
import com.example.service.TextToSpeechManager
import com.example.service.vosk.ModelDownloadState
import com.example.service.vosk.VoskEngineState
import com.example.service.vosk.VoskModelInfo
import com.example.service.vosk.VoskModelManager
import com.example.service.vosk.VoskSpeechManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AssistantViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = AssistantRepository(application)
    private val parser = VoiceCommandParser(application, repository)
    private val ttsManager = TextToSpeechManager(application)

    val voskModelManager = VoskModelManager(application)
    val voskSpeechManager = VoskSpeechManager(application, voskModelManager)

    val userSettings: StateFlow<UserSettings> = repository.userSettings
    val voskDownloadStates: StateFlow<Map<String, ModelDownloadState>> = voskModelManager.downloadStates
    val voskEngineState: StateFlow<VoskEngineState> = voskSpeechManager.engineState
    val availableVoskModels: List<VoskModelInfo> = voskModelManager.availableModels

    val historyState: StateFlow<List<CommandEntity>> = repository.allHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notesState: StateFlow<List<NoteEntity>> = repository.allNotes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val shortcutsState: StateFlow<List<VoiceShortcutEntity>> = repository.allShortcuts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _assistantState = MutableStateFlow(AssistantState.IDLE)
    val assistantState: StateFlow<AssistantState> = _assistantState.asStateFlow()

    private val _currentSpokenText = MutableStateFlow("")
    val currentSpokenText: StateFlow<String> = _currentSpokenText.asStateFlow()

    private val _lastResult = MutableStateFlow<CommandExecutionResult?>(null)
    val lastResult: StateFlow<CommandExecutionResult?> = _lastResult.asStateFlow()

    private val _audioAmplitude = MutableStateFlow(0f)
    val audioAmplitude: StateFlow<Float> = _audioAmplitude.asStateFlow()

    private val vibrator: Vibrator by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = application.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vibratorManager.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            application.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
    }

    init {
        // Initialize Vosk Speech Engine with user's selected language model
        viewModelScope.launch {
            voskSpeechManager.initialize(userSettings.value.voskModelId)
        }

        // Start amplitude animation loop
        viewModelScope.launch {
            while (true) {
                when (_assistantState.value) {
                    AssistantState.LISTENING -> {
                        _audioAmplitude.value = (0.25f + Math.random().toFloat() * 0.75f)
                    }
                    AssistantState.SPEAKING -> {
                        _audioAmplitude.value = (0.15f + Math.random().toFloat() * 0.5f)
                    }
                    AssistantState.IDLE -> {
                        _audioAmplitude.value = (0.02f + Math.random().toFloat() * 0.08f)
                    }
                    else -> _audioAmplitude.value = 0f
                }
                delay(80)
            }
        }
    }

    fun triggerWakeWord() {
        viewModelScope.launch {
            vibrateBriefly()
            _assistantState.value = AssistantState.WAKE_WORD_DETECTED
            _currentSpokenText.value = "Listening for '${userSettings.value.wakeWord}' command..."

            delay(600)
            _assistantState.value = AssistantState.LISTENING

            if (userSettings.value.voskEnabled) {
                voskSpeechManager.startListening(
                    onPartial = { partial ->
                        if (partial.isNotBlank()) {
                            _currentSpokenText.value = partial
                        }
                    },
                    onFinal = { final ->
                        if (final.isNotBlank()) {
                            processVoiceInput(final)
                        }
                    }
                )
            }
        }
    }

    fun processVoiceInput(input: String) {
        viewModelScope.launch {
            if (input.isBlank()) return@launch

            _currentSpokenText.value = input
            _assistantState.value = AssistantState.PROCESSING

            delay(400) // Realistic offline NLU processing delay

            val result = parser.parseAndExecute(input)
            _lastResult.value = result

            // Log to local Room DB
            repository.logCommand(
                rawText = input,
                category = result.category.name,
                actionSummary = result.summary,
                responseSpeech = result.spokenResponse,
                isSuccess = result.isSuccess
            )

            // TTS Spoken feedback
            if (userSettings.value.voiceFeedbackEnabled && result.spokenResponse.isNotBlank()) {
                _assistantState.value = AssistantState.SPEAKING
                ttsManager.setSpeechRateAndPitch(
                    userSettings.value.voiceSpeed,
                    userSettings.value.voicePitch
                )
                ttsManager.speak(result.spokenResponse) {
                    viewModelScope.launch {
                        _assistantState.value = AssistantState.IDLE
                    }
                }
            } else {
                _assistantState.value = AssistantState.IDLE
            }
        }
    }

    fun speakLastResult() {
        val text = _lastResult.value?.spokenResponse ?: return
        if (text.isNotBlank()) {
            _assistantState.value = AssistantState.SPEAKING
            ttsManager.speak(text) {
                viewModelScope.launch {
                    _assistantState.value = AssistantState.IDLE
                }
            }
        }
    }

    fun cancelListening() {
        ttsManager.stop()
        voskSpeechManager.cancelListening()
        _assistantState.value = AssistantState.IDLE
        _currentSpokenText.value = ""
    }

    // Vosk Language Model Management
    fun downloadVoskModel(modelId: String) {
        viewModelScope.launch {
            voskModelManager.downloadAndInstallModel(modelId)
        }
    }

    fun selectVoskLanguageModel(modelId: String) {
        viewModelScope.launch {
            updateSettings(userSettings.value.copy(voskModelId = modelId))
            voskSpeechManager.initialize(modelId)
        }
    }

    fun deleteVoskModel(modelId: String) {
        viewModelScope.launch {
            voskModelManager.deleteModel(modelId)
            if (userSettings.value.voskModelId == modelId) {
                selectVoskLanguageModel("en-us")
            }
        }
    }

    // Notes
    fun addNote(title: String, content: String, category: String) {
        viewModelScope.launch {
            repository.addNote(title, content, category)
        }
    }

    fun deleteNote(id: Long) {
        viewModelScope.launch {
            repository.deleteNote(id)
        }
    }

    // History
    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
        }
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch {
            repository.deleteHistoryItem(id)
        }
    }

    // Shortcuts
    fun addShortcut(trigger: String, action: String, param: String) {
        viewModelScope.launch {
            repository.addShortcut(trigger, action, param)
        }
    }

    fun deleteShortcut(shortcut: VoiceShortcutEntity) {
        viewModelScope.launch {
            repository.deleteShortcut(shortcut)
        }
    }

    // Settings
    fun updateSettings(settings: UserSettings) {
        repository.updateSettings(settings)
    }

    private fun vibrateBriefly() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(80, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(80)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun onCleared() {
        super.onCleared()
        ttsManager.shutdown()
        voskSpeechManager.release()
    }
}
