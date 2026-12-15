/*
 * Fando's Music — Reusable Blend UI Components
 * Participant Avatars & Spotify-Style Track Attribution Badges.
 */

package com.fandos.music.ui.screens.blend

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.fandos.music.blend.BlendParticipant

private val AvatarFallbackColors =
    listOf(
        Color(0xFFE91E63),
        Color(0xFF7C4DFF),
        Color(0xFF00BFA5),
        Color(0xFFFF6D00),
        Color(0xFF2979FF),
    )

@Composable
fun BlendParticipantAvatar(
    participant: BlendParticipant,
    size: Dp = 28.dp,
    borderColor: Color = MaterialTheme.colorScheme.surface,
    borderWidth: Dp = 1.5.dp,
    modifier: Modifier = Modifier,
) {
    val bgColor =
        AvatarFallbackColors[((participant.uid.hashCode() % AvatarFallbackColors.size) + AvatarFallbackColors.size) % AvatarFallbackColors.size]
    val initial = participant.nickname.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"

    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .size(size)
                .clip(CircleShape)
                .background(bgColor)
                .border(borderWidth, borderColor, CircleShape),
    ) {
        if (participant.avatarUrl.isNotBlank()) {
            AsyncImage(
                model = participant.avatarUrl,
                contentDescription = participant.nickname,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize().clip(CircleShape),
            )
        } else {
            Text(
                text = initial,
                color = Color.White,
                fontSize = (size.value * 0.44f).sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

/**
 * Stacked circular avatars shown next to each track in a Blend playlist
 * (single avatar for signature track, overlapping avatars for shared / bridge tracks).
 */
@Composable
fun BlendTrackAttributionAvatars(
    contributors: List<BlendParticipant>,
    avatarSize: Dp = 22.dp,
    maxVisible: Int = 3,
    modifier: Modifier = Modifier,
) {
    if (contributors.isEmpty()) return
    val visible = contributors.take(maxVisible)
    val overlap = avatarSize * 0.62f
    val totalWidth = avatarSize + overlap * (visible.size - 1)

    Box(
        modifier = modifier.width(totalWidth),
        contentAlignment = Alignment.CenterStart,
    ) {
        visible.forEachIndexed { index, participant ->
            BlendParticipantAvatar(
                participant = participant,
                size = avatarSize,
                modifier = Modifier.offset(x = overlap * index),
            )
        }
    }
}

@Composable
fun BlendParticipantAvatarRow(
    participants: List<BlendParticipant>,
    avatarSize: Dp = 32.dp,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy((-8).dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        participants.forEach { participant ->
            BlendParticipantAvatar(
                participant = participant,
                size = avatarSize,
                borderWidth = 2.dp,
            )
        }
    }
}
