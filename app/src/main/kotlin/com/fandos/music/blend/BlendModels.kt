/*
 * Fando's Music — Blend Feature Models & Constants
 * Supports 2..10 participants, Taste Match scoring, Track Attribution, and Blend Stories.
 */

package com.fandos.music.blend

import androidx.compose.runtime.Immutable
import com.fandos.music.models.MediaMetadata
import kotlinx.serialization.Serializable

object BlendConstants {
    const val MAX_PARTICIPANTS = 10
    const val TARGET_TRACK_COUNT = 50
    const val BLENDS_COLLECTION = "blends"
}

@Serializable
enum class BlendTrackReason {
    SHARED_FAVORITE,
    SHARED_ARTIST,
    SIGNATURE,
}

@Immutable
@Serializable
data class BlendTasteTrack(
    val id: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String = "",
    val duration: Int = 0,
    val score: Double = 1.0,
)

@Immutable
@Serializable
data class BlendParticipant(
    val uid: String,
    val email: String,
    val nickname: String,
    val avatarUrl: String = "",
    val joinedAtMs: Long = 0L,
    val tasteUpdatedAtMs: Long = 0L,
    val topTracks: List<BlendTasteTrack> = emptyList(),
    val topArtists: Map<String, Int> = emptyMap(),
    val listeningByHour: List<Int> = List(24) { 0 },
)

@Immutable
@Serializable
data class BlendTrack(
    val id: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String = "",
    val duration: Int = 0,
    val contributorUids: List<String> = emptyList(),
    val reason: BlendTrackReason = BlendTrackReason.SIGNATURE,
) {
    fun toMediaMetadata(): MediaMetadata =
        MediaMetadata(
            id = id,
            title = title,
            artists =
                artist
                    .split(",", "&")
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .ifEmpty { listOf("Unknown Artist") }
                    .map { MediaMetadata.Artist(id = null, name = it) },
            duration = duration.coerceAtLeast(0),
            thumbnailUrl = thumbnailUrl.ifBlank { null },
        )
}

@Immutable
@Serializable
data class BlendStoryInsights(
    val tasteMatchPercent: Int = 0,
    val matchLabel: String = "",
    val sharedAnthem: BlendTrack? = null,
    val sharedArtists: List<String> = emptyList(),
    val topVibeLabel: String = "",
    val participantVibes: Map<String, String> = emptyMap(),
)

@Immutable
@Serializable
data class BlendPayload(
    val participants: List<BlendParticipant> = emptyList(),
    val tracks: List<BlendTrack> = emptyList(),
    val insights: BlendStoryInsights = BlendStoryInsights(),
)

@Immutable
data class BlendPlaylist(
    val code: String,
    val title: String,
    val creatorUid: String,
    val createdAtMs: Long,
    val updatedAtMs: Long,
    val lastGeneratedDate: String,
    val coverSeed: Long,
    val participants: List<BlendParticipant>,
    val tracks: List<BlendTrack>,
    val insights: BlendStoryInsights,
) {
    val isFull: Boolean
        get() = participants.size >= BlendConstants.MAX_PARTICIPANTS

    val isReady: Boolean
        get() = participants.size >= 2

    fun participantByUid(uid: String): BlendParticipant? =
        participants.firstOrNull { it.uid == uid }
}
