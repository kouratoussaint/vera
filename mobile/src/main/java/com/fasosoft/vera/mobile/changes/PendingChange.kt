package com.fasosoft.vera.mobile.changes

import com.fasosoft.vera.core.sync.ChangeCheck
import com.fasosoft.vera.core.sync.ChangeKinds
import com.fasosoft.vera.core.sync.ChangeStates
import com.fasosoft.vera.core.sync.SettingChange
import com.fasosoft.vera.core.sync.SyncMessage
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.JsonElement

/**
 * Un changement fait sur le téléphone (protocole 4) et ce que Vera en a dit. [label] le décrit en
 * mots (« un plein », « le seuil Route »). [state] est vide tant que Vera ne l'a pas reçu.
 */
internal data class PendingChange(
    val change: SyncMessage.Change,
    val label: String,
    val state: String? = null,
    val reason: String? = null,
    val at: Long? = null,
) {
    /** Pas encore définitif : à renvoyer à chaque liaison. */
    val open: Boolean get() = state == null || state == ChangeStates.QUEUED

    val rejected: Boolean get() = state == ChangeStates.REJECTED

    /** L'état donné par Vera, s'il concerne ce changement. */
    fun with(ack: SyncMessage.Ack): PendingChange =
        if (change.id in ack.ids) copy(state = ack.state, reason = ack.reason, at = ack.at) else this
}

/** Les changements en mots, pour le bandeau « en attente » (maquette MobileReglages) et les refus. */
internal object ChangeWords {
    /** « 2 changements en attente » ; null s'il n'y en a pas. */
    fun count(open: List<PendingChange>): String? = when (open.size) {
        0 -> null
        1 -> "1 changement en attente"
        else -> "${open.size} changements en attente"
    }

    /** « un plein et le seuil Route. Vera les appliquera à l'arrêt. » */
    fun detail(open: List<PendingChange>): String {
        val labels = open.map { it.label }.distinct()
        val list = when (labels.size) {
            0 -> ""
            1 -> labels[0]
            else -> labels.dropLast(1).joinToString(", ") + " et " + labels.last()
        }
        val waiting = open.any { it.state == ChangeStates.QUEUED }
        val tail = when {
            waiting && open.size == 1 -> "Vera l’appliquera à l’arrêt."
            waiting -> "Vera les appliquera à l’arrêt."
            open.size == 1 -> "Il partira à la prochaine liaison."
            else -> "Ils partiront à la prochaine liaison."
        }
        return "$list. $tail"
    }

    /** Motif d'un refus de Vera, en mots. */
    fun reason(reason: String?): String = when (reason) {
        ChangeStates.CONFLICT -> "déjà noté, ou changé sur Vera entre-temps"
        ChangeStates.INVALID -> "valeurs refusées par Vera"
        ChangeStates.UNKNOWN -> "inconnu de Vera"
        ChangeStates.FORBIDDEN -> "réglage non autorisé"
        else -> "refusé par Vera"
    }
}

/** Les changements de la file d'un type donné, avec leur contenu lu (pour les montrer « en attente »). */
internal object Pending {
    fun <T> of(list: List<PendingChange>, kind: String, serializer: KSerializer<T>): List<Pair<PendingChange, T>> =
        list.filter { it.change.kind == kind && it.open }
            .mapNotNull { pending ->
                runCatching { pending to ChangeCheck.read(pending.change, serializer) }.getOrNull()
            }

    /** Réglages en attente : la dernière valeur demandée pour chaque clé. */
    fun settings(list: List<PendingChange>): Map<String, JsonElement> =
        of(list, ChangeKinds.SETTING, SettingChange.serializer())
            .sortedBy { it.first.change.createdAt }
            .associate { (_, setting) -> setting.key to setting.value }
}

/** Accords en nombre des messages. */
internal object Plurals {
    /** « Vera a appliqué 1 changement », « … 3 changements ». */
    fun applied(count: Int): String =
        if (count == 1) "Vera a appliqué 1 changement" else "Vera a appliqué $count changements"
}
