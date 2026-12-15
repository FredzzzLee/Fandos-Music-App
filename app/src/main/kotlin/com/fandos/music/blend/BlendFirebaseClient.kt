/*
 * Fando's Music — Firestore REST Client for Blend Playlists
 * Collection: blends/{code}
 */

package com.fandos.music.blend

import com.fandos.music.auth.FandoFirebaseAuthCredentials
import com.fandos.music.auth.FandoFirebaseConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

class BlendFirebaseException(
    message: String,
    val statusCode: Int? = null,
    cause: Throwable? = null,
) : Exception(message, cause)

internal class BlendFirebaseClient(
    private val getCredentials: suspend () -> FandoFirebaseAuthCredentials?,
) {
    private val httpClient: OkHttpClient =
        OkHttpClient
            .Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(18, TimeUnit.SECONDS)
            .writeTimeout(18, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val payloadJsonCodec =
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            coerceInputValues = true
        }

    private fun encodeSegment(segment: String): String =
        URLEncoder.encode(segment, StandardCharsets.UTF_8.name()).replace("+", "%20")

    private fun documentUrl(code: String): String =
        "${FandoFirebaseConfig.FIRESTORE_DOCUMENTS_BASE}/${BlendConstants.BLENDS_COLLECTION}/${encodeSegment(code)}"

    private fun runQueryUrl(): String =
        "${FandoFirebaseConfig.FIRESTORE_DOCUMENTS_BASE}:runQuery"

    private suspend fun requireToken(): String =
        getCredentials()?.idToken?.takeIf { it.isNotBlank() }
            ?: throw BlendFirebaseException("Silakan login ke akun Fando's Music terlebih dahulu", statusCode = 401)

    suspend fun getBlend(code: String): BlendPlaylist? =
        withContext(Dispatchers.IO) {
            val token = requireToken()
            val normalized = BlendLink.normalizeCode(code) ?: return@withContext null
            val req =
                Request
                    .Builder()
                    .url(documentUrl(normalized))
                    .header("Authorization", "Bearer $token")
                    .get()
                    .build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.code == 404) return@withContext null
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw BlendFirebaseException(parseError(resp.code, raw), statusCode = resp.code)
                }
                val docObj = JSONObject(raw)
                decodeBlendDocument(normalized, docObj.optJSONObject("fields"))
            }
        }

    suspend fun upsertBlend(blend: BlendPlaylist) =
        withContext(Dispatchers.IO) {
            val token = requireToken()
            val payload =
                BlendPayload(
                    participants = blend.participants,
                    tracks = blend.tracks,
                    insights = blend.insights,
                )
            val payloadString = payloadJsonCodec.encodeToString(payload)
            val memberUidsArray =
                JSONArray().apply {
                    blend.participants.map { it.uid }.distinct().forEach { uid ->
                        put(JSONObject().put("stringValue", uid))
                    }
                }
            val fields =
                JSONObject()
                    .put("code", stringVal(blend.code))
                    .put("title", stringVal(blend.title))
                    .put("creatorUid", stringVal(blend.creatorUid))
                    .put("createdAtMs", intVal(blend.createdAtMs))
                    .put("updatedAtMs", intVal(blend.updatedAtMs))
                    .put("lastGeneratedDate", stringVal(blend.lastGeneratedDate))
                    .put("coverSeed", intVal(blend.coverSeed))
                    .put("participantCount", intVal(blend.participants.size.toLong()))
                    .put("memberUids", JSONObject().put("arrayValue", JSONObject().put("values", memberUidsArray)))
                    .put("payloadJson", stringVal(payloadString))

            val body = JSONObject().put("fields", fields)
            val req =
                Request
                    .Builder()
                    .url(documentUrl(blend.code))
                    .header("Authorization", "Bearer $token")
                    .patch(body.toString().toRequestBody(jsonMediaType))
                    .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw BlendFirebaseException(parseError(resp.code, raw), statusCode = resp.code)
                }
            }
        }

    suspend fun deleteBlend(code: String) =
        withContext(Dispatchers.IO) {
            val token = requireToken()
            val normalized = BlendLink.normalizeCode(code) ?: return@withContext
            val req =
                Request
                    .Builder()
                    .url(documentUrl(normalized))
                    .header("Authorization", "Bearer $token")
                    .delete()
                    .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 404) {
                    val raw = resp.body?.string().orEmpty()
                    Timber.tag("Blend").w("deleteBlend($normalized) failed (${resp.code}): $raw")
                }
            }
        }

    suspend fun listBlendsForUser(uid: String): List<BlendPlaylist> =
        withContext(Dispatchers.IO) {
            val token = requireToken()
            val structuredQuery =
                JSONObject()
                    .put(
                        "from",
                        JSONArray().put(JSONObject().put("collectionId", BlendConstants.BLENDS_COLLECTION)),
                    ).put(
                        "where",
                        JSONObject().put(
                            "fieldFilter",
                            JSONObject()
                                .put("field", JSONObject().put("fieldPath", "memberUids"))
                                .put("op", "ARRAY_CONTAINS")
                                .put("value", stringVal(uid)),
                        ),
                    ).put("limit", 50)
            val body = JSONObject().put("structuredQuery", structuredQuery)
            val req =
                Request
                    .Builder()
                    .url(runQueryUrl())
                    .header("Authorization", "Bearer $token")
                    .post(body.toString().toRequestBody(jsonMediaType))
                    .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw BlendFirebaseException(parseError(resp.code, raw), statusCode = resp.code)
                }
                val rows = JSONArray(raw)
                buildList {
                    for (i in 0 until rows.length()) {
                        val row = rows.optJSONObject(i) ?: continue
                        val doc = row.optJSONObject("document") ?: continue
                        val docName = doc.optString("name")
                        val docId = docName.substringAfterLast('/')
                        val fields = doc.optJSONObject("fields")
                        decodeBlendDocument(docId, fields)?.let { add(it) }
                    }
                }.sortedByDescending { it.updatedAtMs }
            }
        }

    private fun decodeBlendDocument(
        docId: String,
        fields: JSONObject?,
    ): BlendPlaylist? {
        if (fields == null) return null
        val code = readString(fields, "code").ifBlank { docId }
        if (code.isBlank()) return null
        val payloadRaw = readString(fields, "payloadJson")
        val payload =
            runCatching {
                if (payloadRaw.isNotBlank()) {
                    payloadJsonCodec.decodeFromString<BlendPayload>(payloadRaw)
                } else {
                    BlendPayload()
                }
            }.getOrElse {
                Timber.tag("Blend").w(it, "Failed to decode Blend payload for $code")
                BlendPayload()
            }
        val title =
            readString(fields, "title").ifBlank {
                BlendEngine.generateTitle(payload.participants)
            }
        return BlendPlaylist(
            code = code,
            title = title,
            creatorUid = readString(fields, "creatorUid"),
            createdAtMs = readLong(fields, "createdAtMs"),
            updatedAtMs = readLong(fields, "updatedAtMs"),
            lastGeneratedDate = readString(fields, "lastGeneratedDate"),
            coverSeed = readLong(fields, "coverSeed").takeIf { it != 0L } ?: BlendEngine.generateCoverSeed(code, payload.participants),
            participants = payload.participants,
            tracks = payload.tracks,
            insights = payload.insights,
        )
    }

    private fun stringVal(v: String): JSONObject = JSONObject().put("stringValue", v)

    private fun intVal(v: Long): JSONObject = JSONObject().put("integerValue", v.toString())

    private fun readString(
        fields: JSONObject,
        key: String,
    ): String = fields.optJSONObject(key)?.optString("stringValue").orEmpty()

    private fun readLong(
        fields: JSONObject,
        key: String,
    ): Long {
        val obj = fields.optJSONObject(key) ?: return 0L
        return obj.optString("integerValue").toLongOrNull()
            ?: obj.optDouble("doubleValue", 0.0).toLong()
    }

    private fun parseError(
        code: Int,
        raw: String,
    ): String {
        val msg =
            runCatching {
                JSONObject(raw).optJSONObject("error")?.optString("message")?.trim()
            }.getOrNull().orEmpty()
        return when (code) {
            401 -> "Silakan login ke akun Fando's Music terlebih dahulu"
            403 -> msg.ifBlank { "Akses Firestore ditolak (403). Pastikan Firestore Rules untuk koleksi 'blends' sudah diaktifkan." }
            404 -> "Blend tidak ditemukan. Periksa kembali kode undangan."
            else -> msg.ifBlank { "Terjadi kesalahan server ($code)" }
        }
    }
}
