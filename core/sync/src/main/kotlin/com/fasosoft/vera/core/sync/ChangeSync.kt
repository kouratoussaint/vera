package com.fasosoft.vera.core.sync

import java.util.UUID
import kotlinx.serialization.KSerializer

/** Protocole 4, côté téléphone : préparer un changement et l'envoyer sur une liaison établie. */
object ChangeSync {
    /** Premier protocole qui porte les changements. */
    const val VERSION_CHANGES = 4

    /**
     * Un changement prêt à partir. Garder le message tel quel (même [id]) pour le renvoyer jusqu'à un
     * état définitif. [basis] : empreinte de l'élément vu, d'après [ChangeCheck.basisItem] et la copie.
     */
    fun <T> change(
        kind: String,
        value: T,
        serializer: KSerializer<T>,
        createdAt: Long,
        basis: String? = null,
    ): SyncMessage.Change = SyncMessage.Change(
        UUID.randomUUID().toString(),
        kind,
        SyncHash.json.encodeToJsonElement(serializer, value),
        createdAt,
        basis,
    )

    /** Empreinte ([ChangeCheck.basisOf]), dans la copie du téléphone, de l'élément dont dépend [change]. */
    fun basis(change: SyncMessage.Change, copy: PhoneCopy): String? = ChangeCheck.basisItem(change)?.let { id ->
        SyncSections.ALL.firstNotNullOfOrNull { section -> copy.items(section).firstOrNull { it.id == id } }
    }?.let(ChangeCheck::basisOf)

    /** Envoie [change] et renvoie l'état donné par Vera. */
    fun phone(link: SecureLink, change: SyncMessage.Change): SyncMessage.Ack {
        if (link.protocol < VERSION_CHANGES) throw SyncException(SyncFailure.VERSION)
        link.send(change)
        return link.receive() as? SyncMessage.Ack ?: throw SyncException(SyncFailure.PROTOCOL)
    }
}
