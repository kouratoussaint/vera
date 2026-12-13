package com.fasosoft.vera.mobile

import android.Manifest
import android.app.NotificationManager
import com.fasosoft.vera.core.sync.BackupDownload
import com.fasosoft.vera.core.sync.BackupPartial
import com.fasosoft.vera.core.sync.PaperData
import com.fasosoft.vera.core.sync.SyncMessage
import com.fasosoft.vera.mobile.backup.BackupStore
import com.fasosoft.vera.mobile.data.CopyStore
import com.fasosoft.vera.mobile.reminders.Reminders
import java.time.LocalDate
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Lot M3 sur Android : copie de la sauvegarde gardée et reprise, rappels montrés une fois. Le PDF
 * (`PdfDocument`) n'existe pas sous Robolectric : son contenu est vérifié dans `RappelsTest`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PratiqueTest {
    private val app = RuntimeEnvironment.getApplication()
    private val hour = 3_600_000L

    @Before
    fun vide() {
        BackupStore.clear(app)
        AppPrefs(app).reminded = emptySet()
    }

    private fun info(sha: String = "abc", name: String = "vera-sauvegarde-2026-12-12.vera") =
        SyncMessage.BackupInfo(true, name = name, size = 4, sha256 = sha, createdAt = 1_000L, chunks = 1)

    @Test
    fun `sauvegarde demandee une fois par jour, gardee, puis a jour`() {
        assertNotNull(BackupStore.request(app, now = 0L, asked = false))
        BackupStore.store(app, BackupDownload.Complete(info(), byteArrayOf(1, 2, 3, 4)), now = 0L)
        val saved = BackupStore.latest(app)!!
        assertEquals("vera-sauvegarde-2026-12-12.vera", saved.name)
        assertArrayEquals(byteArrayOf(1, 2, 3, 4), saved.file.readBytes())
        assertNull(BackupStore.request(app, now = 2 * hour, asked = false))
        assertEquals("abc", BackupStore.request(app, now = 2 * hour, asked = true)?.known)
        assertNotNull(BackupStore.request(app, now = 21 * hour, asked = false))
    }

    @Test
    fun `envoi coupe - reprise a la liaison suivante`() {
        BackupStore.store(app, BackupDownload.Partial(BackupPartial("def", byteArrayOf(9, 9), 1)), now = 0L)
        val request = BackupStore.request(app, now = 1L, asked = false)!!
        assertEquals("def", request.partial?.sha256)
        assertEquals(1, request.partial?.chunks)
        BackupStore.store(app, BackupDownload.Complete(info("def"), byteArrayOf(9, 9, 8, 8)), now = 2L)
        assertNull(BackupStore.request(app, now = 3L, asked = false))
    }

    @Test
    fun `sans mot de passe sur Vera - le motif est garde`() {
        BackupStore.store(app, BackupDownload.Unavailable("mot-de-passe"), now = 0L)
        assertEquals("mot-de-passe", BackupStore.reason(app))
        assertNull(BackupStore.latest(app))
    }

    @Test
    fun `rappels montres une seule fois`() {
        val due = LocalDate.now().plusDays(7).toString()
        val data = Essais.vera().copy(papers = listOf(PaperData("ins", "Assurance", due, 7, "OK")))
        CopyStore.use(Essais.copie(data))
        AppPrefs(app).reminders = true
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        Reminders.run(app)
        val shadow = shadowOf(app.getSystemService(NotificationManager::class.java))
        val shown = shadow.allNotifications.size
        assertTrue(shown >= 1)
        Reminders.run(app)
        assertEquals(shown, shadow.allNotifications.size)
    }
}
