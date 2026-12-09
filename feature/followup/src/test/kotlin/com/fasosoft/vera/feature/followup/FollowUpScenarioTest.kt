package com.fasosoft.vera.feature.followup

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Critère d'acceptation de la v0.5 : rappels au bon kilométrage et à la bonne date sur un scénario.
 *
 * Trois semaines de conduite simulées, 100 km par jour, avec une vidange et une assurance à suivre.
 */
class FollowUpScenarioTest {
    private val speech = FollowUpSpeech.french()
    private val catalog = FollowUpCatalog.loadFrench()
    private val start = LocalDate.of(2026, 12, 1)

    @Test
    fun `reminders come at the right kilometer and date`() {
        var state = FollowUp(
            odometer = Odometer(44_000, start),
            tasks = catalog.defaultTasks().map {
                if (it.id ==
                    "vidange"
                ) {
                    it.copy(lastKm = 39_800, lastDate = start)
                } else {
                    it
                }
            },
            deadlines = catalog.defaultDeadlines().map {
                if (it.id ==
                    "assurance"
                ) {
                    it.copy(dueDate = start.plusDays(20))
                } else {
                    it
                }
            },
        )
        val heard = mutableMapOf<Int, String?>()
        val reminded = mutableMapOf<String, LocalDate>()
        for (day in 0..20) {
            val today = start.plusDays(day.toLong())
            val reminders = speech.reminders(state, today, reminded)
            reminders.ids.forEach { reminded[it] = today }
            heard[day] = reminders.text
            state = state.copy(odometer = state.odometer.plus(DAILY_METERS))
        }
        // Jours 0 à 2 : vidange due à 44 800 km, encore à plus de 500 km ; assurance dans plus de 15 jours
        (0..2).forEach { assertNull("jour $it", heard[it]) }
        // Jour 3 : 44 300 km, la vidange passe à 500 km ; rappelée chaque jour ensuite
        assertEquals("Petit rappel. La vidange est à faire dans 500 kilomètres.", heard[3])
        assertEquals("Petit rappel. La vidange est à faire dans 400 kilomètres.", heard[4])
        // Jour 5 : 15 jours avant l'assurance
        assertEquals(
            "Petit rappel. L'assurance expire dans 15 jours. La vidange est à faire dans 300 kilomètres.",
            heard[5],
        )
        // Jour 8 : 44 800 km, la vidange est due
        assertEquals(
            "Petit rappel. La vidange est à faire maintenant. L'assurance expire dans 12 jours.",
            heard[8],
        )
        assertEquals("Petit rappel. La vidange est en retard de 1100 kilomètres. L'assurance expire demain.", heard[19])
        assertEquals(
            "Petit rappel. L'assurance expire aujourd'hui. La vidange est en retard de 1200 kilomètres.",
            heard[20],
        )
    }

    @Test
    fun `doing the oil change stops its reminders`() {
        val today = start.plusDays(10)
        val due = FollowUp(
            odometer = Odometer(45_000, today),
            tasks = catalog.defaultTasks().map {
                if (it.id ==
                    "vidange"
                ) {
                    it.copy(lastKm = 40_000, lastDate = start)
                } else {
                    it
                }
            },
        )
        assertEquals(listOf("vidange"), speech.reminders(due, today, emptyMap()).ids)
        val done = due.copy(tasks = due.tasks.map { if (it.id == "vidange") it.doneAt(45_000, today) else it })
        assertNull(speech.reminders(done, today, emptyMap()).text)
        assertEquals(
            "Tout est à jour. Prochain entretien : la vidange, dans 5000 kilomètres.",
            speech.summary(done, today),
        )
    }

    private companion object {
        const val DAILY_METERS = 100_000.0
    }
}
