package com.fasosoft.vera.core.sync

import kotlinx.serialization.Serializable

/**
 * Côté téléphone (protocole 3) : la copie des données de Vera. Elle prépare la demande
 * ([pull]), applique ce que Vera envoie ([apply]) et vérifie à la fin que chaque section est
 * identique à celle de Vera. [save] et [load] la gardent entre deux liaisons (le téléphone choisit où).
 */
class PhoneCopy {
    @Serializable
    private data class Saved(val readAt: Long? = null, val sections: Map<String, List<SyncItem>> = emptyMap())

    private val sections = linkedMapOf<String, MutableMap<String, SyncItem>>()

    /** Heure de Vera (ms) des données copiées, ou rien avant la première copie complète. */
    var readAt: Long? = null
        private set

    /** Demande à envoyer à Vera ; [places] : le téléphone accepte les positions des trajets. */
    fun pull(places: Boolean = false) = SyncMessage.Pull(
        sections.mapValues { (_, items) -> items.mapValues { it.value.hash } },
        places,
    )

    /**
     * Applique un message de Vera. Renvoie `null` tant que l'envoi continue, puis, sur
     * [SyncMessage.Synced], la liste des sections qui diffèrent de Vera (vide : copie identique).
     */
    fun apply(message: SyncMessage): List<String>? = when (message) {
        is SyncMessage.Snapshot -> {
            if (message.part == 1) sections[message.section] = linkedMapOf()
            upsert(message.section, message.items)
            null
        }
        is SyncMessage.Delta -> {
            val section = sections.getOrPut(message.section) { linkedMapOf() }
            message.removed.forEach(section::remove)
            upsert(message.section, message.upserts)
            null
        }
        is SyncMessage.Synced -> message.digests.filter { (name, digest) -> digest(name) != digest }.keys.toList()
            .also { if (it.isEmpty()) readAt = message.readAt }
        else -> throw SyncException(SyncFailure.PROTOCOL)
    }

    fun items(section: String): List<SyncItem> = sections[section]?.values?.toList().orEmpty()

    fun digest(section: String): String = SyncHash.digest(items(section))

    fun save(): String = SyncHash.json.encodeToString(
        Saved.serializer(),
        Saved(
            readAt,
            sections.mapValues {
                it.value.values.toList()
            },
        ),
    )

    private fun upsert(section: String, items: List<SyncItem>) {
        val copy = sections.getOrPut(section) { linkedMapOf() }
        items.forEach { item ->
            if (!item.intact()) throw SyncException(SyncFailure.PROTOCOL)
            copy[item.id] = item
        }
    }

    companion object {
        /**
         * v0.75 (demande 1, lot M4) : copie complète des données de Vera, au format de [save], pour
         * l'entrée `vera-mobile/copie.json` des sauvegardes. **Jamais les positions** : une sauvegarde
         * peut vivre longtemps sur Google Drive. Le téléphone la relit avec [load].
         */
        fun full(data: VeraData, readAt: Long): String {
            val copy = PhoneCopy()
            data.sections(places = false).forEach { (name, items) -> copy.upsert(name, items) }
            copy.readAt = readAt
            return copy.save()
        }

        /** Copie gardée par [save] ; une copie illisible repart de zéro. */
        fun load(text: String?): PhoneCopy {
            val copy = PhoneCopy()
            val saved = text?.let { runCatching { SyncHash.json.decodeFromString(Saved.serializer(), it) }.getOrNull() }
            saved?.sections?.forEach { (name, items) ->
                copy.sections[name] =
                    items.associateByTo(linkedMapOf()) { it.id }
            }
            copy.readAt = saved?.readAt
            return copy
        }
    }
}
