package com.dlauncher.tv.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.dlauncher.tv.data.AppRepository
import com.dlauncher.tv.ui.theme.DColors

/**
 * Zero-jank async app icon leaf composable backed by AppRepository's 128x128 ImageBitmap LRU cache.
 * Never decodes drawables or calls PackageManager on the main thread during composition or scrolling.
 */
@Composable
fun AppIconImage(
    packageName: String,
    contentDescription: String,
    appRepository: AppRepository,
    modifier: Modifier = Modifier,
    square: Boolean = true,
    contentScale: ContentScale = ContentScale.Crop
) {
    var bitmap by remember(packageName, square) {
        mutableStateOf<ImageBitmap?>(appRepository.getCachedIcon(packageName, square = square))
    }

    LaunchedEffect(packageName, square) {
        if (bitmap == null) {
            bitmap = appRepository.loadIconAsync(packageName, square = square, sizePx = 128)
        }
    }

    val current = bitmap
    if (current != null) {
        Image(
            bitmap = current,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
    } else {
        Icon(
            imageVector = Icons.Rounded.RocketLaunch,
            contentDescription = contentDescription,
            tint = DColors.Accent,
            modifier = modifier.size(28.dp)
        )
    }
}
