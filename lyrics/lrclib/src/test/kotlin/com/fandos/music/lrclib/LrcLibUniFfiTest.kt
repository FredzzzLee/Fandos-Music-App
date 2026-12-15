package com.fandos.music.lrclib

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class LrcLibUniFfiTest {
    @Test
    fun loadsNativeLibraryAndParsesLrcSentences() {
        val sample = LrcLib.Lyrics("[00:12.34]Hello Rust")
        val sentences = sample.sentences
        assertNotNull(sentences)
        assertEquals("Hello Rust", sentences?.get(12_340L))

        // Verify JNA loads libfandos_lrclib / fandos_lrclib.dll and UniFFI contract matches
        val result = runBlocking {
            LrcLib.getLyrics(
                title = "Night Dancer",
                artist = "imase",
                duration = -1,
            )
        }
        // Network may or may not be reachable in offline CI, but UnsatisfiedLinkError must never happen
        if (result.isFailure) {
            val error = result.exceptionOrNull()
            assert(error is uniffi.fandos_lrclib.LrcLibException) {
                "Expected LrcLibException from Rust FFI, got: $error"
            }
        }
    }
}
