package com.fasosoft.vera.phone

import com.fasosoft.vera.core.sync.PhoneCopy
import com.fasosoft.vera.core.sync.SyncDiff
import com.fasosoft.vera.core.sync.SyncMessage
import com.fasosoft.vera.core.sync.SyncRead
import com.fasosoft.vera.core.sync.SyncSections
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.service.VeraState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** v0.70 : les données de Vera telles qu'elles partent vers le téléphone (protocole 3). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PhoneDataTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `toutes les sections partent, et la copie du telephone est identique`() {
        VeraState.init(context)
        assertFalse("Positions vers le téléphone : non par défaut", VeraPreferences(context).phonePlaces)
        val sections = PhoneData.read(context, places = false).sections(false)
        assertEquals(SyncSections.ALL, sections.keys.toList())
        val copy = PhoneCopy()
        val messages = SyncDiff.answer(sections, copy.pull(), 1L)
        val different = messages.map(copy::apply).last()
        assertTrue(different.orEmpty().isEmpty())
        assertNotNull(SyncRead.vehicle(copy))
        assertNotNull(SyncRead.settings(copy)?.speed?.activeProfileId)
        assertTrue(messages.last() is SyncMessage.Synced)
    }
}
