package com.example.service.vosk

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import java.io.File

sealed class VoskEngineState {
    object Uninitialized : VoskEngineState()
    data class ModelNotDownloaded(val modelId: String) : VoskEngineState()
    object LoadingModel : VoskEngineState()
    data class Ready(val modelId: String) : VoskEngineState()
    data class Listening(val modelId: String) : VoskEngineState()
    data class Error(val message: String) : VoskEngineState()
}

class VoskSpeechManager(
    private val context: Context,
    private val modelManager: VoskModelManager
) : RecognitionListener {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var voskModel: Model? = null
    private var voskRecognizer: Recognizer? = null
    private var speechService: SpeechService? = null

    private val _engineState = MutableStateFlow<VoskEngineState>(VoskEngineState.Uninitialized)
    val engineState: StateFlow<VoskEngineState> = _engineState.asStateFlow()

    private val _partialResultText = MutableStateFlow("")
    val partialResultText: StateFlow<String> = _partialResultText.asStateFlow()

    private val _lastRecognizedText = MutableStateFlow("")
    val lastRecognizedText: StateFlow<String> = _lastRecognizedText.asStateFlow()

    private var onFinalResultCallback: ((String) -> Unit)? = null
    private var onPartialResultCallback: ((String) -> Unit)? = null
    private var onErrorCallback: ((String) -> Unit)? = null

    private var currentLoadedModelId: String = "en-us"

    fun isReadyToListen(): Boolean = voskModel != null && voskRecognizer != null

    fun initialize(
        modelId: String = "en-us",
        onComplete: (Boolean) -> Unit = {}
    ) {
        scope.launch {
            currentLoadedModelId = modelId
            val modelRoot = modelManager.resolveModelRootDir(modelId)

            if (modelRoot == null) {
                releaseNativeResources()
                withContext(Dispatchers.Main) {
                    _engineState.value = VoskEngineState.ModelNotDownloaded(modelId)
                    onComplete(false)
                }
                return@launch
            }

            withContext(Dispatchers.Main) {
                _engineState.value = VoskEngineState.LoadingModel
            }

            val success = loadModelFromDir(modelRoot, modelId)
            withContext(Dispatchers.Main) {
                if (success) {
                    _engineState.value = VoskEngineState.Ready(modelId)
                    onComplete(true)
                } else {
                    _engineState.value = VoskEngineState.Error("Vosk native engine unavailable on this device")
                    onComplete(false)
                }
            }
        }
    }

    private fun loadModelFromDir(modelRoot: File, modelId: String): Boolean {
        return try {
            releaseNativeResources()
            // Only load Model and Recognizer here; defer SpeechService (AudioRecord) until
            // startListening() when RECORD_AUDIO permission is verified.
            voskModel = Model(modelRoot.absolutePath)
            voskRecognizer = Recognizer(voskModel, SAMPLE_RATE)
            Log.d(TAG, "Successfully loaded Vosk Model for $modelId from ${modelRoot.absolutePath}")
            true
        } catch (e: Throwable) {
            Log.e(TAG, "Error initializing Vosk native model: ${e.message}", e)
            releaseNativeResources()
            false
        }
    }

    /**
     * Attempts to start Vosk offline speech recognition.
     * Returns true if Vosk started capturing audio, or false if unavailable (so caller can use fallback STT).
     */
    fun startListening(
        onPartial: (String) -> Unit = {},
        onFinal: (String) -> Unit = {},
        onError: (String) -> Unit = {}
    ): Boolean {
        val hasAudioPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasAudioPermission) {
            Log.w(TAG, "Cannot start Vosk listening without RECORD_AUDIO permission")
            return false
        }

        val recognizer = voskRecognizer ?: return false

        this.onPartialResultCallback = onPartial
        this.onFinalResultCallback = onFinal
        this.onErrorCallback = onError
        _partialResultText.value = ""

        return try {
            stopSpeechServiceOnly()
            recognizer.reset()
            val service = SpeechService(recognizer, SAMPLE_RATE)
            speechService = service
            service.startListening(this)
            _engineState.value = VoskEngineState.Listening(currentLoadedModelId)
            Log.d(TAG, "Vosk SpeechService listening started")
            true
        } catch (e: Throwable) {
            Log.e(TAG, "Error starting Vosk SpeechService: ${e.message}", e)
            stopSpeechServiceOnly()
            false
        }
    }

    fun stopListening() {
        stopSpeechServiceOnly()
        if (_engineState.value is VoskEngineState.Listening) {
            _engineState.value = if (isReadyToListen()) {
                VoskEngineState.Ready(currentLoadedModelId)
            } else {
                VoskEngineState.ModelNotDownloaded(currentLoadedModelId)
            }
        }
    }

    fun cancelListening() {
        try {
            speechService?.cancel()
        } catch (e: Exception) {
            Log.w(TAG, "Error cancelling Vosk service: ${e.message}")
        }
        stopSpeechServiceOnly()
        _partialResultText.value = ""
        if (isReadyToListen()) {
            _engineState.value = VoskEngineState.Ready(currentLoadedModelId)
        }
    }

    override fun onPartialResult(hypothesis: String?) {
        if (hypothesis == null) return
        try {
            val json = JSONObject(hypothesis)
            val partial = json.optString("partial", "").trim()
            if (partial.isNotBlank()) {
                _partialResultText.value = partial
                onPartialResultCallback?.invoke(partial)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed parsing Vosk partial result: ${e.message}")
        }
    }

    override fun onResult(hypothesis: String?) {
        processFinalText(hypothesis)
    }

    override fun onFinalResult(hypothesis: String?) {
        processFinalText(hypothesis)
    }

    private fun processFinalText(hypothesis: String?) {
        if (hypothesis == null) return
        try {
            val json = JSONObject(hypothesis)
            val text = json.optString("text", "").trim()
            if (text.isNotBlank()) {
                _lastRecognizedText.value = text
                _partialResultText.value = text
                stopListening()
                onFinalResultCallback?.invoke(text)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed parsing Vosk final result: ${e.message}")
        }
    }

    override fun onError(exception: java.lang.Exception?) {
        val message = exception?.message ?: "Vosk speech recognition error"
        Log.e(TAG, "Vosk Recognition error: $message")
        stopSpeechServiceOnly()
        _engineState.value = VoskEngineState.Error(message)
        onErrorCallback?.invoke(message)
    }

    override fun onTimeout() {
        stopListening()
        onErrorCallback?.invoke("Listening timed out")
    }

    private fun stopSpeechServiceOnly() {
        try {
            speechService?.stop()
            speechService?.shutdown()
        } catch (e: Exception) {
            Log.w(TAG, "Error shutting down SpeechService: ${e.message}")
        } finally {
            speechService = null
        }
    }

    private fun releaseNativeResources() {
        stopSpeechServiceOnly()
        try {
            voskRecognizer?.close()
        } catch (e: Exception) {
            Log.w(TAG, "Error closing Vosk recognizer: ${e.message}")
        } finally {
            voskRecognizer = null
        }
        try {
            voskModel?.close()
        } catch (e: Exception) {
            Log.w(TAG, "Error closing Vosk model: ${e.message}")
        } finally {
            voskModel = null
        }
    }

    fun release() {
        releaseNativeResources()
        scope.cancel()
    }

    companion object {
        private const val TAG = "VoskSpeechManager"
        private const val SAMPLE_RATE = 16000.0f
    }
}
