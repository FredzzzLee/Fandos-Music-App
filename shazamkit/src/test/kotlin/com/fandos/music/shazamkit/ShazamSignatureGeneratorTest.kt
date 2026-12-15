/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.fandos.music.shazamkit

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class ShazamSignatureGeneratorTest {
    @Test
    fun generatesSignatureFromMultiTonePcm() {
        val generator = ShazamSignatureGenerator()
        val numSamples = 16_000 * 3 + 8_000
        val samples = ShortArray(numSamples) { i ->
            val t = i.toDouble() / 16_000.0
            val amp =
                0.25 * sin(2.0 * PI * 440.0 * t) +
                    0.25 * sin(2.0 * PI * 880.0 * t) +
                    0.20 * sin(2.0 * PI * 1760.0 * t) +
                    0.15 * sin(2.0 * PI * 3800.0 * t) +
                    0.10 * sin(2.0 * PI * (440.0 + t * 200.0) * t)
            (amp * 16_000.0).toInt().coerceIn(-32768, 32767).toShort()
        }

        generator.feedPcm16Mono(samples)
        val sig = generator.nextSignatureOrNull()
        assertNotNull(sig)
        assertTrue(sig!!.uri.startsWith("data:audio/vnd.shazam.sig;base64,"))
        assertTrue(sig.sampleDurationMs >= 3000L)
        assertNull(generator.nextSignatureOrNull())
    }

    @Test
    fun returnsNullWhenInsufficientSamples() {
        val generator = ShazamSignatureGenerator()
        generator.feedPcm16Mono(ShortArray(50))
        assertNull(generator.nextSignatureOrNull())
    }
}
