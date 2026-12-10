package com.example.service

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

class TextToSpeechManager(context: Context) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    @Volatile
    private var isInitialized = false
    private val utteranceCounter = AtomicLong(0L)
    private val callbacks = ConcurrentHashMap<String, () -> Unit>()

    init {
        try {
            tts = TextToSpeech(context.applicationContext, this)
        } catch (e: Exception) {
            Log.e(TAG, "Failed creating TextToSpeech engine: ${e.message}", e)
            isInitialized = false
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts?.setLanguage(Locale.US)
            if (result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED) {
                isInitialized = true
            } else {
                // Fall back to system default locale if US English pack is missing
                val fallback = tts?.setLanguage(Locale.getDefault())
                isInitialized = fallback != TextToSpeech.LANG_MISSING_DATA &&
                    fallback != TextToSpeech.LANG_NOT_SUPPORTED
            }
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}

                override fun onDone(utteranceId: String?) {
                    completeCallback(utteranceId)
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    completeCallback(utteranceId)
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    completeCallback(utteranceId)
                }

                override fun onStop(utteranceId: String?, interrupted: Boolean) {
                    completeCallback(utteranceId)
                }
            })
        } else {
            isInitialized = false
        }
    }

    fun setLanguage(localeTag: String) {
        if (!isInitialized) return
        try {
            val locale = Locale.forLanguageTag(localeTag)
            val res = tts?.setLanguage(locale)
            if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts?.setLanguage(Locale.US)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not switch TTS language to $localeTag: ${e.message}")
        }
    }

    fun setSpeechRateAndPitch(rate: Float, pitch: Float) {
        try {
            tts?.setSpeechRate(rate.coerceIn(0.5f, 2.0f))
            tts?.setPitch(pitch.coerceIn(0.5f, 2.0f))
        } catch (e: Exception) {
            Log.w(TAG, "Error setting TTS rate/pitch: ${e.message}")
        }
    }

    fun speak(text: String, onDone: (() -> Unit)? = null) {
        val engine = tts
        if (!isInitialized || engine == null || text.isBlank()) {
            onDone?.invoke()
            return
        }

        val utteranceId = "hi_mama_${utteranceCounter.incrementAndGet()}"
        if (onDone != null) {
            callbacks[utteranceId] = onDone
        }

        val status = try {
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        } catch (e: Exception) {
            Log.e(TAG, "TTS speak failed: ${e.message}", e)
            TextToSpeech.ERROR
        }

        if (status == TextToSpeech.ERROR) {
            completeCallback(utteranceId)
        }
    }

    private fun completeCallback(utteranceId: String?) {
        if (utteranceId == null) return
        callbacks.remove(utteranceId)?.invoke()
    }

    fun stop() {
        try {
            tts?.stop()
        } catch (e: Exception) {
            Log.w(TAG, "Error stopping TTS: ${e.message}")
        }
        val pending = callbacks.keys.toList()
        for (id in pending) {
            completeCallback(id)
        }
    }

    fun shutdown() {
        stop()
        try {
            tts?.shutdown()
        } catch (e: Exception) {
            Log.w(TAG, "Error shutting down TTS: ${e.message}")
        } finally {
            tts = null
            isInitialized = false
        }
    }

    companion object {
        private const val TAG = "TextToSpeechManager"
    }
}
