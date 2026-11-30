package com.example.engine

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable

data class InstalledAndroidApp(
    val label: String,
    val packageName: String,
    val icon: Drawable?
)

class PhoneAppsManager(private val context: Context) {

    fun loadInstalledApps(): List<InstalledAndroidApp> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveList = pm.queryIntentActivities(intent, 0)
        return resolveList
            .asSequence()
            .filter { it.activityInfo.packageName != context.packageName }
            .map { info ->
                InstalledAndroidApp(
                    label = info.loadLabel(pm).toString(),
                    packageName = info.activityInfo.packageName,
                    icon = try {
                        info.loadIcon(pm)
                    } catch (_: Exception) {
                        null
                    }
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
            .toList()
    }

    fun launchApp(packageName: String): Boolean {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launchIntent)
        return true
    }
}
