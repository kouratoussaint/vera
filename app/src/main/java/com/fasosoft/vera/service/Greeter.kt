package com.fasosoft.vera.service

import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.support.VeraSound
import com.fasosoft.vera.core.support.WeeklyChecks
import com.fasosoft.vera.core.voice.SpeechOutput
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.feature.assistant.pro.HealthScore
import com.fasosoft.vera.feature.assistant.pro.ProSpeech
import com.fasosoft.vera.feature.followup.FollowUpSpeech
import com.fasosoft.vera.feature.greeting.GreetingBuilder
import com.fasosoft.vera.feature.greeting.GreetingPhrases
import com.fasosoft.vera.feature.greeting.GreetingPolicy
import com.fasosoft.vera.support.DiagnosticLog
import com.fasosoft.vera.vehicle.Garages
import java.time.Instant
import java.time.LocalDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Salutation et rappels (v0.41, sortis de [VeraService]) : F01 à F03 au démarrage et au réveil de
 * l'écran, selon [GreetingPolicy] ; puis les rappels d'entretien et d'échéances du jour (F08, F09)
 * et, à la première salutation du jour, le score de santé du véhicule (F22).
 */
class Greeter(
    private val preferences: VeraPreferences,
    private val scope: CoroutineScope,
    private val voice: SpeechOutput,
    private val signals: SignalledSpeech,
) {
    private val policy = GreetingPolicy()
    private val greetings by lazy { GreetingBuilder(GreetingPhrases.loadFrench()) }
    private val followUpSpeech by lazy { FollowUpSpeech.french() }
    private val pro by lazy { ProSpeech.french() }

    /** Salue si la dernière salutation est assez ancienne. */
    fun greetIfDue() {
        if (policy.shouldGreet(preferences.lastGreeting, Instant.now())) greet()
    }

    /** Salutation tout de suite, suivie des rappels dès qu'ils sont lus (v0.24). */
    fun greet() {
        preferences.lastGreeting = Instant.now()
        val now = LocalDateTime.now()
        voice.speak(greetings.spoken(Garages.firstName, now))
        scope.launch { remind(now) }
    }

    private suspend fun remind(now: LocalDateTime) {
        val today = now.toLocalDate()
        val snapshot = VeraState.followUp.snapshot.filterNotNull().first()
        val reminders = followUpSpeech.reminders(snapshot.followUp, today, snapshot.remindedOn)
        val health = if (preferences.lastHealthDay != today) {
            preferences.lastHealthDay = today
            val report = HealthScore.compute(snapshot.followUp, VeraState.obd.value.snapshot, today)
            DiagnosticLog.info(Area.SUIVI, "Score de santé : ${report.score}")
            pro.health(report)
        } else {
            null
        }
        // v0.56 : contrôles avant départ, une fois par semaine, rappelés une fois par jour au plus
        val due = WeeklyChecks.remindToday(preferences.checksDone, preferences.checksReminded, today)
        // v0.58 : rappel coupé dans Annonces de Vera
        val checks = if (due && preferences.checksReminder) {
            preferences.checksReminded = today
            pro.checksDue()
        } else {
            null
        }
        val text = listOfNotNull(reminders.text, health, checks).joinToString(" ")
        // v0.16 : le carillon annonce un rappel d'entretien ou d'échéance
        when {
            reminders.text != null -> signals.say(VeraSound.REMINDER, text)
            text.isNotEmpty() -> voice.speak(text)
        }
        if (reminders.ids.isNotEmpty()) DiagnosticLog.info(Area.SUIVI, "Rappels dits : ${reminders.ids.joinToString()}")
        VeraState.followUp.markReminded(reminders.ids, today)
    }
}
