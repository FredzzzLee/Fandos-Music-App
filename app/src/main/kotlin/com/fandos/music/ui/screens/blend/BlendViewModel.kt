/*
 * Fando's Music — Blend ViewModel
 */

package com.fandos.music.ui.screens.blend

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fandos.music.R
import com.fandos.music.auth.FandoFirebaseSession
import com.fandos.music.blend.BlendPlaylist
import com.fandos.music.blend.BlendRepository
import com.fandos.music.blend.BlendStoryShareRepository
import com.fandos.music.blend.BlendStorySlide
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class BlendUiState(
    val isLoadingList: Boolean = false,
    val isBusy: Boolean = false,
    val isLoadingPreview: Boolean = false,
    val isSharingStory: Boolean = false,
    val activeBlend: BlendPlaylist? = null,
    val previewBlend: BlendPlaylist? = null,
    val createdInviteBlend: BlendPlaylist? = null,
    val errorMessage: String? = null,
)

sealed interface BlendUiEvent {
    data class OpenBlend(val code: String, val openStory: Boolean = false) : BlendUiEvent
    data class ShareInviteLink(val blend: BlendPlaylist) : BlendUiEvent
    data class ShowMessage(val message: String) : BlendUiEvent
    data class ShareStoryUri(val uri: Uri, val caption: String) : BlendUiEvent
    data object LeftBlend : BlendUiEvent
}

@HiltViewModel
class BlendViewModel
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val blendRepository: BlendRepository,
        private val storyShareRepository: BlendStoryShareRepository,
    ) : ViewModel() {
        val session: StateFlow<FandoFirebaseSession?> =
            blendRepository
                .observeSession()
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), null)

        val blends: StateFlow<List<BlendPlaylist>> = blendRepository.blends

        private val _uiState = MutableStateFlow(BlendUiState())
        val uiState: StateFlow<BlendUiState> = _uiState.asStateFlow()

        private val _events = MutableSharedFlow<BlendUiEvent>()
        val events = _events.asSharedFlow()

        fun refreshBlendList() {
            viewModelScope.launch {
                _uiState.update { it.copy(isLoadingList = true, errorMessage = null) }
                blendRepository
                    .loadMyBlends()
                    .onFailure { err ->
                        _uiState.update { it.copy(errorMessage = err.message) }
                    }
                _uiState.update { it.copy(isLoadingList = false) }
            }
        }

        fun loadBlendDetail(
            code: String,
            autoDailyRefresh: Boolean = true,
        ) {
            viewModelScope.launch {
                _uiState.update { it.copy(isBusy = true, errorMessage = null) }
                blendRepository
                    .getBlend(code, autoDailyRefresh = autoDailyRefresh)
                    .onSuccess { blend ->
                        _uiState.update { it.copy(activeBlend = blend, errorMessage = null) }
                    }.onFailure { err ->
                        _uiState.update { it.copy(errorMessage = err.message) }
                    }
                _uiState.update { it.copy(isBusy = false) }
            }
        }

        fun loadBlendPreview(rawCodeOrLink: String) {
            viewModelScope.launch {
                _uiState.update { it.copy(isLoadingPreview = true, previewBlend = null, errorMessage = null) }
                blendRepository
                    .getBlend(rawCodeOrLink, autoDailyRefresh = false)
                    .onSuccess { blend ->
                        _uiState.update { it.copy(previewBlend = blend, errorMessage = null) }
                    }.onFailure { err ->
                        _uiState.update {
                            it.copy(errorMessage = err.message ?: context.getString(R.string.blend_msg_invite_not_found))
                        }
                    }
                _uiState.update { it.copy(isLoadingPreview = false) }
            }
        }

        fun clearPreview() {
            _uiState.update { it.copy(previewBlend = null, errorMessage = null) }
        }

        fun clearCreatedInvite() {
            _uiState.update { it.copy(createdInviteBlend = null, errorMessage = null) }
        }

        fun createBlend() {
            viewModelScope.launch {
                val existing = _uiState.value.createdInviteBlend
                if (existing != null) {
                    _events.emit(BlendUiEvent.ShareInviteLink(existing))
                    return@launch
                }
                _uiState.update { it.copy(isBusy = true, errorMessage = null) }
                blendRepository
                    .createBlend()
                    .onSuccess { blend ->
                        _uiState.update { it.copy(createdInviteBlend = blend) }
                        _events.emit(BlendUiEvent.ShareInviteLink(blend))
                    }.onFailure { err ->
                        val msg = err.message ?: context.getString(R.string.blend_msg_create_failed)
                        _uiState.update { it.copy(errorMessage = msg) }
                        _events.emit(BlendUiEvent.ShowMessage(msg))
                    }
                _uiState.update { it.copy(isBusy = false) }
            }
        }

        fun joinBlend(rawCodeOrLink: String) {
            viewModelScope.launch {
                _uiState.update { it.copy(isBusy = true, errorMessage = null) }
                blendRepository
                    .joinBlend(rawCodeOrLink)
                    .onSuccess { blend ->
                        _uiState.update { it.copy(activeBlend = blend, previewBlend = null) }
                        _events.emit(BlendUiEvent.ShowMessage(context.getString(R.string.blend_msg_joined, blend.title)))
                        _events.emit(BlendUiEvent.OpenBlend(blend.code, openStory = blend.isReady))
                    }.onFailure { err ->
                        val msg = err.message ?: context.getString(R.string.blend_msg_join_failed)
                        _uiState.update { it.copy(errorMessage = msg) }
                        _events.emit(BlendUiEvent.ShowMessage(msg))
                    }
                _uiState.update { it.copy(isBusy = false) }
            }
        }

        fun refreshActiveBlend(code: String) {
            viewModelScope.launch {
                _uiState.update { it.copy(isBusy = true, errorMessage = null) }
                blendRepository
                    .refreshBlend(code)
                    .onSuccess { blend ->
                        _uiState.update { it.copy(activeBlend = blend) }
                        _events.emit(BlendUiEvent.ShowMessage(context.getString(R.string.blend_msg_refreshed)))
                    }.onFailure { err ->
                        val msg = err.message ?: context.getString(R.string.blend_msg_refresh_failed)
                        _uiState.update { it.copy(errorMessage = msg) }
                        _events.emit(BlendUiEvent.ShowMessage(msg))
                    }
                _uiState.update { it.copy(isBusy = false) }
            }
        }

        fun leaveBlend(code: String) {
            viewModelScope.launch {
                _uiState.update { it.copy(isBusy = true, errorMessage = null) }
                blendRepository
                    .leaveBlend(code)
                    .onSuccess {
                        _uiState.update { it.copy(activeBlend = null) }
                        _events.emit(BlendUiEvent.ShowMessage(context.getString(R.string.blend_msg_left)))
                        _events.emit(BlendUiEvent.LeftBlend)
                    }.onFailure { err ->
                        val msg = err.message ?: context.getString(R.string.blend_msg_leave_failed)
                        _uiState.update { it.copy(errorMessage = msg) }
                        _events.emit(BlendUiEvent.ShowMessage(msg))
                    }
                _uiState.update { it.copy(isBusy = false) }
            }
        }

        fun shareStorySlide(
            blend: BlendPlaylist,
            slide: BlendStorySlide,
        ) {
            viewModelScope.launch {
                _uiState.update { it.copy(isSharingStory = true) }
                runCatching {
                    storyShareRepository.exportSlide(blend, slide)
                }.onSuccess { uri ->
                    val caption =
                        context.getString(
                            R.string.blend_story_share_caption,
                            blend.insights.tasteMatchPercent,
                            com.fandos.music.blend.BlendLink.appShareUrl(blend.code),
                        )
                    _events.emit(BlendUiEvent.ShareStoryUri(uri, caption))
                }.onFailure { err ->
                    _events.emit(
                        BlendUiEvent.ShowMessage(err.message ?: context.getString(R.string.blend_msg_export_failed)),
                    )
                }
                _uiState.update { it.copy(isSharingStory = false) }
            }
        }
    }
