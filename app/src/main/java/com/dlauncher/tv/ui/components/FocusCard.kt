package com.dlauncher.tv.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.dlauncher.tv.ui.theme.DColors

/**
 * Signature D Launcher focus card supporting TV Remote D-Pad, long-press OK context menus,
 * mouse hover/click, and touch input with crisp 1.10x spring scale and Electric Blue focus ring.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FocusCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(14.dp),
    containerColor: Color = DColors.Surface,
    focusedScale: Float = 1.10f,
    unfocusedAlpha: Float = 0.78f,
    borderColor: Color = DColors.Border,
    accentColor: Color = DColors.Accent,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    content: @Composable BoxScope.(isFocused: Boolean) -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isFocused) focusedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "focusScale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (isFocused) 1f else unfocusedAlpha,
        label = "focusAlpha"
    )
    val strokeColor by animateColorAsState(
        targetValue = if (isFocused) accentColor else borderColor,
        label = "focusBorder"
    )

    var keyDownTime by remember { mutableLongStateOf(0L) }
    var longPressFired by remember { mutableLongStateOf(0L) }

    Box(
        modifier = modifier
            .zIndex(if (isFocused) 2f else 0f)
            .scale(scale)
            .alpha(alpha)
            .shadow(
                elevation = if (isFocused) 18.dp else 0.dp,
                shape = shape,
                ambientColor = accentColor,
                spotColor = accentColor
            )
            .clip(shape)
            .background(containerColor, shape)
            .border(
                BorderStroke(if (isFocused) 2.dp else 1.dp, strokeColor),
                shape
            )
            .onPreviewKeyEvent { event ->
                val isSelect = event.key == Key.DirectionCenter ||
                    event.key == Key.Enter ||
                    event.key == Key.NumPadEnter
                if (isSelect && onLongClick != null) {
                    when (event.type) {
                        KeyEventType.KeyDown -> {
                            val now = System.currentTimeMillis()
                            if (keyDownTime == 0L) {
                                keyDownTime = now
                                longPressFired = 0L
                            } else if (longPressFired == 0L && now - keyDownTime >= 550L) {
                                longPressFired = now
                                onLongClick()
                                return@onPreviewKeyEvent true
                            }
                            false
                        }
                        KeyEventType.KeyUp -> {
                            val fired = longPressFired != 0L
                            keyDownTime = 0L
                            longPressFired = 0L
                            if (fired) return@onPreviewKeyEvent true
                            false
                        }
                        else -> false
                    }
                } else {
                    false
                }
            }
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick
            )
            .focusable(interactionSource = interactionSource),
        contentAlignment = Alignment.Center
    ) {
        content(isFocused)
    }
}

@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    backgroundColor: Color = DColors.SurfaceGlass,
    borderColor: Color = DColors.Border,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Surface(
        modifier = modifier,
        shape = shape,
        color = backgroundColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Box(content = content)
    }
}

@Composable
fun DActionChip(
    label: String,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    accentColor: Color = DColors.Accent,
    onClick: () -> Unit
) {
    FocusCard(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        containerColor = if (selected) accentColor.copy(alpha = 0.24f) else DColors.SurfaceElevated,
        borderColor = if (selected) accentColor.copy(alpha = 0.7f) else DColors.Border,
        focusedScale = 1.06f,
        unfocusedAlpha = if (selected) 1f else 0.88f,
        accentColor = accentColor,
        onClick = onClick
    ) { isFocused ->
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (isFocused || selected) Color.White else DColors.TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(7.dp))
            }
            Text(
                text = label,
                color = if (isFocused || selected) Color.White else DColors.TextSecondary,
                fontSize = 12.sp,
                fontWeight = if (isFocused || selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun StatusBadge(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(99.dp))
            .background(color.copy(alpha = 0.16f))
            .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(99.dp))
            .padding(horizontal = 9.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = title,
            color = DColors.TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.3.sp
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                color = DColors.TextSecondary,
                fontSize = 11.sp
            )
        }
    }
}
