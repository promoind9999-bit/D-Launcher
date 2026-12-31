package com.dlauncher.tv.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.dlauncher.tv.ui.theme.DColors
import com.dlauncher.tv.util.QrCodeGenerator
import kotlinx.coroutines.delay

@Composable
fun QrCompanionDialog(
    localIp: String,
    port: Int,
    serverEnabled: Boolean,
    onToggleServer: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val url = if (localIp == "Offline") "No Wi-Fi / LAN" else "http://$localIp:$port"
    val qrBitmap = remember(url, serverEnabled) {
        if (localIp != "Offline" && serverEnabled) QrCodeGenerator.generate(url, 380) else null
    }
    val initialFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(60L)
        runCatching { initialFocus.requestFocus() }
    }

    Dialog(onDismissRequest = onDismiss) {
        GlassPanel(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 20.dp,
            backgroundColor = DColors.Surface,
            borderColor = DColors.Accent.copy(alpha = 0.55f)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.PhoneAndroid,
                            contentDescription = null,
                            tint = DColors.Accent,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Phone QR Companion",
                            color = DColors.TextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    FocusCard(
                        shape = RoundedCornerShape(10.dp),
                        containerColor = DColors.SurfaceElevated,
                        onClick = onDismiss
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = Color.White,
                            modifier = Modifier
                                .padding(6.dp)
                                .size(18.dp)
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                if (qrBitmap != null) {
                    Box(
                        modifier = Modifier
                            .size(196.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White)
                            .padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "QR code to open phone remote",
                            modifier = Modifier.size(180.dp)
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(180.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(DColors.Background)
                            .border(1.dp, DColors.Border, RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (!serverEnabled) "Server Paused" else "Connect TV to Wi-Fi\nor Ethernet",
                            color = DColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text(
                    text = url,
                    color = DColors.Accent,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Scan with your phone camera on the same Wi-Fi — no app install needed. Send D-Pad keys, type text, push URLs to Widgets/PiP, upload APKs or wallpapers, update Family Notice, and grab live TV screenshots.",
                    color = DColors.TextSecondary,
                    fontSize = 11.sp
                )
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DActionChip(
                        label = if (serverEnabled) "Stop Server" else "Start Server",
                        selected = serverEnabled,
                        modifier = Modifier.focusRequester(initialFocus),
                        onClick = { onToggleServer(!serverEnabled) }
                    )
                    DActionChip(
                        label = "Done",
                        onClick = onDismiss
                    )
                }
            }
        }
    }
}
