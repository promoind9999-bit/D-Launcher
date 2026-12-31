package com.dlauncher.tv.ui.components

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.os.Bundle
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Widgets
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.drawable.toBitmap
import com.dlauncher.tv.data.PinnedAndroidWidget
import com.dlauncher.tv.ui.theme.DColors
import kotlinx.coroutines.delay

/**
 * Renders a real Android AppWidgetHostView inside a rounded frosted glass card with
 * resize (Compact / Medium / Wide) and remove controls.
 */
@Composable
fun AndroidAppWidgetCard(
    widget: PinnedAndroidWidget,
    appWidgetHost: AppWidgetHost,
    appWidgetManager: AppWidgetManager,
    modifier: Modifier = Modifier,
    onCycleSize: () -> Unit,
    onRemove: () -> Unit
) {
    val context = LocalContext.current
    val providerInfo: AppWidgetProviderInfo? = remember(widget.appWidgetId) {
        runCatching { appWidgetManager.getAppWidgetInfo(widget.appWidgetId) }.getOrNull()
    }

    GlassPanel(
        modifier = modifier.height(widget.size.heightDp.dp),
        cornerRadius = 20.dp,
        backgroundColor = DColors.SurfaceGlass
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = widget.label,
                    color = DColors.TextSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    FocusCard(
                        shape = RoundedCornerShape(7.dp),
                        containerColor = DColors.SurfaceElevated,
                        borderColor = Color.Transparent,
                        focusedScale = 1.08f,
                        showGlassHighlight = false,
                        onClick = onCycleSize
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AspectRatio,
                            contentDescription = "Resize widget",
                            tint = Color.White,
                            modifier = Modifier
                                .padding(4.dp)
                                .size(12.dp)
                        )
                    }
                    FocusCard(
                        shape = RoundedCornerShape(7.dp),
                        containerColor = DColors.Danger.copy(alpha = 0.22f),
                        borderColor = Color.Transparent,
                        accentColor = DColors.Danger,
                        focusedScale = 1.08f,
                        showGlassHighlight = false,
                        onClick = onRemove
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Remove widget",
                            tint = DColors.Danger,
                            modifier = Modifier
                                .padding(4.dp)
                                .size(12.dp)
                        )
                    }
                }
            }

            if (providerInfo != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(start = 6.dp, end = 6.dp, bottom = 6.dp)
                        .clip(RoundedCornerShape(14.dp))
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            appWidgetHost.createView(ctx, widget.appWidgetId, providerInfo).apply {
                                setAppWidget(widget.appWidgetId, providerInfo)
                                val minW = (context.resources.configuration.screenWidthDp * widget.size.widthFraction).toInt()
                                val minH = widget.size.heightDp
                                val opts = Bundle().apply {
                                    putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, minW)
                                    putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, minW)
                                    putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, minH)
                                    putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, minH)
                                }
                                runCatching { updateAppWidgetOptions(opts) }
                            }
                        },
                        update = { view ->
                            val minW = (context.resources.configuration.screenWidthDp * widget.size.widthFraction).toInt()
                            val minH = widget.size.heightDp
                            val opts = Bundle().apply {
                                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, minW)
                                putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, minW)
                                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, minH)
                                putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, minH)
                            }
                            runCatching { view.updateAppWidgetOptions(opts) }
                        }
                    )
                }
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Widget unavailable (app removed)",
                        color = DColors.TextMuted,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}

data class InstalledWidgetOption(
    val info: AppWidgetProviderInfo,
    val appName: String,
    val widgetLabel: String
)

/**
 * Native picker listing real AppWidget providers installed on the TV box / tablet / phone.
 */
@Composable
fun AndroidWidgetPickerDialog(
    appWidgetManager: AppWidgetManager,
    onPickWidget: (AppWidgetProviderInfo, String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val pm = context.packageManager

    val options = remember {
        runCatching {
            appWidgetManager.installedProviders
                .map { info ->
                    val appLabel = runCatching {
                        val ai = pm.getApplicationInfo(info.provider.packageName, 0)
                        pm.getApplicationLabel(ai).toString()
                    }.getOrDefault(info.provider.packageName)
                    val wLabel = runCatching { info.loadLabel(pm) }.getOrDefault(appLabel)
                    InstalledWidgetOption(info, appLabel, wLabel)
                }
                .sortedWith(compareBy({ it.appName.lowercase() }, { it.widgetLabel.lowercase() }))
        }.getOrDefault(emptyList())
    }
    val initialFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(60L)
        runCatching { initialFocus.requestFocus() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        GlassPanel(
            modifier = Modifier
                .width(500.dp)
                .heightIn(max = 520.dp),
            cornerRadius = 22.dp,
            backgroundColor = Color(0xF5141926),
            borderColor = DColors.Accent.copy(alpha = 0.45f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Widgets, null, tint = DColors.Accent, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Add Android Widget (${options.size})",
                            color = DColors.TextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    DActionChip(
                        label = "Close",
                        modifier = Modifier.focusRequester(initialFocus),
                        onClick = onDismiss
                    )
                }

                if (options.isEmpty()) {
                    Text(
                        text = "No native Android app widgets found on this device. Install apps like Google, Clock, Weather, or Music to pin their widgets here.",
                        color = DColors.TextSecondary,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(vertical = 18.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(options, key = { it.info.provider.flattenToShortString() }) { opt ->
                            val iconBmp = remember(opt.info.provider.packageName) {
                                runCatching {
                                    pm.getApplicationIcon(opt.info.provider.packageName).toBitmap(72, 72)
                                }.getOrNull()
                            }
                            FocusCard(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                containerColor = DColors.SurfaceElevated.copy(alpha = 0.72f),
                                focusedScale = 1.02f,
                                unfocusedAlpha = 0.96f,
                                onClick = {
                                    onDismiss()
                                    onPickWidget(opt.info, opt.widgetLabel)
                                }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    if (iconBmp != null) {
                                        Image(
                                            bitmap = iconBmp.asImageBitmap(),
                                            contentDescription = opt.appName,
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(9.dp))
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = opt.widgetLabel,
                                            color = DColors.TextPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = opt.appName,
                                            color = DColors.TextMuted,
                                            fontSize = 11.sp,
                                            maxLines = 1
                                        )
                                    }
                                    Text(
                                        text = "${opt.info.minWidth}×${opt.info.minHeight}",
                                        color = DColors.TextMuted,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
