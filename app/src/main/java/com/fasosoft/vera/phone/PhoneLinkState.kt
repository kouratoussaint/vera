package com.fasosoft.vera.phone

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** État de la liaison avec Vera Mobile depuis le démarrage de Vera (en mémoire seulement). */
data class PhoneLinkStatus(
    val listening: Boolean = false,
    val bluetoothOff: Boolean = false,
    val accepted: Int = 0,
    val refused: Int = 0,
    val active: Int = 0,
    val lastReport: String? = null,
    /** v0.70 : dernière copie des données vers un téléphone (heure, ms). */
    val lastSync: Long? = null,
)

/** v0.67 : ce que l'écran « Téléphones associés » montre de la liaison. */
object PhoneLinkState {
    private val state = MutableStateFlow(PhoneLinkStatus())
    val status: StateFlow<PhoneLinkStatus> = state.asStateFlow()

    internal fun update(transform: (PhoneLinkStatus) -> PhoneLinkStatus) = state.update(transform)
}
