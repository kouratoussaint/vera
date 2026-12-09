package com.fasosoft.vera.feature.assistant.pro

import com.fasosoft.vera.feature.followup.Deadline
import com.fasosoft.vera.feature.followup.FollowUp
import com.fasosoft.vera.feature.followup.MaintenanceTask
import com.fasosoft.vera.feature.followup.Odometer
import com.fasosoft.vera.feature.obd.ObdSnapshot
import com.fasosoft.vera.feature.obd.VehicleSheet
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GarageReportTest {
    private val builder = GarageReportBuilder.french()
    private val today = LocalDate.of(2026, 12, 9)
    private val oil = MaintenanceTask(
        "vidange",
        "Vidange",
        "la vidange",
        intervalKm = 5_000,
        intervalMonths = 6,
        lastKm = 143_500,
        lastDate = LocalDate.of(2026, 10, 1),
    )
    private val pads = MaintenanceTask("plaquettes", "Plaquettes de frein", "les plaquettes", intervalKm = 30_000)
    private val belt = MaintenanceTask("courroie", "Courroie", "la courroie", intervalKm = 60_000, lastKm = 90_000)
    private val input = ReportInput(
        vehicleName = "Corolla",
        sheet = VehicleSheet(vin = "JTDBR32E720123456", make = "Toyota", modelYear = 2002, fuel = "Essence"),
        followUp = FollowUp(
            Odometer(148_320, today),
            listOf(oil, pads, belt),
            listOf(
                Deadline("assurance", "Assurance", "l'assurance", LocalDate.of(2026, 12, 31)),
                Deadline("visite-technique", "Visite technique", "la visite technique"),
            ),
        ),
        log = listOf(ReportLog(LocalDate.of(2026, 10, 1), "Vidange", 144_000), ReportLog(today, "Pneus", null)),
        obd = ObdSnapshot(connected = true, codes = listOf("P0301"), milOn = true),
        pendingCodes = listOf("P0420"),
        today = today,
    )

    @Test
    fun `the report gathers vehicle, health, codes, maintenance, deadlines and log`() {
        val report = builder.build(input)
        assertEquals("Rapport pour le garagiste — Corolla", report.title)
        assertEquals(
            listOf("Véhicule", "Santé", "Codes défaut", "Entretiens", "Échéances", "Carnet"),
            report.sections.map { it.title },
        )
        val sections = report.sections.associate { it.title to it.lines }
        assertEquals(
            listOf(
                "Nom : Corolla",
                "Constructeur et année : Toyota 2002",
                "VIN : JTDBR32E720123456",
                "Carburant : Essence",
                "Kilométrage : 148 320 km",
            ),
            sections["Véhicule"],
        )
        assertEquals("Voyant moteur allumé.", sections.getValue("Codes défaut")[0])
        assertTrue(sections.getValue("Codes défaut")[1].startsWith("P0301 — "))
        assertTrue(sections.getValue("Codes défaut")[2].startsWith("En attente : P0420 — "))
        assertEquals(
            listOf(
                "Vidange : fait le 01/10/2026 à 143 500 km ; prochain à 148 500 km ou le 01/04/2027 ; bientôt",
                "Plaquettes de frein : jamais renseigné",
                "Courroie : fait à 90 000 km ; prochain à 150 000 km",
            ),
            sections["Entretiens"],
        )
        assertEquals(
            listOf("Assurance : jusqu'au 31/12/2026", "Visite technique : non renseignée"),
            sections["Échéances"],
        )
        assertEquals(listOf("01/10/2026 · Vidange · 144 000 km", "09/12/2026 · Pneus"), sections["Carnet"])
        assertTrue(
            report.toText().endsWith(
                "Établi par Vera le 09/12/2026. Carnet saisi par le conducteur, moteur lu par le boîtier OBD.",
            ),
        )
    }

    @Test
    fun `without the obd box the codes are not read`() {
        val report = builder.build(input.copy(obd = ObdSnapshot(), pendingCodes = null, sheet = null))
        val sections = report.sections.associate { it.title to it.lines }
        assertEquals(listOf("Boîtier OBD non branché : codes non lus."), sections["Codes défaut"])
        assertEquals("Constructeur et année : inconnu", sections.getValue("Véhicule")[1])
        assertEquals(
            listOf("Aucun code défaut enregistré."),
            builder.build(input.copy(obd = ObdSnapshot(true, codes = emptyList()), pendingCodes = emptyList()))
                .sections.first { it.title == "Codes défaut" }.lines,
        )
    }

    @Test
    fun `the qr text is short`() {
        val long = input.copy(log = List(200) { ReportLog(today, "Entretien très long numéro $it", 100_000 + it) })
        val text = builder.qrText(builder.build(long))
        assertTrue(text.length <= GarageReportBuilder.QR_MAX_CHARS && text.endsWith("…"))
        assertTrue(text.startsWith("Rapport pour le garagiste — Corolla\n[Véhicule]\nNom : Corolla"))
        assertTrue(builder.qrText(builder.build(input)).length < GarageReportBuilder.QR_MAX_CHARS)
        assertEquals("12 km", GarageReportBuilder.km(12))
        assertEquals("1 000 000 km", GarageReportBuilder.km(1_000_000))
    }
}
