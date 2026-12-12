package com.fasosoft.vera.mobile

import com.fasosoft.vera.core.sync.SyncRead
import com.fasosoft.vera.mobile.data.CopyStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** La copie de Vera gardée sur le téléphone : relue hors ligne, et effacée avec l'association. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CopieTest {
    private val app = RuntimeEnvironment.getApplication()

    @Test
    fun `copie gardee puis relue sans liaison`() {
        val copy = Essais.copie(readAt = 1_000L)
        CopyStore.replace(app, copy, at = 2_000L)
        CopyStore.use(null)
        val again = CopyStore.copy(app)
        assertEquals(1_000L, again.readAt)
        assertEquals(2_000L, CopyStore.syncedAt(app))
        assertEquals(148_320, SyncRead.vehicle(again)?.odometerKm)
        assertEquals(4, SyncRead.trips(again).size)
        assertTrue(CopyStore.hasData(app))
        // La copie de travail part du fichier : elle demande seulement ce qui a changé
        assertEquals(copy.pull().known, CopyStore.working(app).pull().known)
    }

    @Test
    fun `oublier Vera efface la copie`() {
        CopyStore.replace(app, Essais.copie(), at = 2_000L)
        CopyStore.clear(app)
        assertFalse(CopyStore.hasData(app))
        assertNull(CopyStore.syncedAt(app))
    }
}
