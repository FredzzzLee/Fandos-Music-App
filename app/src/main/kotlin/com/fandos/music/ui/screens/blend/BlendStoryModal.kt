/*
 * Fando's Music — Interactive Blend Story Full-Screen Modal
 * Instagram-Story-style 4-slide visual recap with one-tap PNG export & share.
 */

package com.fandos.music.ui.screens.blend

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.fandos.music.LocalPlayerConnection
import com.fandos.music.R
import com.fandos.music.blend.BlendArtPalettes
import com.fandos.music.blend.BlendConstants
import com.fandos.music.blend.BlendPlaylist
import com.fandos.music.blend.BlendStorySlide
import com.fandos.music.blend.BlendTrack
import com.fandos.music.blend.BlendTrackReason
import com.fandos.music.extensions.toMediaItem
import com.fandos.music.playback.queues.ListQueue
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private fun pickSlideTrack(
    blend: BlendPlaylist,
    slide: BlendStorySlide,
): BlendTrack? {
    val tracks = blend.tracks
    val anthem = blend.insights.sharedAnthem ?: tracks.firstOrNull()
    if (tracks.isEmpty() && anthem == null) return null

    return when (slide) {
        BlendStorySlide.SHARED_ANTHEM -> anthem
        BlendStorySlide.TASTE_MATCH ->
            tracks.firstOrNull { it.reason == BlendTrackReason.SHARED_FAVORITE }
                ?: tracks.firstOrNull()
                ?: anthem
        BlendStorySlide.LISTENING_VIBE -> {
            val firstId = tracks.firstOrNull { it.reason == BlendTrackReason.SHARED_FAVORITE }?.id ?: tracks.firstOrNull()?.id
            tracks.firstOrNull { it.reason == BlendTrackReason.SHARED_ARTIST && it.id != firstId }
                ?: tracks.firstOrNull { it.id != firstId && it.id != anthem?.id }
                ?: tracks.firstOrNull()
                ?: anthem
        }
        BlendStorySlide.SHARED_ARTISTS -> {
            val topArtist = blend.insights.sharedArtists.firstOrNull()?.lowercase().orEmpty()
            if (topArtist.isNotBlank()) {
                tracks.firstOrNull { it.artist.lowercase().contains(topArtist) }
            } else {
                null
            } ?: tracks.firstOrNull { it.reason == BlendTrackReason.SHARED_ARTIST }
                ?: tracks.getOrNull(1)
                ?: tracks.firstOrNull()
                ?: anthem
        }
    }
}

@Composable
fun BlendStoryDialog(
    blend: BlendPlaylist,
    isSharing: Boolean,
    onDismiss: () -> Unit,
    onShareSlide: (BlendStorySlide) -> Unit,
) {
    val slides =
        remember {
            listOf(
                BlendStorySlide.TASTE_MATCH,
                BlendStorySlide.LISTENING_VIBE,
                BlendStorySlide.SHARED_ARTISTS,
                BlendStorySlide.SHARED_ANTHEM,
            )
        }
    var currentIndex by remember { mutableIntStateOf(0) }
    val currentSlide = slides[currentIndex]
    val palette = remember(blend.coverSeed) { BlendArtPalettes.forSeed(blend.coverSeed) }

    val playerConnection = LocalPlayerConnection.current
    val isPlaying by (playerConnection?.isPlaying ?: remember { kotlinx.coroutines.flow.MutableStateFlow(false) }).collectAsState()
    val currentMedia by (playerConnection?.mediaMetadata ?: remember { kotlinx.coroutines.flow.MutableStateFlow(null) }).collectAsState()
    var isMuted by remember { mutableStateOf(false) }
    var startedPreview by remember { mutableStateOf(false) }

    val slideTrack = remember(blend.code, currentSlide) { pickSlideTrack(blend, currentSlide) }
    val isSlideTrackActive = slideTrack != null && currentMedia?.id == slideTrack.id

    fun handleDismiss() {
        if (startedPreview && isPlaying) {
            playerConnection?.player?.pause()
        }
        onDismiss()
    }

    LaunchedEffect(currentIndex, isMuted, slideTrack?.id) {
        val target = slideTrack ?: return@LaunchedEffect
        if (isMuted) return@LaunchedEffect
        val conn = playerConnection ?: return@LaunchedEffect
        if (currentMedia?.id == target.id && isPlaying) return@LaunchedEffect
        startedPreview = true
        conn.playQueue(
            ListQueue(
                title = "${blend.title} • Story",
                items = listOf(target.toMediaMetadata().toMediaItem()),
                startIndex = 0,
            ),
        )
    }

    Dialog(
        onDismissRequest = ::handleDismiss,
        properties =
            DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(palette.bgTop),
        ) {
            // Animated/generative background
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawRect(
                    brush = Brush.linearGradient(listOf(palette.bgTop, palette.bgBottom)),
                )
                val rnd = Random(blend.coverSeed + currentIndex * 97L)
                val orbCount = blend.participants.size.coerceIn(2, BlendConstants.MAX_PARTICIPANTS)
                for (i in 0 until orbCount) {
                    val angle = rnd.nextDouble(0.0, PI * 2.0)
                    val cx = w * 0.5f + (cos(angle) * w * 0.28f).toFloat()
                    val cy = h * (0.28f + i * 0.14f) + (sin(angle) * h * 0.08f).toFloat()
                    val orbColor = palette.orbs[i % palette.orbs.size]
                    drawCircle(
                        brush =
                            Brush.radialGradient(
                                colors = listOf(orbColor.copy(alpha = 0.62f), orbColor.copy(alpha = 0f)),
                                center = Offset(cx, cy),
                                radius = w * 0.65f,
                            ),
                        center = Offset(cx, cy),
                        radius = w * 0.65f,
                    )
                }
            }

            // Left / Right tap zones for story navigation
            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier =
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) {
                                if (currentIndex > 0) currentIndex--
                            },
                )
                Box(
                    modifier =
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) {
                                if (currentIndex < slides.lastIndex) {
                                    currentIndex++
                                } else {
                                    handleDismiss()
                                }
                            },
                )
            }

            // Foreground Story UI
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
            ) {
                // Progress indicators
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    slides.forEachIndexed { idx, _ ->
                        Box(
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .height(3.5.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        if (idx <= currentIndex) Color.White else Color.White.copy(alpha = 0.3f),
                                    ),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Top Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "BLEND STORY",
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.6.sp,
                        )
                        Text(
                            text = blend.title,
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Surface(
                            onClick = {
                                if (!isMuted && isPlaying) {
                                    playerConnection?.player?.pause()
                                }
                                isMuted = !isMuted
                            },
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.14f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    painter = painterResource(if (isMuted) R.drawable.volume_off else R.drawable.volume_up),
                                    contentDescription = if (isMuted) "Nyalakan audio" else "Bisukan audio",
                                    tint = if (isMuted) Color.White.copy(alpha = 0.7f) else palette.accent,
                                    modifier = Modifier.size(16.dp),
                                )
                                if (slideTrack != null) {
                                    Text(
                                        text = slideTrack.title,
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.width(86.dp),
                                    )
                                }
                            }
                        }
                        IconButton(onClick = ::handleDismiss) {
                            Icon(
                                painter = painterResource(R.drawable.close),
                                contentDescription = "Tutup",
                                tint = Color.White,
                            )
                        }
                    }
                }

                // Slide Content
                Box(
                    modifier =
                        Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    when (currentSlide) {
                        BlendStorySlide.TASTE_MATCH -> TasteMatchSlideContent(blend, palette.accent)
                        BlendStorySlide.SHARED_ANTHEM ->
                            SharedAnthemSlideContent(
                                blend = blend,
                                accent = palette.accent,
                                isPlaying = isSlideTrackActive && isPlaying,
                                onTogglePlay = {
                                    val anthem = blend.insights.sharedAnthem ?: return@SharedAnthemSlideContent
                                    val conn = playerConnection ?: return@SharedAnthemSlideContent
                                    if (isSlideTrackActive) {
                                        if (isPlaying) conn.player.pause() else conn.player.play()
                                    } else {
                                        isMuted = false
                                        startedPreview = true
                                        conn.playQueue(
                                            ListQueue(
                                                title = "${blend.title} • Lagu Pemersatu",
                                                items = listOf(anthem.toMediaMetadata().toMediaItem()),
                                                startIndex = 0,
                                            ),
                                        )
                                    }
                                },
                            )
                        BlendStorySlide.SHARED_ARTISTS -> SharedArtistsSlideContent(blend, palette.accent)
                        BlendStorySlide.LISTENING_VIBE -> ListeningVibeSlideContent(blend, palette.accent)
                    }
                }

                // Bottom Share Story CTA
                Button(
                    onClick = { onShareSlide(currentSlide) },
                    enabled = !isSharing,
                    shape = RoundedCornerShape(50),
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color.Black,
                        ),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                ) {
                    if (isSharing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = Color.Black,
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Menyiapkan gambar...", fontWeight = FontWeight.Bold)
                    } else {
                        Icon(
                            painter = painterResource(R.drawable.share),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Bagikan Story Ini", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun TasteMatchSlideContent(
    blend: BlendPlaylist,
    accent: Color,
) {
    var revealed by remember(blend.code) { mutableStateOf(false) }
    LaunchedEffect(blend.code) { revealed = true }
    val animatedPct by animateIntAsState(
        targetValue = if (revealed) blend.insights.tasteMatchPercent else 0,
        animationSpec = tween(durationMillis = 900),
        label = "tasteMatchPercentAnim",
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.padding(horizontal = 12.dp),
    ) {
        BlendParticipantAvatarRow(
            participants = blend.participants,
            avatarSize = 58.dp,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (blend.isReady) "$animatedPct%" else "—",
            color = Color.White,
            fontSize = 82.sp,
            fontWeight = FontWeight.Black,
        )
        Text(
            text = "TASTE MATCH",
            color = accent,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 2.5.sp,
        )
        Text(
            text = blend.insights.matchLabel.ifBlank { "Selera musik kalian menyatu!" },
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SharedAnthemSlideContent(
    blend: BlendPlaylist,
    accent: Color,
    isPlaying: Boolean,
    onTogglePlay: () -> Unit,
) {
    val anthem = blend.insights.sharedAnthem
    val infiniteTransition = rememberInfiniteTransition(label = "vinylSpin")
    val spinAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(durationMillis = 12_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
        label = "vinylAngle",
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(horizontal = 14.dp),
    ) {
        Text(
            text = blend.title,
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Surface(
            shape = RoundedCornerShape(50),
            color = Color.White.copy(alpha = 0.14f),
        ) {
            Text(
                text = "${blend.insights.tasteMatchPercent}% Taste Match",
                color = accent,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }
        if (anthem != null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .size(204.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(listOf(accent, Color.White.copy(alpha = 0.3f))),
                        ).padding(5.dp),
            ) {
                AsyncImage(
                    model = anthem.thumbnailUrl.ifBlank { null },
                    contentDescription = anthem.title,
                    contentScale = ContentScale.Crop,
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .graphicsLayer {
                                if (isPlaying) rotationZ = spinAngle
                            }.background(Color.White.copy(alpha = 0.12f)),
                )
            }
            Text(
                text = "Lagu yang mempersatukan kalian adalah",
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "“${anthem.title}”",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = anthem.artist,
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 15.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Button(
                onClick = onTogglePlay,
                shape = RoundedCornerShape(50),
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = Color(0xFF0A0A12),
                    ),
            ) {
                Icon(
                    painter = painterResource(if (isPlaying) R.drawable.pause else R.drawable.play),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isPlaying) "Jeda Lagu" else "Putar Lagu Pemersatu",
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        } else {
            Text(
                text = "Ajak temanmu bergabung agar lagu pemersatu kalian muncul di sini!",
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 18.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun SharedArtistsSlideContent(
    blend: BlendPlaylist,
    accent: Color,
) {
    val artists = blend.insights.sharedArtists.take(5)
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "ARTIS FAVORIT BERSAMA",
            color = accent,
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 2.sp,
        )
        if (artists.isEmpty()) {
            Text(
                text = "Belum ada irisan artis yang sama. Terus putar lagu favoritmu!",
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 18.sp,
            )
        } else {
            artists.forEachIndexed { idx, name ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text(
                            text = "#${idx + 1}",
                            color = accent,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Black,
                        )
                        Text(
                            text = name,
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ListeningVibeSlideContent(
    blend: BlendPlaylist,
    accent: Color,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "VIBE MENDENGARKAN KALIAN",
            color = accent,
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 2.sp,
        )
        blend.participants.forEach { p ->
            val vibe = blend.insights.participantVibes[p.uid].orEmpty().ifBlank { "All-Day Listener" }
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.White.copy(alpha = 0.14f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    BlendParticipantAvatar(participant = p, size = 40.dp, borderColor = Color.White)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = p.nickname,
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = vibe,
                            color = accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}
