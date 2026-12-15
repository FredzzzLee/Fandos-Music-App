/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.fandos.music.shazamkit

import uniffi.fandos_shazam.ShazamEngine

data class ShazamSignature(
    val uri: String,
    val sampleDurationMs: Long,
)

class ShazamSignatureGenerator(
    maxTimeSeconds: Double = 3.1,
    maxPeaks: Int = 255,
) {
    private val engine = ShazamEngine(maxTimeSeconds, maxPeaks)

    fun feedPcm16Mono(samples: ShortArray) {
        if (samples.isEmpty()) return
        val bytes = ByteArray(samples.size * 2)
        for (i in samples.indices) {
            val s = samples[i].toInt()
            val offset = i * 2
            bytes[offset] = (s and 0xFF).toByte()
            bytes[offset + 1] = ((s ushr 8) and 0xFF).toByte()
        }
        engine.feedPcm16LeBytes(bytes)
    }

    fun reset() {
        engine.reset()
    }

    fun nextSignatureOrNull(): ShazamSignature? =
        engine.nextSignatureOrNull()?.let { sig ->
            ShazamSignature(
                uri = sig.uri,
                sampleDurationMs = sig.sampleDurationMs,
            )
        }
}
