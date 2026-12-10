package com.example.controller

import android.content.Context
import android.content.Intent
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
            val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolveInfos = pm.queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL)
            val seenPackages = mutableSetOf<String>()
            for (info in resolveInfos) {
                val pkgName = info.activityInfo?.packageName ?: continue
                if (pkgName == context.packageName || !seenPackages.add(pkgName)) continue
                val label = info.loadLabel(pm)?.toString()?.trim().orEmpty()
                if (label.isNotBlank()) {
                    apps.add(InstalledApp(label, pkgName))
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return apps.sortedBy { it.name.lowercase() }
    }

    fun launchAppByName(appName: String): Pair<Boolean, String> {
        val target = appName.lowercase().trim()
        if (target.isBlank()) {
            return Pair(false, "Please specify which app to open.")
        }
        val pm = context.packageManager

        val packageAliases = mapOf(
            "whatsapp" to "com.whatsapp",
            "instagram" to "com.instagram.android",
            "facebook" to "com.facebook.katana",
            "gmail" to "com.google.android.gm",
            "youtube" to "com.google.android.youtube",
            "maps" to "com.google.android.apps.maps",
            "chrome" to "com.android.chrome",
            "photos" to "com.google.android.apps.photos",
            "settings" to "com.android.settings",
            "files" to "com.google.android.documentsui",
            "downloads" to "com.android.providers.downloads.ui"
        )

        // 1. Direct package match if known alias
        for ((alias, pkgName) in packageAliases) {
            if (target.contains(alias)) {
                if (launchPackage(pkgName)) {
                    return Pair(true, "Opening ${alias.replaceFirstChar { it.uppercase() }}")
                }
            }
        }

        // 2. Search launchable applications list
        val apps = getInstalledApps()
        val match = apps.firstOrNull { it.name.equals(target, ignoreCase = true) }
            ?: apps.firstOrNull { it.name.lowercase().contains(target) }
            ?: apps.firstOrNull { target.contains(it.name.lowercase()) }

        if (match != null && launchPackage(match.packageName)) {
            return Pair(true, "Opening ${match.name}")
        }

        return Pair(false, "Could not find application '$appName' installed on device")
    }

    fun launchPackage(packageName: String): Boolean {
        return try {
            val intent = context.packageManager.getLaunchIntentForPackage(packageName)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                true
            } else {
                false
            }
        } catch (e: Exception) {
            false
        }
    }
}
