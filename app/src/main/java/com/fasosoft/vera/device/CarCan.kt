package com.fasosoft.vera.device

import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.support.CanAir
import com.fasosoft.vera.core.support.CanChange
import com.fasosoft.vera.core.support.CanCounterStats
import com.fasosoft.vera.core.support.CanCounters
import com.fasosoft.vera.core.support.CanLog
import com.fasosoft.vera.support.DiagnosticLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Boîtier CAN de l'autoradio (v0.48), **en lecture seule** : Vera n'y envoie aucune commande.
 * Garde en mémoire les dernières valeurs du module CAN et les changements récents, pour l'écran
 * « Boîtier CAN », son relevé et l'état de la clim dit à la voix (v0.52) ; rien n'est écrit sur
 * l'autoradio. Les codes qui comptent en boucle (v0.52, [CanCounters]) ne sont pas notés.
 */
object CarCan {
    private val mutableValues = MutableStateFlow<Map<Int, Int>>(emptyMap())
    private val mutableChanges = MutableStateFlow<List<CanChange>>(emptyList())
    private var stats = emptyMap<Int, CanCounterStats>()
    private var counterCodes = emptySet<Int>()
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

    /** v0.52 : codes reconnus comme compteurs, dont les changements ne sont pas notés. */
    fun counters(): Set<Int> = counterCodes

    fun clearChanges() {
        mutableChanges.value = emptyList()
    }

    @Synchronized
    private fun received(code: Int, value: Int?) {
        val before = mutableValues.value[code]
        if (value == before) return
        mutableValues.value = if (value == null) mutableValues.value - code else mutableValues.value + (code to value)
        if (code != CanAir.CANBUS_ID) note(CanChange(System.currentTimeMillis(), code, before, value))
        if (!announced) {
            announced = true
            DiagnosticLog.info(Area.APP, "Boîtier CAN : premières valeurs reçues (module ${Autoradio.CANBUS})")
        }
        if (code == CanAir.CANBUS_ID) DiagnosticLog.info(Area.APP, "Boîtier CAN : type $value")
    }

    private fun note(change: CanChange) {
        val code = change.code
        if (code in counterCodes) return
        val next = CanCounters.next(stats[code] ?: CanCounterStats(), change)
        stats = stats + (code to next)
        if (next.isCounter) {
            counterCodes = counterCodes + code
            mutableChanges.value = mutableChanges.value.filterNot { it.code == code }
            DiagnosticLog.info(Area.APP, "Boîtier CAN : code $code ignoré dans le relevé (compteur)")
        } else {
            mutableChanges.value = CanLog.add(mutableChanges.value, change)
        }
    }
}
