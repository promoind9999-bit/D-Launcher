package com.dlauncher.tv.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dlauncher.tv.adb.AdbState
import com.dlauncher.tv.data.AppInfo
import com.dlauncher.tv.data.AppRepository
import com.dlauncher.tv.data.LauncherMode
import com.dlauncher.tv.data.LauncherSettings
import com.dlauncher.tv.data.SystemHealth
import com.dlauncher.tv.data.WebWidgetConfig
import com.dlauncher.tv.data.WidgetType
import com.dlauncher.tv.ui.components.DActionChip
import com.dlauncher.tv.ui.components.FocusCard
import com.dlauncher.tv.ui.components.GlassPanel
import com.dlauncher.tv.ui.components.WebWidgetCard
import com.dlauncher.tv.ui.theme.DColors
import com.dlauncher.tv.ui.theme.LocalDScale
import com.dlauncher.tv.ui.theme.overscanSafe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun WallpaperHomeScreen(
    settings: LauncherSettings,
    effectiveMode: LauncherMode,
    health: SystemHealth,
    adbState: AdbState,
    launchableApps: List<AppInfo>,
    appRepository: AppRepository,
    onLaunchApp: (AppInfo) -> Unit,
    onUnpinDockApp: (String) -> Unit,
    onLaunchFreeform: (AppInfo) -> Unit,
    onToggleClockFormat: () -> Unit,
    onBoostRam: () -> Unit,
    onOpenApps: () -> Unit,
    onOpenPowerHub: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenQrDialog: () -> Unit,
    onOpenPip: (url: String, title: String) -> Unit,
    onAddWidgetUrl: (title: String, url: String) -> Unit,
    onToggleWidgetPreset: (String) -> Unit
) {
    val scale = LocalDScale.current
    var now by remember { mutableStateOf(Date()) }
    var shiftStep by remember { mutableIntStateOf(0) }
    var wallpaperIndex by remember { mutableIntStateOf(0) }
    var showAddWidgetDialog by remember { mutableStateOf(false) }
    var selectedDockMenuApp by remember { mutableStateOf<AppInfo?>(null) }

    // Clock tick every second (lightweight)
    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            delay(1000L)
        }
    }

    // Subtle OLED burn-in pixel shift every 45s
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

    // Slideshow rotation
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
    LaunchedEffect(activeWallPath) {
        wallBitmap = withContext(Dispatchers.IO) {
            activeWallPath?.let { loadSampledWallpaper(it) }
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
    val dateFmt = remember { SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()) }

    val hour = remember(now) {
        Calendar.getInstance().apply { time = now }.get(Calendar.HOUR_OF_DAY)
    }

    val gradientColors = remember(effectiveMode, hour) {
        when (effectiveMode) {
            LauncherMode.GAMING -> listOf(Color(0xFF060B18), Color(0xFF0B1C3A), Color(0xFF07090D))
            LauncherMode.DAY -> listOf(Color(0xFF0C1526), Color(0xFF14243E), Color(0xFF080C14))
            LauncherMode.NIGHT -> when (hour) {
                in 5..11 -> listOf(Color(0xFF080E1B), Color(0xFF102036), Color(0xFF07090D))
                in 12..17 -> listOf(Color(0xFF091220), Color(0xFF11233D), Color(0xFF07090D))
                in 18..20 -> listOf(Color(0xFF0D0F1E), Color(0xFF1A1833), Color(0xFF07090D))
                else -> listOf(Color(0xFF07090D), Color(0xFF0C1220), Color(0xFF05070A))
            }
        }
    }

    val pinnedApps = remember(settings.pinnedDockPackages, launchableApps) {
        val byPkg = launchableApps.associateBy { it.packageName }
        settings.pinnedDockPackages.mapNotNull { byPkg[it] }
    }

    val enabledWidgets = remember(settings.widgets) {
        settings.widgets.filter { it.enabled }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Ambient background gradient or custom wallpaper
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(gradientColors))
        )
        wallBitmap?.let { bmp ->
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Wallpaper",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(if (effectiveMode == LauncherMode.NIGHT) 0.55f else 0.72f)
            )
            // Subtle dark scrim to keep text & cards crisp
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0x9907090D),
                                Color(0x5507090D),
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
            // --- TOP BAR: Hero Clock + System Health Pill ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                // Hero Clock (click to toggle 12h/24h)
                FocusCard(
                    shape = RoundedCornerShape(16.dp),
                    containerColor = Color.Transparent,
                    borderColor = Color.Transparent,
                    focusedScale = 1.04f,
                    unfocusedAlpha = 1f,
                    onClick = onToggleClockFormat
                ) {
                    Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = timeFmt.format(now),
                                color = DColors.TextPrimary,
                                fontSize = if (scale.isCompact) 42.sp else 58.sp,
                                fontWeight = FontWeight.Light,
                                letterSpacing = (-1.5).sp
                            )
                            if (!settings.use24HourClock) {
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = amPmFmt.format(now),
                                    color = DColors.Accent,
                                    fontSize = if (scale.isCompact) 14.sp else 18.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(bottom = 10.dp)
                                )
                            }
                        }
                        Text(
                            text = "${dateFmt.format(now)}  •  ${effectiveMode.label} Mode",
                            color = DColors.TextSecondary,
                            fontSize = if (scale.isCompact) 11.sp else 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                // System Health Pill
                Column(horizontalAlignment = Alignment.End) {
                    GlassPanel(
                        cornerRadius = 99.dp,
                        backgroundColor = DColors.SurfaceGlass,
                        borderColor = DColors.BorderStrong
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(if (scale.isCompact) 8.dp else 14.dp)
                        ) {
                            HealthStat(
                                icon = Icons.Rounded.Memory,
                                value = "${health.freeRamPercent}%",
                                tint = if (health.freeRamPercent < 20) DColors.Warning else DColors.TextPrimary
                            )
                            HealthStat(
                                icon = Icons.Rounded.Storage,
                                value = String.format(Locale.US, "%.1fG", health.freeStorageGb),
                                tint = if (health.isLowStorage) DColors.Danger else DColors.TextPrimary
                            )
                            if (!scale.isCompact) {
                                HealthStat(
                                    icon = Icons.Rounded.Speed,
                                    value = "↓${health.downloadKbps}K",
                                    tint = DColors.TextSecondary
                                )
                                HealthStat(
                                    icon = Icons.Rounded.Wifi,
                                    value = health.localIp,
                                    tint = DColors.TextSecondary
                                )
                            }
                            // ADB Status Dot
                            val adbColor = when (adbState) {
                                AdbState.CONNECTED -> DColors.Success
                                AdbState.CONNECTING, AdbState.UNAUTHORIZED -> DColors.Warning
                                AdbState.DISCONNECTED -> DColors.Danger
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(adbColor)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = "ADB",
                                    color = adbColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    if (settings.storageGuardEnabled && health.isLowStorage) {
                        Spacer(Modifier.height(6.dp))
                        GlassPanel(
                            cornerRadius = 99.dp,
                            backgroundColor = DColors.Danger.copy(alpha = 0.2f),
                            borderColor = DColors.Danger.copy(alpha = 0.6f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Warning,
                                    contentDescription = null,
                                    tint = DColors.Danger,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = "Low Storage (<1 GB) — Tap Boost or Debloat",
                                    color = DColors.Danger,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            // --- MIDDLE: Live Browser Widgets & Built-in Widget Gallery ---
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = if (scale.isCompact) 8.dp else 14.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "LIVE WIDGETS",
                        color = DColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.2.sp
                    )
                    DActionChip(
                        label = "Widget Gallery",
                        icon = Icons.Rounded.Add,
                        onClick = { showAddWidgetDialog = true }
                    )
                }

                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.86f),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    items(enabledWidgets, key = { it.id }) { widget ->
                        val cardWidth = when (widget.type) {
                            WidgetType.WEB_URL -> if (scale.isCompact) 260.dp else 320.dp
                            else -> if (scale.isCompact) 210.dp else 248.dp
                        }
                        when (widget.type) {
                            WidgetType.FAMILY_NOTICE -> FamilyNoticeWidgetCard(
                                message = settings.familyNoticeText,
                                modifier = Modifier
                                    .width(cardWidth)
                                    .fillMaxHeight(),
                                onClick = onOpenQrDialog
                            )
                            WidgetType.SYSTEM_GAUGES -> SystemGaugesWidgetCard(
                                health = health,
                                adbState = adbState,
                                modifier = Modifier
                                    .width(cardWidth)
                                    .fillMaxHeight(),
                                onBoost = onBoostRam
                            )
                            WidgetType.WORLD_CLOCK -> WorldClockWidgetCard(
                                now = now,
                                use24Hour = settings.use24HourClock,
                                modifier = Modifier
                                    .width(cardWidth)
                                    .fillMaxHeight()
                            )
                            WidgetType.WEB_URL -> WebWidgetCard(
                                config = widget,
                                modifier = Modifier
                                    .width(cardWidth)
                                    .fillMaxHeight(),
                                onOpenInPip = onOpenPip
                            )
                        }
                    }

                    if (enabledWidgets.isEmpty()) {
                        item {
                            FocusCard(
                                modifier = Modifier
                                    .width(240.dp)
                                    .fillMaxHeight(),
                                containerColor = DColors.SurfaceGlass,
                                onClick = { showAddWidgetDialog = true }
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        tint = DColors.Accent,
                                        modifier = Modifier.size(30.dp)
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = "Add Live Widgets",
                                        color = DColors.TextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // --- BOTTOM: Pinned Apps Dock + Quick Action Bar ---
            Column(modifier = Modifier.fillMaxWidth()) {
                if (pinnedApps.isNotEmpty()) {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp)
                    ) {
                        items(pinnedApps, key = { it.packageName }) { app ->
                            val iconBmp = remember(app.packageName) {
                                appRepository.getAppIconBitmap(app.packageName, 128)
                            }
                            FocusCard(
                                modifier = Modifier
                                    .width(if (scale.isCompact) 92.dp else 118.dp)
                                    .height(if (scale.isCompact) 74.dp else 86.dp),
                                shape = RoundedCornerShape(scale.cardCorner),
                                containerColor = DColors.SurfaceGlass,
                                onClick = { onLaunchApp(app) },
                                onLongClick = { selectedDockMenuApp = app }
                            ) { isFocused ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    if (iconBmp != null) {
                                        Image(
                                            bitmap = iconBmp.asImageBitmap(),
                                            contentDescription = app.label,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(8.dp))
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.RocketLaunch,
                                            contentDescription = app.label,
                                            tint = DColors.Accent,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = app.label,
                                        color = if (isFocused) Color.White else DColors.TextSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = if (isFocused) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Quick Corner Action Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DActionChip(label = "Apps", icon = Icons.Rounded.Apps, onClick = onOpenApps)
                    DActionChip(label = "Boost", icon = Icons.Rounded.Bolt, onClick = onBoostRam)
                    DActionChip(
                        label = "PiP",
                        icon = Icons.Rounded.PictureInPictureAlt,
                        onClick = { onOpenPip("https://m.youtube.com", "Corner YouTube") }
                    )
                    DActionChip(label = "Power Hub", icon = Icons.Rounded.Build, onClick = onOpenPowerHub)
                    DActionChip(label = "QR Remote", icon = Icons.Rounded.QrCode2, onClick = onOpenQrDialog)
                    DActionChip(label = "Settings", icon = Icons.Rounded.Settings, onClick = onOpenSettings)
                }
            }
        }
    }

    // Dock Long-press Quick Menu
    selectedDockMenuApp?.let { app ->
        AlertDialog(
            onDismissRequest = { selectedDockMenuApp = null },
            containerColor = DColors.Surface,
            title = { Text(app.label, color = DColors.TextPrimary, fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DActionChip(
                        label = "Open App",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            selectedDockMenuApp = null
                            onLaunchApp(app)
                        }
                    )
                    DActionChip(
                        label = "Launch in Corner Freeform",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            selectedDockMenuApp = null
                            onLaunchFreeform(app)
                        }
                    )
                    DActionChip(
                        label = "Unpin from Dock",
                        accentColor = DColors.Warning,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            selectedDockMenuApp = null
                            onUnpinDockApp(app.packageName)
                        }
                    )
                }
            },
            confirmButton = {
                DActionChip(label = "Close", onClick = { selectedDockMenuApp = null })
            }
        )
    }

    // Built-in Widget Gallery & Add Custom URL Dialog
    if (showAddWidgetDialog) {
        var newTitle by remember { mutableStateOf("") }
        var newUrl by remember { mutableStateOf("https://") }
        AlertDialog(
            onDismissRequest = { showAddWidgetDialog = false },
            containerColor = DColors.Surface,
            title = {
                Text("Widget Gallery", color = DColors.TextPrimary, fontWeight = FontWeight.SemiBold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Toggle built-in & preset widgets:",
                        color = DColors.TextSecondary,
                        fontSize = 12.sp
                    )
                    settings.widgets.forEach { w ->
                        DActionChip(
                            label = "${if (w.enabled) "ON" else "OFF"}  •  ${w.title}",
                            selected = w.enabled,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onToggleWidgetPreset(w.id) }
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Add Custom Live URL Widget:",
                        color = DColors.TextSecondary,
                        fontSize = 12.sp
                    )
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        label = { Text("Widget Title") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = DColors.Accent,
                            unfocusedBorderColor = DColors.BorderStrong,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newUrl,
                        onValueChange = { newUrl = it },
                        label = { Text("URL (https://...)") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = DColors.Accent,
                            unfocusedBorderColor = DColors.BorderStrong,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                DActionChip(
                    label = "Add URL Widget",
                    selected = true,
                    onClick = {
                        if (newUrl.trim().length > 8) {
                            onAddWidgetUrl(newTitle.trim(), newUrl.trim())
                            showAddWidgetDialog = false
                        }
                    }
                )
            },
            dismissButton = {
                DActionChip(label = "Close", onClick = { showAddWidgetDialog = false })
            }
        )
    }
}

@Composable
private fun HealthStat(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: String,
    tint: Color
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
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
private fun FamilyNoticeWidgetCard(
    message: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    FocusCard(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        containerColor = DColors.SurfaceGlass,
        focusedScale = 1.04f,
        unfocusedAlpha = 0.94f,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Campaign,
                    contentDescription = null,
                    tint = DColors.Accent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "FAMILY NOTICE",
                    color = DColors.Accent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
            }
            Text(
                text = message.ifBlank { "No notices yet — scan QR to post a message." },
                color = DColors.TextPrimary,
                fontSize = 14.sp,
                lineHeight = 19.sp,
                maxLines = 5,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Tap to update via Phone QR",
                color = DColors.TextMuted,
                fontSize = 10.sp
            )
        }
    }
}

@Composable
private fun SystemGaugesWidgetCard(
    health: SystemHealth,
    adbState: AdbState,
    modifier: Modifier = Modifier,
    onBoost: () -> Unit
) {
    FocusCard(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        containerColor = DColors.SurfaceGlass,
        focusedScale = 1.04f,
        unfocusedAlpha = 0.94f,
        onClick = onBoost
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SYSTEM GAUGES",
                    color = DColors.Accent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Text(
                    text = adbState.label,
                    color = if (adbState == AdbState.CONNECTED) DColors.Success else DColors.Warning,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            GaugeBar(
                label = "Free RAM (${health.freeRamMb}/${health.totalRamMb} MB)",
                fraction = health.freeRamPercent / 100f,
                color = if (health.freeRamPercent < 20) DColors.Warning else DColors.Accent
            )
            val storFrac = if (health.totalStorageGb > 0f) {
                (health.freeStorageGb / health.totalStorageGb).coerceIn(0f, 1f)
            } else 0f
            GaugeBar(
                label = String.format(Locale.US, "Storage (%.1f / %.0f GB free)", health.freeStorageGb, health.totalStorageGb),
                fraction = storFrac,
                color = if (health.isLowStorage) DColors.Danger else DColors.Success
            )
            Text(
                text = "↓ ${health.downloadKbps} KB/s  •  ↑ ${health.uploadKbps} KB/s  •  Tap to Boost",
                color = DColors.TextMuted,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun GaugeBar(label: String, fraction: Float, color: Color) {
    Column {
        Text(text = label, color = DColors.TextSecondary, fontSize = 11.sp, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(DColors.Background)
                .border(0.5.dp, DColors.Border, RoundedCornerShape(99.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceIn(0.02f, 1f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(99.dp))
                    .background(color)
            )
        }
    }
}

@Composable
private fun WorldClockWidgetCard(
    now: Date,
    use24Hour: Boolean,
    modifier: Modifier = Modifier
) {
    val zones = remember {
        listOf(
            "Colombo" to "Asia/Colombo",
            "London" to "Europe/London",
            "New York" to "America/New_York",
            "Tokyo" to "Asia/Tokyo"
        )
    }
    val pattern = if (use24Hour) "HH:mm" else "h:mm a"

    GlassPanel(modifier = modifier, backgroundColor = DColors.SurfaceGlass) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Public,
                    contentDescription = null,
                    tint = DColors.Accent,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "WORLD CLOCK",
                    color = DColors.Accent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
            }
            zones.forEach { (city, tzId) ->
                val fmt = remember(tzId, pattern) {
                    SimpleDateFormat(pattern, Locale.US).apply {
                        timeZone = TimeZone.getTimeZone(tzId)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(city, color = DColors.TextSecondary, fontSize = 12.sp)
                    Text(
                        fmt.format(now),
                        color = DColors.TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}

private fun loadSampledWallpaper(path: String): Bitmap? {
    val file = File(path)
    if (!file.exists()) return null
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        val maxSide = 1280
        var sample = 1
        while (bounds.outWidth / sample > maxSide || bounds.outHeight / sample > maxSide) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeFile(path, opts)
    } catch (_: Exception) {
        null
    }
}
