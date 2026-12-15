package com.fasosoft.vera.device

import android.content.Context
import android.media.AudioManager
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.feature.assistant.AssistantReply
import com.fasosoft.vera.feature.assistant.DeviceCommands
import com.fasosoft.vera.feature.assistant.DeviceSpeech
import com.fasosoft.vera.support.DiagnosticLog
import kotlin.math.roundToInt

/**
 * Réglages de l'autoradio à la voix (v0.33). Le son, la radio et la source passent par le service
 * FYT ([SyuToolkit]) ; sans lui, le son passe par Android. L'écran, le Wi-Fi et le Bluetooth par
 * Android ([DeviceSystem]). Renvoie la phrase à dire.
 */
object DeviceControl {
    private val speech get() = DeviceSpeech.french

    fun perform(context: Context, action: AssistantReply.Action.Device): String {
        val command = action.command
        val said = when {
            command.startsWith("luminosite") || command.startsWith("wifi") || command.startsWith("bluetooth") ->
                DeviceSystem.perform(context, command)
            command in SOUND -> sound(context, command, action.value?.roundToInt())
            else -> radio(command, action.value)
        }
        DiagnosticLog.info(Area.APP, "Autoradio : commande $command → ${if (said == null) "impossible" else "faite"}")
        return said ?: speech.say("injoignable")
    }

    /** Son : par le service FYT s'il répond, sinon par le volume média d'Android. */
    private fun sound(context: Context, command: String, level: Int?): String? {
        // v0.79 : si la voix a monté le volume, il revient d'abord
        com.fasosoft.vera.service.VoiceVolume.settle(context)
        val current = Autoradio.current.value(Autoradio.SOUND, Syu.U_SOUND_VOL)
        val target = when (command) {
            "volume-plus" -> current?.plus(STEP)
            "volume-moins" -> current?.minus(STEP)
            DeviceCommands.VOLUME -> level
            else -> null
        }?.coerceIn(0, DeviceCommands.VOLUME_MAX)
        val done = fyt(command, current, target) || android(context, command, level)
        return if (done) speech.say(command, "n" to (target ?: level ?: 0).toString()) else null
    }

    /** Volume ou sourdine par le service FYT ; faux s'il ne répond pas ou ne dit pas son volume. */
    private fun fyt(command: String, current: Int?, target: Int?): Boolean {
        val muted = Autoradio.current.value(Autoradio.SOUND, Syu.U_SOUND_MUTE) == 1
        val value = when (command) {
            "muet" -> Syu.SOUND_TOGGLE_MUTE.takeUnless { muted }
            "son-on" -> Syu.SOUND_TOGGLE_MUTE.takeIf { muted }
            else -> target.takeIf { current != null }
        }
        return value != null && Autoradio.current.cmd(Autoradio.SOUND, Syu.C_SOUND_VOL, intArrayOf(value))
    }

    /** Repli : volume média d'Android, avec son curseur à l'écran. */
    private fun android(context: Context, command: String, level: Int?): Boolean {
        val audio = context.getSystemService(AudioManager::class.java) ?: return false
        val stream = AudioManager.STREAM_MUSIC
        val flags = AudioManager.FLAG_SHOW_UI
        when (command) {
            "volume-plus" -> repeat(2) { audio.adjustStreamVolume(stream, AudioManager.ADJUST_RAISE, flags) }
            "volume-moins" -> repeat(2) { audio.adjustStreamVolume(stream, AudioManager.ADJUST_LOWER, flags) }
            "muet" -> audio.adjustStreamVolume(stream, AudioManager.ADJUST_MUTE, flags)
            "son-on" -> audio.adjustStreamVolume(stream, AudioManager.ADJUST_UNMUTE, flags)
            else -> level?.let {
                val max = audio.getStreamMaxVolume(stream)
                audio.setStreamVolume(stream, (it * max / DeviceCommands.VOLUME_MAX).coerceIn(0, max), flags)
            }
        }
        return true
    }

    /** Radio et source : seulement par le service FYT. */
    private fun radio(command: String, mhz: Double?): String? {
        val step = if (command == DeviceCommands.FREQUENCY) {
            mhz?.let {
                Step(
                    Syu.APP_RADIO,
                    Autoradio.RADIO,
                    Syu.C_RADIO_FREQ,
                    Syu.RADIO_FREQ_DIRECT,
                    (it * CENTI).roundToInt(),
                )
            }
        } else {
            STEPS[command]
        }
        val done = step != null &&
            source(step.app) &&
            (step.module == null || Autoradio.current.cmd(step.module, step.code, step.ints.takeIf { it.isNotEmpty() }))
        return if (done) speech.say(command, "f" to speech.frequency(mhz ?: 0.0)) else null
    }

    /** Une commande de radio ou de source : la source à choisir, puis la commande éventuelle. */
    private class Step(val app: Int, val module: Int? = null, val code: Int = 0, vararg val ints: Int)

    private val STEPS = mapOf(
        "station-suivante" to Step(Syu.APP_RADIO, Autoradio.RADIO, Syu.C_RADIO_NEXT),
        "station-precedente" to Step(Syu.APP_RADIO, Autoradio.RADIO, Syu.C_RADIO_PREVIOUS),
        "recherche-stations" to Step(Syu.APP_RADIO, Autoradio.RADIO, Syu.C_RADIO_SEARCH, Syu.RADIO_SEARCH_AUTO),
        "source-radio" to Step(Syu.APP_RADIO),
        "source-bluetooth" to Step(Syu.APP_BLUETOOTH, Autoradio.BT, Syu.C_BT_PLAY),
        "source-musique" to Step(Syu.APP_PLAYER),
    )

    /** Choisit la source audio de l'autoradio, si elle ne l'est pas déjà. */
    private fun source(app: Int): Boolean = Autoradio.current.value(Autoradio.MAIN, Syu.U_APP_ID) == app ||
        Autoradio.current.cmd(Autoradio.MAIN, Syu.C_APP_ID, intArrayOf(app))

    private val SOUND = setOf("volume-plus", "volume-moins", "muet", "son-on", DeviceCommands.VOLUME)
    private const val STEP = 3
    private const val CENTI = 100
}
