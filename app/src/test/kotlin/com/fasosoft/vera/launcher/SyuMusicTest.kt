package com.fasosoft.vera.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Message du lecteur FYT (v0.32) : titre, artiste, état et position, rien d'autre. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SyuMusicTest {
    private fun parse(vararg extras: Pair<String, Any?>) = SyuMusic.parse(SyuMusic.PACKAGE) { mapOf(*extras)[it] }

    @Test
    fun `reads the launcher message of com_syu_music`() {
        val track = parse(
            "title" to "Yafa",
            "play_artist" to "Floby",
            "play_state" to true,
            "play_cur" to 61_000L,
            "play_total" to 240_000L,
        )
        assertEquals("Yafa", track.title)
        assertEquals("Floby", track.artist)
        assertEquals(true, track.playing)
        assertEquals(61_000L, track.position)
        assertEquals(240_000L, track.duration)
    }

    @Test
    fun `unknown title falls back to the file name`() {
        val track = parse("title" to "<Unknown>", "play_path" to "/storage/usb/Musique/Bil Aka Kora - Ben.mp3")
        assertEquals("Bil Aka Kora - Ben", track.title)
        assertNull(track.artist)
    }

    @Test
    fun `broadcast keys and integer positions are read too`() {
        val track = parse("track" to "Wend Kouni", "artist" to "Smarty", "playing" to false, "position" to 5)
        assertEquals("Wend Kouni", track.title)
        assertEquals("Smarty", track.artist)
        assertEquals(false, track.playing)
        assertEquals(5L, track.position)
    }

    @Test
    fun `stale state gives way to the sound of android`() {
        val track = parse("title" to "Yafa", "play_state" to true).copy(at = 1_000L)
        assertTrue(track.playingAt(now = 2_000L, active = false))
        assertFalse(track.playingAt(now = 60_000L, active = false))
        assertTrue(track.playingAt(now = 60_000L, active = true))
    }

    @Test
    fun `steady state from the unit service keeps its value`() {
        val track = PlayerTrack("com.syu.bt", "Yafa", "Floby", true, 0, 0, at = 1_000L, steady = true)
        assertTrue(track.playingAt(now = 600_000L, active = false))
    }
}
