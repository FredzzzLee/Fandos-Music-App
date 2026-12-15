/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.fandos.music.together

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TogetherCoreTest {
    @Test
    fun normalizeBaseUrlOrNull_handlesSchemesBareHostsAndInvalidInputs() {
        assertEquals(
            "https://together.example.com",
            TogetherOnlineEndpoint.normalizeBaseUrlOrNull("https://together.example.com/"),
        )
        assertEquals(
            "https://together.example.com",
            TogetherOnlineEndpoint.normalizeBaseUrlOrNull("together.example.com"),
        )
        assertEquals(
            "http://192.168.1.50:8080",
            TogetherOnlineEndpoint.normalizeBaseUrlOrNull("192.168.1.50:8080/"),
        )
        assertEquals(
            "http://localhost:3000",
            TogetherOnlineEndpoint.normalizeBaseUrlOrNull("localhost:3000"),
        )
        assertEquals(
            "https://relay.example.com/api",
            TogetherOnlineEndpoint.normalizeBaseUrlOrNull("wss://relay.example.com/api/"),
        )
        assertNull(TogetherOnlineEndpoint.normalizeBaseUrlOrNull("   "))
        assertNull(TogetherOnlineEndpoint.normalizeBaseUrlOrNull("ftp://example.com"))
    }

    @Test
    fun onlineWebSocketUrlOrNull_derivesAndRewritesLocalhostUrls() {
        assertEquals(
            "wss://together.example.com/v1/together/ws",
            TogetherOnlineEndpoint.onlineWebSocketUrlOrNull(
                rawWsUrl = "ws://localhost:8080/v1/together/ws",
                baseUrl = "https://together.example.com",
            ),
        )
        assertEquals(
            "wss://together.example.com/v1/together/ws",
            TogetherOnlineEndpoint.onlineWebSocketUrlOrNull(
                rawWsUrl = "/v1/together/ws",
                baseUrl = "https://together.example.com",
            ),
        )
        assertEquals(
            "ws://192.168.1.10:8080/v1/together/ws",
            TogetherOnlineEndpoint.onlineWebSocketUrlOrNull(
                rawWsUrl = "",
                baseUrl = "http://192.168.1.10:8080",
            ),
        )
    }

    @Test
    fun togetherLink_encodesAndDecodesAllSupportedFormats() {
        val info =
            TogetherJoinInfo(
                host = "192.168.1.24",
                port = 42117,
                sessionId = "sid-123",
                sessionKey = "key-abc",
            )
        val encoded = TogetherLink.encode(info)
        assertTrue(encoded.startsWith("fandosmusic://together?"))
        assertEquals(info, TogetherLink.decode(encoded))
        assertEquals(info, TogetherLink.decode(info.toWebShareUrl()))
        assertEquals(info, TogetherLink.decode("192.168.1.24|42117|sid-123|key-abc"))
        assertEquals(info, TogetherLink.decode("ws://192.168.1.24:42117/together?sid=sid-123&key=key-abc"))
        assertNull(TogetherLink.decode("not-a-valid-link"))

        assertEquals("https://fandomusic.web.app/together?code=K7M9PQ", TogetherLink.onlineShareUrl("k7m9pq"))
        assertEquals("K7M9PQ", TogetherLink.extractOnlineCode("https://fandomusic.web.app/together?code=k7m9pq"))
        assertEquals("K7M9PQ", TogetherLink.extractOnlineCode("fandosmusic://together?code=K7M9PQ"))
        assertEquals("K7M9PQ", TogetherLink.extractOnlineCode(" k7m-9pq "))
        assertNull(TogetherLink.extractOnlineCode("https://fandomusic.web.app/together?host=192.168.1.1"))

        val generated = TogetherFirebaseCodeGenerator.generate()
        assertEquals(6, generated.length)
        assertEquals(generated, TogetherLink.extractOnlineCode(generated))
    }

    @Test
    fun playbackSync_detectsStaleStatesAndDriftThresholds() {
        assertTrue(
            TogetherPlaybackSync.isStaleRoomState(
                sentAtElapsedRealtimeMs = 1000L,
                lastAppliedSentAtElapsedRealtimeMs = 1500L,
                force = false,
            ),
        )
        assertFalse(
            TogetherPlaybackSync.isStaleRoomState(
                sentAtElapsedRealtimeMs = 1000L,
                lastAppliedSentAtElapsedRealtimeMs = 1500L,
                force = true,
            ),
        )
        assertTrue(
            TogetherPlaybackSync.shouldSeekForDrift(
                currentPositionMs = 10_000L,
                targetPositionMs = 10_900L,
                isPlaying = true,
                isOnlineSession = false,
            ),
        )
        assertFalse(
            TogetherPlaybackSync.shouldSeekForDrift(
                currentPositionMs = 10_000L,
                targetPositionMs = 10_900L,
                isPlaying = true,
                isOnlineSession = true,
            ),
        )
        assertTrue(
            TogetherPlaybackSync.shouldSeekForDrift(
                currentPositionMs = 10_000L,
                targetPositionMs = 10_300L,
                isPlaying = false,
                isOnlineSession = true,
            ),
        )
    }

    @Test
    fun guestPlaybackPlanner_respectsPermissions() {
        val track = TogetherTrack(id = "track-2", title = "Track Two")
        val roomBlocked =
            TogetherRoomState(
                sessionId = "s1",
                hostId = "host",
                settings = TogetherRoomSettings(allowGuestsToControlPlayback = false, allowGuestsToAddTracks = true),
            )
        assertTrue(
            TogetherGuestPlaybackPlanner
                .planPlayTrackNow(roomBlocked, track, positionMs = 0L, playWhenReady = true)
                .isEmpty(),
        )

        val roomAllowedAdd =
            TogetherRoomState(
                sessionId = "s1",
                hostId = "host",
                settings = TogetherRoomSettings(allowGuestsToControlPlayback = true, allowGuestsToAddTracks = true),
                isPlaying = false,
            )
        val ops = TogetherGuestPlaybackPlanner.planPlayTrackNow(roomAllowedAdd, track, positionMs = 0L, playWhenReady = true)
        assertEquals(3, ops.size)
        assertTrue(ops[0] is TogetherGuestOp.AddTrack)
        assertEquals(TogetherGuestOp.Control(ControlAction.SeekToTrack("track-2", 0L)), ops[1])
        assertEquals(TogetherGuestOp.Control(ControlAction.Play), ops[2])
    }

    @Test
    fun togetherJson_roundTripsSeekAndModerationMessages() {
        val seekMsg: TogetherMessage =
            ControlRequest(
                sessionId = "s1",
                participantId = "p1",
                action = ControlAction.SeekTo(positionMs = 42_500L),
            )
        val encodedSeek = TogetherJson.json.encodeToString(TogetherMessage.serializer(), seekMsg)
        val decodedSeek = TogetherJson.json.decodeFromString(TogetherMessage.serializer(), encodedSeek)
        assertEquals(seekMsg, decodedSeek)

        val kickMsg: TogetherMessage = KickParticipant(sessionId = "s1", participantId = "p2", reason = "Kicked")
        val encodedKick = TogetherJson.json.encodeToString(TogetherMessage.serializer(), kickMsg)
        val decodedKick = TogetherJson.json.decodeFromString(TogetherMessage.serializer(), encodedKick)
        assertNotNull(decodedKick)
        assertEquals(kickMsg, decodedKick)
    }
}
