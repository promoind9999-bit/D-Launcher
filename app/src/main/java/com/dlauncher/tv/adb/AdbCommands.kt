package com.dlauncher.tv.adb

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Rect
import com.dlauncher.tv.data.AppInfo
import com.dlauncher.tv.data.AppTier
import com.dlauncher.tv.data.PipCorner
import com.dlauncher.tv.data.PipSize
import com.dlauncher.tv.data.PreferencesStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

class AdbCommands(
    private val context: Context,
    private val adbManager: AdbManager,
    private val preferencesStore: PreferencesStore
) {
    @Volatile
    private var freeformUnlockedSession = false

    companion object {
        // Stable AOSP ActivityInfo.FLAG_SUPPORTS_PICTURE_IN_PICTURE constant
        private const val FLAG_SUPPORTS_PICTURE_IN_PICTURE = 0x00400000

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
                tier = AppTier.SYSTEM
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
                        tier = AppTier.SYSTEM
                    )
                }
            } catch (_: Exception) {
            }
        }
        return map.values.toList()
    }

    suspend fun setDLauncherAsDefaultHome(): ShellResult =
        adbManager.shell("cmd package set-home-activity com.dlauncher.tv/.MainActivity")

    // --- Real App Corner PiP / Freeform Multi-Window (Android 10) ---

    suspend fun unlockFreeformMultiWindow(force: Boolean = true): ShellResult {
        if (!force && freeformUnlockedSession) {
            return ShellResult("Freeform already enabled", "", 0, true)
        }
        val cmds = listOf(
            "settings put global enable_freeform_support 1",
            "settings put global force_resizable_activities 1",
            "settings put global force_allow_on_external 1"
        )
        val outputs = mutableListOf<String>()
        var allOk = true
        for (c in cmds) {
            val r = adbManager.shell(c)
            if (!r.success) allOk = false
            if (r.combined.isNotBlank()) outputs.add(r.combined)
        }
        if (allOk) freeformUnlockedSession = true
        return ShellResult(
            stdout = if (allOk) "Freeform Multi-Window enabled! Apps can now float in any corner." else outputs.joinToString("\n"),
            stderr = "",
            exitCode = if (allOk) 0 else -1,
            success = allOk
        )
    }

    private suspend fun resolveRealDisplaySize(): Pair<Int, Int> {
        val dm = context.resources.displayMetrics
        val fallback = dm.widthPixels.coerceAtLeast(1280) to dm.heightPixels.coerceAtLeast(720)
        return try {
            val res = adbManager.shell("wm size")
            if (!res.success || res.stdout.isBlank()) return fallback
            // Prefer "Override size: WxH" if set, otherwise "Physical size: WxH"
            val overrideMatch = Regex("""Override size:\s*(\d+)x(\d+)""").find(res.stdout)
            val physicalMatch = Regex("""Physical size:\s*(\d+)x(\d+)""").find(res.stdout)
            val match = overrideMatch ?: physicalMatch ?: return fallback
            val w = match.groupValues[1].toIntOrNull() ?: return fallback
            val h = match.groupValues[2].toIntOrNull() ?: return fallback
            w to h
        } catch (_: Exception) {
            fallback
        }
    }

    fun calculateCornerBounds(
        screenW: Int,
        screenH: Int,
        corner: PipCorner,
        sizePreset: PipSize
    ): Rect {
        val marginX = (screenW * 0.03f).toInt().coerceAtLeast(24)
        val marginY = (screenH * 0.045f).toInt().coerceAtLeast(24)
        val maxAvailW = (screenW - marginX * 2).coerceAtLeast(320)
        val maxAvailH = (screenH - marginY * 2).coerceAtLeast(180)

        var w = (screenW * sizePreset.widthFraction).toInt().coerceIn(320, maxAvailW)
        var h = (w * 9) / 16
        if (h > maxAvailH) {
            h = maxAvailH
            w = (h * 16) / 9
        }

        val left = when (corner) {
            PipCorner.TOP_LEFT, PipCorner.BOTTOM_LEFT -> marginX
            PipCorner.TOP_RIGHT, PipCorner.BOTTOM_RIGHT -> (screenW - marginX - w).coerceAtLeast(marginX)
        }
        val top = when (corner) {
            PipCorner.TOP_LEFT, PipCorner.TOP_RIGHT -> marginY
            PipCorner.BOTTOM_LEFT, PipCorner.BOTTOM_RIGHT -> (screenH - marginY - h).coerceAtLeast(marginY)
        }
        return Rect(left, top, left + w, top + h)
    }

    fun resolveLauncherComponent(packageName: String, preferredActivity: String = ""): String? {
        if (preferredActivity.isNotBlank()) {
            val normalized = if (preferredActivity.startsWith(".")) {
                "$packageName$preferredActivity"
            } else preferredActivity
            return "$packageName/$normalized"
        }
        val pm = context.packageManager
        val intent = pm.getLeanbackLaunchIntentForPackage(packageName)
            ?: pm.getLaunchIntentForPackage(packageName)
            ?: return null
        val comp = intent.component ?: return null
        return "${comp.packageName}/${comp.className}"
    }

    fun appSupportsNativePip(packageName: String, activityName: String = ""): Boolean {
        return try {
            val pm = context.packageManager
            val compName = resolveLauncherComponent(packageName, activityName) ?: return false
            val cls = compName.substringAfter("/")
            val info = pm.getActivityInfo(android.content.ComponentName(packageName, cls), 0)
            (info.flags and FLAG_SUPPORTS_PICTURE_IN_PICTURE) != 0
        } catch (_: Exception) {
            false
        }
    }

    suspend fun launchAppInCornerPip(
        packageName: String,
        activityName: String = "",
        corner: PipCorner = PipCorner.BOTTOM_RIGHT,
        sizePreset: PipSize = PipSize.MEDIUM
    ): ShellResult = withContext(Dispatchers.IO) {
        val component = resolveLauncherComponent(packageName, activityName)
            ?: return@withContext ShellResult("", "No launcher activity found for $packageName", -1, false)

        unlockFreeformMultiWindow(force = false)
        val (screenW, screenH) = resolveRealDisplaySize()
        val rect = calculateCornerBounds(screenW, screenH, corner, sizePreset)

        // Android 10 am start --bounds expects space-separated left top right bottom
        val spaceCmd = "am start -n $component --windowingMode 5 --bounds ${rect.left} ${rect.top} ${rect.right} ${rect.bottom}"
        val primaryRes = adbManager.shell(spaceCmd)
        if (primaryRes.success && !primaryRes.combined.contains("Error", ignoreCase = true) && !primaryRes.combined.contains("Unknown option", ignoreCase = true)) {
            return@withContext primaryRes
        }

        // Fallback for vendor ROM builds expecting comma-separated bounds
        val commaCmd = "am start -n $component --windowingMode 5 --bounds ${rect.left},${rect.top},${rect.right},${rect.bottom}"
        val fallbackRes = adbManager.shell(commaCmd)
        if (fallbackRes.success && !fallbackRes.combined.contains("Error", ignoreCase = true)) {
            return@withContext fallbackRes
        }

        // Final freeform fallback without explicit bounds
        adbManager.shell("am start -n $component --windowingMode 5")
    }

    suspend fun expandAppFullscreen(packageName: String, activityName: String = ""): ShellResult {
        val component = resolveLauncherComponent(packageName, activityName)
            ?: return ShellResult("", "No launcher activity for $packageName", -1, false)
        return adbManager.shell("am start -n $component --windowingMode 1")
    }

    suspend fun sendToNativePip(): ShellResult {
        // Pressing HOME while a PiP-capable app is foregrounded triggers onUserLeaveHint() -> native PiP
        return adbManager.shell("input keyevent 3")
    }

    suspend fun setSystemBrightness(fraction0To1: Float): ShellResult {
        val value = (fraction0To1.coerceIn(0.08f, 1f) * 255f).toInt().coerceIn(20, 255)
        return adbManager.shell("settings put system screen_brightness $value")
    }

    suspend fun setAnimationScale(scale: Float): ShellResult {
        val s = String.format(Locale.US, "%.1f", scale)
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
