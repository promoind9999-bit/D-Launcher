package com.dlauncher.tv.ui.screens

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MoveUp
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SettingsApplications
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsCricket
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dlauncher.tv.adb.AdbState
import com.dlauncher.tv.data.ActiveFreeformApp
import com.dlauncher.tv.data.AppInfo
import com.dlauncher.tv.data.AppRepository
import com.dlauncher.tv.data.AppTier
import com.dlauncher.tv.data.LauncherMode
import com.dlauncher.tv.data.LauncherSettings
import com.dlauncher.tv.data.LiveCricketMatch
import com.dlauncher.tv.data.SystemHealth
import com.dlauncher.tv.data.WebWallpaperRepository
import com.dlauncher.tv.ui.components.AndroidAppWidgetCard
import com.dlauncher.tv.ui.components.AppContextMenuModal
import com.dlauncher.tv.ui.components.AppIconImage
import com.dlauncher.tv.ui.components.ContextMenuAction
import com.dlauncher.tv.ui.components.DActionChip
import com.dlauncher.tv.ui.components.DockAppPickerDialog
import com.dlauncher.tv.ui.components.FocusCard
import com.dlauncher.tv.ui.components.GlassPanel
import com.dlauncher.tv.ui.components.LiveScorePill
import com.dlauncher.tv.ui.theme.DColors
import com.dlauncher.tv.ui.theme.LocalDScale
import com.dlauncher.tv.ui.theme.overscanSafe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun WallpaperHomeScreen(
    settings: LauncherSettings,
    effectiveMode: LauncherMode,
    healthState: State<SystemHealth>,
    adbState: State<AdbState>,
    launchableApps: List<AppInfo>,
    appRepository: AppRepository,
    webWallpaperRepository: WebWallpaperRepository,
    activeWallpaperSource: String?,
    nextWallpaperPreloadSource: String?,
    liveMatches: List<LiveCricketMatch>,
    appWidgetHost: AppWidgetHost,
    appWidgetManager: AppWidgetManager,
    activeFreeformApp: ActiveFreeformApp?,
    dismissMenusSignal: Int,
    onLaunchApp: (AppInfo) -> Unit,
    onToggleDockPin: (String) -> Unit,
    onMoveDockApp: (packageName: String, delta: Int) -> Unit,
    onForceStopAndClear: (AppInfo) -> Unit,
    onOpenAppInfo: (AppInfo) -> Unit,
    onLaunchCornerPip: (AppInfo) -> Unit,
    onFreeformMoveCorner: () -> Unit,
    onFreeformCycleSize: () -> Unit,
    onFreeformExpand: () -> Unit,
    onFreeformNativePip: () -> Unit,
    onFreeformClose: () -> Unit,
    onToggleClockFormat: () -> Unit,
    onOpenControlCenter: () -> Unit,
    onOpenScorePicker: () -> Unit,
    onCycleScoreCorner: (String) -> Unit,
    onToggleScoreStyle: (String) -> Unit,
    onUnpinScore: (String) -> Unit,
    onOpenAndroidWidgetPicker: () -> Unit,
    onCycleAndroidWidgetSize: (Int) -> Unit,
    onRemoveAndroidWidget: (Int) -> Unit,
    onDismissFamilyNotice: () -> Unit,
    onOpenApps: () -> Unit,
    onOpenPowerHub: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    onOpenQrDialog: () -> Unit
) {
    val scale = LocalDScale.current
    val config = LocalConfiguration.current
    val density = LocalDensity.current
    val screenW = with(density) { config.screenWidthDp.dp.roundToPx() }.coerceAtLeast(1280)
    val screenH = with(density) { config.screenHeightDp.dp.roundToPx() }.coerceAtLeast(720)

    var shiftStep by remember { mutableIntStateOf(0) }
    var selectedDockMenuApp by remember { mutableStateOf<AppInfo?>(null) }
    var showDockAppPicker by remember { mutableStateOf(false) }

    LaunchedEffect(dismissMenusSignal) {
        selectedDockMenuApp = null
        showDockAppPicker = false
    }

    LaunchedEffect(settings.burnInShiftEnabled) {
        if (!settings.burnInShiftEnabled) {
            shiftStep = 0
            return@LaunchedEffect
        }
        while (true) {
            delay(45_000L)
            shiftStep = (shiftStep + 1) % 8
        }
    }

    // Crisp full-quality ARGB_8888 wallpaper loading with smooth Crossfade & zero black flash
    var displayedWallpaper by remember { mutableStateOf<Pair<String, Bitmap>?>(null) }
    var preloadedBitmap by remember { mutableStateOf<Pair<String, Bitmap>?>(null) }

    LaunchedEffect(activeWallpaperSource, settings.blurWallpaper, screenW, screenH) {
        val src = activeWallpaperSource
        if (src == null) {
            displayedWallpaper = null
            return@LaunchedEffect
        }
        // Instant swap if we already preloaded this exact source
        val pre = preloadedBitmap
        if (pre != null && pre.first == src) {
            displayedWallpaper = pre
            return@LaunchedEffect
        }
        val loaded = withContext(Dispatchers.IO) {
            webWallpaperRepository.loadCrispWallpaper(src, screenW, screenH, blur = settings.blurWallpaper)
        }
        if (loaded != null) {
            displayedWallpaper = src to loaded
        }
    }

    // Preload next wallpaper off the main thread for instant 800ms Crossfade switching
    LaunchedEffect(nextWallpaperPreloadSource, settings.blurWallpaper, screenW, screenH) {
        val next = nextWallpaperPreloadSource ?: return@LaunchedEffect
        if (next == activeWallpaperSource) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            webWallpaperRepository.loadCrispWallpaper(next, screenW, screenH, blur = settings.blurWallpaper)
        }
        if (loaded != null) {
            preloadedBitmap = next to loaded
        }
    }

    val shiftOffsets = remember {
        listOf(
            IntOffset(0, 0), IntOffset(2, 0), IntOffset(2, 2), IntOffset(0, 2),
            IntOffset(-2, 2), IntOffset(-2, 0), IntOffset(-2, -2), IntOffset(0, -2)
        )
    }
    val animatedShift by animateIntOffsetAsState(
        targetValue = if (settings.burnInShiftEnabled) shiftOffsets[shiftStep] else IntOffset.Zero,
        label = "burnInShift"
    )

    val currentHour = remember(effectiveMode) { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val gradientColors = remember(effectiveMode, currentHour) {
        when (effectiveMode) {
            LauncherMode.GAMING -> listOf(Color(0xFF071022), Color(0xFF0E254B), Color(0xFF060911))
            LauncherMode.DAY -> listOf(Color(0xFF10203A), Color(0xFF193257), Color(0xFF0A101B))
            LauncherMode.NIGHT -> when (currentHour) {
                in 5..11 -> listOf(Color(0xFF0B1424), Color(0xFF142A47), Color(0xFF07090D))
                in 12..17 -> listOf(Color(0xFF0B1528), Color(0xFF132C4E), Color(0xFF07090D))
                in 18..20 -> listOf(Color(0xFF101326), Color(0xFF1F1C3D), Color(0xFF07090D))
                else -> listOf(Color(0xFF070A10), Color(0xFF0E1626), Color(0xFF05070A))
            }
        }
    }

    val pinnedApps by remember(settings.pinnedDockPackages, launchableApps) {
        derivedStateOf {
            val byPkg = launchableApps.associateBy { it.packageName }
            settings.pinnedDockPackages.mapNotNull { byPkg[it] }
        }
    }

    val matchMap by remember(liveMatches) {
        derivedStateOf { liveMatches.associateBy { it.id } }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                var totalDrag = 0f
                detectVerticalDragGestures(
                    onDragStart = { totalDrag = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        totalDrag += dragAmount
                        if (totalDrag > 90f) {
                            totalDrag = 0f
                            onOpenControlCenter()
                        }
                    }
                )
            }
    ) {
        // Fallback ambient gradient backdrop when no wallpaper is active
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(gradientColors))
        )

        // Crystal-clear 100% OPAQUE (alpha = 1.0f) ARGB_8888 Wallpaper with smooth 800ms Crossfade
        Crossfade(
            targetState = displayedWallpaper,
            animationSpec = tween(durationMillis = 800),
            label = "wallpaperCrossfade"
        ) { entry ->
            if (entry != null) {
                Image(
                    bitmap = entry.second.asImageBitmap(),
                    contentDescription = "Wallpaper",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Optional user-configurable Wallpaper Dim (0% - 60%, default 0% = original vivid contrast!)
        if (settings.wallpaperDimPercent > 0 && displayedWallpaper != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = (settings.wallpaperDimPercent.coerceIn(0, 60) / 100f)))
            )
        }

        // Localized subtle edge gradients ONLY behind top clock pill & bottom dock (center stays 100% vivid!)
        if (displayedWallpaper != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(0.18f)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0x52000000), Color.Transparent)
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(0.22f)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color(0x6B000000))
                        )
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .overscanSafe(scale)
                .offset { animatedShift },
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // --- TOP STATUS STRIP ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                HeroClockPill(
                    use24HourClock = settings.use24HourClock,
                    modeLabel = effectiveMode.label,
                    isCompact = scale.isCompact,
                    onClick = onToggleClockFormat
                )

                LiveHealthPill(
                    healthState = healthState,
                    adbState = adbState,
                    storageGuardEnabled = settings.storageGuardEnabled,
                    isCompact = scale.isCompact,
                    onClick = onOpenControlCenter
                )
            }

            // --- MIDDLE AMBIENT CANVAS ---
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 10.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (settings.showFamilyNoticePill && settings.familyNoticeText.isNotBlank()) {
                            FocusCard(
                                shape = RoundedCornerShape(99.dp),
                                containerColor = DColors.SurfaceGlass,
                                focusedScale = 1.03f,
                                onClick = onOpenQrDialog,
                                onLongClick = onDismissFamilyNotice,
                                modifier = Modifier.weight(1f, fill = false)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.Campaign, null, tint = DColors.Accent, modifier = Modifier.size(15.dp))
                                    Text(
                                        text = settings.familyNoticeText,
                                        color = DColors.TextPrimary,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        } else {
                            Spacer(Modifier.width(1.dp))
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DActionChip(
                                label = "Pin Live Score",
                                icon = Icons.Rounded.SportsCricket,
                                accentColor = DColors.LiveGreen,
                                onClick = onOpenScorePicker
                            )
                            DActionChip(
                                label = "+ Add Widget",
                                icon = Icons.Rounded.Widgets,
                                onClick = onOpenAndroidWidgetPicker
                            )
                        }
                    }

                    if (settings.pinnedScorePills.isNotEmpty() || settings.pinnedAndroidWidgets.isNotEmpty()) {
                        LazyRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                        ) {
                            items(settings.pinnedScorePills, key = { "score_${it.matchId}" }) { pin ->
                                val match = matchMap[pin.matchId] ?: pin.fallbackMatch
                                if (match != null) {
                                    LiveScorePill(
                                        pin = pin,
                                        match = match,
                                        onMoveCorner = { onCycleScoreCorner(pin.matchId) },
                                        onToggleStyle = { onToggleScoreStyle(pin.matchId) },
                                        onUnpin = { onUnpinScore(pin.matchId) }
                                    )
                                }
                            }
                            items(settings.pinnedAndroidWidgets, key = { "aw_${it.appWidgetId}" }) { widget ->
                                val wWidth = when {
                                    scale.isCompact -> 250.dp
                                    widget.size.widthFraction <= 0.32f -> 260.dp
                                    widget.size.widthFraction <= 0.46f -> 340.dp
                                    else -> 440.dp
                                }
                                AndroidAppWidgetCard(
                                    widget = widget,
                                    appWidgetHost = appWidgetHost,
                                    appWidgetManager = appWidgetManager,
                                    modifier = Modifier.width(wWidth),
                                    onCycleSize = { onCycleAndroidWidgetSize(widget.appWidgetId) },
                                    onRemove = { onRemoveAndroidWidget(widget.appWidgetId) }
                                )
                            }
                        }
                    } else if (displayedWallpaper == null) {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text(
                                text = "Swipe down or tap top-right pill for Control Center  •  Long-press any app for Corner PiP",
                                color = Color.White.copy(alpha = 0.40f),
                                fontSize = 11.sp
                            )
                        }
                    } else {
                        Spacer(Modifier.height(1.dp))
                    }

                    AnimatedVisibility(
                        visible = activeFreeformApp != null,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        activeFreeformApp?.let { pipApp ->
                            GlassPanel(
                                cornerRadius = 99.dp,
                                backgroundColor = Color(0xD9141926),
                                borderColor = DColors.Accent.copy(alpha = 0.65f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.PictureInPictureAlt,
                                        null,
                                        tint = DColors.Accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "${pipApp.label} (${pipApp.corner.label} • ${pipApp.size.label})",
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                    DActionChip(label = "Corner", icon = Icons.Rounded.MoveUp, onClick = onFreeformMoveCorner)
                                    DActionChip(label = pipApp.size.label, onClick = onFreeformCycleSize)
                                    DActionChip(label = "Full", icon = Icons.Rounded.Fullscreen, onClick = onFreeformExpand)
                                    if (pipApp.supportsNativePip) {
                                        DActionChip(label = "PiP", onClick = onFreeformNativePip)
                                    }
                                    DActionChip(
                                        label = "Close",
                                        icon = Icons.Rounded.Close,
                                        accentColor = DColors.Danger,
                                        onClick = onFreeformClose
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // --- FLOATING PHONE-STYLE BOTTOM DOCK ---
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                GlassPanel(
                    cornerRadius = 28.dp,
                    backgroundColor = DColors.SurfaceDock,
                    modifier = Modifier.padding(horizontal = 6.dp)
                ) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(if (scale.isCompact) 10.dp else 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        items(pinnedApps, key = { it.packageName }) { app ->
                            DockSquircleIcon(
                                app = app,
                                appRepository = appRepository,
                                sizeDp = if (scale.isCompact) 48 else 56,
                                onClick = { onLaunchApp(app) },
                                onLongClick = { selectedDockMenuApp = app }
                            )
                        }

                        item(key = "dock_add_app") {
                            DockSystemIcon(
                                label = "Add",
                                icon = Icons.Rounded.Add,
                                sizeDp = if (scale.isCompact) 48 else 56,
                                accent = DColors.Accent,
                                onClick = { showDockAppPicker = true }
                            )
                        }

                        item(key = "dock_divider") {
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(36.dp)
                                    .background(Color.White.copy(alpha = 0.16f))
                            )
                        }

                        item(key = "dock_apps") {
                            DockSystemIcon(
                                label = "Apps",
                                icon = Icons.Rounded.Apps,
                                sizeDp = if (scale.isCompact) 48 else 56,
                                accent = DColors.Accent,
                                onClick = onOpenApps
                            )
                        }
                        item(key = "dock_power") {
                            DockSystemIcon(
                                label = "Power Hub",
                                icon = Icons.Rounded.Build,
                                sizeDp = if (scale.isCompact) 48 else 56,
                                accent = Color(0xFF0EA5E9),
                                onClick = onOpenPowerHub
                            )
                        }
                        item(key = "dock_settings") {
                            DockSystemIcon(
                                label = "Settings",
                                icon = Icons.Rounded.Settings,
                                sizeDp = if (scale.isCompact) 48 else 56,
                                accent = Color(0xFF64748B),
                                onClick = onOpenSettings
                            )
                        }
                        item(key = "dock_system_settings") {
                            DockSystemIcon(
                                label = "System",
                                icon = Icons.Rounded.SettingsApplications,
                                sizeDp = if (scale.isCompact) 48 else 56,
                                accent = Color(0xFF475569),
                                onClick = onOpenSystemSettings
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDockAppPicker) {
        DockAppPickerDialog(
            apps = launchableApps,
            pinnedPackages = settings.pinnedDockPackages,
            appRepository = appRepository,
            onTogglePin = onToggleDockPin,
            onDismiss = { showDockAppPicker = false }
        )
    }

    selectedDockMenuApp?.let { app ->
        val idx = pinnedApps.indexOfFirst { it.packageName == app.packageName }
        val actions = buildList {
            add(
                ContextMenuAction(
                    label = "Open in Corner PiP",
                    icon = Icons.Rounded.PictureInPictureAlt,
                    primary = true,
                    onClick = { onLaunchCornerPip(app) }
                )
            )
            if (idx > 0) {
                add(
                    ContextMenuAction(
                        label = "Move Left",
                        icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        onClick = { onMoveDockApp(app.packageName, -1) }
                    )
                )
            }
            if (idx >= 0 && idx < pinnedApps.lastIndex) {
                add(
                    ContextMenuAction(
                        label = "Move Right",
                        icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        onClick = { onMoveDockApp(app.packageName, +1) }
                    )
                )
            }
            if (app.tier != AppTier.PROTECTED) {
                add(
                    ContextMenuAction(
                        label = "Force Stop & Clear Cache",
                        icon = Icons.Rounded.CleaningServices,
                        accentColor = DColors.Warning,
                        onClick = { onForceStopAndClear(app) }
                    )
                )
            }
            add(
                ContextMenuAction(
                    label = "App Info",
                    icon = Icons.Rounded.Info,
                    onClick = { onOpenAppInfo(app) }
                )
            )
            add(
                ContextMenuAction(
                    label = "Remove from Home",
                    icon = Icons.Rounded.DeleteOutline,
                    accentColor = DColors.Danger,
                    onClick = { onToggleDockPin(app.packageName) }
                )
            )
        }

        AppContextMenuModal(
            title = app.label,
            subtitle = app.packageName,
            badgeText = if (app.isLeanback) "TV" else "Mobile",
            badgeColor = if (app.isLeanback) DColors.Accent else DColors.Warning,
            actions = actions,
            onDismiss = { selectedDockMenuApp = null }
        )
    }
}

@Composable
private fun HeroClockPill(
    use24HourClock: Boolean,
    modeLabel: String,
    isCompact: Boolean,
    onClick: () -> Unit
) {
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            delay(1000L)
        }
    }
    val timeFmt = remember(use24HourClock) {
        SimpleDateFormat(if (use24HourClock) "HH:mm" else "h:mm", Locale.getDefault())
    }
    val amPmFmt = remember { SimpleDateFormat("a", Locale.getDefault()) }
    val dateFmt = remember { SimpleDateFormat("EEE, MMM d", Locale.getDefault()) }

    FocusCard(
        shape = RoundedCornerShape(22.dp),
        containerColor = DColors.SurfaceGlass.copy(alpha = 0.56f),
        focusedScale = 1.04f,
        unfocusedAlpha = 0.98f,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = timeFmt.format(now),
                    color = DColors.TextPrimary,
                    fontSize = if (isCompact) 32.sp else 46.sp,
                    fontWeight = FontWeight.Light,
                    letterSpacing = (-1.6).sp
                )
                if (!use24HourClock) {
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = amPmFmt.format(now),
                        color = DColors.Accent,
                        fontSize = if (isCompact) 12.sp else 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(bottom = 7.dp)
                    )
                }
            }
            Column(modifier = Modifier.padding(bottom = 6.dp)) {
                Text(
                    text = dateFmt.format(now),
                    color = DColors.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "$modeLabel Mode",
                    color = DColors.TextSecondary,
                    fontSize = 10.sp
                )
            }
        }
    }
}

@Composable
private fun LiveHealthPill(
    healthState: State<SystemHealth>,
    adbState: State<AdbState>,
    storageGuardEnabled: Boolean,
    isCompact: Boolean,
    onClick: () -> Unit
) {
    val health = healthState.value
    val adb = adbState.value
    val adbColor = when (adb) {
        AdbState.CONNECTED -> DColors.LiveGreen
        AdbState.CONNECTING, AdbState.UNAUTHORIZED -> DColors.Warning
        AdbState.DISCONNECTED -> DColors.Danger
    }

    Column(horizontalAlignment = Alignment.End) {
        FocusCard(
            shape = RoundedCornerShape(99.dp),
            containerColor = DColors.SurfaceGlass,
            focusedScale = 1.04f,
            unfocusedAlpha = 0.96f,
            onClick = onClick
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 12.dp)
            ) {
                StatusItem(
                    icon = Icons.Rounded.Memory,
                    value = "${health.freeRamPercent}%",
                    tint = if (health.freeRamPercent < 20) DColors.Warning else DColors.TextPrimary
                )
                if (!isCompact) {
                    StatusItem(
                        icon = Icons.Rounded.Speed,
                        value = "↓${health.downloadKbps}K",
                        tint = DColors.TextSecondary
                    )
                    StatusItem(
                        icon = Icons.Rounded.Wifi,
                        value = health.localIp,
                        tint = DColors.TextSecondary
                    )
                }
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(adbColor)
                )
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = "Control Center",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        if (storageGuardEnabled && health.isLowStorage) {
            Spacer(Modifier.height(6.dp))
            GlassPanel(
                cornerRadius = 99.dp,
                backgroundColor = DColors.Danger.copy(alpha = 0.22f),
                borderColor = DColors.Danger.copy(alpha = 0.55f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Warning, null, tint = DColors.Danger, modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Low Storage (<1 GB)",
                        color = DColors.Danger,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: String,
    tint: Color
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(
            text = value,
            color = tint,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
private fun DockSquircleIcon(
    app: AppInfo,
    appRepository: AppRepository,
    sizeDp: Int,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width((sizeDp + 10).dp)
    ) {
        FocusCard(
            modifier = Modifier.size(sizeDp.dp),
            shape = RoundedCornerShape(percent = 26),
            containerColor = DColors.SurfaceElevated,
            focusedScale = 1.08f,
            unfocusedAlpha = 0.94f,
            showGlassHighlight = true,
            onClick = onClick,
            onLongClick = onLongClick
        ) {
            AppIconImage(
                packageName = app.packageName,
                contentDescription = app.label,
                appRepository = appRepository,
                square = true,
                modifier = Modifier.fillMaxSize()
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = app.label,
            color = DColors.TextSecondary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DockSystemIcon(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    sizeDp: Int,
    accent: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width((sizeDp + 10).dp)
    ) {
        FocusCard(
            modifier = Modifier.size(sizeDp.dp),
            shape = RoundedCornerShape(percent = 26),
            containerColor = accent.copy(alpha = 0.24f),
            borderColor = accent.copy(alpha = 0.5f),
            accentColor = DColors.Accent,
            focusedScale = 1.08f,
            unfocusedAlpha = 0.95f,
            onClick = onClick
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size((sizeDp * 0.48f).dp)
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            color = DColors.TextSecondary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
