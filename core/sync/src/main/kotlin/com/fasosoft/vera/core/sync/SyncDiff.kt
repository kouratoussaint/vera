package com.fasosoft.vera.core.sync

/**
 * Côté Vera (protocole 3) : réponse à un [SyncMessage.Pull]. Pour chaque section, la section entière
 * si le téléphone n'en a rien, sinon seulement ce qui a changé ; les messages sont découpés pour
 * rester bien sous [SyncProtocol.MAX_FRAME]. Termine par [SyncMessage.Synced].
 */
object SyncDiff {
    /** Taille visée d'un message, en caractères de JSON. */
    const val BUDGET = 160_000
    private const val OVERHEAD = 64

    fun answer(current: Map<String, List<SyncItem>>, pull: SyncMessage.Pull, readAt: Long): List<SyncMessage> {
        val messages = mutableListOf<SyncMessage>()
        current.forEach { (section, items) ->
            val known = pull.known[section]
            if (known == null) {
                val parts = split(items)
                parts.forEachIndexed { index, part ->
                    messages += SyncMessage.Snapshot(section, readAt, part, index + 1, parts.size)
                }
            } else {
                messages += changes(section, items, known, readAt)
            }
        }
        messages += SyncMessage.Synced(readAt, current.mapValues { (_, items) -> SyncHash.digest(items) })
        return messages
    }

    private fun changes(section: String, items: List<SyncItem>, known: Map<String, String>, readAt: Long) = buildList {
        val upserts = items.filter { known[it.id] != it.hash }
        val ids = items.mapTo(HashSet()) { it.id }
        val removed = known.keys.filterNot { it in ids }
        if (upserts.isEmpty() && removed.isEmpty()) return@buildList
        val parts = split(upserts)
        parts.forEachIndexed { index, part ->
            // Les retraits partent avec la première partie
            val gone = if (index == 0) removed else emptyList()
            add(SyncMessage.Delta(section, readAt, part, gone, index + 1, parts.size))
        }
    }

    /** Parts d'au plus [BUDGET] caractères ; un élément plus gros part seul. Toujours au moins une part. */
    internal fun split(items: List<SyncItem>): List<List<SyncItem>> {
        val parts = mutableListOf<List<SyncItem>>()
        var part = mutableListOf<SyncItem>()
        var size = 0
        items.forEach { item ->
            val length = item.data.toString().length + item.id.length + OVERHEAD
            if (part.isNotEmpty() && size + length > BUDGET) {
                parts += part
                part = mutableListOf()
                size = 0
            }
            part += item
            size += length
        }
        if (part.isNotEmpty() || parts.isEmpty()) parts += part
        return parts
    }
}
