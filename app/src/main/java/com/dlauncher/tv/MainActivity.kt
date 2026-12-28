package com.dlauncher.tv

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.provider.OpenableColumns
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.dlauncher.tv.data.AppInfo
import com.dlauncher.tv.data.PipState
import com.dlauncher.tv.data.ScreenRoute
import com.dlauncher.tv.data.WidgetRefreshOption
import com.dlauncher.tv.server.CompanionEvent
import com.dlauncher.tv.server.CompanionService
import com.dlauncher.tv.ui.components.FloatingPipOverlay
import com.dlauncher.tv.ui.components.QrCompanionDialog
import com.dlauncher.tv.ui.components.VirtualMouseOverlay
import com.dlauncher.tv.ui.screens.AppsDrawerScreen
import com.dlauncher.tv.ui.screens.PowerHubScreen
import com.dlauncher.tv.ui.screens.SettingsScreen
import com.dlauncher.tv.ui.screens.WallpaperHomeScreen
import com.dlauncher.tv.ui.theme.DColors
import com.dlauncher.tv.ui.theme.DLauncherTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : ComponentActivity() {

    private lateinit var app: DLauncherApp

    private val lastInteractionMs = mutableLongStateOf(System.currentTimeMillis())
    private val currentRoute = mutableStateOf(ScreenRoute.HOME)
    private val showQrDialog = mutableStateOf(false)
    private val toastMessage = mutableStateOf<String?>(null)
    private val pipState = mutableStateOf(PipState())

    // Virtual mouse state
    private val virtualMouseActive = mutableStateOf(false)
    private val cursorX = mutableFloatStateOf(400f)
    private val cursorY = mutableFloatStateOf(300f)
    private var menuKeyDownAt = 0L

    // Sleep timer state
    private val sleepTimerRemainingMin = mutableStateOf<Int?>(null)
    private var sleepTimerJob: Job? = null

    // Document pickers (no brittle storage path hacking!)
    private val wallpaperPicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) importWallpaper(uri)
    }

    private val apkPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) sideloadApkFromUri(uri)
    }

    private val exportBackupLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) exportBackupToUri(uri)
    }

    private val importBackupLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) importBackupFromUri(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        app = applicationContext as DLauncherApp

        val dm = resources.displayMetrics
        cursorX.floatValue = dm.widthPixels * 0.5f
        cursorY.floatValue = dm.heightPixels * 0.5f

        if (app.preferencesStore.settings.value.companionServerEnabled) {
            runCatching { CompanionService.start(this) }
        }

        // Listen for real-time events pushed from the Phone QR Companion Server
        lifecycleScope.launch {
            app.companionEventBus.events.collect { event ->
                when (event) {
                    is CompanionEvent.OpenPip -> {
                        pipState.value = pipState.value.copy(
                            visible = true,
                            url = event.url,
                            title = event.title,
                            expandedFullscreen = false
                        )
                        showToast("Opened PiP: ${event.title}")
                    }
                    is CompanionEvent.AddWidget -> {
                        currentRoute.value = ScreenRoute.HOME
                        showToast("Added Widget: ${event.title}")
                    }
                    is CompanionEvent.ShowMessage -> showToast(event.message)
                    CompanionEvent.WallpaperUpdated -> showToast("Wallpaper updated")
                    CompanionEvent.AppsUpdated -> {
                        lifecycleScope.launch { app.appRepository.refreshApps() }
                    }
                }
            }
        }

        setContent {
            DLauncherTheme {
                val scope = rememberCoroutineScope()
                val settings by app.preferencesStore.settings.collectAsState()
                val health by app.systemMonitor.health.collectAsState()
                val adbState by app.adbManager.state.collectAsState()
                val adbLastError by app.adbManager.lastError.collectAsState()
                val adbLogs by app.adbManager.logs.collectAsState()
                val launchableApps by app.appRepository.launchableApps.collectAsState()
                val allInstalledApps by app.appRepository.allInstalledApps.collectAsState()
                val route by currentRoute
                val pip by pipState
                val qrOpen by showQrDialog
                val toast by toastMessage
                val mouseOn by virtualMouseActive
                val sleepRemaining by sleepTimerRemainingMin

                var stockLaunchers by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
                LaunchedEffect(route) {
                    if (route == ScreenRoute.POWER_HUB) {
                        stockLaunchers = withContext(Dispatchers.IO) {
                            app.adbCommands.detectStockLaunchers()
                        }
                    }
                }

                // Auto-clear toast pill after 3 seconds
                LaunchedEffect(toast) {
                    if (toast != null) {
                        delay(3000L)
                        toastMessage.value = null
                    }
                }

                // Idle Auto-Wallpaper Return timer
                LaunchedEffect(settings.idleTimeout, route, qrOpen) {
                    val timeoutSec = settings.idleTimeout.seconds
                    if (timeoutSec <= 0 || route == ScreenRoute.HOME || qrOpen) return@LaunchedEffect
                    while (true) {
                        delay(2000L)
                        val idleMs = System.currentTimeMillis() - lastInteractionMs.longValue
                        if (idleMs >= timeoutSec * 1000L) {
                            currentRoute.value = ScreenRoute.HOME
                            if (settings.autoFreezeIdleApps) {
                                scope.launch {
                                    app.adbCommands.boostRamAndCache(launchableApps)
                                }
                            }
                            break
                        }
                    }
                }

                val effectiveMode = remember(settings) { app.preferencesStore.effectiveMode(settings) }

                BackHandler(enabled = route != ScreenRoute.HOME || mouseOn || pip.expandedFullscreen) {
                    when {
                        mouseOn -> virtualMouseActive.value = false
                        pip.expandedFullscreen -> pipState.value = pip.copy(expandedFullscreen = false)
                        route != ScreenRoute.HOME -> currentRoute.value = ScreenRoute.HOME
                    }
                }

                Box(modifier = Modifier.fillMaxSize().background(DColors.Background)) {
                    Crossfade(targetState = route, label = "screenRoute") { screen ->
                        when (screen) {
                            ScreenRoute.HOME -> WallpaperHomeScreen(
                                settings = settings,
                                effectiveMode = effectiveMode,
                                health = health,
                                adbState = adbState,
                                launchableApps = launchableApps,
                                appRepository = app.appRepository,
                                onLaunchApp = { launchApp(it) },
                                onUnpinDockApp = { pkg ->
                                    app.preferencesStore.toggleDockPin(pkg)
                                    showToast("Unpinned from dock")
                                },
                                onLaunchFreeform = { launchInFreeform(it) },
                                onToggleClockFormat = {
                                    app.preferencesStore.update { it.copy(use24HourClock = !it.use24HourClock) }
                                },
                                onBoostRam = { triggerBoost(launchableApps) },
                                onOpenApps = { currentRoute.value = ScreenRoute.APPS },
                                onOpenPowerHub = { currentRoute.value = ScreenRoute.POWER_HUB },
                                onOpenSettings = { currentRoute.value = ScreenRoute.SETTINGS },
                                onOpenQrDialog = { showQrDialog.value = true },
                                onOpenPip = { url, title ->
                                    pipState.value = pipState.value.copy(
                                        visible = true,
                                        url = url,
                                        title = title,
                                        expandedFullscreen = false
                                    )
                                },
                                onAddWidgetUrl = { title, url ->
                                    app.preferencesStore.addWebWidgetUrl(title, url)
                                    showToast("Added live widget")
                                },
                                onToggleWidgetPreset = { id ->
                                    app.preferencesStore.toggleWidget(id)
                                }
                            )

                            ScreenRoute.APPS -> AppsDrawerScreen(
                                settings = settings,
                                apps = launchableApps,
                                appRepository = app.appRepository,
                                onBackHome = { currentRoute.value = ScreenRoute.HOME },
                                onRefreshApps = {
                                    scope.launch {
                                        app.appRepository.refreshApps()
                                        showToast("App list refreshed")
                                    }
                                },
                                onLaunchApp = { launchApp(it) },
                                onLaunchFreeform = { launchInFreeform(it) },
                                onToggleDockPin = { pkg ->
                                    app.preferencesStore.toggleDockPin(pkg)
                                    showToast("Updated Main Dock")
                                },
                                onToggleFavorite = { pkg ->
                                    app.preferencesStore.toggleFavorite(pkg)
                                    showToast("Updated Favorites")
                                },
                                onToggleHidden = { pkg ->
                                    app.preferencesStore.toggleHidden(pkg)
                                    showToast("Updated visibility")
                                },
                                onForceStopAndClear = { target ->
                                    scope.launch {
                                        val res = app.adbCommands.clearCache(target.packageName)
                                        showToast(if (res.success) "Stopped & cleared ${target.label}" else res.stderr)
                                    }
                                },
                                onOpenAppInfo = { app.appRepository.openAppInfo(it.packageName) },
                                onUninstallViaAdb = { target ->
                                    scope.launch {
                                        val res = app.adbCommands.uninstallPackage(target.packageName, target.label)
                                        if (res.success) {
                                            app.appRepository.refreshApps()
                                            showToast("Uninstalled ${target.label}")
                                        } else {
                                            showToast(res.stderr.ifBlank { res.stdout })
                                        }
                                    }
                                }
                            )

                            ScreenRoute.POWER_HUB -> PowerHubScreen(
                                settings = settings,
                                adbState = adbState,
                                adbLastError = adbLastError,
                                adbLogs = adbLogs,
                                allApps = allInstalledApps,
                                stockLaunchers = stockLaunchers,
                                sleepTimerRemainingMin = sleepRemaining,
                                onBackHome = { currentRoute.value = ScreenRoute.HOME },
                                onReconnectAdb = { host, port ->
                                    app.preferencesStore.update { it.copy(adbHost = host, adbPort = port) }
                                    app.adbManager.configureEndpoint(host, port)
                                    scope.launch {
                                        val ok = app.adbManager.connect(host, port)
                                        showToast(if (ok) "Connected to $host:$port" else "ADB connection failed")
                                    }
                                },
                                onBoostRam = { triggerBoost(launchableApps) },
                                onTrimCache = {
                                    scope.launch {
                                        val res = app.adbCommands.trimCaches()
                                        showToast(if (res.success) "Caches trimmed" else res.stderr)
                                    }
                                },
                                onRunDexopt = {
                                    showToast("Running ART dexopt in background...")
                                    scope.launch {
                                        val res = app.adbCommands.runDexopt()
                                        showToast(if (res.success) "Dexopt complete!" else res.stderr)
                                    }
                                },
                                onPickApkToSideload = {
                                    apkPicker.launch(arrayOf("application/vnd.android.package-archive", "*/*"))
                                },
                                onDisableApp = { target ->
                                    scope.launch {
                                        val res = app.adbCommands.disablePackage(target.packageName, target.label)
                                        if (res.success) {
                                            app.appRepository.refreshApps()
                                            stockLaunchers = withContext(Dispatchers.IO) {
                                                app.adbCommands.detectStockLaunchers()
                                            }
                                            showToast("Disabled ${target.label}")
                                        } else {
                                            showToast(res.stderr.ifBlank { res.stdout })
                                        }
                                    }
                                },
                                onUninstallApp = { target ->
                                    scope.launch {
                                        val res = app.adbCommands.uninstallPackage(target.packageName, target.label)
                                        if (res.success) {
                                            app.appRepository.refreshApps()
                                            showToast("Uninstalled ${target.label}")
                                        } else {
                                            showToast(res.stderr.ifBlank { res.stdout })
                                        }
                                    }
                                },
                                onRestorePackage = { pkg ->
                                    scope.launch {
                                        val res = app.adbCommands.restorePackage(pkg)
                                        app.appRepository.refreshApps()
                                        showToast(if (res.success) "Restored $pkg" else res.stderr)
                                    }
                                },
                                onSetHomeDefault = {
                                    scope.launch {
                                        val res = app.adbCommands.setDLauncherAsDefaultHome()
                                        showToast(if (res.success) "D Launcher set as Default Home" else res.stderr)
                                    }
                                },
                                onSetAnimationScale = { s ->
                                    scope.launch {
                                        val res = app.adbCommands.setAnimationScale(s)
                                        showToast(res.stdout.ifBlank { res.stderr })
                                    }
                                },
                                onUnlockFreeform = {
                                    scope.launch {
                                        val res = app.adbCommands.unlockFreeformMultiWindow()
                                        showToast(res.stdout.ifBlank { res.stderr })
                                    }
                                },
                                onSetForceLandscape = { enabled ->
                                    scope.launch {
                                        val res = app.adbCommands.setForceLandscape(enabled)
                                        showToast(if (res.success) "Orientation updated" else res.stderr)
                                    }
                                },
                                onSetSleepTimer = { mins -> startSleepTimer(mins) },
                                onAddMacro = { name, cmd ->
                                    app.preferencesStore.addMacro(name, cmd)
                                    showToast("Saved macro: $name")
                                },
                                onRemoveMacro = { id -> app.preferencesStore.removeMacro(id) },
                                onRunShellCommand = { cmd ->
                                    scope.launch {
                                        val res = app.adbCommands.rawCommand(cmd)
                                        showToast(if (res.success) "Done (exit 0)" else "Exit ${res.exitCode}")
                                    }
                                },
                                onClearLogs = { app.adbManager.clearLogs() },
                                onReboot = {
                                    scope.launch { app.adbCommands.reboot() }
                                },
                                onRebootRecovery = {
                                    scope.launch { app.adbCommands.rebootRecovery() }
                                },
                                onSleepNow = {
                                    scope.launch { app.adbCommands.sleepScreen() }
                                }
                            )

                            ScreenRoute.SETTINGS -> SettingsScreen(
                                settings = settings,
                                localIp = health.localIp,
                                onBackHome = { currentRoute.value = ScreenRoute.HOME },
                                onUpdateSettings = { transform -> app.preferencesStore.update(transform) },
                                onPickWallpaper = { wallpaperPicker.launch("image/*") },
                                onRemoveWallpaper = { path ->
                                    app.preferencesStore.removeWallpaper(path)
                                    showToast("Wallpaper removed")
                                },
                                onAddWidgetUrl = { title, url ->
                                    app.preferencesStore.addWebWidgetUrl(title, url)
                                    showToast("Widget added")
                                },
                                onToggleWidget = { id -> app.preferencesStore.toggleWidget(id) },
                                onCycleWidgetRefresh = { id ->
                                    app.preferencesStore.update { s ->
                                        s.copy(
                                            widgets = s.widgets.map { w ->
                                                if (w.id == id) {
                                                    val opts = WidgetRefreshOption.entries
                                                    val next = opts[(w.refreshInterval.ordinal + 1) % opts.size]
                                                    w.copy(refreshInterval = next)
                                                } else w
                                            }
                                        )
                                    }
                                },
                                onDeleteWidget = { id ->
                                    app.preferencesStore.removeWidget(id)
                                    showToast("Widget removed")
                                },
                                onToggleCompanionServer = { enabled ->
                                    toggleCompanionServer(enabled)
                                },
                                onOpenQrDialog = { showQrDialog.value = true },
                                onExportConfig = { exportBackupLauncher.launch("dlauncher-backup.json") },
                                onImportConfig = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) }
                            )
                        }
                    }

                    // Persistent Corner PiP Overlay (stays alive across screen navigation!)
                    FloatingPipOverlay(
                        state = pip,
                        onUpdate = { pipState.value = it },
                        onClose = { pipState.value = PipState() }
                    )

                    // Virtual Mouse Overlay (toggled by long-pressing Menu key)
                    VirtualMouseOverlay(
                        enabled = mouseOn,
                        xPx = cursorX.floatValue,
                        yPx = cursorY.floatValue
                    )

                    // QR Companion Dialog
                    if (qrOpen) {
                        QrCompanionDialog(
                            localIp = health.localIp,
                            port = settings.companionPort,
                            serverEnabled = settings.companionServerEnabled,
                            onToggleServer = { toggleCompanionServer(it) },
                            onDismiss = { showQrDialog.value = false }
                        )
                    }

                    // Floating Toast Pill
                    AnimatedVisibility(
                        visible = toast != null,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 26.dp)
                            .zIndex(120f)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .background(DColors.Surface.copy(alpha = 0.95f))
                                .border(1.dp, DColors.Accent, RoundedCornerShape(99.dp))
                                .padding(horizontal = 18.dp, vertical = 9.dp)
                        ) {
                            Text(
                                text = toast.orEmpty(),
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        app.systemMonitor.start()
        resetIdle()
    }

    override fun onPause() {
        app.systemMonitor.stop()
        super.onPause()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            currentRoute.value = ScreenRoute.HOME
        }
    }

    override fun dispatchTouchEvent(ev: MotionEvent?): Boolean {
        resetIdle()
        return super.dispatchTouchEvent(ev)
    }

    override fun dispatchGenericMotionEvent(ev: MotionEvent?): Boolean {
        resetIdle()
        return super.dispatchGenericMotionEvent(ev)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        resetIdle()
        val settings = app.preferencesStore.settings.value

        // Toggle virtual mouse by long-pressing MENU key
        if (settings.virtualMouseShortcutEnabled && event.keyCode == KeyEvent.KEYCODE_MENU) {
            if (event.action == KeyEvent.ACTION_DOWN) {
                if (event.repeatCount == 0) menuKeyDownAt = System.currentTimeMillis()
                else if (menuKeyDownAt > 0L && System.currentTimeMillis() - menuKeyDownAt >= 550L) {
                    menuKeyDownAt = 0L
                    virtualMouseActive.value = !virtualMouseActive.value
                    showToast(if (virtualMouseActive.value) "Virtual Mouse ON" else "Virtual Mouse OFF")
                    return true
                }
            } else if (event.action == KeyEvent.ACTION_UP) {
                menuKeyDownAt = 0L
            }
        }

        // Handle D-Pad pointer navigation while Virtual Mouse is active
        if (virtualMouseActive.value && event.action == KeyEvent.ACTION_DOWN) {
            val dm = resources.displayMetrics
            val step = if (event.repeatCount > 3) 42f else 22f
            when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_LEFT -> {
                    cursorX.floatValue = (cursorX.floatValue - step).coerceIn(0f, dm.widthPixels - 8f)
                    return true
                }
                KeyEvent.KEYCODE_DPAD_RIGHT -> {
                    cursorX.floatValue = (cursorX.floatValue + step).coerceIn(0f, dm.widthPixels - 8f)
                    return true
                }
                KeyEvent.KEYCODE_DPAD_UP -> {
                    cursorY.floatValue = (cursorY.floatValue - step).coerceIn(0f, dm.heightPixels - 8f)
                    return true
                }
                KeyEvent.KEYCODE_DPAD_DOWN -> {
                    cursorY.floatValue = (cursorY.floatValue + step).coerceIn(0f, dm.heightPixels - 8f)
                    return true
                }
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                    dispatchSyntheticTap(cursorX.floatValue, cursorY.floatValue)
                    return true
                }
                KeyEvent.KEYCODE_BACK -> {
                    virtualMouseActive.value = false
                    return true
                }
            }
        }

        // Remote Color Key shortcuts
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_PROG_RED -> {
                    triggerBoost(app.appRepository.launchableApps.value)
                    return true
                }
                KeyEvent.KEYCODE_PROG_GREEN -> {
                    currentRoute.value = ScreenRoute.APPS
                    return true
                }
                KeyEvent.KEYCODE_PROG_YELLOW -> {
                    val cur = pipState.value
                    pipState.value = if (cur.visible) cur.copy(visible = false) else PipState(visible = true, url = "https://m.youtube.com", title = "Corner YouTube")
                    return true
                }
                KeyEvent.KEYCODE_PROG_BLUE -> {
                    currentRoute.value = ScreenRoute.POWER_HUB
                    return true
                }
            }
        }

        return super.dispatchKeyEvent(event)
    }

    private fun dispatchSyntheticTap(x: Float, y: Float) {
        val now = SystemClock.uptimeMillis()
        val down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0)
        val up = MotionEvent.obtain(now, now + 45L, MotionEvent.ACTION_UP, x, y, 0)
        window.decorView.dispatchTouchEvent(down)
        window.decorView.dispatchTouchEvent(up)
        down.recycle()
        up.recycle()
    }

    private fun resetIdle() {
        lastInteractionMs.longValue = System.currentTimeMillis()
    }

    private fun showToast(message: String) {
        toastMessage.value = message
    }

    private fun launchApp(info: AppInfo) {
        val ok = app.appRepository.launchApp(info.packageName)
        if (!ok) showToast("Cannot launch ${info.label}")
    }

    private fun launchInFreeform(info: AppInfo) {
        lifecycleScope.launch {
            val res = app.adbCommands.launchInFreeform(info.componentName)
            if (!res.success) {
                showToast("Freeform failed (${res.stderr.ifBlank { "check ADB" }}) — opening normally")
                launchApp(info)
            } else {
                showToast("Launched ${info.label} in Corner Freeform")
            }
        }
    }

    private fun triggerBoost(apps: List<AppInfo>) {
        showToast("Boosting RAM & trimming cache...")
        lifecycleScope.launch {
            val res = app.adbCommands.boostRamAndCache(apps)
            app.systemMonitor.refreshNow()
            showToast(res.stdout.ifBlank { res.stderr })
        }
    }

    private fun toggleCompanionServer(enabled: Boolean) {
        app.preferencesStore.update { it.copy(companionServerEnabled = enabled) }
        if (enabled) {
            runCatching { CompanionService.start(this) }
            showToast("QR Companion Server started")
        } else {
            CompanionService.stop(this)
            showToast("QR Companion Server stopped")
        }
    }

    private fun startSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        if (minutes <= 0) {
            sleepTimerRemainingMin.value = null
            showToast("Sleep timer cancelled")
            return
        }
        sleepTimerRemainingMin.value = minutes
        showToast("Sleep timer set for $minutes min")
        sleepTimerJob = lifecycleScope.launch {
            var remaining = minutes
            while (remaining > 0) {
                delay(60_000L)
                remaining--
                sleepTimerRemainingMin.value = remaining
            }
            sleepTimerRemainingMin.value = null
            app.adbCommands.sleepScreen()
        }
    }

    private fun importWallpaper(uri: Uri) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val wallDir = File(filesDir, "wallpapers").apply { mkdirs() }
                val dest = File(wallDir, "wp_${System.currentTimeMillis()}.jpg")
                contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { output -> input.copyTo(output) }
                }
                app.preferencesStore.addWallpaper(dest.absolutePath)
                withContext(Dispatchers.Main) { showToast("Wallpaper added & applied") }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { showToast("Wallpaper import failed: ${e.message}") }
            }
        }
    }

    private fun sideloadApkFromUri(uri: Uri) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val name = queryDisplayName(uri)?.takeIf { it.isNotBlank() } ?: "sideload.apk"
                val dir = File(cacheDir, "uploads").apply { mkdirs() }
                val dest = File(dir, name.replace(Regex("[^a-zA-Z0-9._-]"), "_"))
                contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { output -> input.copyTo(output) }
                }
                withContext(Dispatchers.Main) { showToast("Installing $name via ADB...") }
                val res = app.adbCommands.installApk(dest)
                if (res.success) {
                    app.appRepository.refreshApps()
                    withContext(Dispatchers.Main) { showToast("Installed $name!") }
                } else {
                    withContext(Dispatchers.Main) {
                        openSystemApkInstaller(dest)
                        showToast("ADB unavailable — opened system installer")
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { showToast("Sideload failed: ${e.message}") }
            }
        }
    }

    private fun openSystemApkInstaller(apkFile: File) {
        try {
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", apkFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(intent)
        } catch (_: Exception) {
        }
    }

    private fun exportBackupToUri(uri: Uri) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val payload = app.preferencesStore.exportJson()
                contentResolver.openOutputStream(uri)?.use { it.write(payload.toByteArray()) }
                withContext(Dispatchers.Main) { showToast("Config backup exported!") }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { showToast("Export failed: ${e.message}") }
            }
        }
    }

    private fun importBackupFromUri(uri: Uri) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val text = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: throw IllegalStateException("Empty file")
                val result = app.preferencesStore.importJson(text)
                withContext(Dispatchers.Main) {
                    if (result.isSuccess) showToast("Config backup restored!")
                    else showToast("Invalid backup JSON")
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { showToast("Import failed: ${e.message}") }
            }
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        } catch (_: Exception) {
            null
        }
    }
}
