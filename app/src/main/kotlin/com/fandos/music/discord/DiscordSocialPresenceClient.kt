/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.fandos.music.discord

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import timber.log.Timber
import java.io.IOException
import java.util.concurrent.TimeUnit

object DiscordSocialPresenceClient {
    private const val TAG = "DiscordSocialPresenceClient"
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

    private val mutex = Mutex()
    private val httpClient =
        OkHttpClient
            .Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .build()

    @Volatile private var activeToken: String? = null

    @Volatile private var lastRequestSucceeded: Boolean = false

    @Volatile private var transportInvalidatedListener: ((String) -> Unit)? = null

    val isStarted: Boolean
        get() = lastRequestSucceeded && !activeToken.isNullOrBlank()

    fun setOnTransportInvalidated(listener: ((String) -> Unit)?) {
        transportInvalidatedListener = listener
    }

    suspend fun updatePresence(
        accessToken: String,
        activity: DiscordPresenceActivity,
    ): Result<Unit> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val token = accessToken.trim()
                if (token.isBlank()) {
                    return@withLock Result.failure(IllegalArgumentException("Discord session token is missing"))
                }

                val baseUrl =
                    DiscordOAuthRepository.backendBaseUrl.takeIf { it.isNotBlank() }
                        ?: return@withLock Result.failure(IllegalStateException("Discord backend URL is not configured"))

                val payload = buildBackendPayload(activity)
                val request =
                    Request
                        .Builder()
                        .url("$baseUrl/api/discord")
                        .addHeader("Authorization", "Bearer $token")
                        .addHeader("Accept", "application/json")
                        .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                        .build()

                try {
                    httpClient.newCall(request).execute().use { response ->
                        val body = response.body?.string().orEmpty()
                        if (response.code == 401) {
                            activeToken = null
                            lastRequestSucceeded = false
                            notifyTransportInvalidated("backend_unauthorized_401")
                            return@withLock Result.failure(
                                DiscordUnauthorizedException("Discord session expired (HTTP 401): $body"),
                            )
                        }
                        if (!response.isSuccessful) {
                            lastRequestSucceeded = false
                            Timber.tag(TAG).w("updatePresence backend error %d: %s", response.code, body)
                            return@withLock Result.failure(
                                IOException("Discord RPC update failed with HTTP ${response.code}: $body"),
                            )
                        }

                        activeToken = token
                        lastRequestSucceeded = true
                        Result.success(Unit)
                    }
                } catch (e: Exception) {
                    lastRequestSucceeded = false
                    Timber.tag(TAG).w(e, "updatePresence request failed")
                    Result.failure(e)
                }
            }
        }

    suspend fun clearPresence(accessToken: String? = null): Result<Unit> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val token = accessToken?.trim().orEmpty().ifBlank { activeToken.orEmpty() }
                if (token.isBlank()) {
                    lastRequestSucceeded = false
                    return@withLock Result.success(Unit)
                }

                val baseUrl =
                    DiscordOAuthRepository.backendBaseUrl.takeIf { it.isNotBlank() }
                        ?: return@withLock Result.failure(IllegalStateException("Discord backend URL is not configured"))

                val payload =
                    JSONObject().apply {
                        put("sessionToken", token)
                    }

                val request =
                    Request
                        .Builder()
                        .url("$baseUrl/api/discord/clear")
                        .addHeader("Authorization", "Bearer $token")
                        .addHeader("Accept", "application/json")
                        .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                        .build()

                try {
                    httpClient.newCall(request).execute().use { response ->
                        val body = response.body?.string().orEmpty()
                        lastRequestSucceeded = false
                        if (response.code == 401) {
                            activeToken = null
                            notifyTransportInvalidated("backend_unauthorized_401")
                            return@withLock Result.failure(
                                DiscordUnauthorizedException("Discord session expired (HTTP 401): $body"),
                            )
                        }
                        if (!response.isSuccessful) {
                            Timber.tag(TAG).w("clearPresence backend error %d: %s", response.code, body)
                            return@withLock Result.failure(
                                IOException("Discord RPC clear failed with HTTP ${response.code}: $body"),
                            )
                        }
                        Result.success(Unit)
                    }
                } catch (e: Exception) {
                    lastRequestSucceeded = false
                    Timber.tag(TAG).w(e, "clearPresence request failed")
                    Result.failure(e)
                }
            }
        }

    suspend fun close(): Result<Unit> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                activeToken = null
                lastRequestSucceeded = false
                DiscordAssetRegistrar.clearCache()
                Result.success(Unit)
            }
        }

    private fun notifyTransportInvalidated(reason: String) {
        runCatching { transportInvalidatedListener?.invoke(reason) }
            .onFailure { error ->
                Timber.tag(TAG).w(error, "transport invalidation listener failed")
            }
    }

    private fun buildBackendPayload(activity: DiscordPresenceActivity): JSONObject {
        val startTimestampMs =
            if (activity.isPlaying) {
                activity.timestamps.startEpochSeconds?.let { it * 1000L }
                    ?: (System.currentTimeMillis() - (activity.currentTimeSeconds * 1000.0).toLong().coerceAtLeast(0L))
            } else {
                null
            }

        return JSONObject().apply {
            put("title", activity.details ?: activity.name ?: "Fando's Music")
            put("artist", activity.state ?: "Listening to music")
            put("thumbnail", activity.assets.largeImage.orEmpty())
            put("isPlaying", activity.isPlaying)
            if (startTimestampMs != null) {
                put("timestamp", startTimestampMs)
            } else {
                put("timestamp", JSONObject.NULL)
            }
            put("duration", activity.durationSeconds.coerceAtLeast(0L))
            put("currentTime", activity.currentTimeSeconds.coerceAtLeast(0.0))
            if (!activity.trackId.isNullOrBlank()) {
                put("trackId", activity.trackId)
            } else {
                put("trackId", JSONObject.NULL)
            }
        }
    }
}
