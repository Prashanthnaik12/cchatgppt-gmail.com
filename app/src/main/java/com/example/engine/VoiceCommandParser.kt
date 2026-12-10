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

    suspend fun parseAndExecute(rawInput: String): CommandExecutionResult = parseInternal(rawInput, depth = 0)

    private suspend fun parseInternal(rawInput: String, depth: Int): CommandExecutionResult = withContext(Dispatchers.IO) {
        val input = rawInput.lowercase().trim()

        if (input.isBlank()) {
            return@withContext CommandExecutionResult(
                category = CommandCategory.SMART_CONVERSATION,
                summary = "Empty Voice Input",
                spokenResponse = "I didn't catch that. Please speak your command again.",
                isSuccess = false
            )
        }

        // 0. Custom User Voice Shortcuts (with recursion guard)
        if (depth < 2) {
            val shortcuts = try {
                repository.getEnabledShortcutsList()
            } catch (e: Exception) {
                emptyList()
            }
            val matchedShortcut = shortcuts.firstOrNull { shortcut ->
                val trigger = shortcut.triggerPhrase.lowercase().trim()
                trigger.isNotBlank() && (input == trigger || input.contains(trigger))
            }
            if (matchedShortcut != null && matchedShortcut.actionParameter.isNotBlank()) {
                return@withContext parseInternal(matchedShortcut.actionParameter, depth + 1)
            }
        }

        // 1. Emergency
        if (input.contains("emergency") || input.contains("police") || input.contains("ambulance") || Regex("""\bsos\b""").containsMatchIn(input)) {
            val emergencyNumber = repository.userSettings.value.emergencyContactNumber
            val success = callController.makeCall(emergencyNumber.ifBlank { "911" })
            return@withContext CommandExecutionResult(
                category = CommandCategory.EMERGENCY,
                summary = "Emergency SOS Triggered",
                spokenResponse = "Emergency protocol activated. Calling emergency contact immediately.",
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
                } else if (targetName.all { it.isDigit() || it == '+' || it == ' ' || it == '-' }) {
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
        if (input.contains("send message") || input.contains("send sms") || input.startsWith("text ")) {
            val targetName = input.replace("send message to", "")
                .replace("send sms to", "")
                .replace("text to", "")
                .replace("text ", "").trim()

            val matches = callController.searchContacts(targetName)
            val number = if (matches.isNotEmpty()) matches.first().phoneNumber else targetName
            val name = if (matches.isNotEmpty()) matches.first().name else targetName

            val success = smsController.openSmsApp(number)
            return@withContext CommandExecutionResult(
                category = CommandCategory.SMS,
                summary = "SMS to $name",
                spokenResponse = if (success) "Opening SMS compose for $name" else "No SMS app available on this device",
                isSuccess = success
            )
        }

        // 4. WhatsApp
        if (input.contains("whatsapp")) {
            val isCall = input.contains("call")
            val target = input.replace("message", "").replace("call", "").replace("on whatsapp", "").replace("open whatsapp", "").replace("whatsapp", "").trim()

            if (target.isBlank()) {
                val (success, msg) = appLauncher.launchAppByName("whatsapp")
                return@withContext CommandExecutionResult(
                    category = CommandCategory.WHATSAPP,
                    summary = "Open WhatsApp",
                    spokenResponse = if (success) "Opening WhatsApp" else msg,
                    isSuccess = success
                )
            } else {
                val matches = callController.searchContacts(target)
                val name = if (matches.isNotEmpty()) matches.first().name else target
                val (success, msg) = appLauncher.launchAppByName("whatsapp")
                val actionType = if (isCall) "WhatsApp calling" else "Messaging on WhatsApp"
                return@withContext CommandExecutionResult(
                    category = CommandCategory.WHATSAPP,
                    summary = "$actionType $name",
                    spokenResponse = if (success) "$actionType $name" else msg,
                    isSuccess = success
                )
            }
        }

        // 5. Music Control
        if (input.contains("music") || input.contains("song") || input.contains("playlist") ||
            input.contains("pause") || input.contains("resume") || input.contains("next track") ||
            input.contains("next song") || input.contains("previous track") || input.contains("previous song") ||
            input.contains("volume")) {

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
            val succeeded = !resp.startsWith("No camera") && !resp.startsWith("Unable")
            return@withContext CommandExecutionResult(
                category = CommandCategory.FLASHLIGHT,
                summary = if (turnOn) "Turn On Flashlight" else "Turn Off Flashlight",
                spokenResponse = resp,
                isSuccess = succeeded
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

        // 8. Alarm & Timer (before Time/Date so "alarm for 7" doesn't hit Time)
        if (input.contains("alarm")) {
            return@withContext if (input.contains("show")) {
                val resp = alarmTimerController.showAlarms()
                CommandExecutionResult(CommandCategory.ALARM, "Show Alarms", resp, true)
            } else {
                val (hour, minute) = parseAlarmTime(input)
                val resp = alarmTimerController.setAlarm(hour, minute, "Voice Assistant Alarm")
                CommandExecutionResult(CommandCategory.ALARM, "Set Alarm ${String.format(Locale.US, "%02d:%02d", hour, minute)}", resp, true)
            }
        }
        if (input.contains("timer")) {
            val seconds = parseTimerDurationSeconds(input)
            val resp = alarmTimerController.startTimer(seconds, "Voice Timer")
            val label = if (seconds >= 60) "${seconds / 60} Min Timer" else "$seconds Sec Timer"
            return@withContext CommandExecutionResult(CommandCategory.TIMER, "Start $label", resp, true)
        }

        // 9. Time & Date (word-boundary matched to prevent false positives)
        val timeDateRegex = Regex("""\b(what time|current time|time is it|tell me the time|what date|today's date|what day|current date)\b""")
        if (timeDateRegex.containsMatchIn(input) || input == "time" || input == "date") {
            val timeStr = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
            val dateStr = SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault()).format(Date())
            val resp = if (input.contains("date") || input.contains("day")) {
                "Today is $dateStr and the current time is $timeStr."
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

        // 10. Weather
        if (input.contains("weather") || input.contains("temperature")) {
            return@withContext CommandExecutionResult(
                category = CommandCategory.WEATHER,
                summary = "Weather Check",
                spokenResponse = "Running in offline mode. Weather forecasts require an internet weather service.",
                isSuccess = false
            )
        }

        // 11. Camera
        if (input.contains("camera") || input.contains("photo") || input.contains("selfie") || input.contains("record video")) {
            val isSelfie = input.contains("selfie")
            val isVideo = input.contains("video")
            val resp = cameraController.openCamera(isSelfie, isVideo)
            return@withContext CommandExecutionResult(
                category = CommandCategory.CAMERA,
                summary = "Open Camera",
                spokenResponse = resp,
                isSuccess = !resp.startsWith("Unable")
            )
        }

        // 12. Navigation
        if (input.contains("navigate") || input.contains("maps") || input.contains("direction")) {
            val dest = input.replace("navigate to", "").replace("navigate", "").replace("open maps", "").trim()
            val resp = navigationController.openMaps(dest)
            return@withContext CommandExecutionResult(
                category = CommandCategory.NAVIGATION,
                summary = "Navigation",
                spokenResponse = resp,
                isSuccess = !resp.contains("not available")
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
            val noteContent = rawInput
                .replace(Regex("(?i)take a note|take note|remember this|remember|add to shopping list"), "")
                .trim()

            if (noteContent.isNotBlank()) {
                val category = if (input.contains("shopping")) "Shopping List" else "Voice Memory"
                repository.addNote(
                    title = "Note - ${SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date())}",
                    content = noteContent,
                    category = category
                )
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
            val appName = input.replaceFirst("open ", "").replaceFirst("launch ", "").trim()
            val (success, message) = appLauncher.launchAppByName(appName)
            return@withContext CommandExecutionResult(
                category = CommandCategory.LAUNCH_APP,
                summary = "Launch App '$appName'",
                spokenResponse = message,
                isSuccess = success
            )
        }

        // 16. Smart Conversation / Offline Chat Fallback
        val chatResp = OfflineAiChatEngine.getOfflineChatResponse(rawInput)
        return@withContext CommandExecutionResult(
            category = CommandCategory.AI_CHAT,
            summary = "Offline Chat Response",
            spokenResponse = chatResp,
            isSuccess = true
        )
    }

    private fun parseAlarmTime(input: String): Pair<Int, Int> {
        val regex = Regex("""(\d{1,2})(?:[:\s](\d{2}))?\s*(am|pm)?""")
        val match = regex.find(input)
        if (match != null) {
            var hour = match.groupValues[1].toIntOrNull() ?: 7
            val minute = match.groupValues[2].toIntOrNull()?.coerceIn(0, 59) ?: 0
            val amPm = match.groupValues[3]
            if (amPm == "pm" && hour in 1..11) hour += 12
            if (amPm == "am" && hour == 12) hour = 0
            return Pair(hour.coerceIn(0, 23), minute)
        }
        return Pair(7, 0)
    }

    private fun parseTimerDurationSeconds(input: String): Int {
        val minMatch = Regex("""(\d+)\s*(minute|min)""").find(input)
        if (minMatch != null) {
            val mins = minMatch.groupValues[1].toIntOrNull() ?: 10
            return (mins.coerceIn(1, 720)) * 60
        }
        val secMatch = Regex("""(\d+)\s*(second|sec)""").find(input)
        if (secMatch != null) {
            return (secMatch.groupValues[1].toIntOrNull() ?: 60).coerceIn(1, 3600)
        }
        val hrMatch = Regex("""(\d+)\s*(hour|hr)""").find(input)
        if (hrMatch != null) {
            val hrs = hrMatch.groupValues[1].toIntOrNull() ?: 1
            return (hrs.coerceIn(1, 12)) * 3600
        }
        return 600
    }

    fun release() {
        musicController.release()
    }
}
