package com.fasosoft.vera.feature.speed

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpeedSettingsTest {
    private val phrases = SpeedPhrases.loadFrench()
    private val defaults = SpeedSettings.defaults(phrases)

    @Test
    fun `reglages d'usine`() {
        assertEquals(
            listOf("Ville" to 50, "Route" to 90, "Autoroute" to 110),
            defaults.profiles.map {
                it.name to
                    it.limitKmh
            },
        )
        assertEquals("route", defaults.activeProfile.id)
        assertEquals(3, defaults.toleranceKmh)
        assertEquals(3, defaults.delaySeconds)
        assertEquals(30, defaults.reminderSeconds)
    }

    @Test
    fun `profil suivant en boucle`() {
        assertEquals("autoroute", defaults.withNextProfile().activeProfile.id)
        assertEquals("ville", defaults.withNextProfile().withNextProfile().activeProfile.id)
    }

    @Test
    fun `valeurs bornees`() {
        assertEquals(200, defaults.withLimit("route", 500).activeProfile.limitKmh)
        assertEquals(20, defaults.withLimit("route", 0).activeProfile.limitKmh)
        assertEquals(10, defaults.withTolerance(99).toleranceKmh)
        assertEquals(-10, defaults.withTolerance(-99).toleranceKmh)
        assertEquals(1, defaults.withDelay(0).delaySeconds)
        assertEquals(120, defaults.withReminder(1_000).reminderSeconds)
    }

    @Test
    fun `profil inconnu ignore`() {
        assertEquals(defaults, defaults.withActiveProfile("piste"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `au moins deux profils`() {
        SpeedSettings(profiles = listOf(SpeedProfile("ville", "Ville", 50)), activeProfileId = "ville")
    }

    @Test
    fun `aller-retour JSON`() {
        val changed = defaults.withLimit("ville", 40).withActiveProfile("ville").withTolerance(5)
        assertEquals(changed, SpeedSettings.fromJsonOrNull(changed.toJson()))
        assertNull(SpeedSettings.fromJsonOrNull("pas du json"))
        assertNull(SpeedSettings.fromJsonOrNull(null))
    }

    @Test
    fun `phrases de l'alerte`() {
        assertEquals("Attention, 97 pour une limite de 90.", phrases.alert(97, 90))
        assertEquals("Mode ville : limite à 50.", phrases.profileChanged(defaults.profiles.first()))
    }
}
