package com.fasosoft.vera.core.sync

import java.time.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer

/** Un changement reçu par Vera, son état et, une fois réglé, l'heure ([at], ms) et le motif d'un refus. */
@Serializable
data class ChangeEntry(
    val change: SyncMessage.Change,
    val receivedAt: Long,
    val state: String = ChangeStates.QUEUED,
    val reason: String? = null,
    val at: Long? = null,
    /** v0.80 : association du téléphone qui l'a envoyé (vide pour les changements d'avant). */
    val from: String? = null,
) {
    fun ack() = SyncMessage.Ack(listOf(change.id), state, reason, at)
}

/**
 * Côté Vera (protocole 4) : le registre des changements venus des téléphones. Un même identifiant
 * n'est enregistré qu'une fois (le renvoyer donne son état) ; les changements en attente sont
 * appliqués à l'arrêt, dans l'ordre où le téléphone les a faits. [save] et [load] le gardent.
 */
class ChangeBook {
    private val entries = linkedMapOf<String, ChangeEntry>()

    /** Reçu d'un téléphone : déjà connu → son état ; sinon vérifié, puis refusé ou mis en attente. */
    fun receive(change: SyncMessage.Change, now: Long, today: LocalDate, from: String? = null): SyncMessage.Ack {
        entries[change.id]?.let { return it.ack() }
        val reason = if (change.id.isBlank() ||
            change.id.length > MAX_ID
        ) {
            ChangeStates.INVALID
        } else {
            ChangeCheck.validate(change, today)
        }
        val entry = if (reason == null) {
            ChangeEntry(change, now, from = from)
        } else {
            ChangeEntry(change, now, ChangeStates.REJECTED, reason, now, from)
        }
        entries[change.id] = entry
        trim()
        return entry.ack()
    }

    /** En attente, du plus ancien (heure du téléphone) au plus récent. */
    fun pending(): List<ChangeEntry> = entries.values.filter {
        it.state == ChangeStates.QUEUED
    }.sortedBy { it.change.createdAt }

    /** Réglé : appliqué ([reason] nul) ou refusé à l'application (conflit, entretien inconnu…). */
    fun settle(id: String, reason: String?, at: Long) {
        val entry = entries[id]?.takeIf { it.state == ChangeStates.QUEUED } ?: return
        entries[id] =
            entry.copy(
                state = if (reason ==
                    null
                ) {
                    ChangeStates.APPLIED
                } else {
                    ChangeStates.REJECTED
                },
                reason = reason,
                at = at,
            )
    }

    /** v0.80 : téléphone retiré : ses changements en attente sont abandonnés ; renvoie leur nombre. */
    fun abandon(from: String, at: Long): Int {
        val dropped = entries.values.filter { it.state == ChangeStates.QUEUED && it.from == from }
        dropped.forEach { settle(it.change.id, ChangeStates.FORGOTTEN, at) }
        return dropped.size
    }

    fun ack(id: String): SyncMessage.Ack? = entries[id]?.ack()

    /** Les derniers reçus, du plus récent au plus ancien (panneau « Reçu des téléphones »). */
    fun recent(count: Int): List<ChangeEntry> = entries.values.sortedByDescending { it.receivedAt }.take(count)

    fun save(): String = SyncHash.json.encodeToString(ListSerializer(ChangeEntry.serializer()), entries.values.toList())

    /** Garde les [KEEP] derniers ; ceux en attente ne sont jamais oubliés. */
    private fun trim() {
        val extra = entries.size - KEEP
        if (extra <= 0) return
        entries.values.filter { it.state != ChangeStates.QUEUED }.sortedBy { it.receivedAt }.take(extra)
            .forEach { entries.remove(it.change.id) }
    }

    companion object {
        const val KEEP = 200
        private const val MAX_ID = 64

        /** Registre gardé par [save] ; illisible, il repart vide. */
        fun load(text: String?): ChangeBook {
            val book = ChangeBook()
            text?.let {
                runCatching { SyncHash.json.decodeFromString(ListSerializer(ChangeEntry.serializer()), it) }.getOrNull()
            }
                ?.forEach { book.entries[it.change.id] = it }
            return book
        }
    }
}
