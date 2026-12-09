package com.fasosoft.vera.feature.followup

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FollowUpSpeechTest {
    private val speech = FollowUpSpeech.french()
    private val catalog = FollowUpCatalog.loadFrench()
    private val today = LocalDate.of(2026, 12, 9)

    private fun followUp(
        km: Int? = 45_000,
        tasks: (MaintenanceTask) -> MaintenanceTask = {
            it
        },
        deadline: LocalDate? = null,
    ) = FollowUp(
        odometer = Odometer(km, today),
        tasks = catalog.defaultTasks().map(tasks),
        deadlines = catalog.defaultDeadlines().map {
            if (it.id ==
                "assurance"
            ) {
                it.copy(dueDate = deadline)
            } else {
                it
            }
        },
    )

    private fun oilAt(lastKm: Int): (MaintenanceTask) -> MaintenanceTask =
        { if (it.id == "vidange") it.copy(lastKm = lastKm, lastDate = today) else it }

    @Test
    fun `empty follow-up invites to fill it`() {
        assertEquals(
            "Le suivi n'est pas encore rempli. Ouvre l'écran Suivi pour indiquer ton kilométrage, " +
                "tes entretiens et tes échéances.",
            speech.summary(FollowUp(tasks = catalog.defaultTasks()), today),
        )
    }

    @Test
    fun `summary gives next task when all is fine`() {
        assertEquals(
            "Tout est à jour. Prochain entretien : la vidange, dans 2000 kilomètres.",
            speech.summary(followUp(tasks = oilAt(42_000)), today),
        )
    }

    @Test
    fun `summary gives next task by date when kilometers are unknown`() {
        val tasks: (MaintenanceTask) -> MaintenanceTask = { if (it.id == "vidange") it.copy(lastDate = today) else it }
        assertEquals(
            "Tout est à jour. Prochain entretien : la vidange, dans 182 jours.",
            speech.summary(followUp(km = null, tasks = tasks, deadline = null).copy(odometer = Odometer()), today),
        )
    }

    @Test
    fun `summary lists pressing items, deadlines and overdue first`() {
        assertEquals(
            "L'assurance expire demain. La vidange est à faire dans 300 kilomètres.",
            speech.summary(followUp(tasks = oilAt(40_300), deadline = today.plusDays(1)), today),
        )
        assertEquals(
            "La vidange est en retard de 100 kilomètres. L'assurance expire dans 10 jours.",
            speech.summary(followUp(tasks = oilAt(39_900), deadline = today.plusDays(10)), today),
        )
    }

    @Test
    fun `deadline sentences`() {
        val insurance = Deadline("assurance", "Assurance", "l'assurance")
        fun say(days: Long) =
            speech.deadline(FollowUpPlanner.status(insurance.copy(dueDate = today.plusDays(days)), today))
        assertEquals("L'assurance expire aujourd'hui.", say(0))
        assertEquals("L'assurance a expiré il y a 1 jour.", say(-1))
        assertEquals("L'assurance a expiré il y a 3 jours.", say(-3))
        assertNull(say(30))
        assertNull(speech.deadline(FollowUpPlanner.status(insurance, today)))
    }

    @Test
    fun `task sentences by date`() {
        val oil = catalog.defaultTasks().first()
        fun say(lastDate: LocalDate) = speech.task(FollowUpPlanner.status(oil.copy(lastDate = lastDate), null, today))
        assertEquals("La vidange est à faire maintenant.", say(today.minusMonths(6)))
        assertEquals("La vidange est en retard de 2 jours.", say(today.minusMonths(6).minusDays(2)))
        assertEquals("La vidange est à faire dans 5 jours.", say(today.minusMonths(6).plusDays(5)))
        assertNull(say(today))
    }

    @Test
    fun `reminders at most two, once a day`() {
        val state = followUp(tasks = oilAt(39_000), deadline = today.plusDays(3))
            .let { f -> f.copy(deadlines = f.deadlines.map { it.copy(dueDate = today.plusDays(3)) }) }
        val first = speech.reminders(state, today, emptyMap())
        assertEquals(listOf("vidange", "assurance"), first.ids)
        assertEquals(
            "Petit rappel. La vidange est en retard de 1000 kilomètres. L'assurance expire dans 3 jours.",
            first.text,
        )
        val second = speech.reminders(state, today, first.ids.associateWith { today })
        assertEquals(listOf("visite-technique"), second.ids)
        val third = speech.reminders(state, today, (first.ids + second.ids).associateWith { today })
        assertNull(third.text)
        assertEquals(first.ids, speech.reminders(state, today.plusDays(1), first.ids.associateWith { today }).ids)
    }

    @Test
    fun `confirmations and odometer`() {
        val oil = catalog.defaultTasks().first()
        assertEquals("C'est noté pour la vidange, à 45300 kilomètres.", speech.done(oil, 45_300))
        assertEquals(
            "C'est noté pour la vidange, aujourd'hui. " +
                "Indique ton kilométrage sur l'écran Suivi pour les rappels au kilomètre.",
            speech.done(oil, null),
        )
        assertEquals("Le compteur est à environ 45300 kilomètres.", speech.odometer(Odometer(45_000, today, 300_000.0)))
        assertEquals(
            "Je ne connais pas encore ton kilométrage. Indique-le sur l'écran Suivi.",
            speech.odometer(Odometer()),
        )
    }
}
