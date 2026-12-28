package com.dlauncher.tv.adb

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.dlauncher.tv.data.AppInfo
import com.dlauncher.tv.data.PreferencesStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class AdbCommands(
    private val context: Context,
    private val adbManager: AdbManager,
    private val preferencesStore: PreferencesStore
) {
    companion object {
        val PROTECTED_PACKAGES: Set<String> = setOf(
            "android",
            "com.android.systemui",
            "com.android.settings",
            "com.android.packageinstaller",
            "com.google.android.packageinstaller",
            "com.android.shell",
            "com.android.providers.settings",
            "com.android.providers.media",
            "com.android.providers.downloads",
            "com.android.keychain",
            "com.android.inputmethod.latin",
            "com.google.android.inputmethod.latin",
            "com.dlauncher.tv"
        )
    }

    fun isProtected(packageName: String): Boolean =
        packageName in PROTECTED_PACKAGES ||
            packageName.startsWith("com.android.providers.") ||
            packageName.endsWith(".tv.launcher.stub")

    private fun availableRamMb(): Long {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        return mi.availMem / (1024L * 1024L)
    }

    suspend fun boostRamAndCache(apps: List<AppInfo>): ShellResult = withContext(Dispatchers.IO) {
        val beforeMb = availableRamMb()
        val targets = apps
            .filter { !it.isSystemApp && !isProtected(it.packageName) && it.packageName != context.packageName }
            .map { it.packageName }
            .distinct()

        var stopped = 0
        for (pkg in targets) {
            val res = adbManager.shell("am force-stop $pkg")
            if (res.success) stopped++
        }
        val trim = adbManager.shell("pm trim-caches 999G")
        val afterMb = availableRamMb()
        val gained = (afterMb - beforeMb).coerceAtLeast(0L)

        val summary = if (trim.success || stopped > 0) {
            "Stopped $stopped background apps • Freed ~${gained} MB RAM • Cache trimmed"
        } else {
            trim.stderr.ifBlank { "ADB not connected — enable local ADB on port 5555." }
        }
        ShellResult(summary, "", if (trim.success || stopped > 0) 0 else -1)
    }

    suspend fun trimCaches(): ShellResult = adbManager.shell("pm trim-caches 999G")

    suspend fun runDexopt(): ShellResult = adbManager.shell("cmd package bg-dexopt-job")

    suspend fun forceStop(packageName: String): ShellResult {
        if (isProtected(packageName)) {
            return ShellResult("", "Refused: $packageName is protected.", -1, false)
        }
        return adbManager.shell("am force-stop $packageName")
    }

    suspend fun clearCache(packageName: String): ShellResult {
        if (isProtected(packageName)) {
            return ShellResult("", "Refused: $packageName is protected.", -1, false)
        }
        return adbManager.shell("rm -rf /data/data/$packageName/cache/* /sdcard/Android/data/$packageName/cache/* 2>/dev/null; am force-stop $packageName")
    }

    suspend fun uninstallPackage(packageName: String, appLabel: String): ShellResult {
        if (isProtected(packageName)) {
            return ShellResult("", "Protected system package cannot be uninstalled: $packageName", -1, false)
        }
        val res = adbManager.shell("pm uninstall --user 0 $packageName")
        if (res.success && !res.stdout.contains("Failure", ignoreCase = true)) {
            preferencesStore.recordDebloat(packageName, appLabel, "UNINSTALLED")
        }
        return res
    }

    suspend fun disablePackage(packageName: String, appLabel: String): ShellResult {
        if (isProtected(packageName)) {
            return ShellResult("", "Protected system package cannot be disabled: $packageName", -1, false)
        }
        val res = adbManager.shell("pm disable-user --user 0 $packageName")
        if (res.success && !res.stdout.contains("SecurityException", ignoreCase = true)) {
            preferencesStore.recordDebloat(packageName, appLabel, "DISABLED")
        }
        return res
    }

    suspend fun restorePackage(packageName: String): ShellResult {
        val installRes = adbManager.shell("cmd package install-existing $packageName")
        val enableRes = adbManager.shell("pm enable $packageName")
        val ok = installRes.success || enableRes.success
        if (ok) {
            preferencesStore.removeDebloatRecord(packageName)
        }
        val msg = buildString {
            if (installRes.combined.isNotBlank()) append(installRes.combined)
            if (enableRes.combined.isNotBlank()) {
                if (isNotEmpty()) append('\n')
                append(enableRes.combined)
            }
        }
        return ShellResult(msg.ifBlank { "Restored $packageName" }, "", if (ok) 0 else -1, ok)
    }

    fun detectStockLaunchers(): List<AppInfo> {
        val pm = context.packageManager
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
        }
        val resolved = pm.queryIntentActivities(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        val extraCandidates = listOf(
            "com.google.android.tvlauncher",
            "com.google.android.leanbacklauncher",
            "com.android.launcher3",
            "com.android.tv.launcher",
            "com.xiaomi.tv.launcher",
            "com.mitv.tvhome"
        )
        val map = linkedMapOf<String, AppInfo>()
        for (ri in resolved) {
            val pkg = ri.activityInfo.packageName
            if (pkg == context.packageName || pkg == "android" || pkg == "com.android.settings") continue
            val label = ri.loadLabel(pm).toString()
            map[pkg] = AppInfo(
                packageName = pkg,
                label = label,
                activityName = ri.activityInfo.name,
                isLeanback = true,
                isSystemApp = true,
                isEnabled = true,
                tier = com.dlauncher.tv.data.AppTier.SYSTEM
            )
        }
        for (pkg in extraCandidates) {
            if (pkg in map) continue
            try {
                val ai = pm.getApplicationInfo(pkg, 0)
                if (ai.enabled) {
                    map[pkg] = AppInfo(
                        packageName = pkg,
                        label = pm.getApplicationLabel(ai).toString(),
                        activityName = "",
                        isLeanback = true,
                        isSystemApp = true,
                        isEnabled = true,
                        tier = com.dlauncher.tv.data.AppTier.SYSTEM
                    )
                }
            } catch (_: Exception) {
            }
        }
        return map.values.toList()
    }

    suspend fun setDLauncherAsDefaultHome(): ShellResult {
        return adbManager.shell("cmd package set-home-activity com.dlauncher.tv/.MainActivity")
    }

    suspend fun unlockFreeformMultiWindow(): ShellResult {
        val cmds = listOf(
            "settings put global enable_freeform_support 1",
            "settings put global force_resizable_activities 1",
            "settings put global enable_non_resizable_multi_window 1"
        )
        val outputs = mutableListOf<String>()
        var allOk = true
        for (c in cmds) {
            val r = adbManager.shell(c)
            if (!r.success) allOk = false
            if (r.combined.isNotBlank()) outputs.add(r.combined)
        }
        return ShellResult(
            stdout = if (allOk) "Freeform Multi-Window unlocked! Launch any app in corner mode." else outputs.joinToString("\n"),
            stderr = "",
            exitCode = if (allOk) 0 else -1,
            success = allOk
        )
    }

    suspend fun launchInFreeform(
        componentName: String,
        left: Int? = null,
        top: Int? = null,
        right: Int? = null,
        bottom: Int? = null
    ): ShellResult {
        val dm = context.resources.displayMetrics
        val l = left ?: (dm.widthPixels * 0.60f).toInt()
        val t = top ?: (dm.heightPixels * 0.56f).toInt()
        val r = right ?: (dm.widthPixels * 0.97f).toInt()
        val b = bottom ?: (dm.heightPixels * 0.95f).toInt()
        adbManager.shell("settings put global enable_freeform_support 1")
        adbManager.shell("settings put global force_resizable_activities 1")
        return adbManager.shell("am start --windowingMode 5 --bounds $l,$t,$r,$b -n $componentName")
    }

    suspend fun setAnimationScale(scale: Float): ShellResult {
        val s = String.format(java.util.Locale.US, "%.1f", scale)
        val r1 = adbManager.shell("settings put global window_animation_scale $s")
        val r2 = adbManager.shell("settings put global transition_animation_scale $s")
        val r3 = adbManager.shell("settings put global animator_duration_scale $s")
        preferencesStore.update { it.copy(animationScale = scale) }
        val ok = r1.success && r2.success && r3.success
        return ShellResult(
            if (ok) "Animation scales set to ${s}x" else "Failed to apply animation scale",
            r1.stderr.ifBlank { r2.stderr },
            if (ok) 0 else -1,
            ok
        )
    }

    suspend fun setForceLandscape(enabled: Boolean): ShellResult {
        val cmd = if (enabled) {
            "settings put system accelerometer_rotation 0; settings put system user_rotation 0"
        } else {
            "settings put system accelerometer_rotation 1"
        }
        val res = adbManager.shell(cmd)
        if (res.success) {
            preferencesStore.update { it.copy(forceLandscape = enabled) }
        }
        return res
    }

    suspend fun reboot(): ShellResult = adbManager.shell("reboot")

    suspend fun rebootRecovery(): ShellResult = adbManager.shell("reboot recovery")

    suspend fun sleepScreen(): ShellResult = adbManager.shell("input keyevent 26")

    suspend fun sendKeyEvent(keyCode: Int): ShellResult = adbManager.shell("input keyevent $keyCode")

    suspend fun tap(x: Float, y: Float): ShellResult =
        adbManager.shell("input tap ${x.toInt()} ${y.toInt()}")

    suspend fun swipe(x1: Float, y1: Float, x2: Float, y2: Float, durationMs: Int = 260): ShellResult =
        adbManager.shell("input swipe ${x1.toInt()} ${y1.toInt()} ${x2.toInt()} ${y2.toInt()} $durationMs")

    suspend fun injectText(text: String): ShellResult {
        if (text.isEmpty()) return ShellResult("", "", 0, true)
        val escaped = text
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("'", "\\'")
            .replace("`", "\\`")
            .replace("$", "\\$")
            .replace("&", "\\&")
            .replace(";", "\\;")
            .replace("|", "\\|")
            .replace("<", "\\<")
            .replace(">", "\\>")
            .replace("(", "\\(")
            .replace(")", "\\)")
            .replace(" ", "%s")
        return adbManager.shell("input text \"$escaped\"")
    }

    suspend fun captureScreenshot(outputFile: File): Boolean = withContext(Dispatchers.IO) {
        val remote = "/data/local/tmp/dlauncher_screen.png"
        val res = adbManager.shell("screencap -p $remote")
        if (!res.success) return@withContext false
        val pulled = adbManager.pullFile(remote, outputFile)
        adbManager.shell("rm -f $remote")
        pulled
    }

    suspend fun installApk(apkFile: File): ShellResult = adbManager.installApk(apkFile)

    suspend fun rawCommand(cmd: String): ShellResult = adbManager.shell(cmd)
}
