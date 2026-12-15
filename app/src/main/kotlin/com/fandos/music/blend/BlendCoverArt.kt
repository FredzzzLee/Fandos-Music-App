/*
 * Fando's Music — Generative Cover Art for Blend Playlists
 * Procedurally creates vibrant, Spotify-Blend-inspired gradient + geometric orb artwork
 * uniquely seeded by each Blend's participants.
 */

package com.fandos.music.blend

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

data class BlendPalette(
    val bgTop: Color,
    val bgBottom: Color,
    val orbs: List<Color>,
    val accent: Color,
)

object BlendArtPalettes {
    private val palettes =
        listOf(
            BlendPalette(
                bgTop = Color(0xFF1A0B2E),
                bgBottom = Color(0xFF0D1B2A),
                orbs = listOf(Color(0xFFFF3CAC), Color(0xFF784BA0), Color(0xFF2B86C5), Color(0xFFFFB86C), Color(0xFF50FA7B)),
                accent = Color(0xFFFF79C6),
            ),
            BlendPalette(
                bgTop = Color(0xFF0A192F),
                bgBottom = Color(0xFF052E2B),
                orbs = listOf(Color(0xFF00F5A0), Color(0xFF00D9F5), Color(0xFF7B61FF), Color(0xFFFFD166), Color(0xFFFF5E7E)),
                accent = Color(0xFF00F5A0),
            ),
            BlendPalette(
                bgTop = Color(0xFF2B0A1A),
                bgBottom = Color(0xFF140B2D),
                orbs = listOf(Color(0xFFFF512F), Color(0xFFDD2476), Color(0xFFF09819), Color(0xFF9B5DE5), Color(0xFF00BBF9)),
                accent = Color(0xFFFF8A5B),
            ),
            BlendPalette(
                bgTop = Color(0xFF0F172A),
                bgBottom = Color(0xFF1E1B4B),
                orbs = listOf(Color(0xFF38BDF8), Color(0xFFA855F7), Color(0xFFEC4899), Color(0xFF34D399), Color(0xFFFBBF24)),
                accent = Color(0xFF38BDF8),
            ),
            BlendPalette(
                bgTop = Color(0xFF1B140A),
                bgBottom = Color(0xFF220E24),
                orbs = listOf(Color(0xFFFACC15), Color(0xFFFB7185), Color(0xFFC084FC), Color(0xFF2DD4BF), Color(0xFF60A5FA)),
                accent = Color(0xFFFACC15),
            ),
            BlendPalette(
                bgTop = Color(0xFF06201D),
                bgBottom = Color(0xFF12122B),
                orbs = listOf(Color(0xFF1DB954), Color(0xFF00E5FF), Color(0xFFFF4081), Color(0xFFFFAB40), Color(0xFFB388FF)),
                accent = Color(0xFF1DB954),
            ),
        )

    fun forSeed(seed: Long): BlendPalette {
        val idx = ((seed % palettes.size).toInt() + palettes.size) % palettes.size
        return palettes[idx]
    }
}

@Composable
fun BlendCoverArt(
    seed: Long,
    participantCount: Int,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    titleOverlay: String? = null,
    matchPercentBadge: Int? = null,
    compact: Boolean = false,
) {
    val palette = remember(seed) { BlendArtPalettes.forSeed(seed) }
    val orbCount = participantCount.coerceIn(2, BlendConstants.MAX_PARTICIPANTS)

    Box(
        modifier =
            modifier
                .clip(RoundedCornerShape(cornerRadius))
                .background(Brush.linearGradient(listOf(palette.bgTop, palette.bgBottom))),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val minDim = minOf(w, h)
            val rnd = Random(seed)

            // Base vertical/diagonal gradient
            drawRect(
                brush =
                    Brush.linearGradient(
                        colors = listOf(palette.bgTop, palette.bgBottom),
                        start = Offset(0f, 0f),
                        end = Offset(w, h),
                    ),
            )

            // Overlapping glowing orbs — one per participant (like a Venn / musical blend)
            val ringRadius = minDim * 0.21f
            val baseAngle = rnd.nextDouble(0.0, PI * 2.0)
            for (i in 0 until orbCount) {
                val angle = baseAngle + (2.0 * PI * i / orbCount)
                val cx = w * 0.5f + (cos(angle) * ringRadius).toFloat()
                val cy = h * 0.46f + (sin(angle) * ringRadius).toFloat()
                val orbColor = palette.orbs[i % palette.orbs.size]
                val orbRadius = minDim * (0.42f + (i % 2) * 0.06f)

                drawCircle(
                    brush =
                        Brush.radialGradient(
                            colors =
                                listOf(
                                    orbColor.copy(alpha = 0.85f),
                                    orbColor.copy(alpha = 0.38f),
                                    orbColor.copy(alpha = 0f),
                                ),
                            center = Offset(cx, cy),
                            radius = orbRadius,
                        ),
                    radius = orbRadius,
                    center = Offset(cx, cy),
                )
            }

            // Crisp interlocking geometric circles (Spotify Blend signature motif)
            val motifStroke = (minDim * 0.012f).coerceIn(1.5f, 4f)
            val motifRadius = minDim * 0.23f
            val leftCenter = Offset(w * 0.39f, h * 0.45f)
            val rightCenter = Offset(w * 0.61f, h * 0.45f)

            drawCircle(
                color = Color.White.copy(alpha = 0.28f),
                radius = motifRadius,
                center = leftCenter,
                style = Stroke(width = motifStroke),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.28f),
                radius = motifRadius,
                center = rightCenter,
                style = Stroke(width = motifStroke),
            )
            if (orbCount >= 3) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.22f),
                    radius = motifRadius * 0.88f,
                    center = Offset(w * 0.50f, h * 0.31f),
                    style = Stroke(width = motifStroke, cap = StrokeCap.Round),
                )
            }

            // Bottom subtle vignette for text legibility
            drawRect(
                brush =
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f)),
                        startY = h * 0.52f,
                        endY = h,
                    ),
            )
        }

        if (!compact && (matchPercentBadge != null && matchPercentBadge > 0)) {
            Box(
                modifier =
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.48f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "$matchPercentBadge% match",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Column(
            modifier =
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(if (compact) 8.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = "BLEND",
                color = Color.White.copy(alpha = 0.78f),
                fontSize = if (compact) 8.sp else 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = if (compact) 1.sp else 2.sp,
            )
            if (!titleOverlay.isNullOrBlank()) {
                Text(
                    text = titleOverlay,
                    color = Color.White,
                    fontSize = if (compact) 12.sp else 17.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
