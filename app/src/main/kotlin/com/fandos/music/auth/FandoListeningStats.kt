/*
 * Fando's Music — Cross-Platform Listening Stats Models & Firestore/JSON Codec
 * Mirrors the exact Firestore `users/{email}.stats` structure used by Fando's Music Web:
 *   {
 *     songsPlayed: Int,
 *     listeningTime: Long (seconds),
 *     artists: { [artistName]: Int },
 *     songs: { [songId]: { id, title, artist, thumbnail, count } },
 *     listeningByDay: [Int x 7] (Sun=0..Sat=6),
 *     listeningByHour: [Int x 24] (0..23),
 *     monthly: {
 *       "YYYY-MM": { listeningTime, songsPlayed, artists, songs }
 *     }
 *   }
 */

package com.fandos.music.auth

import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.util.Locale

@Immutable
data class FandoStatSong(
    val id: String,
    val title: String,
    val artist: String,
    val thumbnail: String,
    val count: Int,
)

@Immutable
data class FandoMonthlyStats(
    val monthKey: String,
    val listeningTime: Long = 0L,
    val songsPlayed: Int = 0,
    val artists: Map<String, Int> = emptyMap(),
    val songs: Map<String, FandoStatSong> = emptyMap(),
)

@Immutable
data class FandoListeningStats(
    val songsPlayed: Int = 0,
    val listeningTime: Long = 0L,
    val artists: Map<String, Int> = emptyMap(),
    val songs: Map<String, FandoStatSong> = emptyMap(),
    val listeningByDay: List<Int> = List(7) { 0 },
    val listeningByHour: List<Int> = List(24) { 0 },
    val monthly: Map<String, FandoMonthlyStats> = emptyMap(),
) {
    fun topArtists(limit: Int = 5): List<Pair<String, Int>> =
        artists.entries
            .sortedByDescending { it.value }
            .take(limit)
            .map { it.key to it.value }

    fun topSongs(limit: Int = 5): List<FandoStatSong> =
        songs.values
            .sortedByDescending { it.count }
            .take(limit)

    fun topArtistThumbnail(artistName: String?): String? {
        if (artistName.isNullOrBlank()) return null
        return songs.values
            .filter { it.artist.equals(artistName, ignoreCase = true) && it.thumbnail.isNotBlank() }
            .maxByOrNull { it.count }
            ?.thumbnail
            ?: songs.values
                .firstOrNull { it.artist.contains(artistName, ignoreCase = true) && it.thumbnail.isNotBlank() }
                ?.thumbnail
    }

    fun recordPlay(
        songId: String,
        title: String,
        artist: String,
        thumbnail: String,
        playedSeconds: Long,
        now: LocalDateTime = LocalDateTime.now(),
    ): FandoListeningStats {
        val cleanId = songId.trim().ifBlank { return this }
        val cleanTitle = title.trim().ifBlank { "Unknown Song" }
        val cleanArtist = artist.trim().ifBlank { "Unknown Artist" }
        val cleanThumb = thumbnail.trim()
        val addSeconds = playedSeconds.coerceIn(1L, 7200L)

        val monthKey = String.format(Locale.US, "%04d-%02d", now.year, now.monthValue)
        // Web uses JS Date.getDay(): Sun=0, Mon=1..Sat=6
        val dayIndex =
            when (now.dayOfWeek) {
                DayOfWeek.SUNDAY -> 0
                DayOfWeek.MONDAY -> 1
                DayOfWeek.TUESDAY -> 2
                DayOfWeek.WEDNESDAY -> 3
                DayOfWeek.THURSDAY -> 4
                DayOfWeek.FRIDAY -> 5
                DayOfWeek.SATURDAY -> 6
            }
        val hourIndex = now.hour.coerceIn(0, 23)

        val nextArtists = artists.toMutableMap()
        nextArtists[cleanArtist] = (nextArtists[cleanArtist] ?: 0) + 1

        val nextSongs = songs.toMutableMap()
        val prevSong = nextSongs[cleanId]
        nextSongs[cleanId] =
            FandoStatSong(
                id = cleanId,
                title = cleanTitle,
                artist = cleanArtist,
                thumbnail = cleanThumb.ifBlank { prevSong?.thumbnail.orEmpty() },
                count = (prevSong?.count ?: 0) + 1,
            )

        val nextDay = listeningByDay.toMutableList().also { list ->
            while (list.size < 7) list.add(0)
            list[dayIndex] = list[dayIndex] + 1
        }
        val nextHour = listeningByHour.toMutableList().also { list ->
            while (list.size < 24) list.add(0)
            list[hourIndex] = list[hourIndex] + 1
        }

        val prevMonth = monthly[monthKey] ?: FandoMonthlyStats(monthKey = monthKey)
        val nextMonthArtists = prevMonth.artists.toMutableMap()
        nextMonthArtists[cleanArtist] = (nextMonthArtists[cleanArtist] ?: 0) + 1

        val nextMonthSongs = prevMonth.songs.toMutableMap()
        val prevMonthSong = nextMonthSongs[cleanId]
        nextMonthSongs[cleanId] =
            FandoStatSong(
                id = cleanId,
                title = cleanTitle,
                artist = cleanArtist,
                thumbnail = cleanThumb.ifBlank { prevMonthSong?.thumbnail.orEmpty() },
                count = (prevMonthSong?.count ?: 0) + 1,
            )

        val nextMonthly = monthly.toMutableMap()
        nextMonthly[monthKey] =
            prevMonth.copy(
                listeningTime = prevMonth.listeningTime + addSeconds,
                songsPlayed = prevMonth.songsPlayed + 1,
                artists = nextMonthArtists,
                songs = nextMonthSongs,
            )

        return copy(
            songsPlayed = songsPlayed + 1,
            listeningTime = listeningTime + addSeconds,
            artists = nextArtists,
            songs = nextSongs,
            listeningByDay = nextDay,
            listeningByHour = nextHour,
            monthly = nextMonthly,
        )
    }

    companion object {
        val Empty = FandoListeningStats()
    }
}

object FandoListeningStatsCodec {
    fun toJson(stats: FandoListeningStats): String {
        val obj = JSONObject()
        obj.put("songsPlayed", stats.songsPlayed)
        obj.put("listeningTime", stats.listeningTime)

        val artistsObj = JSONObject()
        stats.artists.forEach { (k, v) -> artistsObj.put(k, v) }
        obj.put("artists", artistsObj)

        val songsObj = JSONObject()
        stats.songs.forEach { (k, s) ->
            songsObj.put(
                k,
                JSONObject()
                    .put("id", s.id)
                    .put("title", s.title)
                    .put("artist", s.artist)
                    .put("thumbnail", s.thumbnail)
                    .put("count", s.count),
            )
        }
        obj.put("songs", songsObj)

        obj.put("listeningByDay", JSONArray(stats.listeningByDay))
        obj.put("listeningByHour", JSONArray(stats.listeningByHour))

        val monthlyObj = JSONObject()
        stats.monthly.forEach { (monthKey, m) ->
            val mArtists = JSONObject()
            m.artists.forEach { (k, v) -> mArtists.put(k, v) }
            val mSongs = JSONObject()
            m.songs.forEach { (k, s) ->
                mSongs.put(
                    k,
                    JSONObject()
                        .put("id", s.id)
                        .put("title", s.title)
                        .put("artist", s.artist)
                        .put("thumbnail", s.thumbnail)
                        .put("count", s.count),
                )
            }
            monthlyObj.put(
                monthKey,
                JSONObject()
                    .put("listeningTime", m.listeningTime)
                    .put("songsPlayed", m.songsPlayed)
                    .put("artists", mArtists)
                    .put("songs", mSongs),
            )
        }
        obj.put("monthly", monthlyObj)
        return obj.toString()
    }

    fun fromJson(raw: String?): FandoListeningStats {
        if (raw.isNullOrBlank()) return FandoListeningStats.Empty
        return runCatching {
            val obj = JSONObject(raw)
            val artists = parsePlainIntMap(obj.optJSONObject("artists"))
            val songs = parsePlainSongMap(obj.optJSONObject("songs"))
            val byDay = parsePlainIntList(obj.optJSONArray("listeningByDay"), 7)
            val byHour = parsePlainIntList(obj.optJSONArray("listeningByHour"), 24)
            val monthly = mutableMapOf<String, FandoMonthlyStats>()
            val monthlyObj = obj.optJSONObject("monthly")
            if (monthlyObj != null) {
                val keys = monthlyObj.keys()
                while (keys.hasNext()) {
                    val monthKey = keys.next()
                    val mObj = monthlyObj.optJSONObject(monthKey) ?: continue
                    monthly[monthKey] =
                        FandoMonthlyStats(
                            monthKey = monthKey,
                            listeningTime = mObj.optLong("listeningTime", 0L),
                            songsPlayed = mObj.optInt("songsPlayed", 0),
                            artists = parsePlainIntMap(mObj.optJSONObject("artists")),
                            songs = parsePlainSongMap(mObj.optJSONObject("songs")),
                        )
                }
            }
            FandoListeningStats(
                songsPlayed = obj.optInt("songsPlayed", 0),
                listeningTime = obj.optLong("listeningTime", 0L),
                artists = artists,
                songs = songs,
                listeningByDay = byDay,
                listeningByHour = byHour,
                monthly = monthly,
            )
        }.getOrDefault(FandoListeningStats.Empty)
    }

    fun fromFirestoreValue(statsValueObj: JSONObject?): FandoListeningStats? {
        val fields = statsValueObj?.optJSONObject("mapValue")?.optJSONObject("fields") ?: return null
        val songsPlayed = fsInt(fields.optJSONObject("songsPlayed"))
        val listeningTime = fsLong(fields.optJSONObject("listeningTime"))
        val artists = parseFsIntMap(fields.optJSONObject("artists"))
        val songs = parseFsSongMap(fields.optJSONObject("songs"))
        val byDay = parseFsIntList(fields.optJSONObject("listeningByDay"), 7)
        val byHour = parseFsIntList(fields.optJSONObject("listeningByHour"), 24)
        val monthly = mutableMapOf<String, FandoMonthlyStats>()
        val monthlyFields = fields.optJSONObject("monthly")?.optJSONObject("mapValue")?.optJSONObject("fields")
        if (monthlyFields != null) {
            val keys = monthlyFields.keys()
            while (keys.hasNext()) {
                val monthKey = keys.next()
                val mFields = monthlyFields.optJSONObject(monthKey)?.optJSONObject("mapValue")?.optJSONObject("fields")
                    ?: continue
                monthly[monthKey] =
                    FandoMonthlyStats(
                        monthKey = monthKey,
                        listeningTime = fsLong(mFields.optJSONObject("listeningTime")),
                        songsPlayed = fsInt(mFields.optJSONObject("songsPlayed")),
                        artists = parseFsIntMap(mFields.optJSONObject("artists")),
                        songs = parseFsSongMap(mFields.optJSONObject("songs")),
                    )
            }
        }
        return FandoListeningStats(
            songsPlayed = songsPlayed,
            listeningTime = listeningTime,
            artists = artists,
            songs = songs,
            listeningByDay = byDay,
            listeningByHour = byHour,
            monthly = monthly,
        )
    }

    fun toFirestoreValue(stats: FandoListeningStats): JSONObject {
        val fields =
            JSONObject()
                .put("songsPlayed", fsIntegerVal(stats.songsPlayed.toLong()))
                .put("listeningTime", fsIntegerVal(stats.listeningTime))
                .put("artists", fsIntMapVal(stats.artists))
                .put("songs", fsSongMapVal(stats.songs))
                .put("listeningByDay", fsIntArrayVal(stats.listeningByDay))
                .put("listeningByHour", fsIntArrayVal(stats.listeningByHour))

        val monthlyFields = JSONObject()
        stats.monthly.forEach { (monthKey, m) ->
            val mFields =
                JSONObject()
                    .put("listeningTime", fsIntegerVal(m.listeningTime))
                    .put("songsPlayed", fsIntegerVal(m.songsPlayed.toLong()))
                    .put("artists", fsIntMapVal(m.artists))
                    .put("songs", fsSongMapVal(m.songs))
            monthlyFields.put(monthKey, JSONObject().put("mapValue", JSONObject().put("fields", mFields)))
        }
        fields.put("monthly", JSONObject().put("mapValue", JSONObject().put("fields", monthlyFields)))

        return JSONObject().put("mapValue", JSONObject().put("fields", fields))
    }

    private fun parsePlainIntMap(obj: JSONObject?): Map<String, Int> {
        if (obj == null) return emptyMap()
        val result = LinkedHashMap<String, Int>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            result[k] = obj.optInt(k, 0)
        }
        return result
    }

    private fun parsePlainSongMap(obj: JSONObject?): Map<String, FandoStatSong> {
        if (obj == null) return emptyMap()
        val result = LinkedHashMap<String, FandoStatSong>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val s = obj.optJSONObject(k) ?: continue
            result[k] =
                FandoStatSong(
                    id = s.optString("id", k),
                    title = s.optString("title", ""),
                    artist = s.optString("artist", ""),
                    thumbnail = s.optString("thumbnail", ""),
                    count = s.optInt("count", 0),
                )
        }
        return result
    }

    private fun parsePlainIntList(
        arr: JSONArray?,
        expectedSize: Int,
    ): List<Int> =
        List(expectedSize) { idx ->
            if (arr != null && idx < arr.length()) arr.optInt(idx, 0) else 0
        }

    private fun fsInt(obj: JSONObject?): Int = fsLong(obj).toInt()

    private fun fsLong(obj: JSONObject?): Long {
        if (obj == null) return 0L
        obj.optString("integerValue").toLongOrNull()?.let { return it }
        val d = obj.optDouble("doubleValue", Double.NaN)
        return if (!d.isNaN()) d.toLong() else 0L
    }

    private fun fsStr(obj: JSONObject?): String = obj?.optString("stringValue").orEmpty()

    private fun parseFsIntMap(obj: JSONObject?): Map<String, Int> {
        val fields = obj?.optJSONObject("mapValue")?.optJSONObject("fields") ?: return emptyMap()
        val result = LinkedHashMap<String, Int>()
        val keys = fields.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            result[k] = fsInt(fields.optJSONObject(k))
        }
        return result
    }

    private fun parseFsSongMap(obj: JSONObject?): Map<String, FandoStatSong> {
        val fields = obj?.optJSONObject("mapValue")?.optJSONObject("fields") ?: return emptyMap()
        val result = LinkedHashMap<String, FandoStatSong>()
        val keys = fields.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val sFields = fields.optJSONObject(k)?.optJSONObject("mapValue")?.optJSONObject("fields") ?: continue
            result[k] =
                FandoStatSong(
                    id = fsStr(sFields.optJSONObject("id")).ifBlank { k },
                    title = fsStr(sFields.optJSONObject("title")),
                    artist = fsStr(sFields.optJSONObject("artist")),
                    thumbnail = fsStr(sFields.optJSONObject("thumbnail")),
                    count = fsInt(sFields.optJSONObject("count")),
                )
        }
        return result
    }

    private fun parseFsIntList(
        obj: JSONObject?,
        expectedSize: Int,
    ): List<Int> {
        val values = obj?.optJSONObject("arrayValue")?.optJSONArray("values")
        return List(expectedSize) { idx ->
            if (values != null && idx < values.length()) fsInt(values.optJSONObject(idx)) else 0
        }
    }

    private fun fsStringVal(value: String): JSONObject = JSONObject().put("stringValue", value)

    private fun fsIntegerVal(value: Long): JSONObject = JSONObject().put("integerValue", value.toString())

    private fun fsIntMapVal(map: Map<String, Int>): JSONObject {
        val fields = JSONObject()
        map.forEach { (k, v) -> fields.put(k, fsIntegerVal(v.toLong())) }
        return JSONObject().put("mapValue", JSONObject().put("fields", fields))
    }

    private fun fsSongMapVal(map: Map<String, FandoStatSong>): JSONObject {
        val fields = JSONObject()
        map.forEach { (k, s) ->
            val sFields =
                JSONObject()
                    .put("id", fsStringVal(s.id))
                    .put("title", fsStringVal(s.title))
                    .put("artist", fsStringVal(s.artist))
                    .put("thumbnail", fsStringVal(s.thumbnail))
                    .put("count", fsIntegerVal(s.count.toLong()))
            fields.put(k, JSONObject().put("mapValue", JSONObject().put("fields", sFields)))
        }
        return JSONObject().put("mapValue", JSONObject().put("fields", fields))
    }

    private fun fsIntArrayVal(list: List<Int>): JSONObject {
        val values = JSONArray()
        list.forEach { v -> values.put(fsIntegerVal(v.toLong())) }
        return JSONObject().put("arrayValue", JSONObject().put("values", values))
    }
}
