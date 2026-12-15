/*
 * Fando's Music — Blend Hub Screen
 * Entry screen to create a new Blend, join via invite code/link, and view active Blends (up to 5 participants).
 */

package com.fandos.music.ui.screens.blend

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.fandos.music.LocalPlayerAwareWindowInsets
import com.fandos.music.R
import com.fandos.music.blend.BlendConstants
import com.fandos.music.blend.BlendCoverArt
import com.fandos.music.blend.BlendLink
import com.fandos.music.blend.BlendParticipant
import com.fandos.music.blend.BlendPlaylist
import com.fandos.music.ui.screens.FANDO_AUTH_ROUTE

const val BLEND_HUB_ROUTE = "blend"
const val BLEND_DETAIL_ROUTE_PREFIX = "blend_detail"

fun blendDetailRoute(
    code: String,
    openStory: Boolean = false,
): String = if (openStory) "$BLEND_DETAIL_ROUTE_PREFIX/$code?story=true" else "$BLEND_DETAIL_ROUTE_PREFIX/$code"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BlendHubScreen(
    navController: NavController,
    initialJoinCode: String? = null,
    viewModel: BlendViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val session by viewModel.session.collectAsStateWithLifecycle()
    val blends by viewModel.blends.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var showJoinDialog by remember { mutableStateOf(false) }
    var showCreateInvite by remember { mutableStateOf(false) }
    var previewCodeInput by remember { mutableStateOf<String?>(null) }
    var joinInput by remember { mutableStateOf(initialJoinCode.orEmpty()) }
    var handledInitialCode by remember { mutableStateOf(false) }

    fun shareAppInvite(blend: BlendPlaylist) {
        val shareUrl = BlendLink.appShareUrl(blend.code)
        val text =
            "Yuk gabung ke Fando's Music Blend aku! (${blend.participants.size}/${BlendConstants.MAX_PARTICIPANTS} peserta)\n" +
                "Kode: ${blend.code}\n$shareUrl"
        val intent =
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
        context.startActivity(Intent.createChooser(intent, "Undang ke Blend"))
    }

    fun copyInviteLink(code: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("Blend Invite Link", BlendLink.appShareUrl(code)))
    }

    LaunchedEffect(session?.uid) {
        if (session != null) {
            viewModel.refreshBlendList()
            if (!initialJoinCode.isNullOrBlank() && !handledInitialCode) {
                handledInitialCode = true
                previewCodeInput = initialJoinCode
                viewModel.loadBlendPreview(initialJoinCode)
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is BlendUiEvent.OpenBlend -> {
                    showCreateInvite = false
                    previewCodeInput = null
                    navController.navigate(blendDetailRoute(event.code, openStory = event.openStory)) {
                        launchSingleTop = true
                    }
                }
                is BlendUiEvent.ShareInviteLink -> {
                    shareAppInvite(event.blend)
                }
                is BlendUiEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(event.message)
                }
                else -> Unit
            }
        }
    }

    val bottomPadding =
        LocalPlayerAwareWindowInsets.current
            .only(WindowInsetsSides.Bottom)
            .asPaddingValues()
            .calculateBottomPadding()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Blend", fontWeight = FontWeight.Bold)
                        Text(
                            text = "Gabungkan selera musik (maks. ${BlendConstants.MAX_PARTICIPANTS} orang)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            when {
                                showCreateInvite -> {
                                    showCreateInvite = false
                                    viewModel.clearCreatedInvite()
                                }
                                previewCodeInput != null -> {
                                    previewCodeInput = null
                                    viewModel.clearPreview()
                                }
                                else -> navController.navigateUp()
                            }
                        },
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.arrow_back),
                            contentDescription = "Kembali",
                        )
                    }
                },
                actions = {
                    if (session != null) {
                        IconButton(
                            onClick = { viewModel.refreshBlendList() },
                            enabled = !uiState.isLoadingList,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.replay),
                                contentDescription = "Segarkan",
                            )
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        if (session == null) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                ElevatedCard(
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.auto_awesome),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp),
                        )
                        Text(
                            text = "Login untuk Membuat Blend",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Masuk dengan akun Fando's Music untuk menggabungkan selera musik, melihat Taste Match, dan berbagi Blend Story bersama hingga ${BlendConstants.MAX_PARTICIPANTS} teman.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = { navController.navigate(FANDO_AUTH_ROUTE) },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Masuk ke Fando's Music")
                        }
                    }
                }
            }
        } else if (showCreateInvite) {
            val selfParticipant =
                BlendParticipant(
                    uid = session!!.uid,
                    email = session!!.email,
                    nickname = session!!.nickname.ifBlank { session!!.email.substringBefore('@') },
                    avatarUrl = session!!.avatarUrl,
                )
            val createdBlend = uiState.createdInviteBlend
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(30.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        Color(0xFF1F123A),
                                        Color(0xFF0E0E18),
                                    ),
                                ),
                            ).border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(30.dp))
                            .padding(horizontal = 24.dp, vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // Liquid Glass Venn Interlock: User Avatar + Frosted (+)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .size(106.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(Color(0xFF7C4DFF), Color(0xFFEC4899))))
                                    .padding(4.dp),
                        ) {
                            BlendParticipantAvatar(
                                participant = selfParticipant,
                                size = 98.dp,
                                borderColor = Color(0xFF0E0E18),
                                borderWidth = 2.dp,
                            )
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier =
                                Modifier
                                    .offset(x = (-22).dp)
                                    .size(106.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.1f))
                                    .border(2.dp, Color.White.copy(alpha = 0.36f), CircleShape),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.add),
                                contentDescription = "Undang teman",
                                tint = Color.White,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                    }

                    Text(
                        text = "Undang Teman",
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                    )
                    Text(
                        text = "Ajak temanmu untuk membuat Blend — playlist otomatis yang mencocokkan selera musik kalian.",
                        color = Color.White.copy(alpha = 0.8f),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "Catatan: Kamu bisa mengundang hingga ${BlendConstants.MAX_PARTICIPANTS} orang. Peserta lain akan melihat foto profil dan nama akunmu.",
                        color = Color.White.copy(alpha = 0.6f),
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                    )

                    if (createdBlend != null) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White.copy(alpha = 0.08f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "KODE UNDANGAN: ${createdBlend.code}",
                                    color = Color(0xFFC4B5FD),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.2.sp,
                                )
                                Text(
                                    text = BlendLink.appShareUrl(createdBlend.code),
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = { viewModel.createBlend() },
                            enabled = !uiState.isBusy,
                            shape = RoundedCornerShape(50),
                            colors =
                                ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF7C4DFF),
                                    contentColor = Color.White,
                                ),
                            modifier = Modifier.weight(1f).height(48.dp),
                        ) {
                            if (uiState.isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White,
                                )
                            } else {
                                Icon(painterResource(R.drawable.share), contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (createdBlend != null) "Bagikan Link" else "Undang", fontWeight = FontWeight.Bold)
                            }
                        }
                        if (createdBlend != null) {
                            OutlinedButton(
                                onClick = { copyInviteLink(createdBlend.code) },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.height(48.dp),
                            ) {
                                Icon(painterResource(R.drawable.copy), contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Salin")
                            }
                        }
                    }
                }
            }
        } else if (previewCodeInput != null) {
            val preview = uiState.previewBlend
            val participants = preview?.participants.orEmpty()
            val leadParticipant =
                participants.firstOrNull()
                    ?: BlendParticipant(uid = "host", email = "", nickname = "Teman")
            val selfParticipant =
                BlendParticipant(
                    uid = session!!.uid,
                    email = session!!.email,
                    nickname = session!!.nickname.ifBlank { session!!.email.substringBefore('@') },
                    avatarUrl = session!!.avatarUrl,
                )
            val isAlreadyMember = participants.any { it.uid == session!!.uid }
            val isFull = participants.size >= BlendConstants.MAX_PARTICIPANTS

            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(30.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        Color(0xFF1F123A),
                                        Color(0xFF0E0E18),
                                    ),
                                ),
                            ).border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(30.dp))
                            .padding(horizontal = 24.dp, vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(
                        text = "YOUR BLEND • ${preview?.code ?: previewCodeInput.orEmpty()}",
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.6.sp,
                    )

                    if (uiState.isLoadingPreview) {
                        CircularProgressIndicator(color = Color(0xFF7C4DFF))
                        Text("Memuat undangan Blend...", color = Color.White.copy(alpha = 0.75f))
                    } else {
                        // Liquid Glass Venn Interlock: Lead Participant + Self
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Box(
                                modifier =
                                    Modifier
                                        .size(102.dp)
                                        .clip(CircleShape)
                                        .background(Brush.linearGradient(listOf(Color(0xFFF472B6), Color(0xFF7C4DFF))))
                                        .padding(4.dp),
                            ) {
                                BlendParticipantAvatar(
                                    participant = leadParticipant,
                                    size = 94.dp,
                                    borderColor = Color(0xFF0E0E18),
                                    borderWidth = 2.dp,
                                )
                            }
                            Box(
                                modifier =
                                    Modifier
                                        .offset(x = (-20).dp)
                                        .size(102.dp)
                                        .clip(CircleShape)
                                        .background(Brush.linearGradient(listOf(Color(0xFF38BDF8), Color(0xFF7C4DFF))))
                                        .padding(4.dp),
                            ) {
                                BlendParticipantAvatar(
                                    participant = selfParticipant,
                                    size = 94.dp,
                                    borderColor = Color(0xFF0E0E18),
                                    borderWidth = 2.dp,
                                )
                            }
                        }

                        if (participants.size > 1) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                BlendParticipantAvatarRow(participants = participants.take(5), avatarSize = 26.dp)
                                Text(
                                    text = "${participants.size}/${BlendConstants.MAX_PARTICIPANTS} peserta",
                                    color = Color.White.copy(alpha = 0.75f),
                                    fontSize = 12.sp,
                                )
                            }
                        }

                        Text(
                            text = if (isAlreadyMember) "Kamu Sudah di Blend Ini!" else if (isFull) "Blend Sudah Penuh" else "Gabung ke Blend Ini!",
                            color = Color.White,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Black,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "Lihat seberapa cocok selera musik kalian, vibe mendengarkan, dan lagu yang mempersatukan kalian.",
                            color = Color.White.copy(alpha = 0.8f),
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "Catatan: Peserta yang terhubung akan melihat foto profil dan nama akunmu. Maksimal ${BlendConstants.MAX_PARTICIPANTS} peserta.",
                            color = Color.White.copy(alpha = 0.6f),
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center,
                        )

                        if (uiState.errorMessage != null) {
                            Text(
                                text = uiState.errorMessage.orEmpty(),
                                color = Color(0xFFFCA5A5),
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center,
                            )
                        }

                        Button(
                            onClick = {
                                val code = preview?.code ?: previewCodeInput.orEmpty()
                                if (isAlreadyMember && preview != null) {
                                    previewCodeInput = null
                                    navController.navigate(blendDetailRoute(preview.code, openStory = preview.isReady)) {
                                        launchSingleTop = true
                                    }
                                } else {
                                    viewModel.joinBlend(code)
                                }
                            },
                            enabled = !uiState.isBusy && (!isFull || isAlreadyMember),
                            shape = RoundedCornerShape(50),
                            colors =
                                ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF7C4DFF),
                                    contentColor = Color.White,
                                ),
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                        ) {
                            if (uiState.isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White,
                                )
                            } else {
                                Text(
                                    text =
                                        when {
                                            isAlreadyMember -> "Buka Blend & Story"
                                            isFull -> "Penuh (${BlendConstants.MAX_PARTICIPANTS}/${BlendConstants.MAX_PARTICIPANTS})"
                                            else -> "Gabung"
                                        },
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }
                    }
                }
            }
        } else {
            val activeBlends = blends.filter { it.isReady }
            val pendingInvites = blends.filterNot { it.isReady }
            LazyColumn(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                contentPadding =
                    PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 12.dp,
                        bottom = bottomPadding + 24.dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Action Hero Card
                item {
                    ElevatedCard(
                        shape = RoundedCornerShape(24.dp),
                        colors =
                            CardDefaults.elevatedCardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.auto_awesome),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = "Buat atau Gabung Blend",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Text(
                                text = "Playlist otomatis yang diperbarui tiap hari berdasarkan selera musik kamu dan hingga ${BlendConstants.MAX_PARTICIPANTS - 1} teman lainnya.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Button(
                                    onClick = {
                                        viewModel.clearCreatedInvite()
                                        showCreateInvite = true
                                    },
                                    enabled = !uiState.isBusy,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    if (uiState.isBusy) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                        )
                                    } else {
                                        Icon(
                                            painter = painterResource(R.drawable.add),
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Buat Blend")
                                }
                                FilledTonalButton(
                                    onClick = { showJoinDialog = true },
                                    enabled = !uiState.isBusy,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.link),
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Gabung Kode")
                                }
                            }
                        }
                    }
                }

                if (uiState.errorMessage != null) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = uiState.errorMessage.orEmpty(),
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                    }
                }

                if (pendingInvites.isNotEmpty()) {
                    item {
                        Text(
                            text = "Undangan Menunggu Teman (${pendingInvites.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    items(pendingInvites, key = { "pending_${it.code}" }) { pending ->
                        ElevatedCard(
                            shape = RoundedCornerShape(18.dp),
                            colors =
                                CardDefaults.elevatedCardColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                BlendParticipantAvatarRow(participants = pending.participants, avatarSize = 30.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Kode ${pending.code}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "1/${BlendConstants.MAX_PARTICIPANTS} peserta • Menunggu teman",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = { copyInviteLink(pending.code) }) {
                                    Icon(painterResource(R.drawable.copy), contentDescription = "Salin Link")
                                }
                                IconButton(onClick = { shareAppInvite(pending) }) {
                                    Icon(painterResource(R.drawable.share), contentDescription = "Bagikan Link")
                                }
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Blend Kamu (${activeBlends.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        if (uiState.isLoadingList) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                            )
                        }
                    }
                }

                if (activeBlends.isEmpty() && !uiState.isLoadingList) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.multi_user),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(36.dp),
                                )
                                Text(
                                    text = "Belum ada Blend",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "Buat Blend baru lalu bagikan kodenya ke teman, atau masukkan kode undangan dari temanmu.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else {
                    items(activeBlends, key = { it.code }) { blend ->
                        BlendListCard(
                            blend = blend,
                            onClick = { navController.navigate(blendDetailRoute(blend.code)) },
                        )
                    }
                }
            }
        }
    }

    if (showJoinDialog) {
        AlertDialog(
            onDismissRequest = { showJoinDialog = false },
            title = { Text("Gabung ke Blend") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Masukkan kode 6 huruf atau tempel link undangan Blend dari temanmu.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = joinInput,
                        onValueChange = { joinInput = it },
                        singleLine = true,
                        label = { Text("Kode atau Link Blend") },
                        placeholder = { Text("Contoh: A7K9M2") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = joinInput.trim()
                        if (trimmed.isNotBlank()) {
                            showJoinDialog = false
                            previewCodeInput = trimmed
                            viewModel.loadBlendPreview(trimmed)
                            joinInput = ""
                        }
                    },
                    enabled = joinInput.isNotBlank(),
                ) {
                    Text("Lihat Undangan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showJoinDialog = false }) {
                    Text("Batal")
                }
            },
        )
    }
}

@Composable
private fun BlendListCard(
    blend: BlendPlaylist,
    onClick: () -> Unit,
) {
    ElevatedCard(
        shape = RoundedCornerShape(20.dp),
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            BlendCoverArt(
                seed = blend.coverSeed,
                participantCount = blend.participants.size,
                compact = true,
                cornerRadius = 14.dp,
                modifier = Modifier.size(74.dp).aspectRatio(1f),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = blend.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BlendParticipantAvatarRow(
                        participants = blend.participants,
                        avatarSize = 22.dp,
                    )
                    Text(
                        text = "${blend.participants.size}/${BlendConstants.MAX_PARTICIPANTS} • ${blend.tracks.size} lagu",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (blend.isReady && blend.insights.tasteMatchPercent > 0) {
                    Text(
                        text = "${blend.insights.tasteMatchPercent}% Taste Match • ${blend.insights.matchLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Text(
                        text = "Kode: ${blend.code} • Menunggu teman bergabung",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
