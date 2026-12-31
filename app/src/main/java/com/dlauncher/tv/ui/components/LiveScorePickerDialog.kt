package com.dlauncher.tv.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsCricket
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dlauncher.tv.data.LiveCricketMatch
import com.dlauncher.tv.data.LiveScoreRepository
import com.dlauncher.tv.ui.theme.DColors
import kotlinx.coroutines.delay

@Composable
fun LiveScorePickerDialog(
    matches: List<LiveCricketMatch>,
    pinnedIds: Set<String>,
    isLoading: Boolean,
    errorMessage: String?,
    onRefresh: () -> Unit,
    onTogglePin: (LiveCricketMatch) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val initialFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(60L)
        runCatching { initialFocus.requestFocus() }
    }

    val filtered = remember(matches, query) {
        if (query.isBlank()) matches
        else matches.filter {
            it.shortName.contains(query, ignoreCase = true) ||
                it.team1Name.contains(query, ignoreCase = true) ||
                it.team2Name.contains(query, ignoreCase = true) ||
                it.leagueName.contains(query, ignoreCase = true)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        GlassPanel(
            modifier = Modifier
                .width(520.dp)
                .heightIn(max = 520.dp),
            cornerRadius = 22.dp,
            backgroundColor = Color(0xF5141926),
            borderColor = DColors.LiveGreen.copy(alpha = 0.45f)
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
                        Icon(
                            imageVector = Icons.Rounded.SportsCricket,
                            contentDescription = null,
                            tint = DColors.LiveGreen,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Pin Live Cricket Score",
                            color = DColors.TextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    DActionChip(
                        label = if (isLoading) "Loading..." else "Refresh",
                        icon = Icons.Rounded.Refresh,
                        modifier = Modifier.focusRequester(initialFocus),
                        onClick = onRefresh
                    )
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search team or series (e.g. SL, AUS, IND)...", fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Rounded.Search, null, tint = DColors.TextSecondary, modifier = Modifier.size(16.dp)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = DColors.LiveGreen,
                        unfocusedBorderColor = DColors.BorderStrong,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedContainerColor = DColors.Background,
                        unfocusedContainerColor = DColors.Background
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                if (!errorMessage.isNullOrBlank()) {
                    Text(text = errorMessage, color = DColors.Warning, fontSize = 11.sp)
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.id }) { match ->
                        val isPinned = match.id in pinnedIds
                        val flag1 = LiveScoreRepository.countryFlagEmoji(match.team1CountryCode)
                        val flag2 = LiveScoreRepository.countryFlagEmoji(match.team2CountryCode)
                        FocusCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            containerColor = if (isPinned) DColors.LiveGreen.copy(alpha = 0.16f) else DColors.SurfaceElevated.copy(alpha = 0.72f),
                            accentColor = DColors.LiveGreen,
                            focusedScale = 1.02f,
                            unfocusedAlpha = 0.96f,
                            onClick = { onTogglePin(match) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        StatusBadge(
                                            text = match.stateLabel,
                                            color = when {
                                                match.isLive -> DColors.LiveGreen
                                                match.isCompleted -> DColors.TextSecondary
                                                else -> DColors.Accent
                                            }
                                        )
                                        Text(
                                            text = match.leagueName,
                                            color = DColors.TextMuted,
                                            fontSize = 10.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "$flag1 ${match.team1Code} ${match.team1Score}  vs  $flag2 ${match.team2Code} ${match.team2Score}".trim(),
                                        color = DColors.TextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (match.statusSummary.isNotBlank()) {
                                        Text(
                                            text = match.statusSummary,
                                            color = DColors.TextSecondary,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.Rounded.PushPin,
                                    contentDescription = if (isPinned) "Unpin" else "Pin",
                                    tint = if (isPinned) DColors.LiveGreen else DColors.TextMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    if (filtered.isEmpty() && !isLoading) {
                        item {
                            Text(
                                text = "No matches found. Tap Refresh to fetch latest live games.",
                                color = DColors.TextMuted,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(vertical = 18.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    DActionChip(label = "Done", selected = true, accentColor = DColors.LiveGreen, onClick = onDismiss)
                }
            }
        }
    }
}
