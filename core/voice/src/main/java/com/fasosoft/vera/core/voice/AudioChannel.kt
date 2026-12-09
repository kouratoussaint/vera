package com.fasosoft.vera.core.voice

import android.media.AudioAttributes
import android.media.AudioManager

/**
 * Canal audio par lequel Vera parle.
 *
 * Les autoradios chinois ne mélangent pas tous les canaux de la même façon avec la radio ou la
 * musique : le conducteur choisit celui qui passe sur son appareil depuis l'écran « Son de Vera ».
 *
 * [stream] est l'ancien type de flux, encore lu par certains moteurs vocaux sur Android 8.
 */
enum class AudioChannel(val usage: Int, val stream: Int) {
    NAVIGATION(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE, AudioManager.STREAM_MUSIC),
    MEDIA(AudioAttributes.USAGE_MEDIA, AudioManager.STREAM_MUSIC),
    ALARM(AudioAttributes.USAGE_ALARM, AudioManager.STREAM_ALARM),
    NOTIFICATION(AudioAttributes.USAGE_NOTIFICATION, AudioManager.STREAM_NOTIFICATION),
    CALL(AudioAttributes.USAGE_VOICE_COMMUNICATION, AudioManager.STREAM_VOICE_CALL),
    ;

    fun attributes(): AudioAttributes = AudioAttributes.Builder()
        .setUsage(usage)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .setLegacyStreamType(stream)
        .build()

    companion object {
        val DEFAULT = NAVIGATION

        fun fromName(name: String?): AudioChannel = entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}
