package com.dlauncher.tv.ui.components

import android.annotation.SuppressLint
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.MoveUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.dlauncher.tv.data.PipCorner
import com.dlauncher.tv.data.PipSize
import com.dlauncher.tv.data.PipState
import com.dlauncher.tv.ui.theme.DColors

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun FloatingPipOverlay(
    state: PipState,
    onUpdate: (PipState) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!state.visible) return

    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    DisposableEffect(state.visible) {
        onDispose {
            webViewRef?.apply {
                stopLoading()
                destroy()
            }
            webViewRef = null
        }
    }

    // Apply mute / unmute script to embedded videos.
    LaunchedEffect(state.muted, webViewRef) {
        val flag = if (state.muted) "true" else "false"
        webViewRef?.evaluateJavascript(
            "document.querySelectorAll('video,audio').forEach(m=>{m.muted=$flag;});",
            null
        )
    }

    val alignment = when {
        state.expandedFullscreen -> Alignment.Center
        state.corner == PipCorner.TOP_LEFT -> Alignment.TopStart
        state.corner == PipCorner.TOP_RIGHT -> Alignment.TopEnd
        state.corner == PipCorner.BOTTOM_LEFT -> Alignment.BottomStart
        else -> Alignment.BottomEnd
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(if (state.expandedFullscreen) 12.dp else 20.dp),
        contentAlignment = alignment
    ) {
        val boxModifier = if (state.expandedFullscreen) {
            Modifier.fillMaxSize()
        } else {
            Modifier
                .fillMaxWidth(state.size.widthFraction)
                .fillMaxHeight((state.size.widthFraction * 0.90f).coerceAtMost(0.60f))
        }

        Column(
            modifier = boxModifier
                .shadow(24.dp, RoundedCornerShape(14.dp), ambientColor = DColors.Accent, spotColor = DColors.Accent)
                .clip(RoundedCornerShape(14.dp))
                .background(DColors.Background)
                .border(1.5.dp, DColors.Accent.copy(alpha = 0.85f), RoundedCornerShape(14.dp))
        ) {
            // Compact PiP header controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DColors.Surface.copy(alpha = 0.96f))
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = state.title,
                    color = DColors.TextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                // Cycle size S -> M -> L
                FocusCard(
                    shape = RoundedCornerShape(6.dp),
                    containerColor = DColors.SurfaceElevated,
                    focusedScale = 1.08f,
                    onClick = {
                        val nextSize = when (state.size) {
                            PipSize.SMALL -> PipSize.MEDIUM
                            PipSize.MEDIUM -> PipSize.LARGE
                            PipSize.LARGE -> PipSize.SMALL
                        }
                        onUpdate(state.copy(size = nextSize, expandedFullscreen = false))
                    }
                ) {
                    Text(
                        text = state.size.label,
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }

                // Cycle corner
                FocusCard(
                    shape = RoundedCornerShape(6.dp),
                    containerColor = DColors.SurfaceElevated,
                    focusedScale = 1.08f,
                    onClick = {
                        val next = PipCorner.entries[(state.corner.ordinal + 1) % PipCorner.entries.size]
                        onUpdate(state.copy(corner = next, expandedFullscreen = false))
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoveUp,
                        contentDescription = "Snap next corner",
                        tint = Color.White,
                        modifier = Modifier
                            .padding(4.dp)
                            .size(14.dp)
                    )
                }

                // Mute toggle
                FocusCard(
                    shape = RoundedCornerShape(6.dp),
                    containerColor = DColors.SurfaceElevated,
                    focusedScale = 1.08f,
                    onClick = { onUpdate(state.copy(muted = !state.muted)) }
                ) {
                    Icon(
                        imageVector = if (state.muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = "Toggle mute",
                        tint = if (state.muted) DColors.Warning else Color.White,
                        modifier = Modifier
                            .padding(4.dp)
                            .size(14.dp)
                    )
                }

                // Fullscreen expand toggle
                FocusCard(
                    shape = RoundedCornerShape(6.dp),
                    containerColor = DColors.SurfaceElevated,
                    focusedScale = 1.08f,
                    onClick = { onUpdate(state.copy(expandedFullscreen = !state.expandedFullscreen)) }
                ) {
                    Icon(
                        imageVector = if (state.expandedFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                        contentDescription = "Expand PiP",
                        tint = Color.White,
                        modifier = Modifier
                            .padding(4.dp)
                            .size(14.dp)
                    )
                }

                // Close
                FocusCard(
                    shape = RoundedCornerShape(6.dp),
                    containerColor = DColors.Danger.copy(alpha = 0.25f),
                    accentColor = DColors.Danger,
                    focusedScale = 1.08f,
                    onClick = onClose
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close PiP",
                        tint = DColors.Danger,
                        modifier = Modifier
                            .padding(4.dp)
                            .size(14.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            setBackgroundColor(android.graphics.Color.BLACK)
                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                mediaPlaybackRequiresUserGesture = false
                                loadWithOverviewMode = true
                                useWideViewPort = true
                                cacheMode = WebSettings.LOAD_DEFAULT
                                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                userAgentString =
                                    "Mozilla/5.0 (Linux; Android 10; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
                            }
                            webChromeClient = WebChromeClient()
                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView?, url: String?) {
                                    val flag = if (state.muted) "true" else "false"
                                    view?.evaluateJavascript(
                                        "document.querySelectorAll('video,audio').forEach(m=>{m.muted=$flag;});",
                                        null
                                    )
                                }
                            }
                            loadUrl(normalizePipUrl(state.url))
                            webViewRef = this
                        }
                    },
                    update = { wv ->
                        val target = normalizePipUrl(state.url)
                        if (wv.url != target && target.isNotBlank()) {
                            wv.loadUrl(target)
                        }
                    }
                )
            }
        }
    }
}

private fun normalizePipUrl(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return "https://m.youtube.com"
    val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
        trimmed
    } else {
        "https://$trimmed"
    }
    // Convert standard YouTube watch URLs into clean embed players when possible.
    val watchMatch = Regex("""(?:youtube\.com/watch\?v=|youtu\.be/)([A-Za-z0-9_-]{11})""").find(withScheme)
    if (watchMatch != null) {
        val id = watchMatch.groupValues[1]
        return "https://www.youtube.com/embed/$id?autoplay=1&mute=1&playsinline=1"
    }
    return withScheme
}
