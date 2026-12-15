/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.fandos.music.lastfm

import com.fandos.music.lastfm.models.Authentication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uniffi.fandos_net.LastFmMobileAuthMode
import uniffi.fandos_net.NetException
import uniffi.fandos_net.lastfmGetMobileSession
import uniffi.fandos_net.lastfmGetSession
import uniffi.fandos_net.lastfmGetToken
import uniffi.fandos_net.lastfmNormalizeEndpoint
import uniffi.fandos_net.lastfmScrobble
import uniffi.fandos_net.lastfmUpdateNowPlaying

object LastFM {
    const val DEFAULT_API_ENDPOINT = "https://ws.audioscrobbler.com/2.0/"
    const val LIBREFM_API_ENDPOINT = "https://libre.fm/2.0/"
    const val FALLBACK_COMPAT_API_KEY = "archivetune"
    const val FALLBACK_COMPAT_SECRET = "archivetune"

    enum class MobileSessionAuthMode {
        PASSWORD,
        LEGACY_AUTH_TOKEN,
    }

    data class RuntimeConfig(
        val endpoint: String,
        val apiKey: String,
        val secret: String,
        val sessionKey: String?,
    )

    @Volatile
    private var runtimeConfig =
        RuntimeConfig(
            endpoint = DEFAULT_API_ENDPOINT,
            apiKey = "",
            secret = "",
            sessionKey = null,
        )

    var sessionKey: String?
        get() = runtimeConfig.sessionKey
        set(value) {
            runtimeConfig = runtimeConfig.copy(sessionKey = value)
        }

    suspend fun getToken(): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val config = runtimeConfig
                mapNetErrors {
                    lastfmGetToken(config.endpoint, config.apiKey, config.secret)
                }
            }
        }

    suspend fun getSession(token: String): Result<Authentication> =
        withContext(Dispatchers.IO) {
            runCatching {
                val config = runtimeConfig
                val session =
                    mapNetErrors {
                        lastfmGetSession(config.endpoint, config.apiKey, config.secret, token)
                    }
                Authentication(
                    session =
                        Authentication.Session(
                            name = session.name,
                            key = session.key,
                            subscriber = session.subscriber,
                        ),
                )
            }
        }

    fun getAuthUrl(token: String): String {
        val config = runtimeConfig
        return if (config.endpoint == LIBREFM_API_ENDPOINT) {
            "https://libre.fm/api/auth?api_key=${config.apiKey}&token=$token"
        } else {
            "https://www.last.fm/api/auth/?api_key=${config.apiKey}&token=$token"
        }
    }

    suspend fun getMobileSession(
        username: String,
        password: String,
        authMode: MobileSessionAuthMode = MobileSessionAuthMode.PASSWORD,
    ): Result<Authentication> =
        withContext(Dispatchers.IO) {
            runCatching {
                val config = runtimeConfig
                val mode =
                    when (authMode) {
                        MobileSessionAuthMode.PASSWORD -> LastFmMobileAuthMode.PASSWORD
                        MobileSessionAuthMode.LEGACY_AUTH_TOKEN -> LastFmMobileAuthMode.LEGACY_AUTH_TOKEN
                    }
                val session =
                    mapNetErrors {
                        lastfmGetMobileSession(
                            endpoint = config.endpoint,
                            apiKey = config.apiKey,
                            secret = config.secret,
                            username = username,
                            password = password,
                            authMode = mode,
                        )
                    }
                Authentication(
                    session =
                        Authentication.Session(
                            name = session.name,
                            key = session.key,
                            subscriber = session.subscriber,
                        ),
                )
            }
        }

    class LastFmException(
        val code: Int,
        override val message: String,
    ) : Exception(message) {
        override fun toString(): String = "LastFmException(code=$code, message=$message)"
    }

    suspend fun updateNowPlaying(
        artist: String,
        track: String,
        album: String? = null,
        trackNumber: Int? = null,
        duration: Int? = null,
    ): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val config = runtimeConfig
                val sk = requireSessionKey()
                mapNetErrors {
                    lastfmUpdateNowPlaying(
                        endpoint = config.endpoint,
                        apiKey = config.apiKey,
                        secret = config.secret,
                        sessionKey = sk,
                        artist = artist,
                        track = track,
                        album = album,
                        trackNumber = trackNumber,
                        duration = duration,
                    )
                }
            }
        }

    suspend fun scrobble(
        artist: String,
        track: String,
        timestamp: Long,
        album: String? = null,
        trackNumber: Int? = null,
        duration: Int? = null,
    ): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val config = runtimeConfig
                val sk = requireSessionKey()
                mapNetErrors {
                    lastfmScrobble(
                        endpoint = config.endpoint,
                        apiKey = config.apiKey,
                        secret = config.secret,
                        sessionKey = sk,
                        artist = artist,
                        track = track,
                        timestamp = timestamp,
                        album = album,
                        trackNumber = trackNumber,
                        duration = duration,
                    )
                }
            }
        }

    fun initialize(
        apiKey: String,
        secret: String,
    ) {
        configure(
            endpoint = runtimeConfig.endpoint,
            apiKey = apiKey,
            secret = secret,
            sessionKey = runtimeConfig.sessionKey,
        )
    }

    fun configure(
        endpoint: String,
        apiKey: String,
        secret: String,
        sessionKey: String? = runtimeConfig.sessionKey,
    ) {
        runtimeConfig =
            RuntimeConfig(
                endpoint = normalizeEndpoint(endpoint),
                apiKey = apiKey,
                secret = secret,
                sessionKey = sessionKey,
            )
    }

    fun currentConfig(): RuntimeConfig = runtimeConfig

    fun isInitialized(): Boolean = runtimeConfig.apiKey.isNotEmpty() && runtimeConfig.secret.isNotEmpty()

    fun normalizeEndpoint(endpoint: String): String =
        try {
            lastfmNormalizeEndpoint(endpoint)
        } catch (e: NetException.InvalidInput) {
            throw IllegalArgumentException(e.msg, e)
        }

    private fun requireSessionKey(): String = runtimeConfig.sessionKey ?: throw LastFmException(9, "Session key missing")

    private inline fun <T> mapNetErrors(block: () -> T): T =
        try {
            block()
        } catch (e: NetException.LastFm) {
            throw LastFmException(e.code, e.msg)
        }

    const val DEFAULT_SCROBBLE_DELAY_PERCENT = 0.5f
    const val DEFAULT_SCROBBLE_MIN_SONG_DURATION = 30
    const val DEFAULT_SCROBBLE_DELAY_SECONDS = 180
}
