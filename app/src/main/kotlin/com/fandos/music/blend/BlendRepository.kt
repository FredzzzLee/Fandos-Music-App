/*
 * Fando's Music — Blend Repository
 * Orchestrates local + cloud listening taste extraction, Firestore sync, daily lazy refresh,
 * and participant management (2..5 participants).
 */

package com.fandos.music.blend

import android.content.Context
import com.fandos.music.R
import com.fandos.music.auth.FandoFirebaseRepository
import com.fandos.music.auth.FandoFirebaseSession
import com.fandos.music.db.MusicDatabase
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BlendRepository
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val database: MusicDatabase,
        private val fandoFirebaseRepository: FandoFirebaseRepository,
    ) {
        private val firebaseClient =
            BlendFirebaseClient(
                getCredentials = { fandoFirebaseRepository.getValidAuthCredentials() },
            )

        private val _blends = MutableStateFlow<List<BlendPlaylist>>(emptyList())
        val blends: StateFlow<List<BlendPlaylist>> = _blends.asStateFlow()

        fun observeSession(): Flow<FandoFirebaseSession?> = fandoFirebaseRepository.observeSession()

        suspend fun loadMyBlends(): Result<List<BlendPlaylist>> =
            withContext(Dispatchers.IO) {
                runCatching {
                    val creds =
                        fandoFirebaseRepository.getValidAuthCredentials()
                            ?: throw BlendFirebaseException(context.getString(R.string.blend_err_login_required), 401)
                    val remote = firebaseClient.listBlendsForUser(creds.uid)
                    _blends.value = remote
                    remote
                }
            }

        suspend fun getBlend(
            code: String,
            autoDailyRefresh: Boolean = true,
        ): Result<BlendPlaylist> =
            withContext(Dispatchers.IO) {
                runCatching {
                    val normalized =
                        BlendLink.normalizeCode(code)
                            ?: throw BlendFirebaseException(context.getString(R.string.blend_err_invalid_code))
                    val existing =
                        firebaseClient.getBlend(normalized)
                            ?: throw BlendFirebaseException(
                                context.getString(R.string.blend_err_code_not_found, normalized),
                                404,
                            )

                    val today = BlendEngine.todayDateKey()
                    val session = fandoFirebaseRepository.observeSession().first()
                    val isMember = session != null && existing.participants.any { it.uid == session.uid }
                    val needsDailyRefresh =
                        autoDailyRefresh &&
                            isMember &&
                            existing.lastGeneratedDate != today

                    val result =
                        if (needsDailyRefresh) {
                            refreshBlendInternal(existing, forceRegenerate = true)
                        } else {
                            existing
                        }
                    upsertLocalCache(result)
                    result
                }
            }

        suspend fun createBlend(): Result<BlendPlaylist> =
            withContext(Dispatchers.IO) {
                runCatching {
                    val session =
                        fandoFirebaseRepository.observeSession().first()
                            ?: throw BlendFirebaseException(context.getString(R.string.blend_err_login_required), 401)
                    // Ensure valid token before generating
                    fandoFirebaseRepository.getValidAuthCredentials()
                        ?: throw BlendFirebaseException(context.getString(R.string.blend_err_session_expired), 401)

                    var code = BlendLink.generateCode()
                    // Avoid collision with any existing document
                    repeat(4) {
                        if (firebaseClient.getBlend(code) == null) return@repeat
                        code = BlendLink.generateCode()
                    }

                    val now = System.currentTimeMillis()
                    val today = BlendEngine.todayDateKey()
                    val me = buildCurrentUserParticipant(session, joinedAtMs = now)
                    val participants = listOf(me)
                    val (tracks, insights) = BlendEngine.generate(code, participants, today)
                    val blend =
                        BlendPlaylist(
                            code = code,
                            title = BlendEngine.generateTitle(participants),
                            creatorUid = session.uid,
                            createdAtMs = now,
                            updatedAtMs = now,
                            lastGeneratedDate = today,
                            coverSeed = BlendEngine.generateCoverSeed(code, participants),
                            participants = participants,
                            tracks = tracks,
                            insights = insights,
                        )
                    firebaseClient.upsertBlend(blend)
                    upsertLocalCache(blend)
                    blend
                }
            }

        suspend fun joinBlend(rawCodeOrLink: String): Result<BlendPlaylist> =
            withContext(Dispatchers.IO) {
                runCatching {
                    val session =
                        fandoFirebaseRepository.observeSession().first()
                            ?: throw BlendFirebaseException(context.getString(R.string.blend_err_login_required), 401)
                    val code =
                        BlendLink.extractCode(rawCodeOrLink)
                            ?: throw BlendFirebaseException(context.getString(R.string.blend_err_invalid_code_or_link))
                    val existing =
                        firebaseClient.getBlend(code)
                            ?: throw BlendFirebaseException(
                                context.getString(R.string.blend_err_code_not_found, code),
                                404,
                            )

                    val existingMember = existing.participants.firstOrNull { it.uid == session.uid }
                    if (existingMember == null && existing.participants.size >= BlendConstants.MAX_PARTICIPANTS) {
                        throw BlendFirebaseException(
                            context.getString(R.string.blend_err_blend_full, BlendConstants.MAX_PARTICIPANTS),
                        )
                    }

                    val now = System.currentTimeMillis()
                    val updatedSelf =
                        buildCurrentUserParticipant(
                            session = session,
                            joinedAtMs = existingMember?.joinedAtMs ?: now,
                        )
                    val updatedParticipants =
                        if (existingMember != null) {
                            existing.participants.map { if (it.uid == session.uid) updatedSelf else it }
                        } else {
                            existing.participants + updatedSelf
                        }

                    val today = BlendEngine.todayDateKey()
                    val (tracks, insights) = BlendEngine.generate(code, updatedParticipants, today)
                    val updatedBlend =
                        existing.copy(
                            title = BlendEngine.generateTitle(updatedParticipants),
                            updatedAtMs = now,
                            lastGeneratedDate = today,
                            coverSeed = BlendEngine.generateCoverSeed(code, updatedParticipants),
                            participants = updatedParticipants,
                            tracks = tracks,
                            insights = insights,
                        )
                    firebaseClient.upsertBlend(updatedBlend)
                    upsertLocalCache(updatedBlend)
                    updatedBlend
                }
            }

        suspend fun refreshBlend(code: String): Result<BlendPlaylist> =
            withContext(Dispatchers.IO) {
                runCatching {
                    val normalized =
                        BlendLink.normalizeCode(code)
                            ?: throw BlendFirebaseException(context.getString(R.string.blend_err_invalid_code))
                    val existing =
                        firebaseClient.getBlend(normalized)
                            ?: throw BlendFirebaseException(context.getString(R.string.blend_detail_not_found), 404)
                    val updated = refreshBlendInternal(existing, forceRegenerate = true)
                    upsertLocalCache(updated)
                    updated
                }
            }

        suspend fun leaveBlend(code: String): Result<Unit> =
            withContext(Dispatchers.IO) {
                runCatching {
                    val session =
                        fandoFirebaseRepository.observeSession().first()
                            ?: throw BlendFirebaseException(context.getString(R.string.blend_err_login_required), 401)
                    val normalized =
                        BlendLink.normalizeCode(code)
                            ?: throw BlendFirebaseException(context.getString(R.string.blend_err_invalid_code))
                    val existing = firebaseClient.getBlend(normalized)
                    if (existing != null) {
                        val remaining = existing.participants.filterNot { it.uid == session.uid }
                        if (remaining.isEmpty()) {
                            firebaseClient.deleteBlend(normalized)
                        } else {
                            val today = BlendEngine.todayDateKey()
                            val (tracks, insights) = BlendEngine.generate(normalized, remaining, today)
                            val updated =
                                existing.copy(
                                    title = BlendEngine.generateTitle(remaining),
                                    updatedAtMs = System.currentTimeMillis(),
                                    lastGeneratedDate = today,
                                    coverSeed = BlendEngine.generateCoverSeed(normalized, remaining),
                                    participants = remaining,
                                    tracks = tracks,
                                    insights = insights,
                                )
                            firebaseClient.upsertBlend(updated)
                        }
                    }
                    _blends.update { list -> list.filterNot { it.code.equals(normalized, ignoreCase = true) } }
                }
            }

        private suspend fun refreshBlendInternal(
            existing: BlendPlaylist,
            forceRegenerate: Boolean,
        ): BlendPlaylist {
            val session = fandoFirebaseRepository.observeSession().first() ?: return existing
            val existingMember = existing.participants.firstOrNull { it.uid == session.uid } ?: return existing
            val now = System.currentTimeMillis()
            val updatedSelf =
                buildCurrentUserParticipant(
                    session = session,
                    joinedAtMs = existingMember.joinedAtMs,
                )
            val updatedParticipants =
                existing.participants.map { if (it.uid == session.uid) updatedSelf else it }
            val today = BlendEngine.todayDateKey()
            if (!forceRegenerate && existing.lastGeneratedDate == today) {
                return existing
            }
            val (tracks, insights) = BlendEngine.generate(existing.code, updatedParticipants, today)
            val updated =
                existing.copy(
                    title = BlendEngine.generateTitle(updatedParticipants),
                    updatedAtMs = now,
                    lastGeneratedDate = today,
                    coverSeed = BlendEngine.generateCoverSeed(existing.code, updatedParticipants),
                    participants = updatedParticipants,
                    tracks = tracks,
                    insights = insights,
                )
            firebaseClient.upsertBlend(updated)
            return updated
        }

        private suspend fun buildCurrentUserParticipant(
            session: FandoFirebaseSession,
            joinedAtMs: Long,
        ): BlendParticipant {
            val now = System.currentTimeMillis()
            val thirtyDaysAgo = now - 30L * 24L * 60L * 60L * 1000L

            val trackAccumulator = linkedMapOf<String, BlendTasteTrack>()
            val artistAccumulator = linkedMapOf<String, Int>()

            // 1. Recent 30-day most played songs (short-term taste — highest weight, like Spotify Blend!)
            runCatching {
                val recentSongs = database.mostPlayedSongs(fromTimeStamp = thirtyDaysAgo, limit = 40).first()
                recentSongs.forEachIndexed { idx, song ->
                    if (song.song.isPodcast || song.song.isLocal) return@forEachIndexed
                    val artistName = song.artists.joinToString(", ") { it.name }.ifBlank { "Unknown Artist" }
                    val weight = ((40 - idx) * 0.35 + (song.song.totalPlayTime / 60_000.0).coerceAtMost(30.0) * 0.25).coerceAtLeast(2.0)
                    mergeTrack(
                        accumulator = trackAccumulator,
                        id = song.song.id,
                        title = song.song.title,
                        artist = artistName,
                        thumbnail = song.song.thumbnailUrl.orEmpty(),
                        duration = song.song.duration,
                        addedScore = weight * 1.6,
                    )
                    song.artists.forEach { artist ->
                        if (artist.name.isNotBlank()) {
                            artistAccumulator[artist.name] = (artistAccumulator[artist.name] ?: 0) + 4
                        }
                    }
                }
            }.onFailure { Timber.tag("Blend").w(it, "Failed reading recent songs") }

            // 2. All-time most played songs (long-term taste)
            runCatching {
                val allTimeSongs = database.mostPlayedSongs(fromTimeStamp = 0L, limit = 40).first()
                allTimeSongs.forEachIndexed { idx, song ->
                    if (song.song.isPodcast || song.song.isLocal) return@forEachIndexed
                    val artistName = song.artists.joinToString(", ") { it.name }.ifBlank { "Unknown Artist" }
                    val weight = ((40 - idx) * 0.25).coerceAtLeast(1.0)
                    mergeTrack(
                        accumulator = trackAccumulator,
                        id = song.song.id,
                        title = song.song.title,
                        artist = artistName,
                        thumbnail = song.song.thumbnailUrl.orEmpty(),
                        duration = song.song.duration,
                        addedScore = weight,
                    )
                    song.artists.forEach { artist ->
                        if (artist.name.isNotBlank()) {
                            artistAccumulator[artist.name] = (artistAccumulator[artist.name] ?: 0) + 2
                        }
                    }
                }
            }.onFailure { Timber.tag("Blend").w(it, "Failed reading all-time songs") }

            // 3. Liked songs (strong signal + cold-start fallback for newer users)
            runCatching {
                val liked = database.likedSongsByCreateDateAsc().first().asReversed().take(35)
                liked.forEach { song ->
                    if (song.song.isPodcast || song.song.isLocal) return@forEach
                    val artistName = song.artists.joinToString(", ") { it.name }.ifBlank { "Unknown Artist" }
                    mergeTrack(
                        accumulator = trackAccumulator,
                        id = song.song.id,
                        title = song.song.title,
                        artist = artistName,
                        thumbnail = song.song.thumbnailUrl.orEmpty(),
                        duration = song.song.duration,
                        addedScore = 4.5,
                    )
                    song.artists.forEach { artist ->
                        if (artist.name.isNotBlank()) {
                            artistAccumulator[artist.name] = (artistAccumulator[artist.name] ?: 0) + 2
                        }
                    }
                }
            }.onFailure { Timber.tag("Blend").w(it, "Failed reading liked songs") }

            // 4. Cross-platform FandoListeningStats (includes Fando's Music Web listening history!)
            var listeningByHour = List(24) { 0 }
            runCatching {
                val stats = fandoFirebaseRepository.observeListeningStats().first()
                if (stats.listeningByHour.size == 24) {
                    listeningByHour = stats.listeningByHour
                }
                stats.topArtists(limit = 25).forEach { (artistName, count) ->
                    if (artistName.isNotBlank() && count > 0) {
                        artistAccumulator[artistName] = (artistAccumulator[artistName] ?: 0) + count
                    }
                }
                stats.topSongs(limit = 30).forEach { statSong ->
                    if (statSong.id.isNotBlank() && statSong.title.isNotBlank()) {
                        mergeTrack(
                            accumulator = trackAccumulator,
                            id = statSong.id,
                            title = statSong.title,
                            artist = statSong.artist.ifBlank { "Unknown Artist" },
                            thumbnail = statSong.thumbnail,
                            duration = 0,
                            addedScore = statSong.count.toDouble().coerceAtMost(25.0) * 0.8,
                        )
                    }
                }
            }.onFailure { Timber.tag("Blend").w(it, "Failed reading FandoListeningStats") }

            val topTracks =
                trackAccumulator.values
                    .sortedByDescending { it.score }
                    .take(45)

            val topArtists =
                artistAccumulator.entries
                    .sortedByDescending { it.value }
                    .take(30)
                    .associate { it.key to it.value }

            return BlendParticipant(
                uid = session.uid,
                email = session.email,
                nickname = session.nickname.ifBlank { session.email.substringBefore('@') },
                avatarUrl = session.avatarUrl,
                joinedAtMs = joinedAtMs,
                tasteUpdatedAtMs = now,
                topTracks = topTracks,
                topArtists = topArtists,
                listeningByHour = listeningByHour,
            )
        }

        private fun mergeTrack(
            accumulator: MutableMap<String, BlendTasteTrack>,
            id: String,
            title: String,
            artist: String,
            thumbnail: String,
            duration: Int,
            addedScore: Double,
        ) {
            if (id.isBlank() || title.isBlank()) return
            val existing = accumulator[id]
            if (existing == null) {
                accumulator[id] =
                    BlendTasteTrack(
                        id = id,
                        title = title,
                        artist = artist,
                        thumbnailUrl = thumbnail,
                        duration = duration.coerceAtLeast(0),
                        score = addedScore,
                    )
            } else {
                accumulator[id] =
                    existing.copy(
                        thumbnailUrl = existing.thumbnailUrl.ifBlank { thumbnail },
                        duration = if (existing.duration > 0) existing.duration else duration.coerceAtLeast(0),
                        score = existing.score + addedScore,
                    )
            }
        }

        private fun upsertLocalCache(blend: BlendPlaylist) {
            _blends.update { list ->
                val filtered = list.filterNot { it.code.equals(blend.code, ignoreCase = true) }
                (listOf(blend) + filtered).sortedByDescending { it.updatedAtMs }
            }
        }
    }
