package com.fasosoft.vera.service

import android.content.Context
import android.media.AudioManager
import android.provider.Settings
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.data.followup.setTripPurpose
import com.fasosoft.vera.device.Autoradio
import com.fasosoft.vera.device.DeviceControl
import com.fasosoft.vera.device.PhoneControl
import com.fasosoft.vera.device.Syu
import com.fasosoft.vera.feature.assistant.AssistantReply.Action
import com.fasosoft.vera.feature.assistant.PhoneCommands
import com.fasosoft.vera.feature.followup.TripEntry
import com.fasosoft.vera.ui.DayNight
import com.fasosoft.vera.ui.VoiceScreens
import java.time.LocalDate

/**
 * « Annule » (v0.42) : avant chaque action, de quoi la défaire. Renvoie null si l'action ne se
 * défait pas à la voix (ouvrir une appli, un itinéraire, un envoi…). L'étape rendue défait l'action
 * et donne, si besoin, la clé de la phrase à dire (`dialogue_fr.json`) à la place de « C'est annulé ».
 */
object Undo {
    /** Défait l'action ; la clé de la phrase à dire, ou null pour « C'est annulé ». */
    fun interface Step {
        fun undo(): String?
    }

    /** Actions qui ne laissent rien à défaire et ne remplacent pas la précédente. */
    fun neutral(action: Action): Boolean =
        action == Action.None || action == Action.Stop || action == Action.EndConversation || action == Action.Undo

    fun prepare(context: Context, action: Action): Step? = when (action) {
        is Action.SetSpeedProfile -> VeraState.speedSettings.value.activeProfileId.let { previous ->
            Step { null.also { VeraState.updateSpeedSettings { it.withActiveProfile(previous) } } }
        }
        is Action.SetTheme -> VeraState.theme.value.let { previous ->
            Step { null.also { VeraState.updateTheme(previous) } }
        }
        is Action.ChangeSetting -> settings(context)
        is Action.Device -> device(context, action.command)
        is Action.Phone -> phone(context, action.command)
        is Action.SetDeadline, is Action.RecordMaintenance, is Action.SetTripPurpose -> followUp(action)
        is Action.SetOdometer, is Action.AddFuel -> odometer(action)
        else -> null
    }

    /** Réglages dictés : on remet tous ceux qu'une phrase peut changer. */
    private fun settings(context: Context): Step {
        val preferences = VeraPreferences(context)
        val dayNight = preferences.dayNight
        val tuning = VoiceTuningState.current.value
        val textSize = preferences.textSize
        val driving = preferences.drivingMode
        val calls = preferences.announceCalls
        val air = preferences.announceAir
        val interrupt = preferences.voiceInterrupt
        return Step {
            preferences.dayNight = dayNight
            VoiceTuningState.update { tuning }
            preferences.drivingMode = driving
            preferences.announceCalls = calls
            preferences.announceAir = air
            preferences.voiceInterrupt = interrupt
            if (preferences.textSize != textSize) {
                preferences.textSize = textSize
                VoiceScreens.refreshAll()
            }
            DayNight.refresh(context)
            null
        }
    }

    private val INVERSE = mapOf(
        "wifi-on" to "wifi-off",
        "wifi-off" to "wifi-on",
        "bluetooth-on" to "bluetooth-off",
        "bluetooth-off" to "bluetooth-on",
        "muet" to "son-on",
        "son-on" to "muet",
    )

    private fun device(context: Context, command: String): Step? {
        val radio = Autoradio.current
        val inverse = INVERSE[command]
        return when {
            inverse != null -> Step { null.also { DeviceControl.perform(context, Action.Device(inverse)) } }
            command.startsWith("volume") -> volume(context)
            command.startsWith("luminosite") -> brightness(context)
            command.startsWith("source") -> radio.value(Autoradio.MAIN, Syu.U_APP_ID)?.let { app ->
                Step { null.also { radio.cmd(Autoradio.MAIN, Syu.C_APP_ID, intArrayOf(app)) } }
            }
            command.startsWith("radio") || command.startsWith("station") ->
                radio.value(Autoradio.RADIO, Syu.U_RADIO_FREQ)?.let { freq ->
                    Step {
                        null.also {
                            radio.cmd(Autoradio.RADIO, Syu.C_RADIO_FREQ, intArrayOf(Syu.RADIO_FREQ_DIRECT, freq))
                        }
                    }
                }
            else -> null
        }
    }

    /** Volume de l'autoradio FYT, sinon volume média d'Android. */
    private fun volume(context: Context): Step? {
        val radio = Autoradio.current
        val unit = radio.value(Autoradio.SOUND, Syu.U_SOUND_VOL)
        val audio = context.getSystemService(AudioManager::class.java)
        val stream = AudioManager.STREAM_MUSIC
        return when {
            unit != null -> Step { null.also { radio.cmd(Autoradio.SOUND, Syu.C_SOUND_VOL, intArrayOf(unit)) } }
            audio != null -> audio.getStreamVolume(stream).let { level ->
                Step { null.also { audio.setStreamVolume(stream, level, AudioManager.FLAG_SHOW_UI) } }
            }
            else -> null
        }
    }

    private fun brightness(context: Context): Step? {
        val resolver = context.contentResolver
        val level = Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS, -1)
            .takeIf { it >= 0 && Settings.System.canWrite(context) }
        return level?.let {
            Step { null.also { Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS, level) } }
        }
    }

    /** Un appel lancé par erreur se raccroche. */
    private fun phone(context: Context, command: String): Step? =
        if (command == PhoneCommands.CALL || command == PhoneCommands.DIAL || command == "rappeler") {
            Step {
                PhoneControl.perform(context, Action.Phone("raccrocher"))
                "annuleAppel"
            }
        } else {
            null
        }

    /** Suivi : on remet la valeur d'avant (échéance, entretien, usage du dernier trajet). */
    private fun followUp(action: Action): Step? {
        val repository = VeraState.followUp
        val before = repository.snapshot.value?.followUp
        return when (action) {
            is Action.SetDeadline -> before?.deadlines?.firstOrNull { it.id == action.deadlineId }?.let { previous ->
                Step { null.also { repository.setDeadline(previous.id, previous.dueDate) } }
            }
            is Action.RecordMaintenance -> before?.tasks?.firstOrNull { it.id == action.taskId }?.let { previous ->
                Step { null.also { repository.updateTask(previous) } }
            }
            else ->
                repository.trips.value
                    .maxWithOrNull(compareBy<TripEntry> { it.date }.thenBy { it.start })
                    ?.let { last -> Step { null.also { repository.setTripPurpose(last.id, last.purpose) } } }
        }
    }

    /** Relevé du compteur et plein dictés : le compteur revient à ce qu'il était, le plein est retiré. */
    private fun odometer(action: Action): Step {
        val repository = VeraState.followUp
        val vehicle = repository.store
        val previous = vehicle.odometer.value
        return Step {
            (action as? Action.AddFuel)?.let { fill ->
                repository.snapshot.value?.followUp?.fuel
                    ?.filter { it.date == LocalDate.now() && it.liters == fill.liters }
                    ?.maxByOrNull { it.id }
                    ?.let { repository.deleteFuel(it.id) }
            }
            vehicle.publish(previous)
            vehicle.flush()
            null
        }
    }
}
