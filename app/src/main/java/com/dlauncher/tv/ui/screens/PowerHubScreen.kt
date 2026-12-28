package com.dlauncher.tv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.ViewQuilt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dlauncher.tv.adb.AdbState
import com.dlauncher.tv.data.AppInfo
import com.dlauncher.tv.data.AppTier
import com.dlauncher.tv.data.LauncherSettings
import com.dlauncher.tv.ui.components.DActionChip
import com.dlauncher.tv.ui.components.GlassPanel
import com.dlauncher.tv.ui.components.SectionHeader
import com.dlauncher.tv.ui.components.StatusBadge
import com.dlauncher.tv.ui.theme.DColors
import com.dlauncher.tv.ui.theme.LocalDScale
import com.dlauncher.tv.ui.theme.overscanSafe
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class PowerTab(val label: String) {
    OVERVIEW("Overview"),
    DEBLOATER("Debloater"),
    RESTORE("Restore"),
    TWEAKS("Tweaks & Macros"),
    TERMINAL("Terminal")
}

@Composable
fun PowerHubScreen(
    settings: LauncherSettings,
    adbState: AdbState,
    adbLastError: String?,
    adbLogs: List<String>,
    allApps: List<AppInfo>,
    stockLaunchers: List<AppInfo>,
    sleepTimerRemainingMin: Int?,
    onBackHome: () -> Unit,
    onReconnectAdb: (host: String, port: Int) -> Unit,
    onBoostRam: () -> Unit,
    onTrimCache: () -> Unit,
    onRunDexopt: () -> Unit,
    onPickApkToSideload: () -> Unit,
    onDisableApp: (AppInfo) -> Unit,
    onUninstallApp: (AppInfo) -> Unit,
    onRestorePackage: (String) -> Unit,
    onSetHomeDefault: () -> Unit,
    onSetAnimationScale: (Float) -> Unit,
    onUnlockFreeform: () -> Unit,
    onSetForceLandscape: (Boolean) -> Unit,
    onSetSleepTimer: (Int) -> Unit,
    onAddMacro: (name: String, cmd: String) -> Unit,
    onRemoveMacro: (String) -> Unit,
    onRunShellCommand: (String) -> Unit,
    onClearLogs: () -> Unit,
    onReboot: () -> Unit,
    onRebootRecovery: () -> Unit,
    onSleepNow: () -> Unit
) {
    val scale = LocalDScale.current
    var activeTab by remember { mutableStateOf(PowerTab.OVERVIEW) }
    var hostInput by remember(settings.adbHost) { mutableStateOf(settings.adbHost) }
    var portInput by remember(settings.adbPort) { mutableStateOf(settings.adbPort.toString()) }
    var pendingDebloat by remember { mutableStateOf<Pair<AppInfo, String>?>(null) }
    var takeoverTarget by remember { mutableStateOf<AppInfo?>(null) }
    var showAddMacro by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DColors.Background)
            .overscanSafe(scale)
    ) {
        // Header + Tabs
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DActionChip(label = "Home", icon = Icons.Rounded.ArrowBack, onClick = onBackHome)
            Text(
                text = "Local ADB Power Hub",
                color = DColors.TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            val adbColor = when (adbState) {
                AdbState.CONNECTED -> DColors.Success
                AdbState.CONNECTING, AdbState.UNAUTHORIZED -> DColors.Warning
                AdbState.DISCONNECTED -> DColors.Danger
            }
            StatusBadge(text = "ADB: ${adbState.label}", color = adbColor)
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PowerTab.entries.forEach { tab ->
                DActionChip(
                    label = tab.label,
                    selected = activeTab == tab,
                    onClick = { activeTab = tab }
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        when (activeTab) {
            PowerTab.OVERVIEW -> OverviewTab(
                adbState = adbState,
                adbLastError = adbLastError,
                hostInput = hostInput,
                portInput = portInput,
                stockLaunchers = stockLaunchers,
                onHostChange = { hostInput = it },
                onPortChange = { portInput = it.filter { c -> c.isDigit() } },
                onReconnect = {
                    val p = portInput.toIntOrNull() ?: 5555
                    onReconnectAdb(hostInput.trim().ifBlank { "127.0.0.1" }, p)
                },
                onBoostRam = onBoostRam,
                onTrimCache = onTrimCache,
                onRunDexopt = onRunDexopt,
                onPickApk = onPickApkToSideload,
                onSetHomeDefault = onSetHomeDefault,
                onTakeoverClick = { takeoverTarget = it },
                onReboot = onReboot,
                onRebootRecovery = onRebootRecovery,
                onSleepNow = onSleepNow
            )

            PowerTab.DEBLOATER -> DebloaterTab(
                allApps = allApps,
                onDisable = { pendingDebloat = it to "DISABLE" },
                onUninstall = { pendingDebloat = it to "UNINSTALL" }
            )

            PowerTab.RESTORE -> RestoreTab(
                records = settings.debloatHistory,
                onRestore = onRestorePackage
            )

            PowerTab.TWEAKS -> TweaksAndMacrosTab(
                settings = settings,
                sleepTimerRemainingMin = sleepTimerRemainingMin,
                onSetAnimationScale = onSetAnimationScale,
                onUnlockFreeform = onUnlockFreeform,
                onSetForceLandscape = onSetForceLandscape,
                onSetSleepTimer = onSetSleepTimer,
                onRunMacro = onRunShellCommand,
                onRemoveMacro = onRemoveMacro,
                onShowAddMacro = { showAddMacro = true }
            )

            PowerTab.TERMINAL -> TerminalTab(
                logs = adbLogs,
                onRunCommand = onRunShellCommand,
                onClearLogs = onClearLogs
            )
        }
    }

    // Confirm Uninstall / Disable dialog
    pendingDebloat?.let { (app, action) ->
        AlertDialog(
            onDismissRequest = { pendingDebloat = null },
            containerColor = DColors.Surface,
            title = {
                Text(
                    if (action == "UNINSTALL") "Uninstall ${app.label}?" else "Disable ${app.label}?",
                    color = DColors.TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Text(
                    text = "Package: ${app.packageName}\nTier: ${app.tier.label}\n\nThis runs safely for user 0 only. You can restore it anytime from the Restore tab.",
                    color = DColors.TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                DActionChip(
                    label = if (action == "UNINSTALL") "Confirm Uninstall" else "Confirm Disable",
                    selected = true,
                    accentColor = DColors.Danger,
                    onClick = {
                        pendingDebloat = null
                        if (action == "UNINSTALL") onUninstallApp(app) else onDisableApp(app)
                    }
                )
            },
            dismissButton = {
                DActionChip(label = "Cancel", onClick = { pendingDebloat = null })
            }
        )
    }

    // Stock Launcher Takeover Safety Confirmation
    takeoverTarget?.let { launcher ->
        AlertDialog(
            onDismissRequest = { takeoverTarget = null },
            containerColor = DColors.Surface,
            title = {
                Text("Disable ${launcher.label}?", color = DColors.Warning, fontWeight = FontWeight.SemiBold)
            },
            text = {
                Text(
                    "Make sure D Launcher opens cleanly when you press the Home button before disabling ${launcher.packageName}. You can always re-enable it from the Restore tab.",
                    color = DColors.TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                DActionChip(
                    label = "Disable Stock Launcher",
                    selected = true,
                    accentColor = DColors.Warning,
                    onClick = {
                        takeoverTarget = null
                        onSetHomeDefault()
                        onDisableApp(launcher)
                    }
                )
            },
            dismissButton = {
                DActionChip(label = "Cancel", onClick = { takeoverTarget = null })
            }
        )
    }

    // Add Macro Dialog
    if (showAddMacro) {
        var name by remember { mutableStateOf("") }
        var cmd by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddMacro = false },
            containerColor = DColors.Surface,
            title = { Text("New ADB Macro", color = DColors.TextPrimary, fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Macro Name") },
                        singleLine = true,
                        colors = darkFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = cmd,
                        onValueChange = { cmd = it },
                        label = { Text("Shell Command") },
                        singleLine = true,
                        colors = darkFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                DActionChip(
                    label = "Save Macro",
                    selected = true,
                    onClick = {
                        if (name.isNotBlank() && cmd.isNotBlank()) {
                            onAddMacro(name, cmd)
                            showAddMacro = false
                        }
                    }
                )
            },
            dismissButton = {
                DActionChip(label = "Cancel", onClick = { showAddMacro = false })
            }
        )
    }
}

@Composable
private fun OverviewTab(
    adbState: AdbState,
    adbLastError: String?,
    hostInput: String,
    portInput: String,
    stockLaunchers: List<AppInfo>,
    onHostChange: (String) -> Unit,
    onPortChange: (String) -> Unit,
    onReconnect: () -> Unit,
    onBoostRam: () -> Unit,
    onTrimCache: () -> Unit,
    onRunDexopt: () -> Unit,
    onPickApk: () -> Unit,
    onSetHomeDefault: () -> Unit,
    onTakeoverClick: (AppInfo) -> Unit,
    onReboot: () -> Unit,
    onRebootRecovery: () -> Unit,
    onSleepNow: () -> Unit
) {
    val statusColor = when (adbState) {
        AdbState.CONNECTED -> DColors.Success
        AdbState.CONNECTING, AdbState.UNAUTHORIZED -> DColors.Warning
        AdbState.DISCONNECTED -> DColors.Danger
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        // ADB Connection Card
        item {
            GlassPanel(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(11.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Local ADB Connection (${adbState.label})",
                            color = DColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = hostInput,
                            onValueChange = onHostChange,
                            label = { Text("Host") },
                            singleLine = true,
                            colors = darkFieldColors(),
                            modifier = Modifier.weight(1.4f)
                        )
                        OutlinedTextField(
                            value = portInput,
                            onValueChange = onPortChange,
                            label = { Text("Port") },
                            singleLine = true,
                            colors = darkFieldColors(),
                            modifier = Modifier.weight(0.7f)
                        )
                        DActionChip(
                            label = "Reconnect",
                            icon = Icons.Rounded.Refresh,
                            selected = true,
                            onClick = onReconnect
                        )
                    }
                    if (!adbLastError.isNullOrBlank()) {
                        Text(text = adbLastError, color = DColors.Warning, fontSize = 11.sp)
                    }
                    Text(
                        text = "First-time Android 10 setup: Enable USB Debugging in Developer Options, connect PC once and run `adb tcpip 5555`, then tap Reconnect & approve the prompt.",
                        color = DColors.TextMuted,
                        fontSize = 11.sp
                    )
                }
            }
        }

        // Performance & Maintenance
        item {
            GlassPanel(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader("One-Tap Maintenance", "Free RAM, trim caches, and optimize apps")
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        DActionChip(label = "Boost RAM", icon = Icons.Rounded.Bolt, selected = true, onClick = onBoostRam)
                        DActionChip(label = "Trim Cache", icon = Icons.Rounded.CleaningServices, onClick = onTrimCache)
                        DActionChip(label = "Dexopt Optimize", icon = Icons.Rounded.Speed, onClick = onRunDexopt)
                        DActionChip(label = "Sideload APK", icon = Icons.Rounded.InstallMobile, onClick = onPickApk)
                    }
                }
            }
        }

        // Stock Launcher Takeover Wizard
        item {
            GlassPanel(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        "Stock Launcher Takeover",
                        "Set D Launcher as Home first, then safely disable stock launcher"
                    )
                    DActionChip(
                        label = "Step 1: Set D Launcher as Default Home (ADB)",
                        selected = true,
                        onClick = onSetHomeDefault
                    )
                    if (stockLaunchers.isEmpty()) {
                        Text(
                            "No other active stock launcher packages detected.",
                            color = DColors.TextMuted,
                            fontSize = 12.sp
                        )
                    } else {
                        stockLaunchers.forEach { launcher ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(DColors.Background.copy(alpha = 0.6f))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(launcher.label, color = DColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                    Text(launcher.packageName, color = DColors.TextMuted, fontSize = 10.sp)
                                }
                                DActionChip(
                                    label = "Step 2: Disable",
                                    accentColor = DColors.Warning,
                                    onClick = { onTakeoverClick(launcher) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Power Menu
        item {
            GlassPanel(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader("Power Menu", "Direct hardware controls via local ADB")
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        DActionChip(label = "Sleep", icon = Icons.Rounded.Bedtime, onClick = onSleepNow)
                        DActionChip(label = "Reboot", icon = Icons.Rounded.PowerSettingsNew, accentColor = DColors.Warning, onClick = onReboot)
                        DActionChip(label = "Recovery", icon = Icons.Rounded.PowerSettingsNew, accentColor = DColors.Danger, onClick = onRebootRecovery)
                    }
                }
            }
        }
    }
}

@Composable
private fun DebloaterTab(
    allApps: List<AppInfo>,
    onDisable: (AppInfo) -> Unit,
    onUninstall: (AppInfo) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var tierFilter by remember { mutableStateOf<AppTier?>(null) }

    val filtered = remember(allApps, query, tierFilter) {
        allApps.filter { app ->
            val matchTier = tierFilter == null || app.tier == tierFilter
            val matchQuery = query.isBlank() ||
                app.label.contains(query, ignoreCase = true) ||
                app.packageName.contains(query, ignoreCase = true)
            matchTier && matchQuery
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Filter packages...", fontSize = 12.sp) },
                leadingIcon = { Icon(Icons.Rounded.Search, null, tint = DColors.TextSecondary, modifier = Modifier.size(16.dp)) },
                singleLine = true,
                colors = darkFieldColors(),
                modifier = Modifier.weight(1f)
            )
            DActionChip(label = "All", selected = tierFilter == null, onClick = { tierFilter = null })
            DActionChip(label = "Safe", selected = tierFilter == AppTier.USER, accentColor = DColors.Success, onClick = { tierFilter = AppTier.USER })
            DActionChip(label = "Caution", selected = tierFilter == AppTier.SYSTEM, accentColor = DColors.Warning, onClick = { tierFilter = AppTier.SYSTEM })
            DActionChip(label = "Protected", selected = tierFilter == AppTier.PROTECTED, accentColor = DColors.Danger, onClick = { tierFilter = AppTier.PROTECTED })
        }

        Spacer(Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            items(filtered, key = { it.packageName }) { app ->
                val tierColor = when (app.tier) {
                    AppTier.USER -> DColors.Success
                    AppTier.SYSTEM -> DColors.Warning
                    AppTier.PROTECTED -> DColors.Danger
                }
                GlassPanel(modifier = Modifier.fillMaxWidth(), cornerRadius = 12.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = app.label,
                                    color = DColors.TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                StatusBadge(text = app.tier.label, color = tierColor)
                            }
                            Text(
                                text = app.packageName,
                                color = DColors.TextMuted,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (app.tier == AppTier.PROTECTED) {
                            Text(
                                text = "Locked",
                                color = DColors.TextMuted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        } else {
                            DActionChip(label = "Disable", accentColor = DColors.Warning, onClick = { onDisable(app) })
                            DActionChip(label = "Uninstall", accentColor = DColors.Danger, onClick = { onUninstall(app) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RestoreTab(
    records: List<com.dlauncher.tv.data.DebloatRecord>,
    onRestore: (String) -> Unit
) {
    val fmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    if (records.isEmpty()) {
        GlassPanel(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Rounded.Restore, null, tint = DColors.TextMuted, modifier = Modifier.size(34.dp))
                Spacer(Modifier.height(8.dp))
                Text("No debloat history yet", color = DColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Text(
                    "Any app you uninstall or disable for user 0 appears here for one-tap restore.",
                    color = DColors.TextSecondary,
                    fontSize = 12.sp
                )
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        items(records, key = { it.packageName }) { rec ->
            GlassPanel(modifier = Modifier.fillMaxWidth(), cornerRadius = 12.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(rec.appLabel, color = DColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Text(
                            "${rec.packageName}  •  ${rec.action}  •  ${fmt.format(Date(rec.timestampMs))}",
                            color = DColors.TextMuted,
                            fontSize = 11.sp
                        )
                    }
                    DActionChip(
                        label = "Restore",
                        icon = Icons.Rounded.Restore,
                        selected = true,
                        accentColor = DColors.Success,
                        onClick = { onRestore(rec.packageName) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TweaksAndMacrosTab(
    settings: LauncherSettings,
    sleepTimerRemainingMin: Int?,
    onSetAnimationScale: (Float) -> Unit,
    onUnlockFreeform: () -> Unit,
    onSetForceLandscape: (Boolean) -> Unit,
    onSetSleepTimer: (Int) -> Unit,
    onRunMacro: (String) -> Unit,
    onRemoveMacro: (String) -> Unit,
    onShowAddMacro: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            GlassPanel(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader("Animation Scales", "Lower values make Android 10 TV boxes feel instant")
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf(0.0f to "0.0x (Off)", 0.5f to "0.5x (Fast)", 1.0f to "1.0x (Normal)").forEach { (scale, label) ->
                            DActionChip(
                                label = label,
                                selected = settings.animationScale == scale,
                                onClick = { onSetAnimationScale(scale) }
                            )
                        }
                    }
                }
            }
        }

        item {
            GlassPanel(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader("Display & Multi-Window Tweaks")
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        DActionChip(
                            label = "Unlock Freeform Multi-Window",
                            icon = Icons.Rounded.ViewQuilt,
                            selected = true,
                            onClick = onUnlockFreeform
                        )
                        DActionChip(
                            label = if (settings.forceLandscape) "Force Landscape: ON" else "Force Landscape: OFF",
                            selected = settings.forceLandscape,
                            onClick = { onSetForceLandscape(!settings.forceLandscape) }
                        )
                    }
                }
            }
        }

        item {
            GlassPanel(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        "Sleep Timer",
                        if (sleepTimerRemainingMin != null) "Sleeping in ~$sleepTimerRemainingMin min" else "Auto-sleep TV screen after timeout"
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf(0 to "Off", 15 to "15m", 30 to "30m", 60 to "60m", 90 to "90m").forEach { (mins, label) ->
                            DActionChip(
                                label = label,
                                selected = (mins == 0 && sleepTimerRemainingMin == null),
                                onClick = { onSetSleepTimer(mins) }
                            )
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader("Saved ADB Macros")
                DActionChip(label = "Add Macro", icon = Icons.Rounded.Add, onClick = onShowAddMacro)
            }
        }

        items(settings.savedMacros, key = { it.id }) { macro ->
            GlassPanel(modifier = Modifier.fillMaxWidth(), cornerRadius = 12.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(macro.name, color = DColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Text(macro.command, color = DColors.TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    DActionChip(label = "Run", icon = Icons.Rounded.PlayArrow, selected = true, onClick = { onRunMacro(macro.command) })
                    DActionChip(label = "Delete", icon = Icons.Rounded.Delete, accentColor = DColors.Danger, onClick = { onRemoveMacro(macro.id) })
                }
            }
        }
    }
}

@Composable
private fun TerminalTab(
    logs: List<String>,
    onRunCommand: (String) -> Unit,
    onClearLogs: () -> Unit
) {
    var cmd by remember { mutableStateOf("") }
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = cmd,
                onValueChange = { cmd = it },
                placeholder = { Text("Enter shell command (e.g. getprop ro.build.version.release)") },
                leadingIcon = { Icon(Icons.Rounded.Terminal, null, tint = DColors.Accent, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                colors = darkFieldColors(),
                modifier = Modifier.weight(1f)
            )
            DActionChip(
                label = "Run",
                icon = Icons.Rounded.Send,
                selected = true,
                onClick = {
                    if (cmd.isNotBlank()) {
                        onRunCommand(cmd.trim())
                        cmd = ""
                    }
                }
            )
            DActionChip(label = "Clear", onClick = onClearLogs)
        }

        // Quick command chips for D-Pad convenience
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("id", "uptime", "free -m", "df -h /data", "pm list packages -3 | wc -l").forEach { q ->
                DActionChip(label = q, onClick = { onRunCommand(q) })
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF040609))
                .border(1.dp, DColors.BorderStrong, RoundedCornerShape(14.dp))
                .padding(12.dp)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                items(logs.reversed()) { line ->
                    Text(
                        text = line,
                        color = when {
                            line.contains("error", ignoreCase = true) -> DColors.Danger
                            line.contains("] $ ") -> DColors.Accent
                            else -> Color(0xFFCBD5E1)
                        },
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}

@Composable
private fun darkFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = DColors.Accent,
    unfocusedBorderColor = DColors.BorderStrong,
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedContainerColor = DColors.Surface,
    unfocusedContainerColor = DColors.Surface
)
