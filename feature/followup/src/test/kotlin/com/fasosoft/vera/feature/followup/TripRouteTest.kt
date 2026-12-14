package com.fasosoft.vera.feature.followup

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TripRouteTest {
    private fun line(count: Int) = (0 until count).map { TrackPoint(12.37 + it * 0.001, -1.52 - it * 0.001) }

    @Test
    fun `sans position pas de lien, un seul point montre le lieu`() {
        assertNull(TripRoute.mapsUrl(emptyList()))
        assertEquals(
            "https://www.google.com/maps/search/?api=1&query=12.37000%2C-1.52000",
            TripRoute.mapsUrl(line(1)),
        )
    }

    @Test
    fun `départ et arrivée donnent un itinéraire en voiture`() {
        assertEquals(
            "https://www.google.com/maps/dir/?api=1&origin=12.37000%2C-1.52000" +
                "&destination=12.37100%2C-1.52100&travelmode=driving",
            TripRoute.mapsUrl(line(2)),
        )
    }

    @Test
    fun `un long tracé passe par huit étapes réparties dans l'ordre`() {
        val points = line(500)
        val steps = TripRoute.waypoints(points)
        assertEquals(TripRoute.MAX_WAYPOINTS, steps.size)
        assertFalse(points.first() in steps || points.last() in steps)
        val order = steps.map(points::indexOf)
        assertEquals(order.sorted(), order)
        val url = checkNotNull(TripRoute.mapsUrl(points))
        assertTrue("&waypoints=" in url && url.length < 2_048)
        assertEquals(7, Regex("%7C").findAll(url).count())
    }

    @Test
    fun `les jours de la semaine en cours sont dépliés, les autres repliés`() {
        val monday = LocalDate.of(2026, 12, 14)
        val folds = TripFolds(monday)
        assertTrue(folds.isOpen(monday))
        assertFalse(folds.isOpen(monday.minusDays(1)))
        folds.toggle(monday.minusDays(1))
        assertTrue(folds.isOpen(monday.minusDays(1)))
        val days = listOf(monday, monday.minusDays(1), monday.minusDays(3))
        assertFalse(folds.allOpen(days))
        folds.setAll(days, open = true)
        assertTrue(folds.allOpen(days))
        folds.setAll(days, open = false)
        assertFalse(folds.isOpen(monday))
    }
}
