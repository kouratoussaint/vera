package com.fasosoft.vera.core.support

import java.time.LocalDate
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class BackupFormatTest {
    /** Peu d'itérations : les tests restent rapides, le format est le même. */
    private val key = BackupFormat.newKey("sesame-2026".toCharArray(), iterations = 1_000)
    private val files = mapOf(
        "databases/vera-suivi.db" to ByteArray(4_000) { (it % 251).toByte() },
        "shared_prefs/vera_garage.xml" to "<map><string name=\"garage\">{}</string></map>".toByteArray(),
    )

    private fun expect(reason: BackupError, block: () -> Unit) {
        try {
            block()
            fail("$reason attendu")
        } catch (error: BackupException) {
            assertEquals(reason, error.reason)
        }
    }

    @Test
    fun `round trip with the right password`() {
        val data = BackupFormat.encrypt(files, key)
        val (restored, restoredKey) = BackupFormat.decrypt(data, "sesame-2026".toCharArray())
        assertEquals(files.keys, restored.keys)
        files.forEach { (name, content) -> assertArrayEquals(content, restored[name]) }
        assertArrayEquals(key.key, restoredKey.key)
        assertArrayEquals(key.salt, restoredKey.salt)
        assertEquals(1_000, restoredKey.iterations)
    }

    @Test
    fun `nothing readable in clear and two backups never look alike`() {
        val first = BackupFormat.encrypt(files, key)
        val second = BackupFormat.encrypt(files, key)
        assertFalse(String(first, Charsets.ISO_8859_1).contains("vera_garage"))
        assertFalse(first.contentEquals(second))
    }

    @Test
    fun `wrong password, tampering and foreign files are refused`() {
        val data = BackupFormat.encrypt(files, key)
        expect(BackupError.WRONG_PASSWORD_OR_DAMAGED) { BackupFormat.decrypt(data, "autre-mot".toCharArray()) }
        val tampered = data.copyOf().also { it[it.size - 20] = (it[it.size - 20] + 1).toByte() }
        expect(BackupError.WRONG_PASSWORD_OR_DAMAGED) { BackupFormat.decrypt(tampered, "sesame-2026".toCharArray()) }
        // L'en-tête est authentifié : changer le nombre d'itérations casse la relecture
        val header = data.copyOf().also { it[11] = (it[11] + 1).toByte() }
        expect(BackupError.WRONG_PASSWORD_OR_DAMAGED) { BackupFormat.decrypt(header, "sesame-2026".toCharArray()) }
        expect(BackupError.NOT_A_BACKUP) { BackupFormat.decrypt("PK\u0003\u0004".toByteArray(), "x".toCharArray()) }
        expect(BackupError.NOT_A_BACKUP) { BackupFormat.decrypt(ByteArray(100), "x".toCharArray()) }
    }

    @Test
    fun `la copie pour le téléphone fait l'aller-retour dans la sauvegarde`() {
        val files = mapOf(
            "databases/vera-suivi-1.db" to byteArrayOf(1, 2),
            BackupFormat.PHONE_COPY to "{\"readAt\":1}".toByteArray(),
        )
        val (read, _) = BackupFormat.decrypt(BackupFormat.encrypt(files, key), "sesame-2026".toCharArray())
        assertEquals("{\"readAt\":1}", read.getValue(BackupFormat.PHONE_COPY).decodeToString())
    }

    @Test
    fun `only simple names in databases and shared_prefs`() {
        assertTrue(BackupFormat.isSafeName("databases/vera-suivi-2.db"))
        assertTrue(BackupFormat.isSafeName("shared_prefs/vera_speed_3.xml"))
        assertFalse(BackupFormat.isSafeName("databases/../../lib/x.so"))
        assertFalse(BackupFormat.isSafeName("files/diagnostic.log"))
        assertFalse(BackupFormat.isSafeName("shared_prefs/.hidden"))
        assertFalse(BackupFormat.isSafeName("shared_prefs/a/b.xml"))
        // v0.75 : la copie pour le téléphone seule, et jamais restaurée dans Vera
        assertTrue(BackupFormat.isSafeName(BackupFormat.PHONE_COPY))
        assertFalse(BackupFormat.isSafeName("vera-mobile/autre.json"))
        assertFalse(BackupFormat.restorable(BackupFormat.PHONE_COPY))
        assertTrue(BackupFormat.restorable("databases/vera-suivi-2.db"))
        try {
            BackupFormat.encrypt(mapOf("../evil" to ByteArray(1)), key)
            fail("nom refusé attendu")
        } catch (_: IllegalArgumentException) {
            // attendu
        }
    }

    @Test
    fun `password rule, file names and rotation`() {
        assertFalse(BackupFormat.isValidPassword("12345".toCharArray()))
        assertTrue(BackupFormat.isValidPassword("123456".toCharArray()))
        assertEquals("vera-sauvegarde-2026-12-09.vera", BackupFiles.name(LocalDate.of(2026, 12, 9)))
        val names = listOf(
            "vera-sauvegarde-2026-12-01.vera",
            "vera-sauvegarde-2026-12-09.vera",
            "photo.jpg",
            "vera-sauvegarde-2026-11-30.vera",
            "vera-sauvegarde-2026-12-05.vera",
        )
        assertEquals(
            listOf("vera-sauvegarde-2026-12-01.vera", "vera-sauvegarde-2026-11-30.vera"),
            BackupFiles.outdated(names, keep = 2),
        )
    }
}
