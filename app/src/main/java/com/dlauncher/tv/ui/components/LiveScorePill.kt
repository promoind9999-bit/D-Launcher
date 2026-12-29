package com.dlauncher.tv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dlauncher.tv.data.LiveCricketMatch
import com.dlauncher.tv.data.LiveScoreRepository
import com.dlauncher.tv.data.PinnedScorePill
import com.dlauncher.tv.data.ScorePillStyle
import com.dlauncher.tv.ui.theme.DColors

/**
 * Native Google "Pin live score"-style floating rounded pill:
 * - Overlapping green "Live" capsule badge on top-left corner
 * - Team flags/color badges + bold score & overs
 * - Concise match status line below
 * - Quick Move Corner / Theme / Unpin controls via focus click or long-press menu
 */
@Composable
fun LiveScorePill(
    pin: PinnedScorePill,
    match: LiveCricketMatch,
    modifier: Modifier = Modifier,
    onMoveCorner: () -> Unit,
    onToggleStyle: () -> Unit,
    onUnpin: () -> Unit
) {
    val isLight = pin.style == ScorePillStyle.GOOGLE_LIGHT
    val cardBg = if (isLight) Color(0xF5FFFFFF) else Color(0xE0141926)
    val primaryText = if (isLight) Color(0xFF0F172A) else Color.White
    val secondaryText = if (isLight) Color(0xFF475569) else Color(0xFFCBD5E1)
    val dividerColor = if (isLight) Color(0x14000000) else Color(0x22FFFFFF)

    Box(modifier = modifier.padding(top = 10.dp)) {
        FocusCard(
            modifier = Modifier.width(248.dp),
            shape = RoundedCornerShape(18.dp),
            containerColor = cardBg,
            borderColor = dividerColor,
            focusedScale = 1.05f,
            unfocusedAlpha = 0.98f,
            showGlassHighlight = !isLight,
            onClick = onMoveCorner,
            onLongClick = onUnpin
        ) { isFocused ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Spacer(Modifier.height(4.dp))
                TeamScoreRow(
                    code = match.team1Code,
                    countryCode = match.team1CountryCode,
                    colorHex = match.team1ColorHex,
                    score = match.team1Score.ifBlank { "—" },
                    textColor = primaryText,
                    subColor = secondaryText
                )
                Spacer(Modifier.height(5.dp))
                TeamScoreRow(
                    code = match.team2Code,
                    countryCode = match.team2CountryCode,
                    colorHex = match.team2ColorHex,
                    score = match.team2Score.ifBlank { "—" },
                    textColor = primaryText,
                    subColor = secondaryText
                )
                if (match.statusSummary.isNotBlank()) {
                    Spacer(Modifier.height(7.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(dividerColor)
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = match.statusSummary,
                        color = secondaryText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Compact action strip revealed clearly when focused
                if (isFocused) {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End)
                    ) {
                        PillMiniBtn(icon = Icons.Rounded.OpenWith, tint = primaryText, onClick = onMoveCorner)
                        PillMiniBtn(icon = Icons.Rounded.Contrast, tint = primaryText, onClick = onToggleStyle)
                        PillMiniBtn(icon = Icons.Rounded.Close, tint = DColors.Danger, onClick = onUnpin)
                    }
                }
            }
        }

        // Overlapping top-left Google-style "Live" green badge
        val badgeColor = when {
            match.isLive -> DColors.LiveGreen
            match.isCompleted -> Color(0xFF475569)
            else -> DColors.Accent
        }
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = 12.dp, y = (-10).dp)
                .shadow(6.dp, RoundedCornerShape(99.dp))
                .clip(RoundedCornerShape(99.dp))
                .background(badgeColor)
                .padding(horizontal = 9.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (match.isLive) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                )
            }
            Text(
                text = match.stateLabel,
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.2.sp
            )
        }
    }
}

@Composable
private fun TeamScoreRow(
    code: String,
    countryCode: String,
    colorHex: String,
    score: String,
    textColor: Color,
    subColor: Color
) {
    val flag = LiveScoreRepository.countryFlagEmoji(countryCode)
    val badgeColor = parseHexColor(colorHex) ?: DColors.Accent

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(0.9f)) {
            if (flag.isNotBlank()) {
                Text(text = flag, fontSize = 15.sp)
                Spacer(Modifier.width(6.dp))
            } else {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(badgeColor)
                        .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = code.take(1),
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = code,
                color = textColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
        Spacer(Modifier.width(6.dp))
        Text(
            text = score,
            color = if (score == "—") subColor else textColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PillMiniBtn(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    FocusCard(
        shape = RoundedCornerShape(8.dp),
        containerColor = tint.copy(alpha = 0.12f),
        borderColor = Color.Transparent,
        focusedScale = 1.12f,
        showGlassHighlight = false,
        onClick = onClick
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier
                .padding(4.dp)
                .size(13.dp)
        )
    }
}

private fun parseHexColor(raw: String): Color? {
    if (raw.isBlank()) return null
    return try {
        val clean = if (raw.startsWith("#")) raw else "#$raw"
        Color(android.graphics.Color.parseColor(clean))
    } catch (_: Exception) {
        null
    }
}
