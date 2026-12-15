/*
 * Fando's Music — Primary Firebase Account Card & Profile Editor for AccountSettings
 */

package com.fandos.music.ui.screens.settings

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fandos.music.R
import com.fandos.music.ui.component.DefaultDialog
import com.fandos.music.ui.component.FandoAvatarImage
import com.fandos.music.ui.component.LiquidGlassSurface
import com.fandos.music.ui.component.LiquidGlassVariant
import com.fandos.music.viewmodels.FandoAuthViewModel
import java.text.DateFormat
import java.util.Date

@Composable
fun FandoPrimaryAccountCard(
    onOpenSignIn: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: FandoAuthViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val session by viewModel.session.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showEditProfileDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(session?.uid) {
        val activeSession = session ?: return@LaunchedEffect
        val staleMs = System.currentTimeMillis() - activeSession.lastSyncEpochMs
        if (activeSession.avatarUrl.isBlank() || staleMs > 5 * 60_000L) {
            viewModel.syncNow()
        }
    }

    LaunchedEffect(uiState.infoMessage) {
        uiState.infoMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearMessages()
        }
    }
    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let { err ->
            Toast.makeText(context, err, Toast.LENGTH_LONG).show()
            viewModel.clearMessages()
        }
    }

    if (showEditProfileDialog && session != null) {
        var nicknameInput by rememberSaveable(session?.nickname) { mutableStateOf(session?.nickname.orEmpty()) }
        var avatarInput by rememberSaveable(session?.avatarUrl) { mutableStateOf(session?.avatarUrl.orEmpty()) }
        DefaultDialog(
            onDismiss = { showEditProfileDialog = false },
            title = { Text("Edit Fando's Music Profile") },
            buttons = {
                TextButton(onClick = { showEditProfileDialog = false }) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        viewModel.updateProfile(nicknameInput, avatarInput)
                        showEditProfileDialog = false
                    },
                ) {
                    Text("Save")
                }
            },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = nicknameInput,
                    onValueChange = { nicknameInput = it },
                    label = { Text("Nickname") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = avatarInput,
                    onValueChange = { avatarInput = it },
                    label = { Text("Avatar URL (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    val cardShape = remember { RoundedCornerShape(28.dp) }
    LiquidGlassSurface(
        shape = cardShape,
        variant = LiquidGlassVariant.OVERLAY,
        shadowElevation = 10.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                FandoAvatarImage(
                    avatarUrl = session?.avatarUrl,
                    contentDescription = "Fando's Music Profile",
                    modifier =
                        Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                    fallback = {
                        Image(
                            painter = painterResource(R.drawable.fandos_logo_glass),
                            contentDescription = "Fando's Music",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    },
                )

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = session?.nickname ?: "Fando's Music Account",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text =
                            session?.email
                                ?: "Sign in with Firebase to sync liked songs, history & profile with Fando's Music Web.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val lastSync = session?.lastSyncEpochMs ?: 0L
                    if (session != null && lastSync > 0L) {
                        val formatted = remember(lastSync) { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(lastSync)) }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Last synced: $formatted",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            if (session == null) {
                Button(
                    onClick = onOpenSignIn,
                    shape = RoundedCornerShape(percent = 50),
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text(
                        text = "Sign In / Register with Fando's Music",
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Button(
                        onClick = { viewModel.syncNow() },
                        enabled = !uiState.isSyncing,
                        shape = RoundedCornerShape(percent = 50),
                        modifier = Modifier.weight(1f),
                    ) {
                        if (uiState.isSyncing) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                        } else {
                            Icon(
                                painter = painterResource(R.drawable.sync),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.size(6.dp))
                            Text("Sync Web")
                        }
                    }

                    FilledTonalButton(
                        onClick = { showEditProfileDialog = true },
                        shape = RoundedCornerShape(percent = 50),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Edit Profile")
                    }
                }

                OutlinedButton(
                    onClick = { viewModel.signOut() },
                    shape = RoundedCornerShape(percent = 50),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.logout),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.size(8.dp))
                    Text("Sign Out")
                }
            }
        }
    }
}
