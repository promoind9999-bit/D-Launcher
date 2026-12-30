package com.dlauncher.tv.adb

import android.app.ActivityManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Rect
import com.dlauncher.tv.data.AppInfo
import com.dlauncher.tv.data.AppRepository
import com.dlauncher.tv.data.AppTier
import com.dlauncher.tv.data.PipCorner
import com.dlauncher.tv.data.PipDiagnostic
import com.dlauncher.tv.data.PipSize
import com.dlauncher.tv.data.PreferencesStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

data class PipLaunchOutcome(
    val launched: Boolean,
    val taskId: Int?,
    val actualWindowingMode: Int?,
    val forcedFullscreen: Boolean,
    val justEnabledFreeform: Boolean,
    val diagnostic: PipDiagnostic,
    val shellResult: ShellResult
)

class AdbCommands(
    private val context: Context,
    private val adbManager: AdbManager,
    private val preferencesStore: PreferencesStore,
    private val appRepository: AppRepository
) {
    private val _lastPipDiagnostic = MutableStateFlow<PipDiagnostic?>(null)
    val lastPipDiagnostic: StateFlow<PipDiagnostic?> = _lastPipDiagnostic.asStateFlow()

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
            // Optimistic instant UI removal — zero waiting for BroadcastReceiver
            appRepository.optimisticRemovePackage(packageName)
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
            // Optimistic instant UI removal from launcher & dock
            appRepository.optimisticMarkDisabled(packageName)
        }
        return res
    }

    suspend fun restorePackage(packageName: String): ShellResult {
        val installRes = adbManager.shell("cmd package install-existing $packageName")
        val enableRes = adbManager.shell("pm enable $packageName")
        val ok = installRes.success || enableRes.success
        if (ok) {
            preferencesStore.removeDebloatRecord(packageName)
            appRepository.refreshApps(pruneStale = false)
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

    // --- Android 10 Real App Corner PiP / Freeform Multi-Window + Diagnostics ---

    suspend fun getFreeformFlag(): String = withContext(Dispatchers.IO) {
        val r = adbManager.shell("settings get global enable_freeform_support")
        if (r.success) r.stdout.trim().ifBlank { "null" } else "error"
    }

    /**
     * Checks `enable_freeform_support`, enables all 3 Android 10 multi-window global flags
     * when missing, and returns Pair(ShellResult, wasJustEnabled).
     */
    suspend fun ensureFreeformEnabledWithStatus(force: Boolean = false): Pair<ShellResult, Boolean> =
        withContext(Dispatchers.IO) {
            val current = getFreeformFlag()
            if (!force && current == "1") {
                return@withContext ShellResult("enable_freeform_support=1 (already enabled)", "", 0, true) to false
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
            val wasJustEnabled = current != "1" && allOk
            val msg = if (allOk) {
                if (wasJustEnabled) {
                    "Freeform enabled! Android 10 TV boxes usually need ONE reboot for it to take effect."
                } else {
                    "Freeform Multi-Window flags verified (enable_freeform_support=1)."
                }
            } else {
                outputs.joinToString("\n").ifBlank { "Failed to update freeform flags" }
            }
            ShellResult(msg, "", if (allOk) 0 else -1, allOk) to wasJustEnabled
        }

    suspend fun unlockFreeformMultiWindow(force: Boolean = true): ShellResult {
        val (res, _) = ensureFreeformEnabledWithStatus(force = force)
        probeFreeformStatus()
        return res
    }

    suspend fun grantPipPermissions(packageName: String) {
        adbManager.shell("cmd appops set $packageName PICTURE_IN_PICTURE allow")
        adbManager.shell("appops set $packageName SYSTEM_ALERT_WINDOW allow")
    }

    suspend fun probeFreeformStatus(): PipDiagnostic = withContext(Dispatchers.IO) {
        val flag = getFreeformFlag()
        val stackOut = adbManager.shell("am stack list").combined.take(480)
        val prev = _lastPipDiagnostic.value
        val diag = PipDiagnostic(
            packageName = prev?.packageName.orEmpty(),
            appLabel = prev?.appLabel.orEmpty(),
            freeformFlag = flag,
            justEnabledFreeform = prev?.justEnabledFreeform ?: false,
            taskId = prev?.taskId,
            actualWindowingMode = prev?.actualWindowingMode,
            requestedBounds = prev?.requestedBounds.orEmpty(),
            rawOutput = stackOut.ifBlank { "No stack output (check ADB connection)" },
            forcedFullscreen = prev?.forcedFullscreen ?: false,
            timestampMs = System.currentTimeMillis()
        )
        _lastPipDiagnostic.value = diag
        diag
    }

    private suspend fun resolveRealDisplaySize(): Pair<Int, Int> {
        val dm = context.resources.displayMetrics
        val fallback = dm.widthPixels.coerceAtLeast(1280) to dm.heightPixels.coerceAtLeast(720)
        return try {
            val res = adbManager.shell("wm size")
            if (!res.success || res.stdout.isBlank()) return fallback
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
            val info = pm.getActivityInfo(ComponentName(packageName, cls), 0)
            (info.flags and FLAG_SUPPORTS_PICTURE_IN_PICTURE) != 0
        } catch (_: Exception) {
            false
        }
    }

    private data class ParsedTask(val taskId: Int, val windowingMode: Int?)

    /**
     * Parses taskId and active windowing mode for a package from `am stack list`
     * with fallback to `dumpsys activity activities`.
     */
    private suspend fun findTaskForPackage(packageName: String): Pair<ParsedTask?, String> {
        val stackRes = adbManager.shell("am stack list")
        val stackOut = stackRes.stdout
        if (stackOut.isNotBlank()) {
            var currentMode: Int? = null
            val lines = stackOut.lines()
            for (line in lines) {
                val trimmed = line.trim()
                if (trimmed.startsWith("Stack id=")) {
                    val modeMatch = Regex("""mode=(\d+)""").find(trimmed)
                        ?: Regex("""windowingMode=(\d+)""").find(trimmed)
                    currentMode = modeMatch?.groupValues?.get(1)?.toIntOrNull()
                }
                if (trimmed.startsWith("taskId=") && trimmed.contains(packageName)) {
                    val tid = Regex("""taskId=(\d+)""").find(trimmed)?.groupValues?.get(1)?.toIntOrNull()
                    if (tid != null) {
                        val lineMode = Regex("""mode=(\d+)""").find(trimmed)?.groupValues?.get(1)?.toIntOrNull()
                            ?: Regex("""windowingMode=(\d+)""").find(trimmed)?.groupValues?.get(1)?.toIntOrNull()
                            ?: currentMode
                        return ParsedTask(tid, lineMode) to stackOut.take(500)
                    }
                }
            }
        }

        // Fallback: parse `dumpsys activity activities`
        val dumpRes = adbManager.shell("dumpsys activity activities | grep -E \"TaskRecord|mWindowingMode|${packageName}\" | head -n 40")
        val dumpOut = dumpRes.stdout
        val trRegex = Regex("""TaskRecord\{[^}]*#(\d+)[^}]*${Regex.escape(packageName)}""")
        val taskId = trRegex.find(dumpOut)?.groupValues?.get(1)?.toIntOrNull()
            ?: Regex("""#(\d+).*${Regex.escape(packageName)}""").find(dumpOut)?.groupValues?.get(1)?.toIntOrNull()
        val mode = Regex("""mWindowingMode=(\d+)""").find(dumpOut)?.groupValues?.get(1)?.toIntOrNull()
            ?: Regex("""windowingMode=(\d+)""").find(dumpOut)?.groupValues?.get(1)?.toIntOrNull()

        val found = if (taskId != null) ParsedTask(taskId, mode) else null
        return found to (stackOut.ifBlank { dumpOut }).take(500)
    }

    /**
     * Complete Android 10 multi-step Corner PiP launch + explicit task resize + verification.
     */
    suspend fun launchAppInCornerPip(
        packageName: String,
        appLabel: String,
        activityName: String = "",
        corner: PipCorner = PipCorner.BOTTOM_RIGHT,
        sizePreset: PipSize = PipSize.MEDIUM
    ): PipLaunchOutcome = withContext(Dispatchers.IO) {
        val component = resolveLauncherComponent(packageName, activityName)
        if (component == null) {
            val diag = PipDiagnostic(
                packageName = packageName,
                appLabel = appLabel,
                rawOutput = "No launcher activity found for $packageName",
                timestampMs = System.currentTimeMillis()
            )
            _lastPipDiagnostic.value = diag
            return@withContext PipLaunchOutcome(false, null, null, false, false, diag, ShellResult("", diag.rawOutput, -1, false))
        }

        // Step 1: Check & enable Freeform flags + grant PiP/overlay appops
        val (_, justEnabled) = ensureFreeformEnabledWithStatus(force = false)
        val freeformFlag = getFreeformFlag()
        grantPipPermissions(packageName)

        // Step 2: Compute real corner bounds from `wm size` (fallback DisplayMetrics)
        val (screenW, screenH) = resolveRealDisplaySize()
        val rect = calculateCornerBounds(screenW, screenH, corner, sizePreset)
        val boundsStr = "${rect.left} ${rect.top} ${rect.right} ${rect.bottom}"

        // Step 3: Launch with FLAG_ACTIVITY_NEW_TASK (0x10000000) & windowingMode 5 (freeform)
        val launchCmd = "am start -n $component -f 0x10000000 --windowingMode 5"
        val launchRes = adbManager.shell(launchCmd)
        val rawLog = StringBuilder().apply {
            appendLine("$ $launchCmd")
            if (launchRes.combined.isNotBlank()) appendLine(launchRes.combined.trim())
        }

        // Step 4: Wait ~500ms for ActivityManager to create/attach task, then locate exact taskId
        delay(500L)
        var (taskInfo, stackSnippet) = findTaskForPackage(packageName)
        var taskId = taskInfo?.taskId
        var mode = taskInfo?.windowingMode

        if (taskId != null) {
            // Explicit Android 10 task resize
            val resizeCmd = "am task resize $taskId $boundsStr"
            val resizeRes = adbManager.shell(resizeCmd)
            rawLog.appendLine("$ $resizeCmd -> ${resizeRes.combined.trim().ifBlank { "exit=${resizeRes.exitCode}" }}")

            // If still forced fullscreen (mode=1), try explicit set-windowing-mode + resize
            if (mode == 1) {
                val modeCmd = "am task set-windowing-mode $taskId 5"
                val modeRes = adbManager.shell(modeCmd)
                rawLog.appendLine("$ $modeCmd -> ${modeRes.combined.trim().ifBlank { "exit=${modeRes.exitCode}" }}")
                delay(200L)
                adbManager.shell(resizeCmd)
            }

            // Step 5: Verify resulting windowing mode from `am stack list`
            val (verified, afterSnippet) = findTaskForPackage(packageName)
            mode = verified?.windowingMode ?: mode
            stackSnippet = afterSnippet
        } else {
            // Fallback try direct --bounds on start command if taskId could not be parsed
            val fallbackCmd = "am start -n $component -f 0x10000000 --windowingMode 5 --bounds $boundsStr"
            val fbRes = adbManager.shell(fallbackCmd)
            rawLog.appendLine("$ $fallbackCmd -> ${fbRes.combined.trim()}")
        }

        // Append stack snippet to diagnostics
        if (stackSnippet.isNotBlank()) {
            rawLog.appendLine("--- stack ---").append(stackSnippet.take(360))
        }

        val forcedFullscreen = (mode == 1) || (mode != null && mode != 5 && mode != 2)
        val diag = PipDiagnostic(
            packageName = packageName,
            appLabel = appLabel,
            freeformFlag = freeformFlag,
            justEnabledFreeform = justEnabled,
            taskId = taskId,
            actualWindowingMode = mode,
            requestedBounds = boundsStr,
            rawOutput = rawLog.toString().trim().take(900),
            forcedFullscreen = forcedFullscreen,
            timestampMs = System.currentTimeMillis()
        )
        _lastPipDiagnostic.value = diag

        PipLaunchOutcome(
            launched = launchRes.success,
            taskId = taskId,
            actualWindowingMode = mode,
            forcedFullscreen = forcedFullscreen,
            justEnabledFreeform = justEnabled,
            diagnostic = diag,
            shellResult = launchRes
        )
    }

    /**
     * Fast corner/size adjustment for an already-open freeform task via `am task resize`.
     */
    suspend fun resizeActiveTask(
        packageName: String,
        appLabel: String,
        activityName: String,
        taskId: Int?,
        corner: PipCorner,
        sizePreset: PipSize
    ): PipLaunchOutcome = withContext(Dispatchers.IO) {
        val (screenW, screenH) = resolveRealDisplaySize()
        val rect = calculateCornerBounds(screenW, screenH, corner, sizePreset)
        val boundsStr = "${rect.left} ${rect.top} ${rect.right} ${rect.bottom}"

        val resolvedTaskId = taskId ?: findTaskForPackage(packageName).first?.taskId
        if (resolvedTaskId != null) {
            val res = adbManager.shell("am task resize $resolvedTaskId $boundsStr")
            if (res.success && !res.combined.contains("Error", ignoreCase = true)) {
                val diag = PipDiagnostic(
                    packageName = packageName,
                    appLabel = appLabel,
                    freeformFlag = getFreeformFlag(),
                    taskId = resolvedTaskId,
                    actualWindowingMode = 5,
                    requestedBounds = boundsStr,
                    rawOutput = "am task resize $resolvedTaskId $boundsStr (ok)",
                    forcedFullscreen = false,
                    timestampMs = System.currentTimeMillis()
                )
                _lastPipDiagnostic.value = diag
                return@withContext PipLaunchOutcome(true, resolvedTaskId, 5, false, false, diag, res)
            }
        }
        launchAppInCornerPip(packageName, appLabel, activityName, corner, sizePreset)
    }

    /**
     * Grants PICTURE_IN_PICTURE appops and launches normally so pressing Home shrinks
     * supported apps (SmartTube, YouTube, VLC, etc.) into native Android corner PiP.
     */
    suspend fun launchForNativePip(packageName: String, activityName: String = ""): ShellResult =
        withContext(Dispatchers.IO) {
            grantPipPermissions(packageName)
            val component = resolveLauncherComponent(packageName, activityName)
                ?: return@withContext ShellResult("", "No launcher activity for $packageName", -1, false)
            adbManager.shell("am start -n $component -f 0x10000000 --windowingMode 1")
        }

    suspend fun expandAppFullscreen(packageName: String, activityName: String = ""): ShellResult {
        val component = resolveLauncherComponent(packageName, activityName)
            ?: return ShellResult("", "No launcher activity for $packageName", -1, false)
        return adbManager.shell("am start -n $component --windowingMode 1")
    }

    suspend fun sendToNativePip(): ShellResult = adbManager.shell("input keyevent 3")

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
