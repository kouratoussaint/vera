package com.fasosoft.vera.core.sync

/** Bilan d'une copie : sections reçues, éléments reçus ou retirés, et sections qui diffèrent encore. */
data class SyncResult(val sections: Int, val received: Int, val removed: Int, val different: List<String>) {
    val identical: Boolean get() = different.isEmpty()
}

/**
 * Protocole 3, côté téléphone : une copie des données de Vera sur une liaison établie. Il faut que
 * les deux côtés parlent le protocole 3 ([SecureLink.protocol]).
 */
object DataSync {
    /** Messages au plus pour une copie (un trajet avec ses positions peut demander sa propre part). */
    const val MAX_MESSAGES = 400

    fun phone(link: SecureLink, copy: PhoneCopy, places: Boolean = false): SyncResult {
        if (link.protocol < VERSION_DATA) throw SyncException(SyncFailure.VERSION)
        link.send(copy.pull(places))
        val touched = HashSet<String>()
        var received = 0
        var removed = 0
        repeat(MAX_MESSAGES) {
            val message = link.receive()
            when (message) {
                is SyncMessage.Snapshot -> received += message.items.size.also { touched += message.section }
                is SyncMessage.Delta -> {
                    received += message.upserts.size
                    removed += message.removed.size
                    touched += message.section
                }
                else -> Unit
            }
            copy.apply(message)?.let { return SyncResult(touched.size, received, removed, it) }
        }
        throw SyncException(SyncFailure.TOO_LARGE)
    }

    /** Premier protocole qui porte les données. */
    const val VERSION_DATA = 3
}
