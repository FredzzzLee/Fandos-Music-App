/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */
package com.fandos.music.lrclib

import com.fandos.music.lrclib.models.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

object LrcLib {
    private suspend fun queryLyrics(
        artist: String,
        title: String,
        album: String? = null,
    ): List<Track> =
        withContext(Dispatchers.IO) {
            uniffi.fandos_lrclib.queryLyrics(artist, title, album).map { track ->
                Track(
                    id = track.id.toInt(),
                    trackName = track.trackName,
                    artistName = track.artistName,
                    duration = track.duration,
                    plainLyrics = track.plainLyrics,
                    syncedLyrics = track.syncedLyrics,
                )
            }
        }

    suspend fun getLyrics(
        title: String,
        artist: String,
        duration: Int,
        album: String? = null,
    ): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                uniffi.fandos_lrclib.getLyrics(title, artist, duration, album)
            }
        }

    suspend fun getAllLyrics(
        title: String,
        artist: String,
        duration: Int,
        album: String? = null,
        callback: (String) -> Unit,
    ) {
        val lyricsList =
            withContext(Dispatchers.IO) {
                uniffi.fandos_lrclib.getAllLyrics(title, artist, duration, album)
            }
        for (lyrics in lyricsList) {
            currentCoroutineContext().ensureActive()
            callback(lyrics)
        }
    }

    suspend fun lyrics(
        artist: String,
        title: String,
    ) = runCatching {
        queryLyrics(artist = artist, title = title, album = null)
    }

    @JvmInline
    value class Lyrics(
        val text: String,
    ) {
        val sentences
            get() =
                runCatching {
                    buildMap {
                        put(0L, "")
                        text.trim().lines().filter { it.length >= 10 }.forEach {
                            put(
                                it[8].digitToInt() * 10L +
                                    it[7].digitToInt() * 100 +
                                    it[5].digitToInt() * 1000 +
                                    it[4].digitToInt() * 10000 +
                                    it[2].digitToInt() * 60 * 1000 +
                                    it[1].digitToInt() * 600 * 1000,
                                it.substring(10),
                            )
                        }
                    }
                }.getOrNull()
    }
}
