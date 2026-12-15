/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */
package com.fandos.music.betterlyrics

import uniffi.fandos_lyrics_parser.TtmlParseException as RustTtmlParseException

object TTMLParser {
    data class ParsedLine(
        val text: String,
        val startTime: Double,
        val endTime: Double,
        val words: List<ParsedWord>,
        val isBackground: Boolean = false,
        val agent: String? = null,
        val providerRomanizedText: String? = null,
        val providerRomanizedWords: List<String>? = null,
        val providerRomanizedLanguage: String? = null,
        val providerTranslationText: String? = null,
    )

    data class ParsedWord(
        val text: String,
        val startTime: Double,
        val endTime: Double,
        val isBackground: Boolean = false,
    )

    fun parseDocument(ttml: String): Result<TtmlDocument> =
        runCatching {
            val doc = uniffi.fandos_lyrics_parser.parseTtmlDocument(ttml)
            TtmlDocument(
                language = doc.language,
                timingMode =
                    when (doc.timingMode) {
                        uniffi.fandos_lyrics_parser.TtmlTimingMode.WORD -> TtmlTimingMode.WORD
                        uniffi.fandos_lyrics_parser.TtmlTimingMode.LINE -> TtmlTimingMode.LINE
                    },
                agents = doc.agents.map { it.toModel() },
                lines = doc.lines.map { it.toModel() },
            )
        }.recoverCatching { throwable ->
            when (throwable) {
                is RustTtmlParseException.UnsafeXml -> throw TtmlParseException(TtmlParseFailure.UNSAFE_XML, throwable)
                is RustTtmlParseException.MalformedXml -> throw TtmlParseException(TtmlParseFailure.MALFORMED_XML, throwable)
                is RustTtmlParseException.MissingLines -> throw TtmlParseException(TtmlParseFailure.MISSING_LINES, throwable)
                is RustTtmlParseException.InvalidTiming -> throw TtmlParseException(TtmlParseFailure.INVALID_TIMING, throwable)
                is TtmlParseException -> throw throwable
                else -> throw TtmlParseException(TtmlParseFailure.MALFORMED_XML, throwable)
            }
        }

    fun parseTTML(ttml: String): List<ParsedLine> =
        uniffi.fandos_lyrics_parser.parseTtmlLines(ttml).map { line ->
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
                            isBackground = word.isBackground,
                        )
                    },
                isBackground = line.isBackground,
                agent = line.agent,
                providerRomanizedText = line.providerRomanizedText,
                providerRomanizedWords = line.providerRomanizedWords,
                providerRomanizedLanguage = line.providerRomanizedLanguage,
                providerTranslationText = line.providerTranslationText,
            )
        }

    private fun uniffi.fandos_lyrics_parser.TtmlAgent.toModel(): TtmlAgent =
        TtmlAgent(
            id = id,
            name = name,
            type =
                when (agentType) {
                    uniffi.fandos_lyrics_parser.TtmlAgentType.PERSON -> TtmlAgentType.PERSON
                    uniffi.fandos_lyrics_parser.TtmlAgentType.CHARACTER -> TtmlAgentType.CHARACTER
                    uniffi.fandos_lyrics_parser.TtmlAgentType.GROUP -> TtmlAgentType.GROUP
                    uniffi.fandos_lyrics_parser.TtmlAgentType.ORGANIZATION -> TtmlAgentType.ORGANIZATION
                    uniffi.fandos_lyrics_parser.TtmlAgentType.OTHER -> TtmlAgentType.OTHER
                },
            order = order,
        )

    private fun uniffi.fandos_lyrics_parser.TtmlTrack.toModel(): TtmlTrack =
        TtmlTrack(
            text = text,
            language = language,
            segments =
                segments.map { seg ->
                    TtmlSegment(
                        text = seg.text,
                        timing = seg.timing?.let { TtmlTimeRange(it.startMs, it.endMs) },
                    )
                },
        )

    private fun uniffi.fandos_lyrics_parser.TtmlLine.toModel(): TtmlLine =
        TtmlLine(
            key = key,
            sourceOrder = sourceOrder,
            timing = TtmlTimeRange(timing.startMs, timing.endMs),
            text = text,
            main = main.toModel(),
            backgrounds = backgrounds.map { it.toModel() },
            translations = translations.map { it.toModel() },
            romanizations = romanizations.map { it.toModel() },
            agents = agents.map { it.toModel() },
        )
}
