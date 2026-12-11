package com.fasosoft.vera.device

import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.support.CanAir
import com.fasosoft.vera.core.support.CanChange
import com.fasosoft.vera.core.support.CanLog
import com.fasosoft.vera.support.DiagnosticLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Boîtier CAN de l'autoradio (v0.48), **en lecture seule** : Vera n'y envoie aucune commande.
 * Garde en mémoire les dernières valeurs du module CAN et les changements récents, pour l'écran
 * « Boîtier CAN » et son relevé ; rien n'est écrit sur l'autoradio.
 */
object CarCan {
    private val mutableValues = MutableStateFlow<Map<Int, Int>>(emptyMap())
    private val mutableChanges = MutableStateFlow<List<CanChange>>(emptyList())
    private var announced = false

    /** Dernières valeurs reçues (code → premier entier). */
    val values: StateFlow<Map<Int, Int>> = mutableValues.asStateFlow()

    /** Changements récents, du plus ancien au plus récent. */
    val changes: StateFlow<List<CanChange>> = mutableChanges.asStateFlow()

    fun watch(autoradio: Autoradio) {
        autoradio.listen { module, code, ints, _ ->
            if (module == Autoradio.CANBUS) received(code, ints?.firstOrNull())
        }
    }

    /** Type de boîtier annoncé par l'autoradio (réglage d'usine « Canbus »), s'il l'est. */
    fun canbusId(): Int? = values.value[CanAir.CANBUS_ID]

    fun clearChanges() {
        mutableChanges.value = emptyList()
    }

    private fun received(code: Int, value: Int?) {
        val before = mutableValues.value[code]
        if (value == before) return
        mutableValues.value = if (value == null) mutableValues.value - code else mutableValues.value + (code to value)
        if (code != CanAir.CANBUS_ID) {
            mutableChanges.value =
                CanLog.add(mutableChanges.value, CanChange(System.currentTimeMillis(), code, before, value))
        }
        if (!announced) {
            announced = true
            DiagnosticLog.info(Area.APP, "Boîtier CAN : premières valeurs reçues (module ${Autoradio.CANBUS})")
        }
        if (code == CanAir.CANBUS_ID) DiagnosticLog.info(Area.APP, "Boîtier CAN : type $value")
    }
}
