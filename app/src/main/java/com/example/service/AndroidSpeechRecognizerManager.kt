package com.example.service

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.core.content.ContextCompat

/**
 * Fallback speech recognizer backed by Android's built-in SpeechRecognizer API.
 * All SpeechRecognizer calls are marshaled onto the main thread as required by Android.
 */
class AndroidSpeechRecognizerManager(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var isListening = false

    fun isAvailable(): Boolean {
        return try {
            SpeechRecognizer.isRecognitionAvailable(context)
        } catch (e: Exception) {
            Log.w(TAG, "Failed checking SpeechRecognizer availability: ${e.message}")
            false
        }
    }

    fun startListening(
        localeTag: String = "en-US",
        preferOffline: Boolean = true,
        onPartial: (String) -> Unit,
        onFinal: (String) -> Unit,
        onRmsChanged: (Float) -> Unit,
        onError: (String) -> Unit
    ) {
        val hasAudioPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasAudioPermission) {
            onError("Microphone permission is required to listen.")
            return
        }

        if (!isAvailable()) {
            onError("On-device speech service not available. Download a Vosk model in Settings or type a command below.")
            return
        }

        mainHandler.post {
            try {
                destroyInternal()
                val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
                speechRecognizer = recognizer

                recognizer.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        isListening = true
                    }

                    override fun onBeginningOfSpeech() {}

                    override fun onRmsChanged(rmsdB: Float) {
                        // Normalize typical speech RMS range (-2 dB to 10 dB) into 0f..1f
                        val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.05f, 1.0f)
                        onRmsChanged(normalized)
                    }

                    override fun onBufferReceived(buffer: ByteArray?) {}

                    override fun onEndOfSpeech() {
                        isListening = false
                    }

                    override fun onError(error: Int) {
                        isListening = false
                        val message = mapErrorMessage(error)
                        Log.w(TAG, "SpeechRecognizer error ($error): $message")
                        destroyInternal()
                        onError(message)
                    }

                    override fun onResults(results: Bundle?) {
                        isListening = false
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val text = matches?.firstOrNull()?.trim().orEmpty()
                        destroyInternal()
                        if (text.isNotBlank()) {
                            onFinal(text)
                        } else {
                            onError("Didn't catch that. Tap the mic to try again.")
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val partial = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            ?.trim()
                            .orEmpty()
                        if (partial.isNotBlank()) {
                            onPartial(partial)
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, preferOffline)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                }

                recognizer.startListening(intent)
            } catch (e: Exception) {
                isListening = false
                Log.e(TAG, "Failed starting Android SpeechRecognizer: ${e.message}", e)
                destroyInternal()
                onError("Unable to start speech recognition: ${e.localizedMessage ?: "unknown error"}")
            }
        }
    }

    fun cancel() {
        mainHandler.post {
            try {
                if (isListening) {
                    speechRecognizer?.cancel()
                }
            } catch (e: Exception) {
                Log.w(TAG, "Error cancelling SpeechRecognizer: ${e.message}")
            } finally {
                isListening = false
                destroyInternal()
            }
        }
    }

    fun release() {
        cancel()
    }

    private fun destroyInternal() {
        try {
            speechRecognizer?.destroy()
        } catch (e: Exception) {
            Log.w(TAG, "Error destroying SpeechRecognizer: ${e.message}")
        } finally {
            speechRecognizer = null
        }
    }

    private fun mapErrorMessage(error: Int): String = when (error) {
        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error. Check microphone access."
        SpeechRecognizer.ERROR_CLIENT -> "Voice recognition cancelled."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
        SpeechRecognizer.ERROR_NETWORK,
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Offline speech pack unavailable. Download a Vosk model in Settings."
        SpeechRecognizer.ERROR_NO_MATCH -> "No speech recognized. Tap the mic and try again."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy. Please wait a moment."
        SpeechRecognizer.ERROR_SERVER -> "Speech recognition service error."
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected. Tap the mic to speak."
        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> "Selected language is unavailable offline. Download a Vosk model in Settings."
        else -> "Speech recognition unavailable. Try typing a command below."
    }

    companion object {
        private const val TAG = "AndroidSpeechFallback"
    }
}
