/*
 * Fando's Music — Blend Deep Link & Invite Code Utilities
 */

package com.fandos.music.blend

import com.fandos.music.auth.FandoFirebaseConfig
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.SecureRandom

object BlendLink {
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val random = SecureRandom()

    fun generateCode(length: Int = 6): String =
        buildString(length) {
            repeat(length) {
                append(ALPHABET[random.nextInt(ALPHABET.length)])
            }
        }

    fun webShareUrl(code: String): String {
        val normalized = normalizeCode(code) ?: code.trim().uppercase()
        return "${FandoFirebaseConfig.WEB_BASE_URL}/blend?code=${URLEncoder.encode(normalized, StandardCharsets.UTF_8.name())}"
    }

    fun appShareUrl(code: String): String {
        val normalized = normalizeCode(code) ?: code.trim().uppercase()
        return "${FandoFirebaseConfig.WEB_BASE_URL}/app/blend?code=${URLEncoder.encode(normalized, StandardCharsets.UTF_8.name())}"
    }

    fun deepLinkUrl(code: String): String {
        val normalized = normalizeCode(code) ?: code.trim().uppercase()
        return "${FandoFirebaseConfig.MOBILE_AUTH_CALLBACK_SCHEME}://blend?code=${URLEncoder.encode(normalized, StandardCharsets.UTF_8.name())}"
    }

    fun extractCode(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isBlank()) return null

        val uri = runCatching { URI(trimmed) }.getOrNull()
        if (uri != null && !uri.scheme.isNullOrBlank()) {
            val queryParams = parseQuery(uri.rawQuery)
            val fromQuery = queryParams["code"]?.trim()
            if (!fromQuery.isNullOrBlank()) {
                return normalizeCode(fromQuery)
            }
            val segments = uri.path?.split("/")?.filter { it.isNotBlank() }.orEmpty()
            if (segments.size >= 2 && segments[0].equals("blend", ignoreCase = true)) {
                return normalizeCode(segments[1])
            }
            if (segments.size >= 3 && segments[0].equals("app", ignoreCase = true) && segments[1].equals("blend", ignoreCase = true)) {
                return normalizeCode(segments[2])
            }
            return null
        }

        return normalizeCode(trimmed)
    }

    fun normalizeCode(raw: String?): String? {
        val cleaned =
            raw
                ?.trim()
                ?.uppercase()
                ?.replace("-", "")
                ?.replace(" ", "")
                .orEmpty()
        if (cleaned.length !in 4..12) return null
        if (!cleaned.all { it in 'A'..'Z' || it in '0'..'9' }) return null
        return cleaned
    }

    private fun parseQuery(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        val charset = StandardCharsets.UTF_8.name()
        return rawQuery
            .split("&")
            .mapNotNull { pair ->
                val idx = pair.indexOf('=')
                if (idx <= 0) return@mapNotNull null
                val key = URLDecoder.decode(pair.substring(0, idx), charset)
                val value = URLDecoder.decode(pair.substring(idx + 1), charset)
                key to value
            }.toMap()
    }
}
