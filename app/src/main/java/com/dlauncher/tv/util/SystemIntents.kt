package com.dlauncher.tv.util

import android.content.Context
import android.content.Intent
import android.provider.Settings

/**
 * Safely opens native Android System Settings on both standard Android TV boxes
 * and vendor Android 10 builds where Settings.ACTION_SETTINGS may differ.
 */
fun openSystemSettings(context: Context): Boolean {
    val candidates = listOf(
        Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        context.packageManager.getLaunchIntentForPackage("com.android.tv.settings")
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        context.packageManager.getLaunchIntentForPackage("com.android.settings")
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
    for (intent in candidates) {
        if (intent == null) continue
        val resolved = runCatching { intent.resolveActivity(context.packageManager) }.getOrNull()
        if (resolved != null || intent.component != null) {
            val ok = runCatching { context.startActivity(intent) }.isSuccess
            if (ok) return true
        }
    }
    // Last-resort direct start attempt
    return runCatching {
        context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    }.getOrDefault(false)
}
