package com.dlauncher.tv.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dlauncher.tv.data.AppInfo
import com.dlauncher.tv.data.AppRepository
import com.dlauncher.tv.data.AppTier
import com.dlauncher.tv.data.LauncherSettings
import com.dlauncher.tv.ui.components.AppContextMenuModal
import com.dlauncher.tv.ui.components.ContextMenuAction
import com.dlauncher.tv.ui.components.DActionChip
import com.dlauncher.tv.ui.components.FocusCard
import com.dlauncher.tv.ui.theme.DColors
import com.dlauncher.tv.ui.theme.LocalDScale
import com.dlauncher.tv.ui.theme.overscanSafe

private enum class AppCategoryTab(val label: String) {
    ALL("All"),
    FAVORITES("Favorites"),
    TV("TV"),
    MOBILE("Mobile")
}

@Composable
fun AppsDrawerScreen(
    settings: LauncherSettings,
    apps: List<AppInfo>,
    appRepository: AppRepository,
    onBackHome: () -> Unit,
    onRefreshApps: () -> Unit,
    onLaunchApp: (AppInfo) -> Unit,
    onLaunchCornerPip: (AppInfo) -> Unit,
    onToggleDockPin: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleHidden: (String) -> Unit,
    onForceStopAndClear: (AppInfo) -> Unit,
    onOpenAppInfo: (AppInfo) -> Unit,
    onUninstallViaAdb: (AppInfo) -> Unit
) {
    val scale = LocalDScale.current
    var query by remember { mutableStateOf("") }
    var activeTab by remember { mutableStateOf(AppCategoryTab.ALL) }
    var showHidden by remember { mutableStateOf(false) }
    var menuApp by remember { mutableStateOf<AppInfo?>(null) }

    val filteredApps = remember(apps, settings.hiddenPackages, settings.favoritePackages, query, activeTab, showHidden) {
        apps.filter { app ->
            val hiddenMatch = if (showHidden) true else app.packageName !in settings.hiddenPackages
            val qMatch = query.isBlank() ||
                app.label.contains(query, ignoreCase = true) ||
                app.packageName.contains(query, ignoreCase = true)
            val tabMatch = when (activeTab) {
                AppCategoryTab.ALL -> true
                AppCategoryTab.FAVORITES -> app.packageName in settings.favoritePackages
                AppCategoryTab.TV -> app.isLeanback
                AppCategoryTab.MOBILE -> !app.isLeanback
            }
            hiddenMatch && qMatch && tabMatch
        }
    }

    val cols = scale.gridColumns

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0A0F1B), DColors.Background)
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .overscanSafe(scale)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DActionChip(label = "Home", icon = Icons.AutoMirrored.Rounded.ArrowBack, onClick = onBackHome)
                Text(
                    text = "Apps",
                    color = DColors.TextPrimary,
                    fontSize = 22.sp,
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
                    shape = RoundedCornerShape(99.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = DColors.Accent,
                        unfocusedBorderColor = DColors.BorderStrong,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedContainerColor = DColors.SurfaceGlass,
                        unfocusedContainerColor = DColors.SurfaceGlass
                    ),
                    modifier = Modifier.width(if (scale.isCompact) 140.dp else 250.dp)
                )
                DActionChip(label = "Refresh", icon = Icons.Rounded.Refresh, onClick = onRefreshApps)
            }

            Spacer(Modifier.height(12.dp))

            // Pill Category Tabs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppCategoryTab.entries.forEach { tab ->
                        DActionChip(
                            label = tab.label,
                            selected = activeTab == tab,
                            onClick = { activeTab = tab }
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${filteredApps.size} apps  •  Long-press OK for PiP & options",
                        color = DColors.TextMuted,
                        fontSize = 11.sp
                    )
                    DActionChip(
                        label = if (showHidden) "Showing Hidden" else "Show Hidden",
                        selected = showHidden,
                        onClick = { showHidden = !showHidden }
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp)
            ) {
                items(filteredApps.chunked(cols)) { rowApps ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        rowApps.forEach { app ->
                            SquircleAppTile(
                                app = app,
                                isPinned = app.packageName in settings.pinnedDockPackages,
                                isFav = app.packageName in settings.favoritePackages,
                                appRepository = appRepository,
                                iconSizeDp = if (scale.isCompact) 62 else 74,
                                modifier = Modifier.weight(1f),
                                onLaunch = { onLaunchApp(app) },
                                onOpenMenu = { menuApp = app }
                            )
                        }
                        repeat(cols - rowApps.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }

                if (filteredApps.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No apps match this filter.",
                                color = DColors.TextMuted,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }
    }

    // Bulletproof focus-locked Smart Context Menu Modal
    menuApp?.let { app ->
        val isPinned = app.packageName in settings.pinnedDockPackages
        val isFav = app.packageName in settings.favoritePackages
        val isHidden = app.packageName in settings.hiddenPackages

        val actions = buildList {
            add(
                ContextMenuAction(
                    label = "Open in Corner PiP",
                    icon = Icons.Rounded.PictureInPictureAlt,
                    primary = true,
                    onClick = { onLaunchCornerPip(app) }
                )
            )
            add(
                ContextMenuAction(
                    label = "Open Fullscreen",
                    icon = Icons.Rounded.OpenInFull,
                    onClick = { onLaunchApp(app) }
                )
            )
            add(
                ContextMenuAction(
                    label = if (isPinned) "Unpin from Dock" else "Pin to Main Dock",
                    icon = Icons.Rounded.PushPin,
                    onClick = { onToggleDockPin(app.packageName) }
                )
            )
            add(
                ContextMenuAction(
                    label = if (isFav) "Remove from Favorites" else "Add to Favorites",
                    icon = Icons.Rounded.Star,
                    onClick = { onToggleFavorite(app.packageName) }
                )
            )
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
                    label = if (isHidden) "Unhide from Drawer" else "Hide from Drawer",
                    icon = if (isHidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                    onClick = { onToggleHidden(app.packageName) }
                )
            )
            if (app.tier != AppTier.PROTECTED) {
                add(
                    ContextMenuAction(
                        label = "Uninstall via ADB (--user 0)",
                        icon = Icons.Rounded.DeleteOutline,
                        accentColor = DColors.Danger,
                        onClick = { onUninstallViaAdb(app) }
                    )
                )
            }
        }

        AppContextMenuModal(
            title = app.label,
            subtitle = app.packageName,
            badgeText = app.tier.label,
            badgeColor = when (app.tier) {
                AppTier.USER -> DColors.Success
                AppTier.SYSTEM -> DColors.Warning
                AppTier.PROTECTED -> DColors.Danger
            },
            actions = actions,
            onDismiss = { menuApp = null }
        )
    }
}

@Composable
private fun SquircleAppTile(
    app: AppInfo,
    isPinned: Boolean,
    isFav: Boolean,
    appRepository: AppRepository,
    iconSizeDp: Int,
    modifier: Modifier = Modifier,
    onLaunch: () -> Unit,
    onOpenMenu: () -> Unit
) {
    val iconBmp = remember(app.packageName) {
        appRepository.getSquareAppIcon(app.packageName, 144)
            ?: appRepository.getAppIconBitmap(app.packageName, 144)
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(contentAlignment = Alignment.Center) {
            FocusCard(
                modifier = Modifier.size(iconSizeDp.dp),
                shape = RoundedCornerShape(percent = 26),
                containerColor = DColors.SurfaceElevated,
                focusedScale = 1.12f,
                unfocusedAlpha = 0.92f,
                showGlassHighlight = true,
                onClick = onLaunch,
                onLongClick = onOpenMenu
            ) {
                if (iconBmp != null) {
                    Image(
                        bitmap = iconBmp.asImageBitmap(),
                        contentDescription = app.label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.RocketLaunch,
                        contentDescription = app.label,
                        tint = DColors.Accent,
                        modifier = Modifier.size((iconSizeDp * 0.45f).dp)
                    )
                }
            }

            // Tiny subtle status badges on top-right edge
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                if (isFav) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(Color(0xE0141926)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = "Favorite",
                            tint = DColors.Warning,
                            modifier = Modifier.size(10.dp)
                        )
                    }
                }
                if (isPinned) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(DColors.Accent)
                    )
                }
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = app.label,
            color = DColors.TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
