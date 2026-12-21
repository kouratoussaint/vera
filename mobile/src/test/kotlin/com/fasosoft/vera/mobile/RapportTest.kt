package com.fasosoft.vera.mobile

import com.fasosoft.vera.core.sync.DoneData
import com.fasosoft.vera.core.sync.PaperData
import com.fasosoft.vera.core.sync.TaskData
import com.fasosoft.vera.core.sync.TripData
import com.fasosoft.vera.feature.obd.DtcCatalog
import com.fasosoft.vera.mobile.report.PhoneReports
import com.fasosoft.vera.mobile.report.ReportLines
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Dev Vera Mobile, Vera Mobile 0.22.3 « Rapport plus net » : les lignes du rapport pour le garagiste. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class RapportTest {
    private val today = LocalDate.of(2026, 12, 21)

    @Test
    fun `entretiens jamais notes regroupes sur une ligne`() {
        val tasks = listOf(
            TaskData("oil", "Vidange"),
            TaskData("air", "Filtre à air"),
            TaskData("tyres", "Pneus"),
        )
        val lines = ReportLines.tasks(tasks)
        assertEquals(1, lines.size)
        assertTrue(lines[0].startsWith("Pas encore notés : "))
        assertTrue(lines[0].contains("vidange") && lines[0].contains("filtre à air") && lines[0].contains("pneus"))
        assertFalse(lines.any { it.contains("fait jamais") })
    }

    @Test
    fun `entretien note avec l'historique et l'echeance`() {
        val oil = TaskData(
            "oil",
            "Vidange",
            10_000,
            lastKm = 144_560,
            lastDate = "2026-09-10",
            remainingKm = 1240,
            urgency = "OK",
            history = listOf(
                DoneData("2026-09-10", 144_560),
                DoneData("2026-03-02", 134_948),
                DoneData("2025-09-03", 125_100),
            ),
        )
        val lines = ReportLines.tasks(listOf(oil, TaskData("tyres", "Pneus")))
        assertEquals("Vidange : dernière fois le 10 sept. 2026, à 144 560 km ; à refaire dans 1 240 km", lines[0])
        assertEquals("Fois d'avant : le 2 mars 2026, à 134 948 km · le 3 sept. 2025, à 125 100 km", lines[1])
        assertEquals("Pas encore notés : pneus.", lines[2])
    }

    @Test
    fun `entretien depasse ou sans date`() {
        val late = TaskData("pads", "Plaquettes de frein", remainingKm = -300, urgency = "DUE")
        assertEquals(
            "Plaquettes de frein : dernière fois non notée ; à refaire, déjà dépassé de 300 km",
            ReportLines.tasks(listOf(late)).single(),
        )
    }

    @Test
    fun `papiers avec l'annee`() {
        val papers = listOf(
            PaperData("ins", "Assurance", "2027-07-24", 215, "OK"),
            PaperData("vt", "Visite technique", "2026-12-01", -20, "DUE"),
            PaperData("reg", "Carte grise"),
        )
        assertEquals(
            listOf(
                "Assurance : expire le 24 juil. 2027, dans 7 mois",
                "Visite technique : expiré depuis le 1er déc. 2026",
                "Carte grise : sans échéance notée",
            ),
            ReportLines.papers(papers, today),
        )
    }

    @Test
    fun `consommation mesuree sur les trajets`() {
        val trips = listOf(
            TripData(1, "2026-12-16", "12:15", 5, 2.5, liters = 0.17),
            TripData(2, "2026-12-17", "08:00", 20, 7.5, liters = 0.6),
            TripData(3, "2026-12-18", "08:00", 10, 4.0),
        )
        val lines = ReportLines.fuel(emptyList(), trips, today)
        assertEquals(listOf("Consommation mesurée sur les trajets : 7,7 L/100 km (2 trajets, 10 km)"), lines)
        assertTrue(ReportLines.fuel(emptyList(), trips.takeLast(1), today).isEmpty())
    }

    @Test
    fun `rapport complet avec dates en toutes lettres`() {
        val report = PhoneReports.build(Essais.copie(Essais.vera(today)), DtcCatalog.loadFrench(), today)
        val text = report.sections.flatMap { it.lines }
        assertEquals("Rapport pour le garagiste — 21 déc. 2026", report.title)
        assertTrue(text.any { it.startsWith("Plein du 17 déc. 2026 : 40,0 L à 148 012 km") })
        assertTrue(text.any { it.startsWith("Assurance : expire le 13 janv. 2027") })
        assertFalse(text.any { it.contains("fait jamais") })
    }
}
