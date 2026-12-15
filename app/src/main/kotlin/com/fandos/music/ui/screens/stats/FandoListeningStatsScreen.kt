/*
 * Fando's Music — Listening Stats, Monthly Sound Capsule & All-Time Wrapped 2026
 * Faithfully ports Fando's Music Web ListeningStatsView, SoundCapsule, CapsuleShareModal,
 * and WrappedShareModal with native Android Liquid Glass decoration and real-time Firestore sync.
 */

package com.fandos.music.ui.screens.stats

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.fandos.music.LocalPlayerAwareWindowInsets
import com.fandos.music.R
import com.fandos.music.auth.FandoListeningStats
import com.fandos.music.auth.FandoMonthlyStats
import com.fandos.music.auth.FandoStatSong
import com.fandos.music.ui.component.FloatingBarGlassBackground
import com.fandos.music.ui.component.LiquidGlassCircleButton
import com.fandos.music.ui.component.LiquidGlassSurface
import com.fandos.music.ui.component.LiquidGlassVariant
import com.fandos.music.ui.component.LocalGlassPureBlack
import com.fandos.music.ui.screens.FANDO_AUTH_ROUTE
import com.fandos.music.viewmodels.FandoAuthViewModel
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.time.LocalDate
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

const val FANDO_STATS_ROUTE = "fando_stats"
private const val OWNER_EMAIL = "mengnggege@gmail.com"

private val DonutPalette =
    listOf(
        Color(0xFF7C4DFF),
        Color(0xFFEC407A),
        Color(0xFFFFCA28),
        Color(0xFF66BB6A),
        Color(0xFF26C6DA),
    )

/**
 * Sleek Liquid Glass entry card used in Library & StatsScreen to open Sound Capsule & Wrapped.
 * Uses a dedicated local [rememberHazeState] sibling backdrop so Haze 2.1.0 renders genuine
 * AGSL optical edge refraction (avoiding self-referencing the outer NavHost HazeState).
 */
@Composable
fun FandoStatsPromoCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pureBlack = LocalGlassPureBlack.current
    val promoBackdropHazeState = rememberHazeState()
    val cardShape = remember { RoundedCornerShape(26.dp) }

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(cardShape)
                .clickable(onClick = onClick),
    ) {
        // Sibling luminous aurora & light-band source for real Liquid Glass optical refraction
        Box(
            modifier =
                Modifier
                    .matchParentSize()
                    .background(if (pureBlack) Color(0xFF0A0812) else Color(0xFF140D24))
                    .hazeSource(state = promoBackdropHazeState),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Vivid glowing aurora orbs & crisp diagonal light ribbon that bend through the curved glass rim
                drawCircle(
                    brush =
                        Brush.radialGradient(
                            colors = listOf(Color(0xFF7C4DFF).copy(alpha = 0.85f), Color.Transparent),
                            center = Offset(size.width * 0.14f, size.height * 0.25f),
                            radius = size.width * 0.42f,
                        ),
                    radius = size.width * 0.42f,
                    center = Offset(size.width * 0.14f, size.height * 0.25f),
                )
                drawCircle(
                    brush =
                        Brush.radialGradient(
                            colors = listOf(Color(0xFFFF4B3E).copy(alpha = 0.78f), Color.Transparent),
                            center = Offset(size.width * 0.86f, size.height * 0.75f),
                            radius = size.width * 0.44f,
                        ),
                    radius = size.width * 0.44f,
                    center = Offset(size.width * 0.86f, size.height * 0.75f),
                )
                drawCircle(
                    brush =
                        Brush.radialGradient(
                            colors = listOf(Color(0xFF26C6DA).copy(alpha = 0.55f), Color.Transparent),
                            center = Offset(size.width * 0.55f, size.height * 0.10f),
                            radius = size.width * 0.28f,
                        ),
                    radius = size.width * 0.28f,
                    center = Offset(size.width * 0.55f, size.height * 0.10f),
                )
                drawLine(
                    brush =
                        Brush.linearGradient(
                            listOf(Color(0xFFA855F7).copy(alpha = 0.65f), Color(0xFF00E5FF).copy(alpha = 0.55f)),
                        ),
                    start = Offset(0f, size.height * 0.92f),
                    end = Offset(size.width, size.height * 0.08f),
                    strokeWidth = 14.dp.toPx(),
                )
            }
        }

        // True AGSL Liquid Glass refracting layer on top of the sibling backdrop
        FloatingBarGlassBackground(
            hazeState = promoBackdropHazeState,
            shape = cardShape,
            pureBlack = pureBlack,
            variant = LiquidGlassVariant.SURFACE,
            highlightBoost = 0.28f,
            modifier = Modifier.matchParentSize(),
        )

        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF7C4DFF), Color(0xFFFF4B3E)),
                            ),
                        ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.auto_awesome),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = "Sound Capsule & Wrapped",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "View monthly Sound Capsule & share your Fando's Music Wrapped card",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.80f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Icon(
                painter = painterResource(R.drawable.navigate_next),
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

/**
 * Rich, layered ambient artwork + luminous aurora orb backdrop captured into a local HazeState
 * so every scrolling Liquid Glass card in Listening Stats & Sound Capsule genuinely refracts
 * vivid light and artwork through its curved glass edges at 60fps.
 */
@Composable
private fun FandoStatsRefractiveBackdrop(
    topArtistImage: String?,
    pureBlack: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(if (pureBlack) Color(0xFF040308) else Color(0xFF0A0814)),
    ) {
        if (!topArtistImage.isNullOrBlank()) {
            AsyncImage(
                model = topArtistImage,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.34f,
                modifier = Modifier.fillMaxSize().blur(42.dp),
            )
        }
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Vivid luminous orbs & curved light ribbons at distinct depths for rich optical glass bending
            drawCircle(
                brush =
                    Brush.radialGradient(
                        colors = listOf(Color(0xFF7C4DFF).copy(alpha = 0.68f), Color.Transparent),
                        center = Offset(size.width * 0.16f, size.height * 0.18f),
                        radius = size.width * 0.65f,
                    ),
                radius = size.width * 0.65f,
                center = Offset(size.width * 0.16f, size.height * 0.18f),
            )
            drawCircle(
                brush =
                    Brush.radialGradient(
                        colors = listOf(Color(0xFFFF4B3E).copy(alpha = 0.52f), Color.Transparent),
                        center = Offset(size.width * 0.88f, size.height * 0.42f),
                        radius = size.width * 0.62f,
                    ),
                radius = size.width * 0.62f,
                center = Offset(size.width * 0.88f, size.height * 0.42f),
            )
            drawCircle(
                brush =
                    Brush.radialGradient(
                        colors = listOf(Color(0xFF26C6DA).copy(alpha = 0.48f), Color.Transparent),
                        center = Offset(size.width * 0.18f, size.height * 0.72f),
                        radius = size.width * 0.58f,
                    ),
                radius = size.width * 0.58f,
                center = Offset(size.width * 0.18f, size.height * 0.72f),
            )
            drawCircle(
                brush =
                    Brush.radialGradient(
                        colors = listOf(Color(0xFFEC407A).copy(alpha = 0.45f), Color.Transparent),
                        center = Offset(size.width * 0.82f, size.height * 0.88f),
                        radius = size.width * 0.55f,
                    ),
                radius = size.width * 0.55f,
                center = Offset(size.width * 0.82f, size.height * 0.88f),
            )
            // Crisp glowing prism bands so curved card borders show unmistakable Apple Liquid Glass refraction
            drawLine(
                brush =
                    Brush.linearGradient(
                        listOf(Color(0xFF00E5FF).copy(alpha = 0.34f), Color(0xFFA855F7).copy(alpha = 0.38f)),
                    ),
                start = Offset(-40f, size.height * 0.30f),
                end = Offset(size.width + 40f, size.height * 0.16f),
                strokeWidth = 36.dp.toPx(),
            )
            drawLine(
                brush =
                    Brush.linearGradient(
                        listOf(Color(0xFFFF4B3E).copy(alpha = 0.32f), Color(0xFFFFCA28).copy(alpha = 0.28f)),
                    ),
                start = Offset(-40f, size.height * 0.60f),
                end = Offset(size.width + 40f, size.height * 0.48f),
                strokeWidth = 32.dp.toPx(),
            )
            drawLine(
                brush =
                    Brush.linearGradient(
                        listOf(Color(0xFF1DB954).copy(alpha = 0.26f), Color(0xFF7C4DFF).copy(alpha = 0.34f)),
                    ),
                start = Offset(-40f, size.height * 0.84f),
                end = Offset(size.width + 40f, size.height * 0.72f),
                strokeWidth = 30.dp.toPx(),
            )
        }
    }
}

@Composable
fun FandoListeningStatsScreen(
    navController: NavController,
    viewModel: FandoAuthViewModel = hiltViewModel(),
) {
    val session by viewModel.session.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // Dedicated sibling HazeState so every Liquid Glass card on this screen genuinely refracts the backdrop!
    val hazeState = rememberHazeState()
    val pureBlack = LocalGlassPureBlack.current

    var showCapsule by rememberSaveable { mutableStateOf(false) }
    var showWrappedModal by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(session?.uid) {
        if (session != null) {
            viewModel.syncNow()
        }
    }

    val isOwner = session?.email?.equals(OWNER_EMAIL, ignoreCase = true) == true

    if (showCapsule) {
        FandoSoundCapsuleView(
            stats = stats,
            onBack = { showCapsule = false },
        )
        return
    }

    val topArtists = remember(stats) { stats.topArtists(5) }
    val topSongs = remember(stats) { stats.topSongs(5) }
    val topArtistName = topArtists.firstOrNull()?.first ?: "-"
    val topArtistPlays = topArtists.firstOrNull()?.second ?: 0
    val topArtistImage = remember(stats, topArtistName) { stats.topArtistThumbnail(topArtistName) }
    val topSong = topSongs.firstOrNull()

    Box(modifier = Modifier.fillMaxSize()) {
        FandoStatsRefractiveBackdrop(
            topArtistImage = topArtistImage,
            pureBlack = pureBlack,
            modifier = Modifier.hazeSource(state = hazeState),
        )
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(
                        LocalPlayerAwareWindowInsets.current.only(
                            WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
                        ),
                    ),
            contentPadding =
                PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 16.dp,
                    bottom = 120.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Header
            item(key = "header") {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .systemBarsPadding()
                            .padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        LiquidGlassCircleButton(
                            onClick = navController::navigateUp,
                            size = 44.dp,
                            hazeState = hazeState,
                            pureBlack = pureBlack,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.arrow_back),
                                contentDescription = "Back",
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column {
                            Text(
                                text = "Stats",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                            )
                            Text(
                                text = "Your top songs, artists & playback habits",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.65f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    if (session != null) {
                        LiquidGlassCircleButton(
                            onClick = { viewModel.syncNow() },
                            size = 44.dp,
                            hazeState = hazeState,
                            pureBlack = pureBlack,
                            enabled = !uiState.isSyncing,
                        ) {
                            if (uiState.isSyncing) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            } else {
                                Icon(
                                    painter = painterResource(R.drawable.sync),
                                    contentDescription = "Sync stats",
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Login prompt if not signed in
            if (session == null) {
                item(key = "login_prompt") {
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(24.dp),
                        hazeState = hazeState,
                        pureBlack = pureBlack,
                        variant = LiquidGlassVariant.SURFACE,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "Sync with Fando's Music Web",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                            Text(
                                text = "Sign in to load your listening stats, Sound Capsule & Wrapped from Fando's Music Web.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.72f),
                                textAlign = TextAlign.Center,
                            )
                            Button(
                                onClick = { navController.navigate(FANDO_AUTH_ROUTE) },
                                shape = RoundedCornerShape(percent = 50),
                            ) {
                                Text("Sign In to Fando's Music", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Big Total Time Listened + Total Plays Box (matches ListeningStatsView.jsx)
            item(key = "hero_stats") {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(26.dp),
                    hazeState = hazeState,
                    pureBlack = pureBlack,
                    variant = LiquidGlassVariant.SURFACE,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(0xFF2E1A63), Color(0xFF452493)),
                                        ),
                                    ).padding(20.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Total Time Listened",
                                    fontSize = 13.sp,
                                    color = Color.White.copy(alpha = 0.75f),
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = formatDurationWeb(stats.listeningTime),
                                    fontSize = 40.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            StatMiniCounter(
                                value = NumberFormat.getNumberInstance(Locale.US).format(stats.songsPlayed),
                                label = "Total Plays",
                            )
                            StatMiniCounter(
                                value = stats.songs.size.toString(),
                                label = "Unique Songs",
                            )
                            StatMiniCounter(
                                value = stats.artists.size.toString(),
                                label = "Artists",
                            )
                        }
                    }
                }
            }

            // Sound Capsule Entry Card (Liquid Glass)
            item(key = "capsule_entry") {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(24.dp),
                    hazeState = hazeState,
                    pureBlack = pureBlack,
                    variant = LiquidGlassVariant.SURFACE,
                    shadowElevation = 10.dp,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .clickable { showCapsule = true },
                ) {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0xFF7C4DFF)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.play),
                                contentDescription = null,
                                tint = Color.Black,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Your Sound Capsule",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                            )
                            Text(
                                text = "Discover & share your monthly listening habits",
                                fontSize = 13.sp,
                                color = Color.White.copy(alpha = 0.72f),
                            )
                        }
                        Icon(
                            painter = painterResource(R.drawable.navigate_next),
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.6f),
                        )
                    }
                }
            }

            // All-Time Wrapped 2026 Entry Card (Liquid Glass Gradient)
            item(key = "wrapped_entry") {
                val wrappedShape = RoundedCornerShape(24.dp)
                LiquidGlassSurface(
                    shape = wrappedShape,
                    hazeState = hazeState,
                    pureBlack = pureBlack,
                    variant = LiquidGlassVariant.SURFACE,
                    shadowElevation = 12.dp,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(wrappedShape)
                            .clickable { showWrappedModal = true },
                ) {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            Color(0xFFFF4B3E).copy(alpha = 0.30f),
                                            Color(0xFFA855F7).copy(alpha = 0.32f),
                                        ),
                                    ),
                                ).padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.White),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.auto_awesome),
                                contentDescription = null,
                                tint = Color(0xFFFF4B3E),
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "All-Time Wrapped ${LocalDate.now().year}",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                            )
                            Text(
                                text = "Generate your shareable overall stats card",
                                fontSize = 13.sp,
                                color = Color.White.copy(alpha = 0.88f),
                            )
                        }
                        Icon(
                            painter = painterResource(R.drawable.navigate_next),
                            contentDescription = null,
                            tint = Color.White,
                        )
                    }
                }
            }

            // Artist Breakdown Donut Chart
            item(key = "artist_breakdown") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Artist breakdown",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                        Text(
                            text = "${topArtists.size}",
                            fontSize = 14.sp,
                            color = Color.White.copy(alpha = 0.55f),
                        )
                    }

                    LiquidGlassSurface(
                        shape = RoundedCornerShape(24.dp),
                        hazeState = hazeState,
                        pureBlack = pureBlack,
                        variant = LiquidGlassVariant.SURFACE,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(22.dp),
                        ) {
                            val totalArtistPlays = topArtists.sumOf { it.second }.coerceAtLeast(1)
                            Canvas(modifier = Modifier.size(116.dp)) {
                                val strokeWidth = 28.dp.toPx()
                                val inset = strokeWidth / 2f
                                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                                if (topArtists.isEmpty()) {
                                    drawArc(
                                        color = Color(0xFF33333A),
                                        startAngle = 0f,
                                        sweepAngle = 360f,
                                        useCenter = false,
                                        topLeft = Offset(inset, inset),
                                        size = arcSize,
                                        style = Stroke(width = strokeWidth),
                                    )
                                } else {
                                    var startAngle = -90f
                                    topArtists.forEachIndexed { idx, (_, count) ->
                                        val sweep = (count.toFloat() / totalArtistPlays) * 360f
                                        drawArc(
                                            color = DonutPalette[idx % DonutPalette.size],
                                            startAngle = startAngle,
                                            sweepAngle = sweep,
                                            useCenter = false,
                                            topLeft = Offset(inset, inset),
                                            size = arcSize,
                                            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
                                        )
                                        startAngle += sweep
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (topArtists.isEmpty()) {
                                    Text(
                                        text = "Start listening to build your breakdown",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.6f),
                                    )
                                } else {
                                    topArtists.forEachIndexed { idx, (name, count) ->
                                        val pct = ((count.toFloat() / totalArtistPlays) * 100f).toInt()
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                Box(
                                                    modifier =
                                                        Modifier
                                                            .size(8.dp)
                                                            .clip(CircleShape)
                                                            .background(DonutPalette[idx % DonutPalette.size]),
                                                )
                                                Text(
                                                    text = name,
                                                    fontSize = 13.sp,
                                                    color = Color.White,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            Text(
                                                text = "$pct%",
                                                fontSize = 12.sp,
                                                color = Color.White.copy(alpha = 0.6f),
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = formatDurationWeb(stats.listeningTime),
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF7C4DFF),
                                )
                                Text(
                                    text = "Total Time Listened",
                                    fontSize = 11.sp,
                                    color = Color.White.copy(alpha = 0.55f),
                                )
                            }
                        }
                    }
                }
            }

            // Favourite Artist & Favourite Song Cards
            item(key = "favourites") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(20.dp),
                        hazeState = hazeState,
                        pureBlack = pureBlack,
                        variant = LiquidGlassVariant.SURFACE,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Box(
                                modifier =
                                    Modifier
                                        .size(60.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF282832)),
                            ) {
                                if (!topArtistImage.isNullOrBlank()) {
                                    AsyncImage(
                                        model = topArtistImage,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Image(
                                        painter = painterResource(R.drawable.fandos_logo_glass),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Your Favourite Artist",
                                    fontSize = 12.sp,
                                    color = Color.White.copy(alpha = 0.6f),
                                )
                                Text(
                                    text = topArtistName,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "$topArtistPlays ${if (topArtistPlays == 1) "play" else "plays"}",
                                    fontSize = 12.sp,
                                    color = Color.White.copy(alpha = 0.6f),
                                )
                            }
                        }
                    }

                    if (topSong != null) {
                        LiquidGlassSurface(
                            shape = RoundedCornerShape(20.dp),
                            hazeState = hazeState,
                            pureBlack = pureBlack,
                            variant = LiquidGlassVariant.SURFACE,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Box(
                                    modifier =
                                        Modifier
                                            .size(60.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0xFF282832)),
                                ) {
                                    if (topSong.thumbnail.isNotBlank()) {
                                        AsyncImage(
                                            model = topSong.thumbnail,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        Image(
                                            painter = painterResource(R.drawable.fandos_logo_glass),
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Your Favourite Song",
                                        fontSize = 12.sp,
                                        color = Color.White.copy(alpha = 0.6f),
                                    )
                                    Text(
                                        text = topSong.title,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${topSong.count} ${if (topSong.count == 1) "time" else "times"}",
                                        fontSize = 12.sp,
                                        color = Color.White.copy(alpha = 0.6f),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Listening Patterns (Day + Hour bar charts)
            item(key = "patterns") {
                val days = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
                val byDay = stats.listeningByDay
                val maxDay = (byDay.maxOrNull() ?: 0).coerceAtLeast(1)

                val byHour = stats.listeningByHour
                val maxHour = (byHour.maxOrNull() ?: 0).coerceAtLeast(1)
                val peakHourIdx = byHour.indices.maxByOrNull { byHour[it] } ?: 0
                val peakHourLabel =
                    when {
                        peakHourIdx == 0 -> "12AM"
                        peakHourIdx < 12 -> "${peakHourIdx}AM"
                        peakHourIdx == 12 -> "12PM"
                        else -> "${peakHourIdx - 12}PM"
                    }

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Listening patterns",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )

                    // By Day
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(24.dp),
                        hazeState = hazeState,
                        pureBlack = pureBlack,
                        variant = LiquidGlassVariant.SURFACE,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            Text(
                                text = "Listening by Day",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF26C6DA),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth().height(110.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Bottom,
                            ) {
                                days.forEachIndexed { idx, label ->
                                    val count = byDay.getOrElse(idx) { 0 }
                                    val frac = (count.toFloat() / maxDay).coerceIn(0f, 1f)
                                    val isPeak = count > 0 && count == maxDay
                                    Column(
                                        modifier = Modifier.weight(1f).fillMaxHeight(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Bottom,
                                    ) {
                                        Box(
                                            modifier =
                                                Modifier
                                                    .fillMaxWidth()
                                                    .weight(1f),
                                            contentAlignment = Alignment.BottomCenter,
                                        ) {
                                            if (count > 0) {
                                                Box(
                                                    modifier =
                                                        Modifier
                                                            .fillMaxWidth()
                                                            .fillMaxHeight(frac.coerceAtLeast(0.08f))
                                                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                                            .background(
                                                                if (isPeak) Color(0xFF00ACC1) else Color(0xFF26C6DA).copy(alpha = 0.65f),
                                                            ),
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = label,
                                            fontSize = 11.sp,
                                            color = if (isPeak) Color.White else Color.White.copy(alpha = 0.55f),
                                            fontWeight = if (isPeak) FontWeight.Bold else FontWeight.Normal,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // By Hour
                    LiquidGlassSurface(
                        shape = RoundedCornerShape(24.dp),
                        hazeState = hazeState,
                        pureBlack = pureBlack,
                        variant = LiquidGlassVariant.SURFACE,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Listening by Hour",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFFA855F7),
                                )
                                Text(
                                    text = "Peak: $peakHourLabel",
                                    fontSize = 12.sp,
                                    color = Color.White.copy(alpha = 0.72f),
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().height(84.dp),
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                verticalAlignment = Alignment.Bottom,
                            ) {
                                (0 until 24).forEach { hr ->
                                    val count = byHour.getOrElse(hr) { 0 }
                                    val frac = (count.toFloat() / maxHour).coerceIn(0f, 1f)
                                    Box(
                                        modifier =
                                            Modifier
                                                .weight(1f)
                                                .fillMaxHeight(if (count > 0) frac.coerceAtLeast(0.08f) else 0.04f)
                                                .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                                .background(
                                                    if (count > 0 && hr == peakHourIdx) {
                                                        Color(0xFFA855F7)
                                                    } else if (count > 0) {
                                                        Color(0xFF7C4DFF).copy(alpha = 0.55f)
                                                    } else {
                                                        Color.White.copy(alpha = 0.08f)
                                                    },
                                                ),
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                listOf("12AM", "6AM", "12PM", "6PM", "11PM").forEach { mark ->
                                    Text(
                                        text = mark,
                                        fontSize = 10.sp,
                                        color = Color.White.copy(alpha = 0.5f),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showWrappedModal) {
        FandoWrappedShareDialog(
            initialData =
                WrappedShareData(
                    minutesListened = stats.listeningTime / 60L,
                    totalPlays = stats.songsPlayed,
                    topArtistImage = topArtistImage,
                    topArtists = topArtists,
                    topSongs = topSongs,
                ),
            isOwner = isOwner,
            onDismiss = { showWrappedModal = false },
        )
    }
}

private sealed interface CapsuleDrillDown {
    val monthName: String

    data class Artists(
        override val monthName: String,
        val items: List<Pair<String, Int>>,
    ) : CapsuleDrillDown

    data class Songs(
        override val monthName: String,
        val items: List<FandoStatSong>,
    ) : CapsuleDrillDown
}

@Composable
private fun FandoSoundCapsuleView(
    stats: FandoListeningStats,
    onBack: () -> Unit,
) {
    val hazeState = rememberHazeState()
    val pureBlack = LocalGlassPureBlack.current

    val sortedMonths =
        remember(stats) {
            val active =
                stats.monthly.entries
                    .filter { it.value.listeningTime > 0L }
                    .sortedByDescending { it.key }
                    .map { it.value }
            if (active.isNotEmpty()) {
                active
            } else {
                val now = LocalDate.now()
                val key = String.format(Locale.US, "%04d-%02d", now.year, now.monthValue)
                listOf(FandoMonthlyStats(monthKey = key))
            }
        }

    var selectedDrillDown by remember { mutableStateOf<CapsuleDrillDown?>(null) }
    var activeShareData by remember { mutableStateOf<SoundCapsuleShareData?>(null) }

    val featuredArt =
        remember(stats) {
            stats.topArtistThumbnail(stats.topArtists(1).firstOrNull()?.first)
        }

    Box(modifier = Modifier.fillMaxSize()) {
        FandoStatsRefractiveBackdrop(
            topArtistImage = featuredArt,
            pureBlack = pureBlack,
            modifier = Modifier.hazeSource(state = hazeState),
        )
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(
                        LocalPlayerAwareWindowInsets.current.only(
                            WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
                        ),
                    ),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            item(key = "capsule_header") {
                Row(
                    modifier = Modifier.fillMaxWidth().systemBarsPadding().padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    LiquidGlassCircleButton(
                        onClick = onBack,
                        size = 44.dp,
                        hazeState = hazeState,
                        pureBlack = pureBlack,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.arrow_back),
                            contentDescription = "Back",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Text(
                        text = "Your Sound Capsule",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                    )
                }
            }

            items(items = sortedMonths, key = { it.monthKey }) { monthStats ->
                val parts = monthStats.monthKey.split("-")
                val year = parts.getOrNull(0)?.toIntOrNull() ?: LocalDate.now().year
                val monthNum = (parts.getOrNull(1)?.toIntOrNull() ?: LocalDate.now().monthValue).coerceIn(1, 12)
                val monthName = Month.of(monthNum).getDisplayName(TextStyle.FULL, Locale.US)
                val minutes = monthStats.listeningTime / 60L

                val sortedArtists =
                    remember(monthStats) {
                        monthStats.artists.entries
                            .sortedByDescending { it.value }
                            .map { it.key to it.value }
                    }
                val sortedSongs =
                    remember(monthStats) {
                        monthStats.songs.values.sortedByDescending { it.count }
                    }
                val topArtistName = sortedArtists.firstOrNull()?.first
                val topArtistImage =
                    remember(monthStats, topArtistName) {
                        if (topArtistName == null) {
                            null
                        } else {
                            monthStats.songs.values
                                .firstOrNull { it.artist.equals(topArtistName, ignoreCase = true) && it.thumbnail.isNotBlank() }
                                ?.thumbnail
                        }
                    }
                val topSong = sortedSongs.firstOrNull()

                LiquidGlassSurface(
                    shape = RoundedCornerShape(26.dp),
                    hazeState = hazeState,
                    pureBlack = pureBlack,
                    variant = LiquidGlassVariant.SURFACE,
                    shadowElevation = 12.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // Month Header
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            Text(
                                text = "$monthName ",
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                            )
                            Text(
                                text = "$year",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White.copy(alpha = 0.35f),
                            )
                        }

                        // Row 1: Time Listened (Green #1DB954 matching SoundCapsule.jsx)
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color(0xFF242428).copy(alpha = 0.82f))
                                    .padding(18.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Time listened",
                                    fontSize = 13.sp,
                                    color = Color.White.copy(alpha = 0.7f),
                                )
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(
                                        text = NumberFormat.getNumberInstance(Locale.US).format(minutes),
                                        fontSize = 36.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF1DB954),
                                    )
                                    Text(
                                        text = " minutes",
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF1DB954),
                                        modifier = Modifier.padding(bottom = 3.dp),
                                    )
                                }
                            }
                        }

                        // Row 2: Top Artist (Blue #3B82F6) & Top Song (Yellow #EAB308)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            // Top Artist
                            Column(
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(Color(0xFF242428).copy(alpha = 0.82f))
                                        .clickable(enabled = sortedArtists.isNotEmpty()) {
                                            selectedDrillDown = CapsuleDrillDown.Artists(monthName, sortedArtists)
                                        }.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "Top artist",
                                        fontSize = 12.sp,
                                        color = Color.White.copy(alpha = 0.7f),
                                    )
                                    Text(">", fontSize = 12.sp, color = Color.White.copy(alpha = 0.3f))
                                }
                                Text(
                                    text = topArtistName ?: "-",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF3B82F6),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Box(
                                    modifier =
                                        Modifier
                                            .size(68.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF33333A)),
                                ) {
                                    if (!topArtistImage.isNullOrBlank()) {
                                        AsyncImage(
                                            model = topArtistImage,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        Image(
                                            painter = painterResource(R.drawable.fandos_logo_glass),
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }
                            }

                            // Top Song
                            Column(
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(Color(0xFF242428).copy(alpha = 0.82f))
                                        .clickable(enabled = sortedSongs.isNotEmpty()) {
                                            selectedDrillDown = CapsuleDrillDown.Songs(monthName, sortedSongs)
                                        }.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "Top song",
                                        fontSize = 12.sp,
                                        color = Color.White.copy(alpha = 0.7f),
                                    )
                                    Text(">", fontSize = 12.sp, color = Color.White.copy(alpha = 0.3f))
                                }
                                Text(
                                    text = topSong?.title ?: "-",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFEAB308),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Box(
                                    modifier =
                                        Modifier
                                            .size(68.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0xFF33333A)),
                                ) {
                                    if (!topSong?.thumbnail.isNullOrBlank()) {
                                        AsyncImage(
                                            model = topSong?.thumbnail,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        Image(
                                            painter = painterResource(R.drawable.fandos_logo_glass),
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }
                            }
                        }

                        // Share Capsule Button
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            Button(
                                onClick = {
                                    activeShareData =
                                        SoundCapsuleShareData(
                                            monthName = monthName,
                                            year = year,
                                            minutesListened = minutes,
                                            topArtistImage = topArtistImage,
                                            topArtists = sortedArtists.take(5),
                                            topSongs = sortedSongs.take(5),
                                        )
                                },
                                shape = RoundedCornerShape(percent = 50),
                                colors =
                                    ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF7C4DFF),
                                        contentColor = Color.White,
                                    ),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.share),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Share Capsule", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    // Drill-down Top 7 Modal
    selectedDrillDown?.let { detail ->
        CapsuleDrillDownDialog(
            detail = detail,
            onDismiss = { selectedDrillDown = null },
        )
    }

    // Share Capsule Modal
    activeShareData?.let { shareData ->
        FandoCapsuleShareDialog(
            data = shareData,
            onDismiss = { activeShareData = null },
        )
    }
}

@Composable
private fun CapsuleDrillDownDialog(
    detail: CapsuleDrillDown,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.86f))
                    .systemBarsPadding()
                    .padding(20.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text =
                            if (detail is CapsuleDrillDown.Artists) {
                                "Top Artists - ${detail.monthName}"
                            } else {
                                "Top Songs - ${detail.monthName}"
                            },
                        fontSize = 21.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                    )
                    TextButton(onClick = onDismiss) {
                        Text("Close", color = Color.White)
                    }
                }

                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    when (detail) {
                        is CapsuleDrillDown.Artists -> {
                            detail.items.take(7).forEachIndexed { idx, (name, count) ->
                                Row(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(Color.White.copy(alpha = 0.08f))
                                            .padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "${idx + 1}. $name",
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "$count ${if (count == 1) "play" else "plays"}",
                                        color = Color.White.copy(alpha = 0.55f),
                                        fontSize = 13.sp,
                                    )
                                }
                            }
                        }

                        is CapsuleDrillDown.Songs -> {
                            detail.items.take(7).forEachIndexed { idx, song ->
                                Row(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(Color.White.copy(alpha = 0.08f))
                                            .padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "${idx + 1}",
                                        color = Color.White.copy(alpha = 0.5f),
                                        fontWeight = FontWeight.Bold,
                                    )
                                    AsyncImage(
                                        model = song.thumbnail.ifBlank { R.drawable.fandos_logo_glass },
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = song.title,
                                            color = Color.White,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = song.artist,
                                            color = Color.White.copy(alpha = 0.55f),
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Text(
                                        text = "${song.count} ${if (song.count == 1) "play" else "plays"}",
                                        color = Color.White.copy(alpha = 0.55f),
                                        fontSize = 12.sp,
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

@Composable
private fun FandoCapsuleShareDialog(
    data: SoundCapsuleShareData,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isGenerating by remember { mutableStateOf(true) }

    LaunchedEffect(data) {
        isGenerating = true
        bitmap = FandoShareCardGenerators.generateSoundCapsuleBitmap(context, data)
        isGenerating = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.88f))
                    .systemBarsPadding()
                    .padding(20.dp),
        ) {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.TopEnd),
            ) {
                Text("Close", color = Color.White, fontWeight = FontWeight.Bold)
            }

            if (isGenerating || bitmap == null) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(color = Color(0xFF7C4DFF))
                    Text("Creating your Sound Capsule card...", color = Color.White)
                }
            } else {
                val activeBitmap = bitmap!!
                Column(
                    modifier =
                        Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth()
                            .padding(top = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    Image(
                        bitmap = activeBitmap.asImageBitmap(),
                        contentDescription = "Sound Capsule Share Card",
                        contentScale = ContentScale.Fit,
                        modifier =
                            Modifier
                                .weight(1f, fill = false)
                                .aspectRatio(9f / 16f)
                                .clip(RoundedCornerShape(24.dp))
                                .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(24.dp)),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    FandoShareCardGenerators
                                        .saveBitmapToGallery(
                                            context = context,
                                            bitmap = activeBitmap,
                                            displayName = "SoundCapsule-${data.monthName}-${data.year}",
                                        ).onSuccess {
                                            Toast.makeText(context, "Saved to Pictures/Fando's Music!", Toast.LENGTH_SHORT).show()
                                        }.onFailure {
                                            Toast.makeText(context, "Save failed: ${it.message}", Toast.LENGTH_SHORT).show()
                                        }
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f).height(52.dp),
                        ) {
                            Icon(painterResource(R.drawable.download), null, modifier = Modifier.size(18.dp), tint = Color.White)
                            Spacer(Modifier.width(8.dp))
                            Text("Save", color = Color.White, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = {
                                scope.launch {
                                    FandoShareCardGenerators
                                        .createShareIntent(
                                            context = context,
                                            bitmap = activeBitmap,
                                            fileName = "SoundCapsule-${data.monthName}-${data.year}",
                                            title = "My ${data.monthName} Sound Capsule",
                                            text = "Here is my listening stats for ${data.monthName} ${data.year} on Fando's Music!",
                                        ).onSuccess { intent ->
                                            context.startActivity(intent)
                                        }.onFailure {
                                            Toast.makeText(context, "Share failed: ${it.message}", Toast.LENGTH_SHORT).show()
                                        }
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C4DFF)),
                            modifier = Modifier.weight(1f).height(52.dp),
                        ) {
                            Icon(painterResource(R.drawable.share), null, modifier = Modifier.size(18.dp), tint = Color.White)
                            Spacer(Modifier.width(8.dp))
                            Text("Share", color = Color.White, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FandoWrappedShareDialog(
    initialData: WrappedShareData,
    isOwner: Boolean,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTheme by remember { mutableStateOf(WrappedThemeOptions.first()) }
    var activeTab by rememberSaveable { mutableStateOf("preview") } // "preview" | "customize"

    // Editable state for Owner Customize tab (mirrors WrappedShareModal.jsx)
    var minutesInput by rememberSaveable { mutableStateOf(initialData.minutesListened.toString()) }
    var playsInput by rememberSaveable { mutableStateOf(initialData.totalPlays.toString()) }
    var artistInputs by remember {
        mutableStateOf(
            List(5) { idx ->
                initialData.topArtists.getOrNull(idx)?.first ?: "Artist ${idx + 1}"
            },
        )
    }
    var songInputs by remember {
        mutableStateOf(
            List(5) { idx ->
                initialData.topSongs.getOrNull(idx)?.title ?: "Song ${idx + 1}"
            },
        )
    }

    val effectiveData =
        remember(initialData, minutesInput, playsInput, artistInputs, songInputs, isOwner) {
            if (!isOwner) {
                initialData
            } else {
                initialData.copy(
                    minutesListened = minutesInput.toLongOrNull() ?: initialData.minutesListened,
                    totalPlays = playsInput.toIntOrNull() ?: initialData.totalPlays,
                    topArtists = artistInputs.mapIndexed { idx, name -> name to (5 - idx) },
                    topSongs =
                        songInputs.mapIndexed { idx, title ->
                            val orig = initialData.topSongs.getOrNull(idx)
                            FandoStatSong(
                                id = orig?.id ?: "custom_$idx",
                                title = title,
                                artist = orig?.artist ?: artistInputs.getOrElse(idx) { "" },
                                thumbnail = orig?.thumbnail.orEmpty(),
                                count = orig?.count ?: (5 - idx),
                            )
                        },
                )
            }
        }

    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isGenerating by remember { mutableStateOf(true) }

    LaunchedEffect(selectedTheme, effectiveData) {
        isGenerating = true
        delay(180)
        bitmap = FandoShareCardGenerators.generateWrappedBitmap(context, effectiveData, selectedTheme)
        isGenerating = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.90f))
                    .systemBarsPadding()
                    .padding(18.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Top Bar with Owner Preview/Customize Pill + Close
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isOwner) {
                        Row(
                            modifier =
                                Modifier
                                    .clip(RoundedCornerShape(percent = 50))
                                    .background(Color.White.copy(alpha = 0.10f))
                                    .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(percent = 50))
                                    .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            listOf("preview" to "Preview", "customize" to "Customize").forEach { (tabId, label) ->
                                val active = activeTab == tabId
                                Box(
                                    modifier =
                                        Modifier
                                            .clip(RoundedCornerShape(percent = 50))
                                            .background(if (active) Color(0xFF7C4DFF) else Color.Transparent)
                                            .clickable { activeTab = tabId }
                                            .padding(horizontal = 16.dp, vertical = 8.dp),
                                ) {
                                    Text(
                                        text = label,
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "Fando's Music Wrapped ${effectiveData.year}",
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 17.sp,
                        )
                    }

                    TextButton(onClick = onDismiss) {
                        Text("Close", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }

                if (activeTab == "customize" && isOwner) {
                    // Owner Customize Tab
                    Column(
                        modifier =
                            Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Customize Wrapped Stats", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            TextButton(
                                onClick = {
                                    minutesInput = initialData.minutesListened.toString()
                                    playsInput = initialData.totalPlays.toString()
                                    artistInputs = List(5) { idx -> initialData.topArtists.getOrNull(idx)?.first ?: "Artist ${idx + 1}" }
                                    songInputs = List(5) { idx -> initialData.topSongs.getOrNull(idx)?.title ?: "Song ${idx + 1}" }
                                },
                            ) {
                                Text("Reset", color = Color(0xFFA855F7))
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = minutesInput,
                                onValueChange = { minutesInput = it.filter(Char::isDigit) },
                                label = { Text("Minutes Listened") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = playsInput,
                                onValueChange = { playsInput = it.filter(Char::isDigit) },
                                label = { Text("Total Plays") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                            )
                        }

                        Text("Top 5 Artists", color = Color.White.copy(alpha = 0.8f), fontWeight = FontWeight.SemiBold)
                        artistInputs.forEachIndexed { idx, value ->
                            OutlinedTextField(
                                value = value,
                                onValueChange = { next ->
                                    artistInputs = artistInputs.toMutableList().also { it[idx] = next }
                                },
                                label = { Text("Artist #${idx + 1}") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        Text("Top 5 Songs", color = Color.White.copy(alpha = 0.8f), fontWeight = FontWeight.SemiBold)
                        songInputs.forEachIndexed { idx, value ->
                            OutlinedTextField(
                                value = value,
                                onValueChange = { next ->
                                    songInputs = songInputs.toMutableList().also { it[idx] = next }
                                },
                                label = { Text("Song #${idx + 1}") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        FilledTonalButton(
                            onClick = { activeTab = "preview" },
                            shape = RoundedCornerShape(percent = 50),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Text("Apply & Preview Card", fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    // Preview Tab
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isGenerating || bitmap == null) {
                            CircularProgressIndicator(color = Color(0xFF7C4DFF))
                        } else {
                            Image(
                                bitmap = bitmap!!.asImageBitmap(),
                                contentDescription = "Wrapped Share Card",
                                contentScale = ContentScale.Fit,
                                modifier =
                                    Modifier
                                        .fillMaxHeight()
                                        .aspectRatio(9f / 16f)
                                        .clip(RoundedCornerShape(24.dp))
                                        .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(24.dp)),
                            )
                        }
                    }

                    // 6 Theme Color Dots (matching WrappedShareModal.jsx)
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        WrappedThemeOptions.forEach { option ->
                            val isSelected = option.id == selectedTheme.id
                            Box(
                                modifier =
                                    Modifier
                                        .size(if (isSelected) 38.dp else 32.dp)
                                        .clip(CircleShape)
                                        .background(Color(option.colorInt))
                                        .border(
                                            width = if (isSelected) 3.dp else 1.dp,
                                            color = if (isSelected) Color.White else Color.White.copy(alpha = 0.35f),
                                            shape = CircleShape,
                                        ).clickable { selectedTheme = option },
                            )
                        }
                    }

                    // Save & Share Action Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                val bmp = bitmap ?: return@OutlinedButton
                                scope.launch {
                                    FandoShareCardGenerators
                                        .saveBitmapToGallery(
                                            context = context,
                                            bitmap = bmp,
                                            displayName = "Wrapped-${effectiveData.year}",
                                        ).onSuccess {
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
                            Icon(painterResource(R.drawable.download), null, modifier = Modifier.size(18.dp), tint = Color.White)
                            Spacer(Modifier.width(8.dp))
                            Text("Save", color = Color.White, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = {
                                val bmp = bitmap ?: return@Button
                                scope.launch {
                                    FandoShareCardGenerators
                                        .createShareIntent(
                                            context = context,
                                            bitmap = bmp,
                                            fileName = "Wrapped-${effectiveData.year}",
                                            title = "My All-Time Fando's Music Wrapped ${effectiveData.year}",
                                            text = "Here is my all-time listening stats on Fando's Music!",
                                        ).onSuccess { intent ->
                                            context.startActivity(intent)
                                        }.onFailure {
                                            Toast.makeText(context, "Share failed: ${it.message}", Toast.LENGTH_SHORT).show()
                                        }
                                }
                            },
                            enabled = bitmap != null,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C4DFF)),
                            modifier = Modifier.weight(1f).height(52.dp),
                        ) {
                            Icon(painterResource(R.drawable.share), null, modifier = Modifier.size(18.dp), tint = Color.White)
                            Spacer(Modifier.width(8.dp))
                            Text("Share", color = Color.White, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatMiniCounter(
    value: String,
    label: String,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
        )
        Text(
            text = label,
            fontSize = 11.sp,
            color = Color.White.copy(alpha = 0.6f),
        )
    }
}

private fun formatDurationWeb(seconds: Long): String {
    if (seconds <= 0L) return "00:00"
    val h = seconds / 3600L
    val m = (seconds % 3600L) / 60L
    val s = seconds % 60L
    return if (h > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%02d:%02d", m, s)
    }
}
