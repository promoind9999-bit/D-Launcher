package com.dlauncher.tv.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dlauncher.tv.data.AppInfo
import com.dlauncher.tv.data.AppRepository
import com.dlauncher.tv.data.AppTier
import com.dlauncher.tv.data.LauncherSettings
import com.dlauncher.tv.ui.components.DActionChip
import com.dlauncher.tv.ui.components.FocusCard
import com.dlauncher.tv.ui.components.SectionHeader
import com.dlauncher.tv.ui.components.StatusBadge
import com.dlauncher.tv.ui.theme.DColors
import com.dlauncher.tv.ui.theme.LocalDScale
import com.dlauncher.tv.ui.theme.overscanSafe

@Composable
fun AppsDrawerScreen(
    settings: LauncherSettings,
    apps: List<AppInfo>,
    appRepository: AppRepository,
    onBackHome: () -> Unit,
    onRefreshApps: () -> Unit,
    onLaunchApp: (AppInfo) -> Unit,
    onLaunchFreeform: (AppInfo) -> Unit,
    onToggleDockPin: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleHidden: (String) -> Unit,
    onForceStopAndClear: (AppInfo) -> Unit,
    onOpenAppInfo: (AppInfo) -> Unit,
    onUninstallViaAdb: (AppInfo) -> Unit
) {
    val scale = LocalDScale.current
    var query by remember { mutableStateOf("") }
    var showHidden by remember { mutableStateOf(false) }
    var menuApp by remember { mutableStateOf<AppInfo?>(null) }

    val visibleApps = remember(apps, settings.hiddenPackages, query, showHidden) {
        apps.filter { app ->
            val hiddenMatch = if (showHidden) true else app.packageName !in settings.hiddenPackages
            val qMatch = query.isBlank() ||
                app.label.contains(query, ignoreCase = true) ||
                app.packageName.contains(query, ignoreCase = true)
            hiddenMatch && qMatch
        }
    }

    val favoriteApps = remember(visibleApps, settings.favoritePackages) {
        visibleApps.filter { it.packageName in settings.favoritePackages }
    }

    val recentApps = remember(visibleApps, settings.appLastUsedMs, settings.appLaunchCounts) {
        visibleApps
            .filter { (settings.appLastUsedMs[it.packageName] ?: 0L) > 0L || (settings.appLaunchCounts[it.packageName] ?: 0) > 0 }
            .sortedWith(
                compareByDescending<AppInfo> { settings.appLastUsedMs[it.packageName] ?: 0L }
                    .thenByDescending { settings.appLaunchCounts[it.packageName] ?: 0 }
            )
            .take(scale.gridColumns)
    }

    val cols = scale.gridColumns

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DColors.Background)
            .overscanSafe(scale)
    ) {
        // Header bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DActionChip(label = "Home", icon = Icons.Rounded.ArrowBack, onClick = onBackHome)
            Text(
                text = "Apps (${visibleApps.size})",
                color = DColors.TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search apps...", fontSize = 12.sp) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = DColors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = DColors.Accent,
                    unfocusedBorderColor = DColors.BorderStrong,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedContainerColor = DColors.Surface,
                    unfocusedContainerColor = DColors.Surface
                ),
                modifier = Modifier.width(if (scale.isCompact) 140.dp else 240.dp)
            )
            DActionChip(
                label = if (showHidden) "All" else "Hidden",
                selected = showHidden,
                onClick = { showHidden = !showHidden }
            )
            DActionChip(label = "Refresh", icon = Icons.Rounded.Refresh, onClick = onRefreshApps)
        }

        Spacer(Modifier.height(10.dp))
        Text(
            text = "Tip: Long-press OK (or right-click) any app for Dock Pin, Freeform Corner, Force Stop, Hide, or ADB Uninstall.",
            color = DColors.TextMuted,
            fontSize = 11.sp
        )
        Spacer(Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            if (favoriteApps.isNotEmpty() && query.isBlank()) {
                item { SectionHeader(title = "Favorites", subtitle = "${favoriteApps.size} starred apps") }
                items(favoriteApps.chunked(cols)) { rowApps ->
                    AppGridRow(
                        rowApps = rowApps,
                        cols = cols,
                        settings = settings,
                        appRepository = appRepository,
                        onLaunch = onLaunchApp,
                        onMenu = { menuApp = it }
                    )
                }
            }

            if (recentApps.isNotEmpty() && query.isBlank()) {
                item { SectionHeader(title = "Recent & Most Used") }
                items(recentApps.chunked(cols)) { rowApps ->
                    AppGridRow(
                        rowApps = rowApps,
                        cols = cols,
                        settings = settings,
                        appRepository = appRepository,
                        onLaunch = onLaunchApp,
                        onMenu = { menuApp = it }
                    )
                }
            }

            item {
                SectionHeader(
                    title = "All Installed Apps",
                    subtitle = "Includes Android TV Leanback + hidden mobile APKs"
                )
            }
            items(visibleApps.chunked(cols)) { rowApps ->
                AppGridRow(
                    rowApps = rowApps,
                    cols = cols,
                    settings = settings,
                    appRepository = appRepository,
                    onLaunch = onLaunchApp,
                    onMenu = { menuApp = it }
                )
            }
        }
    }

    // Smart Context Menu Dialog
    menuApp?.let { app ->
        val isPinned = app.packageName in settings.pinnedDockPackages
        val isFav = app.packageName in settings.favoritePackages
        val isHidden = app.packageName in settings.hiddenPackages

        AlertDialog(
            onDismissRequest = { menuApp = null },
            containerColor = DColors.Surface,
            title = {
                Column {
                    Text(app.label, color = DColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Text(app.packageName, color = DColors.TextMuted, fontSize = 11.sp)
                        StatusBadge(
                            text = app.tier.label,
                            color = when (app.tier) {
                                AppTier.USER -> DColors.Success
                                AppTier.SYSTEM -> DColors.Warning
                                AppTier.PROTECTED -> DColors.Danger
                            }
                        )
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    DActionChip(
                        label = "Open App",
                        selected = true,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { menuApp = null; onLaunchApp(app) }
                    )
                    DActionChip(
                        label = if (isPinned) "Unpin from Main Dock" else "Pin to Main Dock",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { menuApp = null; onToggleDockPin(app.packageName) }
                    )
                    DActionChip(
                        label = if (isFav) "Remove from Favorites" else "Add to Favorites",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { menuApp = null; onToggleFavorite(app.packageName) }
                    )
                    DActionChip(
                        label = "Launch in Corner Freeform",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { menuApp = null; onLaunchFreeform(app) }
                    )
                    if (app.tier != AppTier.PROTECTED) {
                        DActionChip(
                            label = "Force Stop & Clear Cache (ADB)",
                            accentColor = DColors.Warning,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { menuApp = null; onForceStopAndClear(app) }
                        )
                    }
                    DActionChip(
                        label = "App Info",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { menuApp = null; onOpenAppInfo(app) }
                    )
                    DActionChip(
                        label = if (isHidden) "Unhide from Drawer" else "Hide from Drawer",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { menuApp = null; onToggleHidden(app.packageName) }
                    )
                    if (app.tier != AppTier.PROTECTED) {
                        DActionChip(
                            label = "Uninstall via ADB (--user 0)",
                            accentColor = DColors.Danger,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { menuApp = null; onUninstallViaAdb(app) }
                        )
                    }
                }
            },
            confirmButton = {
                DActionChip(label = "Cancel", onClick = { menuApp = null })
            }
        )
    }
}

@Composable
private fun AppGridRow(
    rowApps: List<AppInfo>,
    cols: Int,
    settings: LauncherSettings,
    appRepository: AppRepository,
    onLaunch: (AppInfo) -> Unit,
    onMenu: (AppInfo) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        rowApps.forEach { app ->
            val iconBmp = remember(app.packageName) {
                appRepository.getAppIconBitmap(app.packageName, 144)
            }
            val isPinned = app.packageName in settings.pinnedDockPackages
            val isFav = app.packageName in settings.favoritePackages

            FocusCard(
                modifier = Modifier
                    .weight(1f)
                    .aspectRatio(1.42f),
                shape = RoundedCornerShape(14.dp),
                containerColor = DColors.Surface,
                onClick = { onLaunch(app) },
                onLongClick = { onMenu(app) }
            ) { isFocused ->
                Box(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(10.dp),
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
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = app.label,
                            color = if (isFocused) Color.White else DColors.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (isFocused) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Corner indicators (Mobile APK / Star / Pinned)
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        if (!app.isLeanback) {
                            Icon(
                                imageVector = Icons.Rounded.PhoneAndroid,
                                contentDescription = "Mobile APK",
                                tint = DColors.TextMuted,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        if (isFav) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = "Favorite",
                                tint = DColors.Warning,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        if (isPinned) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(DColors.Accent)
                            )
                        }
                    }
                }
            }
        }
        repeat(cols - rowApps.size) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}
