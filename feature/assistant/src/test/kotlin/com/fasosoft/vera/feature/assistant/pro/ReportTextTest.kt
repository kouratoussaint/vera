package com.fasosoft.vera.feature.assistant.pro

import org.junit.Assert.assertEquals
import org.junit.Test

/** v0.48 : texte simple mis en rapport pour le PDF. */
class ReportTextTest {
    @Test
    fun `title, sections, tables and bold`() {
        val report = reportFromText(
            """
            # Rapport d'essai
            Vera 0.48.0
            ## Essais sur l'autoradio
            1 OK, 1 problème(s).

            | Version | Essai | Résultat |
            | --- | --- | --- |
            | v0.40 | Écran Essais | **Problème** |
            ### Journal
            12:00 Démarrage
            """.trimIndent(),
            defaultTitle = "Sans titre",
            footer = "Vera · FasoSoft",
        )
        assertEquals("Rapport d'essai", report.title)
        assertEquals(listOf("", "Essais sur l'autoradio", "Journal"), report.sections.map { it.title })
        assertEquals(listOf("Vera 0.48.0"), report.sections[0].lines)
        assertEquals(
            listOf("1 OK, 1 problème(s).", "Version  ·  Essai  ·  Résultat", "v0.40  ·  Écran Essais  ·  Problème"),
            report.sections[1].lines,
        )
        assertEquals("Vera · FasoSoft", report.footer)
    }

    @Test
    fun `plain text keeps the default title`() {
        val report = reportFromText("ligne une\nligne deux", "Relevé", "")
        assertEquals("Relevé", report.title)
        assertEquals(listOf("ligne une", "ligne deux"), report.sections.single().lines)
    }
}
