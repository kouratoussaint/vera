package com.fasosoft.vera.service

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.fasosoft.vera.R
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.support.CanAir
import com.fasosoft.vera.core.support.VeraSound
import com.fasosoft.vera.data.followup.setOdometer
import com.fasosoft.vera.device.CarCan
import com.fasosoft.vera.device.PhoneBook
import com.fasosoft.vera.feature.assistant.Assistant
import com.fasosoft.vera.feature.assistant.AssistantContext
import com.fasosoft.vera.feature.assistant.AssistantReply
import com.fasosoft.vera.feature.assistant.Dialogue
import com.fasosoft.vera.feature.assistant.PhoneCommands
import com.fasosoft.vera.feature.assistant.Question
import com.fasosoft.vera.feature.followup.FollowUp
import com.fasosoft.vera.feature.followup.nextDriver
import com.fasosoft.vera.launcher.VoiceApps
import com.fasosoft.vera.support.DiagnosticLog
import com.fasosoft.vera.support.UnderstandingRecord
import com.fasosoft.vera.ui.VeraTheme
import com.fasosoft.vera.ui.VoiceScreens
import com.fasosoft.vera.vehicle.Garages
import com.fasosoft.vera.vehicle.VehicleState
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.CoroutineScope

/**
 * Les commandes vocales (v0.41, sorties de [VeraService]) : la phrase entendue va à [Assistant]
 * (F05 à F07), puis l'action demandée est faite et la réponse dite. Une phrase inconnue qui nomme
 * une appli installée l'ouvre (v0.17).
 *
 * v0.42 : [Dialogue] mène les questions à deux tours et les confirmations ; un contact incertain
 * donne une question ; « annule » défait la dernière action pendant [UNDO_MS] ; chaque phrase est
 * comptée (comprise ou non) par [UnderstandingRecord].
 */
class CommandRouter(
    private val context: Context,
    private val scope: CoroutineScope,
    private val voice: RememberingSpeech,
    private val signals: SignalledSpeech,
    private val driving: Driving,
    /** Termine la conversation après la phrase d'adieu. */
    private val endConversation: () -> Unit,
) {
    val assistant by lazy { Assistant.french() }
    private val dialogue by lazy { Dialogue(assistant) }
    val voiceApps by lazy { VoiceApps(context, assistant.launcher) }

    /** Dernière action faite et de quoi la défaire (null si elle ne se défait pas). */
    private class Done(val at: Long, val step: Undo.Step?)

    private var lastDone: Done? = null

    /** Phrase entendue après « Vera » ou le bouton « Parler à Vera ». */
    fun handle(heard: String) {
        val reply = dialogue.respond(heard, currentContext())
        // v0.17 : « ouvre ZLink » ne correspond à aucune demande connue, mais à une appli installée
        val opened = if (reply.understood) null else voiceApps.openNamed(heard)
        val final = opened?.let { AssistantReply(it) } ?: reply
        UnderstandingRecord.record(context, heard, final.understood)
        ConversationState.replied(final.text)
        if (final.understood) dispatch(final) else final.text?.let { signals.say(VeraSound.NOT_UNDERSTOOD, it) }
    }

    private fun dispatch(reply: AssistantReply) {
        val action = reply.action
        when {
            action == AssistantReply.Action.Undo -> undo()
            action is AssistantReply.Action.Phone && askContact(action) -> Unit
            Undo.neutral(action) -> perform(reply)
            else -> {
                val done = Done(SystemClock.elapsedRealtime(), Undo.prepare(context, action))
                perform(reply)
                lastDone = done
            }
        }
    }

    /** v0.42 : plusieurs contacts pour le nom dit : Vera demande lequel (vrai si elle a demandé). */
    private fun askContact(action: AssistantReply.Action.Phone): Boolean {
        val name = action.name?.takeIf { action.command == PhoneCommands.CALL && action.number == null }
        val names = name?.let(PhoneBook::matches).orEmpty().map { it.name }
        val text = when {
            names.size < 2 -> null
            names.size > MAX_CONTACT_CHOICES -> assistant.dialogue.say("contactTrop")
            else -> {
                dialogue.ask(Question.Contact(names), LocalDateTime.now())
                assistant.dialogue.say("contactChoix", "liste" to names.joinToString(", "))
            }
        }
        text?.let {
            ConversationState.replied(it)
            voice.speak(it)
        }
        return text != null
    }

    /** v0.42 : « annule » dans les 10 secondes qui suivent une action. */
    private fun undo() {
        val done = lastDone
        lastDone = null
        val key = when {
            done == null -> "rienAAnnuler"
            SystemClock.elapsedRealtime() - done.at > UNDO_MS -> "tropTard"
            done.step == null -> "pasAnnulable"
            else -> done.step.undo() ?: "annule"
        }
        DiagnosticLog.info(Area.VOIX, "Voix : « annule » ($key)")
        val text = assistant.dialogue.say(key)
        ConversationState.replied(text)
        voice.speak(text)
    }

    private fun currentContext() = AssistantContext(
        now = LocalDateTime.now(),
        firstName = Garages.firstName,
        speedKmh = VeraState.speed.value.speedKmh,
        speedSettings = VeraState.speedSettings.value,
        lastSpoken = voice.lastSpoken,
        followUp = VeraState.followUp.snapshot.value?.followUp ?: FollowUp(),
        obd = VeraState.obd.value.snapshot,
        garage = Garages.garage.value,
        eco = driving.eco.current.takeIf { driving.trip.inProgress },
        trips = VeraState.followUp.trips.value,
        screen = VoiceScreens.screen.value,
        tankLiters = VehicleState.vehicle.value?.tankLiters,
        air = CanAir.read(CarCan.values.value)?.let(CanAir::sentence),
    )

    private fun perform(reply: AssistantReply) {
        val say = { reply.text?.let(voice::speak) }
        when (val action = reply.action) {
            AssistantReply.Action.Stop -> voice.stop()
            // Après l'écoute en cours : Vera prend congé, puis le micro se ferme
            AssistantReply.Action.EndConversation -> {
                dialogue.forget()
                Handler(Looper.getMainLooper()).post(endConversation)
                say()
            }
            // Un nouveau profil est confirmé à voix haute par SpeedAlertController
            is AssistantReply.Action.SetSpeedProfile ->
                if (VeraState.speedSettings.value.activeProfileId != action.profileId) {
                    VeraState.updateSpeedSettings { it.withActiveProfile(action.profileId) }
                } else {
                    say()
                }
            is AssistantReply.Action.RecordMaintenance -> {
                VeraState.followUp.recordDone(action.taskId, action.km, action.date)
                say()
            }
            is AssistantReply.Action.SetTheme -> setTheme(action.themeId)
            is AssistantReply.Action.SetOdometer -> {
                VeraState.followUp.setOdometer(action.km, LocalDate.now())
                say()
            }
            AssistantReply.Action.NextDriver, AssistantReply.Action.NextVehicle -> {
                Garages.update { if (action == AssistantReply.Action.NextDriver) it.nextDriver() else it.nextVehicle() }
                say()
            }
            // v0.17, v0.33 : applis, musique et réglages de l'autoradio ; la phrase est connue après coup
            is AssistantReply.Action.OpenApp, is AssistantReply.Action.Media, is AssistantReply.Action.Device,
            is AssistantReply.Action.Phone, is AssistantReply.Action.Navigate,
            ->
                voiceApps.perform(action)?.let {
                    ConversationState.replied(it)
                    voice.speak(it)
                }
            // v0.27, v0.28 : écrans, réglages, échéances et pleins à la voix, puis la confirmation
            is AssistantReply.Action.OpenScreen, is AssistantReply.Action.ChangeSetting,
            is AssistantReply.Action.SetDeadline, is AssistantReply.Action.AddFuel,
            is AssistantReply.Action.SetTripPurpose, is AssistantReply.Action.Share, AssistantReply.Action.None,
            AssistantReply.Action.Undo,
            -> {
                applyVoiceAction(context, action, scope) { voice.speak(it) }
                say()
            }
        }
    }

    /** F14 à la voix : thème nommé, ou le suivant dans la liste. */
    private fun setTheme(themeId: String) {
        val current = VeraState.theme.value
        val target = VeraTheme.entries.firstOrNull { it.name.equals(themeId, ignoreCase = true) }
            ?: VeraTheme.entries[(current.ordinal + 1) % VeraTheme.entries.size]
        VeraState.updateTheme(target)
        voice.speak(context.getString(R.string.theme_spoken, context.getString(target.label)))
    }

    private companion object {
        /** « Annule » vaut pendant 10 secondes après l'action. */
        const val UNDO_MS = 10_000L

        /** Au-delà, Vera demande le nom complet. */
        const val MAX_CONTACT_CHOICES = 3
    }
}
