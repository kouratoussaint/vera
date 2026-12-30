package com.fasosoft.vera.mobile

import com.fasosoft.vera.core.sync.ProfileData
import com.fasosoft.vera.core.sync.SettingKeys
import com.fasosoft.vera.core.sync.SettingsData
import com.fasosoft.vera.core.sync.SpeedData
import com.fasosoft.vera.mobile.data.VeraValues
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Dev Vera Mobile, Vera Mobile 0.22.4 : réglage « Ceinture au démarrage » (demande de Dev Vera Auto du
 * 30 déc. 2026, Vera 1.1.2).
 */
class CeintureTest {
    private val speed = SpeedData(true, "ville", listOf(ProfileData("ville", "Ville", 50)), 3, 3, 30)
    private val older = mapOf("appels" to true, "clim" to true, "bilan" to true, "controles" to true, "pause" to true)

    private fun keys(values: VeraValues) = values.announcements().map { it.first }

    @Test
    fun `ligne cachee sans la cle`() {
        val values = VeraValues(SettingsData("AURORE", speed, older), emptyMap())
        assertFalse("ceinture" in keys(values))
        assertEquals(listOf("appels", "clim", "bilan", "controles", "pause"), keys(values))
        assertTrue(values.announceChanges(mapOf("ceinture" to false)).isEmpty())
    }

    @Test
    fun `ligne affichee en premier avec la valeur recue`() {
        val values = VeraValues(SettingsData("AURORE", speed, mapOf("ceinture" to false) + older), emptyMap())
        assertEquals("ceinture" to "Ceinture au démarrage", values.announcements().first())
        assertFalse(values.announce("ceinture").value)
        assertFalse(values.announce("ceinture").pending)
    }

    @Test
    fun `changement envoye avec la bonne cle`() {
        val values = VeraValues(SettingsData("AURORE", speed, mapOf("ceinture" to true) + older), emptyMap())
        val sent = values.announceChanges(mapOf("ceinture" to false, "appels" to true))
        assertEquals(1, sent.size)
        val (key, value, name) = sent.single()
        assertEquals("announce.ceinture", key)
        assertEquals(JsonPrimitive(false), value)
        assertEquals("Ceinture au démarrage", name)
        assertTrue(SettingKeys.allowed(key) && SettingKeys.valid(key, value))
    }

    @Test
    fun `changement en attente par-dessus la copie`() {
        val pending = mapOf(SettingKeys.ANNOUNCE + "ceinture" to JsonPrimitive(false))
        val values = VeraValues(SettingsData("AURORE", speed, mapOf("ceinture" to true) + older), pending)
        assertFalse(values.announce("ceinture").value)
        assertTrue(values.announce("ceinture").pending)
    }
}
