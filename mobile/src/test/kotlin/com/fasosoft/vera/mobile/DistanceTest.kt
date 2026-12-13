package com.fasosoft.vera.mobile

import com.fasosoft.vera.core.support.BackupFormat
import com.fasosoft.vera.mobile.backup.BackupStore
import com.fasosoft.vera.mobile.data.CopyStore
import com.fasosoft.vera.mobile.remote.DriveHistory
import com.fasosoft.vera.mobile.remote.Http
import com.fasosoft.vera.mobile.remote.RemoteCopy
import com.fasosoft.vera.mobile.remote.RemoteRead
import com.fasosoft.vera.mobile.remote.RemoteResult
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Lot M4 : lecture à distance d'une sauvegarde de Vera (Google Drive), sans réseau dans l'essai. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DistanceTest {
    private val app = RuntimeEnvironment.getApplication()
    private val password = "sauvegarde-vera".toCharArray()

    @Before
    fun vide() {
        BackupStore.clear(app)
        DriveHistory.clear(app)
        CopyStore.clear(app)
    }

    /** Une sauvegarde de Vera d'aujourd'hui : fichiers internes seulement (pas encore la copie). */
    private fun backup(): ByteArray = BackupFormat.encrypt(
        mapOf("databases/vera-suivi" to byteArrayOf(1, 2, 3), "shared_prefs/vera.xml" to "<map/>".toByteArray()),
        BackupFormat.newKey(password, iterations = 1_000),
    )

    @Test
    fun `copie pour le telephone dans une sauvegarde`() {
        val newer = Essais.copie(readAt = 2_000L)
        val files = mapOf(RemoteCopy.ENTRY to newer.save().toByteArray())
        val read = RemoteCopy.read(files)!!
        assertEquals(2_000L, read.readAt)
        assertEquals(newer.save(), read.save())
        assertTrue(RemoteCopy.newer(read, Essais.copie(readAt = 1_000L)))
        assertFalse(RemoteCopy.newer(read, Essais.copie(readAt = 3_000L)))
        assertNull(RemoteCopy.read(mapOf("databases/vera-suivi" to byteArrayOf(1))))
    }

    /** Vera 0.75 et plus : la copie pour le téléphone est dans chaque sauvegarde (demande 1). */
    @Test
    fun `sauvegarde de Vera 0_75 - les donnees arrivent par Drive`() {
        val copy = Essais.copie(readAt = 5_000L)
        val bytes = BackupFormat.encrypt(
            mapOf(
                "databases/vera-suivi" to byteArrayOf(1, 2, 3),
                BackupFormat.PHONE_COPY to copy.save().toByteArray(),
            ),
            BackupFormat.newKey(password, iterations = 1_000),
        )
        val name = "vera-sauvegarde-2026-12-13.vera"
        val at = "2026-12-13T17:00:00Z"
        assertEquals(RemoteResult.UPDATED, RemoteRead.open(app, name, at, bytes, password))
        assertTrue(CopyStore.hasData(app))
        assertEquals(5_000L, CopyStore.copy(app).readAt)
        assertNotNull(BackupStore.latest(app))
        // La même sauvegarde relue : déjà à jour
        assertEquals(
            RemoteResult.ALREADY,
            RemoteRead.open(app, "vera-sauvegarde-2026-12-13.vera", "2026-12-13T17:00:00Z", bytes, password),
        )
    }

    @Test
    fun `sauvegarde sans copie - gardee pour Rendre a Vera, donnees inchangees`() {
        val bytes = backup()
        val result = RemoteRead.open(app, "vera-sauvegarde-2026-12-12.vera", "2026-12-12T18:36:00Z", bytes, password)
        assertEquals(RemoteResult.NO_COPY, result)
        val saved = BackupStore.latest(app)
        assertNotNull(saved)
        assertEquals("vera-sauvegarde-2026-12-12.vera", saved!!.name)
        assertEquals(java.time.Instant.parse("2026-12-12T18:36:00Z").toEpochMilli(), saved.createdAt)
        assertEquals("vera-sauvegarde-2026-12-12.vera", DriveHistory.last(app)?.first)
        assertFalse(CopyStore.hasData(app))
    }

    @Test
    fun `mot de passe faux - rien n'est garde`() {
        val result = RemoteRead.open(
            app,
            "vera-sauvegarde-2026-12-12.vera",
            "2026-12-12T18:36:00Z",
            backup(),
            "autre-mot".toCharArray(),
        )
        assertEquals(RemoteResult.WRONG_PASSWORD, result)
        assertNull(BackupStore.latest(app))
    }

    @Test(expected = IOException::class)
    fun `seul Google est joint`() {
        Http.get("https://exemple.com/donnees", "jeton")
    }
}
