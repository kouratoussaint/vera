package com.fasosoft.vera.feature.launcher

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeepMusicPlayingTest {
    private val start = 100_000L

    @Test
    fun `music paused while leaving the player is resumed on arrival`() {
        val keep = KeepMusicPlaying()
        assertTrue(
            keep.onHomeShown(start, enabled = true, playing = false, pausedAt = start - 800, pausedByVera = false),
        )
    }

    @Test
    fun `music paused shortly after arrival is resumed once`() {
        val keep = KeepMusicPlaying()
        assertFalse(keep.onHomeShown(start, enabled = true, playing = true, pausedAt = null, pausedByVera = false))
        assertTrue(keep.onPaused(start + 1_200, enabled = true, pausedByVera = false))
        // Le lecteur s'arrête de nouveau : on ne se bat pas avec lui
        assertFalse(keep.onPaused(start + 2_000, enabled = true, pausedByVera = false))
    }

    @Test
    fun `a pause chosen by the driver is respected`() {
        val keep = KeepMusicPlaying()
        // Pause dans le lecteur bien avant de revenir à l'accueil
        assertFalse(
            keep.onHomeShown(start, enabled = true, playing = false, pausedAt = start - 10_000, pausedByVera = false),
        )
        // Pause depuis le bloc média de Vera
        assertFalse(keep.onPaused(start + 20_000, enabled = true, pausedByVera = false))
        val other = KeepMusicPlaying()
        other.onHomeShown(start, enabled = true, playing = true, pausedAt = null, pausedByVera = false)
        assertFalse(other.onPaused(start + 1_000, enabled = true, pausedByVera = true))
    }

    @Test
    fun `nothing happens when the option is off or the home screen is gone`() {
        val keep = KeepMusicPlaying()
        assertFalse(
            keep.onHomeShown(start, enabled = false, playing = false, pausedAt = start - 500, pausedByVera = false),
        )
        assertFalse(keep.onPaused(start + 500, enabled = false, pausedByVera = false))
        keep.onHomeShown(start, enabled = true, playing = true, pausedAt = null, pausedByVera = false)
        keep.onHomeHidden()
        assertFalse(keep.onPaused(start + 500, enabled = true, pausedByVera = false))
    }

    @Test
    fun `each arrival on the home screen allows one new resume`() {
        val keep = KeepMusicPlaying()
        assertTrue(
            keep.onHomeShown(start, enabled = true, playing = false, pausedAt = start - 100, pausedByVera = false),
        )
        keep.onHomeHidden()
        val later = start + 60_000
        assertTrue(
            keep.onHomeShown(later, enabled = true, playing = false, pausedAt = later - 100, pausedByVera = false),
        )
    }
}
