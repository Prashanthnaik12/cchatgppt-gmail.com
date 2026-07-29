package com.example.engine

import java.util.Calendar

object OfflineAiChatEngine {

    private val jokes = listOf(
        "Why don't scientists trust atoms? Because they make up everything!",
        "Why did the computer go to the doctor? Because it had a virus!",
        "What do you call a fake noodle? An impasta!",
        "Why was the cell phone wearing glasses? Because it lost its contacts!",
        "Why do programmers prefer dark mode? Because light attracts bugs!"
    )

    private val stories = listOf(
        "Once upon a time, an offline voice assistant named Hi Mama lived inside your phone. It needed no internet, no cloud, and kept all your private thoughts 100% secure and safe on your device. And they lived happily ever after!",
        "In a busy digital world, a user said 'Hi Mama'. The assistant instantly woke up, turned on the flashlight, played their favorite tune, and saved the day—all without sending a single byte to the web!"
    )

    fun getOfflineChatResponse(input: String): String {
        val text = input.lowercase().trim()

        return when {
            text.contains("who are you") || text.contains("your name") -> {
                "I am Hi Mama, your 100% offline smart voice assistant! I run completely on your device without needing internet connection."
            }

            text.contains("what can you do") || text.contains("help") || text.contains("features") -> {
                "I can play music, make phone calls, send SMS messages, open WhatsApp, control flashlight, Bluetooth, Wi-Fi, set alarms, start timers, calculate math, take voice notes, launch any app, and chat with you offline!"
            }

            text.contains("joke") || text.contains("funny") -> {
                jokes.random()
            }

            text.contains("story") || text.contains("tell me a story") -> {
                stories.random()
            }

            text.contains("good morning") -> {
                val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                if (hour in 5..11) "Good morning! Hope you have a wonderful and productive day ahead!"
                else "Good morning! Though according to your phone clock, it's currently ${getTimeGreeting()}."
            }

            text.contains("good afternoon") -> {
                "Good afternoon! How can Hi Mama assist you today?"
            }

            text.contains("good evening") -> {
                "Good evening! Hope you had a pleasant day."
            }

            text.contains("good night") -> {
                "Good night! Sleep well and sweet dreams!"
            }

            text.contains("how are you") || text.contains("how r u") -> {
                "I'm feeling fantastic, running smoothly 100% offline on your device! How are you doing today?"
            }

            text.contains("thank") || text.contains("thanks") -> {
                "You're very welcome! I'm always here to help you."
            }

            text.contains("bye") || text.contains("see you") || text.contains("goodbye") -> {
                "Goodbye! Say 'Hi Mama' whenever you need me again."
            }

            text.contains("privacy") || text.contains("cloud") || text.contains("data") -> {
                "Your privacy is guaranteed! All voice recognition, commands, notes, and contacts are processed 100% locally on your device. Nothing leaves your phone."
            }

            text.contains("wake word") -> {
                "My wake word is 'Hi Mama'. Just say 'Hi Mama' to activate me anytime!"
            }

            else -> {
                "I'm Hi Mama, your offline assistant. I heard: '$input'. You can ask me to call contacts, send SMS, play music, set alarms, or open apps!"
            }
        }
    }

    private fun getTimeGreeting(): String {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when (hour) {
            in 5..11 -> "morning"
            in 12..16 -> "afternoon"
            in 17..21 -> "evening"
            else -> "night"
        }
    }
}
