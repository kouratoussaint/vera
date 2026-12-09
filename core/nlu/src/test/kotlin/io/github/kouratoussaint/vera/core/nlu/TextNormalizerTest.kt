package io.github.kouratoussaint.vera.core.nlu

import org.junit.Assert.assertEquals
import org.junit.Test

class TextNormalizerTest {
    @Test
    fun `met en minuscules et retire la ponctuation`() {
        assertEquals("vera quelle heure est il", TextNormalizer.normalize("Vera, quelle HEURE est-il ?"))
    }

    @Test
    fun `retire les accents`() {
        assertEquals("prochaine echeance a verifier", TextNormalizer.normalize("Prochaine échéance à vérifier"))
    }

    @Test
    fun `separe les apostrophes droites et typographiques`() {
        assertEquals("l assurance l huile", TextNormalizer.normalize("l'assurance l’huile"))
    }

    @Test
    fun `conserve les nombres`() {
        assertEquals(
            "plein de 25 litres compteur 84 500",
            TextNormalizer.normalize("Plein de 25 litres, compteur 84 500."),
        )
    }

    @Test
    fun `reduit les espaces et gere le texte vide`() {
        assertEquals("mode ville", TextNormalizer.normalize("   mode    ville   "))
        assertEquals("", TextNormalizer.normalize("  ?! "))
    }
}
