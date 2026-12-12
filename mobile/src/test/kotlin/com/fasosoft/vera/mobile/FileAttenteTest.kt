package com.fasosoft.vera.mobile

import com.fasosoft.vera.core.sync.ChangeKinds
import com.fasosoft.vera.core.sync.ChangeStates
import com.fasosoft.vera.core.sync.FuelEntryChange
import com.fasosoft.vera.core.sync.MaintenanceDoneChange
import com.fasosoft.vera.core.sync.SyncMessage
import com.fasosoft.vera.mobile.changes.ChangeJson
import com.fasosoft.vera.mobile.changes.ChangeQueue
import com.fasosoft.vera.mobile.changes.Changes
import com.fasosoft.vera.mobile.changes.PendingChange
import com.fasosoft.vera.mobile.data.CopyStore
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** La file des changements sur le téléphone : gardée, renvoyée, réglée par les réponses de Vera. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FileAttenteTest {
    private val app = RuntimeEnvironment.getApplication()
    private val today = LocalDate.now().toString()

    @Before
    fun vide() {
        ChangeQueue.clear(app)
        CopyStore.use(Essais.copie())
    }

    private fun plein(liters: Double = 38.0) = Changes.submit(
        app,
        ChangeKinds.FUEL_ENTRY,
        FuelEntryChange(today, 148_330, liters, 32_300),
        FuelEntryChange.serializer(),
        "un plein",
    )

    @Test
    fun `un plein entre dans la file et y reste apres redemarrage`() {
        assertEquals(null, plein())
        ChangeQueue.reset()
        val open = ChangeQueue.open(app)
        assertEquals(1, open.size)
        assertEquals(ChangeKinds.FUEL_ENTRY, open[0].change.kind)
        assertEquals("un plein", open[0].label)
    }

    @Test
    fun `un plein impossible est refuse tout de suite`() {
        assertEquals(ChangeStates.INVALID, plein(liters = 0.0))
        assertEquals(0, ChangeQueue.all(app).size)
    }

    @Test
    fun `un entretien porte l'empreinte de ce que le telephone a vu`() {
        Changes.submit(
            app,
            ChangeKinds.MAINTENANCE_DONE,
            MaintenanceDoneChange("oil", today, 148_330),
            MaintenanceDoneChange.serializer(),
            "« Vidange » faite",
        )
        assertNotNull(ChangeQueue.open(app).single().change.basis)
    }

    @Test
    fun `reponses de Vera - en attente, appliques, refuses`() {
        plein()
        plein(liters = 40.0)
        plein(liters = 42.0)
        val (a, b, c) = ChangeQueue.open(app).map { it.change.id }
        val applied = ChangeQueue.settle(
            app,
            listOf(
                SyncMessage.Ack(listOf(a), ChangeStates.QUEUED),
                SyncMessage.Ack(listOf(b), ChangeStates.APPLIED, at = 5L),
                SyncMessage.Ack(listOf(c), ChangeStates.REJECTED, ChangeStates.CONFLICT, 6L),
            ),
        )
        assertEquals(1, applied)
        ChangeQueue.reset()
        assertEquals(listOf(a), ChangeQueue.open(app).map { it.change.id })
        assertEquals(listOf(c), ChangeQueue.rejected(app).map { it.change.id })
        ChangeQueue.clearRejected(app)
        assertEquals(1, ChangeQueue.all(app).size)
    }

    @Test
    fun `file en JSON avec le message tel quel`() {
        plein()
        val item = ChangeQueue.all(app).single()
        val items = listOf(item, PendingChange(item.change, "un plein", ChangeStates.REJECTED, "conflict", 5L))
        assertEquals(items, ChangeJson.decode(ChangeJson.encode(items)))
    }
}
