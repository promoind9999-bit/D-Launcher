package com.dlauncher.tv.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dlauncher.tv.data.WebWallpaperRepository
import com.dlauncher.tv.ui.theme.DColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 100% TV Remote (D-Pad) navigable Wallpaper Gallery & crisp Fullscreen Preview:
 * - Grid tiles support Up/Down/Left/Right navigation with glowing #2E7DFF focus borders
 * - OK/Center opens crisp ARGB_8888 fullscreen preview
 * - Inside preview: Left/Right = Prev/Next image, OK = Apply Wallpaper, Back = return to exact same tile
 */
@Composable
fun WallpaperGalleryDialog(
    sources: List<String>,
    activeSource: String?,
    webWallpaperRepository: WebWallpaperRepository,
    onApplyWallpaper: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var previewIndex by remember { mutableStateOf<Int?>(null) }
    var lastFocusedIndex by remember { mutableIntStateOf(0) }
    val closeFocus = remember { FocusRequester() }
    val tileRequesters = remember(sources.size) { List(sources.size) { FocusRequester() } }

    // Initial focus on active wallpaper tile (or first tile / close button)
    LaunchedEffect(sources.size, previewIndex) {
        if (previewIndex == null) {
            delay(70L)
            val idx = when {
                sources.isEmpty() -> -1
                lastFocusedIndex in sources.indices -> lastFocusedIndex
                else -> sources.indexOf(activeSource).takeIf { it >= 0 } ?: 0
            }
            if (idx >= 0) {
                runCatching { tileRequesters[idx].requestFocus() }
            } else {
                runCatching { closeFocus.requestFocus() }
            }
        }
    }

    val currentPreview = previewIndex
    if (currentPreview != null && currentPreview in sources.indices) {
        WallpaperPreviewModal(
            sources = sources,
            index = currentPreview,
            webWallpaperRepository = webWallpaperRepository,
            isActive = sources[currentPreview] == activeSource,
            onPrev = {
                val next = (currentPreview - 1 + sources.size) % sources.size
                previewIndex = next
                lastFocusedIndex = next
            },
            onNext = {
                val next = (currentPreview + 1) % sources.size
                previewIndex = next
                lastFocusedIndex = next
            },
            onApply = {
                val src = sources[currentPreview]
                lastFocusedIndex = currentPreview
                onApplyWallpaper(src)
                previewIndex = null
                onDismiss()
            },
            onBackToGrid = {
                lastFocusedIndex = currentPreview
                previewIndex = null
            }
        )
        return
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        GlassPanel(
            modifier = Modifier
                .width(720.dp)
                .heightIn(max = 560.dp),
            cornerRadius = 24.dp,
            backgroundColor = Color(0xF5141926),
            borderColor = DColors.Accent.copy(alpha = 0.45f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Collections,
                            contentDescription = null,
                            tint = DColors.Accent,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Wallpaper Gallery (${sources.size})",
                                color = DColors.TextPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "D-Pad arrows to browse • OK to preview • Back to close",
                                color = DColors.TextMuted,
                                fontSize = 11.sp
                            )
                        }
                    }
                    DActionChip(
                        label = "Close",
                        icon = Icons.Rounded.Close,
                        modifier = Modifier.focusRequester(closeFocus),
                        onClick = onDismiss
                    )
                }

                if (sources.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No wallpapers yet. Pick local images or fetch a Web Folder URL in Settings.",
                            color = DColors.TextSecondary,
                            fontSize = 13.sp
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(vertical = 4.dp, horizontal = 2.dp)
                    ) {
                        itemsIndexed(sources, key = { i, s -> "${i}_$s" }) { idx, source ->
                            WallpaperThumbTile(
                                source = source,
                                isActive = source == activeSource,
                                webWallpaperRepository = webWallpaperRepository,
                                modifier = Modifier.focusRequester(tileRequesters[idx]),
                                onClick = {
                                    lastFocusedIndex = idx
                                    previewIndex = idx
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WallpaperThumbTile(
    source: String,
    isActive: Boolean,
    webWallpaperRepository: WebWallpaperRepository,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var thumb by remember(source) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(source) {
        thumb = webWallpaperRepository.loadThumbnail(source)
    }

    val label = remember(source) {
        if (webWallpaperRepository.isRemoteUrl(source)) {
            source.substringBefore('?').substringAfterLast('/').ifBlank { "Web Image" }
        } else {
            File(source).name
        }
    }

    FocusCard(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f),
        shape = RoundedCornerShape(14.dp),
        containerColor = DColors.SurfaceElevated,
        focusedScale = 1.06f,
        unfocusedAlpha = 0.94f,
        borderColor = if (isActive) DColors.LiveGreen else DColors.Border,
        onClick = onClick
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            val bmp = thumb
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Image,
                        contentDescription = null,
                        tint = DColors.TextMuted,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            // Localized bottom caption bar only
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color(0x9907090D))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = label,
                    color = Color.White,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isActive) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(DColors.LiveGreen)
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "Active",
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun WallpaperPreviewModal(
    sources: List<String>,
    index: Int,
    webWallpaperRepository: WebWallpaperRepository,
    isActive: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onApply: () -> Unit,
    onBackToGrid: () -> Unit
) {
    val config = LocalConfiguration.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val screenW = with(density) { config.screenWidthDp.dp.roundToPx() }.coerceAtLeast(1280)
    val screenH = with(density) { config.screenHeightDp.dp.roundToPx() }.coerceAtLeast(720)
    val source = sources[index]

    var fullBmp by remember(source) { mutableStateOf<Bitmap?>(null) }
    val applyFocus = remember { FocusRequester() }

    LaunchedEffect(source) {
        fullBmp = withContext(Dispatchers.IO) {
            webWallpaperRepository.loadCrispWallpaper(source, screenW, screenH, blur = false)
        }
    }

    LaunchedEffect(Unit) {
        delay(60L)
        runCatching { applyFocus.requestFocus() }
    }

    Dialog(
        onDismissRequest = onBackToGrid,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .onPreviewKeyEvent { ev ->
                    if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (ev.key) {
                        Key.DirectionLeft -> {
                            onPrev()
                            true
                        }
                        Key.DirectionRight -> {
                            onNext()
                            true
                        }
                        Key.Back -> {
                            onBackToGrid()
                            true
                        }
                        else -> false
                    }
                }
        ) {
            val bmp = fullBmp
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Wallpaper preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Loading full-quality preview...", color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp)
                }
            }

            // Bottom floating preview controls
            GlassPanel(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp),
                cornerRadius = 99.dp,
                backgroundColor = Color(0xD9101622),
                borderColor = DColors.GlassBorderTop
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DActionChip(
                        label = "Prev",
                        icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        onClick = onPrev
                    )
                    Text(
                        text = "${index + 1} / ${sources.size}",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    DActionChip(
                        label = "Next",
                        icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        onClick = onNext
                    )
                    DActionChip(
                        label = if (isActive) "Applied" else "Apply Wallpaper",
                        icon = Icons.Rounded.CheckCircle,
                        selected = true,
                        accentColor = if (isActive) DColors.LiveGreen else DColors.Accent,
                        modifier = Modifier.focusRequester(applyFocus),
                        onClick = onApply
                    )
                    DActionChip(
                        label = "Back",
                        icon = Icons.Rounded.Close,
                        onClick = onBackToGrid
                    )
                }
            }
        }
    }
}
