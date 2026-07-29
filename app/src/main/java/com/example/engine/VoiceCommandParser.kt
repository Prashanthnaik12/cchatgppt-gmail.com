package com.example.engine

import android.content.Context
import com.example.controller.AlarmTimerController
import com.example.controller.AppLauncherController
import com.example.controller.CameraController
import com.example.controller.DeviceSettingController
import com.example.controller.FlashlightController
import com.example.controller.MusicController
import com.example.controller.NavigationController
import com.example.controller.PhoneCallController
import com.example.controller.SmsController
import com.example.data.model.CommandCategory
import com.example.data.repository.AssistantRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CommandExecutionResult(
    val category: CommandCategory,
    val summary: String,
    val spokenResponse: String,
    val isSuccess: Boolean
)

class VoiceCommandParser(
    private val context: Context,
    private val repository: AssistantRepository
) {
    private val callController = PhoneCallController(context)
    private val smsController = SmsController(context)
    private val musicController = MusicController(context)
    private val appLauncher = AppLauncherController(context)
    private val flashlightController = FlashlightController(context)
    private val deviceSettingController = DeviceSettingController(context)
    private val navigationController = NavigationController(context)
    private val cameraController = CameraController(context)
    private val alarmTimerController = AlarmTimerController(context)

    suspend fun parseAndExecute(rawInput: String): CommandExecutionResult = withContext(Dispatchers.IO) {
        val input = rawInput.lowercase().trim()

        if (input.isBlank()) {
            return@withContext CommandExecutionResult(
                category = CommandCategory.SMART_CONVERSATION,
                summary = "Empty Voice Input",
                spokenResponse = "I didn't catch that. Please speak your command again.",
                isSuccess = false
            )
        }

        // 1. Emergency
        if (input.contains("emergency") || input.contains("police") || input.contains("ambulance") || input.contains("sos")) {
            val emergencyNumber = repository.userSettings.value.emergencyContactNumber
            val success = callController.makeCall(emergencyNumber.ifBlank { "911" })
            return@withContext CommandExecutionResult(
                category = CommandCategory.EMERGENCY,
                summary = "Emergency SOS Triggered",
                spokenResponse = "Emergency protocol activated. Calling emergency contacts immediately.",
                isSuccess = success
            )
        }

        // 2. Phone Call
        if (input.startsWith("call ") || input.startsWith("dial ") || input.contains("call to")) {
            val targetName = input.replace("call to", "").replace("call", "").replace("dial", "").trim()
            if (targetName.isNotBlank()) {
                val matches = callController.searchContacts(targetName)
                if (matches.isNotEmpty()) {
                    val contact = matches.first()
                    val success = callController.makeCall(contact.phoneNumber)
                    repository.saveContact(contact.name, contact.phoneNumber)
                    return@withContext CommandExecutionResult(
                        category = CommandCategory.CALL,
                        summary = "Call ${contact.name}",
                        spokenResponse = "Calling ${contact.name}",
                        isSuccess = success
                    )
                } else if (targetName.all { it.isDigit() || it == '+' || it == ' ' }) {
                    val success = callController.makeCall(targetName)
                    return@withContext CommandExecutionResult(
                        category = CommandCategory.CALL,
                        summary = "Call $targetName",
                        spokenResponse = "Calling $targetName",
                        isSuccess = success
                    )
                } else {
                    return@withContext CommandExecutionResult(
                        category = CommandCategory.CALL,
                        summary = "Contact Not Found",
                        spokenResponse = "Could not find contact '$targetName' in your phonebook.",
                        isSuccess = false
                    )
                }
            }
        }

        // 3. SMS Message
        if (input.contains("send message") || input.contains("send sms") || input.contains("text ")) {
            val targetName = input.replace("send message to", "")
                .replace("send sms to", "")
                .replace("text to", "")
                .replace("text", "").trim()

            val matches = callController.searchContacts(targetName)
            val number = if (matches.isNotEmpty()) matches.first().phoneNumber else targetName
            val name = if (matches.isNotEmpty()) matches.first().name else targetName

            val success = smsController.openSmsApp(number)
            return@withContext CommandExecutionResult(
                category = CommandCategory.SMS,
                summary = "SMS to $name",
                spokenResponse = "Opening SMS compose for $name",
                isSuccess = success
            )
        }

        // 4. WhatsApp
        if (input.contains("whatsapp")) {
            val isCall = input.contains("call")
            val target = input.replace("message", "").replace("call", "").replace("on whatsapp", "").replace("open whatsapp", "").replace("whatsapp", "").trim()

            if (target.isBlank()) {
                val success = appLauncher.launchAppByName("whatsapp").first
                return@withContext CommandExecutionResult(
                    category = CommandCategory.WHATSAPP,
                    summary = "Open WhatsApp",
                    spokenResponse = "Opening WhatsApp",
                    isSuccess = success
                )
            } else {
                val matches = callController.searchContacts(target)
                val name = if (matches.isNotEmpty()) matches.first().name else target
                val success = appLauncher.launchAppByName("whatsapp").first
                val actionType = if (isCall) "WhatsApp calling" else "Messaging on WhatsApp"
                return@withContext CommandExecutionResult(
                    category = CommandCategory.WHATSAPP,
                    summary = "$actionType $name",
                    spokenResponse = "$actionType $name",
                    isSuccess = success
                )
            }
        }

        // 5. Music Control
        if (input.contains("music") || input.contains("song") || input.contains("playlist") ||
            input.contains("pause") || input.contains("resume") || input.contains("next") || input.contains("previous") || input.contains("volume")) {

            return@withContext when {
                input.contains("pause") -> {
                    val resp = musicController.pauseMusic()
                    CommandExecutionResult(CommandCategory.MUSIC, "Pause Music", resp, true)
                }
                input.contains("resume") -> {
                    val resp = musicController.resumeMusic()
                    CommandExecutionResult(CommandCategory.MUSIC, "Resume Music", resp, true)
                }
                input.contains("next") -> {
                    val resp = musicController.nextSong()
                    CommandExecutionResult(CommandCategory.MUSIC, "Next Track", resp, true)
                }
                input.contains("previous") -> {
                    val resp = musicController.previousSong()
                    CommandExecutionResult(CommandCategory.MUSIC, "Previous Track", resp, true)
                }
                input.contains("volume up") || input.contains("increase volume") -> {
                    val resp = musicController.volumeUp()
                    CommandExecutionResult(CommandCategory.MUSIC, "Volume Up", resp, true)
                }
                input.contains("volume down") || input.contains("decrease volume") -> {
                    val resp = musicController.volumeDown()
                    CommandExecutionResult(CommandCategory.MUSIC, "Volume Down", resp, true)
                }
                input.contains("spotify") -> {
                    val success = musicController.openSpotify()
                    CommandExecutionResult(CommandCategory.MUSIC, "Open Spotify", if (success) "Opening Spotify" else "Spotify app not installed", success)
                }
                input.contains("youtube music") -> {
                    val success = musicController.openYouTubeMusic()
                    CommandExecutionResult(CommandCategory.MUSIC, "Open YouTube Music", if (success) "Opening YouTube Music" else "YouTube Music app not installed", success)
                }
                else -> {
                    val resp = musicController.playMusic()
                    CommandExecutionResult(CommandCategory.MUSIC, "Play Songs", resp, true)
                }
            }
        }

        // 6. Flashlight
        if (input.contains("flashlight") || input.contains("torch")) {
            val turnOn = !input.contains("off")
            val resp = flashlightController.toggleFlashlight(turnOn)
            return@withContext CommandExecutionResult(
                category = CommandCategory.FLASHLIGHT,
                summary = if (turnOn) "Turn On Flashlight" else "Turn Off Flashlight",
                spokenResponse = resp,
                isSuccess = true
            )
        }

        // 7. Bluetooth & Wi-Fi & Brightness & Battery
        if (input.contains("wifi") || input.contains("wi-fi")) {
            val resp = deviceSettingController.openWifiSettings()
            return@withContext CommandExecutionResult(CommandCategory.WIFI, "Wi-Fi Settings", resp, true)
        }
        if (input.contains("bluetooth")) {
            val resp = deviceSettingController.openBluetoothSettings()
            return@withContext CommandExecutionResult(CommandCategory.BLUETOOTH, "Bluetooth Settings", resp, true)
        }
        if (input.contains("brightness")) {
            val resp = deviceSettingController.adjustBrightness(input)
            return@withContext CommandExecutionResult(CommandCategory.BRIGHTNESS, "Display Brightness", resp, true)
        }
        if (input.contains("battery") || input.contains("charging")) {
            val resp = deviceSettingController.getBatteryStatus()
            return@withContext CommandExecutionResult(CommandCategory.BATTERY, "Battery Status", resp, true)
        }

        // 8. Time & Date
        if (input.contains("time") || input.contains("date") || input.contains("day")) {
            val timeStr = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
            val dateStr = SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault()).format(Date())
            val resp = if (input.contains("date") || input.contains("day")) {
                "Today is $dateStr and current time is $timeStr."
            } else {
                "The time is $timeStr."
            }
            return@withContext CommandExecutionResult(
                category = CommandCategory.TIME_DATE,
                summary = "Check Time/Date",
                spokenResponse = resp,
                isSuccess = true
            )
        }

        // 9. Weather
        if (input.contains("weather") || input.contains("temperature")) {
            return@withContext CommandExecutionResult(
                category = CommandCategory.WEATHER,
                summary = "Weather Check",
                spokenResponse = "No internet connection. Unable to fetch weather forecasts offline.",
                isSuccess = false
            )
        }

        // 10. Camera
        if (input.contains("camera") || input.contains("photo") || input.contains("selfie") || input.contains("video")) {
            val isSelfie = input.contains("selfie")
            val isVideo = input.contains("video")
            val resp = cameraController.openCamera(isSelfie, isVideo)
            return@withContext CommandExecutionResult(
                category = CommandCategory.CAMERA,
                summary = "Open Camera",
                spokenResponse = resp,
                isSuccess = true
            )
        }

        // 11. Alarm & Timer
        if (input.contains("alarm")) {
            return@withContext if (input.contains("show")) {
                val resp = alarmTimerController.showAlarms()
                CommandExecutionResult(CommandCategory.ALARM, "Show Alarms", resp, true)
            } else {
                val resp = alarmTimerController.setAlarm(7, 0, "Voice Assistant Alarm")
                CommandExecutionResult(CommandCategory.ALARM, "Set Alarm", resp, true)
            }
        }
        if (input.contains("timer")) {
            val resp = alarmTimerController.startTimer(600, "Voice Timer")
            return@withContext CommandExecutionResult(CommandCategory.TIMER, "Start 10 Min Timer", resp, true)
        }

        // 12. Navigation
        if (input.contains("navigate") || input.contains("maps") || input.contains("direction")) {
            val dest = input.replace("navigate to", "").replace("navigate", "").replace("open maps", "").trim()
            val resp = navigationController.openMaps(dest)
            return@withContext CommandExecutionResult(
                category = CommandCategory.NAVIGATION,
                summary = "Navigation",
                spokenResponse = resp,
                isSuccess = true
            )
        }

        // 13. Math Calculator
        val mathResult = MathEvaluator.evaluateSpokenExpression(input)
        if (mathResult != null) {
            return@withContext CommandExecutionResult(
                category = CommandCategory.CALCULATOR,
                summary = "Math Calculation",
                spokenResponse = mathResult,
                isSuccess = true
            )
        }

        // 14. Take Note
        if (input.contains("note") || input.contains("remember") || input.contains("shopping list")) {
            val noteContent = rawInput.replace("take a note", "")
                .replace("take note", "")
                .replace("remember this", "")
                .replace("remember", "").trim()

            if (noteContent.isNotBlank()) {
                val category = if (input.contains("shopping")) "Shopping List" else "Voice Memory"
                repository.addNote(title = "Note - ${SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date())}", content = noteContent, category = category)
                return@withContext CommandExecutionResult(
                    category = CommandCategory.NOTES,
                    summary = "Saved Note",
                    spokenResponse = "Note saved locally: '$noteContent'",
                    isSuccess = true
                )
            }
        }

        // 15. Launch Any App
        if (input.startsWith("open ") || input.startsWith("launch ")) {
            val appName = input.replace("open ", "").replace("launch ", "").trim()
            val (success, message) = appLauncher.launchAppByName(appName)
            return@withContext CommandExecutionResult(
                category = CommandCategory.LAUNCH_APP,
                summary = "Launch App '$appName'",
                spokenResponse = message,
                isSuccess = success
            )
        }

        // 16. Smart Conversation / AI Chat Fallback
        val chatResp = OfflineAiChatEngine.getOfflineChatResponse(rawInput)
        return@withContext CommandExecutionResult(
            category = CommandCategory.AI_CHAT,
            summary = "Offline AI Chat Response",
            spokenResponse = chatResp,
            isSuccess = true
        )
    }
}
