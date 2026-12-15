/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */
package com.fandos.music.kugou

import org.junit.Assert.assertEquals
import org.junit.Test

class KuGouTest {
    @Test
    fun generatesNormalizedKeywordViaRust() {
        val keyword = KuGou.generateKeyword("Song (Live)", "Alice, Bob & Charlie.")
        assertEquals("Song ", keyword.title)
        assertEquals("Alice、Bob、Charlie", keyword.artist)
    }
}
