package com.fasosoft.vera.mobile

import com.fasosoft.vera.core.sync.PaperData
import com.fasosoft.vera.mobile.data.CopyCipher
import com.fasosoft.vera.mobile.data.CopyStore
import com.fasosoft.vera.mobile.reminders.ReminderRules
import com.fasosoft.vera.mobile.remote.DriveAccount
import com.fasosoft.vera.mobile.remote.DriveHistory
import java.io.File
import java.time.LocalDate
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Dev Vera Mobile, Vera Mobile 0.15 : copie des données chiffrée, « Oublier cette Vera » qui efface
 * aussi Google Drive, rappels avec le papier et sa date.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SecuriteTest {
    private val app = RuntimeEnvironment.getApplication()
    private val key = ByteArray(32) { it.toByte() }

    @After
    fun reset() {
        CopyCipher.useKey(null)
        CopyStore.clear(app)
    }

    @Test
    fun `la copie est chiffree sur le telephone et se relit`() {
        CopyCipher.useKey(key)
        val copy = Essais.copie()
        CopyStore.replace(app, copy, at = 1_000L)
        val bytes = File(app.filesDir, "copie_vera.json").readBytes()
        assertTrue(CopyCipher.sealed(bytes))
        assertFalse(String(bytes, Charsets.ISO_8859_1).contains("Corolla"))
        CopyStore.use(null)
        val vehicle = com.fasosoft.vera.core.sync.SyncRead.vehicle(CopyStore.copy(app))
        assertEquals("Toyota Corolla 2014 · 11 GH 4521", vehicle?.name)
    }

    @Test
    fun `ancienne copie en clair encore lue, copie sans cle traitee comme vide`() {
        val plain = "{\"readAt\":1}".toByteArray()
        assertArrayEquals(plain, CopyCipher.open(app, plain))
        CopyCipher.useKey(key)
        val sealed = CopyCipher.seal(app, plain)
        assertTrue(CopyCipher.sealed(sealed))
        assertArrayEquals(plain, CopyCipher.open(app, sealed))
        CopyCipher.useKey(ByteArray(32))
        assertNull(CopyCipher.open(app, sealed))
        CopyCipher.useKey(null)
        assertArrayEquals(plain, CopyCipher.seal(app, plain))
    }

    @Test
    fun `oublier efface aussi Google Drive`() {
        app.getSharedPreferences("vera_mobile_drive", 0).edit()
            .putString("renouvellement", "x")
            .putString("mot_de_passe", "y")
            .commit()
        DriveHistory.read(app, "vera-sauvegarde-2026-12-13.vera", 1_000L)
        assertTrue(DriveAccount.linked(app))
        Forget.all(app)
        assertFalse(DriveAccount.linked(app))
        assertFalse(app.getSharedPreferences("vera_mobile_drive", 0).contains("mot_de_passe"))
        assertNull(DriveHistory.last(app))
    }

    @Test
    fun `le rappel dit toujours le papier et sa date`() {
        val today = LocalDate.of(2026, 12, 15)
        val paper = PaperData("ins", "Assurance", "2026-12-15", 0, "DUE")
        val reminder = ReminderRules.due(emptyList(), listOf(paper), null, today).single()
        assertEquals("Assurance", reminder.title)
        assertEquals("Expire aujourd’hui, le 15 déc.", reminder.text)
    }
}
