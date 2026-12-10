package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity

class VoiceAssistantService : Service() {

    private val binder = LocalBinder()
    private var isInForeground = false

    inner class LocalBinder : Binder() {
        fun getService(): VoiceAssistantService = this@VoiceAssistantService
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_SERVICE -> {
                stopForegroundSafely()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_UPDATE_STATUS -> {
                val statusText = intent.getStringExtra(EXTRA_STATUS_TEXT)
                    ?: "Hi Mama is ready to listen"
                if (isInForeground) {
                    val manager = getSystemService(NotificationManager::class.java)
                    manager?.notify(NOTIFICATION_ID, buildForegroundNotification(statusText))
                } else {
                    startForegroundSafely(statusText)
                }
                return START_NOT_STICKY
            }
            else -> {
                val statusText = intent?.getStringExtra(EXTRA_STATUS_TEXT)
                    ?: "Hi Mama is listening..."
                if (!startForegroundSafely(statusText)) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                return START_NOT_STICKY
            }
        }
    }

    private fun startForegroundSafely(statusText: String): Boolean {
        val hasRecordAudio = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasRecordAudio) {
            Log.w(TAG, "Refusing to start microphone FGS without RECORD_AUDIO permission")
            return false
        }

        return try {
            val notification = buildForegroundNotification(statusText)
            val foregroundType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                0
            }
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, foregroundType)
            isInForeground = true
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to enter foreground state: ${e.message}", e)
            isInForeground = false
            false
        }
    }

    private fun stopForegroundSafely() {
        try {
            if (isInForeground) {
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error stopping foreground state: ${e.message}")
        } finally {
            isInForeground = false
        }
    }

    override fun onDestroy() {
        stopForegroundSafely()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Hi Mama Voice Listener",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Active while Hi Mama is listening for voice commands."
            }
            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager?.createNotificationChannel(channel)
        }
    }

    private fun buildForegroundNotification(contentText: String): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = Intent(this, VoiceAssistantService::class.java).apply {
            action = ACTION_STOP_SERVICE
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Hi Mama Voice Assistant")
            .setContentText(contentText)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentIntent(openPendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Stop",
                stopPendingIntent
            )
            .build()
    }

    companion object {
        private const val TAG = "VoiceAssistantService"
        const val CHANNEL_ID = "hi_mama_voice_channel"
        const val NOTIFICATION_ID = 1001
        const val ACTION_START_LISTENING = "com.example.action.START_LISTENING"
        const val ACTION_UPDATE_STATUS = "com.example.action.UPDATE_STATUS"
        const val ACTION_STOP_SERVICE = "com.example.action.STOP_SERVICE"
        const val EXTRA_STATUS_TEXT = "extra_status_text"

        /**
         * Starts the microphone foreground service only when RECORD_AUDIO is granted
         * and the app is eligible to start a foreground service.
         */
        fun startIfPermitted(context: Context, statusText: String = "Hi Mama is listening..."): Boolean {
            val hasRecordAudio = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasRecordAudio) {
                return false
            }

            return try {
                val intent = Intent(context, VoiceAssistantService::class.java).apply {
                    action = ACTION_START_LISTENING
                    putExtra(EXTRA_STATUS_TEXT, statusText)
                }
                ContextCompat.startForegroundService(context, intent)
                true
            } catch (e: Exception) {
                Log.e(TAG, "Unable to start foreground service safely: ${e.message}", e)
                false
            }
        }

        fun stop(context: Context) {
            try {
                context.stopService(Intent(context, VoiceAssistantService::class.java))
            } catch (e: Exception) {
                Log.w(TAG, "Unable to stop VoiceAssistantService: ${e.message}")
            }
        }
    }
}
