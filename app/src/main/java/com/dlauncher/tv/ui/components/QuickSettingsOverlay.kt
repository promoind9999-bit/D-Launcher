package com.dlauncher.tv.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SettingsApplications
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SportsCricket
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dlauncher.tv.adb.AdbState
import com.dlauncher.tv.data.LauncherMode
import com.dlauncher.tv.data.SystemHealth
import com.dlauncher.tv.ui.theme.DColors
import kotlinx.coroutines.delay

/**
 * Flagship frosted Quick Settings / Control Center overlay with 100% TV Remote (D-Pad) support:
 * - D-Pad Left/Right adjusts the Brightness/Dim slider
 * - Direct System Settings shortcut
 * - Quick Next Wallpaper button
 * - Initial focus automatically lands on Boost RAM
 */
@Composable
fun QuickSettingsOverlay(
    mode: LauncherMode,
    health: SystemHealth,
    adbState: AdbState,
    dimLevel: Float,
    hasActiveFreeform: Boolean,
    canAdvanceWallpaper: Boolean,
    onDismiss: () -> Unit,
    onDimChange: (Float) -> Unit,
    onBoostRam: () -> Unit,
    onCycleMode: () -> Unit,
    onNextWallpaper: () -> Unit,
    onOpenPipPicker: () -> Unit,
    onAddLiveScore: () -> Unit,
    onAddAndroidWidget: () -> Unit,
    onOpenQr: () -> Unit,
    onOpenPowerHub: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    onSleep: () -> Unit,
    onReboot: () -> Unit
) {
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(60L)
        runCatching { firstFocus.requestFocus() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            contentAlignment = Alignment.TopEnd
        ) {
            GlassPanel(
                modifier = Modifier.width(490.dp),
                cornerRadius = 26.dp,
                backgroundColor = Color(0xEB121826),
                borderColor = DColors.GlassBorderTop
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Control Center",
                                color = DColors.TextPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "RAM ${health.freeRamPercent}% free  •  ${health.localIp}",
                                color = DColors.TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        StatusBadge(
                            text = "ADB ${adbState.label}",
                            color = when (adbState) {
                                AdbState.CONNECTED -> DColors.Success
                                AdbState.CONNECTING, AdbState.UNAUTHORIZED -> DColors.Warning
                                AdbState.DISCONNECTED -> DColors.Danger
                            }
                        )
                    }

                    // D-Pad Left/Right adjustable Dim/Brightness slider
                    val brightness = (1f - dimLevel.coerceIn(0f, 0.72f))
                    DFocusableSlider(
                        label = "Brightness",
                        valueText = "${(brightness * 100).toInt()}%",
                        value = brightness,
                        valueRange = 0.28f..1f,
                        step = 0.08f,
                        leadingIcon = Icons.Rounded.Brightness6,
                        onValueChange = { onDimChange((1f - it).coerceIn(0f, 0.72f)) }
                    )

                    // Row 1
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QuickTile(
                            label = "Boost RAM",
                            icon = Icons.Rounded.Bolt,
                            active = false,
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(firstFocus),
                            onClick = { onDismiss(); onBoostRam() }
                        )
                        QuickTile(
                            label = mode.label,
                            icon = Icons.Rounded.DarkMode,
                            active = true,
                            modifier = Modifier.weight(1f),
                            onClick = onCycleMode
                        )
                        QuickTile(
                            label = if (hasActiveFreeform) "PiP Active" else "Corner PiP",
                            icon = Icons.Rounded.PictureInPictureAlt,
                            active = hasActiveFreeform,
                            modifier = Modifier.weight(1f),
                            onClick = { onDismiss(); onOpenPipPicker() }
                        )
                        QuickTile(
                            label = "Live Score",
                            icon = Icons.Rounded.SportsCricket,
                            active = false,
                            accent = DColors.LiveGreen,
                            modifier = Modifier.weight(1f),
                            onClick = { onDismiss(); onAddLiveScore() }
                        )
                    }

                    // Row 2
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QuickTile(
                            label = "Add Widget",
                            icon = Icons.Rounded.Widgets,
                            active = false,
                            modifier = Modifier.weight(1f),
                            onClick = { onDismiss(); onAddAndroidWidget() }
                        )
                        QuickTile(
                            label = "QR Remote",
                            icon = Icons.Rounded.QrCode2,
                            active = false,
                            modifier = Modifier.weight(1f),
                            onClick = { onDismiss(); onOpenQr() }
                        )
                        QuickTile(
                            label = "Power Hub",
                            icon = Icons.Rounded.Build,
                            active = false,
                            modifier = Modifier.weight(1f),
                            onClick = { onDismiss(); onOpenPowerHub() }
                        )
                        QuickTile(
                            label = "Next Photo",
                            icon = Icons.Rounded.SkipNext,
                            active = false,
                            accent = if (canAdvanceWallpaper) DColors.Accent else DColors.TextMuted,
                            modifier = Modifier.weight(1f),
                            onClick = onNextWallpaper
                        )
                    }

                    // Settings Shortcut Row (Launcher Settings + Android System Settings)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DActionChip(
                            label = "Launcher Settings",
                            icon = Icons.Rounded.Settings,
                            modifier = Modifier.weight(1f),
                            onClick = { onDismiss(); onOpenSettings() }
                        )
                        DActionChip(
                            label = "System Settings",
                            icon = Icons.Rounded.SettingsApplications,
                            selected = true,
                            modifier = Modifier.weight(1f),
                            onClick = { onDismiss(); onOpenSystemSettings() }
                        )
                    }

                    // Bottom Power Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DActionChip(
                            label = "Sleep",
                            icon = Icons.Rounded.Bedtime,
                            modifier = Modifier.weight(1f),
                            onClick = { onDismiss(); onSleep() }
                        )
                        DActionChip(
                            label = "Reboot",
                            icon = Icons.Rounded.PowerSettingsNew,
                            accentColor = DColors.Warning,
                            modifier = Modifier.weight(1f),
                            onClick = { onDismiss(); onReboot() }
                        )
                        DActionChip(
                            label = "Done",
                            selected = true,
                            modifier = Modifier.weight(1f),
                            onClick = onDismiss
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickTile(
    label: String,
    icon: ImageVector,
    active: Boolean,
    accent: Color = DColors.Accent,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    FocusCard(
        modifier = modifier.height(72.dp),
        shape = RoundedCornerShape(18.dp),
        containerColor = if (active) accent.copy(alpha = 0.28f) else DColors.SurfaceElevated.copy(alpha = 0.72f),
        borderColor = if (active) accent.copy(alpha = 0.65f) else DColors.Border,
        accentColor = accent,
        focusedScale = 1.07f,
        unfocusedAlpha = 0.94f,
        onClick = onClick
    ) { isFocused ->
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active || isFocused) Color.White else DColors.TextSecondary,
                modifier = Modifier.size(21.dp)
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = label,
                color = if (active || isFocused) Color.White else DColors.TextSecondary,
                fontSize = 10.sp,
                fontWeight = if (active || isFocused) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
