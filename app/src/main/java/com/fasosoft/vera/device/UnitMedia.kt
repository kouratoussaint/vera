package com.fasosoft.vera.device

import android.os.SystemClock
import android.view.KeyEvent
import com.fasosoft.vera.feature.assistant.DeviceSpeech
import com.fasosoft.vera.launcher.PlayerTrack
import com.fasosoft.vera.launcher.SyuMusic

/**
 * Radio et musique du téléphone dans le bloc musique (v0.37), d'après le service FYT : station
 * (nom RDS ou fréquence) quand la source est la radio, titre et artiste du téléphone quand c'est
 * le Bluetooth. En mémoire seulement. Suivant et précédent passent par le service.
 */
object UnitMedia {
    const val BT_PACKAGE = "com.syu.bt"
    const val RADIO_PACKAGE = "com.syu.radio"

    @Volatile private var title: String? = null

    @Volatile private var artist: String? = null

    @Volatile private var station: String? = null
    private var watched: Autoradio? = null

    /** Suit la source, la radio et la musique Bluetooth de [radio] ; appelé une fois, avant la liaison. */
    fun watch(radio: Autoradio) {
        if (watched === radio) return
        watched = radio
        radio.listen { module, code, _, strings ->
            val text = Syu.text(strings)
            when {
                module == Autoradio.BT && code == Syu.U_BT_TITLE -> title = text
                module == Autoradio.BT && code == Syu.U_BT_ARTIST -> artist = text
                module == Autoradio.RADIO && code == Syu.U_RADIO_PS -> station = text
            }
            val media =
                module == Autoradio.MAIN || module == Autoradio.RADIO || module == Autoradio.BT && code in BT_MUSIC
            if (media) publish()
        }
    }

    /** Commande de la radio ou du Bluetooth ; faux si la source n'est pas l'une d'elles. */
    fun command(source: String?, keyCode: Int): Boolean {
        val code = when (source) {
            BT_PACKAGE -> BT_KEYS[keyCode]
            RADIO_PACKAGE -> RADIO_KEYS[keyCode]
            else -> null
        } ?: return false
        return Autoradio.current.cmd(if (source == BT_PACKAGE) Autoradio.BT else Autoradio.RADIO, code)
    }

    private fun publish() {
        val track = when (Autoradio.current.value(Autoradio.MAIN, Syu.U_APP_ID)) {
            Syu.APP_RADIO -> radio()
            Syu.APP_BLUETOOTH -> bluetooth()
            else -> null
        }
        val shown = SyuMusic.track?.packageName
        if (track != null || shown == BT_PACKAGE || shown == RADIO_PACKAGE) SyuMusic.report(track)
    }

    private fun radio(): PlayerTrack? {
        val frequency = Autoradio.current.value(Autoradio.RADIO, Syu.U_RADIO_FREQ)?.let(::frequency) ?: return null
        val name = station?.takeIf { it.isNotBlank() }
        return PlayerTrack(
            RADIO_PACKAGE,
            name ?: frequency,
            if (name !=
                null
            ) {
                frequency
            } else {
                null
            },
            true,
            0,
            0,
            steady = true,
        )
    }

    private fun bluetooth(): PlayerTrack? {
        val song = title?.takeIf { it.isNotBlank() } ?: return null
        val total = Autoradio.current.value(Autoradio.BT, Syu.U_BT_TOTAL)?.toLong() ?: 0
        val seconds = total in 1 until SECONDS_LIMIT // certains services donnent des secondes
        val scale = if (seconds) MILLIS else 1
        return PlayerTrack(
            packageName = BT_PACKAGE,
            title = song,
            artist = artist,
            playing = Autoradio.current.value(Autoradio.BT, Syu.U_BT_STATE)?.let { it == 1 },
            position = (Autoradio.current.value(Autoradio.BT, Syu.U_BT_TIME)?.toLong() ?: 0) * scale,
            duration = total * scale,
            at = SystemClock.elapsedRealtime(),
            steady = true,
        )
    }

    /** « 96,4 FM » (centièmes de MHz) ou « 1 053 AM » (kHz). */
    private fun frequency(value: Int): String = if (value >= FM_MIN) {
        "${DeviceSpeech.french.frequency(value / CENTI.toDouble())} FM"
    } else {
        "$value AM"
    }

    private val BT_KEYS = mapOf(
        KeyEvent.KEYCODE_MEDIA_NEXT to Syu.C_BT_NEXT,
        KeyEvent.KEYCODE_MEDIA_PREVIOUS to Syu.C_BT_PREVIOUS,
        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE to Syu.C_BT_PLAY_PAUSE,
        KeyEvent.KEYCODE_MEDIA_PLAY to Syu.C_BT_PLAY,
        KeyEvent.KEYCODE_MEDIA_PAUSE to Syu.C_BT_PAUSE,
    )
    private val RADIO_KEYS = mapOf(
        KeyEvent.KEYCODE_MEDIA_NEXT to Syu.C_RADIO_NEXT,
        KeyEvent.KEYCODE_MEDIA_PREVIOUS to Syu.C_RADIO_PREVIOUS,
    )
    private val BT_MUSIC = setOf(Syu.U_BT_TITLE, Syu.U_BT_ARTIST, Syu.U_BT_TOTAL, Syu.U_BT_STATE, Syu.U_BT_TIME)
    private const val FM_MIN = 6000
    private const val CENTI = 100
    private const val SECONDS_LIMIT = 10_000L
    private const val MILLIS = 1000L
}
