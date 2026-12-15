/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */
package com.fandos.music.kugou

import com.fandos.music.kugou.models.Keyword
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import uniffi.fandos_net.kugouGenerateKeyword
import uniffi.fandos_net.kugouGetAllLyrics
import uniffi.fandos_net.kugouGetLyrics

/**
 * KuGou Lyrics Library
 * Modified from [ViMusic](https://github.com/vfsfitvnm/ViMusic)
 */
object KuGou {
    var useTraditionalChinese: Boolean = false

    suspend fun getLyrics(
        title: String,
        artist: String,
        duration: Int,
    ): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                kugouGetLyrics(title, artist, duration)
            }
        }

    suspend fun getAllPossibleLyricsOptions(
        title: String,
        artist: String,
        duration: Int,
        callback: (String) -> Unit,
    ) {
        val options =
            withContext(Dispatchers.IO) {
                kugouGetAllLyrics(title, artist, duration)
            }
        for (lyrics in options) {
            currentCoroutineContext().ensureActive()
            callback(lyrics)
        }
    }

    fun generateKeyword(
        title: String,
        artist: String,
    ): Keyword {
        val kw = kugouGenerateKeyword(title, artist)
        return Keyword(title = kw.title, artist = kw.artist)
    }
}
