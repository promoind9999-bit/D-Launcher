package com.dlauncher.tv

import android.app.Activity
import android.app.ActivityOptions
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.dlauncher.tv.data.ActiveFreeformApp
import com.dlauncher.tv.data.AppInfo
import com.dlauncher.tv.data.LauncherMode
import com.dlauncher.tv.data.PinnedAndroidWidget
import com.dlauncher.tv.data.PipCorner
import com.dlauncher.tv.data.PipDiagnostic
import com.dlauncher.tv.data.PipSize
import com.dlauncher.tv.data.PipState
import com.dlauncher.tv.data.ScreenRoute
import com.dlauncher.tv.data.SlideshowIntervalOption
import com.dlauncher.tv.data.WallpaperOrderMode
import com.dlauncher.tv.server.CompanionEvent
import com.dlauncher.tv.server.CompanionService
import com.dlauncher.tv.ui.components.AndroidWidgetPickerDialog
import com.dlauncher.tv.ui.components.DActionChip
import com.dlauncher.tv.ui.components.FloatingPipOverlay
import com.dlauncher.tv.ui.components.LiveScorePickerDialog
import com.dlauncher.tv.ui.components.QrCompanionDialog
import com.dlauncher.tv.ui.components.QuickSettingsOverlay
import com.dlauncher.tv.ui.components.VirtualMouseOverlay
import com.dlauncher.tv.ui.components.WallpaperGalleryDialog
import com.dlauncher.tv.ui.screens.AppsDrawerScreen
import com.dlauncher.tv.ui.screens.PowerHubScreen
import com.dlauncher.tv.ui.screens.SettingsScreen
import com.dlauncher.tv.ui.screens.WallpaperHomeScreen
import com.dlauncher.tv.ui.theme.DColors
import com.dlauncher.tv.ui.theme.DLauncherTheme
import com.dlauncher.tv.util.openSystemSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.random.Random

class MainActivity : ComponentActivity() {

    private lateinit var app: DLauncherApp
    private lateinit var appWidgetManager: AppWidgetManager
    private lateinit var appWidgetHost: AppWidgetHost

    private var pendingWidgetInfo: AppWidgetProviderInfo? = null
    private var pendingWidgetLabel: String = ""
    private var pendingWidgetId: Int = -1

    private val lastInteractionMs = mutableLongStateOf(System.currentTimeMillis())
    private val currentRoute = mutableStateOf(ScreenRoute.HOME)
    private val dismissMenusSignal = mutableIntStateOf(0)
    private val showQrDialog = mutableStateOf(false)
    private val showControlCenter = mutableStateOf(false)
    private val showScorePicker = mutableStateOf(false)
    private val showAndroidWidgetPicker = mutableStateOf(false)
    private val showWallpaperGallery = mutableStateOf(false)
    private val pipDiagnosticDialog = mutableStateOf<Pair<AppInfo, PipDiagnostic>?>(null)
    private val toastMessage = mutableStateOf<String?>(null)

    // Web folder wallpaper scanning & slideshow state
    private val webScanStatus = mutableStateOf<String?>(null)
    private val isScanningWebFolder = mutableStateOf(false)
    private val wallpaperIndex = mutableIntStateOf(0)
    private val nextPreloadIndex = mutableIntStateOf(1)

    private val activeFreeformApp = mutableStateOf<ActiveFreeformApp?>(null)
    private val fallbackWebPip = mutableStateOf(PipState())

    private val virtualMouseActive = mutableStateOf(false)
    private val cursorX = mutableFloatStateOf(400f)
    private val cursorY = mutableFloatStateOf(300f)
    private var menuKeyDownAt = 0L

    private val sleepTimerRemainingMin = mutableStateOf<Int?>(null)
    private var sleepTimerJob: Job? = null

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

    private val bindWidgetLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val info = pendingWidgetInfo
        val widgetId = pendingWidgetId
        if (result.resultCode == Activity.RESULT_OK && info != null && widgetId != -1) {
            configureOrFinalizeWidget(widgetId, info, pendingWidgetLabel)
        } else {
            if (widgetId != -1) runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
            clearPendingWidget()
            showToast("Widget binding cancelled")
        }
    }

    private val configureWidgetLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val info = pendingWidgetInfo
        val widgetId = pendingWidgetId
        if (result.resultCode == Activity.RESULT_OK && info != null && widgetId != -1) {
            saveBoundWidget(widgetId, info, pendingWidgetLabel)
        } else {
            if (widgetId != -1) runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
            clearPendingWidget()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        app = applicationContext as DLauncherApp
        appWidgetManager = AppWidgetManager.getInstance(this)
        appWidgetHost = AppWidgetHost(this, APPWIDGET_HOST_ID)

        // Register real-time package change BroadcastReceiver (install/remove/replace/disable/enable)
        app.appRepository.registerPackageReceiver(this)

        val dm = resources.displayMetrics
        cursorX.floatValue = dm.widthPixels * 0.5f
        cursorY.floatValue = dm.heightPixels * 0.5f

        if (app.preferencesStore.settings.value.companionServerEnabled) {
            runCatching { CompanionService.start(this) }
        }

        // Lifecycle-aware polling & wallpaper slideshow: starts on STARTED, pauses immediately on STOPPED
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                app.systemMonitor.start()
                if (app.preferencesStore.settings.value.pinnedScorePills.isNotEmpty()) {
                    app.liveScoreRepository.startAutoRefresh(30_000L)
                }
                val slideshowJob = launch {
                    while (true) {
                        val s = app.preferencesStore.settings.value
                        val intervalSec = s.wallpaperSlideshowInterval.seconds
                        val poolSize = s.wallpaperPaths.size + s.webWallpaperUrls.size
                        if (intervalSec > 0 && poolSize > 1) {
                            delay(intervalSec * 1000L)
                            advanceWallpaper()
                        } else {
                            delay(2000L)
                        }
                    }
                }
                try {
                    kotlinx.coroutines.awaitCancellation()
                } finally {
                    slideshowJob.cancel()
                    app.systemMonitor.stop()
                    app.liveScoreRepository.stopAutoRefresh()
                }
            }
        }

        lifecycleScope.launch {
            app.companionEventBus.events.collect { event ->
                when (event) {
                    is CompanionEvent.OpenPip -> {
                        fallbackWebPip.value = fallbackWebPip.value.copy(
                            visible = true,
                            url = event.url,
                            title = event.title,
                            expandedFullscreen = false
                        )
                        showToast("Opened fallback PiP: ${event.title}")
                    }
                    is CompanionEvent.AddWidget -> {
                        currentRoute.value = ScreenRoute.HOME
                        showToast("Added Widget: ${event.title}")
                    }
                    is CompanionEvent.ShowMessage -> showToast(event.message)
                    CompanionEvent.WallpaperUpdated -> showToast("Wallpaper updated")
                    CompanionEvent.AppsUpdated -> {
                        lifecycleScope.launch(Dispatchers.IO) { app.appRepository.refreshApps(pruneStale = true) }
                    }
                }
            }
        }

        setContent {
            DLauncherTheme {
                val scope = rememberCoroutineScope()
                val settings by app.preferencesStore.settings.collectAsState()
                val healthState = app.systemMonitor.health.collectAsState()
                val adbStateHolder = app.adbManager.state.collectAsState()
                val adbLastError by app.adbManager.lastError.collectAsState()
                val adbLogs by app.adbManager.logs.collectAsState()
                val launchableApps by app.appRepository.launchableApps.collectAsState()
                val allInstalledApps by app.appRepository.allInstalledApps.collectAsState()
                val liveMatches by app.liveScoreRepository.matches.collectAsState()
                val scoresLoading by app.liveScoreRepository.isLoading.collectAsState()
                val scoresError by app.liveScoreRepository.errorMessage.collectAsState()
                val lastPipDiag by app.adbCommands.lastPipDiagnostic.collectAsState()

                val route by currentRoute
                val menuDismissTick by dismissMenusSignal
                val freeformApp by activeFreeformApp
                val webPip by fallbackWebPip
                val qrOpen by showQrDialog
                val ccOpen by showControlCenter
                val scorePickerOpen by showScorePicker
                val widgetPickerOpen by showAndroidWidgetPicker
                val galleryOpen by showWallpaperGallery
                val pipDiagPair by pipDiagnosticDialog
                val toast by toastMessage
                val mouseOn by virtualMouseActive
                val sleepRemaining by sleepTimerRemainingMin
                val scanStatus by webScanStatus
                val scanningWeb by isScanningWebFolder
                val curWallIdx by wallpaperIndex
                val preloadIdx by nextPreloadIndex

                val allWallpaperSources = remember(settings.wallpaperPaths, settings.webWallpaperUrls) {
                    (settings.wallpaperPaths + settings.webWallpaperUrls).distinct()
                }
                val activeWallpaperSource = remember(
                    settings.activeWallpaperPath,
                    allWallpaperSources,
                    settings.wallpaperSlideshowInterval,
                    curWallIdx
                ) {
                    when {
                        settings.wallpaperSlideshowInterval != SlideshowIntervalOption.OFF && allWallpaperSources.isNotEmpty() ->
                            allWallpaperSources[curWallIdx % allWallpaperSources.size]
                        !settings.activeWallpaperPath.isNullOrBlank() -> settings.activeWallpaperPath
                        else -> null
                    }
                }
                val nextWallpaperPreloadSource = remember(allWallpaperSources, preloadIdx, settings.wallpaperSlideshowInterval) {
                    if (allWallpaperSources.size > 1 && settings.wallpaperSlideshowInterval != SlideshowIntervalOption.OFF) {
                        allWallpaperSources[preloadIdx % allWallpaperSources.size]
                    } else null
                }

                var stockLaunchers by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
                LaunchedEffect(route) {
                    if (route == ScreenRoute.POWER_HUB) {
                        stockLaunchers = withContext(Dispatchers.IO) {
                            app.adbCommands.detectStockLaunchers()
                        }
                    }
                }

                LaunchedEffect(toast) {
                    if (toast != null) {
                        delay(3000L)
                        toastMessage.value = null
                    }
                }

                LaunchedEffect(settings.idleTimeout, route, qrOpen, ccOpen, scorePickerOpen, widgetPickerOpen, galleryOpen, pipDiagPair) {
                    val timeoutSec = settings.idleTimeout.seconds
                    if (timeoutSec <= 0 || route == ScreenRoute.HOME || qrOpen || ccOpen || scorePickerOpen || widgetPickerOpen || galleryOpen || pipDiagPair != null) {
                        return@LaunchedEffect
                    }
                    while (true) {
                        delay(2000L)
                        val idleMs = System.currentTimeMillis() - lastInteractionMs.longValue
                        if (idleMs >= timeoutSec * 1000L) {
                            currentRoute.value = ScreenRoute.HOME
                            if (settings.autoFreezeIdleApps) {
                                scope.launch { app.adbCommands.boostRamAndCache(launchableApps) }
                            }
                            break
                        }
                    }
                }

                val effectiveMode = remember(settings) { app.preferencesStore.effectiveMode(settings) }

                BackHandler(
                    enabled = route != ScreenRoute.HOME || mouseOn || webPip.expandedFullscreen ||
                        ccOpen || scorePickerOpen || widgetPickerOpen || galleryOpen || pipDiagPair != null
                ) {
                    when {
                        mouseOn -> virtualMouseActive.value = false
                        pipDiagPair != null -> pipDiagnosticDialog.value = null
                        galleryOpen -> showWallpaperGallery.value = false
                        ccOpen -> showControlCenter.value = false
                        scorePickerOpen -> showScorePicker.value = false
                        widgetPickerOpen -> showAndroidWidgetPicker.value = false
                        webPip.expandedFullscreen -> fallbackWebPip.value = webPip.copy(expandedFullscreen = false)
                        route != ScreenRoute.HOME -> currentRoute.value = ScreenRoute.HOME
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(DColors.Background)
                ) {
                    AnimatedContent(
                        targetState = route,
                        transitionSpec = {
                            (fadeIn() + scaleIn(initialScale = 0.98f) + slideInVertically { it / 32 })
                                .togetherWith(fadeOut() + slideOutVertically { it / 32 })
                        },
                        label = "screenTransition"
                    ) { screen ->
                        when (screen) {
                            ScreenRoute.HOME -> WallpaperHomeScreen(
                                settings = settings,
                                effectiveMode = effectiveMode,
                                healthState = healthState,
                                adbState = adbStateHolder,
                                launchableApps = launchableApps,
                                appRepository = app.appRepository,
                                webWallpaperRepository = app.webWallpaperRepository,
                                activeWallpaperSource = activeWallpaperSource,
                                nextWallpaperPreloadSource = nextWallpaperPreloadSource,
                                liveMatches = liveMatches,
                                appWidgetHost = appWidgetHost,
                                appWidgetManager = appWidgetManager,
                                activeFreeformApp = freeformApp,
                                dismissMenusSignal = menuDismissTick,
                                onLaunchApp = { launchApp(it) },
                                onToggleDockPin = { pkg ->
                                    app.preferencesStore.toggleDockPin(pkg)
                                    val nowPinned = pkg in app.preferencesStore.settings.value.pinnedDockPackages
                                    showToast(if (nowPinned) "Pinned to Dock" else "Removed from Home")
                                },
                                onMoveDockApp = { pkg, delta -> app.preferencesStore.moveDockApp(pkg, delta) },
                                onForceStopAndClear = { target ->
                                    scope.launch {
                                        val res = app.adbCommands.clearCache(target.packageName)
                                        showToast(if (res.success) "Stopped & cleared ${target.label}" else res.stderr)
                                    }
                                },
                                onOpenAppInfo = { target -> app.appRepository.openAppInfo(target.packageName) },
                                onLaunchCornerPip = { launchAppInCornerPip(it) },
                                onFreeformMoveCorner = { moveFreeformCorner() },
                                onFreeformCycleSize = { cycleFreeformSize() },
                                onFreeformExpand = { expandFreeformFullscreen() },
                                onFreeformNativePip = { sendFreeformToNativePip() },
                                onFreeformClose = { closeFreeformApp() },
                                onToggleClockFormat = {
                                    app.preferencesStore.update { it.copy(use24HourClock = !it.use24HourClock) }
                                },
                                onOpenControlCenter = { showControlCenter.value = true },
                                onOpenScorePicker = {
                                    showScorePicker.value = true
                                    app.liveScoreRepository.startAutoRefresh(30_000L)
                                    scope.launch { app.liveScoreRepository.refreshNow() }
                                },
                                onCycleScoreCorner = { id -> app.preferencesStore.cycleScorePillCorner(id) },
                                onToggleScoreStyle = { id -> app.preferencesStore.toggleScorePillStyle(id) },
                                onUnpinScore = { id ->
                                    app.preferencesStore.unpinScoreMatch(id)
                                    showToast("Score pill removed")
                                },
                                onOpenAndroidWidgetPicker = { showAndroidWidgetPicker.value = true },
                                onCycleAndroidWidgetSize = { id -> app.preferencesStore.cycleAndroidWidgetSize(id) },
                                onRemoveAndroidWidget = { id -> removeAndroidWidget(id) },
                                onDismissFamilyNotice = {
                                    app.preferencesStore.update { it.copy(showFamilyNoticePill = false) }
                                },
                                onOpenApps = { currentRoute.value = ScreenRoute.APPS },
                                onOpenPowerHub = { currentRoute.value = ScreenRoute.POWER_HUB },
                                onOpenSettings = { currentRoute.value = ScreenRoute.SETTINGS },
                                onOpenSystemSettings = {
                                    if (!openSystemSettings(this@MainActivity)) {
                                        showToast("Could not open System Settings")
                                    }
                                },
                                onOpenQrDialog = { showQrDialog.value = true }
                            )

                            ScreenRoute.APPS -> AppsDrawerScreen(
                                settings = settings,
                                apps = launchableApps,
                                appRepository = app.appRepository,
                                dismissMenusSignal = menuDismissTick,
                                onBackHome = { currentRoute.value = ScreenRoute.HOME },
                                onRefreshApps = {
                                    scope.launch(Dispatchers.IO) {
                                        app.appRepository.refreshApps(pruneStale = true)
                                        withContext(Dispatchers.Main) { showToast("App list refreshed") }
                                    }
                                },
                                onLaunchApp = { launchApp(it) },
                                onLaunchCornerPip = { launchAppInCornerPip(it) },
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
                                        showToast(
                                            if (res.success && !res.stdout.contains("Failure", ignoreCase = true)) {
                                                "Uninstalled ${target.label}"
                                            } else {
                                                res.stderr.ifBlank { res.stdout }
                                            }
                                        )
                                    }
                                }
                            )

                            ScreenRoute.POWER_HUB -> PowerHubScreen(
                                settings = settings,
                                adbState = adbStateHolder.value,
                                adbLastError = adbLastError,
                                adbLogs = adbLogs,
                                allApps = allInstalledApps,
                                stockLaunchers = stockLaunchers,
                                pipDiagnostic = lastPipDiag,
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
                                        showToast(
                                            if (res.success && !res.stdout.contains("Failure", ignoreCase = true)) {
                                                "Uninstalled ${target.label}"
                                            } else {
                                                res.stderr.ifBlank { res.stdout }
                                            }
                                        )
                                    }
                                },
                                onRestorePackage = { pkg ->
                                    scope.launch {
                                        val res = app.adbCommands.restorePackage(pkg)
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
                                        val res = app.adbCommands.unlockFreeformMultiWindow(force = true)
                                        showToast(res.stdout.ifBlank { res.stderr })
                                    }
                                },
                                onProbeFreeform = {
                                    scope.launch {
                                        val d = app.adbCommands.probeFreeformStatus()
                                        showToast("freeform=${d.freeformFlag} • mode=${d.actualWindowingMode ?: "?"}")
                                    }
                                },
                                onSetForceLandscape = { enabled ->
                                    scope.launch {
                                        val res = app.adbCommands.setForceLandscape(enabled)
                                        showToast(if (res.success) "Orientation updated" else res.stderr)
                                    }
                                },
                                onSetDefaultPipCorner = { c ->
                                    app.preferencesStore.update { it.copy(defaultPipCorner = c) }
                                },
                                onSetDefaultPipSize = { s ->
                                    app.preferencesStore.update { it.copy(defaultPipSize = s) }
                                },
                                onOpenFallbackWebPip = { url, title ->
                                    fallbackWebPip.value = PipState(
                                        visible = true,
                                        url = url,
                                        title = title,
                                        corner = settings.defaultPipCorner,
                                        size = settings.defaultPipSize
                                    )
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
                                onReboot = { scope.launch { app.adbCommands.reboot() } },
                                onRebootRecovery = { scope.launch { app.adbCommands.rebootRecovery() } },
                                onSleepNow = { scope.launch { app.adbCommands.sleepScreen() } }
                            )

                            ScreenRoute.SETTINGS -> SettingsScreen(
                                settings = settings,
                                localIp = healthState.value.localIp,
                                webScanStatus = scanStatus,
                                isScanningWebFolder = scanningWeb,
                                dismissMenusSignal = menuDismissTick,
                                onBackHome = { currentRoute.value = ScreenRoute.HOME },
                                onOpenSystemSettings = {
                                    if (!openSystemSettings(this@MainActivity)) {
                                        showToast("Could not open System Settings")
                                    }
                                },
                                onUpdateSettings = { transform -> app.preferencesStore.update(transform) },
                                onPickWallpaper = { wallpaperPicker.launch("image/*") },
                                onOpenWallpaperGallery = { showWallpaperGallery.value = true },
                                onFetchWebFolder = { rawUrl -> fetchWebWallpaperFolder(rawUrl) },
                                onNextWallpaper = { advanceWallpaper(manual = true) },
                                onRemoveWallpaper = { path ->
                                    app.preferencesStore.removeWallpaper(path)
                                    showToast("Wallpaper removed")
                                },
                                onOpenScorePicker = {
                                    showScorePicker.value = true
                                    scope.launch { app.liveScoreRepository.refreshNow() }
                                },
                                onOpenAndroidWidgetPicker = { showAndroidWidgetPicker.value = true },
                                onToggleCompanionServer = { enabled -> toggleCompanionServer(enabled) },
                                onOpenQrDialog = { showQrDialog.value = true },
                                onExportConfig = { exportBackupLauncher.launch("dlauncher-backup.json") },
                                onImportConfig = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) }
                            )
                        }
                    }

                    if (settings.dimLevel > 0.01f) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = settings.dimLevel.coerceIn(0f, 0.72f)))
                                .zIndex(80f)
                        )
                    }

                    FloatingPipOverlay(
                        state = webPip,
                        onUpdate = { fallbackWebPip.value = it },
                        onClose = { fallbackWebPip.value = PipState() }
                    )

                    VirtualMouseOverlay(
                        enabled = mouseOn,
                        xPx = cursorX.floatValue,
                        yPx = cursorY.floatValue
                    )

                    if (ccOpen) {
                        QuickSettingsOverlay(
                            mode = effectiveMode,
                            health = healthState.value,
                            adbState = adbStateHolder.value,
                            dimLevel = settings.dimLevel,
                            hasActiveFreeform = freeformApp != null,
                            canAdvanceWallpaper = allWallpaperSources.size > 1,
                            onDismiss = { showControlCenter.value = false },
                            onDimChange = { dim ->
                                app.preferencesStore.update { it.copy(dimLevel = dim) }
                                scope.launch { app.adbCommands.setSystemBrightness(1f - dim) }
                            },
                            onBoostRam = { triggerBoost(launchableApps) },
                            onCycleMode = {
                                val modes = LauncherMode.entries
                                val next = modes[(settings.launcherMode.ordinal + 1) % modes.size]
                                app.preferencesStore.update { it.copy(launcherMode = next) }
                                showToast("${next.label} Mode")
                            },
                            onNextWallpaper = { advanceWallpaper(manual = true) },
                            onOpenPipPicker = {
                                currentRoute.value = ScreenRoute.APPS
                                showToast("Long-press any app -> Open in Corner PiP")
                            },
                            onAddLiveScore = {
                                showScorePicker.value = true
                                scope.launch { app.liveScoreRepository.refreshNow() }
                            },
                            onAddAndroidWidget = { showAndroidWidgetPicker.value = true },
                            onOpenQr = { showQrDialog.value = true },
                            onOpenPowerHub = { currentRoute.value = ScreenRoute.POWER_HUB },
                            onOpenSettings = { currentRoute.value = ScreenRoute.SETTINGS },
                            onOpenSystemSettings = {
                                if (!openSystemSettings(this@MainActivity)) {
                                    showToast("Could not open System Settings")
                                }
                            },
                            onSleep = { scope.launch { app.adbCommands.sleepScreen() } },
                            onReboot = { scope.launch { app.adbCommands.reboot() } }
                        )
                    }

                    if (galleryOpen) {
                        WallpaperGalleryDialog(
                            sources = allWallpaperSources,
                            activeSource = activeWallpaperSource,
                            webWallpaperRepository = app.webWallpaperRepository,
                            onApplyWallpaper = { src ->
                                val idx = allWallpaperSources.indexOf(src)
                                if (idx >= 0) wallpaperIndex.intValue = idx
                                app.preferencesStore.update { it.copy(activeWallpaperPath = src) }
                                showToast("Wallpaper applied")
                            },
                            onDismiss = { showWallpaperGallery.value = false }
                        )
                    }

                    if (scorePickerOpen) {
                        LiveScorePickerDialog(
                            matches = liveMatches,
                            pinnedIds = settings.pinnedScorePills.map { it.matchId }.toSet(),
                            isLoading = scoresLoading,
                            errorMessage = scoresError,
                            onRefresh = { scope.launch { app.liveScoreRepository.refreshNow() } },
                            onTogglePin = { match ->
                                val alreadyPinned = settings.pinnedScorePills.any { it.matchId == match.id }
                                if (alreadyPinned) {
                                    app.preferencesStore.unpinScoreMatch(match.id)
                                    showToast("Unpinned ${match.shortName}")
                                } else {
                                    app.preferencesStore.pinScoreMatch(match, settings.defaultPipCorner)
                                    app.liveScoreRepository.startAutoRefresh(30_000L)
                                    showToast("Pinned ${match.shortName}")
                                }
                            },
                            onDismiss = { showScorePicker.value = false }
                        )
                    }

                    if (widgetPickerOpen) {
                        AndroidWidgetPickerDialog(
                            appWidgetManager = appWidgetManager,
                            onPickWidget = { info, label -> startBindingWidget(info, label) },
                            onDismiss = { showAndroidWidgetPicker.value = false }
                        )
                    }

                    if (qrOpen) {
                        QrCompanionDialog(
                            localIp = healthState.value.localIp,
                            port = settings.companionPort,
                            serverEnabled = settings.companionServerEnabled,
                            onToggleServer = { toggleCompanionServer(it) },
                            onDismiss = { showQrDialog.value = false }
                        )
                    }

                    // Verified Android 10 Corner PiP Diagnostics / One-Tap Reboot Dialog
                    pipDiagPair?.let { (targetApp, diag) ->
                        AlertDialog(
                            onDismissRequest = { pipDiagnosticDialog.value = null },
                            containerColor = DColors.Surface,
                            title = {
                                Text(
                                    text = if (diag.justEnabledFreeform) {
                                        "Reboot Required for Freeform"
                                    } else {
                                        "Corner PiP Forced Fullscreen"
                                    },
                                    color = DColors.Warning,
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = if (diag.justEnabledFreeform) {
                                            "Android 10 requires one reboot after enabling Freeform windows. Reboot now, then try Corner PiP again."
                                        } else {
                                            "Your TV box firmware kept ${targetApp.label} in fullscreen (mode=${diag.actualWindowingMode ?: "?"}, freeform=${diag.freeformFlag}, taskId=${diag.taskId ?: "?"}). You can check full diagnostics in Power Hub or use Native PiP instead (press Home inside SmartTube/YouTube/VLC to shrink into a corner)."
                                        },
                                        color = DColors.TextSecondary,
                                        fontSize = 12.sp
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0xFF040609))
                                            .padding(8.dp)
                                    ) {
                                        Text(
                                            text = diag.rawOutput.take(340),
                                            color = Color(0xFFCBD5E1),
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Monospace
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (diag.justEnabledFreeform) {
                                            DActionChip(
                                                label = "Reboot Now",
                                                selected = true,
                                                accentColor = DColors.Warning,
                                                onClick = {
                                                    pipDiagnosticDialog.value = null
                                                    scope.launch { app.adbCommands.reboot() }
                                                }
                                            )
                                        }
                                        DActionChip(
                                            label = "Try Native PiP",
                                            selected = !diag.justEnabledFreeform,
                                            onClick = {
                                                pipDiagnosticDialog.value = null
                                                scope.launch {
                                                    app.adbCommands.launchForNativePip(targetApp.packageName, targetApp.activityName)
                                                    showToast("Press HOME inside ${targetApp.label} to shrink to corner PiP")
                                                }
                                            }
                                        )
                                        DActionChip(
                                            label = "Diagnostics",
                                            onClick = {
                                                pipDiagnosticDialog.value = null
                                                currentRoute.value = ScreenRoute.POWER_HUB
                                            }
                                        )
                                    }
                                }
                            },
                            confirmButton = {
                                DActionChip(label = "Close", onClick = { pipDiagnosticDialog.value = null })
                            }
                        )
                    }

                    AnimatedVisibility(
                        visible = toast != null,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 26.dp)
                            .zIndex(140f)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .background(DColors.Surface.copy(alpha = 0.96f))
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

    override fun onStart() {
        super.onStart()
        runCatching { appWidgetHost.startListening() }
    }

    override fun onStop() {
        runCatching { appWidgetHost.stopListening() }
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        resetIdle()
        // Silent background diff (zero spinner, zero flicker) catching external package changes
        lifecycleScope.launch(Dispatchers.IO) {
            app.appRepository.refreshApps(pruneStale = true)
        }
    }

    override fun onPause() {
        // Dismiss stale popups/context menus cleanly when leaving launcher
        dismissMenusSignal.intValue++
        showControlCenter.value = false
        showQrDialog.value = false
        showScorePicker.value = false
        showAndroidWidgetPicker.value = false
        showWallpaperGallery.value = false
        super.onPause()
    }

    override fun onDestroy() {
        app.appRepository.unregisterPackageReceiver(this)
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            currentRoute.value = ScreenRoute.HOME
            dismissMenusSignal.intValue++
            showControlCenter.value = false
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
                    showControlCenter.value = !showControlCenter.value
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

    private fun startBindingWidget(info: AppWidgetProviderInfo, label: String) {
        try {
            val widgetId = appWidgetHost.allocateAppWidgetId()
            pendingWidgetInfo = info
            pendingWidgetLabel = label
            pendingWidgetId = widgetId

            val bound = appWidgetManager.bindAppWidgetIdIfAllowed(widgetId, info.provider)
            if (bound) {
                configureOrFinalizeWidget(widgetId, info, label)
            } else {
                val bindIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                }
                bindWidgetLauncher.launch(bindIntent)
            }
        } catch (e: Exception) {
            clearPendingWidget()
            showToast("Cannot add widget: ${e.message}")
        }
    }

    private fun configureOrFinalizeWidget(widgetId: Int, info: AppWidgetProviderInfo, label: String) {
        if (info.configure != null) {
            try {
                val cfgIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
                    component = info.configure
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                }
                configureWidgetLauncher.launch(cfgIntent)
            } catch (_: Exception) {
                saveBoundWidget(widgetId, info, label)
            }
        } else {
            saveBoundWidget(widgetId, info, label)
        }
    }

    private fun saveBoundWidget(widgetId: Int, info: AppWidgetProviderInfo, label: String) {
        app.preferencesStore.addAndroidWidget(
            PinnedAndroidWidget(
                appWidgetId = widgetId,
                providerPackage = info.provider.packageName,
                providerClass = info.provider.className,
                label = label
            )
        )
        clearPendingWidget()
        currentRoute.value = ScreenRoute.HOME
        showToast("Pinned widget: $label")
    }

    private fun removeAndroidWidget(widgetId: Int) {
        runCatching { appWidgetHost.deleteAppWidgetId(widgetId) }
        app.preferencesStore.removeAndroidWidget(widgetId)
        showToast("Widget removed")
    }

    private fun clearPendingWidget() {
        pendingWidgetInfo = null
        pendingWidgetLabel = ""
        pendingWidgetId = -1
    }

    // --- Real App Android 10 Corner PiP (multi-step + explicit task resize + diagnostics) ---

    private fun launchAppInCornerPip(info: AppInfo) {
        val settings = app.preferencesStore.settings.value
        val corner = settings.defaultPipCorner
        val size = settings.defaultPipSize
        val supportsPip = app.adbCommands.appSupportsNativePip(info.packageName, info.activityName)

        showToast("Launching ${info.label} in ${corner.label} PiP...")
        lifecycleScope.launch {
            val outcome = app.adbCommands.launchAppInCornerPip(
                packageName = info.packageName,
                appLabel = info.label,
                activityName = info.activityName,
                corner = corner,
                sizePreset = size
            )
            if (outcome.launched) {
                app.preferencesStore.recordAppLaunch(info.packageName)
                activeFreeformApp.value = ActiveFreeformApp(
                    packageName = info.packageName,
                    label = info.label,
                    activityName = info.activityName,
                    corner = corner,
                    size = size,
                    supportsNativePip = supportsPip,
                    taskId = outcome.taskId,
                    windowingMode = outcome.actualWindowingMode
                )
                if (outcome.forcedFullscreen || outcome.justEnabledFreeform) {
                    pipDiagnosticDialog.value = info to outcome.diagnostic
                } else {
                    showToast("${info.label} floating (task ${outcome.taskId ?: "?"}, mode ${outcome.actualWindowingMode ?: "?"})")
                }
            } else {
                showToast("Corner PiP needs Local ADB connected — check Power Hub")
                pipDiagnosticDialog.value = info to outcome.diagnostic
            }
        }
    }

    private fun moveFreeformCorner() {
        val cur = activeFreeformApp.value ?: return
        val nextCorner = PipCorner.entries[(cur.corner.ordinal + 1) % PipCorner.entries.size]
        lifecycleScope.launch {
            val outcome = app.adbCommands.resizeActiveTask(
                cur.packageName, cur.label, cur.activityName, cur.taskId, nextCorner, cur.size
            )
            activeFreeformApp.value = cur.copy(
                corner = nextCorner,
                taskId = outcome.taskId ?: cur.taskId,
                windowingMode = outcome.actualWindowingMode ?: cur.windowingMode
            )
            showToast("Moved ${cur.label} to ${nextCorner.label}")
        }
    }

    private fun cycleFreeformSize() {
        val cur = activeFreeformApp.value ?: return
        val nextSize = PipSize.entries[(cur.size.ordinal + 1) % PipSize.entries.size]
        lifecycleScope.launch {
            val outcome = app.adbCommands.resizeActiveTask(
                cur.packageName, cur.label, cur.activityName, cur.taskId, cur.corner, nextSize
            )
            activeFreeformApp.value = cur.copy(
                size = nextSize,
                taskId = outcome.taskId ?: cur.taskId,
                windowingMode = outcome.actualWindowingMode ?: cur.windowingMode
            )
            showToast("Resized ${cur.label} to ${nextSize.label}")
        }
    }

    private fun expandFreeformFullscreen() {
        val cur = activeFreeformApp.value ?: return
        lifecycleScope.launch {
            app.adbCommands.expandAppFullscreen(cur.packageName, cur.activityName)
            activeFreeformApp.value = null
            showToast("Expanded ${cur.label}")
        }
    }

    private fun sendFreeformToNativePip() {
        val cur = activeFreeformApp.value ?: return
        lifecycleScope.launch {
            app.adbCommands.sendToNativePip()
            showToast("Sent ${cur.label} to Native PiP")
        }
    }

    private fun closeFreeformApp() {
        val cur = activeFreeformApp.value ?: return
        lifecycleScope.launch {
            app.adbCommands.forceStop(cur.packageName)
            activeFreeformApp.value = null
            showToast("Closed ${cur.label}")
        }
    }

    // --- Helpers ---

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
        val intent = app.appRepository.getLaunchIntent(info.packageName)
        if (intent == null) {
            showToast("Cannot launch ${info.label}")
            return
        }
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val opts = ActivityOptions.makeCustomAnimation(
                this,
                android.R.anim.fade_in,
                android.R.anim.fade_out
            )
            startActivity(intent, opts.toBundle())
            app.preferencesStore.recordAppLaunch(info.packageName)
        } catch (_: Exception) {
            showToast("Cannot launch ${info.label}")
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
                    app.appRepository.refreshApps(pruneStale = true)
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

    private fun fetchWebWallpaperFolder(rawUrl: String) {
        if (isScanningWebFolder.value) return
        isScanningWebFolder.value = true
        webScanStatus.value = "Scanning web folder..."
        lifecycleScope.launch {
            val result = app.webWallpaperRepository.scanFolder(rawUrl)
            isScanningWebFolder.value = false
            webScanStatus.value = result.statusMessage
            if (result.success && result.imageUrls.isNotEmpty()) {
                app.preferencesStore.update { s ->
                    val defaultInterval = if (s.wallpaperSlideshowInterval == SlideshowIntervalOption.OFF && result.imageUrls.size > 1) {
                        SlideshowIntervalOption.MIN_1
                    } else s.wallpaperSlideshowInterval
                    s.copy(
                        webWallpaperFolderUrl = result.normalizedUrl,
                        webWallpaperUrls = result.imageUrls,
                        activeWallpaperPath = result.imageUrls.first(),
                        wallpaperSlideshowInterval = defaultInterval,
                        slideshowEnabled = defaultInterval != SlideshowIntervalOption.OFF,
                        slideshowIntervalSeconds = defaultInterval.seconds
                    )
                }
                val poolSize = app.preferencesStore.settings.value.wallpaperPaths.size + result.imageUrls.size
                val startIdx = app.preferencesStore.settings.value.wallpaperPaths.size
                wallpaperIndex.intValue = if (poolSize > 0) startIdx % poolSize else 0
                nextPreloadIndex.intValue = if (poolSize > 1) (wallpaperIndex.intValue + 1) % poolSize else 0
                showToast(result.statusMessage)
            } else {
                showToast(result.statusMessage)
            }
        }
    }

    private fun advanceWallpaper(manual: Boolean = false) {
        val s = app.preferencesStore.settings.value
        val pool = (s.wallpaperPaths + s.webWallpaperUrls).distinct()
        if (pool.isEmpty()) {
            if (manual) showToast("No wallpapers added yet")
            return
        }
        if (pool.size == 1) {
            app.preferencesStore.update { it.copy(activeWallpaperPath = pool.first()) }
            if (manual) showToast("Only 1 wallpaper available")
            return
        }
        val current = wallpaperIndex.intValue % pool.size
        val next = when (s.wallpaperOrderMode) {
            WallpaperOrderMode.SEQUENTIAL -> (current + 1) % pool.size
            WallpaperOrderMode.SHUFFLE -> {
                var candidate = Random.nextInt(pool.size)
                if (candidate == current) candidate = (candidate + 1) % pool.size
                candidate
            }
        }
        val afterNext = when (s.wallpaperOrderMode) {
            WallpaperOrderMode.SEQUENTIAL -> (next + 1) % pool.size
            WallpaperOrderMode.SHUFFLE -> {
                var c = Random.nextInt(pool.size)
                if (c == next) c = (c + 1) % pool.size
                c
            }
        }
        wallpaperIndex.intValue = next
        nextPreloadIndex.intValue = afterNext
        app.preferencesStore.update { it.copy(activeWallpaperPath = pool[next]) }
        if (manual) {
            showToast("Wallpaper ${next + 1} / ${pool.size}")
        }
    }

    companion object {
        private const val APPWIDGET_HOST_ID = 1024
    }
}
