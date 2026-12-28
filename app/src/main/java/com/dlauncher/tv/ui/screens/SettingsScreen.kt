package com.dlauncher.tv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Upload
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dlauncher.tv.data.IdleTimeoutOption
import com.dlauncher.tv.data.LauncherMode
import com.dlauncher.tv.data.LauncherSettings
import com.dlauncher.tv.data.WidgetRefreshOption
import com.dlauncher.tv.data.WidgetType
import com.dlauncher.tv.ui.components.DActionChip
import com.dlauncher.tv.ui.components.GlassPanel
import com.dlauncher.tv.ui.components.SectionHeader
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
    onAddWidgetUrl: (title: String, url: String) -> Unit,
    onToggleWidget: (String) -> Unit,
    onCycleWidgetRefresh: (String) -> Unit,
    onDeleteWidget: (String) -> Unit,
    onToggleCompanionServer: (Boolean) -> Unit,
    onOpenQrDialog: () -> Unit,
    onExportConfig: () -> Unit,
    onImportConfig: () -> Unit
) {
    val scale = LocalDScale.current
    var noticeDraft by remember(settings.familyNoticeText) { mutableStateOf(settings.familyNoticeText) }
    var newWidgetTitle by remember { mutableStateOf("") }
    var newWidgetUrl by remember { mutableStateOf("https://") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DColors.Background)
            .overscanSafe(scale)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DActionChip(label = "Home", icon = Icons.Rounded.ArrowBack, onClick = onBackHome)
            Text(
                text = "Settings",
                color = DColors.TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            DActionChip(label = "QR Remote", icon = Icons.Rounded.QrCode2, onClick = onOpenQrDialog)
        }

        Spacer(Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            // Idle Auto-Wallpaper Return
            item {
                GlassPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader(
                            "Idle Auto-Wallpaper Return",
                            "Automatically fade back to Ambient Home when inactive"
                        )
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
            }

            // Mode & Auto-Night Schedule
            item {
                GlassPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader("Display Mode & OLED Protection")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LauncherMode.entries.forEach { mode ->
                                DActionChip(
                                    label = mode.label,
                                    selected = settings.launcherMode == mode,
                                    onClick = { onUpdateSettings { it.copy(launcherMode = mode) } }
                                )
                            }
                            DActionChip(
                                label = "Auto-Night: ${if (settings.autoNightEnabled) "ON" else "OFF"}",
                                selected = settings.autoNightEnabled,
                                onClick = { onUpdateSettings { it.copy(autoNightEnabled = !it.autoNightEnabled) } }
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DActionChip(
                                label = "Clock: ${if (settings.use24HourClock) "24-Hour" else "12-Hour"}",
                                selected = settings.use24HourClock,
                                onClick = { onUpdateSettings { it.copy(use24HourClock = !it.use24HourClock) } }
                            )
                            DActionChip(
                                label = "Burn-in Pixel Shift: ${if (settings.burnInShiftEnabled) "ON" else "OFF"}",
                                selected = settings.burnInShiftEnabled,
                                onClick = { onUpdateSettings { it.copy(burnInShiftEnabled = !it.burnInShiftEnabled) } }
                            )
                            DActionChip(
                                label = "Virtual Mouse Key: ${if (settings.virtualMouseShortcutEnabled) "ON" else "OFF"}",
                                selected = settings.virtualMouseShortcutEnabled,
                                onClick = {
                                    onUpdateSettings {
                                        it.copy(virtualMouseShortcutEnabled = !it.virtualMouseShortcutEnabled)
                                    }
                                }
                            )
                        }
                        if (settings.autoNightEnabled) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DActionChip(
                                    label = "Night Start: ${settings.autoNightStartHour}:00",
                                    onClick = {
                                        onUpdateSettings {
                                            it.copy(autoNightStartHour = (it.autoNightStartHour + 1) % 24)
                                        }
                                    }
                                )
                                DActionChip(
                                    label = "Night End: ${settings.autoNightEndHour}:00",
                                    onClick = {
                                        onUpdateSettings {
                                            it.copy(autoNightEndHour = (it.autoNightEndHour + 1) % 24)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Automation & Safety
            item {
                GlassPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader("Performance & Storage Guard")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DActionChip(
                                label = "Boot Auto-Boost: ${if (settings.bootAutoBoost) "ON" else "OFF"}",
                                selected = settings.bootAutoBoost,
                                onClick = { onUpdateSettings { it.copy(bootAutoBoost = !it.bootAutoBoost) } }
                            )
                            DActionChip(
                                label = "Auto-Freeze Idle Apps: ${if (settings.autoFreezeIdleApps) "ON" else "OFF"}",
                                selected = settings.autoFreezeIdleApps,
                                onClick = { onUpdateSettings { it.copy(autoFreezeIdleApps = !it.autoFreezeIdleApps) } }
                            )
                            DActionChip(
                                label = "Storage Guard (<1 GB): ${if (settings.storageGuardEnabled) "ON" else "OFF"}",
                                selected = settings.storageGuardEnabled,
                                onClick = { onUpdateSettings { it.copy(storageGuardEnabled = !it.storageGuardEnabled) } }
                            )
                        }
                    }
                }
            }

            // Wallpaper Picker
            item {
                GlassPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader("Wallpapers & Slideshow", "${settings.wallpaperPaths.size} custom wallpaper(s)")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DActionChip(
                                label = "Pick Wallpaper Image",
                                icon = Icons.Rounded.Image,
                                selected = true,
                                onClick = onPickWallpaper
                            )
                            DActionChip(
                                label = "Ambient Gradient Only",
                                onClick = { onUpdateSettings { it.copy(activeWallpaperPath = null, slideshowEnabled = false) } }
                            )
                            DActionChip(
                                label = "Slideshow: ${if (settings.slideshowEnabled) "ON" else "OFF"}",
                                selected = settings.slideshowEnabled,
                                onClick = { onUpdateSettings { it.copy(slideshowEnabled = !it.slideshowEnabled) } }
                            )
                        }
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
            }

            // Family Notice Board editor
            item {
                GlassPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader("Family Notice Board")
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
                                onClick = { onUpdateSettings { it.copy(familyNoticeText = noticeDraft.trim()) } }
                            )
                        }
                    }
                }
            }

            // Widget Manager
            item {
                GlassPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader("Live Widget Manager")
                        settings.widgets.forEach { w ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(w.title, color = DColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                    if (w.url.isNotBlank()) {
                                        Text(w.url, color = DColors.TextMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                if (w.type == WidgetType.WEB_URL) {
                                    DActionChip(
                                        label = "Refresh: ${w.refreshInterval.label}",
                                        onClick = { onCycleWidgetRefresh(w.id) }
                                    )
                                }
                                DActionChip(
                                    label = if (w.enabled) "ON" else "OFF",
                                    selected = w.enabled,
                                    onClick = { onToggleWidget(w.id) }
                                )
                                if (w.type == WidgetType.WEB_URL && w.id != "cricket_scores") {
                                    DActionChip(
                                        label = "Delete",
                                        icon = Icons.Rounded.Delete,
                                        accentColor = DColors.Danger,
                                        onClick = { onDeleteWidget(w.id) }
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = newWidgetTitle,
                                onValueChange = { newWidgetTitle = it },
                                label = { Text("Title") },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = DColors.Accent,
                                    unfocusedBorderColor = DColors.BorderStrong,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                ),
                                modifier = Modifier.weight(0.7f)
                            )
                            OutlinedTextField(
                                value = newWidgetUrl,
                                onValueChange = { newWidgetUrl = it },
                                label = { Text("URL") },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = DColors.Accent,
                                    unfocusedBorderColor = DColors.BorderStrong,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                ),
                                modifier = Modifier.weight(1.3f)
                            )
                            DActionChip(
                                label = "Add",
                                icon = Icons.Rounded.Add,
                                selected = true,
                                onClick = {
                                    if (newWidgetUrl.trim().length > 8) {
                                        onAddWidgetUrl(newWidgetTitle.trim(), newWidgetUrl.trim())
                                        newWidgetTitle = ""
                                        newWidgetUrl = "https://"
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // QR Companion Server & Config Backup
            item {
                GlassPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader(
                            "Phone QR Companion & Config Backup",
                            "Local server: http://$localIp:${settings.companionPort}"
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DActionChip(
                                label = "QR Server: ${if (settings.companionServerEnabled) "Running" else "Stopped"}",
                                selected = settings.companionServerEnabled,
                                onClick = { onToggleCompanionServer(!settings.companionServerEnabled) }
                            )
                            DActionChip(
                                label = "Export JSON Backup",
                                icon = Icons.Rounded.Upload,
                                onClick = onExportConfig
                            )
                            DActionChip(
                                label = "Import JSON Backup",
                                icon = Icons.Rounded.Download,
                                onClick = onImportConfig
                            )
                        }
                    }
                }
            }

            // Hidden Apps Manager
            if (settings.hiddenPackages.isNotEmpty()) {
                item {
                    GlassPanel(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionHeader("Hidden Apps (${settings.hiddenPackages.size})")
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
