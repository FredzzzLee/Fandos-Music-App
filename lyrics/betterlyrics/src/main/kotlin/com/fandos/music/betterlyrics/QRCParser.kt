/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */
package com.fandos.music.betterlyrics

object QRCParser {
    data class ParsedLine(
        val text: String,
        val startTime: Double,
        val endTime: Double,
        val words: List<ParsedWord>,
        val agent: String? = null,
        val agentName: String? = null,
    )

    data class ParsedWord(
        val text: String,
        val startTime: Double,
        val endTime: Double,
    )

    fun isQrc(content: String): Boolean = uniffi.fandos_lyrics_parser.isQrc(content)

    fun hasWordTimings(content: String): Boolean = uniffi.fandos_lyrics_parser.hasQrcWordTimings(content)

    fun parseQrc(content: String): List<ParsedLine> =
        uniffi.fandos_lyrics_parser.parseQrc(content).map { line ->
            ParsedLine(
                text = line.text,
                startTime = line.startTime,
                endTime = line.endTime,
                words =
                    line.words.map { word ->
                        ParsedWord(
                            text = word.text,
                            startTime = word.startTime,
                            endTime = word.endTime,
                        )
                    },
                agent = line.agent,
                agentName = line.agentName,
            )
        }
}
