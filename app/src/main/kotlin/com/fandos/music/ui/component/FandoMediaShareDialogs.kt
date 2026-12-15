/*
 * Fando's Music — Song Share Card Dialog, App-Themed Improved Lyrics Picker & Lyrics Share Card Dialog
 */

package com.fandos.music.ui.component

import android.content.Intent
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.fandos.music.R
import com.fandos.music.lyrics.LyricsUtils
import com.fandos.music.ui.screens.stats.FandoShareCardGenerators
import com.fandos.music.ui.screens.stats.LyricsCardShareData
import com.fandos.music.ui.screens.stats.SongCardStyle
import com.fandos.music.ui.screens.stats.SongShareData
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.launch

private val LrcTimestampRegex = Regex("\\[\\d{1,2}:\\d{2}(?:[.:]\\d{1,3})?]")
private val WordTimestampRegex = Regex("<\\d{1,2}:\\d{2}(?:[.:]\\d{1,3})?>")
private val LrcMetaRegex = Regex("^\\[[a-zA-Z]{2,}:.*]$")

fun parseShareableLyricLines(rawLyrics: String?): List<String> {
    if (rawLyrics.isNullOrBlank() || rawLyrics.trim() == "LYRICS_NOT_FOUND") return emptyList()
    val cleaned = runCatching { LyricsUtils.displayLyricsText(rawLyrics) }.getOrDefault("")
    if (cleaned.isBlank()) return emptyList()
    return cleaned
        .lineSequence()
        .map { line ->
            val trimmed = line.trim()
            if (LrcMetaRegex.matches(trimmed)) {
                ""
            } else {
                trimmed
                    .replace(LrcTimestampRegex, "")
                    .replace(WordTimestampRegex, "")
                    .trim()
            }
        }.filter { it.isNotBlank() && it != "♪" && it != "♫" && it != "•••" }
        .toList()
}

/**
 * Full-screen Song Share Card dialog matching Fando's Music Web `ShareModal.jsx`,
 * with instant toggle between Classic White (exact web card) and iOS 26 Liquid Glass,
 * plus Save to Gallery, Share Card, and Share Link actions.
 */
@Composable
fun FandoSongShareDialog(
    data: SongShareData,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pureBlack = LocalGlassPureBlack.current
    val backdropHazeState = rememberHazeState()

    var selectedStyle by rememberSaveable { mutableStateOf(SongCardStyle.CLASSIC_WHITE) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isGenerating by remember { mutableStateOf(true) }

    LaunchedEffect(data, selectedStyle) {
        isGenerating = true
        bitmap = FandoShareCardGenerators.generateSongShareBitmap(context, data, selectedStyle)
        isGenerating = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Ambient blurred album backdrop for Liquid Glass UI chrome
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(if (pureBlack) Color.Black else Color(0xFF0A0912))
                        .hazeSource(backdropHazeState),
            ) {
                if (!data.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = data.thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alpha = 0.35f,
                        modifier = Modifier.fillMaxSize().blur(44.dp),
                    )
                }
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.56f)),
                )
            }

            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .systemBarsPadding()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Top bar: style segmented toggle + Close button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(percent = 50),
                        hazeState = backdropHazeState,
                        pureBlack = pureBlack,
                        variant = LiquidGlassVariant.SURFACE,
                    ) {
                        Row(
                            modifier = Modifier.padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            listOf(
                                SongCardStyle.CLASSIC_WHITE to "Classic",
                                SongCardStyle.LIQUID_GLASS to "Liquid Glass",
                            ).forEach { (style, label) ->
                                val active = selectedStyle == style
                                Box(
                                    modifier =
                                        Modifier
                                            .clip(RoundedCornerShape(percent = 50))
                                            .background(
                                                if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                                            ).clickable { selectedStyle = style }
                                            .padding(horizontal = 16.dp, vertical = 8.dp),
                                ) {
                                    Text(
                                        text = label,
                                        color = if (active) MaterialTheme.colorScheme.onPrimary else Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }

                    LiquidGlassCircleButton(
                        onClick = onDismiss,
                        size = 42.dp,
                        hazeState = backdropHazeState,
                        pureBlack = pureBlack,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.close),
                            contentDescription = "Close",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                // Live 9:16 Card Preview
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isGenerating || bitmap == null) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Text("Creating song card...", color = Color.White.copy(alpha = 0.85f))
                        }
                    } else {
                        Image(
                            bitmap = bitmap!!.asImageBitmap(),
                            contentDescription = "Song Share Card",
                            contentScale = ContentScale.Fit,
                            modifier =
                                Modifier
                                    .fillMaxHeight()
                                    .aspectRatio(9f / 16f)
                                    .clip(RoundedCornerShape(26.dp))
                                    .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(26.dp)),
                        )
                    }
                }

                // Action Row: Share Link + Save + Share Card
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (data.songId.isNotBlank()) {
                        OutlinedButton(
                            onClick = {
                                val link = "https://music.youtube.com/watch?v=${data.songId}"
                                val sendIntent =
                                    Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            "${data.title} - ${data.artist}\n$link\nListen on https://fandomusic.web.app",
                                        )
                                    }
                                context.startActivity(Intent.createChooser(sendIntent, "Share Link"))
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.height(52.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.link),
                                contentDescription = "Share Link",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            val bmp = bitmap ?: return@OutlinedButton
                            scope.launch {
                                val safeName =
                                    data.title
                                        .replace(Regex("[^a-zA-Z0-9_-]"), "_")
                                        .take(28)
                                        .ifBlank { "song" }
                                FandoShareCardGenerators
                                    .saveBitmapToGallery(context, bmp, "FandoMusic-$safeName")
                                    .onSuccess {
                                        Toast.makeText(context, "Saved to Pictures/Fando's Music!", Toast.LENGTH_SHORT).show()
                                    }.onFailure {
                                        Toast.makeText(context, "Save failed: ${it.message}", Toast.LENGTH_SHORT).show()
                                    }
                            }
                        },
                        enabled = bitmap != null,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f).height(52.dp),
                    ) {
                        Icon(painterResource(R.drawable.download), null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Save", color = Color.White, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            val bmp = bitmap ?: return@Button
                            scope.launch {
                                val safeName =
                                    data.title
                                        .replace(Regex("[^a-zA-Z0-9_-]"), "_")
                                        .take(28)
                                        .ifBlank { "song" }
                                FandoShareCardGenerators
                                    .createShareIntent(
                                        context = context,
                                        bitmap = bmp,
                                        fileName = "FandoMusic-$safeName",
                                        title = "${data.title} - Fando's Music",
                                        text = "Listening to ${data.title} by ${data.artist} on Fando's Music (fandomusic.web.app)",
                                    ).onSuccess { intent ->
                                        context.startActivity(intent)
                                    }.onFailure {
                                        Toast.makeText(context, "Share failed: ${it.message}", Toast.LENGTH_SHORT).show()
                                    }
                            }
                        },
                        enabled = bitmap != null,
                        shape = RoundedCornerShape(16.dp),
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        modifier = Modifier.weight(1.25f).height(52.dp),
                    ) {
                        Icon(painterResource(R.drawable.share), null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Share Card", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}

/**
 * Improved, App-Themed Liquid Glass Lyrics Line Picker (replaces the basic web selector):
 * - Matches the active Material 3 dynamic colorScheme & Liquid Glass design language
 * - Smart range selection (up to 5 contiguous lines — tap start & end to select the whole block!)
 * - Live counter badge, clear button, spring line pop animations, and instant card generation
 */
@Composable
fun FandoLyricsPickerDialog(
    songId: String?,
    title: String,
    artist: String,
    thumbnailUrl: String?,
    rawLyrics: String?,
    onDismiss: () -> Unit,
) {
    val lines = remember(rawLyrics) { parseShareableLyricLines(rawLyrics) }
    var selectedIndices by remember { mutableStateOf<List<Int>>(emptyList()) }
    var showPreviewCard by remember { mutableStateOf(false) }

    val colorScheme = MaterialTheme.colorScheme
    val pureBlack = LocalGlassPureBlack.current
    val backdropHazeState = rememberHazeState()

    if (showPreviewCard && selectedIndices.isNotEmpty()) {
        val picked = selectedIndices.sorted().mapNotNull { lines.getOrNull(it) }
        FandoLyricsShareDialog(
            data =
                LyricsCardShareData(
                    songId = songId,
                    title = title,
                    artist = artist,
                    thumbnailUrl = thumbnailUrl,
                    lines = picked,
                ),
            onEditLines = { showPreviewCard = false },
            onDismiss = onDismiss,
        )
        return
    }

    fun onToggleLine(index: Int) {
        if (selectedIndices.isEmpty()) {
            selectedIndices = listOf(index)
            return
        }
        val min = selectedIndices.min()
        val max = selectedIndices.max()

        // Tapping edge of selection shrinks it cleanly; tapping middle starts fresh at that line
        if (index in selectedIndices) {
            selectedIndices =
                when {
                    selectedIndices.size == 1 -> emptyList()
                    index == min -> selectedIndices.filter { it != min }
                    index == max -> selectedIndices.filter { it != max }
                    else -> listOf(index)
                }
            return
        }

        // Smart range expansion: if total span <= 5 lines, fill the contiguous block automatically!
        val newMin = minOf(min, index)
        val newMax = maxOf(max, index)
        if (newMax - newMin + 1 <= 5) {
            selectedIndices = (newMin..newMax).toList()
        } else {
            selectedIndices = listOf(index)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // 100% opaque app-themed ambient backdrop (zero bleed-through from underlying menu)
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(if (pureBlack) Color.Black else colorScheme.surface)
                        .hazeSource(backdropHazeState),
            ) {
                if (!thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alpha = if (pureBlack) 0.20f else 0.28f,
                        modifier = Modifier.fillMaxSize().blur(52.dp),
                    )
                }
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors =
                                        if (pureBlack) {
                                            listOf(
                                                Color.Black.copy(alpha = 0.72f),
                                                colorScheme.primary.copy(alpha = 0.10f),
                                                Color.Black.copy(alpha = 0.88f),
                                            )
                                        } else {
                                            listOf(
                                                colorScheme.surface.copy(alpha = 0.74f),
                                                colorScheme.surface.copy(alpha = 0.62f),
                                                colorScheme.surface.copy(alpha = 0.90f),
                                            )
                                        },
                                ),
                            ),
                )
            }

            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .systemBarsPadding(),
            ) {
                // Liquid Glass Header Card with Track Info & Selection Counter
                LiquidGlassSurface(
                    shape = RoundedCornerShape(26.dp),
                    hazeState = backdropHazeState,
                    pureBlack = pureBlack,
                    variant = LiquidGlassVariant.SURFACE,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            LiquidGlassCircleButton(
                                onClick = onDismiss,
                                size = 38.dp,
                                hazeState = backdropHazeState,
                                pureBlack = pureBlack,
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.close),
                                    contentDescription = "Close",
                                    modifier = Modifier.size(18.dp),
                                )
                            }

                            AsyncImage(
                                model = thumbnailUrl ?: R.drawable.fandos_logo_glass,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)),
                            )

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = artist,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            Box(
                                modifier =
                                    Modifier
                                        .clip(RoundedCornerShape(percent = 50))
                                        .background(
                                            if (selectedIndices.isNotEmpty()) {
                                                colorScheme.primary
                                            } else {
                                                colorScheme.onSurface.copy(alpha = 0.12f)
                                            },
                                        ).padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = "${selectedIndices.size}/5",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color =
                                        if (selectedIndices.isNotEmpty()) {
                                            colorScheme.onPrimary
                                        } else {
                                            colorScheme.onSurfaceVariant
                                        },
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Tap lines to select up to 5 contiguous lyrics",
                                style = MaterialTheme.typography.labelMedium,
                                color = colorScheme.onSurfaceVariant,
                            )
                            if (selectedIndices.isNotEmpty()) {
                                Text(
                                    text = "Clear",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colorScheme.primary,
                                    modifier =
                                        Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { selectedIndices = emptyList() }
                                            .padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }

                if (lines.isEmpty()) {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth().padding(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "No lyrics available for this song yet.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 104.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(lines) { index, lineText ->
                            val isSelected = index in selectedIndices
                            val scale by animateFloatAsState(
                                targetValue = if (isSelected) 1.015f else 1f,
                                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 420f),
                                label = "lyricLineScale",
                            )
                            val bgColor by animateColorAsState(
                                targetValue =
                                    if (isSelected) {
                                        colorScheme.primaryContainer.copy(alpha = 0.72f)
                                    } else {
                                        colorScheme.surfaceContainerHigh.copy(alpha = 0.28f)
                                    },
                                label = "lyricLineBg",
                            )
                            val borderColor by animateColorAsState(
                                targetValue =
                                    if (isSelected) {
                                        colorScheme.primary.copy(alpha = 0.85f)
                                    } else {
                                        colorScheme.onSurface.copy(alpha = 0.08f)
                                    },
                                label = "lyricLineBorder",
                            )
                            val textColor by animateColorAsState(
                                targetValue =
                                    if (isSelected) {
                                        colorScheme.onPrimaryContainer
                                    } else {
                                        colorScheme.onSurface.copy(alpha = 0.68f)
                                    },
                                label = "lyricLineText",
                            )

                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .graphicsLayer {
                                            scaleX = scale
                                            scaleY = scale
                                        }.clip(RoundedCornerShape(18.dp))
                                        .background(bgColor)
                                        .border(if (isSelected) 1.5.dp else 0.75.dp, borderColor, RoundedCornerShape(18.dp))
                                        .clickable { onToggleLine(index) }
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier =
                                        Modifier
                                            .width(4.dp)
                                            .height(24.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isSelected) colorScheme.primary else Color.Transparent,
                                            ),
                                )
                                Text(
                                    text = lineText,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = textColor,
                                    modifier = Modifier.weight(1f),
                                )
                                if (isSelected) {
                                    Box(
                                        modifier =
                                            Modifier
                                                .size(24.dp)
                                                .clip(CircleShape)
                                                .background(colorScheme.primary),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.check),
                                            contentDescription = null,
                                            tint = colorScheme.onPrimary,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Floating bottom Generate Card CTA with subtle fade scrim so scrolled lyrics never clash
            Box(
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors =
                                    listOf(
                                        Color.Transparent,
                                        (if (pureBlack) Color.Black else colorScheme.surface).copy(alpha = 0.92f),
                                        if (pureBlack) Color.Black else colorScheme.surface,
                                    ),
                            ),
                        ).systemBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
            ) {
                Button(
                    onClick = { showPreviewCard = true },
                    enabled = selectedIndices.isNotEmpty(),
                    shape = RoundedCornerShape(percent = 50),
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = colorScheme.primary,
                            contentColor = colorScheme.onPrimary,
                            disabledContainerColor = colorScheme.surfaceContainerHighest.copy(alpha = 0.75f),
                            disabledContentColor = colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        ),
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                ) {
                    Icon(painterResource(R.drawable.auto_awesome), null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text =
                            if (selectedIndices.isEmpty()) {
                                "Select Lyrics to Create Card"
                            } else {
                                "Create Lyrics Card (${selectedIndices.size})"
                            },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }
    }
}

/**
 * Full-screen 1080x1920 Lyrics Share Card preview dialog matching Fando's Music Web `ShareModal.jsx`.
 */
@Composable
fun FandoLyricsShareDialog(
    data: LyricsCardShareData,
    onEditLines: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pureBlack = LocalGlassPureBlack.current
    val backdropHazeState = rememberHazeState()

    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isGenerating by remember { mutableStateOf(true) }

    LaunchedEffect(data) {
        isGenerating = true
        bitmap = FandoShareCardGenerators.generateLyricsShareBitmap(context, data)
        isGenerating = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(if (pureBlack) Color.Black else Color(0xFF0A0912))
                        .hazeSource(backdropHazeState),
            ) {
                if (!data.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = data.thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alpha = 0.35f,
                        modifier = Modifier.fillMaxSize().blur(44.dp),
                    )
                }
                Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.56f)))
            }

            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .systemBarsPadding()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Top Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onEditLines != null) {
                        FilledTonalButton(
                            onClick = onEditLines,
                            shape = RoundedCornerShape(percent = 50),
                        ) {
                            Icon(painterResource(R.drawable.arrow_back), null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Edit Lyrics", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Text(
                            text = "Lyrics Card",
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                        )
                    }

                    LiquidGlassCircleButton(
                        onClick = onDismiss,
                        size = 42.dp,
                        hazeState = backdropHazeState,
                        pureBlack = pureBlack,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.close),
                            contentDescription = "Close",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                // Live 9:16 Lyrics Card Preview
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isGenerating || bitmap == null) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Text("Creating lyrics card...", color = Color.White.copy(alpha = 0.85f))
                        }
                    } else {
                        Image(
                            bitmap = bitmap!!.asImageBitmap(),
                            contentDescription = "Lyrics Share Card",
                            contentScale = ContentScale.Fit,
                            modifier =
                                Modifier
                                    .fillMaxHeight()
                                    .aspectRatio(9f / 16f)
                                    .clip(RoundedCornerShape(26.dp))
                                    .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(26.dp)),
                        )
                    }
                }

                // Bottom Actions: Save + Share Card
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            val bmp = bitmap ?: return@OutlinedButton
                            scope.launch {
                                val safeName =
                                    data.title
                                        .replace(Regex("[^a-zA-Z0-9_-]"), "_")
                                        .take(26)
                                        .ifBlank { "lyrics" }
                                FandoShareCardGenerators
                                    .saveBitmapToGallery(context, bmp, "FandoLyrics-$safeName")
                                    .onSuccess {
                                        Toast.makeText(context, "Saved to Pictures/Fando's Music!", Toast.LENGTH_SHORT).show()
                                    }.onFailure {
                                        Toast.makeText(context, "Save failed: ${it.message}", Toast.LENGTH_SHORT).show()
                                    }
                            }
                        },
                        enabled = bitmap != null,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f).height(52.dp),
                    ) {
                        Icon(painterResource(R.drawable.download), null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Save", color = Color.White, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            val bmp = bitmap ?: return@Button
                            scope.launch {
                                val safeName =
                                    data.title
                                        .replace(Regex("[^a-zA-Z0-9_-]"), "_")
                                        .take(26)
                                        .ifBlank { "lyrics" }
                                FandoShareCardGenerators
                                    .createShareIntent(
                                        context = context,
                                        bitmap = bmp,
                                        fileName = "FandoLyrics-$safeName",
                                        title = "${data.title} Lyrics - Fando's Music",
                                        text = "\"${data.lines.joinToString("\n")}\"\n- ${data.title} by ${data.artist} on Fando's Music (fandomusic.web.app)",
                                    ).onSuccess { intent ->
                                        context.startActivity(intent)
                                    }.onFailure {
                                        Toast.makeText(context, "Share failed: ${it.message}", Toast.LENGTH_SHORT).show()
                                    }
                            }
                        },
                        enabled = bitmap != null,
                        shape = RoundedCornerShape(16.dp),
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        modifier = Modifier.weight(1.25f).height(52.dp),
                    ) {
                        Icon(painterResource(R.drawable.share), null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Share Card", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}
