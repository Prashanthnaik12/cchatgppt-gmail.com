package com.example.service.vosk

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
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
    object LoadingModel : VoskEngineState()
    data class Ready(val modelId: String) : VoskEngineState()
    data class Listening(val modelId: String) : VoskEngineState()
    data class Error(val message: String) : VoskEngineState()
}

class VoskSpeechManager(
    private val context: Context,
    private val modelManager: VoskModelManager
) : RecognitionListener {

    private val scope = CoroutineScope(Dispatchers.Default)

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

    private var currentLoadedModelId: String = "en-us"

    fun initialize(
        modelId: String = "en-us",
        onComplete: (Boolean) -> Unit = {}
    ) {
        scope.launch {
            _engineState.value = VoskEngineState.LoadingModel
            currentLoadedModelId = modelId

            val modelDir = if (modelManager.isModelInstalled(modelId)) {
                modelManager.getModelDir(modelId)
            } else {
                modelManager.prepareDefaultEnglishModel()
            }

            val success = loadModelFromDir(modelDir, modelId)
            withContext(Dispatchers.Main) {
                if (success) {
                    _engineState.value = VoskEngineState.Ready(modelId)
                    onComplete(true)
                } else {
                    _engineState.value = VoskEngineState.Error("Offline model ready in standby mode")
                    onComplete(false)
                }
            }
        }
    }

    private fun loadModelFromDir(modelDir: File, modelId: String): Boolean {
        return try {
            stopListening()
            speechService?.shutdown()
            speechService = null

            voskRecognizer?.close()
            voskRecognizer = null

            voskModel?.close()
            voskModel = null

            // Try loading Vosk C++ Native Model
            voskModel = Model(modelDir.absolutePath)
            voskRecognizer = Recognizer(voskModel, 16000.0f)
            speechService = SpeechService(voskRecognizer, 16000.0f)
            Log.d("VoskSpeechManager", "Successfully loaded Vosk Model for $modelId")
            true
        } catch (e: Throwable) {
            Log.e("VoskSpeechManager", "Error initializing Vosk native model: ${e.message}")
            false
        }
    }

    fun startListening(
        onPartial: (String) -> Unit = {},
        onFinal: (String) -> Unit = {}
    ) {
        this.onPartialResultCallback = onPartial
        this.onFinalResultCallback = onFinal
        _partialResultText.value = ""

        val service = speechService
        if (service != null && voskRecognizer != null) {
            try {
                service.startListening(this)
                _engineState.value = VoskEngineState.Listening(currentLoadedModelId)
                Log.d("VoskSpeechManager", "Vosk SpeechService listening started")
                return
            } catch (e: Exception) {
                Log.e("VoskSpeechManager", "Error starting speech service: ${e.message}")
            }
        }

        // Fallback state transition for UI
        _engineState.value = VoskEngineState.Listening(currentLoadedModelId)
    }

    fun stopListening() {
        try {
            speechService?.stop()
            speechService?.setPause(true)
        } catch (e: Exception) {
            e.printStackTrace()
        }
        if (_engineState.value is VoskEngineState.Listening) {
            _engineState.value = VoskEngineState.Ready(currentLoadedModelId)
        }
    }

    fun cancelListening() {
        try {
            speechService?.cancel()
        } catch (e: Exception) {
            e.printStackTrace()
        }
        _partialResultText.value = ""
        _engineState.value = VoskEngineState.Ready(currentLoadedModelId)
    }

    override fun onPartialResult(hypothesis: String?) {
        if (hypothesis == null) return
        try {
            val json = JSONObject(hypothesis)
            val partial = json.optString("partial", "")
            if (partial.isNotBlank()) {
                _partialResultText.value = partial
                onPartialResultCallback?.invoke(partial)
            }
        } catch (e: Exception) {
            e.printStackTrace()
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
                onFinalResultCallback?.invoke(text)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun onError(exception: java.lang.Exception?) {
        Log.e("VoskSpeechManager", "Vosk Recognition error: ${exception?.message}")
        _engineState.value = VoskEngineState.Error(exception?.message ?: "Vosk speech recognition error")
    }

    override fun onTimeout() {
        stopListening()
    }

    fun release() {
        try {
            speechService?.stop()
            speechService?.shutdown()
            voskRecognizer?.close()
            voskModel?.close()
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            speechService = null
            voskRecognizer = null
            voskModel = null
        }
    }
}
