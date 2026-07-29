package com.example.controller

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable

data class InstalledApp(
    val name: String,
    val packageName: String,
    val icon: Drawable? = null
)

class AppLauncherController(private val context: Context) {

    fun getInstalledApps(): List<InstalledApp> {
        val apps = mutableListOf<InstalledApp>()
        val pm = context.packageManager
        try {
            val packages = pm.getInstalledApplications(PackageManager.GET_META_DATA)
            for (pkg in packages) {
                // Filter user or major launchable apps
                val launchIntent = pm.getLaunchIntentForPackage(pkg.packageName)
                if (launchIntent != null) {
                    val label = pm.getApplicationLabel(pkg).toString()
                    apps.add(InstalledApp(label, pkg.packageName))
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return apps.sortedBy { it.name.lowercase() }
    }

    fun launchAppByName(appName: String): Pair<Boolean, String> {
        val target = appName.lowercase().trim()
        val pm = context.packageManager

        // Known aliases mapping
        val packageAliases = mapOf(
            "whatsapp" to "com.whatsapp",
            "instagram" to "com.instagram.android",
            "facebook" to "com.facebook.katana",
            "gmail" to "com.google.android.gm",
            "youtube" to "com.google.android.youtube",
            "maps" to "com.google.android.apps.maps",
            "chrome" to "com.android.chrome",
            "camera" to "camera",
            "gallery" to "gallery",
            "photos" to "com.google.android.apps.photos",
            "calculator" to "calculator",
            "settings" to "com.android.settings",
            "files" to "com.google.android.documentsui",
            "downloads" to "com.android.providers.downloads.ui"
        )

        // 1. Direct package match if known
        for ((alias, pkgPrefix) in packageAliases) {
            if (target.contains(alias)) {
                val intent = pm.getLaunchIntentForPackage(pkgPrefix)
                if (intent != null) {
                    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    context.startActivity(intent)
                    return Pair(true, "Opening ${alias.replaceFirstChar { it.uppercase() }}")
                }
            }
        }

        // 2. Search installed applications list
        val apps = getInstalledApps()
        val match = apps.firstOrNull { it.name.lowercase().contains(target) }
            ?: apps.firstOrNull { target.contains(it.name.lowercase()) }

        if (match != null) {
            val intent = pm.getLaunchIntentForPackage(match.packageName)
            if (intent != null) {
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                context.startActivity(intent)
                return Pair(true, "Opening ${match.name}")
            }
        }

        return Pair(false, "Could not find application '$appName' installed on device")
    }

    fun launchPackage(packageName: String): Boolean {
        return try {
            val intent = context.packageManager.getLaunchIntentForPackage(packageName)
            if (intent != null) {
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                context.startActivity(intent)
                true
            } else false
        } catch (e: Exception) {
            false
        }
    }
}
