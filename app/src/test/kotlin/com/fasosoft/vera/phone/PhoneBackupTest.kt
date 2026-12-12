package com.fasosoft.vera.phone

import com.fasosoft.vera.core.support.BackupFormat
import com.fasosoft.vera.core.sync.BackupTransfer
import com.fasosoft.vera.core.sync.SyncMessage
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.support.BackupKeys
import java.io.File
import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** v0.72 : la sauvegarde chiffrée de Vera pour le téléphone, et celle qu'il rend (protocole 5). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PhoneBackupTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `sans mot de passe pas de sauvegarde, avec une sauvegarde de Vera, la meme pendant 20 h`() {
        VeraState.init(context)
        BackupKeys.clear(context)
        val none = PhoneBackup.answer(context, SyncMessage.BackupPull()).single() as SyncMessage.BackupInfo
        assertFalse(none.available)
        assertEquals(BackupTransfer.NO_PASSWORD, none.reason)
        BackupKeys.save(context, BackupFormat.newKey("motdepasse".toCharArray(), iterations = 1_000))
        val first = PhoneBackup.answer(context, SyncMessage.BackupPull()).toList()
        val info = first.first() as SyncMessage.BackupInfo
        assertTrue(info.available)
        val bytes = first.drop(1).filterIsInstance<SyncMessage.Chunk>().map { Base64.getDecoder().decode(it.data) }
            .fold(ByteArray(0)) { all, part -> all + part }
        assertTrue(BackupFormat.looksLike(bytes))
        assertEquals(info.sha256, BackupTransfer.sha256(bytes))
        val again = PhoneBackup.answer(
            context,
            SyncMessage.BackupPull(known = info.sha256),
        ).single() as SyncMessage.BackupInfo
        assertTrue(again.upToDate)
        // Rendue par le téléphone : gardée pour la restauration
        val receiver = PhoneBackup.receiver(context)
        assertTrue(receiver.push(SyncMessage.BackupPush(info.name, info.size, info.sha256)).ok)
        val stored = first.drop(1).filterIsInstance<SyncMessage.Chunk>().mapNotNull(receiver::chunk).single()
        assertTrue(stored.ok)
        assertTrue(File(File(context.filesDir, "telephone"), info.name).isFile)
        BackupKeys.clear(context)
    }
}
