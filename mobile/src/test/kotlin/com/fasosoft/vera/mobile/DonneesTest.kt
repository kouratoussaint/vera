package com.fasosoft.vera.mobile

import com.fasosoft.vera.core.sync.EngineData
import com.fasosoft.vera.core.sync.FillData
import com.fasosoft.vera.core.sync.PaperData
import com.fasosoft.vera.core.sync.TaskData
import com.fasosoft.vera.core.sync.TripData
import com.fasosoft.vera.mobile.data.Carnet
import com.fasosoft.vera.mobile.data.FollowView
import com.fasosoft.vera.mobile.data.FuelStats
import com.fasosoft.vera.mobile.data.Health
import com.fasosoft.vera.mobile.data.Tone
import com.fasosoft.vera.mobile.data.TripBook
import com.fasosoft.vera.mobile.data.Words
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Lot M1 : les données copiées de Vera mises en mots et en chiffres pour les écrans. */
class DonneesTest {
    private val today = LocalDate.of(2026, 12, 12)

    @Test
    fun `mots a la francaise`() {
        assertEquals("7,1", Words.decimal(7.08))
        assertEquals("8 déc.", Words.dayMonth(LocalDate.of(2026, 12, 8)))
        assertEquals("1er janv.", Words.dayMonth(LocalDate.of(2027, 1, 1)))
        assertEquals("dans 1\u202F240 km", Words.km(1240))
        assertEquals("dépassé de 300 km", Words.km(-300))
        assertEquals("dans 23 jours", Words.inDays(23))
        assertEquals("dans 4 mois", Words.inDays(120))
        assertEquals("dans 6 ans", Words.inDays(6 * 365L))
        assertEquals("en retard de 1 jour", Words.inDays(-1))
    }

    @Test
    fun `echeances de l'accueil, les plus pressantes d'abord`() {
        val tasks = listOf(
            TaskData("oil", "Vidange", remainingKm = 1240, remainingDays = 200, urgency = "OK", wear = 0.82),
            TaskData("belt", "Courroie", remainingKm = 60_000, remainingDays = 2190, urgency = "OK"),
            TaskData("brakes", "Plaquettes", remainingKm = 300, urgency = "SOON"),
        )
        val papers = listOf(PaperData("ins", "Assurance", "2027-01-04", 23, "OK"))
        val dues = FollowView.dues(tasks, papers, limit = 3)
        assertEquals(listOf("Plaquettes", "Assurance", "Vidange"), dues.map { it.name })
        assertEquals("dans 300 km", dues[0].text)
        assertEquals("dans 23 jours", dues[1].text)
    }

    @Test
    fun `entretien use aux trois quarts en ambre`() {
        assertEquals(
            Tone.WARNING,
            FollowView.task(TaskData("oil", "Vidange", remainingKm = 1240, urgency = "OK", wear = 0.82)).tone,
        )
        assertEquals(
            Tone.ACCENT,
            FollowView.task(TaskData("air", "Filtre", remainingKm = 8200, urgency = "OK", wear = 0.45)).tone,
        )
        assertEquals(
            Tone.DANGER,
            FollowView.task(TaskData("b", "Freins", remainingKm = -10, urgency = "DUE", wear = 1.1)).tone,
        )
    }

    @Test
    fun `papiers de l'onglet Papiers`() {
        val soon = FollowView.paper(PaperData("ins", "Assurance", "2027-01-01", 20, "OK"), today)
        assertEquals("20 j", soon.badge)
        assertEquals(Tone.WARNING, soon.tone)
        assertEquals("expire le 1er janv.", soon.detail)
        val far = FollowView.paper(PaperData("lic", "Permis", "2031-05-01", 1600, "OK"), today)
        assertEquals("à jour", far.badge)
        assertEquals("valide jusqu’en 2031", far.detail)
        val none = FollowView.paper(PaperData("reg", "Carte grise"), today)
        assertEquals("à jour", none.badge)
        val late = FollowView.paper(PaperData("vt", "Visite", "2026-12-01", -11, "DUE"), today)
        assertEquals("expiré", late.badge)
        assertEquals(Tone.DANGER, late.tone)
    }

    @Test
    fun `consommation au plein a plein`() {
        val fills = listOf(
            FillData(1, "2026-11-23", 146_960, 42.0, 35_700),
            FillData(2, "2026-12-01", 147_450, 35.0, 29_750),
            FillData(3, "2026-12-05", 147_700, 10.0, 8_500, full = false),
            FillData(4, "2026-12-08", 148_012, 30.0, 25_500),
        )
        val summary = FuelStats.summary(fills, today)
        val lines = summary.lines
        assertEquals(4L, lines.first().fill.id)
        assertEquals(40.0 / 562 * 100, lines.first().per100!!, 0.001)
        assertNull(lines[1].per100)
        assertEquals(35.0 / 490 * 100, lines[2].per100!!, 0.001)
        assertNull(lines.last().per100)
        assertEquals(75.0 / 1052 * 100, summary.average!!, 0.001)
        assertEquals(29_750 + 8_500 + 25_500, summary.monthSpend)
        assertEquals(850, summary.pricePerLiter)
        assertEquals(2, summary.curve.size)
    }

    @Test
    fun `carnet de trajets par jour et semaine`() {
        val trips = listOf(
            TripData(1, "2026-12-12", "18:12", 24, 18.4, purpose = "PERSO", score = 8),
            TripData(2, "2026-12-12", "07:40", 25, 12.1, purpose = "PRO", score = 9),
            TripData(3, "2026-12-11", "17:55", 45, 26.3, purpose = "PRO", score = 7),
            TripData(4, "2026-12-05", "12:10", 12, 4.8),
        )
        val days = Carnet.days(trips)
        assertEquals(listOf("Aujourd’hui", "Hier", "Samedi 5 déc."), days.map { Carnet.title(it, today) })
        assertEquals(1L, days[0].trips.first().id)
        assertEquals("18:12 → 18:36 · 24 min", TripBook.times(trips[0]))
        val week = Carnet.weeks(trips).first()
        assertEquals(56.8, week.km, 0.001)
        assertEquals(8.0, week.score!!, 0.001)
        assertEquals("3 trajets · 1 h 34 · note 8,0", Carnet.summary(week, withScore = true))
    }

    @Test
    fun `score de sante comme sur Vera`() {
        assertEquals(100, Health.score(emptyList(), emptyList(), null))
        val tasks = listOf(TaskData("oil", "Vidange", urgency = "SOON"), TaskData("b", "Freins", urgency = "DUE"))
        val engine = EngineData(connected = true, rpm = 800, voltage = 12.5, codes = listOf("P0171"), milOn = true)
        assertEquals(100 - 5 - 15 - 10 - 10 - 10, Health.score(tasks, emptyList(), engine))
        assertEquals("Très bon", Health.label(92))
        assertEquals("À surveiller", Health.label(55))
    }
}
