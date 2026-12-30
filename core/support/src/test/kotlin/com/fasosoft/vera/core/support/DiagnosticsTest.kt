package com.fasosoft.vera.core.support

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticsTest {
    private val t0 = Instant.parse("2026-12-09T17:40:12Z")

    @Test
    fun `format and parse round trip, with a stack trace`() {
        val entries = listOf(
            DiagnosticEntry(t0, Level.INFO, Area.APP, "Démarrage de Vera 1.0.0"),
            DiagnosticEntry(
                t0.plusSeconds(5),
                Level.ERROR,
                Area.APP,
                "Plantage : java.lang.IllegalStateException\nat com.fasosoft.vera.Main.run(Main.kt:12)",
            ),
            DiagnosticEntry(t0.plusSeconds(9), Level.WARN, Area.OBD, "Le boîtier ne répond pas"),
        )
        val text = entries.joinToString("\n") { DiagnosticFormat.format(it) }
        assertTrue(text.contains("\n    at com.fasosoft.vera.Main.run"))
        assertEquals(entries, DiagnosticFormat.parse(text))
    }

    @Test
    fun `unreadable lines are skipped or attached`() {
        val text = "n'importe quoi\n2026-12-09T17:40:12Z INFO GPS Signal retrouvé\nsuite du message\n2026-13-99 BAD X y"
        val parsed = DiagnosticFormat.parse(text)
        assertEquals(1, parsed.size)
        assertEquals("Signal retrouvé\nsuite du message\n2026-13-99 BAD X y", parsed[0].message)
    }

    @Test
    fun `personal data is masked`() {
        val raw = "Position 12.371428, -1.519700 ; boîtier 00:1D:A5:68:98:8B ; VIN VF1RFB00567123456 ; Awa ; 12.6 V"
        val clean = Redactor.clean(raw, listOf("Awa", "x"))
        assertFalse(clean.contains("12.371428"))
        assertFalse(clean.contains("00:1D:A5"))
        assertTrue(clean.contains("XX:XX:XX:XX:98:8B"))
        assertTrue(clean.contains("[VIN masqué]"))
        assertTrue(clean.contains("[masqué]"))
        assertTrue(clean.contains("12.6 V"))
    }

    @Test
    fun `report with device info, summary and recent lines`() {
        val entries = (1..400).map {
            DiagnosticEntry(
                t0.plusSeconds(it.toLong()),
                if (it % 100 ==
                    0
                ) {
                    Level.ERROR
                } else {
                    Level.INFO
                },
                Area.MICRO,
                "ligne $it",
            )
        }
        val report = DiagnosticReport.build(listOf("Version" to "1.0.0", "Android" to "8.1 | API 27"), entries)
        assertTrue(report.contains("| Version | 1.0.0 |"))
        assertTrue(report.contains("| Android | 8.1 / API 27 |"))
        assertTrue(report.contains("Résumé : 4 erreur(s), 0 avertissement(s), 400 ligne(s) au total."))
        assertTrue(report.contains("### 300 dernières lignes"))
        assertFalse(report.contains("MICRO ligne 100\n"))
        assertTrue(report.contains("MICRO ligne 400"))
        assertEquals(1_000, LogLimits.trimmed((1..1_500).map { entries[0] }).size)
    }

    /** v0.82.1 : les plantages anciens restent dans le journal et dans le rapport. */
    @Test
    fun `old crashes survive trimming and are listed in the report`() {
        val stack = "java.lang.IllegalStateException\n\tat a.b(C.kt:1)"
        val crash = DiagnosticEntry(t0, Level.ERROR, Area.APP, "Plantage (main) : $stack")
        val error = DiagnosticEntry(t0, Level.ERROR, Area.VOIX, "Aucun moteur de synthèse vocale")
        val noise = (1..1_500).map { DiagnosticEntry(t0.plusSeconds(it.toLong()), Level.WARN, Area.OBD, "bruit $it") }
        val trimmed = LogLimits.trimmed(listOf(crash, error) + noise)
        assertEquals(1_001, trimmed.size)
        assertEquals(crash, trimmed.first())
        assertEquals(trimmed, LogLimits.trimmed(trimmed))
        val many = (1..8).map { crash.copy(time = t0.plusMillis(it.toLong())) }
        assertEquals(LogLimits.KEEP + LogLimits.CRASHES_KEPT, LogLimits.trimmed(many + noise).size)

        val report = DiagnosticReport.build(emptyList(), trimmed)
        assertTrue(report.contains("### Derniers plantages"))
        assertTrue(report.contains("a.b(C.kt:1)"))
        assertTrue(report.indexOf("Derniers plantages") < report.indexOf("dernières lignes"))
        assertFalse(DiagnosticReport.build(emptyList(), noise).contains("Derniers plantages"))
    }

    /** v1.1.1 : phrases non comprises dans le rapport, sur option, numéros masqués. */
    @Test
    fun `missed phrases are listed in the report when kept`() {
        val kept = DiagnosticReport.build(
            emptyList(),
            emptyList(),
            missed = MissedPhrases(kept = true, phrases = listOf("mon diminue mois", "appelle le 70 12 34 56")),
        )
        assertTrue(kept.contains("### Phrases non comprises"))
        assertTrue(kept.contains("2 dernière(s), la plus récente en premier"))
        assertTrue(kept.contains("- « mon diminue mois »"))
        assertTrue(kept.contains("- « appelle le [numéro masqué] »"))
        assertFalse(kept.contains("70 12"))
        assertTrue(kept.indexOf("Phrases non comprises") < kept.indexOf("dernières lignes"))

        val off = DiagnosticReport.build(emptyList(), emptyList(), missed = MissedPhrases(kept = false))
        assertTrue(off.contains("désactivée (Réglages › Diagnostic)"))
        val none = DiagnosticReport.build(emptyList(), emptyList(), missed = MissedPhrases(kept = true))
        assertTrue(none.contains("Aucune phrase non comprise gardée"))
        assertFalse(DiagnosticReport.build(emptyList(), emptyList()).contains("Phrases non comprises"))
    }
}
