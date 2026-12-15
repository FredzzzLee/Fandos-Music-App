/*
 * Fando's Music — Firebase Auth & Firestore Sync Repository
 * Mirrors the exact Firestore `users/{email}` schema used by the Fando's Music web app:
 *   - email, uid, nickname, username, avatar_url, createdAt, updatedAt
 *   - likedSongs: [{ id, title, uploaderName, thumbnail, url, duration }]
 *   - history:    [{ id, title, uploaderName, thumbnail, url, duration }] (last 50)
 *   - playlists:  [{ id, name, description, owner, createdAtMs, tracks: [...] }]
 *   - stats:      { songsPlayed, listeningTime, ... }
 */

package com.fandos.music.auth

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.datastore.preferences.core.edit
import com.fandos.music.db.MusicDatabase
import com.fandos.music.db.entities.ArtistEntity
import com.fandos.music.db.entities.Playlist
import com.fandos.music.db.entities.PlaylistEntity
import com.fandos.music.db.entities.PlaylistSongMap
import com.fandos.music.db.entities.SongArtistMap
import com.fandos.music.db.entities.SongEntity
import com.fandos.music.utils.dataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

@Immutable
data class FandoFirebaseSession(
    val uid: String,
    val email: String,
    val nickname: String,
    val avatarUrl: String,
    val lastSyncEpochMs: Long,
)

data class FandoFirebaseAuthCredentials(
    val uid: String,
    val email: String,
    val nickname: String,
    val idToken: String,
)

@Immutable
data class FandoSyncSummary(
    val pulledLikedCount: Int,
    val totalSyncedLikedCount: Int,
    val totalSyncedHistoryCount: Int,
    val totalSyncedPlaylistCount: Int = 0,
)

private data class FandoWebTrack(
    val id: String,
    val title: String,
    val uploaderName: String,
    val thumbnail: String,
    val url: String,
    val duration: Int,
)

private data class FandoWebPlaylist(
    val id: String,
    val name: String,
    val description: String,
    val owner: String,
    val createdAtMs: Long,
    val tracks: List<FandoWebTrack>,
)

@Singleton
class FandoFirebaseRepository
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val database: MusicDatabase,
    ) {
        private val httpClient: OkHttpClient by lazy {
            OkHttpClient
                .Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .writeTimeout(20, TimeUnit.SECONDS)
                .build()
        }

        private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
        private val formMediaType = "application/x-www-form-urlencoded".toMediaType()
        private val syncMutex = Mutex()
        private val isApplyingRemoteSync = AtomicBoolean(false)

        fun observeSession(): Flow<FandoFirebaseSession?> =
            context.dataStore.data
                .map { prefs ->
                    val uid = prefs[FandoFirebaseUidKey].orEmpty()
                    val email = prefs[FandoFirebaseEmailKey].orEmpty()
                    val refreshToken = prefs[FandoFirebaseRefreshTokenKey].orEmpty()
                    if (uid.isBlank() || email.isBlank() || refreshToken.isBlank()) {
                        null
                    } else {
                        FandoFirebaseSession(
                            uid = uid,
                            email = email,
                            nickname = prefs[FandoFirebaseNicknameKey].orEmpty().ifBlank { email.substringBefore('@') },
                            avatarUrl = prefs[FandoFirebaseAvatarUrlKey].orEmpty(),
                            lastSyncEpochMs = prefs[FandoFirebaseLastSyncKey] ?: 0L,
                        )
                    }
                }.distinctUntilChanged()

        fun observeListeningStats(): Flow<FandoListeningStats> =
            context.dataStore.data
                .map { prefs ->
                    FandoListeningStatsCodec.fromJson(prefs[FandoFirebaseStatsJsonKey])
                }.distinctUntilChanged()

        suspend fun completeGoogleAuthCallback(uri: Uri): Result<FandoFirebaseSession> =
            withContext(Dispatchers.IO) {
                runCatchingAuth {
                    val params = parseCallbackParams(uri)
                    val rawRefreshToken = params["refreshToken"].orEmpty()
                    val rawIdToken = params["idToken"].orEmpty()
                    var uid = params["uid"].orEmpty()
                    var email = params["email"].orEmpty()
                    var displayName = params["name"].orEmpty()
                    var photoUrl = params["photo"].orEmpty()

                    require(rawRefreshToken.isNotBlank() || rawIdToken.isNotBlank()) {
                        "Google sign-in did not return an auth token. Please try again."
                    }

                    // Exchange/verify refreshToken with Firebase SecureToken API so we have a fresh verified ID token
                    var finalIdToken = rawIdToken
                    var finalRefreshToken = rawRefreshToken
                    var expiresInSec = 3600L

                    if (rawRefreshToken.isNotBlank()) {
                        val formBody =
                            "grant_type=refresh_token&refresh_token=${Uri.encode(rawRefreshToken)}"
                                .toRequestBody(formMediaType)
                        val request =
                            Request
                                .Builder()
                                .url("${FandoFirebaseConfig.SECURE_TOKEN_URL}?key=${FandoFirebaseConfig.API_KEY}")
                                .post(formBody)
                                .build()
                        httpClient.newCall(request).execute().use { response ->
                            val raw = response.body?.string().orEmpty()
                            if (response.isSuccessful) {
                                val json = JSONObject(raw)
                                finalIdToken =
                                    json
                                        .optString("id_token")
                                        .takeIf { it.isNotBlank() && it != "null" }
                                        ?: finalIdToken
                                finalRefreshToken =
                                    json
                                        .optString("refresh_token")
                                        .takeIf { it.isNotBlank() && it != "null" }
                                        ?: finalRefreshToken
                                expiresInSec = json.optString("expires_in", "3600").toLongOrNull() ?: 3600L
                                if (uid.isBlank()) {
                                    uid = json.optString("user_id").takeIf { it.isNotBlank() && it != "null" }.orEmpty()
                                }
                            }
                        }
                    }

                    // Always verify user info via accounts:lookup so uid, email, displayName & Google photoUrl are accurate
                    if (finalIdToken.isNotBlank()) {
                        runCatching {
                            val lookupJson =
                                postJson(
                                    url = "${FandoFirebaseConfig.IDENTITY_TOOLKIT_BASE}/accounts:lookup?key=${FandoFirebaseConfig.API_KEY}",
                                    body = JSONObject().put("idToken", finalIdToken),
                                )
                            val userObj = lookupJson.optJSONArray("users")?.optJSONObject(0)
                            if (userObj != null) {
                                uid = userObj.optString("localId", uid).ifBlank { uid }
                                email = userObj.optString("email", email).ifBlank { email }
                                if (displayName.isBlank()) {
                                    displayName = userObj.optString("displayName")
                                }
                                if (photoUrl.isBlank()) {
                                    photoUrl = userObj.optString("photoUrl")
                                }
                            }
                        }
                    }

                    require(uid.isNotBlank() && email.isNotBlank() && finalIdToken.isNotBlank()) {
                        "Could not verify your Google account with Fando's Music."
                    }

                    val fallbackNick = displayName.ifBlank { email.substringBefore('@') }
                    persistAuthTokens(
                        uid = uid,
                        email = email,
                        nickname = fallbackNick,
                        avatarUrl = photoUrl,
                        idToken = finalIdToken,
                        refreshToken = finalRefreshToken.ifBlank { finalIdToken },
                        expiresInSec = expiresInSec,
                    )

                    val session =
                        loadOrCreateFirestoreProfile(
                            uid = uid,
                            email = email,
                            fallbackNickname = fallbackNick,
                            idToken = finalIdToken,
                            fallbackAvatarUrl = photoUrl,
                        )
                    runCatching { syncWithFirestore() }
                    session
                }
            }

        suspend fun recordPlaybackStats(
            songId: String,
            title: String,
            artist: String,
            thumbnail: String,
            playedSeconds: Long,
        ) {
            if (songId.isBlank() || playedSeconds < 10L) return
            withContext(Dispatchers.IO) {
                runCatching {
                    val prefs = context.dataStore.data.first()
                    val current = FandoListeningStatsCodec.fromJson(prefs[FandoFirebaseStatsJsonKey])
                    val updated =
                        current.recordPlay(
                            songId = songId,
                            title = title,
                            artist = artist,
                            thumbnail = thumbnail,
                            playedSeconds = playedSeconds,
                        )
                    context.dataStore.edit { editPrefs ->
                        editPrefs[FandoFirebaseStatsJsonKey] = FandoListeningStatsCodec.toJson(updated)
                    }

                    // Push updated stats to Firestore if signed in
                    val email = prefs[FandoFirebaseEmailKey].orEmpty()
                    val uid = prefs[FandoFirebaseUidKey].orEmpty()
                    if (email.isNotBlank() && uid.isNotBlank()) {
                        val token = ensureValidIdToken()
                        if (token != null) {
                            patchFirestoreFields(
                                email = email,
                                idToken = token,
                                fields =
                                    mapOf(
                                        "stats" to FandoListeningStatsCodec.toFirestoreValue(updated),
                                        "updatedAt" to fsString(Instant.now().toString()),
                                    ),
                            )
                        }
                    }
                }.onFailure {
                    Timber.v(it, "Failed to update Fando listening stats")
                }
            }
        }

        private fun parseCallbackParams(uri: Uri): Map<String, String> {
            val result = LinkedHashMap<String, String>()
            val rawSource = uri.encodedFragment?.takeIf { it.isNotBlank() } ?: uri.encodedQuery.orEmpty()
            if (rawSource.isNotBlank()) {
                rawSource.split('&').forEach { pair ->
                    val idx = pair.indexOf('=')
                    if (idx > 0) {
                        val key = Uri.decode(pair.substring(0, idx))
                        val value = Uri.decode(pair.substring(idx + 1))
                        result[key] = value
                    }
                }
            }
            return result
        }

        suspend fun signIn(
            email: String,
            password: String,
        ): Result<FandoFirebaseSession> =
            withContext(Dispatchers.IO) {
                runCatchingAuth {
                    val trimmedEmail = email.trim()
                    require(trimmedEmail.contains('@')) { "Please enter a valid email address." }
                    require(password.isNotEmpty()) { "Please enter your password." }

                    val payload =
                        JSONObject()
                            .put("email", trimmedEmail)
                            .put("password", password)
                            .put("returnSecureToken", true)

                    val authJson =
                        postJson(
                            url = "${FandoFirebaseConfig.IDENTITY_TOOLKIT_BASE}/accounts:signInWithPassword?key=${FandoFirebaseConfig.API_KEY}",
                            body = payload,
                        )

                    val uid = authJson.getString("localId")
                    val resolvedEmail = authJson.optString("email", trimmedEmail)
                    val idToken = authJson.getString("idToken")
                    val refreshToken = authJson.getString("refreshToken")
                    val expiresInSec = authJson.optString("expiresIn", "3600").toLongOrNull() ?: 3600L
                    val defaultName =
                        authJson.optString("displayName").ifBlank { resolvedEmail.substringBefore('@') }

                    persistAuthTokens(
                        uid = uid,
                        email = resolvedEmail,
                        nickname = defaultName,
                        avatarUrl = "",
                        idToken = idToken,
                        refreshToken = refreshToken,
                        expiresInSec = expiresInSec,
                    )

                    val session = loadOrCreateFirestoreProfile(uid, resolvedEmail, defaultName, idToken)
                    runCatching { syncWithFirestore() }
                    session
                }
            }

        suspend fun signUp(
            email: String,
            password: String,
            nickname: String = "",
        ): Result<FandoFirebaseSession> =
            withContext(Dispatchers.IO) {
                runCatchingAuth {
                    val trimmedEmail = email.trim()
                    require(trimmedEmail.contains('@')) { "Please enter a valid email address." }
                    require(password.length >= 6) { "Password must be at least 6 characters." }

                    val payload =
                        JSONObject()
                            .put("email", trimmedEmail)
                            .put("password", password)
                            .put("returnSecureToken", true)

                    val authJson =
                        postJson(
                            url = "${FandoFirebaseConfig.IDENTITY_TOOLKIT_BASE}/accounts:signUp?key=${FandoFirebaseConfig.API_KEY}",
                            body = payload,
                        )

                    val uid = authJson.getString("localId")
                    val resolvedEmail = authJson.optString("email", trimmedEmail)
                    val idToken = authJson.getString("idToken")
                    val refreshToken = authJson.getString("refreshToken")
                    val expiresInSec = authJson.optString("expiresIn", "3600").toLongOrNull() ?: 3600L
                    val resolvedNickname = nickname.trim().ifBlank { resolvedEmail.substringBefore('@') }

                    persistAuthTokens(
                        uid = uid,
                        email = resolvedEmail,
                        nickname = resolvedNickname,
                        avatarUrl = "",
                        idToken = idToken,
                        refreshToken = refreshToken,
                        expiresInSec = expiresInSec,
                    )

                    val nowIso = Instant.now().toString()
                    patchFirestoreFields(
                        email = resolvedEmail,
                        idToken = idToken,
                        fields =
                            mapOf(
                                "email" to fsString(resolvedEmail),
                                "uid" to fsString(uid),
                                "username" to fsString(resolvedNickname),
                                "nickname" to fsString(resolvedNickname),
                                "avatar_url" to fsString(""),
                                "createdAt" to fsString(nowIso),
                                "updatedAt" to fsString(nowIso),
                            ),
                    )

                    runCatching { syncWithFirestore() }
                    FandoFirebaseSession(
                        uid = uid,
                        email = resolvedEmail,
                        nickname = resolvedNickname,
                        avatarUrl = "",
                        lastSyncEpochMs = System.currentTimeMillis(),
                    )
                }
            }

        suspend fun sendPasswordReset(email: String): Result<Unit> =
            withContext(Dispatchers.IO) {
                runCatchingAuth {
                    val trimmedEmail = email.trim()
                    require(trimmedEmail.contains('@')) { "Please enter your email address first." }
                    val payload =
                        JSONObject()
                            .put("requestType", "PASSWORD_RESET")
                            .put("email", trimmedEmail)
                    postJson(
                        url = "${FandoFirebaseConfig.IDENTITY_TOOLKIT_BASE}/accounts:sendOobCode?key=${FandoFirebaseConfig.API_KEY}",
                        body = payload,
                    )
                    Unit
                }
            }

        suspend fun updateProfile(
            nickname: String,
            avatarUrl: String,
        ): Result<FandoFirebaseSession> =
            withContext(Dispatchers.IO) {
                runCatchingAuth {
                    val prefs = context.dataStore.data.first()
                    val uid = prefs[FandoFirebaseUidKey].orEmpty()
                    val email = prefs[FandoFirebaseEmailKey].orEmpty()
                    check(uid.isNotBlank() && email.isNotBlank()) { "Not signed in to Fando's Music." }

                    val token = ensureValidIdToken() ?: error("Session expired. Please sign in again.")
                    val cleanNick = nickname.trim().ifBlank { email.substringBefore('@') }
                    val cleanAvatar = avatarUrl.trim()
                    val nowIso = Instant.now().toString()

                    patchFirestoreFields(
                        email = email,
                        idToken = token,
                        fields =
                            mapOf(
                                "email" to fsString(email),
                                "uid" to fsString(uid),
                                "nickname" to fsString(cleanNick),
                                "username" to fsString(cleanNick),
                                "avatar_url" to fsString(cleanAvatar),
                                "updatedAt" to fsString(nowIso),
                            ),
                    )

                    context.dataStore.edit { editPrefs ->
                        editPrefs[FandoFirebaseNicknameKey] = cleanNick
                        editPrefs[FandoFirebaseAvatarUrlKey] = cleanAvatar
                    }

                    FandoFirebaseSession(
                        uid = uid,
                        email = email,
                        nickname = cleanNick,
                        avatarUrl = cleanAvatar,
                        lastSyncEpochMs = prefs[FandoFirebaseLastSyncKey] ?: 0L,
                    )
                }
            }

        suspend fun syncWithFirestore(): Result<FandoSyncSummary> =
            withContext(Dispatchers.IO) {
                syncMutex.withLock {
                    runCatchingAuth {
                        val prefs = context.dataStore.data.first()
                        val uid = prefs[FandoFirebaseUidKey].orEmpty()
                        val email = prefs[FandoFirebaseEmailKey].orEmpty()
                        check(uid.isNotBlank() && email.isNotBlank()) { "Sign in to sync your Fando's Music account." }

                        val token = ensureValidIdToken() ?: error("Session expired. Please sign in again.")
                        val remoteDoc = fetchFirestoreDocument(email, token)
                        val remoteFields = remoteDoc?.optJSONObject("fields")

                        // 1) Sync profile metadata & listening stats from Firestore
                        val localStats = FandoListeningStatsCodec.fromJson(prefs[FandoFirebaseStatsJsonKey])
                        var syncedStats = localStats
                        var shouldPushStats = false

                        if (remoteFields != null) {
                            val remoteNick =
                                extractString(remoteFields, "nickname")
                                    .ifBlank { extractString(remoteFields, "username") }
                            val remoteAvatar = extractString(remoteFields, "avatar_url")
                            if (remoteNick.isNotBlank() || remoteAvatar.isNotBlank()) {
                                context.dataStore.edit { editPrefs ->
                                    if (remoteNick.isNotBlank()) editPrefs[FandoFirebaseNicknameKey] = remoteNick
                                    if (remoteAvatar.isNotBlank()) editPrefs[FandoFirebaseAvatarUrlKey] = remoteAvatar
                                }
                            }

                            val remoteStats = FandoListeningStatsCodec.fromFirestoreValue(remoteFields.optJSONObject("stats"))
                            if (remoteStats != null && (remoteStats.songsPlayed > 0 || remoteStats.listeningTime > 0L)) {
                                if (remoteStats.listeningTime >= localStats.listeningTime) {
                                    syncedStats = remoteStats
                                } else {
                                    syncedStats = localStats
                                    shouldPushStats = true
                                }
                            } else if (localStats.songsPlayed > 0 || localStats.listeningTime > 0L) {
                                shouldPushStats = true
                            }
                            context.dataStore.edit { editPrefs ->
                                editPrefs[FandoFirebaseStatsJsonKey] = FandoListeningStatsCodec.toJson(syncedStats)
                            }
                        }

                        // 2) Pull remote likedSongs into local Room DB
                        val remoteLiked = parseTrackArray(remoteFields?.optJSONObject("likedSongs"))
                        val localLikedSongs = database.likedSongsByCreateDateAsc().first()

                        var pulledCount = 0
                        remoteLiked.forEach { remoteTrack ->
                            val trackId = remoteTrack.id.trim()
                            if (trackId.isBlank()) return@forEach
                            val existing = database.song(trackId).first()
                            if (existing == null) {
                                ensureSongInDatabase(remoteTrack, markLiked = true)
                                pulledCount++
                            } else if (!existing.song.liked) {
                                val now = LocalDateTime.now()
                                database.update(
                                    existing.song.copy(
                                        liked = true,
                                        likedDate = existing.song.likedDate ?: now,
                                        inLibrary = existing.song.inLibrary ?: now,
                                    ),
                                )
                                pulledCount++
                            }
                        }

                        // 3) Merge local likedSongs + remote likedSongs preserving order & uniqueness
                        val mergedLiked = LinkedHashMap<String, FandoWebTrack>()
                        localLikedSongs.asReversed().forEach { song ->
                            if (!song.song.isLocal) {
                                mergedLiked[song.song.id] =
                                    FandoWebTrack(
                                        id = song.song.id,
                                        title = song.song.title,
                                        uploaderName = song.artists.joinToString(", ") { it.name },
                                        thumbnail = song.song.thumbnailUrl.orEmpty(),
                                        url = "/watch?v=${song.song.id}",
                                        duration = song.song.duration.coerceAtLeast(0),
                                    )
                            }
                        }
                        remoteLiked.forEach { track ->
                            if (track.id.isNotBlank() && !mergedLiked.containsKey(track.id)) {
                                mergedLiked[track.id] = track
                            }
                        }

                        // 4) Merge recent history (keep latest 50 matching web app limit)
                        val remoteHistory = parseTrackArray(remoteFields?.optJSONObject("history"))
                        val localRecent = runCatching { database.recentSongs(50).first() }.getOrDefault(emptyList())
                        val mergedHistory = LinkedHashMap<String, FandoWebTrack>()
                        localRecent.forEach { song ->
                            if (!song.song.isLocal && !mergedHistory.containsKey(song.song.id)) {
                                mergedHistory[song.song.id] =
                                    FandoWebTrack(
                                        id = song.song.id,
                                        title = song.song.title,
                                        uploaderName = song.artists.joinToString(", ") { it.name },
                                        thumbnail = song.song.thumbnailUrl.orEmpty(),
                                        url = "/watch?v=${song.song.id}",
                                        duration = song.song.duration.coerceAtLeast(0),
                                    )
                            }
                        }
                        remoteHistory.forEach { track ->
                            if (track.id.isNotBlank() && !mergedHistory.containsKey(track.id)) {
                                mergedHistory[track.id] = track
                            }
                        }

                        // 5) Two-way sync playlists with Fando's Music Web (`users/{email}.playlists`)
                        val remotePlaylists = parsePlaylistArray(remoteFields?.optJSONObject("playlists"))
                        val previouslySyncedIds = parseIdSet(prefs[FandoFirebaseSyncedPlaylistIdsKey])
                        val finalPlaylists =
                            reconcilePlaylistsWithRemote(
                                ownerEmail = email.lowercase().trim(),
                                remotePlaylists = remotePlaylists,
                                previouslySyncedIds = previouslySyncedIds,
                            )

                        val finalLikedList = mergedLiked.values.toList()
                        val finalHistoryList = mergedHistory.values.take(50)

                        // 6) Patch merged data back to Firestore using targeted updateMask so web stats stay safe
                        val nowIso = Instant.now().toString()
                        val patchMap =
                            linkedMapOf<String, JSONObject>(
                                "email" to fsString(email),
                                "uid" to fsString(uid),
                                "likedSongs" to fsTrackArray(finalLikedList),
                                "history" to fsTrackArray(finalHistoryList),
                                "playlists" to fsPlaylistArray(finalPlaylists),
                                "updatedAt" to fsString(nowIso),
                            )
                        if (shouldPushStats) {
                            patchMap["stats"] = FandoListeningStatsCodec.toFirestoreValue(syncedStats)
                        }
                        patchFirestoreFields(
                            email = email,
                            idToken = token,
                            fields = patchMap,
                        )

                        context.dataStore.edit { editPrefs ->
                            editPrefs[FandoFirebaseLastSyncKey] = System.currentTimeMillis()
                            editPrefs[FandoFirebaseSyncedPlaylistIdsKey] =
                                serializeIdSet(finalPlaylists.map { it.id }.toSet())
                        }

                        FandoSyncSummary(
                            pulledLikedCount = pulledCount,
                            totalSyncedLikedCount = finalLikedList.size,
                            totalSyncedHistoryCount = finalHistoryList.size,
                            totalSyncedPlaylistCount = finalPlaylists.size,
                        )
                    }
                }
            }

        @OptIn(FlowPreview::class)
        suspend fun observeAndAutoSyncPlaylists() {
            combine(
                database.editablePlaylistsByCreateDateAsc(),
                database.allPlaylistSongMapsForDownloads(),
            ) { playlists, maps ->
                playlists.map { it.playlist.id to it.playlist.name } to
                    maps.map { "${it.playlistId}:${it.songId}:${it.position}" }
            }.distinctUntilChanged()
                .drop(1)
                .debounce(1_500L)
                .collect {
                    if (!isApplyingRemoteSync.get()) {
                        pushLocalPlaylistsToFirestore()
                    }
                }
        }

        suspend fun pushLocalPlaylistsToFirestore() {
            withContext(Dispatchers.IO) {
                syncMutex.withLock {
                    runCatching {
                        val prefs = context.dataStore.data.first()
                        val uid = prefs[FandoFirebaseUidKey].orEmpty()
                        val email = prefs[FandoFirebaseEmailKey].orEmpty()
                        if (uid.isBlank() || email.isBlank()) return@withLock

                        val token = ensureValidIdToken() ?: return@withLock
                        val ownerEmail = email.lowercase().trim()
                        val localPlaylists = buildWebPlaylistsFromLocal(ownerEmail)
                        val nowIso = Instant.now().toString()
                        patchFirestoreFields(
                            email = email,
                            idToken = token,
                            fields =
                                mapOf(
                                    "playlists" to fsPlaylistArray(localPlaylists),
                                    "updatedAt" to fsString(nowIso),
                                ),
                        )
                        context.dataStore.edit { editPrefs ->
                            editPrefs[FandoFirebaseSyncedPlaylistIdsKey] =
                                serializeIdSet(localPlaylists.map { it.id }.toSet())
                        }
                    }.onFailure {
                        Timber.v(it, "Failed to auto-push playlists to Fando's Music Firestore")
                    }
                }
            }
        }

        private suspend fun reconcilePlaylistsWithRemote(
            ownerEmail: String,
            remotePlaylists: List<FandoWebPlaylist>,
            previouslySyncedIds: Set<String>,
        ): List<FandoWebPlaylist> {
            isApplyingRemoteSync.set(true)
            try {
                val localEditable = loadSyncableLocalPlaylists()
                val localById = localEditable.associateBy { it.playlist.id }
                val remoteById = remotePlaylists.associateBy { it.id }

                // A) Delete local playlists that were previously synced but removed on Fando's Music Web
                localEditable.forEach { local ->
                    val id = local.playlist.id
                    if (id in previouslySyncedIds && !remoteById.containsKey(id)) {
                        runCatching { database.delete(local.playlist) }
                    }
                }

                // B) Pull remote playlists that are new (not deleted locally) and merge tracks for existing ones
                remotePlaylists.forEach { remote ->
                    val remoteId = remote.id.trim()
                    if (remoteId.isBlank()) return@forEach
                    val existingLocal = localById[remoteId]
                    if (existingLocal == null) {
                        if (remoteId in previouslySyncedIds) {
                            // Previously synced and deleted locally -> do not resurrect
                            return@forEach
                        }
                        val createdDateTime = epochMsToLocalDateTime(remote.createdAtMs)
                        val now = LocalDateTime.now()
                        database.insert(
                            PlaylistEntity(
                                id = remoteId,
                                name = remote.name.ifBlank { "Untitled Playlist" },
                                createdAt = createdDateTime,
                                lastUpdateTime = now,
                                isEditable = true,
                                bookmarkedAt = createdDateTime,
                                thumbnailUrl = remote.tracks.firstOrNull()?.thumbnail?.ifBlank { null },
                            ),
                        )
                        var position = 0
                        val insertedSongIds = HashSet<String>()
                        remote.tracks.forEach { track ->
                            val trackId = track.id.trim()
                            if (trackId.isBlank() || !insertedSongIds.add(trackId)) return@forEach
                            ensureSongInDatabase(track, markLiked = false)
                            database.insert(
                                PlaylistSongMap(
                                    playlistId = remoteId,
                                    songId = trackId,
                                    position = position++,
                                ),
                            )
                        }
                    } else {
                        // Exists both locally and remotely -> update name if changed on web & pull missing remote tracks
                        val trimmedRemoteName = remote.name.trim()
                        if (trimmedRemoteName.isNotBlank() && trimmedRemoteName != existingLocal.playlist.name) {
                            database.update(
                                existingLocal.playlist.copy(
                                    name = trimmedRemoteName,
                                    lastUpdateTime = LocalDateTime.now(),
                                ),
                            )
                        }
                        val localSongs = database.getPlaylistSongs(remoteId)
                        val existingSongIds = localSongs.map { it.song.song.id }.toHashSet()
                        var nextPos = (database.maxPlaylistSongPosition(remoteId) ?: -1) + 1
                        remote.tracks.forEach { track ->
                            val trackId = track.id.trim()
                            if (trackId.isBlank() || !existingSongIds.add(trackId)) return@forEach
                            ensureSongInDatabase(track, markLiked = false)
                            database.insert(
                                PlaylistSongMap(
                                    playlistId = remoteId,
                                    songId = trackId,
                                    position = nextPos++,
                                ),
                            )
                        }
                    }
                }

                return buildWebPlaylistsFromLocal(ownerEmail)
            } finally {
                isApplyingRemoteSync.set(false)
            }
        }

        private suspend fun loadSyncableLocalPlaylists(): List<Playlist> =
            database
                .editablePlaylistsByCreateDateAsc()
                .first()
                .filter { pl ->
                    !pl.playlist.isLocal &&
                        !pl.playlist.isHidden &&
                        pl.playlist.id != PlaylistEntity.LIKED_PLAYLIST_ID &&
                        pl.playlist.id != PlaylistEntity.DOWNLOADED_PLAYLIST_ID
                }

        private suspend fun buildWebPlaylistsFromLocal(ownerEmail: String): List<FandoWebPlaylist> {
            val localPlaylists = loadSyncableLocalPlaylists()
            return localPlaylists
                .map { playlist ->
                    val songs = database.getPlaylistSongs(playlist.playlist.id)
                    val tracks =
                        songs
                            .filter { !it.song.song.isLocal }
                            .map { ps ->
                                val s = ps.song
                                FandoWebTrack(
                                    id = s.song.id,
                                    title = s.song.title,
                                    uploaderName = s.artists.joinToString(", ") { it.name },
                                    thumbnail = s.song.thumbnailUrl.orEmpty(),
                                    url = "/watch?v=${s.song.id}",
                                    duration = s.song.duration.coerceAtLeast(0),
                                )
                            }
                    val createdMs =
                        playlist.playlist.createdAt
                            ?.atZone(ZoneId.systemDefault())
                            ?.toInstant()
                            ?.toEpochMilli()
                            ?: playlist.playlist.bookmarkedAt
                                ?.atZone(ZoneId.systemDefault())
                                ?.toInstant()
                                ?.toEpochMilli()
                            ?: System.currentTimeMillis()
                    FandoWebPlaylist(
                        id = playlist.playlist.id,
                        name = playlist.playlist.name,
                        description = "",
                        owner = ownerEmail,
                        createdAtMs = createdMs,
                        tracks = tracks,
                    )
                }.sortedByDescending { it.createdAtMs }
        }

        private suspend fun ensureSongInDatabase(
            remoteTrack: FandoWebTrack,
            markLiked: Boolean,
        ) {
            val trackId = remoteTrack.id.trim()
            if (trackId.isBlank()) return
            if (database.song(trackId).first() != null) return
            val now = LocalDateTime.now()
            database.insert(
                SongEntity(
                    id = trackId,
                    title = remoteTrack.title.ifBlank { trackId },
                    duration = remoteTrack.duration,
                    thumbnailUrl = remoteTrack.thumbnail.ifBlank { null },
                    liked = markLiked,
                    likedDate = if (markLiked) now else null,
                    inLibrary = if (markLiked) now else null,
                ),
            )
            if (remoteTrack.uploaderName.isNotBlank()) {
                val artistId = "fando_artist_${remoteTrack.uploaderName.lowercase().hashCode().toUInt()}"
                runCatching {
                    database.insert(
                        ArtistEntity(
                            id = artistId,
                            name = remoteTrack.uploaderName,
                        ),
                    )
                    database.insert(
                        SongArtistMap(
                            songId = trackId,
                            artistId = artistId,
                            position = 0,
                        ),
                    )
                }
            }
        }

        private fun epochMsToLocalDateTime(epochMs: Long): LocalDateTime =
            if (epochMs > 0L) {
                LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMs), ZoneId.systemDefault())
            } else {
                LocalDateTime.now()
            }

        private fun parseIdSet(raw: String?): Set<String> {
            if (raw.isNullOrBlank()) return emptySet()
            return runCatching {
                val arr = JSONArray(raw)
                val set = HashSet<String>(arr.length())
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i)
                    if (v.isNotBlank()) set.add(v)
                }
                set
            }.getOrDefault(emptySet())
        }

        private fun serializeIdSet(ids: Set<String>): String {
            val arr = JSONArray()
            ids.forEach { arr.put(it) }
            return arr.toString()
        }

        suspend fun signOut() {
            withContext(Dispatchers.IO) {
                context.dataStore.edit { prefs ->
                    prefs.remove(FandoFirebaseUidKey)
                    prefs.remove(FandoFirebaseEmailKey)
                    prefs.remove(FandoFirebaseNicknameKey)
                    prefs.remove(FandoFirebaseAvatarUrlKey)
                    prefs.remove(FandoFirebaseIdTokenKey)
                    prefs.remove(FandoFirebaseRefreshTokenKey)
                    prefs.remove(FandoFirebaseTokenExpiryKey)
                    prefs.remove(FandoFirebaseLastSyncKey)
                    prefs.remove(FandoFirebaseStatsJsonKey)
                    prefs.remove(FandoFirebaseSyncedPlaylistIdsKey)
                }
            }
        }

        private suspend fun loadOrCreateFirestoreProfile(
            uid: String,
            email: String,
            fallbackNickname: String,
            idToken: String,
            fallbackAvatarUrl: String = "",
        ): FandoFirebaseSession {
            val doc = runCatching { fetchFirestoreDocument(email, idToken) }.getOrNull()
            val fields = doc?.optJSONObject("fields")
            if (fields != null) {
                val nickname =
                    extractString(fields, "nickname")
                        .ifBlank { extractString(fields, "username") }
                        .ifBlank { fallbackNickname }
                val remoteAvatar = extractString(fields, "avatar_url")
                val avatar = remoteAvatar.ifBlank { fallbackAvatarUrl }
                val remoteStats = FandoListeningStatsCodec.fromFirestoreValue(fields.optJSONObject("stats"))
                context.dataStore.edit { prefs ->
                    prefs[FandoFirebaseNicknameKey] = nickname
                    prefs[FandoFirebaseAvatarUrlKey] = avatar
                    if (remoteStats != null) {
                        prefs[FandoFirebaseStatsJsonKey] = FandoListeningStatsCodec.toJson(remoteStats)
                    }
                }
                return FandoFirebaseSession(
                    uid = uid,
                    email = email,
                    nickname = nickname,
                    avatarUrl = avatar,
                    lastSyncEpochMs = 0L,
                )
            } else {
                val nowIso = Instant.now().toString()
                runCatching {
                    patchFirestoreFields(
                        email = email,
                        idToken = idToken,
                        fields =
                            mapOf(
                                "email" to fsString(email),
                                "uid" to fsString(uid),
                                "username" to fsString(fallbackNickname),
                                "nickname" to fsString(fallbackNickname),
                                "avatar_url" to fsString(fallbackAvatarUrl),
                                "createdAt" to fsString(nowIso),
                                "updatedAt" to fsString(nowIso),
                            ),
                    )
                }
                return FandoFirebaseSession(
                    uid = uid,
                    email = email,
                    nickname = fallbackNickname,
                    avatarUrl = fallbackAvatarUrl,
                    lastSyncEpochMs = 0L,
                )
            }
        }

        private suspend fun persistAuthTokens(
            uid: String,
            email: String,
            nickname: String,
            avatarUrl: String,
            idToken: String,
            refreshToken: String,
            expiresInSec: Long,
        ) {
            val expiryMs = System.currentTimeMillis() + (expiresInSec - 60L).coerceAtLeast(60L) * 1000L
            context.dataStore.edit { prefs ->
                prefs[FandoFirebaseUidKey] = uid
                prefs[FandoFirebaseEmailKey] = email
                prefs[FandoFirebaseNicknameKey] = nickname
                prefs[FandoFirebaseAvatarUrlKey] = avatarUrl
                prefs[FandoFirebaseIdTokenKey] = idToken
                prefs[FandoFirebaseRefreshTokenKey] = refreshToken
                prefs[FandoFirebaseTokenExpiryKey] = expiryMs
            }
        }

        suspend fun getValidAuthCredentials(): FandoFirebaseAuthCredentials? =
            withContext(Dispatchers.IO) {
                runCatching {
                    val prefs = context.dataStore.data.first()
                    val uid = prefs[FandoFirebaseUidKey].orEmpty().trim()
                    val email = prefs[FandoFirebaseEmailKey].orEmpty().trim()
                    if (uid.isBlank() || email.isBlank()) return@withContext null
                    val idToken = ensureValidIdToken()?.takeIf { it.isNotBlank() } ?: return@withContext null
                    val nickname =
                        prefs[FandoFirebaseNicknameKey]
                            .orEmpty()
                            .trim()
                            .ifBlank { email.substringBefore('@') }
                    FandoFirebaseAuthCredentials(
                        uid = uid,
                        email = email,
                        nickname = nickname,
                        idToken = idToken,
                    )
                }.getOrNull()
            }

        private suspend fun ensureValidIdToken(): String? {
            val prefs = context.dataStore.data.first()
            val cachedToken = prefs[FandoFirebaseIdTokenKey].orEmpty()
            val expiryMs = prefs[FandoFirebaseTokenExpiryKey] ?: 0L
            val refreshToken = prefs[FandoFirebaseRefreshTokenKey].orEmpty()
            if (cachedToken.isNotBlank() && System.currentTimeMillis() < expiryMs) {
                return cachedToken
            }
            if (refreshToken.isBlank()) return null

            val formBody =
                "grant_type=refresh_token&refresh_token=${Uri.encode(refreshToken)}"
                    .toRequestBody(formMediaType)
            val request =
                Request
                    .Builder()
                    .url("${FandoFirebaseConfig.SECURE_TOKEN_URL}?key=${FandoFirebaseConfig.API_KEY}")
                    .post(formBody)
                    .build()
            httpClient.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    Timber.w("Firebase token refresh failed: ${response.code}")
                    return null
                }
                val json = JSONObject(raw)
                val newIdToken =
                    json
                        .optString("id_token")
                        .takeIf { it.isNotBlank() && it != "null" }
                        .orEmpty()
                val newRefreshToken =
                    json
                        .optString("refresh_token")
                        .takeIf { it.isNotBlank() && it != "null" }
                        ?: refreshToken
                val expiresInSec = json.optString("expires_in", "3600").toLongOrNull() ?: 3600L
                if (newIdToken.isBlank()) return null

                val newExpiry = System.currentTimeMillis() + (expiresInSec - 60L).coerceAtLeast(60L) * 1000L
                context.dataStore.edit { editPrefs ->
                    editPrefs[FandoFirebaseIdTokenKey] = newIdToken
                    editPrefs[FandoFirebaseRefreshTokenKey] = newRefreshToken
                    editPrefs[FandoFirebaseTokenExpiryKey] = newExpiry
                }
                return newIdToken
            }
        }

        private fun fetchFirestoreDocument(
            email: String,
            idToken: String,
        ): JSONObject? {
            val docKey = Uri.encode(email.lowercase().trim())
            val url = "${FandoFirebaseConfig.FIRESTORE_DOCUMENTS_BASE}/users/$docKey"
            val request =
                Request
                    .Builder()
                    .url(url)
                    .header("Authorization", "Bearer $idToken")
                    .get()
                    .build()
            httpClient.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (response.code == 404) return null
                if (!response.isSuccessful) {
                    throw IllegalStateException("Firestore read failed (${response.code})")
                }
                return JSONObject(raw)
            }
        }

        private fun patchFirestoreFields(
            email: String,
            idToken: String,
            fields: Map<String, JSONObject>,
        ) {
            val docKey = Uri.encode(email.lowercase().trim())
            val maskQuery =
                fields.keys.joinToString("&") { key ->
                    "updateMask.fieldPaths=${Uri.encode(key)}"
                }
            val url = "${FandoFirebaseConfig.FIRESTORE_DOCUMENTS_BASE}/users/$docKey?$maskQuery"
            val fieldsObj = JSONObject()
            fields.forEach { (k, v) -> fieldsObj.put(k, v) }
            val bodyObj = JSONObject().put("fields", fieldsObj)

            val request =
                Request
                    .Builder()
                    .url(url)
                    .header("Authorization", "Bearer $idToken")
                    .patch(bodyObj.toString().toRequestBody(jsonMediaType))
                    .build()
            httpClient.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    Timber.w("Firestore patch error ${response.code}: $raw")
                    throw IllegalStateException("Cloud sync failed (${response.code})")
                }
            }
        }

        private fun postJson(
            url: String,
            body: JSONObject,
        ): JSONObject {
            val request =
                Request
                    .Builder()
                    .url(url)
                    .post(body.toString().toRequestBody(jsonMediaType))
                    .build()
            httpClient.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                val json = runCatching { JSONObject(raw) }.getOrElse { JSONObject() }
                if (!response.isSuccessful) {
                    val code = json.optJSONObject("error")?.optString("message").orEmpty()
                    throw IllegalStateException(mapFirebaseError(code))
                }
                return json
            }
        }

        private fun mapFirebaseError(code: String): String =
            when {
                code.contains("EMAIL_NOT_FOUND") -> "Email is not registered."
                code.contains("INVALID_PASSWORD") -> "Incorrect password."
                code.contains("INVALID_LOGIN_CREDENTIALS") -> "Invalid email or password."
                code.contains("EMAIL_EXISTS") -> "This email is already registered."
                code.contains("WEAK_PASSWORD") -> "Password should be at least 6 characters."
                code.contains("INVALID_EMAIL") -> "Please enter a valid email address."
                code.contains("USER_DISABLED") -> "This account has been disabled."
                code.contains("TOO_MANY_ATTEMPTS_TRY_LATER") -> "Too many attempts. Please try again later."
                code.isNotBlank() -> code
                else -> "Authentication failed. Please check your internet connection."
            }

        private fun fsString(value: String): JSONObject = JSONObject().put("stringValue", value)

        private fun fsInteger(value: Long): JSONObject = JSONObject().put("integerValue", value.toString())

        private fun fsTrackArray(tracks: List<FandoWebTrack>): JSONObject {
            val values = JSONArray()
            tracks.forEach { track ->
                val mapFields =
                    JSONObject()
                        .put("id", fsString(track.id))
                        .put("title", fsString(track.title))
                        .put("uploaderName", fsString(track.uploaderName))
                        .put("thumbnail", fsString(track.thumbnail))
                        .put("url", fsString(track.url))
                        .put("duration", fsInteger(track.duration.toLong()))
                values.put(
                    JSONObject().put(
                        "mapValue",
                        JSONObject().put("fields", mapFields),
                    ),
                )
            }
            return JSONObject().put(
                "arrayValue",
                JSONObject().put("values", values),
            )
        }

        private fun fsPlaylistArray(playlists: List<FandoWebPlaylist>): JSONObject {
            val values = JSONArray()
            playlists.forEach { pl ->
                val mapFields =
                    JSONObject()
                        .put("id", fsString(pl.id))
                        .put("name", fsString(pl.name))
                        .put("description", fsString(pl.description))
                        .put("owner", fsString(pl.owner))
                        .put("createdAtMs", fsInteger(pl.createdAtMs))
                        .put("tracks", fsTrackArray(pl.tracks))
                values.put(
                    JSONObject().put(
                        "mapValue",
                        JSONObject().put("fields", mapFields),
                    ),
                )
            }
            return JSONObject().put(
                "arrayValue",
                JSONObject().put("values", values),
            )
        }

        private fun parsePlaylistArray(fieldObj: JSONObject?): List<FandoWebPlaylist> {
            val values = fieldObj?.optJSONObject("arrayValue")?.optJSONArray("values") ?: return emptyList()
            val result = ArrayList<FandoWebPlaylist>(values.length())
            for (i in 0 until values.length()) {
                val mapFields = values.optJSONObject(i)?.optJSONObject("mapValue")?.optJSONObject("fields") ?: continue
                val id = extractString(mapFields, "id").trim()
                val name = extractString(mapFields, "name").trim()
                if (id.isBlank() || name.isBlank()) continue
                val description = extractString(mapFields, "description")
                val owner = extractString(mapFields, "owner")
                val createdAtMs = extractLong(mapFields, "createdAtMs")
                val tracks = parseTrackArray(mapFields.optJSONObject("tracks"))
                result.add(
                    FandoWebPlaylist(
                        id = id,
                        name = name,
                        description = description,
                        owner = owner,
                        createdAtMs = createdAtMs,
                        tracks = tracks,
                    ),
                )
            }
            return result
        }

        private fun parseTrackArray(fieldObj: JSONObject?): List<FandoWebTrack> {
            val values = fieldObj?.optJSONObject("arrayValue")?.optJSONArray("values") ?: return emptyList()
            val result = ArrayList<FandoWebTrack>(values.length())
            for (i in 0 until values.length()) {
                val mapFields = values.optJSONObject(i)?.optJSONObject("mapValue")?.optJSONObject("fields") ?: continue
                val rawId = extractString(mapFields, "id")
                val rawUrl = extractString(mapFields, "url")
                val resolvedId =
                    rawId.ifBlank {
                        rawUrl.substringAfter("v=", "").substringBefore("&")
                    }
                if (resolvedId.isBlank()) continue
                result.add(
                    FandoWebTrack(
                        id = resolvedId,
                        title = extractString(mapFields, "title"),
                        uploaderName = extractString(mapFields, "uploaderName"),
                        thumbnail = extractString(mapFields, "thumbnail"),
                        url = rawUrl.ifBlank { "/watch?v=$resolvedId" },
                        duration = extractInt(mapFields, "duration"),
                    ),
                )
            }
            return result
        }

        private fun extractString(
            fields: JSONObject,
            key: String,
        ): String = fields.optJSONObject(key)?.optString("stringValue").orEmpty()

        private fun extractInt(
            fields: JSONObject,
            key: String,
        ): Int = extractLong(fields, key).toInt()

        private fun extractLong(
            fields: JSONObject,
            key: String,
        ): Long {
            val obj = fields.optJSONObject(key) ?: return 0L
            obj.optString("integerValue").toLongOrNull()?.let { return it }
            val dbl = obj.optDouble("doubleValue", Double.NaN)
            return if (!dbl.isNaN()) dbl.toLong() else 0L
        }

        private suspend inline fun <T> runCatchingAuth(crossinline block: suspend () -> T): Result<T> =
            try {
                Result.success(block())
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                Timber.w(t, "FandoFirebaseRepository error")
                Result.failure(t)
            }
    }
