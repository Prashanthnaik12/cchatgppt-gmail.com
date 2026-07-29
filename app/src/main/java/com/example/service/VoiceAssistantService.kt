package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Binder
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.data.model.AssistantState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class VoiceAssistantService : Service() {

    private val binder = LocalBinder()
    private val serviceScope = CoroutineScope(Dispatchers.Main + Job())

    private val _serviceState = MutableStateFlow(AssistantState.IDLE)
    val serviceState: StateFlow<AssistantState> = _serviceState.asStateFlow()

    private val _audioAmplitude = MutableStateFlow(0f)
    val audioAmplitude: StateFlow<Float> = _audioAmplitude.asStateFlow()

    private var simulatedListeningJob: Job? = null

    inner class LocalBinder : Binder() {
        fun getService(): VoiceAssistantService = this@VoiceAssistantService
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildForegroundNotification("Hi Mama is continuously listening offline..."))
        startContinuousWakeWordEngine()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if (action == ACTION_TRIGGER_WAKE_WORD) {
            triggerWakeWord()
        }
        return START_STICKY
    }

    fun triggerWakeWord() {
        serviceScope.launch {
            _serviceState.value = AssistantState.WAKE_WORD_DETECTED
            delay(800)
            _serviceState.value = AssistantState.LISTENING
            simulateSoundWaveAmplitudes()
        }
    }

    fun setProcessingState() {
        _serviceState.value = AssistantState.PROCESSING
        _audioAmplitude.value = 0f
    }

    fun setIdleState() {
        _serviceState.value = AssistantState.IDLE
        _audioAmplitude.value = 0f
    }

    private fun startContinuousWakeWordEngine() {
        // Continuous background listener loop
        serviceScope.launch {
            while (true) {
                if (_serviceState.value == AssistantState.IDLE) {
                    // Idle amplitude fluctuations for visual indicator
                    _audioAmplitude.value = (0.05f + Math.random().toFloat() * 0.1f)
                }
                delay(300)
            }
        }
    }

    private fun simulateSoundWaveAmplitudes() {
        simulatedListeningJob?.cancel()
        simulatedListeningJob = serviceScope.launch {
            var duration = 0
            while (_serviceState.value == AssistantState.LISTENING && duration < 60) {
                _audioAmplitude.value = (0.2f + Math.random().toFloat() * 0.8f)
                delay(100)
                duration++
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Hi Mama Voice Listener",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Foreground service listening for 'Hi Mama' wake word offline."
            }
            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager?.createNotificationChannel(channel)
        }
    }

    private fun buildForegroundNotification(contentText: String): Notification {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Hi Mama Offline Assistant")
            .setContentText(contentText)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "hi_mama_voice_channel"
        const val NOTIFICATION_ID = 1001
        const val ACTION_TRIGGER_WAKE_WORD = "com.example.action.TRIGGER_WAKE_WORD"
    }
}
