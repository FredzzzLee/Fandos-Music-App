/*
 * Fando's Music — Spotify-Style Blend Recommendation & Taste Match Engine
 *
 * Implements:
 * 1. Normalized track/artist matching across different YouTube Music IDs
 * 2. Weighted Cosine Similarity Taste Match Score (artist 55% + track 35% + listening vibe 10%)
 * 3. Fairness-balanced track selection (Shared Favorites -> Bridge Tracks -> Round-Robin Signatures)
 * 4. Deterministic daily rotation (same playlist for all members on the same day, fresh every 24h)
 * 5. Blend Story insights (Shared Anthem, Shared Artists, Listening Vibes)
 */

package com.fandos.music.blend

import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

object BlendEngine {
    private val NOISE_REGEX =
        Regex(
            """\((official|lyric|lyrics|audio|video|mv|hd|4k|live|visualizer|topic)[^)]*\)|\[(official|lyric|lyrics|audio|video|mv|hd|4k|live|visualizer)[^\]]*]""",
            RegexOption.IGNORE_CASE,
        )
    private val NON_ALNUM_REGEX = Regex("[^a-z0-9\\s]")
    private val MULTI_SPACE_REGEX = Regex("\\s+")

    fun todayDateKey(): String = LocalDate.now(ZoneOffset.UTC).toString()

    fun generateTitle(participants: List<BlendParticipant>): String {
        val names =
            participants
                .map { it.nickname.trim().ifBlank { it.email.substringBefore('@') } }
                .filter { it.isNotBlank() }
        return when (names.size) {
            0 -> "Blend"
            1 -> "${names[0]}'s Blend"
            2 -> "${names[0]} + ${names[1]}"
            3 -> "${names[0]}, ${names[1]} & ${names[2]}"
            else -> "${names[0]}, ${names[1]} + ${names.size - 2} others"
        }
    }

    fun generateCoverSeed(
        code: String,
        participants: List<BlendParticipant>,
    ): Long {
        var hash = 1125899906842597L
        val seedInput =
            buildString {
                append(code.uppercase(Locale.ROOT))
                participants.sortedBy { it.uid }.forEach {
                    append('|')
                    append(it.uid)
                }
            }
        for (ch in seedInput) {
            hash = 31L * hash + ch.code.toLong()
        }
        return hash
    }

    fun generate(
        code: String,
        participants: List<BlendParticipant>,
        dateKey: String = todayDateKey(),
        targetTrackCount: Int = BlendConstants.TARGET_TRACK_COUNT,
    ): Pair<List<BlendTrack>, BlendStoryInsights> {
        if (participants.isEmpty()) {
            return emptyList<BlendTrack>() to BlendStoryInsights()
        }

        val dailyRandom = Random("${code.uppercase(Locale.ROOT)}:$dateKey".hashCode().toLong())
        val participantVibes =
            participants.associate { participant ->
                participant.uid to detectListeningVibe(participant.listeningByHour)
            }

        if (participants.size == 1) {
            val solo = participants.first()
            val soloTracks =
                solo.topTracks
                    .sortedByDescending { it.score }
                    .take(targetTrackCount)
                    .map { t ->
                        BlendTrack(
                            id = t.id,
                            title = t.title,
                            artist = t.artist,
                            thumbnailUrl = t.thumbnailUrl,
                            duration = t.duration,
                            contributorUids = listOf(solo.uid),
                            reason = BlendTrackReason.SIGNATURE,
                        )
                    }
            val insights =
                BlendStoryInsights(
                    tasteMatchPercent = 0,
                    matchLabel = "Waiting for friends to join",
                    sharedAnthem = soloTracks.firstOrNull(),
                    sharedArtists =
                        solo.topArtists.entries
                            .sortedByDescending { it.value }
                            .take(5)
                            .map { it.key },
                    topVibeLabel = participantVibes[solo.uid].orEmpty(),
                    participantVibes = participantVibes,
                )
            return soloTracks to insights
        }

        // 1. Compute normalized track and artist maps per participant
        val trackVectors =
            participants.associate { p ->
                p.uid to
                    buildMap<String, Double> {
                        p.topTracks.forEach { t ->
                            val key = normalizeTrackKey(t.title, t.artist)
                            if (key.isNotBlank()) {
                                put(key, (get(key) ?: 0.0) + t.score.coerceAtLeast(0.5))
                            }
                        }
                    }
            }

        val artistVectors =
            participants.associate { p ->
                p.uid to
                    buildMap<String, Double> {
                        p.topArtists.forEach { (artist, count) ->
                            val key = normalizeArtistKey(artist)
                            if (key.isNotBlank() && count > 0) {
                                put(key, (get(key) ?: 0.0) + count.toDouble())
                            }
                        }
                        // Also fold artists from topTracks in case topArtists map is sparse
                        p.topTracks.forEach { t ->
                            extractPrimaryArtists(t.artist).forEach { artistName ->
                                val key = normalizeArtistKey(artistName)
                                if (key.isNotBlank()) {
                                    put(key, (get(key) ?: 0.0) + (t.score * 0.5).coerceAtLeast(0.5))
                                }
                            }
                        }
                    }
            }

        val hourVectors =
            participants.associate { p ->
                p.uid to
                    buildMap<String, Double> {
                        p.listeningByHour.forEachIndexed { hour, count ->
                            if (count > 0) put(hour.toString(), count.toDouble())
                        }
                    }
            }

        // 2. Compute pairwise Taste Match Score
        var pairCount = 0
        var totalSimilarity = 0.0
        for (i in participants.indices) {
            for (j in i + 1 until participants.size) {
                val u1 = participants[i].uid
                val u2 = participants[j].uid
                val artistSim = cosineSimilarity(artistVectors[u1].orEmpty(), artistVectors[u2].orEmpty())
                val trackSim = cosineSimilarity(trackVectors[u1].orEmpty(), trackVectors[u2].orEmpty())
                val hourSim = cosineSimilarity(hourVectors[u1].orEmpty(), hourVectors[u2].orEmpty())

                val hasHours = hourVectors[u1].orEmpty().isNotEmpty() && hourVectors[u2].orEmpty().isNotEmpty()
                val pairSim =
                    if (hasHours) {
                        artistSim * 0.55 + trackSim * 0.35 + hourSim * 0.10
                    } else {
                        artistSim * 0.62 + trackSim * 0.38
                    }
                totalSimilarity += pairSim
                pairCount++
            }
        }
        val rawSim = if (pairCount > 0) totalSimilarity / pairCount else 0.0
        val hasAnyData = participants.any { it.topTracks.isNotEmpty() || it.topArtists.isNotEmpty() }
        // Apply gentle curve so realistic overlaps (0.15..0.65 cosine) map to expressive Spotify-like % (38%..97%)
        val tasteMatchPercent =
            if (!hasAnyData) {
                0
            } else {
                val curved = sqrt(rawSim.coerceIn(0.0, 1.0)) * 0.85 + rawSim * 0.15
                (18.0 + curved * 81.0).roundToInt().coerceIn(18, 99)
            }

        // 3. Identify shared artists (present in >= 2 participants)
        val artistDisplayNames = mutableMapOf<String, String>()
        val artistMemberScores = mutableMapOf<String, MutableMap<String, Double>>()
        participants.forEach { p ->
            p.topArtists.forEach { (rawName, count) ->
                val key = normalizeArtistKey(rawName)
                if (key.isNotBlank() && count > 0) {
                    artistDisplayNames.putIfAbsent(key, rawName.trim())
                    artistMemberScores.getOrPut(key) { mutableMapOf() }[p.uid] = count.toDouble()
                }
            }
            p.topTracks.forEach { t ->
                extractPrimaryArtists(t.artist).forEach { rawName ->
                    val key = normalizeArtistKey(rawName)
                    if (key.isNotBlank()) {
                        artistDisplayNames.putIfAbsent(key, rawName.trim())
                        val map = artistMemberScores.getOrPut(key) { mutableMapOf() }
                        map[p.uid] = (map[p.uid] ?: 0.0) + t.score * 0.4
                    }
                }
            }
        }

        val sharedArtistEntries =
            artistMemberScores.entries
                .filter { it.value.size >= 2 }
                .sortedByDescending { entry ->
                    // Prioritize artists shared by more people and with balanced listening
                    entry.value.size * 100.0 + entry.value.values.sum()
                }
        val sharedArtistKeys = sharedArtistEntries.map { it.key }.toSet()
        val topSharedArtists =
            sharedArtistEntries
                .take(6)
                .mapNotNull { artistDisplayNames[it.key] }

        // 4. Group all candidate tracks by normalized key
        data class CandidateGroup(
            val normalizedKey: String,
            var representative: BlendTasteTrack,
            val contributors: MutableMap<String, Double> = linkedMapOf(),
        )

        val candidatesByKey = linkedMapOf<String, CandidateGroup>()
        participants.forEach { p ->
            p.topTracks.forEach { t ->
                if (t.id.isBlank() || t.title.isBlank()) return@forEach
                val key = normalizeTrackKey(t.title, t.artist)
                if (key.isBlank()) return@forEach
                val existing = candidatesByKey[key]
                if (existing == null) {
                    candidatesByKey[key] =
                        CandidateGroup(
                            normalizedKey = key,
                            representative = t,
                            contributors = linkedMapOf(p.uid to t.score),
                        )
                } else {
                    existing.contributors[p.uid] = (existing.contributors[p.uid] ?: 0.0) + t.score
                    // Prefer track entry with thumbnail and non-zero duration
                    if (existing.representative.thumbnailUrl.isBlank() && t.thumbnailUrl.isNotBlank()) {
                        existing.representative = t
                    }
                }
            }
        }

        val usedKeys = mutableSetOf<String>()

        // Tier 1: Shared Favorites (tracks listened to by >= 2 participants)
        val sharedFavoriteQuota = (targetTrackCount * 0.35).roundToInt().coerceAtLeast(4)
        val sharedFavorites =
            candidatesByKey.values
                .filter { it.contributors.size >= 2 }
                .sortedByDescending { group ->
                    val jitter = dailyRandom.nextDouble(0.92, 1.08)
                    (group.contributors.size * 50.0 + group.contributors.values.sum()) * jitter
                }.take(sharedFavoriteQuota)
                .map { group ->
                    usedKeys += group.normalizedKey
                    BlendTrack(
                        id = group.representative.id,
                        title = group.representative.title,
                        artist = group.representative.artist,
                        thumbnailUrl = group.representative.thumbnailUrl,
                        duration = group.representative.duration,
                        contributorUids =
                            group.contributors.entries
                                .sortedByDescending { it.value }
                                .map { it.key },
                        reason = BlendTrackReason.SHARED_FAVORITE,
                    )
                }

        // Tier 2: Bridge Tracks (tracks by artists shared by >= 2 participants)
        val bridgeQuota = (targetTrackCount * 0.25).roundToInt().coerceAtLeast(3)
        val bridgeTracks =
            candidatesByKey.values
                .filter { it.normalizedKey !in usedKeys }
                .mapNotNull { group ->
                    val matchedArtistKey =
                        extractPrimaryArtists(group.representative.artist)
                            .map { normalizeArtistKey(it) }
                            .firstOrNull { it in sharedArtistKeys }
                            ?: return@mapNotNull null
                    val artistFans = artistMemberScores[matchedArtistKey]?.keys?.toList().orEmpty()
                    val contributors =
                        (group.contributors.keys + artistFans)
                            .distinct()
                            .take(BlendConstants.MAX_PARTICIPANTS)
                    val score = group.contributors.values.sum() * dailyRandom.nextDouble(0.85, 1.15)
                    Triple(group, contributors, score)
                }.sortedByDescending { it.third }
                .take(bridgeQuota)
                .map { (group, contributors, _) ->
                    usedKeys += group.normalizedKey
                    BlendTrack(
                        id = group.representative.id,
                        title = group.representative.title,
                        artist = group.representative.artist,
                        thumbnailUrl = group.representative.thumbnailUrl,
                        duration = group.representative.duration,
                        contributorUids = contributors,
                        reason = BlendTrackReason.SHARED_ARTIST,
                    )
                }

        // Tier 3: Fair Round-Robin Signature Tracks per participant
        val remainingSlots = (targetTrackCount - sharedFavorites.size - bridgeTracks.size).coerceAtLeast(0)
        val perUserQueues =
            participants.associate { p ->
                val userPool =
                    p.topTracks
                        .filter { t ->
                            val key = normalizeTrackKey(t.title, t.artist)
                            key.isNotBlank() && key !in usedKeys
                        }.distinctBy { normalizeTrackKey(it.title, it.artist) }
                        .sortedByDescending { t ->
                            // Blend popularity with daily freshness jitter
                            t.score * dailyRandom.nextDouble(0.75, 1.25)
                        }.toMutableList()
                p.uid to userPool
            }

        val signatureTracks = mutableListOf<BlendTrack>()
        val rotatedParticipants = participants.shuffled(dailyRandom)
        var madeProgress = true
        while (signatureTracks.size < remainingSlots && madeProgress) {
            madeProgress = false
            for (p in rotatedParticipants) {
                if (signatureTracks.size >= remainingSlots) break
                val queue = perUserQueues[p.uid] ?: continue
                while (queue.isNotEmpty()) {
                    val candidate = queue.removeAt(0)
                    val key = normalizeTrackKey(candidate.title, candidate.artist)
                    if (key in usedKeys) continue
                    usedKeys += key
                    signatureTracks +=
                        BlendTrack(
                            id = candidate.id,
                            title = candidate.title,
                            artist = candidate.artist,
                            thumbnailUrl = candidate.thumbnailUrl,
                            duration = candidate.duration,
                            contributorUids = listOf(p.uid),
                            reason = BlendTrackReason.SIGNATURE,
                        )
                    madeProgress = true
                    break
                }
            }
        }

        // 5. Smoothly interleave Shared + Bridge + Signature tracks so listening flow feels natural
        val finalTracks = interleaveTracks(sharedFavorites, bridgeTracks, signatureTracks)

        // 6. Build Blend Story insights
        val sharedAnthem =
            sharedFavorites.firstOrNull()
                ?: bridgeTracks.firstOrNull()
                ?: finalTracks.firstOrNull()

        val matchLabel =
            when {
                tasteMatchPercent >= 90 -> "Musical Soulmates"
                tasteMatchPercent >= 78 -> "In Perfect Sync"
                tasteMatchPercent >= 62 -> "Great Chemistry"
                tasteMatchPercent >= 45 -> "Balanced Contrast"
                tasteMatchPercent > 0 -> "Opposites Attract"
                else -> "Just Getting Started"
            }

        val topVibeLabel =
            participantVibes.values
                .groupingBy { it }
                .eachCount()
                .maxByOrNull { it.value }
                ?.key
                .orEmpty()

        val insights =
            BlendStoryInsights(
                tasteMatchPercent = tasteMatchPercent,
                matchLabel = matchLabel,
                sharedAnthem = sharedAnthem,
                sharedArtists = topSharedArtists,
                topVibeLabel = topVibeLabel,
                participantVibes = participantVibes,
            )

        return finalTracks to insights
    }

    private fun interleaveTracks(
        shared: List<BlendTrack>,
        bridge: List<BlendTrack>,
        signatures: List<BlendTrack>,
    ): List<BlendTrack> {
        val result = mutableListOf<BlendTrack>()
        val sQueue = ArrayDeque(shared)
        val bQueue = ArrayDeque(bridge)
        val sigQueue = ArrayDeque(signatures)

        // Lead with 1 shared anthem if available, then alternate smoothly
        if (sQueue.isNotEmpty()) result += sQueue.removeFirst()

        var step = 0
        while (sQueue.isNotEmpty() || bQueue.isNotEmpty() || sigQueue.isNotEmpty()) {
            when (step % 4) {
                0 -> {
                    if (sigQueue.isNotEmpty()) result += sigQueue.removeFirst()
                    else if (sQueue.isNotEmpty()) result += sQueue.removeFirst()
                    else if (bQueue.isNotEmpty()) result += bQueue.removeFirst()
                }
                1 -> {
                    if (sQueue.isNotEmpty()) result += sQueue.removeFirst()
                    else if (sigQueue.isNotEmpty()) result += sigQueue.removeFirst()
                    else if (bQueue.isNotEmpty()) result += bQueue.removeFirst()
                }
                2 -> {
                    if (sigQueue.isNotEmpty()) result += sigQueue.removeFirst()
                    else if (bQueue.isNotEmpty()) result += bQueue.removeFirst()
                    else if (sQueue.isNotEmpty()) result += sQueue.removeFirst()
                }
                else -> {
                    if (bQueue.isNotEmpty()) result += bQueue.removeFirst()
                    else if (sigQueue.isNotEmpty()) result += sigQueue.removeFirst()
                    else if (sQueue.isNotEmpty()) result += sQueue.removeFirst()
                }
            }
            step++
        }
        return result
    }

    fun normalizeTrackKey(
        title: String,
        artist: String,
    ): String {
        val cleanTitle = cleanText(title)
        val primaryArtist = cleanText(extractPrimaryArtists(artist).firstOrNull().orEmpty())
        return if (primaryArtist.isNotBlank()) "$cleanTitle|$primaryArtist" else cleanTitle
    }

    fun normalizeArtistKey(artist: String): String = cleanText(artist)

    fun extractPrimaryArtists(rawArtist: String): List<String> =
        rawArtist
            .split(",", "&", "feat.", "ft.", "x", "•")
            .map { it.trim() }
            .filter { it.length >= 2 }

    private fun cleanText(raw: String): String {
        val noNoise = NOISE_REGEX.replace(raw, " ")
        val alnum = NON_ALNUM_REGEX.replace(noNoise.lowercase(Locale.ROOT), " ")
        return MULTI_SPACE_REGEX.replace(alnum, " ").trim()
    }

    private fun cosineSimilarity(
        a: Map<String, Double>,
        b: Map<String, Double>,
    ): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        var dot = 0.0
        var normA = 0.0
        var normB = 0.0
        a.forEach { (k, v) ->
            normA += v * v
            b[k]?.let { bv -> dot += v * bv }
        }
        b.values.forEach { v -> normB += v * v }
        val denom = sqrt(normA) * sqrt(normB)
        return if (denom <= 0.0) 0.0 else (dot / denom).coerceIn(0.0, 1.0)
    }

    fun detectListeningVibe(listeningByHour: List<Int>): String {
        if (listeningByHour.size < 24 || listeningByHour.sum() == 0) return "All-Day Listener"
        val morning = (5..11).sumOf { listeningByHour[it] }
        val afternoon = (12..17).sumOf { listeningByHour[it] }
        val evening = (18..21).sumOf { listeningByHour[it] }
        val night = (22..23).sumOf { listeningByHour[it] } + (0..4).sumOf { listeningByHour[it] }
        return when (maxOf(morning, afternoon, evening, night)) {
            night -> "Night Owl"
            morning -> "Early Bird"
            evening -> "Evening Chill"
            else -> "Afternoon Cruiser"
        }
    }
}
