package com.dlauncher.tv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.SportsCricket
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dlauncher.tv.data.IdleTimeoutOption
import com.dlauncher.tv.data.LauncherMode
import com.dlauncher.tv.data.LauncherSettings
import com.dlauncher.tv.ui.components.DActionChip
import com.dlauncher.tv.ui.components.DToggleRow
import com.dlauncher.tv.ui.components.GroupedSettingsCard
import com.dlauncher.tv.ui.theme.DColors
import com.dlauncher.tv.ui.theme.LocalDScale
import com.dlauncher.tv.ui.theme.overscanSafe
import java.io.File

@Composable
fun SettingsScreen(
    settings: LauncherSettings,
    localIp: String,
    onBackHome: () -> Unit,
    onUpdateSettings: ((LauncherSettings) -> LauncherSettings) -> Unit,
    onPickWallpaper: () -> Unit,
    onRemoveWallpaper: (String) -> Unit,
    onOpenScorePicker: () -> Unit,
    onOpenAndroidWidgetPicker: () -> Unit,
    onToggleCompanionServer: (Boolean) -> Unit,
    onOpenQrDialog: () -> Unit,
    onExportConfig: () -> Unit,
    onImportConfig: () -> Unit
) {
    val scale = LocalDScale.current
    var noticeDraft by remember(settings.familyNoticeText) { mutableStateOf(settings.familyNoticeText) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0A0F1B), DColors.Background)))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .overscanSafe(scale)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DActionChip(label = "Home", icon = Icons.AutoMirrored.Rounded.ArrowBack, onClick = onBackHome)
                Text(
                    text = "Settings",
                    color = DColors.TextPrimary,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                DActionChip(label = "QR Remote", icon = Icons.Rounded.QrCode2, onClick = onOpenQrDialog)
            }

            Spacer(Modifier.height(14.dp))

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                item {
                    GroupedSettingsCard(
                        title = "Idle Auto-Wallpaper Return",
                        subtitle = "Smoothly fades back to the Ambient Home screen when inactive"
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IdleTimeoutOption.entries.forEach { opt ->
                                DActionChip(
                                    label = opt.label,
                                    selected = settings.idleTimeout == opt,
                                    onClick = { onUpdateSettings { it.copy(idleTimeout = opt) } }
                                )
                            }
                        }
                    }
                }

                item {
                    GroupedSettingsCard(
                        title = "Appearance & OLED Care",
                        subtitle = "Modes, auto-night schedule, clock format, and burn-in protection"
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LauncherMode.entries.forEach { mode ->
                                DActionChip(
                                    label = mode.label,
                                    selected = settings.launcherMode == mode,
                                    onClick = { onUpdateSettings { it.copy(launcherMode = mode) } }
                                )
                            }
                        }
                        DToggleRow(
                            title = "Auto-Night Schedule",
                            subtitle = "Automatically dims to Night mode from ${settings.autoNightStartHour}:00 to ${settings.autoNightEndHour}:00",
                            checked = settings.autoNightEnabled,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(autoNightEnabled = v) } }
                        )
                        if (settings.autoNightEnabled) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DActionChip(
                                    label = "Start: ${settings.autoNightStartHour}:00",
                                    onClick = { onUpdateSettings { it.copy(autoNightStartHour = (it.autoNightStartHour + 1) % 24) } }
                                )
                                DActionChip(
                                    label = "End: ${settings.autoNightEndHour}:00",
                                    onClick = { onUpdateSettings { it.copy(autoNightEndHour = (it.autoNightEndHour + 1) % 24) } }
                                )
                            }
                        }
                        DToggleRow(
                            title = "24-Hour Clock",
                            checked = settings.use24HourClock,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(use24HourClock = v) } }
                        )
                        DToggleRow(
                            title = "Soft-Blur Wallpaper",
                            subtitle = "Applies fast Android 10-friendly ambient blur behind dock & widgets",
                            checked = settings.blurWallpaper,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(blurWallpaper = v) } }
                        )
                        DToggleRow(
                            title = "OLED Burn-In Pixel Shift",
                            checked = settings.burnInShiftEnabled,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(burnInShiftEnabled = v) } }
                        )
                    }
                }

                item {
                    GroupedSettingsCard(
                        title = "Live Scores & Native Widgets",
                        subtitle = "${settings.pinnedScorePills.size} score pill(s)  •  ${settings.pinnedAndroidWidgets.size} Android widget(s)"
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DActionChip(
                                label = "Pin Live Score",
                                icon = Icons.Rounded.SportsCricket,
                                selected = true,
                                accentColor = DColors.LiveGreen,
                                onClick = onOpenScorePicker
                            )
                            DActionChip(
                                label = "Add Android Widget",
                                icon = Icons.Rounded.Widgets,
                                onClick = onOpenAndroidWidgetPicker
                            )
                        }
                    }
                }

                item {
                    GroupedSettingsCard(
                        title = "Automation & Input",
                        subtitle = "Performance guards and TV remote shortcuts"
                    ) {
                        DToggleRow(
                            title = "Boot Auto-Boost",
                            subtitle = "Automatically frees background RAM after TV box boots",
                            checked = settings.bootAutoBoost,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(bootAutoBoost = v) } }
                        )
                        DToggleRow(
                            title = "Auto-Freeze Idle Apps",
                            subtitle = "Force-stops idle user apps when returning to Ambient Home",
                            checked = settings.autoFreezeIdleApps,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(autoFreezeIdleApps = v) } }
                        )
                        DToggleRow(
                            title = "Storage Guard (<1 GB Warning)",
                            checked = settings.storageGuardEnabled,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(storageGuardEnabled = v) } }
                        )
                        DToggleRow(
                            title = "Virtual Mouse Shortcut",
                            subtitle = "Long-press Menu key on remote to toggle on-screen pointer",
                            checked = settings.virtualMouseShortcutEnabled,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(virtualMouseShortcutEnabled = v) } }
                        )
                    }
                }

                item {
                    GroupedSettingsCard(
                        title = "Wallpapers & Slideshow",
                        subtitle = "${settings.wallpaperPaths.size} custom wallpaper(s)"
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DActionChip(label = "Pick Image", icon = Icons.Rounded.Image, selected = true, onClick = onPickWallpaper)
                            DActionChip(
                                label = "Gradient Only",
                                onClick = { onUpdateSettings { it.copy(activeWallpaperPath = null, slideshowEnabled = false) } }
                            )
                        }
                        DToggleRow(
                            title = "Wallpaper Slideshow",
                            checked = settings.slideshowEnabled,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(slideshowEnabled = v) } }
                        )
                        settings.wallpaperPaths.forEach { path ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = File(path).name,
                                    color = if (settings.activeWallpaperPath == path) DColors.Accent else DColors.TextSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    DActionChip(
                                        label = if (settings.activeWallpaperPath == path) "Active" else "Use",
                                        selected = settings.activeWallpaperPath == path,
                                        onClick = { onUpdateSettings { it.copy(activeWallpaperPath = path) } }
                                    )
                                    DActionChip(
                                        label = "Remove",
                                        icon = Icons.Rounded.Delete,
                                        accentColor = DColors.Danger,
                                        onClick = { onRemoveWallpaper(path) }
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    GroupedSettingsCard(title = "Family Notice Pill") {
                        DToggleRow(
                            title = "Show Notice Pill on Home",
                            checked = settings.showFamilyNoticePill,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(showFamilyNoticePill = v) } }
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = noticeDraft,
                                onValueChange = { noticeDraft = it },
                                placeholder = { Text("Message displayed on Home...") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = DColors.Accent,
                                    unfocusedBorderColor = DColors.BorderStrong,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            DActionChip(
                                label = "Save",
                                selected = true,
                                onClick = {
                                    onUpdateSettings {
                                        it.copy(familyNoticeText = noticeDraft.trim(), showFamilyNoticePill = noticeDraft.isNotBlank())
                                    }
                                }
                            )
                        }
                    }
                }

                item {
                    GroupedSettingsCard(
                        title = "Phone QR Companion & Backup",
                        subtitle = "http://$localIp:${settings.companionPort}"
                    ) {
                        DToggleRow(
                            title = "QR Companion Server",
                            subtitle = "Zero-install mobile web remote on port ${settings.companionPort}",
                            checked = settings.companionServerEnabled,
                            onCheckedChange = onToggleCompanionServer
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DActionChip(label = "Export JSON Backup", icon = Icons.Rounded.Upload, onClick = onExportConfig)
                            DActionChip(label = "Import JSON Backup", icon = Icons.Rounded.Download, onClick = onImportConfig)
                        }
                    }
                }

                if (settings.hiddenPackages.isNotEmpty()) {
                    item {
                        GroupedSettingsCard(title = "Hidden Apps (${settings.hiddenPackages.size})") {
                            settings.hiddenPackages.forEach { pkg ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(pkg, color = DColors.TextSecondary, fontSize = 12.sp)
                                    DActionChip(
                                        label = "Unhide",
                                        onClick = {
                                            onUpdateSettings { s ->
                                                s.copy(hiddenPackages = s.hiddenPackages.filterNot { it == pkg })
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
