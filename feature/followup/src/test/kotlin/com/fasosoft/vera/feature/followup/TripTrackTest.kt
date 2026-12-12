package com.fasosoft.vera.feature.followup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TripTrackTest {
    // Ouagadougou, vers l'est : un millième de degré ≈ 109 m
    private fun p(step: Int) = TrackPoint(12.3714, -1.5197 + step * 0.0001)

    @Test
    fun `ends keeps departure and arrival`() {
        val recorder = TrackRecorder()
        (0..30).forEach { recorder.onMoving(p(it), TripPlaces.ENDS) }
        assertEquals(listOf(p(0), p(30)), recorder.take(TripPlaces.ENDS))
        assertEquals(emptyList<TrackPoint>(), recorder.take(TripPlaces.ENDS))
    }

    @Test
    fun `track keeps a point every fifty meters and the last one`() {
        val recorder = TrackRecorder()
        // ≈ 10,9 m par pas : un point gardé tous les 5 pas
        (0..23).forEach { recorder.onMoving(p(it), TripPlaces.TRACK) }
        val kept = recorder.take(TripPlaces.TRACK)
        assertEquals(listOf(p(0), p(5), p(10), p(15), p(20), p(23)), kept)
    }

    @Test
    fun `off keeps nothing`() {
        val recorder = TrackRecorder()
        (0..5).forEach { recorder.onMoving(p(it), TripPlaces.OFF) }
        assertTrue(recorder.take(TripPlaces.OFF).isEmpty())
    }

    @Test
    fun `distance and shape`() {
        assertEquals(109.0, TrackRecorder.meters(p(0), p(10)), 1.0)
        val shape = TrackShape.project(listOf(p(0), p(10)), 200f, 100f, 10f)
        assertEquals(10f, shape[0].first, 0.5f)
        assertEquals(190f, shape[1].first, 0.5f)
        assertEquals(50f, shape[0].second, 0.5f)
    }
}
