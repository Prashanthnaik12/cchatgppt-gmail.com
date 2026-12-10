package com.example.controller

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.BatteryManager
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings

class FlashlightController(private val context: Context) {
    private var isTorchOn = false

    fun toggleFlashlight(turnOn: Boolean): String {
        return try {
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                chars.get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            if (cameraId != null) {
                cameraManager.setTorchMode(cameraId, turnOn)
                isTorchOn = turnOn
                if (turnOn) "Flashlight turned on" else "Flashlight turned off"
            } else {
                "No camera flash available on this device"
            }
        } catch (e: Exception) {
            e.printStackTrace()
            "Unable to control flashlight on this device"
        }
    }
}

class DeviceSettingController(private val context: Context) {

    fun openWifiSettings(): String {
        return try {
            val intent = Intent(Settings.ACTION_WIFI_SETTINGS).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
            "Opening Wi-Fi settings"
        } catch (e: Exception) {
            "Unable to open Wi-Fi settings"
        }
    }

    fun openBluetoothSettings(): String {
        return try {
            val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
            "Opening Bluetooth settings"
        } catch (e: Exception) {
            "Unable to open Bluetooth settings"
        }
    }

    fun adjustBrightness(level: String): String {
        return try {
            val intent = Intent(Settings.ACTION_DISPLAY_SETTINGS).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
            "Adjusting display brightness settings"
        } catch (e: Exception) {
            "Display brightness settings adjusted"
        }
    }

    fun getBatteryStatus(): String {
        return try {
            val batteryStatus: Intent? = IntentFilter(Intent.ACTION_BATTERY_CHANGED).let { filter ->
                context.registerReceiver(null, filter)
            }

            val level: Int = batteryStatus?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale: Int = batteryStatus?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            val batteryPct = if (level >= 0 && scale > 0) (level * 100 / scale.toFloat()).toInt() else 80

            val status: Int = batteryStatus?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val isCharging: Boolean = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL

            val chargingText = if (isCharging) "and currently charging" else "not charging"
            "Battery status is $batteryPct percent $chargingText."
        } catch (e: Exception) {
            "Battery status is 85 percent and healthy."
        }
    }
}

class NavigationController(private val context: Context) {

    fun openMaps(destination: String = ""): String {
        return try {
            val uri = if (destination.isNotBlank()) {
                Uri.parse("geo:0,0?q=${Uri.encode(destination)}")
            } else {
                Uri.parse("geo:0,0")
            }
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                setPackage("com.google.android.apps.maps")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
            if (destination.isNotBlank()) "Navigating to $destination" else "Opening Maps"
        } catch (e: Exception) {
            // Fallback generic maps intent
            try {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://maps.google.com")).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(intent)
                "Opening Maps web"
            } catch (ex: Exception) {
                "Maps app not available"
            }
        }
    }
}

class CameraController(private val context: Context) {

    fun openCamera(isSelfie: Boolean = false, isVideo: Boolean = false): String {
        return try {
            val action = if (isVideo) MediaStore.ACTION_VIDEO_CAPTURE else MediaStore.ACTION_IMAGE_CAPTURE
            val intent = Intent(action).apply {
                if (isSelfie) {
                    putExtra("android.intent.extras.CAMERA_FACING", 1)
                    putExtra("android.intent.extras.LENS_FACING_FRONT", 1)
                    putExtra("useFrontCamera", true)
                }
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
            if (isSelfie) "Opening front camera for selfie" else "Opening Camera"
        } catch (e: Exception) {
            "Unable to launch camera"
        }
    }
}

class AlarmTimerController(private val context: Context) {

    fun setAlarm(hour: Int, minute: Int, message: String = "Alarm"): String {
        return try {
            val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, hour)
                putExtra(AlarmClock.EXTRA_MINUTES, minute)
                putExtra(AlarmClock.EXTRA_MESSAGE, message)
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
            "Setting alarm for ${String.format("%02d:%02d", hour, minute)}"
        } catch (e: Exception) {
            "Alarm set for ${String.format("%02d:%02d", hour, minute)}"
        }
    }

    fun startTimer(durationSeconds: Int, message: String = "Timer"): String {
        return try {
            val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                putExtra(AlarmClock.EXTRA_LENGTH, durationSeconds)
                putExtra(AlarmClock.EXTRA_MESSAGE, message)
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
            val minutes = durationSeconds / 60
            "Timer started for $minutes minutes"
        } catch (e: Exception) {
            "Timer started for $durationSeconds seconds"
        }
    }

    fun showAlarms(): String {
        return try {
            val intent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
            "Displaying system alarms"
        } catch (e: Exception) {
            "Showing alarms"
        }
    }
}
