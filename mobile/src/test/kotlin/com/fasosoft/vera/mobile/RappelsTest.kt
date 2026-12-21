package com.fasosoft.vera.mobile

import com.fasosoft.vera.core.sync.ChecksData
import com.fasosoft.vera.core.sync.PaperData
import com.fasosoft.vera.core.sync.TaskData
import com.fasosoft.vera.feature.obd.DtcCatalog
import com.fasosoft.vera.mobile.backup.BackupWords
import com.fasosoft.vera.mobile.reminders.ReminderRules
import com.fasosoft.vera.mobile.report.PhoneReports
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Lot M3 : rappels le bon jour, une seule fois ; taille de la sauvegarde ; rapport pour le garagiste. */
class RappelsTest {
    private val saturday = LocalDate.of(2026, 12, 12)

    private fun paper(due: LocalDate) = PaperData("ins", "Assurance", due.toString(), null, "OK")

    private fun titles(today: LocalDate, due: LocalDate) =
        ReminderRules.due(emptyList(), listOf(paper(due)), null, today).map { it.key.substringAfterLast(':') }

    @Test
    fun `papier - 30 jours, 7 jours, la veille, le jour, puis expire`() {
        val due = saturday.plusDays(30)
        assertEquals(listOf("30"), titles(saturday, due))
        assertEquals(listOf("7"), titles(due.minusDays(7), due))
        assertEquals(listOf("1"), titles(due.minusDays(1), due))
        assertEquals(listOf("0"), titles(due, due))
        assertEquals(listOf("expire"), titles(due.plusDays(2), due))
        assertEquals(emptyList<String>(), titles(due.minusDays(45), due))
    }

    @Test
    fun `jour manque - seul le rappel le plus pressant`() {
        val due = saturday.plusDays(5)
        assertEquals(listOf("7"), titles(saturday, due))
        val text = ReminderRules.due(emptyList(), listOf(paper(due)), null, saturday).single().text
        assertEquals("Expire dans 5 jours, le 17 déc.", text)
    }

    @Test
    fun `un rappel n'est jamais envoye deux fois`() {
        val all = ReminderRules.due(emptyList(), listOf(paper(saturday.plusDays(7))), null, saturday)
        assertEquals(1, ReminderRules.fresh(all, emptySet()).size)
        assertEquals(0, ReminderRules.fresh(all, all.map { it.key }.toSet()).size)
    }

    @Test
    fun `entretien bientot puis a faire, contre une fois par entretien fait`() {
        val soon = TaskData("oil", "Vidange", lastDate = "2026-09-10", remainingKm = 400, urgency = "SOON")
        val due = soon.copy(remainingKm = -20, urgency = "DUE")
        val ok = soon.copy(urgency = "OK")
        val first = ReminderRules.due(listOf(soon), emptyList(), null, saturday).single()
        assertEquals("Vidange bientôt", first.title)
        assertEquals("Dans 400 km.", first.text)
        val second = ReminderRules.due(listOf(due), emptyList(), null, saturday).single()
        assertEquals("Vidange à faire", second.title)
        assertTrue(first.key != second.key)
        assertEquals(0, ReminderRules.due(listOf(ok), emptyList(), null, saturday).size)
    }

    @Test
    fun `controles le week-end seulement, s'ils ne sont pas faits`() {
        val due = ChecksData(due = true)
        assertEquals(1, ReminderRules.due(emptyList(), emptyList(), due, saturday).size)
        assertEquals(0, ReminderRules.due(emptyList(), emptyList(), due, saturday.minusDays(2)).size)
        assertEquals(0, ReminderRules.due(emptyList(), emptyList(), ChecksData(due = false), saturday).size)
    }

    @Test
    fun `taille de la sauvegarde`() {
        assertEquals("830 Ko", BackupWords.size(830 * 1024L))
        assertEquals("2,4 Mo", BackupWords.size((2.4 * 1024 * 1024).toLong()))
    }

    @Test
    fun `rapport pour le garagiste depuis la copie`() {
        val data = Essais.vera().copy(engine = Essais.vera().engine.copy(codes = listOf("P0171"), milOn = true))
        val report = PhoneReports.build(Essais.copie(data), DtcCatalog.loadFrench(), saturday)
        val text = report.sections.flatMap { listOf(it.title) + it.lines }
        assertTrue(text.any { it.startsWith("Kilométrage : 148") })
        assertTrue(text.any { it.startsWith("P0171 : ") && it.length > "P0171 : ".length })
        assertTrue(text.contains("Voyant moteur allumé."))
        assertTrue(text.any { it.startsWith("Vidange : ") })
        assertTrue(text.any { it.startsWith("Consommation entre les pleins : ") })
        assertTrue(report.footer.contains("sans internet"))
    }
}
