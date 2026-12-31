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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.ViewQuilt
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Terminal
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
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
import com.dlauncher.tv.data.PipCorner
import com.dlauncher.tv.data.PipDiagnostic
import com.dlauncher.tv.data.PipSize
import com.dlauncher.tv.ui.components.DActionChip
import com.dlauncher.tv.ui.components.DToggleRow
import com.dlauncher.tv.ui.components.GlassPanel
import com.dlauncher.tv.ui.components.GroupedSettingsCard
import com.dlauncher.tv.ui.components.StatusBadge
import com.dlauncher.tv.ui.theme.DColors
import com.dlauncher.tv.ui.theme.LocalDScale
import com.dlauncher.tv.ui.theme.overscanSafe
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class PowerTab(val label: String) {
    OVERVIEW("Overview"),
    DEBLOATER("Debloater"),
    RESTORE("Restore"),
    TWEAKS("Tweaks & PiP"),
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
    pipDiagnostic: PipDiagnostic?,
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
    onProbeFreeform: () -> Unit,
    onSetForceLandscape: (Boolean) -> Unit,
    onSetDefaultPipCorner: (PipCorner) -> Unit,
    onSetDefaultPipSize: (PipSize) -> Unit,
    onOpenFallbackWebPip: (url: String, title: String) -> Unit,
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
    val firstFocus = remember { FocusRequester() }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        delay(80L)
        runCatching { firstFocus.requestFocus() }
    }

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
                DActionChip(
                    label = "Home",
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    modifier = Modifier.focusRequester(firstFocus),
                    onClick = onBackHome
                )
                Text(
                    text = "Local ADB Power Hub",
                    color = DColors.TextPrimary,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                val adbColor = when (adbState) {
                    AdbState.CONNECTED -> DColors.LiveGreen
                    AdbState.CONNECTING, AdbState.UNAUTHORIZED -> DColors.Warning
                    AdbState.DISCONNECTED -> DColors.Danger
                }
                StatusBadge(text = "ADB: ${adbState.label}", color = adbColor)
            }

            Spacer(Modifier.height(12.dp))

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

            Spacer(Modifier.height(14.dp))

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
                    pipDiagnostic = pipDiagnostic,
                    sleepTimerRemainingMin = sleepTimerRemainingMin,
                    onSetAnimationScale = onSetAnimationScale,
                    onUnlockFreeform = onUnlockFreeform,
                    onProbeFreeform = onProbeFreeform,
                    onReboot = onReboot,
                    onSetForceLandscape = onSetForceLandscape,
                    onSetDefaultPipCorner = onSetDefaultPipCorner,
                    onSetDefaultPipSize = onSetDefaultPipSize,
                    onOpenFallbackWebPip = onOpenFallbackWebPip,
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
    }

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
                    text = "Package: ${app.packageName}\nTier: ${app.tier.label}\n\nRuns safely for user 0 only. Restore anytime from the Restore tab.",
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

    takeoverTarget?.let { launcher ->
        AlertDialog(
            onDismissRequest = { takeoverTarget = null },
            containerColor = DColors.Surface,
            title = {
                Text("Disable ${launcher.label}?", color = DColors.Warning, fontWeight = FontWeight.SemiBold)
            },
            text = {
                Text(
                    "Confirm D Launcher opens cleanly on Home press before disabling ${launcher.packageName}. You can re-enable it anytime from the Restore tab.",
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
        AdbState.CONNECTED -> DColors.LiveGreen
        AdbState.CONNECTING, AdbState.UNAUTHORIZED -> DColors.Warning
        AdbState.DISCONNECTED -> DColors.Danger
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        item {
            GroupedSettingsCard(
                title = "Local ADB Connection",
                subtitle = "Pure-Kotlin dadb client on 127.0.0.1:5555"
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(statusColor))
                    Spacer(Modifier.width(8.dp))
                    Text(adbState.label, color = DColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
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
                        shape = RoundedCornerShape(14.dp),
                        colors = darkFieldColors(),
                        modifier = Modifier.weight(1.4f)
                    )
                    OutlinedTextField(
                        value = portInput,
                        onValueChange = onPortChange,
                        label = { Text("Port") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = darkFieldColors(),
                        modifier = Modifier.weight(0.7f)
                    )
                    DActionChip(label = "Reconnect", icon = Icons.Rounded.Refresh, selected = true, onClick = onReconnect)
                }
                if (!adbLastError.isNullOrBlank()) {
                    Text(text = adbLastError, color = DColors.Warning, fontSize = 11.sp)
                }
                Text(
                    text = "Android 10 setup: Enable USB Debugging, run `adb tcpip 5555` once from PC/phone, then tap Reconnect & approve the TV prompt.",
                    color = DColors.TextMuted,
                    fontSize = 11.sp
                )
            }
        }

        item {
            GroupedSettingsCard(
                title = "One-Tap Maintenance",
                subtitle = "Free RAM, trim caches, optimize ART bytecode, and sideload APKs"
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DActionChip(label = "Boost RAM", icon = Icons.Rounded.Bolt, selected = true, onClick = onBoostRam)
                    DActionChip(label = "Trim Cache", icon = Icons.Rounded.CleaningServices, onClick = onTrimCache)
                    DActionChip(label = "Dexopt", icon = Icons.Rounded.Speed, onClick = onRunDexopt)
                    DActionChip(label = "Sideload APK", icon = Icons.Rounded.InstallMobile, onClick = onPickApk)
                }
            }
        }

        item {
            GroupedSettingsCard(
                title = "Stock Launcher Takeover",
                subtitle = "Set D Launcher as Home first, then safely disable the stock launcher"
            ) {
                DActionChip(label = "Step 1: Set D Launcher as Default Home", selected = true, onClick = onSetHomeDefault)
                if (stockLaunchers.isEmpty()) {
                    Text("No other active stock launcher packages detected.", color = DColors.TextMuted, fontSize = 12.sp)
                } else {
                    stockLaunchers.forEach { launcher ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(DColors.Background.copy(alpha = 0.55f))
                                .padding(horizontal = 12.dp, vertical = 9.dp),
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

        item {
            GroupedSettingsCard(title = "Power Menu", subtitle = "Direct hardware actions over ADB") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DActionChip(label = "Sleep", icon = Icons.Rounded.Bedtime, onClick = onSleepNow)
                    DActionChip(label = "Reboot", icon = Icons.Rounded.PowerSettingsNew, accentColor = DColors.Warning, onClick = onReboot)
                    DActionChip(label = "Recovery", icon = Icons.Rounded.PowerSettingsNew, accentColor = DColors.Danger, onClick = onRebootRecovery)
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
                shape = RoundedCornerShape(99.dp),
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
                GlassPanel(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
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
                                Text(app.label, color = DColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                StatusBadge(text = app.tier.label, color = tierColor)
                            }
                            Text(app.packageName, color = DColors.TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (app.tier == AppTier.PROTECTED) {
                            Text("Locked", color = DColors.TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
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
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Rounded.Restore, null, tint = DColors.TextMuted, modifier = Modifier.size(34.dp))
                Spacer(Modifier.height(8.dp))
                Text("No debloat history yet", color = DColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Text("Any app uninstalled or disabled for user 0 appears here for one-tap restore.", color = DColors.TextSecondary, fontSize = 12.sp)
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
            GlassPanel(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(rec.appLabel, color = DColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Text("${rec.packageName}  •  ${rec.action}  •  ${fmt.format(Date(rec.timestampMs))}", color = DColors.TextMuted, fontSize = 11.sp)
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
    pipDiagnostic: PipDiagnostic?,
    sleepTimerRemainingMin: Int?,
    onSetAnimationScale: (Float) -> Unit,
    onUnlockFreeform: () -> Unit,
    onProbeFreeform: () -> Unit,
    onReboot: () -> Unit,
    onSetForceLandscape: (Boolean) -> Unit,
    onSetDefaultPipCorner: (PipCorner) -> Unit,
    onSetDefaultPipSize: (PipSize) -> Unit,
    onOpenFallbackWebPip: (url: String, title: String) -> Unit,
    onSetSleepTimer: (Int) -> Unit,
    onRunMacro: (String) -> Unit,
    onRemoveMacro: (String) -> Unit,
    onShowAddMacro: () -> Unit
) {
    var fallbackStreamUrl by remember { mutableStateOf("https://m.youtube.com") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        item {
            GroupedSettingsCard(
                title = "Real App Corner PiP (ADB Freeform)",
                subtitle = "Opens real installed apps in a corner window with 16:9 ratio & am task resize"
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DActionChip(
                        label = "Unlock Freeform Flags",
                        icon = Icons.AutoMirrored.Rounded.ViewQuilt,
                        selected = true,
                        onClick = onUnlockFreeform
                    )
                    DActionChip(
                        label = "Check Status",
                        icon = Icons.Rounded.Refresh,
                        onClick = onProbeFreeform
                    )
                    if (pipDiagnostic?.forcedFullscreen == true) {
                        DActionChip(
                            label = "Reboot Now",
                            icon = Icons.Rounded.PowerSettingsNew,
                            accentColor = DColors.Warning,
                            onClick = onReboot
                        )
                    }
                }
                Text("Default Corner", color = DColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PipCorner.entries.forEach { corner ->
                        DActionChip(
                            label = corner.label,
                            selected = settings.defaultPipCorner == corner,
                            onClick = { onSetDefaultPipCorner(corner) }
                        )
                    }
                }
                Text("Default Window Size (16:9)", color = DColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PipSize.entries.forEach { size ->
                        val pct = (size.widthFraction * 100).toInt()
                        DActionChip(
                            label = "${size.label} (~${pct}%)",
                            selected = settings.defaultPipSize == size,
                            onClick = { onSetDefaultPipSize(size) }
                        )
                    }
                }

                // Compact live diagnostic readout
                pipDiagnostic?.let { d ->
                    Spacer(Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF040609))
                            .border(
                                1.dp,
                                if (d.forcedFullscreen) DColors.Warning.copy(alpha = 0.6f) else DColors.BorderStrong,
                                RoundedCornerShape(12.dp)
                            )
                            .padding(10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StatusBadge(
                                    text = "freeform=${d.freeformFlag}",
                                    color = if (d.freeformFlag == "1") DColors.LiveGreen else DColors.Warning
                                )
                                StatusBadge(
                                    text = "taskId=${d.taskId ?: "?"}",
                                    color = DColors.Accent
                                )
                                StatusBadge(
                                    text = "mode=${d.actualWindowingMode ?: "?"}",
                                    color = when (d.actualWindowingMode) {
                                        5 -> DColors.LiveGreen
                                        1 -> DColors.Warning
                                        else -> DColors.TextSecondary
                                    }
                                )
                            }
                            if (d.requestedBounds.isNotBlank()) {
                                Text(
                                    text = "Bounds: ${d.requestedBounds}",
                                    color = DColors.TextSecondary,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            if (d.rawOutput.isNotBlank()) {
                                Text(
                                    text = d.rawOutput,
                                    color = Color(0xFFCBD5E1),
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 8,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            GroupedSettingsCard(
                title = "System Speed & Display",
                subtitle = "Lower animation scales make Android 10 TV boxes feel instant"
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0.0f to "0.0x (Off)", 0.5f to "0.5x (Fast)", 1.0f to "1.0x (Normal)").forEach { (sc, label) ->
                        DActionChip(
                            label = label,
                            selected = settings.animationScale == sc,
                            onClick = { onSetAnimationScale(sc) }
                        )
                    }
                }
                DToggleRow(
                    title = "Force Landscape Orientation",
                    subtitle = "Prevents phone APKs from rotating the TV screen sideways",
                    checked = settings.forceLandscape,
                    onCheckedChange = onSetForceLandscape
                )
            }
        }

        item {
            GroupedSettingsCard(
                title = "Sleep Timer",
                subtitle = if (sleepTimerRemainingMin != null) "Sleeping in ~$sleepTimerRemainingMin min" else "Auto-sleep TV screen after timeout"
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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

        // Hidden secondary fallback: WebView stream corner player
        item {
            GroupedSettingsCard(
                title = "Optional WebView Stream Fallback",
                subtitle = "Secondary fallback only — prefer real installed apps via long-press -> Open in Corner PiP"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = fallbackStreamUrl,
                        onValueChange = { fallbackStreamUrl = it },
                        label = { Text("Stream URL") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = darkFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    DActionChip(
                        label = "Open Fallback",
                        icon = Icons.Rounded.PictureInPictureAlt,
                        onClick = { onOpenFallbackWebPip(fallbackStreamUrl.trim(), "Web Stream") }
                    )
                }
            }
        }

        item {
            GroupedSettingsCard(title = "Saved ADB Macros") {
                DActionChip(label = "Add Macro", icon = Icons.Rounded.Add, onClick = onShowAddMacro)
                settings.savedMacros.forEach { macro ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(DColors.Background.copy(alpha = 0.55f))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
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
                placeholder = { Text("Enter shell command (e.g. wm size)") },
                leadingIcon = { Icon(Icons.Rounded.Terminal, null, tint = DColors.Accent, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = darkFieldColors(),
                modifier = Modifier.weight(1f)
            )
            DActionChip(
                label = "Run",
                icon = Icons.AutoMirrored.Rounded.Send,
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

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("wm size", "id", "uptime", "free -m", "df -h /data").forEach { q ->
                DActionChip(label = q, onClick = { onRunCommand(q) })
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF040609))
                .border(1.dp, DColors.BorderStrong, RoundedCornerShape(16.dp))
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
    focusedContainerColor = DColors.SurfaceGlass,
    unfocusedContainerColor = DColors.SurfaceGlass
)
