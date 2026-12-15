/*
 * Fando's Music — Blend Detail Playlist Screen
 * Displays Generative Cover Art, Taste Match Score, Participant Avatars (max 5),
 * Play/Shuffle controls, View Blend Story button, Invite Share Sheet, and
 * Spotify-style Track Avatar Attribution on every track.
 */

package com.fandos.music.ui.screens.blend

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.fandos.music.LocalPlayerAwareWindowInsets
import com.fandos.music.LocalPlayerConnection
import com.fandos.music.R
import com.fandos.music.blend.BlendConstants
import com.fandos.music.blend.BlendCoverArt
import com.fandos.music.blend.BlendLink
import com.fandos.music.blend.BlendParticipant
import com.fandos.music.blend.BlendPlaylist
import com.fandos.music.blend.BlendTrack
import com.fandos.music.blend.BlendTrackReason
import com.fandos.music.extensions.toMediaItem
import com.fandos.music.playback.queues.ListQueue

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BlendDetailScreen(
    code: String,
    navController: NavController,
    initialOpenStory: Boolean = false,
    viewModel: BlendViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val playerConnection = LocalPlayerConnection.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var showStory by remember { mutableStateOf(initialOpenStory) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showLeaveConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(code) {
        viewModel.loadBlendDetail(code, autoDailyRefresh = true)
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is BlendUiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                is BlendUiEvent.LeftBlend -> navController.navigateUp()
                is BlendUiEvent.ShareStoryUri -> {
                    val shareIntent =
                        Intent(Intent.ACTION_SEND).apply {
                            type = "image/png"
                            putExtra(Intent.EXTRA_STREAM, event.uri)
                            putExtra(Intent.EXTRA_TEXT, event.caption)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                    context.startActivity(
                        Intent.createChooser(shareIntent, context.getString(R.string.blend_story_share_chooser)),
                    )
                }
                else -> Unit
            }
        }
    }

    val blend = uiState.activeBlend?.takeIf { it.code.equals(code, ignoreCase = true) }
    val bottomPadding =
        LocalPlayerAwareWindowInsets.current
            .only(WindowInsetsSides.Bottom)
            .asPaddingValues()
            .calculateBottomPadding()

    fun shareInvite(target: BlendPlaylist) {
        val shareUrl = BlendLink.appShareUrl(target.code)
        val text =
            context.getString(
                R.string.blend_invite_share_text,
                target.participants.size,
                BlendConstants.MAX_PARTICIPANTS,
                target.code,
                shareUrl,
            )
        val intent =
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
        context.startActivity(
            Intent.createChooser(intent, context.getString(R.string.blend_invite_share_chooser)),
        )
    }

    fun copyCode(target: BlendPlaylist) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("Blend Code", target.code))
    }

    fun playTracks(
        target: BlendPlaylist,
        startIndex: Int = 0,
        shuffled: Boolean = false,
    ) {
        val list = if (shuffled) target.tracks.shuffled() else target.tracks
        val items = list.map { it.toMediaMetadata().toMediaItem() }
        if (items.isEmpty()) return
        playerConnection?.playQueue(
            ListQueue(
                title = target.title,
                items = items,
                startIndex = startIndex.coerceIn(0, items.lastIndex),
            ),
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = blend?.title ?: stringResource(R.string.blend_title),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.Bold,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { navController.navigateUp() }) {
                        Icon(
                            painter = painterResource(R.drawable.arrow_back),
                            contentDescription = stringResource(R.string.blend_back),
                        )
                    }
                },
                actions = {
                    if (blend != null) {
                        IconButton(
                            onClick = { viewModel.refreshActiveBlend(blend.code) },
                            enabled = !uiState.isBusy,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.replay),
                                contentDescription = stringResource(R.string.blend_detail_refresh),
                            )
                        }
                        Box {
                            IconButton(onClick = { showOverflowMenu = true }) {
                                Icon(
                                    painter = painterResource(R.drawable.more_vert),
                                    contentDescription = stringResource(R.string.blend_more_options),
                                )
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.blend_detail_copy_code, blend.code)) },
                                    leadingIcon = {
                                        Icon(painterResource(R.drawable.copy), contentDescription = null)
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        copyCode(blend)
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.blend_detail_leave)) },
                                    leadingIcon = {
                                        Icon(painterResource(R.drawable.logout), contentDescription = null)
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        showLeaveConfirm = true
                                    },
                                )
                            }
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        if (blend == null) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                if (uiState.isBusy) {
                    CircularProgressIndicator()
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(24.dp),
                    ) {
                        Text(
                            text = uiState.errorMessage ?: stringResource(R.string.blend_detail_not_found),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Button(onClick = { viewModel.loadBlendDetail(code) }) {
                            Text(stringResource(R.string.blend_retry))
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                contentPadding =
                    PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = bottomPadding + 28.dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Hero Cover + Metadata
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        BlendCoverArt(
                            seed = blend.coverSeed,
                            participantCount = blend.participants.size,
                            titleOverlay = blend.title,
                            matchPercentBadge = if (blend.isReady) blend.insights.tasteMatchPercent else null,
                            cornerRadius = 24.dp,
                            modifier =
                                Modifier
                                    .size(216.dp)
                                    .aspectRatio(1f),
                        )

                        // Participants & Taste Match summary
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            BlendParticipantAvatarRow(
                                participants = blend.participants,
                                avatarSize = 30.dp,
                            )
                            Text(
                                text =
                                    stringResource(
                                        R.string.blend_detail_participants_code,
                                        blend.participants.size,
                                        BlendConstants.MAX_PARTICIPANTS,
                                        blend.code,
                                    ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        if (blend.isReady && blend.insights.tasteMatchPercent > 0) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                            ) {
                                Text(
                                    text =
                                        stringResource(
                                            R.string.blend_card_taste_match,
                                            blend.insights.tasteMatchPercent,
                                            blend.insights.matchLabel,
                                        ),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                                )
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = stringResource(R.string.blend_detail_invite_more_hint, BlendConstants.MAX_PARTICIPANTS),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }

                        // Play + Shuffle Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = { playTracks(blend, startIndex = 0, shuffled = false) },
                                enabled = blend.tracks.isNotEmpty(),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.play),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.blend_detail_play))
                            }
                            FilledTonalButton(
                                onClick = { playTracks(blend, startIndex = 0, shuffled = true) },
                                enabled = blend.tracks.isNotEmpty(),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.shuffle),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.blend_detail_shuffle))
                            }
                        }

                        // View Blend Story + Invite Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    // Kick off story audio queue immediately on tap at the chorus position
                                    val firstTrack = pickStorySlideTrack(blend, com.fandos.music.blend.BlendStorySlide.TASTE_MATCH)
                                    val storyTracks =
                                        listOf(
                                            com.fandos.music.blend.BlendStorySlide.TASTE_MATCH,
                                            com.fandos.music.blend.BlendStorySlide.LISTENING_VIBE,
                                            com.fandos.music.blend.BlendStorySlide.SHARED_ARTISTS,
                                            com.fandos.music.blend.BlendStorySlide.SHARED_ANTHEM,
                                        ).mapNotNull { pickStorySlideTrack(blend, it) }
                                            .distinctBy { it.id }
                                    if (firstTrack != null && storyTracks.isNotEmpty()) {
                                        val startIdx = storyTracks.indexOfFirst { it.id == firstTrack.id }.coerceAtLeast(0)
                                        playerConnection?.playQueue(
                                            ListQueue(
                                                title = "${blend.title} • Story",
                                                items = storyTracks.map { it.toMediaMetadata().toMediaItem() },
                                                startIndex = startIdx,
                                                position = chorusStartPositionMs(firstTrack),
                                            ),
                                        )
                                    }
                                    showStory = true
                                },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.auto_awesome),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.blend_detail_story))
                            }
                            OutlinedButton(
                                onClick = { shareInvite(blend) },
                                enabled = !blend.isFull,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.share),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text =
                                        if (blend.isFull) {
                                            stringResource(
                                                R.string.blend_full_badge,
                                                BlendConstants.MAX_PARTICIPANTS,
                                                BlendConstants.MAX_PARTICIPANTS,
                                            )
                                        } else {
                                            stringResource(R.string.blend_invite_button)
                                        },
                                )
                            }
                        }
                    }
                }

                // Track list section header
                item {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp, bottom = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.blend_detail_track_list, blend.tracks.size),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = stringResource(R.string.blend_detail_updated, blend.lastGeneratedDate),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Tracks with Spotify-style Avatar Attribution
                itemsIndexed(
                    items = blend.tracks,
                    key = { idx, track -> "${track.id}_$idx" },
                ) { index, track ->
                    val contributors =
                        track.contributorUids.mapNotNull { uid -> blend.participantByUid(uid) }
                    BlendTrackRow(
                        track = track,
                        contributors = contributors,
                        onClick = { playTracks(blend, startIndex = index, shuffled = false) },
                    )
                }
            }
        }
    }

    if (showStory && blend != null) {
        BlendStoryDialog(
            blend = blend,
            isSharing = uiState.isSharingStory,
            onDismiss = { showStory = false },
            onShareSlide = { slide -> viewModel.shareStorySlide(blend, slide) },
        )
    }

    if (showLeaveConfirm && blend != null) {
        AlertDialog(
            onDismissRequest = { showLeaveConfirm = false },
            title = { Text(stringResource(R.string.blend_detail_leave_title)) },
            text = {
                Text(stringResource(R.string.blend_detail_leave_message, blend.title))
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLeaveConfirm = false
                        viewModel.leaveBlend(blend.code)
                    },
                ) {
                    Text(stringResource(R.string.blend_detail_leave_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showLeaveConfirm = false }) {
                    Text(stringResource(R.string.blend_cancel))
                }
            },
        )
    }
}

@Composable
private fun BlendTrackRow(
    track: BlendTrack,
    contributors: List<BlendParticipant>,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 6.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AsyncImage(
            model = track.thumbnailUrl.ifBlank { null },
            contentDescription = track.title,
            contentScale = ContentScale.Crop,
            modifier =
                Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = track.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                val badgeText =
                    when (track.reason) {
                        BlendTrackReason.SHARED_FAVORITE -> stringResource(R.string.blend_badge_shared)
                        BlendTrackReason.SHARED_ARTIST -> stringResource(R.string.blend_badge_same_artist)
                        BlendTrackReason.SIGNATURE -> null
                    }
                if (badgeText != null) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                        )
                    }
                }
            }
        }
        // Spotify-style Track Attribution Avatars
        BlendTrackAttributionAvatars(
            contributors = contributors,
            avatarSize = 24.dp,
            maxVisible = 3,
        )
    }
}
