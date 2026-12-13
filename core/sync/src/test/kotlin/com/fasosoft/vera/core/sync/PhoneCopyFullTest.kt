package com.fasosoft.vera.core.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/** v0.75 (demande 1, lot M4) : la copie pour le téléphone rangée dans les sauvegardes. */
class PhoneCopyFullTest {
    private val data = VeraData(
        vehicle = VehicleData(1, "Corolla", "Toussaint", 148_320, "2026-12-12", listOf("Corolla"), listOf("Toussaint")),
        tasks = listOf(
            TaskData("vidange", "Vidange", intervalKm = 5000, lastKm = 145_000, urgency = "OK", wear = 0.66),
        ),
        papers = listOf(PaperData("assurance", "Assurance", "2026-12-31", 19, "SOON")),
        fills = listOf(FillData(1, "2026-12-08", 147_600, 45.4, 38_600)),
        trips = listOf(
            TripData(
                id = 7,
                date = "2026-12-12",
                start = "07:15",
                minutes = 20,
                km = 11.6,
                points = VeraData.points(listOf(12.3714 to -1.5197, 12.3715 to -1.5196)),
            ),
        ),
    )

    @Test
    fun `le téléphone relit la copie, identique à ce que Vera envoie sans positions`() {
        val copy = PhoneCopy.load(PhoneCopy.full(data, readAt = 1_765_500_000_000))
        assertEquals(1_765_500_000_000, copy.readAt)
        data.sections(places = false).forEach { (name, items) ->
            assertEquals(name, SyncHash.digest(items), copy.digest(name))
        }
        assertEquals("Vidange", SyncRead.tasks(copy).single().name)
    }

    @Test
    fun `jamais de positions dans la copie des sauvegardes`() {
        val text = PhoneCopy.full(data, readAt = 1)
        assertNull(SyncRead.trips(PhoneCopy.load(text)).single().points)
        assertFalse("1237140" in text)
    }
}
