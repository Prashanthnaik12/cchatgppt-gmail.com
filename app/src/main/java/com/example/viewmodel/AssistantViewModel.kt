package com.example.viewmodel

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.content.ContextCompat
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
import com.example.service.AndroidSpeechRecognizerManager
import com.example.service.TextToSpeechManager
import com.example.service.VoiceAssistantService
import com.example.service.vosk.ModelDownloadState
import com.example.service.vosk.VoskEngineState
import com.example.service.vosk.VoskModelInfo
import com.example.service.vosk.VoskModelManager
import com.example.service.vosk.VoskSpeechManager
import kotlinx.coroutines.Job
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
    private val androidSpeechManager = AndroidSpeechRecognizerManager(application)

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

    private val _statusNotice = MutableStateFlow<String?>(null)
    val statusNotice: StateFlow<String?> = _statusNotice.asStateFlow()

    private val _lastResult = MutableStateFlow<CommandExecutionResult?>(null)
    val lastResult: StateFlow<CommandExecutionResult?> = _lastResult.asStateFlow()

    private val _audioAmplitude = MutableStateFlow(0f)
    val audioAmplitude: StateFlow<Float> = _audioAmplitude.asStateFlow()

    private var activeListeningJob: Job? = null
    private var amplitudeAnimationJob: Job? = null
    private var usingLiveRms = false

    private val vibrator: Vibrator? by lazy {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager = application.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vibratorManager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                application.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        } catch (e: Exception) {
            null
        }
    }

    init {
        // Safely check if the user's selected Vosk model is installed on disk before loading native library
        viewModelScope.launch {
            voskSpeechManager.initialize(userSettings.value.voskModelId)
        }
    }

    private fun startAmplitudeAnimation(forSpeaking: Boolean) {
        amplitudeAnimationJob?.cancel()
        amplitudeAnimationJob = viewModelScope.launch {
            while (_assistantState.value == AssistantState.LISTENING || _assistantState.value == AssistantState.SPEAKING) {
                if (!usingLiveRms || forSpeaking) {
                    _audioAmplitude.value = if (forSpeaking) {
                        0.15f + Math.random().toFloat() * 0.45f
                    } else {
                        0.25f + Math.random().toFloat() * 0.55f
                    }
                }
                delay(90)
            }
            _audioAmplitude.value = 0f
        }
    }

    private fun stopAmplitudeAnimation() {
        amplitudeAnimationJob?.cancel()
        amplitudeAnimationJob = null
        _audioAmplitude.value = 0f
    }

    fun hasRecordAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            getApplication(),
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun isSystemSpeechAvailable(): Boolean = androidSpeechManager.isAvailable()

    fun setStatusNotice(message: String?) {
        _statusNotice.value = message
    }

    fun triggerWakeWord() {
        val app = getApplication<Application>()
        if (!hasRecordAudioPermission()) {
            _statusNotice.value = "Microphone permission is required to listen. Please allow microphone access."
            _assistantState.value = AssistantState.IDLE
            return
        }

        activeListeningJob?.cancel()
        activeListeningJob = viewModelScope.launch {
            _statusNotice.value = null
            ttsManager.stop()
            voskSpeechManager.cancelListening()
            androidSpeechManager.cancel()

            vibrateBriefly()
            _assistantState.value = AssistantState.WAKE_WORD_DETECTED
            _currentSpokenText.value = ""

            delay(300)
            _assistantState.value = AssistantState.LISTENING

            // Start microphone foreground service only while actively listening
            VoiceAssistantService.startIfPermitted(app, "Hi Mama is listening...")

            val settings = userSettings.value
            val voskStarted = if (settings.voskEnabled && voskSpeechManager.isReadyToListen()) {
                usingLiveRms = false
                voskSpeechManager.startListening(
                    onPartial = { partial ->
                        if (partial.isNotBlank()) {
                            _currentSpokenText.value = partial
                        }
                    },
                    onFinal = { final ->
                        VoiceAssistantService.stop(app)
                        if (final.isNotBlank()) {
                            processVoiceInput(final)
                        } else {
                            _assistantState.value = AssistantState.IDLE
                        }
                    },
                    onError = { errorMsg ->
                        VoiceAssistantService.stop(app)
                        _statusNotice.value = errorMsg
                        _assistantState.value = AssistantState.IDLE
                    }
                )
            } else {
                false
            }

            if (!voskStarted) {
                val modelInfo = voskModelManager.getModelInfo(settings.voskModelId)
                val localeTag = modelInfo?.localeTag ?: "en-US"
                usingLiveRms = true
                androidSpeechManager.startListening(
                    localeTag = localeTag,
                    preferOffline = settings.offlineOnlyMode,
                    onPartial = { partial ->
                        _currentSpokenText.value = partial
                    },
                    onFinal = { final ->
                        usingLiveRms = false
                        VoiceAssistantService.stop(app)
                        processVoiceInput(final)
                    },
                    onRmsChanged = { rms ->
                        _audioAmplitude.value = rms
                    },
                    onError = { errorMsg ->
                        usingLiveRms = false
                        VoiceAssistantService.stop(app)
                        _statusNotice.value = errorMsg
                        _assistantState.value = AssistantState.IDLE
                    }
                )
            }
        }
    }

    fun processVoiceInput(input: String) {
        viewModelScope.launch {
            if (input.isBlank()) return@launch

            val app = getApplication<Application>()
            VoiceAssistantService.stop(app)
            usingLiveRms = false
            _statusNotice.value = null
            _currentSpokenText.value = input
            _assistantState.value = AssistantState.PROCESSING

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

            // TTS Spoken feedback (guaranteed to reset to IDLE even if TTS is unavailable)
            if (userSettings.value.voiceFeedbackEnabled && result.spokenResponse.isNotBlank()) {
                _assistantState.value = AssistantState.SPEAKING
                val localeTag = voskModelManager.getModelInfo(userSettings.value.voskModelId)?.localeTag ?: "en-US"
                ttsManager.setLanguage(localeTag)
                ttsManager.setSpeechRateAndPitch(
                    userSettings.value.voiceSpeed,
                    userSettings.value.voicePitch
                )
                ttsManager.speak(result.spokenResponse) {
                    viewModelScope.launch {
                        if (_assistantState.value == AssistantState.SPEAKING) {
                            _assistantState.value = AssistantState.IDLE
                        }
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
            ttsManager.setSpeechRateAndPitch(
                userSettings.value.voiceSpeed,
                userSettings.value.voicePitch
            )
            ttsManager.speak(text) {
                viewModelScope.launch {
                    if (_assistantState.value == AssistantState.SPEAKING) {
                        _assistantState.value = AssistantState.IDLE
                    }
                }
            }
        }
    }

    fun cancelListening() {
        activeListeningJob?.cancel()
        usingLiveRms = false
        ttsManager.stop()
        voskSpeechManager.cancelListening()
        androidSpeechManager.cancel()
        VoiceAssistantService.stop(getApplication())
        _assistantState.value = AssistantState.IDLE
        _currentSpokenText.value = ""
    }

    // Vosk Language Model Management
    fun downloadVoskModel(modelId: String) {
        viewModelScope.launch {
            val success = voskModelManager.downloadAndInstallModel(modelId)
            if (success && userSettings.value.voskModelId == modelId) {
                voskSpeechManager.initialize(modelId)
            }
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
                voskSpeechManager.initialize(modelId)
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
            val vib = vibrator ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createOneShot(60, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(60)
            }
        } catch (e: Exception) {
            // Ignore vibration failures on devices/emulators without vibrator hardware
        }
    }

    override fun onCleared() {
        super.onCleared()
        activeListeningJob?.cancel()
        stopAmplitudeAnimation()
        ttsManager.shutdown()
        voskSpeechManager.release()
        androidSpeechManager.release()
        parser.release()
        VoiceAssistantService.stop(getApplication())
    }
}
