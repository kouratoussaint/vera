package com.fasosoft.vera.service

import android.content.Context
import com.fasosoft.vera.core.voice.VoiceStatus
import com.fasosoft.vera.data.SpeedSettingsStore
import com.fasosoft.vera.feature.speed.SpeedPhrases
import com.fasosoft.vera.feature.speed.SpeedSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** État du GPS tel qu'il s'affiche sur l'accueil. */
enum class GpsStatus { NO_PERMISSION, DISABLED, SEARCHING, OK }

/** Vitesse en direct ; [alerting] est vrai pendant un dépassement signalé. */
data class LiveSpeed(
    val gps: GpsStatus = GpsStatus.SEARCHING,
    val speedKmh: Int? = null,
    val alerting: Boolean = false,
)

/** État partagé entre le service et les écrans. Initialisé par [com.fasosoft.vera.VeraApplication]. */
object VeraState {
    private val voiceStatus = MutableStateFlow(VoiceStatus.STARTING)
    private val live = MutableStateFlow(LiveSpeed())
    private lateinit var store: SpeedSettingsStore
    private lateinit var settings: MutableStateFlow<SpeedSettings>

    val voice: StateFlow<VoiceStatus> = voiceStatus.asStateFlow()
    val speed: StateFlow<LiveSpeed> = live.asStateFlow()
    val speedSettings: StateFlow<SpeedSettings> get() = settings.asStateFlow()

    fun init(context: Context) {
        if (::settings.isInitialized) return
        store = SpeedSettingsStore(context)
        settings = MutableStateFlow(store.load(SpeedPhrases.loadFrench()))
    }

    /** Modifie les réglages de vitesse, les enregistre et prévient le service et les écrans. */
    fun updateSpeedSettings(transform: (SpeedSettings) -> SpeedSettings) {
        val next = transform(settings.value)
        if (next == settings.value) return
        store.save(next)
        settings.value = next
    }

    internal fun updateVoice(status: VoiceStatus) {
        voiceStatus.value = status
    }

    internal fun updateSpeed(value: LiveSpeed) {
        live.value = value
    }
}
