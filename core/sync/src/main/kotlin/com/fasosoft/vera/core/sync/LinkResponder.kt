package com.fasosoft.vera.core.sync

/**
 * Ce que Vera sait répondre sur une liaison : compte rendu d'essai, données (protocole 3, [onPull]),
 * changements (protocole 4, [onChange]), sauvegarde (protocole 5, [onBackup] et [receiver]),
 * retrait de l'association demandé par le téléphone (protocole 6, [onForget]).
 */
class LinkHandlers(
    val onReport: (String) -> Unit = {},
    val onPull: ((SyncMessage.Pull) -> List<SyncMessage>)? = null,
    val onChange: ((SyncMessage.Change) -> SyncMessage.Ack)? = null,
    val onBackup: ((SyncMessage.BackupPull) -> Sequence<SyncMessage>)? = null,
    val receiver: BackupReceiver? = null,
    val onForget: (() -> Boolean)? = null,
)

/**
 * Côté Vera, une fois la liaison acceptée : répond aux mesures, reçoit le compte rendu, jusqu'à « bye ».
 * Une demande d'une version que la séance ne parle pas, ou sans réponse prévue, coupe la liaison.
 */
object LinkResponder {
    /** Messages traités au plus par séance (un téléphone ne peut pas occuper Vera sans fin). */
    const val MAX_MESSAGES = 1_500
    const val MAX_REPORT = 600

    /** Renvoie le nombre de messages traités ; s'arrête sur « bye » ou quand la liaison tombe. */
    fun serve(link: SecureLink, onReport: (String) -> Unit): Int = serve(link, LinkHandlers(onReport))

    fun serve(link: SecureLink, onReport: (String) -> Unit, onPull: ((SyncMessage.Pull) -> List<SyncMessage>)?): Int =
        serve(link, LinkHandlers(onReport, onPull))

    fun serve(
        link: SecureLink,
        onReport: (String) -> Unit,
        onPull: ((SyncMessage.Pull) -> List<SyncMessage>)?,
        onChange: ((SyncMessage.Change) -> SyncMessage.Ack)?,
    ): Int = serve(link, LinkHandlers(onReport, onPull, onChange))

    fun serve(link: SecureLink, handlers: LinkHandlers): Int {
        var handled = 0
        var open = true
        while (open && handled < MAX_MESSAGES) {
            val message = next(link)
            if (message != null) handled++
            open = when (message) {
                is SyncMessage.Ping -> link.send(SyncMessage.Pong(message.seq, message.payload)).let { true }
                is SyncMessage.Report -> handlers.onReport(message.text.take(MAX_REPORT)).let { true }
                SyncMessage.Bye, null -> false
                SyncMessage.Forget -> forget(link, handlers).let { false }
                else -> answer(link, message, handlers).let { true }
            }
        }
        return handled
    }

    private fun answer(link: SecureLink, message: SyncMessage, handlers: LinkHandlers) {
        val replies: Sequence<SyncMessage>? = when (message) {
            is SyncMessage.Pull -> handlers.onPull.takeIf { link.protocol >= DataSync.VERSION_DATA }
                ?.invoke(message)?.asSequence()
            is SyncMessage.Change -> handlers.onChange.takeIf { link.protocol >= ChangeSync.VERSION_CHANGES }
                ?.invoke(message)?.let { sequenceOf(it) }
            is SyncMessage.BackupPull -> handlers.onBackup.takeIf { link.protocol >= BackupSync.VERSION_BACKUP }
                ?.invoke(message)
            is SyncMessage.BackupPush -> handlers.receiver.takeIf { link.protocol >= BackupSync.VERSION_BACKUP }
                ?.push(message)?.let { sequenceOf(it) }
            is SyncMessage.Chunk -> handlers.receiver?.let { receiver ->
                sequenceOf(receiver.chunk(message)).filterNotNull()
            }
            else -> null
        }
        (replies ?: throw SyncException(SyncFailure.PROTOCOL)).forEach(link::send)
    }

    /** Protocole 6 : retire l'association, répond, puis la liaison se ferme. */
    private fun forget(link: SecureLink, handlers: LinkHandlers) {
        val forget = handlers.onForget.takeIf { link.protocol >= ForgetSync.VERSION_FORGET }
            ?: throw SyncException(SyncFailure.PROTOCOL)
        link.send(SyncMessage.Forgotten(forget()))
    }

    /** Message suivant, ou rien si le téléphone a fermé la liaison. */
    private fun next(link: SecureLink): SyncMessage? = try {
        link.receive()
    } catch (error: SyncException) {
        if (error.reason == SyncFailure.CLOSED) null else throw error
    }
}
