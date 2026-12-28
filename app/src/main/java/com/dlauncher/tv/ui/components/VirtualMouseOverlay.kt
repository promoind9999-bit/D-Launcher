package com.dlauncher.tv.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.dlauncher.tv.ui.theme.DColors
import kotlin.math.roundToInt

@Composable
fun VirtualMouseOverlay(
    enabled: Boolean,
    xPx: Float,
    yPx: Float,
    modifier: Modifier = Modifier
) {
    if (!enabled) return
    val density = LocalDensity.current
    val cursorSize = 26.dp
    val offsetX = xPx.roundToInt()
    val offsetY = yPx.roundToInt()

    Box(
        modifier = modifier
            .fillMaxSize()
            .zIndex(99f)
    ) {
        // Subtle hint badge in top-center
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 12.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(DColors.Surface.copy(alpha = 0.92f))
                .border(1.dp, DColors.Accent, RoundedCornerShape(99.dp))
                .padding(horizontal = 14.dp, vertical = 5.dp)
        ) {
            Text(
                text = "Virtual Mouse Active  •  D-Pad Move  •  OK Click  •  Long-press Menu / Back Exit",
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }

        // Crisp electric-blue outlined pointer
        Canvas(
            modifier = Modifier
                .offset { IntOffset(offsetX, offsetY) }
                .size(with(density) { cursorSize })
        ) {
            val w = size.width
            val h = size.height
            val pointer = Path().apply {
                moveTo(0f, 0f)
                lineTo(w * 0.72f, h * 0.56f)
                lineTo(w * 0.42f, h * 0.60f)
                lineTo(w * 0.58f, h * 0.95f)
                lineTo(w * 0.40f, h * 1.0f)
                lineTo(w * 0.24f, h * 0.66f)
                lineTo(0f, h * 0.84f)
                close()
            }
            drawPath(pointer, color = Color.White)
            drawPath(pointer, color = DColors.Accent, style = Stroke(width = 3.5f))
        }
    }
}
