/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.fandos.music.lastfm

import org.junit.Assert.assertEquals
import org.junit.Test

class LastFMTest {
    @Test
    fun normalizesEndpointViaRust() {
        assertEquals(
            "https://ws.audioscrobbler.com/2.0/",
            LastFM.normalizeEndpoint("https://ws.audioscrobbler.com"),
        )
        assertEquals(
            "https://libre.fm/2.0/",
            LastFM.normalizeEndpoint("https://libre.fm/2.0"),
        )
    }
}
