package com.fasosoft.vera.feature.greeting

import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class GreetingBuilderTest {
    private val builder = GreetingBuilder(GreetingPhrases.loadFrench())

    private fun at(hour: Int, minute: Int) = LocalDateTime.of(2026, 12, 9, hour, minute)

    @Test
    fun `salutation complete du soir`() {
        assertEquals(
            "Bonsoir Awa. Nous sommes mercredi 9 décembre, il est 19 heures 30. Bonne route ce soir, reste prudent.",
            builder.spoken("Awa", at(19, 30)),
        )
    }

    @Test
    fun `salutation du matin sans prenom`() {
        assertEquals(
            "Bonjour. Nous sommes mercredi 9 décembre, il est 7 heures 5. Je te souhaite une bonne route ce matin.",
            builder.spoken("  ", at(7, 5)),
        )
    }

    @Test
    fun `titre court pour l'ecran`() {
        assertEquals("Bon après-midi Awa", builder.title(" Awa ", at(14, 0)))
        assertEquals("Bonsoir", builder.title("", at(23, 10)))
    }

    @Test
    fun `heures particulieres`() {
        assertEquals("minuit", builder.timeWords(at(0, 0)))
        assertEquals("minuit 15", builder.timeWords(at(0, 15)))
        assertEquals("une heure 5", builder.timeWords(at(1, 5)))
        assertEquals("midi", builder.timeWords(at(12, 0)))
        assertEquals("13 heures", builder.timeWords(at(13, 0)))
    }

    @Test
    fun `premier jour du mois`() {
        assertEquals("lundi 1er juin", builder.dateWords(LocalDate.of(2026, 6, 1)))
        assertEquals("mardi 2 juin", builder.dateWords(LocalDate.of(2026, 6, 2)))
    }

    @Test
    fun `conseil de nuit`() {
        val text = builder.spoken("Awa", at(2, 40))
        assertEquals(
            "Bonsoir Awa. Nous sommes mercredi 9 décembre, il est 2 heures 40. " +
                "Il est tard. Roule doucement et reste bien vigilant.",
            text,
        )
    }

    /** v1.1.0 : rappel de la ceinture juste après la salutation, sur option. */
    @Test
    fun `rappel de la ceinture apres la salutation`() {
        val text = builder.spoken("Awa", at(2, 40), seatbelt = true)
        assertEquals(
            "Bonsoir Awa. Nous sommes mercredi 9 décembre, il est 2 heures 40. " +
                "Il est tard. Roule doucement et reste bien vigilant. " +
                "Avant de partir, attache ta ceinture, et vérifie que tout le monde a bouclé la sienne.",
            text,
        )
        assertEquals(builder.spoken("Awa", at(2, 40)), builder.spoken("Awa", at(2, 40), seatbelt = false))
    }
}
