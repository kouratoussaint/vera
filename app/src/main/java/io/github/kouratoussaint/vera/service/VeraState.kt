package io.github.kouratoussaint.vera.service

import io.github.kouratoussaint.vera.core.voice.VoiceStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** État partagé entre le service et les écrans. */
object VeraState {
    private val voiceStatus = MutableStateFlow(VoiceStatus.STARTING)

    val voice: StateFlow<VoiceStatus> = voiceStatus.asStateFlow()

    internal fun updateVoice(status: VoiceStatus) {
        voiceStatus.value = status
    }
}
