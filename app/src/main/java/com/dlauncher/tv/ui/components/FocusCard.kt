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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.dlauncher.tv.ui.theme.DColors
import com.dlauncher.tv.ui.theme.frostedGlass
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Signature flagship D Launcher focus card with completely leak-free D-Pad long-press handling.
 *
 * Select keys (DPAD_CENTER, ENTER, NUMPAD_ENTER) are handled exclusively in onPreviewKeyEvent:
 * - On fresh ACTION_DOWN, a 550ms coroutine timer starts (or event.isLongPress triggers immediately).
 * - When long-press fires, longPressFired = true and ALL subsequent repeats + ACTION_UP are consumed
 *   so onClick NEVER fires after opening a context menu.
 * - Touch/mouse uses combinedClickable with a timestamp guard against double triggers.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FocusCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    containerColor: Color = DColors.SurfaceGlass,
    focusedScale: Float = 1.10f,
    unfocusedAlpha: Float = 0.88f,
    borderColor: Color = DColors.Border,
    accentColor: Color = DColors.Accent,
    showGlassHighlight: Boolean = true,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    content: @Composable BoxScope.(isFocused: Boolean) -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val scope = rememberCoroutineScope()

    val scale by animateFloatAsState(
        targetValue = if (isFocused) focusedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "focusScale"
    )
    val focusAlpha by animateFloatAsState(
        targetValue = if (isFocused) 1f else unfocusedAlpha,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "focusAlpha"
    )
    val strokeColor by animateColorAsState(
        targetValue = if (isFocused) accentColor else borderColor,
        label = "focusBorder"
    )

    var selectKeyDown by remember { mutableStateOf(false) }
    var longPressFired by remember { mutableStateOf(false) }
    var longPressJob by remember { mutableStateOf<Job?>(null) }
    var lastTouchLongPressMs by remember { mutableLongStateOf(0L) }

    DisposableEffect(Unit) {
        onDispose {
            longPressJob?.cancel()
            longPressJob = null
        }
    }

    val borderBrush = if (isFocused) {
        Brush.verticalGradient(listOf(accentColor, accentColor.copy(alpha = 0.80f)))
    } else if (showGlassHighlight) {
        Brush.verticalGradient(listOf(DColors.GlassBorderTop, DColors.GlassBorderBottom))
    } else {
        Brush.verticalGradient(listOf(strokeColor, strokeColor))
    }

    Box(
        modifier = modifier
            .zIndex(if (isFocused) 3f else 0f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = focusAlpha
            }
            .clip(shape)
            .background(containerColor, shape)
            .border(
                width = if (isFocused) 2.dp else 1.dp,
                brush = borderBrush,
                shape = shape
            )
            .onPreviewKeyEvent { event ->
                val isSelect = event.key == Key.DirectionCenter ||
                    event.key == Key.Enter ||
                    event.key == Key.NumPadEnter
                if (!isSelect) return@onPreviewKeyEvent false

                when (event.type) {
                    KeyEventType.KeyDown -> {
                        val native = event.nativeKeyEvent
                        if (native.repeatCount == 0) {
                            selectKeyDown = true
                            longPressFired = false
                            longPressJob?.cancel()
                            if (onLongClick != null) {
                                if (native.isLongPress) {
                                    longPressFired = true
                                    onLongClick()
                                } else {
                                    longPressJob = scope.launch {
                                        delay(550L)
                                        if (selectKeyDown && !longPressFired) {
                                            longPressFired = true
                                            onLongClick()
                                        }
                                    }
                                }
                            }
                        } else if (onLongClick != null && native.isLongPress && !longPressFired) {
                            longPressJob?.cancel()
                            longPressFired = true
                            onLongClick()
                        }
                        // Always consume select key down so combinedClickable never double-handles it.
                        true
                    }
                    KeyEventType.KeyUp -> {
                        longPressJob?.cancel()
                        longPressJob = null
                        val wasLong = longPressFired
                        val wasDown = selectKeyDown
                        selectKeyDown = false
                        longPressFired = false
                        if (!wasLong && wasDown) {
                            onClick()
                        }
                        // Always consume ACTION_UP (critical: prevents post-long-press launch!).
                        true
                    }
                    else -> false
                }
            }
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    if (System.currentTimeMillis() - lastTouchLongPressMs > 700L && !longPressFired) {
                        onClick()
                    }
                },
                onLongClick = if (onLongClick != null) {
                    {
                        lastTouchLongPressMs = System.currentTimeMillis()
                        longPressFired = true
                        onLongClick()
                    }
                } else null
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
    cornerRadius: Dp = 20.dp,
    backgroundColor: Color = DColors.SurfaceGlass,
    borderColor: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val base = if (borderColor != null) {
        modifier
            .clip(shape)
            .background(backgroundColor, shape)
            .border(BorderStroke(1.dp, borderColor), shape)
    } else {
        modifier.frostedGlass(shape = shape, backgroundColor = backgroundColor)
    }
    Box(modifier = base, content = content)
}

@Composable
fun GroupedSettingsCard(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)) {
            Text(
                text = title.uppercase(),
                color = DColors.TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.9.sp
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = DColors.TextMuted,
                    fontSize = 11.sp
                )
            }
        }
        GlassPanel(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 20.dp,
            backgroundColor = DColors.SurfaceGlass
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                content()
            }
        }
    }
}

@Composable
fun DToggleRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    FocusCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        containerColor = DColors.SurfaceElevated.copy(alpha = 0.55f),
        focusedScale = 1.02f,
        unfocusedAlpha = 0.96f,
        onClick = { onCheckedChange(!checked) }
    ) { isFocused ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = if (isFocused) Color.White else DColors.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = DColors.TextMuted,
                        fontSize = 11.sp
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = checked,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = DColors.Accent,
                    uncheckedThumbColor = DColors.TextSecondary,
                    uncheckedTrackColor = DColors.Background
                )
            )
        }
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
        shape = RoundedCornerShape(13.dp),
        containerColor = if (selected) accentColor.copy(alpha = 0.28f) else DColors.SurfaceElevated.copy(alpha = 0.85f),
        borderColor = if (selected) accentColor.copy(alpha = 0.72f) else DColors.Border,
        focusedScale = 1.05f,
        unfocusedAlpha = if (selected) 1f else 0.90f,
        accentColor = accentColor,
        showGlassHighlight = !selected,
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

data class ContextMenuAction(
    val label: String,
    val icon: ImageVector? = null,
    val accentColor: Color = DColors.Accent,
    val primary: Boolean = false,
    val onClick: () -> Unit
)

/**
 * Focus-locked frosted modal context menu. Immediately focuses the first option and ignores
 * any trailing ACTION_UP key release from the long-press that opened it (260ms open guard).
 */
@Composable
fun AppContextMenuModal(
    title: String,
    subtitle: String? = null,
    badgeText: String? = null,
    badgeColor: Color = DColors.Success,
    actions: List<ContextMenuAction>,
    onDismiss: () -> Unit
) {
    val firstFocusRequester = remember { FocusRequester() }
    val openedAtMs = remember { System.currentTimeMillis() }

    LaunchedEffect(Unit) {
        delay(60L)
        runCatching { firstFocusRequester.requestFocus() }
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
                .width(360.dp)
                .onPreviewKeyEvent { event ->
                    val isSelect = event.key == Key.DirectionCenter ||
                        event.key == Key.Enter ||
                        event.key == Key.NumPadEnter
                    // Swallow any trailing key-up / repeat right after opening from a TV remote long press.
                    if (isSelect && (System.currentTimeMillis() - openedAtMs) < 260L) {
                        true
                    } else {
                        false
                    }
                },
            cornerRadius = 22.dp,
            backgroundColor = Color(0xF0141926),
            borderColor = DColors.Accent.copy(alpha = 0.45f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.padding(bottom = 4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = title,
                            color = DColors.TextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (!badgeText.isNullOrBlank()) {
                            StatusBadge(text = badgeText, color = badgeColor)
                        }
                    }
                    if (!subtitle.isNullOrBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = subtitle,
                            color = DColors.TextMuted,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                actions.forEachIndexed { idx, action ->
                    val itemMod = if (idx == 0) {
                        Modifier
                            .fillMaxWidth()
                            .focusRequester(firstFocusRequester)
                    } else {
                        Modifier.fillMaxWidth()
                    }
                    DActionChip(
                        label = action.label,
                        icon = action.icon,
                        selected = action.primary,
                        accentColor = action.accentColor,
                        modifier = itemMod,
                        onClick = {
                            if ((System.currentTimeMillis() - openedAtMs) >= 220L) {
                                onDismiss()
                                action.onClick()
                            }
                        }
                    )
                }

                Spacer(Modifier.height(2.dp))
                DActionChip(
                    label = "Close",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onDismiss
                )
            }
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
            .background(color.copy(alpha = 0.18f))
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
            letterSpacing = 0.25.sp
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

/**
 * Dual-input Slider supporting both touch/mouse drag and TV remote D-Pad Left/Right stepping
 * with a clear Electric Blue (#2E7DFF) glowing focus border when focused.
 */
@Composable
fun DFocusableSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    step: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    accentColor: Color = DColors.Accent
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(16.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(DColors.SurfaceElevated.copy(alpha = 0.65f), shape)
            .border(
                width = if (isFocused) 2.dp else 1.dp,
                color = if (isFocused) accentColor else DColors.Border,
                shape = shape
            )
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionLeft -> {
                        val next = (value - step).coerceIn(valueRange.start, valueRange.endInclusive)
                        onValueChange(next)
                        true
                    }
                    Key.DirectionRight -> {
                        val next = (value + step).coerceIn(valueRange.start, valueRange.endInclusive)
                        onValueChange(next)
                        true
                    }
                    else -> false
                }
            }
            .focusable(interactionSource = interactionSource)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = label,
                    tint = if (isFocused) accentColor else DColors.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = label,
                color = if (isFocused) Color.White else DColors.TextSecondary,
                fontSize = 12.sp,
                fontWeight = if (isFocused) FontWeight.SemiBold else FontWeight.Medium
            )
            Slider(
                value = value.coerceIn(valueRange.start, valueRange.endInclusive),
                onValueChange = { onValueChange(it.coerceIn(valueRange.start, valueRange.endInclusive)) },
                valueRange = valueRange,
                colors = SliderDefaults.colors(
                    thumbColor = if (isFocused) accentColor else Color.White,
                    activeTrackColor = accentColor,
                    inactiveTrackColor = DColors.Background
                ),
                modifier = Modifier.weight(1f)
            )
            Text(
                text = valueText,
                color = if (isFocused) accentColor else DColors.TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

