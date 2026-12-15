/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.fandos.music.discord

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.edit
import com.fandos.music.BuildConfig
import com.fandos.music.constants.DiscordAvatarUrlKey
import com.fandos.music.constants.DiscordNameKey
import com.fandos.music.constants.DiscordRefreshTokenKey
import com.fandos.music.constants.DiscordTokenExpiresAtKey
import com.fandos.music.constants.DiscordTokenKey
import com.fandos.music.constants.DiscordUsernameKey
import com.fandos.music.utils.dataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONObject
import timber.log.Timber
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class DiscordAuthorizationSession(
    val state: String,
    val redirectUri: String,
    val authorizationUri: Uri,
)

data class DiscordAccount(
    val id: String,
    val username: String,
    val displayName: String,
    val avatarUrl: String?,
)

data class DiscordAuthSession(
    val accessToken: String,
    val refreshToken: String?,
    val expiresAtMillis: Long,
    val account: DiscordAccount?,
)

class DiscordUnauthorizedException(
    message: String = "Discord session unauthorized",
) : IOException(message)

object DiscordAuthCoordinator {
    val redirects =
        MutableSharedFlow<Uri>(
            replay = 1,
            extraBufferCapacity = 1,
        )

    fun emit(uri: Uri) {
        redirects.tryEmit(uri)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun clearPending() {
        redirects.resetReplayCache()
    }
}

object DiscordOAuthRepository {
    private const val TAG = "DiscordOAuthRepository"
    private const val DEFAULT_STATE = "fandomusic_discord"
    private const val REQUEST_TIMEOUT_MS = 15_000

    val backendBaseUrl: String
        get() = BuildConfig.DISCORD_BACKEND_URL.trim().trimEnd('/')

    private fun requireBackendBaseUrl(): String =
        backendBaseUrl.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Discord backend URL is not configured")

    val applicationId: Long
        get() = BuildConfig.DISCORD_APPLICATION_ID_LONG

    val redirectUri: String
        get() = com.fandos.music.auth.FandoFirebaseConfig.WEB_BASE_URL

    suspend fun createAuthorizationSession(): Result<DiscordAuthorizationSession> =
        withContext(Dispatchers.IO) {
            runCatching {
                requireBackendBaseUrl()
                val bridgeUrl =
                    "${com.fandos.music.auth.FandoFirebaseConfig.WEB_BASE_URL}/mobile-discord-auth?appPkg=${BuildConfig.APPLICATION_ID.urlEncode()}"

                DiscordAuthorizationSession(
                    state = DEFAULT_STATE,
                    redirectUri = redirectUri,
                    authorizationUri = Uri.parse(bridgeUrl),
                )
            }
        }

    suspend fun completeAuthorization(
        context: Context,
        session: DiscordAuthorizationSession,
        redirect: Uri,
    ): Result<DiscordAuthSession> =
        withContext(Dispatchers.IO) {
            runCatching {
                val isExpectedScheme =
                    (redirect.scheme == com.fandos.music.auth.FandoFirebaseConfig.MOBILE_AUTH_CALLBACK_SCHEME && redirect.host == "discord-callback") ||
                        redirect.scheme == BuildConfig.DISCORD_REDIRECT_SCHEME
                require(isExpectedScheme) {
                    "Unexpected Discord redirect scheme"
                }

                redirect.getQueryParameter("error")?.takeIf { it.isNotBlank() }?.let { error ->
                    val description = redirect.getQueryParameter("error_description")
                    throw IllegalStateException(description ?: error)
                }

                val returnedState = redirect.getQueryParameter("state").orEmpty()
                if (session.state.isNotBlank()) {
                    require(returnedState == session.state) {
                        "Discord authorization state mismatch"
                    }
                }

                val code =
                    requireNotNull(redirect.getQueryParameter("code")?.takeIf { it.isNotBlank() }) {
                        "Discord authorization code is missing"
                    }

                val payload =
                    JSONObject().apply {
                        put("code", code)
                        put("redirectUri", session.redirectUri)
                    }

                val baseUrl = requireBackendBaseUrl()
                val responseBody =
                    postJson(
                        url = "$baseUrl/api/discord/exchange",
                        body = payload.toString(),
                        bearerToken = null,
                    )

                val responseJson = JSONObject(responseBody)
                val sessionToken = responseJson.optString("sessionToken").trim()
                if (sessionToken.isBlank()) {
                    val errorMsg = responseJson.optString("error").ifBlank { "Gagal menghubungkan Discord" }
                    throw IOException(errorMsg)
                }

                val account =
                    responseJson.optJSONObject("user")?.let(::parseAccount)
                        ?: runCatching { fetchAccount(sessionToken) }.getOrNull()

                val authSession =
                    DiscordAuthSession(
                        accessToken = sessionToken,
                        refreshToken = null,
                        expiresAtMillis = 0L,
                        account = account,
                    )

                storeSession(context, authSession)
                DiscordAuthCoordinator.clearPending()
                authSession
            }
        }

    suspend fun getValidAccessToken(context: Context): String? =
        withContext(Dispatchers.IO) {
            val prefs = context.dataStore.data.first()
            prefs[DiscordTokenKey]?.trim()?.takeIf { it.isNotBlank() }
        }

    suspend fun fetchAccount(sessionToken: String): DiscordAccount =
        withContext(Dispatchers.IO) {
            val baseUrl = requireBackendBaseUrl()
            val responseBody =
                getJson(
                    url = "$baseUrl/api/discord/status",
                    bearerToken = sessionToken,
                )
            val json = JSONObject(responseBody)
            val connected = json.optBoolean("connected", false)
            val userObj = json.optJSONObject("user")
            if (!connected || userObj == null) {
                throw IOException("Discord account is not connected")
            }
            parseAccount(userObj)
        }

    suspend fun clearSession(context: Context) {
        withContext(Dispatchers.IO) {
            val token = context.dataStore.data.first()[DiscordTokenKey]?.trim().orEmpty()
            val baseUrl = backendBaseUrl
            if (token.isNotBlank() && baseUrl.isNotBlank()) {
                runCatching {
                    postJson(
                        url = "$baseUrl/api/discord/logout",
                        body = "{}",
                        bearerToken = token,
                    )
                }.onFailure {
                    Timber.tag(TAG).v(it, "Discord backend logout request failed")
                }
            }

            context.dataStore.edit { prefs ->
                prefs.remove(DiscordTokenKey)
                prefs.remove(DiscordRefreshTokenKey)
                prefs.remove(DiscordTokenExpiresAtKey)
                prefs.remove(DiscordUsernameKey)
                prefs.remove(DiscordNameKey)
                prefs.remove(DiscordAvatarUrlKey)
            }
            DiscordAuthCoordinator.clearPending()
        }
    }

    private suspend fun storeSession(
        context: Context,
        session: DiscordAuthSession,
    ) {
        context.dataStore.edit { prefs ->
            prefs[DiscordTokenKey] = session.accessToken
            prefs.remove(DiscordRefreshTokenKey)
            prefs[DiscordTokenExpiresAtKey] = session.expiresAtMillis
            session.account?.let { account ->
                prefs[DiscordUsernameKey] = account.username
                prefs[DiscordNameKey] = account.displayName
                prefs[DiscordAvatarUrlKey] = account.avatarUrl.orEmpty()
            }
        }
    }

    private fun parseAccount(userObj: JSONObject): DiscordAccount {
        val userId =
            userObj.optNonBlank("id")
                ?: userObj.optNonBlank("sub")
                ?: ""
        val username =
            userObj.optNonBlank("username")
                ?: userObj.optNonBlank("preferred_username")
                ?: userId
        val displayName =
            userObj.optNonBlank("globalName")
                ?: userObj.optNonBlank("global_name")
                ?: userObj.optNonBlank("displayName")
                ?: userObj.optNonBlank("display_name")
                ?: userObj.optNonBlank("nickname")
                ?: userObj.optNonBlank("name")
                ?: username

        val rawAvatar = userObj.optNonBlank("avatar")
        val avatarUrl =
            userObj.optNonBlank("avatarUrl")
                ?: userObj.optNonBlank("avatar_url")
                ?: userObj.optNonBlank("picture")
                ?: rawAvatar?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                ?: buildAvatarUrl(
                    userId = userId,
                    avatarHash = rawAvatar,
                    discriminator = userObj.optNonBlank("discriminator"),
                )

        return DiscordAccount(
            id = userId,
            username = username,
            displayName = displayName,
            avatarUrl = avatarUrl,
        )
    }

    private fun JSONObject.optNonBlank(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return optString(key).trim().takeIf { it.isNotBlank() }
    }

    private fun buildAvatarUrl(
        userId: String,
        avatarHash: String?,
        discriminator: String?,
    ): String? {
        if (userId.isBlank()) {
            return null
        }

        val normalizedAvatarHash = avatarHash?.takeIf { it.isNotBlank() }
        if (normalizedAvatarHash != null) {
            val extension = if (normalizedAvatarHash.startsWith("a_")) "gif" else "png"
            return "https://cdn.discordapp.com/avatars/$userId/$normalizedAvatarHash.$extension?size=256"
        }

        val defaultIndex =
            discriminator
                ?.toIntOrNull()
                ?.takeIf { it > 0 }
                ?.rem(5)
                ?: userId.toLongOrNull()?.let { ((it shr 22) % 6L).toInt() }
                ?: 0
        return "https://cdn.discordapp.com/embed/avatars/$defaultIndex.png"
    }

    private fun postJson(
        url: String,
        body: String,
        bearerToken: String?,
    ): String {
        val connection =
            (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = REQUEST_TIMEOUT_MS
                readTimeout = REQUEST_TIMEOUT_MS
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
                if (!bearerToken.isNullOrBlank()) {
                    setRequestProperty("Authorization", "Bearer $bearerToken")
                }
            }

        connection.outputStream.use { output ->
            output.write(body.toByteArray(Charsets.UTF_8))
        }

        return connection.readResponse()
    }

    private fun getJson(
        url: String,
        bearerToken: String?,
    ): String {
        val connection =
            (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = REQUEST_TIMEOUT_MS
                readTimeout = REQUEST_TIMEOUT_MS
                setRequestProperty("Accept", "application/json")
                if (!bearerToken.isNullOrBlank()) {
                    setRequestProperty("Authorization", "Bearer $bearerToken")
                }
            }

        return connection.readResponse()
    }

    private fun HttpURLConnection.readResponse(): String {
        val status = responseCode
        val stream = if (status in 200..299) inputStream else errorStream
        val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        disconnect()

        if (status == HttpURLConnection.HTTP_UNAUTHORIZED) {
            val message = extractErrorMessage(body) ?: "Discord session expired (HTTP 401)"
            throw DiscordUnauthorizedException(message)
        }

        if (status !in 200..299) {
            val message = extractErrorMessage(body) ?: "Discord backend request failed with HTTP $status"
            throw IOException(message)
        }

        return body
    }

    private fun extractErrorMessage(body: String): String? {
        if (body.isBlank()) return null
        return runCatching {
            val json = JSONObject(body)
            json.optNonBlank("error") ?: json.optNonBlank("message")
        }.getOrNull() ?: body.take(200)
    }

    private fun String.urlEncode(): String = URLEncoder.encode(this, Charsets.UTF_8.name())
}
