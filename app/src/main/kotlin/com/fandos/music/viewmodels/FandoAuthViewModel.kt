/*
 * Fando's Music — Firebase Account ViewModel
 */

package com.fandos.music.viewmodels

import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fandos.music.auth.FandoFirebaseRepository
import com.fandos.music.auth.FandoFirebaseSession
import com.fandos.music.auth.FandoListeningStats
import com.fandos.music.auth.FandoSyncSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class FandoAuthUiState(
    val isLoading: Boolean = false,
    val isSyncing: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val authCompleted: Boolean = false,
    val lastSyncSummary: FandoSyncSummary? = null,
)

@HiltViewModel
class FandoAuthViewModel
    @Inject
    constructor(
        private val repository: FandoFirebaseRepository,
    ) : ViewModel() {
        val session: StateFlow<FandoFirebaseSession?> =
            repository
                .observeSession()
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        val stats: StateFlow<FandoListeningStats> =
            repository
                .observeListeningStats()
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FandoListeningStats.Empty)

        private val _uiState = MutableStateFlow(FandoAuthUiState())
        val uiState: StateFlow<FandoAuthUiState> = _uiState.asStateFlow()

        fun completeGoogleSignIn(uri: Uri) {
            if (_uiState.value.isLoading) return
            viewModelScope.launch {
                _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
                repository
                    .completeGoogleAuthCallback(uri)
                    .onSuccess {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                authCompleted = true,
                                infoMessage = "Signed in with Google to Fando's Music!",
                            )
                        }
                    }.onFailure { error ->
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = error.message ?: "Google sign-in failed.",
                            )
                        }
                    }
            }
        }

        fun signIn(
            email: String,
            password: String,
        ) {
            if (_uiState.value.isLoading) return
            viewModelScope.launch {
                _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
                repository
                    .signIn(email, password)
                    .onSuccess {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                authCompleted = true,
                                infoMessage = "Signed in to Fando's Music",
                            )
                        }
                    }.onFailure { error ->
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = error.message ?: "Sign in failed.",
                            )
                        }
                    }
            }
        }

        fun signUp(
            email: String,
            password: String,
            nickname: String,
        ) {
            if (_uiState.value.isLoading) return
            viewModelScope.launch {
                _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
                repository
                    .signUp(email, password, nickname)
                    .onSuccess {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                authCompleted = true,
                                infoMessage = "Welcome to Fando's Music!",
                            )
                        }
                    }.onFailure { error ->
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = error.message ?: "Registration failed.",
                            )
                        }
                    }
            }
        }

        fun sendPasswordReset(email: String) {
            if (_uiState.value.isLoading) return
            viewModelScope.launch {
                _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
                repository
                    .sendPasswordReset(email)
                    .onSuccess {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                infoMessage = "Password reset link sent to $email.",
                            )
                        }
                    }.onFailure { error ->
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = error.message ?: "Failed to send reset link.",
                            )
                        }
                    }
            }
        }

        fun updateProfile(
            nickname: String,
            avatarUrl: String,
        ) {
            viewModelScope.launch {
                _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
                repository
                    .updateProfile(nickname, avatarUrl)
                    .onSuccess {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                infoMessage = "Profile updated & synced.",
                            )
                        }
                    }.onFailure { error ->
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = error.message ?: "Failed to update profile.",
                            )
                        }
                    }
            }
        }

        fun syncNow() {
            if (_uiState.value.isSyncing) return
            viewModelScope.launch {
                _uiState.update { it.copy(isSyncing = true, errorMessage = null, infoMessage = null) }
                repository
                    .syncWithFirestore()
                    .onSuccess { summary ->
                        _uiState.update {
                            it.copy(
                                isSyncing = false,
                                lastSyncSummary = summary,
                                infoMessage =
                                    "Synced ${summary.totalSyncedPlaylistCount} playlists, ${summary.totalSyncedLikedCount} liked songs & ${summary.totalSyncedHistoryCount} history items with Fando's Music Web.",
                            )
                        }
                    }.onFailure { error ->
                        _uiState.update {
                            it.copy(
                                isSyncing = false,
                                errorMessage = error.message ?: "Sync failed.",
                            )
                        }
                    }
            }
        }

        fun signOut() {
            viewModelScope.launch {
                repository.signOut()
                _uiState.update {
                    it.copy(
                        authCompleted = false,
                        infoMessage = "Signed out from Fando's Music.",
                        errorMessage = null,
                    )
                }
            }
        }

        fun consumeAuthCompleted() {
            _uiState.update { it.copy(authCompleted = false) }
        }

        fun clearMessages() {
            _uiState.update { it.copy(errorMessage = null, infoMessage = null) }
        }
    }
