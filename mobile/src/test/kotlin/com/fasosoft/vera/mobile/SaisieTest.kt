package com.fasosoft.vera.mobile

import com.fasosoft.vera.core.sync.ChangeBook
import com.fasosoft.vera.core.sync.ChangeKinds
import com.fasosoft.vera.core.sync.ChangeStates
import com.fasosoft.vera.core.sync.ChangeSync
import com.fasosoft.vera.core.sync.FuelEntryChange
import com.fasosoft.vera.core.sync.ProfileData
import com.fasosoft.vera.core.sync.SettingKeys
import com.fasosoft.vera.core.sync.SettingsData
import com.fasosoft.vera.core.sync.SpeedData
import com.fasosoft.vera.core.sync.SyncMessage
import com.fasosoft.vera.mobile.changes.ChangeWords
import com.fasosoft.vera.mobile.changes.PendingChange
import com.fasosoft.vera.mobile.data.VeraValues
import com.fasosoft.vera.mobile.data.WeekChecks
import com.fasosoft.vera.mobile.ui.Field
import java.time.LocalDate
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Lot M2 : file des changements, mots du bandeau, réglages en attente, contrôles de la semaine. */
class SaisieTest {
    private val today = LocalDate.of(2026, 12, 12)

    private fun fill(liters: Double = 38.0) = ChangeSync.change(
        ChangeKinds.FUEL_ENTRY,
        FuelEntryChange(today.toString(), 148_330, liters, 32_300),
        FuelEntryChange.serializer(),
        createdAt = 1_000L,
    )

    @Test
    fun `bandeau en attente comme la maquette`() {
        val open =
            listOf(PendingChange(fill(), "un plein"), PendingChange(fill(), "le seuil Route", ChangeStates.QUEUED))
        assertEquals("2 changements en attente", ChangeWords.count(open))
        assertEquals("un plein et le seuil Route. Vera les appliquera à l’arrêt.", ChangeWords.detail(open))
        assertNull(ChangeWords.count(emptyList()))
        assertEquals("1 changement en attente", ChangeWords.count(open.take(1)))
        assertEquals("un plein. Il partira à la prochaine liaison.", ChangeWords.detail(open.take(1)))
    }

    @Test
    fun `le meme changement garde son identifiant jusqu'a un etat definitif`() {
        val change = fill()
        val pending = PendingChange(change, "un plein")
        val book = ChangeBook()
        // Vera reçoit en roulant : en attente ; renvoyé, toujours le même ; appliqué à l'arrêt
        val first = book.receive(change, now = 2_000L, today = today)
        val queued = pending.with(first)
        assertEquals(ChangeStates.QUEUED, queued.state)
        assertTrue(queued.open)
        book.settle(change.id, reason = null, at = 3_000L)
        val again = book.receive(queued.change, now = 4_000L, today = today)
        val applied = queued.with(again)
        assertEquals(ChangeStates.APPLIED, applied.state)
        assertFalse(applied.open)
        assertEquals(1, book.recent(10).size)
    }

    @Test
    fun `refus de Vera en mots`() {
        val bad = fill(liters = 0.0)
        val ack = ChangeBook().receive(bad, now = 1L, today = today)
        val rejected = PendingChange(bad, "un plein").with(ack)
        assertTrue(rejected.rejected)
        assertEquals("valeurs refusées par Vera", ChangeWords.reason(rejected.reason))
        assertEquals("déjà noté, ou changé sur Vera entre-temps", ChangeWords.reason(ChangeStates.CONFLICT))
    }

    @Test
    fun `reglages en attente par-dessus la copie`() {
        val speed =
            SpeedData(
                true,
                "ville",
                listOf(ProfileData("ville", "Ville", 50), ProfileData("route", "Route", 90)),
                3,
                3,
                30,
            )
        val settings = SettingsData("AURORE", speed, mapOf("appels" to true, "clim" to false))
        val values = VeraValues(settings, mapOf(SettingKeys.SPEED_LIMIT + "route" to JsonPrimitive(95)))
        assertEquals(50, values.limit(speed.profiles[0]).value)
        assertFalse(values.limit(speed.profiles[0]).pending)
        assertEquals(95, values.limit(speed.profiles[1]).value)
        assertTrue(values.limit(speed.profiles[1]).pending)
        assertFalse(values.announce("clim").value)
        assertEquals("Aurore", VeraValues.themeName(values.theme().value))
    }

    @Test
    fun `controles coches semaine par semaine`() {
        val week = WeekChecks.week(today)
        val saved = setOf(WeekChecks.NAMES[0], "ancien point")
        assertEquals(setOf(WeekChecks.NAMES[0]), WeekChecks.ticked(week, saved, today))
        assertEquals(emptySet<String>(), WeekChecks.ticked(week, saved, today.plusDays(7)))
    }

    @Test
    fun `nombres saisis a la francaise`() {
        assertEquals(32_300.0, Field.parse("32 300")!!, 0.0)
        assertEquals(38.5, Field.parse("38,5")!!, 0.0)
        assertEquals(148_330.0, Field.parse("148\u202F330")!!, 0.0)
        assertNull(Field.parse(""))
        assertNull(Field.parse("abc"))
    }

    @Test
    fun `l'accuse de reception d'un autre changement ne change rien`() {
        val pending = PendingChange(fill(), "un plein")
        val other = SyncMessage.Ack(listOf("autre"), ChangeStates.APPLIED)
        assertEquals(pending, pending.with(other))
    }
}
