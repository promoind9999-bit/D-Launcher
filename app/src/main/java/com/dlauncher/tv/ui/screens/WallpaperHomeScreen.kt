package com.dlauncher.tv.ui.screens

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateIntOffsetAsState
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
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Settings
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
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
import com.dlauncher.tv.ui.components.AndroidAppWidgetCard
import com.dlauncher.tv.ui.components.AppContextMenuModal
import com.dlauncher.tv.ui.components.ContextMenuAction
import com.dlauncher.tv.ui.components.DActionChip
import com.dlauncher.tv.ui.components.DockAppPickerDialog
import com.dlauncher.tv.ui.components.FocusCard
import com.dlauncher.tv.ui.components.GlassPanel
import com.dlauncher.tv.ui.components.LiveScorePill
import com.dlauncher.tv.ui.theme.DColors
import com.dlauncher.tv.ui.theme.LocalDScale
import com.dlauncher.tv.ui.theme.overscanSafe
import com.dlauncher.tv.util.BlurUtils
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
    health: SystemHealth,
    adbState: AdbState,
    launchableApps: List<AppInfo>,
    appRepository: AppRepository,
    liveMatches: List<LiveCricketMatch>,
    appWidgetHost: AppWidgetHost,
    appWidgetManager: AppWidgetManager,
    activeFreeformApp: ActiveFreeformApp?,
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
    onOpenQrDialog: () -> Unit
) {
    val scale = LocalDScale.current
    var now by remember { mutableStateOf(Date()) }
    var shiftStep by remember { mutableIntStateOf(0) }
    var wallpaperIndex by remember { mutableIntStateOf(0) }
    var selectedDockMenuApp by remember { mutableStateOf<AppInfo?>(null) }
    var showDockAppPicker by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            delay(1000L)
        }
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

    LaunchedEffect(settings.slideshowEnabled, settings.wallpaperPaths, settings.slideshowIntervalSeconds) {
        if (settings.slideshowEnabled && settings.wallpaperPaths.size > 1) {
            while (true) {
                delay(settings.slideshowIntervalSeconds.coerceAtLeast(15) * 1000L)
                wallpaperIndex = (wallpaperIndex + 1) % settings.wallpaperPaths.size
            }
        }
    }

    val activeWallPath = remember(settings.activeWallpaperPath, settings.wallpaperPaths, settings.slideshowEnabled, wallpaperIndex) {
        when {
            settings.slideshowEnabled && settings.wallpaperPaths.isNotEmpty() ->
                settings.wallpaperPaths[wallpaperIndex % settings.wallpaperPaths.size]
            else -> settings.activeWallpaperPath
        }
    }

    var wallBitmap by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(activeWallPath, settings.blurWallpaper) {
        wallBitmap = withContext(Dispatchers.IO) {
            activeWallPath?.let { BlurUtils.loadAmbientWallpaper(it, blur = settings.blurWallpaper) }
        }
    }

    val shiftOffsets = listOf(
        IntOffset(0, 0), IntOffset(2, 0), IntOffset(2, 2), IntOffset(0, 2),
        IntOffset(-2, 2), IntOffset(-2, 0), IntOffset(-2, -2), IntOffset(0, -2)
    )
    val animatedShift by animateIntOffsetAsState(
        targetValue = if (settings.burnInShiftEnabled) shiftOffsets[shiftStep] else IntOffset.Zero,
        label = "burnInShift"
    )

    val timeFmt = remember(settings.use24HourClock) {
        SimpleDateFormat(if (settings.use24HourClock) "HH:mm" else "h:mm", Locale.getDefault())
    }
    val amPmFmt = remember { SimpleDateFormat("a", Locale.getDefault()) }
    val dateFmt = remember { SimpleDateFormat("EEE, MMM d", Locale.getDefault()) }

    val hour = remember(now) {
        Calendar.getInstance().apply { time = now }.get(Calendar.HOUR_OF_DAY)
    }

    val gradientColors = remember(effectiveMode, hour) {
        when (effectiveMode) {
            LauncherMode.GAMING -> listOf(Color(0xFF071022), Color(0xFF0E254B), Color(0xFF060911))
            LauncherMode.DAY -> listOf(Color(0xFF10203A), Color(0xFF193257), Color(0xFF0A101B))
            LauncherMode.NIGHT -> when (hour) {
                in 5..11 -> listOf(Color(0xFF0B1424), Color(0xFF142A47), Color(0xFF07090D))
                in 12..17 -> listOf(Color(0xFF0B1528), Color(0xFF132C4E), Color(0xFF07090D))
                in 18..20 -> listOf(Color(0xFF101326), Color(0xFF1F1C3D), Color(0xFF07090D))
                else -> listOf(Color(0xFF070A10), Color(0xFF0E1626), Color(0xFF05070A))
            }
        }
    }

    val pinnedApps = remember(settings.pinnedDockPackages, launchableApps) {
        val byPkg = launchableApps.associateBy { it.packageName }
        settings.pinnedDockPackages.mapNotNull { byPkg[it] }
    }

    val matchMap = remember(liveMatches) { liveMatches.associateBy { it.id } }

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
        // Rich ambient backdrop gradient
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(gradientColors))
        )
        // Soft luminous ambient glow orb in upper center
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(DColors.Accent.copy(alpha = 0.16f), Color.Transparent),
                        radius = 900f
                    )
                )
        )
        // Optional custom soft-blurred wallpaper
        wallBitmap?.let { bmp ->
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Wallpaper",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(if (effectiveMode == LauncherMode.NIGHT) 0.58f else 0.78f)
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0x8807090D),
                                Color(0x3307090D),
                                Color(0xCC07090D)
                            )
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
                // Hero Clock Pill (tap to toggle 12h/24h)
                FocusCard(
                    shape = RoundedCornerShape(22.dp),
                    containerColor = DColors.SurfaceGlass.copy(alpha = 0.52f),
                    focusedScale = 1.04f,
                    unfocusedAlpha = 0.98f,
                    onClick = onToggleClockFormat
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
                                fontSize = if (scale.isCompact) 32.sp else 46.sp,
                                fontWeight = FontWeight.Light,
                                letterSpacing = (-1.6).sp
                            )
                            if (!settings.use24HourClock) {
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = amPmFmt.format(now),
                                    color = DColors.Accent,
                                    fontSize = if (scale.isCompact) 12.sp else 15.sp,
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
                                text = "${effectiveMode.label} Mode",
                                color = DColors.TextSecondary,
                                fontSize = 10.sp
                            )
                        }
                    }
                }

                // Right Status Pill -> Click / OK opens Quick Settings Control Center
                val adbColor = when (adbState) {
                    AdbState.CONNECTED -> DColors.LiveGreen
                    AdbState.CONNECTING, AdbState.UNAUTHORIZED -> DColors.Warning
                    AdbState.DISCONNECTED -> DColors.Danger
                }
                Column(horizontalAlignment = Alignment.End) {
                    FocusCard(
                        shape = RoundedCornerShape(99.dp),
                        containerColor = DColors.SurfaceGlass,
                        focusedScale = 1.05f,
                        unfocusedAlpha = 0.96f,
                        onClick = onOpenControlCenter
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(if (scale.isCompact) 8.dp else 12.dp)
                        ) {
                            StatusItem(
                                icon = Icons.Rounded.Memory,
                                value = "${health.freeRamPercent}%",
                                tint = if (health.freeRamPercent < 20) DColors.Warning else DColors.TextPrimary
                            )
                            if (!scale.isCompact) {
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
                    if (settings.storageGuardEnabled && health.isLowStorage) {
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

            // --- MIDDLE AMBIENT CANVAS: Google-style Live Score Pills + Real Android Widgets ---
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
                    // Subtle floating toolbar for Live Score & Real Widgets
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Optional Family Notice compact frosted banner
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

                    // Horizontal widget row displaying Real Android AppWidgets + Floating Live Score Pills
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
                    } else {
                        // Clean minimalist empty hint (keeps wallpaper calm & flagship!)
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text(
                                text = "Swipe down or tap top-right pill for Control Center  •  Long-press any app for Corner PiP",
                                color = Color.White.copy(alpha = 0.40f),
                                fontSize = 11.sp
                            )
                        }
                    }

                    // Active Real App Corner PiP Quick Controls Pill (appears when an app is floating!)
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
                        horizontalArrangement = Arrangement.spacedBy(if (scale.isCompact) 10.dp else 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        items(pinnedApps, key = { it.packageName }) { app ->
                            val iconBmp = remember(app.packageName) {
                                appRepository.getSquareAppIcon(app.packageName, 128)
                                    ?: appRepository.getAppIconBitmap(app.packageName, 128)
                            }
                            DockSquircleIcon(
                                label = app.label,
                                bitmap = iconBmp,
                                sizeDp = if (scale.isCompact) 50 else 58,
                                onClick = { onLaunchApp(app) },
                                onLongClick = { selectedDockMenuApp = app }
                            )
                        }

                        // Clean "+" Add App squircle tile to pin any TV/mobile app directly to the dock
                        item(key = "dock_add_app") {
                            DockSystemIcon(
                                label = "Add",
                                icon = Icons.Rounded.Add,
                                sizeDp = if (scale.isCompact) 50 else 58,
                                accent = DColors.Accent,
                                onClick = { showDockAppPicker = true }
                            )
                        }

                        // Subtle divider inside floating dock
                        item {
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(38.dp)
                                    .background(Color.White.copy(alpha = 0.16f))
                            )
                        }

                        // Core System Dock Squircles
                        item {
                            DockSystemIcon(
                                label = "Apps",
                                icon = Icons.Rounded.Apps,
                                sizeDp = if (scale.isCompact) 50 else 58,
                                accent = DColors.Accent,
                                onClick = onOpenApps
                            )
                        }
                        item {
                            DockSystemIcon(
                                label = "Power Hub",
                                icon = Icons.Rounded.Build,
                                sizeDp = if (scale.isCompact) 50 else 58,
                                accent = Color(0xFF0EA5E9),
                                onClick = onOpenPowerHub
                            )
                        }
                        item {
                            DockSystemIcon(
                                label = "Settings",
                                icon = Icons.Rounded.Settings,
                                sizeDp = if (scale.isCompact) 50 else 58,
                                accent = Color(0xFF64748B),
                                onClick = onOpenSettings
                            )
                        }
                    }
                }
            }
        }
    }

    // Fast Picker Dialog to add/remove TV & mobile apps on the Main Screen Dock
    if (showDockAppPicker) {
        DockAppPickerDialog(
            apps = launchableApps,
            pinnedPackages = settings.pinnedDockPackages,
            appRepository = appRepository,
            onTogglePin = onToggleDockPin,
            onDismiss = { showDockAppPicker = false }
        )
    }

    // Focus-locked Dock Long-Press Context Menu (zero accidental launch)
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
    label: String,
    bitmap: Bitmap?,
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
            focusedScale = 1.16f,
            unfocusedAlpha = 0.94f,
            showGlassHighlight = true,
            onClick = onClick,
            onLongClick = onLongClick
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.RocketLaunch,
                    contentDescription = label,
                    tint = DColors.Accent,
                    modifier = Modifier.size((sizeDp * 0.5f).dp)
                )
            }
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
            focusedScale = 1.16f,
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
