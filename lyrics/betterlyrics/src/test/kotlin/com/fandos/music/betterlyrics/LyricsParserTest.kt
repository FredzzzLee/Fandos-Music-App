/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.fandos.music.betterlyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsParserTest {
    @Test
    fun parsesTtmlDocumentAndLines() {
        val ttml =
            """
            <?xml version="1.0" encoding="utf-8"?>
            <tt xmlns="http://www.w3.org/ns/ttml" ttm:agent="v1">
              <body>
                <div>
                  <p begin="00:00:01.000" end="00:00:05.000">
                    <span begin="00:00:01.000" end="00:00:02.000">mi</span>
                    <span begin="00:00:02.000" end="00:00:03.000">ne,</span>
                  </p>
                </div>
              </body>
            </tt>
            """.trimIndent()

        val doc = TTMLParser.parseDocument(ttml).getOrThrow()
        assertEquals(TtmlTimingMode.WORD, doc.timingMode)
        assertEquals(1, doc.lines.size)
        assertEquals(1000L, doc.lines[0].timing.startMs)
        assertEquals(5000L, doc.lines[0].timing.endMs)

        val lines = TTMLParser.parseTTML(ttml)
        assertEquals(1, lines.size)
        assertEquals(2, lines[0].words.size)
        assertEquals("mi", lines[0].words[0].text)
        assertEquals("ne,", lines[0].words[1].text)
    }

    @Test
    fun rejectsUnsafeXml() {
        val unsafe = """<!DOCTYPE tt SYSTEM "http://example.com/a.dtd"><tt/>"""
        val result = TTMLParser.parseDocument(unsafe)
        assertTrue(result.isFailure)
        val err = result.exceptionOrNull() as TtmlParseException
        assertEquals(TtmlParseFailure.UNSAFE_XML, err.failure)
    }

    @Test
    fun parsesQrcWithWordsAndAgent() {
        val qrc = "[ti:Test]\n[1000,2000]A(1000,500)li(1500,500)ce:(2000,100)Hello (2100,400)world(2500,500)"
        assertTrue(QRCParser.isQrc(qrc))
        assertTrue(QRCParser.hasWordTimings(qrc))
        val lines = QRCParser.parseQrc(qrc)
        assertEquals(1, lines.size)
        assertEquals("v1", lines[0].agent)
        assertEquals("Alice", lines[0].agentName)
        assertEquals("Hello world", lines[0].text)
        assertEquals(2, lines[0].words.size)
    }
}
