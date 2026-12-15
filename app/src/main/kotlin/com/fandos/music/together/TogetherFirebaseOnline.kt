/*
 * Fando's Music — Firebase Firestore Listening Together Engine
 * Shared real-time Online backend for Android & fandomusic.web.app
 */

package com.fandos.music.together

import com.fandos.music.auth.FandoFirebaseAuthCredentials
import com.fandos.music.auth.FandoFirebaseConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import timber.log.Timber
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.abs

object TogetherFirebaseCodeGenerator {
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val random = SecureRandom()

    fun generate(length: Int = 6): String =
        buildString(length) {
            repeat(length) {
                append(ALPHABET[random.nextInt(ALPHABET.length)])
            }
        }
}

@Serializable
internal data class TogetherAddTrackCommandPayload(
    val track: TogetherTrack,
    val mode: AddTrackMode,
)

@Serializable
internal data class TogetherHostTransferCommandPayload(
    val participantId: String,
)

class TogetherFirebaseException(
    message: String,
    val statusCode: Int? = null,
    cause: Throwable? = null,
) : Exception(message, cause)

internal class TogetherFirebaseRestClient(
    private val getCredentials: suspend () -> FandoFirebaseAuthCredentials?,
) {
    private val client: OkHttpClient =
        OkHttpClient
            .Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun encodeSegment(segment: String): String =
        URLEncoder.encode(segment, StandardCharsets.UTF_8.name()).replace("+", "%20")

    private fun documentUrl(vararg pathSegments: String): String {
        val joined = pathSegments.joinToString("/") { encodeSegment(it) }
        return "${FandoFirebaseConfig.FIRESTORE_DOCUMENTS_BASE}/$joined"
    }

    private suspend fun requireToken(): String =
        getCredentials()?.idToken?.takeIf { it.isNotBlank() }
            ?: throw TogetherFirebaseException("Sign in to Fando's Music first", statusCode = 401)

    suspend fun getDocument(vararg pathSegments: String): Map<String, Any?>? =
        withContext(Dispatchers.IO) {
            val token = requireToken()
            val req =
                Request
                    .Builder()
                    .url(documentUrl(*pathSegments))
                    .header("Authorization", "Bearer $token")
                    .get()
                    .build()
            client.newCall(req).execute().use { resp ->
                if (resp.code == 404) return@withContext null
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw TogetherFirebaseException(parseFirestoreError(resp.code, raw), statusCode = resp.code)
                }
                val json = JSONObject(raw)
                decodeFields(json.optJSONObject("fields"))
            }
        }

    suspend fun patchDocument(
        pathSegments: Array<String>,
        fields: Map<String, Any?>,
        updateMask: List<String>? = null,
    ) = withContext(Dispatchers.IO) {
        val token = requireToken()
        val base = documentUrl(*pathSegments)
        val url =
            if (!updateMask.isNullOrEmpty()) {
                val query = updateMask.joinToString("&") { "updateMask.fieldPaths=${encodeSegment(it)}" }
                "$base?$query"
            } else {
                base
            }
        val bodyObj = JSONObject().put("fields", encodeFields(fields))
        val req =
            Request
                .Builder()
                .url(url)
                .header("Authorization", "Bearer $token")
                .patch(bodyObj.toString().toRequestBody(jsonMediaType))
                .build()
        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw TogetherFirebaseException(parseFirestoreError(resp.code, raw), statusCode = resp.code)
            }
        }
    }

    suspend fun listCollection(
        vararg collectionSegments: String,
        pageSize: Int = 100,
    ): List<Pair<String, Map<String, Any?>>> =
        withContext(Dispatchers.IO) {
            val token = requireToken()
            val url = "${documentUrl(*collectionSegments)}?pageSize=$pageSize"
            val req =
                Request
                    .Builder()
                    .url(url)
                    .header("Authorization", "Bearer $token")
                    .get()
                    .build()
            client.newCall(req).execute().use { resp ->
                if (resp.code == 404) return@withContext emptyList()
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw TogetherFirebaseException(parseFirestoreError(resp.code, raw), statusCode = resp.code)
                }
                val json = JSONObject(raw)
                val docs = json.optJSONArray("documents") ?: return@withContext emptyList()
                buildList(docs.length()) {
                    for (i in 0 until docs.length()) {
                        val docObj = docs.optJSONObject(i) ?: continue
                        val name = docObj.optString("name")
                        val docId = name.substringAfterLast('/')
                        val fields = decodeFields(docObj.optJSONObject("fields"))
                        if (docId.isNotBlank()) add(docId to fields)
                    }
                }
            }
        }

    suspend fun deleteDocument(vararg pathSegments: String) =
        withContext(Dispatchers.IO) {
            val token = requireToken()
            val req =
                Request
                    .Builder()
                    .url(documentUrl(*pathSegments))
                    .header("Authorization", "Bearer $token")
                    .delete()
                    .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 404) {
                    val raw = resp.body?.string().orEmpty()
                    Timber.tag("Together").v("deleteDocument failed (${resp.code}): $raw")
                }
            }
        }

    fun close() {
        runCatching {
            client.dispatcher.executorService.shutdown()
            client.connectionPool.evictAll()
        }
    }

    private fun parseFirestoreError(
        code: Int,
        raw: String,
    ): String {
        val message =
            runCatching {
                JSONObject(raw).optJSONObject("error")?.optString("message")?.trim()
            }.getOrNull().orEmpty()
        return when (code) {
            401 -> "Please sign in to your Fando's Music account"
            403 -> message.ifBlank { "Firestore permission denied. Please check your Fando's Music login and Firestore rules." }
            404 -> "Session not found"
            else -> message.ifBlank { "Server error ($code)" }
        }
    }

    private fun encodeFields(fields: Map<String, Any?>): JSONObject {
        val obj = JSONObject()
        fields.forEach { (key, value) ->
            when (value) {
                null -> obj.put(key, JSONObject().put("nullValue", JSONObject.NULL))
                is String -> obj.put(key, JSONObject().put("stringValue", value))
                is Boolean -> obj.put(key, JSONObject().put("booleanValue", value))
                is Int -> obj.put(key, JSONObject().put("integerValue", value.toString()))
                is Long -> obj.put(key, JSONObject().put("integerValue", value.toString()))
                is Double -> obj.put(key, JSONObject().put("doubleValue", value))
                else -> obj.put(key, JSONObject().put("stringValue", value.toString()))
            }
        }
        return obj
    }

    private fun decodeFields(fieldsObj: JSONObject?): Map<String, Any?> {
        if (fieldsObj == null) return emptyMap()
        val result = LinkedHashMap<String, Any?>()
        val keys = fieldsObj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val v = fieldsObj.optJSONObject(key) ?: continue
            result[key] =
                when {
                    v.has("stringValue") -> v.optString("stringValue")
                    v.has("booleanValue") -> v.optBoolean("booleanValue")
                    v.has("integerValue") -> v.optString("integerValue").toLongOrNull() ?: 0L
                    v.has("doubleValue") -> v.optDouble("doubleValue")
                    v.has("nullValue") -> null
                    else -> null
                }
        }
        return result
    }
}

class TogetherFirebaseHost(
    externalScope: CoroutineScope,
    val sessionId: String,
    val code: String,
    private val hostUid: String,
    private val hostId: String,
    private val hostDisplayName: String,
    initialSettings: TogetherRoomSettings,
    getCredentials: suspend () -> FandoFirebaseAuthCredentials?,
) {
    private val rest = TogetherFirebaseRestClient(getCredentials)
    private val scope = CoroutineScope(externalScope.coroutineContext + SupervisorJob())
    private val mutex = Mutex()

    private var settings: TogetherRoomSettings = initialSettings
    private var authorityParticipantId: String = hostId
    private var pollJob: Job? = null

    @Volatile
    private var isStopping: Boolean = false

    @Volatile
    var isConnected: Boolean = false
        private set

    private data class GuestRecord(
        val participantId: String,
        val uid: String,
        val clientId: String,
        val name: String,
        var pending: Boolean,
        var lastSeenMs: Long,
    )

    private val guests = LinkedHashMap<String, GuestRecord>()
    private val bannedKeys = ConcurrentHashMap.newKeySet<String>()
    private val processedCommandIds = ConcurrentHashMap.newKeySet<String>()

    @Volatile
    private var lastParticipants: List<TogetherParticipant> = emptyList()

    private var lastBroadcastSignature: String = ""
    private var lastBroadcastAtMs: Long = 0L
    private var lastBroadcastPositionMs: Long = -1L
    private var lastRemoteUpdatedAtMs: Long = 0L

    var onEvent: ((TogetherServerEvent) -> Unit)? = null

    fun currentParticipants(): List<TogetherParticipant> = lastParticipants

    suspend fun currentSettings(): TogetherRoomSettings = mutex.withLock { settings }

    suspend fun start(initialRoomState: TogetherRoomState) {
        isStopping = false
        rebuildParticipantsSnapshot()
        val now = System.currentTimeMillis()
        val roomState =
            initialRoomState.copy(
                sessionId = sessionId,
                hostId = hostId,
                participants = lastParticipants,
                settings = settings,
                sentAtElapsedRealtimeMs = now,
            )
        rest.patchDocument(
            pathSegments = arrayOf("together_rooms", code),
            fields =
                mapOf(
                    "sessionId" to sessionId,
                    "code" to code,
                    "active" to true,
                    "hostUid" to hostUid,
                    "hostParticipantId" to hostId,
                    "authorityParticipantId" to hostId,
                    "hostDisplayName" to hostDisplayName,
                    "settingsJson" to TogetherJson.json.encodeToString(TogetherRoomSettings.serializer(), settings),
                    "roomStateJson" to TogetherJson.json.encodeToString(TogetherRoomState.serializer(), roomState),
                    "createdAtMs" to now,
                    "updatedAtMs" to now,
                ),
        )
        isConnected = true
        lastBroadcastAtMs = now
        lastBroadcastPositionMs = roomState.positionMs
        lastBroadcastSignature = stateSignature(roomState)
        onEvent?.invoke(TogetherServerEvent.HostConnected)

        pollJob?.cancel()
        pollJob =
            scope.launch {
                while (isActive && !isStopping) {
                    try {
                        pollParticipants()
                        pollCommands()
                        pollTransferredAuthorityState()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        Timber.tag("Together").v(e, "Firebase host poll warning")
                    }
                    delay(850L)
                }
            }
    }

    suspend fun updateSettings(newSettings: TogetherRoomSettings) {
        mutex.withLock {
            settings = newSettings
            lastBroadcastSignature = ""
        }
        if (isStopping || !isConnected) return
        runCatching {
            rest.patchDocument(
                pathSegments = arrayOf("together_rooms", code),
                fields =
                    mapOf(
                        "settingsJson" to TogetherJson.json.encodeToString(TogetherRoomSettings.serializer(), newSettings),
                        "updatedAtMs" to System.currentTimeMillis(),
                    ),
                updateMask = listOf("settingsJson", "updatedAtMs"),
            )
        }
    }

    suspend fun broadcastRoomState(
        state: TogetherRoomState,
        force: Boolean = false,
    ) {
        if (isStopping || !isConnected) return
        val (snapshotSettings, activeHostId) = mutex.withLock { settings to authorityParticipantId }
        if (activeHostId != hostId) return

        rebuildParticipantsSnapshot()
        val now = System.currentTimeMillis()
        val roomState =
            state.copy(
                sessionId = sessionId,
                hostId = activeHostId,
                settings = snapshotSettings,
                participants = lastParticipants,
                sentAtElapsedRealtimeMs = now,
            )

        val sig = stateSignature(roomState)
        val elapsedSinceLast = now - lastBroadcastAtMs
        val expectedPos =
            if (roomState.isPlaying && lastBroadcastPositionMs >= 0L) {
                lastBroadcastPositionMs + elapsedSinceLast
            } else {
                lastBroadcastPositionMs
            }
        val positionJumped = lastBroadcastPositionMs < 0L || abs(roomState.positionMs - expectedPos) > 1_800L
        val heartbeatIntervalMs = if (roomState.isPlaying) 2_000L else 6_000L

        if (!force && sig == lastBroadcastSignature && !positionJumped && elapsedSinceLast < heartbeatIntervalMs) {
            return
        }

        lastBroadcastSignature = sig
        lastBroadcastAtMs = now
        lastBroadcastPositionMs = roomState.positionMs

        runCatching {
            rest.patchDocument(
                pathSegments = arrayOf("together_rooms", code),
                fields =
                    mapOf(
                        "authorityParticipantId" to activeHostId,
                        "settingsJson" to TogetherJson.json.encodeToString(TogetherRoomSettings.serializer(), snapshotSettings),
                        "roomStateJson" to TogetherJson.json.encodeToString(TogetherRoomState.serializer(), roomState),
                        "updatedAtMs" to now,
                    ),
                updateMask = listOf("authorityParticipantId", "settingsJson", "roomStateJson", "updatedAtMs"),
            )
        }.onFailure {
            Timber.tag("Together").v(it, "Firebase host broadcast failed")
        }
    }

    suspend fun approveParticipant(
        participantId: String,
        approved: Boolean,
    ) {
        val guest = mutex.withLock { guests[participantId] } ?: return
        val newStatus = if (approved) "approved" else "rejected"
        runCatching {
            rest.patchDocument(
                pathSegments = arrayOf("together_rooms", code, "participants", participantId),
                fields = mapOf("status" to newStatus),
                updateMask = listOf("status"),
            )
        }
        if (approved) {
            mutex.withLock {
                guest.pending = false
                lastBroadcastSignature = ""
            }
            rebuildParticipantsSnapshot()
            onEvent?.invoke(
                TogetherServerEvent.ParticipantJoined(
                    TogetherParticipant(
                        id = participantId,
                        name = guest.name,
                        isHost = false,
                        isPending = false,
                        isConnected = true,
                    ),
                ),
            )
        } else {
            mutex.withLock {
                guests.remove(participantId)
                lastBroadcastSignature = ""
            }
            rebuildParticipantsSnapshot()
            onEvent?.invoke(TogetherServerEvent.ParticipantLeft(participantId, "Not approved"))
        }
    }

    suspend fun kickParticipant(
        participantId: String,
        reason: String? = null,
    ) {
        val guest = mutex.withLock { guests.remove(participantId) } ?: return
        runCatching {
            rest.patchDocument(
                pathSegments = arrayOf("together_rooms", code, "participants", participantId),
                fields = mapOf("status" to "kicked"),
                updateMask = listOf("status"),
            )
        }
        reclaimAuthorityIfNeeded(participantId)
        mutex.withLock { lastBroadcastSignature = "" }
        rebuildParticipantsSnapshot()
        onEvent?.invoke(TogetherServerEvent.ParticipantLeft(participantId, reason ?: "Kicked"))
    }

    suspend fun banParticipant(
        participantId: String,
        reason: String? = null,
    ) {
        val guest = mutex.withLock { guests.remove(participantId) } ?: return
        if (guest.uid.isNotBlank()) bannedKeys.add("uid:${guest.uid}")
        if (guest.clientId.isNotBlank()) bannedKeys.add("cid:${guest.clientId}")
        runCatching {
            rest.patchDocument(
                pathSegments = arrayOf("together_rooms", code, "participants", participantId),
                fields = mapOf("status" to "banned"),
                updateMask = listOf("status"),
            )
        }
        reclaimAuthorityIfNeeded(participantId)
        mutex.withLock { lastBroadcastSignature = "" }
        rebuildParticipantsSnapshot()
        onEvent?.invoke(TogetherServerEvent.ParticipantLeft(participantId, reason ?: "Banned"))
    }

    suspend fun transferHostOwnership(participantId: String) {
        val targetId = participantId.trim()
        if (targetId.isBlank()) return
        val canTransfer =
            mutex.withLock {
                if (targetId == hostId) {
                    authorityParticipantId = hostId
                    lastBroadcastSignature = ""
                    true
                } else {
                    val guest = guests[targetId]
                    if (guest != null && !guest.pending) {
                        authorityParticipantId = targetId
                        lastBroadcastSignature = ""
                        true
                    } else {
                        false
                    }
                }
            }
        if (!canTransfer) return
        rebuildParticipantsSnapshot()
        runCatching {
            rest.patchDocument(
                pathSegments = arrayOf("together_rooms", code),
                fields =
                    mapOf(
                        "authorityParticipantId" to targetId,
                        "updatedAtMs" to System.currentTimeMillis(),
                    ),
                updateMask = listOf("authorityParticipantId", "updatedAtMs"),
            )
        }
        onEvent?.invoke(TogetherServerEvent.HostTransferred(targetId))
    }

    suspend fun disconnect(endRoom: Boolean = true) {
        isStopping = true
        isConnected = false
        pollJob?.cancel()
        runCatching { pollJob?.cancelAndJoin() }
        pollJob = null
        if (endRoom) {
            runCatching {
                rest.patchDocument(
                    pathSegments = arrayOf("together_rooms", code),
                    fields =
                        mapOf(
                            "active" to false,
                            "updatedAtMs" to System.currentTimeMillis(),
                        ),
                    updateMask = listOf("active", "updatedAtMs"),
                )
            }
        }
        mutex.withLock {
            guests.clear()
            lastParticipants = emptyList()
        }
        rest.close()
    }

    private suspend fun reclaimAuthorityIfNeeded(departedParticipantId: String) {
        val reclaimed =
            mutex.withLock {
                if (authorityParticipantId == departedParticipantId) {
                    authorityParticipantId = hostId
                    true
                } else {
                    false
                }
            }
        if (reclaimed) {
            runCatching {
                rest.patchDocument(
                    pathSegments = arrayOf("together_rooms", code),
                    fields =
                        mapOf(
                            "authorityParticipantId" to hostId,
                            "updatedAtMs" to System.currentTimeMillis(),
                        ),
                    updateMask = listOf("authorityParticipantId", "updatedAtMs"),
                )
            }
            onEvent?.invoke(TogetherServerEvent.HostTransferred(hostId))
        }
    }

    private suspend fun pollParticipants() {
        val docs = rest.listCollection("together_rooms", code, "participants")
        val now = System.currentTimeMillis()
        val requireApproval = mutex.withLock { settings.requireHostApprovalToJoin }
        val activeIds = HashSet<String>()
        val eventsToEmit = mutableListOf<TogetherServerEvent>()
        var changed = false

        for ((docId, fields) in docs) {
            val pid = (fields["participantId"] as? String)?.takeIf { it.isNotBlank() } ?: docId
            if (pid == hostId) continue
            val uid = (fields["uid"] as? String).orEmpty()
            val clientId = (fields["clientId"] as? String).orEmpty()
            val name = (fields["name"] as? String)?.trim().orEmpty().ifBlank { "Guest" }
            val status = (fields["status"] as? String).orEmpty()
            val lastSeenMs = (fields["lastSeenMs"] as? Long) ?: (fields["joinedAtMs"] as? Long) ?: now

            if (status == "left" || status == "rejected" || status == "kicked" || status == "banned") {
                continue
            }

            if ((uid.isNotBlank() && bannedKeys.contains("uid:$uid")) ||
                (clientId.isNotBlank() && bannedKeys.contains("cid:$clientId"))
            ) {
                runCatching {
                    rest.patchDocument(
                        pathSegments = arrayOf("together_rooms", code, "participants", pid),
                        fields = mapOf("status" to "banned"),
                        updateMask = listOf("status"),
                    )
                }
                continue
            }

            if (now - lastSeenMs > 40_000L) {
                continue
            }

            activeIds.add(pid)
            val isPending = status == "pending" && requireApproval
            val existing = mutex.withLock { guests[pid] }
            if (existing == null) {
                val record =
                    GuestRecord(
                        participantId = pid,
                        uid = uid,
                        clientId = clientId,
                        name = name,
                        pending = isPending,
                        lastSeenMs = lastSeenMs,
                    )
                mutex.withLock { guests[pid] = record }
                changed = true
                if (status == "pending" && !requireApproval) {
                    runCatching {
                        rest.patchDocument(
                            pathSegments = arrayOf("together_rooms", code, "participants", pid),
                            fields = mapOf("status" to "approved"),
                            updateMask = listOf("status"),
                        )
                    }
                }
                val participant =
                    TogetherParticipant(
                        id = pid,
                        name = name,
                        isHost = false,
                        isPending = isPending,
                        isConnected = true,
                    )
                eventsToEmit.add(
                    if (isPending) {
                        TogetherServerEvent.JoinRequested(participant)
                    } else {
                        TogetherServerEvent.ParticipantJoined(participant)
                    },
                )
            } else {
                existing.lastSeenMs = lastSeenMs
            }
        }

        val removedIds = mutableListOf<String>()
        mutex.withLock {
            val iter = guests.entries.iterator()
            while (iter.hasNext()) {
                val entry = iter.next()
                if (!activeIds.contains(entry.key)) {
                    removedIds.add(entry.key)
                    iter.remove()
                    changed = true
                }
            }
            if (changed) lastBroadcastSignature = ""
        }

        if (changed) {
            rebuildParticipantsSnapshot()
        }

        for (removedId in removedIds) {
            reclaimAuthorityIfNeeded(removedId)
            eventsToEmit.add(TogetherServerEvent.ParticipantLeft(removedId, "Left"))
        }

        eventsToEmit.forEach { onEvent?.invoke(it) }
    }

    private suspend fun pollCommands() {
        val docs = rest.listCollection("together_rooms", code, "commands", pageSize = 40)
        if (docs.isEmpty()) return

        val ordered = docs.sortedBy { (_, fields) -> (fields["createdAtMs"] as? Long) ?: 0L }
        val activeAuthority = mutex.withLock { authorityParticipantId }
        if (activeAuthority != hostId) return

        for ((docId, fields) in ordered) {
            if (!processedCommandIds.add(docId)) continue
            val senderId = (fields["senderParticipantId"] as? String).orEmpty()
            val kind = (fields["kind"] as? String).orEmpty()
            val payloadJson = (fields["payloadJson"] as? String).orEmpty()

            val sender = mutex.withLock { guests[senderId] }
            runCatching { rest.deleteDocument("together_rooms", code, "commands", docId) }

            if (sender == null || sender.pending) continue

            when (kind) {
                "control" -> {
                    val action =
                        runCatching { TogetherJson.json.decodeFromString(ControlAction.serializer(), payloadJson) }
                            .getOrNull()
                            ?: continue
                    onEvent?.invoke(
                        TogetherServerEvent.ControlRequested(
                            ControlRequest(sessionId = sessionId, participantId = senderId, action = action),
                        ),
                    )
                }

                "add_track" -> {
                    val addPayload =
                        runCatching {
                            TogetherJson.json.decodeFromString(TogetherAddTrackCommandPayload.serializer(), payloadJson)
                        }.getOrNull()
                            ?: continue
                    onEvent?.invoke(
                        TogetherServerEvent.AddTrackRequested(
                            AddTrackRequest(
                                sessionId = sessionId,
                                participantId = senderId,
                                track = addPayload.track,
                                mode = addPayload.mode,
                            ),
                        ),
                    )
                }

                "host_transfer" -> {
                    val transferPayload =
                        runCatching {
                            TogetherJson.json.decodeFromString(TogetherHostTransferCommandPayload.serializer(), payloadJson)
                        }.getOrNull()
                            ?: continue
                    if (senderId == activeAuthority) {
                        transferHostOwnership(transferPayload.participantId)
                    }
                }
            }
        }
    }

    private suspend fun pollTransferredAuthorityState() {
        val activeAuthority = mutex.withLock { authorityParticipantId }
        if (activeAuthority == hostId) return

        val doc = rest.getDocument("together_rooms", code) ?: return
        val remoteAuthority = (doc["authorityParticipantId"] as? String)?.takeIf { it.isNotBlank() }
        if (remoteAuthority != null && remoteAuthority != activeAuthority) {
            mutex.withLock { authorityParticipantId = remoteAuthority }
            rebuildParticipantsSnapshot()
            onEvent?.invoke(TogetherServerEvent.HostTransferred(remoteAuthority))
        }
        val updatedAtMs = (doc["updatedAtMs"] as? Long) ?: 0L
        if (updatedAtMs > lastRemoteUpdatedAtMs) {
            val roomStateRaw = (doc["roomStateJson"] as? String).orEmpty()
            val decoded =
                runCatching { TogetherJson.json.decodeFromString(TogetherRoomState.serializer(), roomStateRaw) }
                    .getOrNull()
            if (decoded != null && decoded.hostId != hostId) {
                lastRemoteUpdatedAtMs = updatedAtMs
                onEvent?.invoke(
                    TogetherServerEvent.RoomStateReceived(
                        decoded.copy(participants = lastParticipants),
                    ),
                )
            }
        }
    }

    private fun rebuildParticipantsSnapshot() {
        val activeHostId = authorityParticipantId
        val host =
            TogetherParticipant(
                id = hostId,
                name = hostDisplayName,
                isHost = activeHostId == hostId,
                isPending = false,
                isConnected = true,
            )
        val guestList =
            guests.values
                .sortedBy { it.name.lowercase() }
                .map {
                    TogetherParticipant(
                        id = it.participantId,
                        name = it.name,
                        isHost = it.participantId == activeHostId,
                        isPending = it.pending,
                        isConnected = true,
                    )
                }
        lastParticipants =
            buildList {
                add(host)
                addAll(guestList)
            }
    }

    private fun stateSignature(state: TogetherRoomState): String =
        buildString {
            append(state.hostId)
            append('|')
            append(state.queueHash)
            append('|')
            append(state.currentIndex)
            append('|')
            append(state.isPlaying)
            append('|')
            append(state.repeatMode)
            append('|')
            append(state.shuffleEnabled)
            append('|')
            append(state.settings)
            append('|')
            append(state.participants.joinToString(",") { "${it.id}:${it.isHost}:${it.isPending}:${it.name}" })
        }
}

class TogetherFirebaseGuest(
    externalScope: CoroutineScope,
    val code: String,
    private val clientId: String,
    private val displayName: String,
    private val getCredentials: suspend () -> FandoFirebaseAuthCredentials?,
) {
    private val rest = TogetherFirebaseRestClient(getCredentials)
    private val scope = CoroutineScope(externalScope.coroutineContext + SupervisorJob())
    private val _events = MutableSharedFlow<TogetherClientEvent>(extraBufferCapacity = 64)
    val events = _events.asSharedFlow()

    private var pollJob: Job? = null
    private var sessionId: String = ""
    private var selfParticipantId: String = ""
    private var selfUid: String = ""
    private var lastAuthorityId: String? = null
    private var lastRoomUpdatedAtMs: Long = 0L
    private var lastHeartbeatAtMs: Long = 0L
    private val processedCommandIds = ConcurrentHashMap.newKeySet<String>()

    @Volatile
    private var isDisconnecting: Boolean = false

    fun connect() {
        scope.launch {
            isDisconnecting = false
            try {
                val creds =
                    getCredentials()
                        ?: throw TogetherFirebaseException("Please sign in to your Fando's Music account", statusCode = 401)
                selfUid = creds.uid
                val shortClient = clientId.filter { it.isLetterOrDigit() }.take(8).ifBlank { UUID.randomUUID().toString().take(8) }
                selfParticipantId = "${creds.uid}_$shortClient"

                val roomDoc =
                    rest.getDocument("together_rooms", code)
                        ?: throw TogetherFirebaseException("Session not found", statusCode = 404)

                val active = (roomDoc["active"] as? Boolean) ?: false
                if (!active) {
                    throw TogetherFirebaseException("Session has already ended", statusCode = 404)
                }

                sessionId = (roomDoc["sessionId"] as? String)?.takeIf { it.isNotBlank() } ?: code
                val settingsRaw = (roomDoc["settingsJson"] as? String).orEmpty()
                val settings =
                    runCatching { TogetherJson.json.decodeFromString(TogetherRoomSettings.serializer(), settingsRaw) }
                        .getOrDefault(TogetherRoomSettings())

                val isPending = settings.requireHostApprovalToJoin
                val now = System.currentTimeMillis()
                val finalName = displayName.trim().ifBlank { creds.nickname }.ifBlank { "Guest" }

                rest.patchDocument(
                    pathSegments = arrayOf("together_rooms", code, "participants", selfParticipantId),
                    fields =
                        mapOf(
                            "participantId" to selfParticipantId,
                            "uid" to creds.uid,
                            "clientId" to clientId,
                            "name" to finalName,
                            "status" to if (isPending) "pending" else "approved",
                            "joinedAtMs" to now,
                            "lastSeenMs" to now,
                        ),
                )
                lastHeartbeatAtMs = now
                lastAuthorityId = (roomDoc["authorityParticipantId"] as? String)?.takeIf { it.isNotBlank() }

                _events.tryEmit(
                    TogetherClientEvent.Welcome(
                        ServerWelcome(
                            protocolVersion = TogetherProtocolVersion,
                            sessionId = sessionId,
                            participantId = selfParticipantId,
                            role = ServerRole.GUEST,
                            isPending = isPending,
                            settings = settings,
                        ),
                    ),
                )

                // Immediately emit initial room state if already approved
                if (!isPending) {
                    emitRoomStateIfPresent(roomDoc)
                }

                pollJob =
                    scope.launch {
                        while (isActive && !isDisconnecting) {
                            delay(900L)
                            if (isDisconnecting) break
                            pollOnce()
                        }
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                if (!isDisconnecting) {
                    _events.tryEmit(TogetherClientEvent.Error(t.message ?: "Connection failed", t))
                }
            }
        }
    }

    private suspend fun pollOnce() {
        val roomDoc =
            try {
                rest.getDocument("together_rooms", code)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Timber.tag("Together").v(t, "Firebase guest poll warning")
                return
            }

        if (roomDoc == null || (roomDoc["active"] as? Boolean) == false) {
            if (!isDisconnecting) {
                _events.tryEmit(TogetherClientEvent.Disconnected)
            }
            isDisconnecting = true
            return
        }

        // Check participant status (approval / kick / ban)
        val selfDoc = runCatching { rest.getDocument("together_rooms", code, "participants", selfParticipantId) }.getOrNull()
        val myStatus = (selfDoc?.get("status") as? String).orEmpty()
        when (myStatus) {
            "rejected" -> {
                _events.tryEmit(
                    TogetherClientEvent.JoinDecision(
                        JoinDecision(sessionId = sessionId, participantId = selfParticipantId, approved = false),
                    ),
                )
                isDisconnecting = true
                return
            }

            "kicked" -> {
                _events.tryEmit(TogetherClientEvent.Error("You were kicked from the session", null))
                isDisconnecting = true
                return
            }

            "banned" -> {
                _events.tryEmit(TogetherClientEvent.Error("You were banned from the session", null))
                isDisconnecting = true
                return
            }
        }

        // Heartbeat presence every 8s
        val now = System.currentTimeMillis()
        if (now - lastHeartbeatAtMs >= 8_000L) {
            lastHeartbeatAtMs = now
            runCatching {
                rest.patchDocument(
                    pathSegments = arrayOf("together_rooms", code, "participants", selfParticipantId),
                    fields = mapOf("lastSeenMs" to now),
                    updateMask = listOf("lastSeenMs"),
                )
            }
        }

        // Check host transfer
        val authorityId = (roomDoc["authorityParticipantId"] as? String)?.takeIf { it.isNotBlank() }
        if (authorityId != null && authorityId != lastAuthorityId) {
            lastAuthorityId = authorityId
            _events.tryEmit(
                TogetherClientEvent.HostTransferred(
                    HostTransferred(sessionId = sessionId, participantId = authorityId),
                ),
            )
        }

        if (authorityId == selfParticipantId) {
            pollCommandsAsAuthority()
            return
        }

        if (myStatus != "pending") {
            emitRoomStateIfPresent(roomDoc)
        }
    }

    private fun emitRoomStateIfPresent(roomDoc: Map<String, Any?>) {
        val updatedAtMs = (roomDoc["updatedAtMs"] as? Long) ?: 0L
        if (updatedAtMs > 0L && updatedAtMs <= lastRoomUpdatedAtMs) return
        val roomStateRaw = (roomDoc["roomStateJson"] as? String).orEmpty()
        if (roomStateRaw.isBlank()) return
        val decoded =
            runCatching { TogetherJson.json.decodeFromString(TogetherRoomState.serializer(), roomStateRaw) }
                .getOrNull()
                ?: return
        if (updatedAtMs > 0L) lastRoomUpdatedAtMs = updatedAtMs
        _events.tryEmit(TogetherClientEvent.RoomState(decoded))
    }

    private suspend fun pollCommandsAsAuthority() {
        val docs = runCatching { rest.listCollection("together_rooms", code, "commands", pageSize = 40) }.getOrNull().orEmpty()
        val ordered = docs.sortedBy { (_, fields) -> (fields["createdAtMs"] as? Long) ?: 0L }
        for ((docId, fields) in ordered) {
            if (!processedCommandIds.add(docId)) continue
            val senderId = (fields["senderParticipantId"] as? String).orEmpty()
            val kind = (fields["kind"] as? String).orEmpty()
            val payloadJson = (fields["payloadJson"] as? String).orEmpty()
            runCatching { rest.deleteDocument("together_rooms", code, "commands", docId) }

            when (kind) {
                "control" -> {
                    val action =
                        runCatching { TogetherJson.json.decodeFromString(ControlAction.serializer(), payloadJson) }
                            .getOrNull()
                            ?: continue
                    _events.tryEmit(
                        TogetherClientEvent.ControlRequested(
                            ControlRequest(sessionId = sessionId, participantId = senderId, action = action),
                        ),
                    )
                }

                "add_track" -> {
                    val addPayload =
                        runCatching {
                            TogetherJson.json.decodeFromString(TogetherAddTrackCommandPayload.serializer(), payloadJson)
                        }.getOrNull()
                            ?: continue
                    _events.tryEmit(
                        TogetherClientEvent.AddTrackRequested(
                            AddTrackRequest(
                                sessionId = sessionId,
                                participantId = senderId,
                                track = addPayload.track,
                                mode = addPayload.mode,
                            ),
                        ),
                    )
                }
            }
        }
    }

    fun requestControl(action: ControlAction) {
        if (selfParticipantId.isBlank() || isDisconnecting) return
        scope.launch {
            val cmdId = "cmd_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
            val payload = TogetherJson.json.encodeToString(ControlAction.serializer(), action)
            runCatching {
                rest.patchDocument(
                    pathSegments = arrayOf("together_rooms", code, "commands", cmdId),
                    fields =
                        mapOf(
                            "id" to cmdId,
                            "senderParticipantId" to selfParticipantId,
                            "senderUid" to selfUid,
                            "kind" to "control",
                            "payloadJson" to payload,
                            "createdAtMs" to System.currentTimeMillis(),
                        ),
                )
            }
        }
    }

    fun requestAddTrack(
        track: TogetherTrack,
        mode: AddTrackMode,
    ) {
        if (selfParticipantId.isBlank() || isDisconnecting) return
        scope.launch {
            val cmdId = "cmd_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
            val payload =
                TogetherJson.json.encodeToString(
                    TogetherAddTrackCommandPayload.serializer(),
                    TogetherAddTrackCommandPayload(track = track, mode = mode),
                )
            runCatching {
                rest.patchDocument(
                    pathSegments = arrayOf("together_rooms", code, "commands", cmdId),
                    fields =
                        mapOf(
                            "id" to cmdId,
                            "senderParticipantId" to selfParticipantId,
                            "senderUid" to selfUid,
                            "kind" to "add_track",
                            "payloadJson" to payload,
                            "createdAtMs" to System.currentTimeMillis(),
                        ),
                )
            }
        }
    }

    fun sendRoomState(state: TogetherRoomState) {
        if (isDisconnecting) return
        scope.launch {
            val now = System.currentTimeMillis()
            val stamped = state.copy(sentAtElapsedRealtimeMs = now)
            runCatching {
                rest.patchDocument(
                    pathSegments = arrayOf("together_rooms", code),
                    fields =
                        mapOf(
                            "roomStateJson" to TogetherJson.json.encodeToString(TogetherRoomState.serializer(), stamped),
                            "updatedAtMs" to now,
                        ),
                    updateMask = listOf("roomStateJson", "updatedAtMs"),
                )
            }
        }
    }

    fun transferHostOwnership(targetParticipantId: String) {
        if (isDisconnecting) return
        scope.launch {
            runCatching {
                rest.patchDocument(
                    pathSegments = arrayOf("together_rooms", code),
                    fields =
                        mapOf(
                            "authorityParticipantId" to targetParticipantId,
                            "updatedAtMs" to System.currentTimeMillis(),
                        ),
                    updateMask = listOf("authorityParticipantId", "updatedAtMs"),
                )
            }
        }
    }

    suspend fun disconnect() {
        isDisconnecting = true
        pollJob?.cancel()
        runCatching { pollJob?.cancelAndJoin() }
        pollJob = null
        if (selfParticipantId.isNotBlank()) {
            runCatching {
                rest.patchDocument(
                    pathSegments = arrayOf("together_rooms", code, "participants", selfParticipantId),
                    fields = mapOf("status" to "left"),
                    updateMask = listOf("status"),
                )
            }
        }
        rest.close()
    }
}
