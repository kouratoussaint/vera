package com.fasosoft.vera.core.sync

/**
 * Côté Vera, une fois la liaison acceptée : répond aux mesures, reçoit le compte rendu, jusqu'à « bye ».
 * Protocole 3 : [onPull] répond à une demande de données (voir [SyncDiff]).
 */
object LinkResponder {
    /** Messages traités au plus par séance (un téléphone ne peut pas occuper Vera sans fin). */
    const val MAX_MESSAGES = 500
    const val MAX_REPORT = 600

    /** Renvoie le nombre de messages traités ; s'arrête sur « bye » ou quand la liaison tombe. */
    fun serve(link: SecureLink, onReport: (String) -> Unit): Int = serve(link, onReport, null)

    fun serve(link: SecureLink, onReport: (String) -> Unit, onPull: ((SyncMessage.Pull) -> List<SyncMessage>)?): Int =
        serve(link, onReport, onPull, null)

    /** Protocole 4 : [onChange] reçoit un changement du téléphone et renvoie son état. */
    fun serve(
        link: SecureLink,
        onReport: (String) -> Unit,
        onPull: ((SyncMessage.Pull) -> List<SyncMessage>)?,
        onChange: ((SyncMessage.Change) -> SyncMessage.Ack)?,
    ): Int {
        var handled = 0
        var open = true
        while (open && handled < MAX_MESSAGES) {
            val message = next(link)
            if (message != null) handled++
            open = when (message) {
                is SyncMessage.Ping -> link.send(SyncMessage.Pong(message.seq, message.payload)).let { true }
                is SyncMessage.Report -> onReport(message.text.take(MAX_REPORT)).let { true }
                is SyncMessage.Pull -> answer(link, message, onPull).let { true }
                is SyncMessage.Change -> link.send(changed(link, message, onChange)).let { true }
                SyncMessage.Bye, null -> false
                else -> throw SyncException(SyncFailure.PROTOCOL)
            }
        }
        return handled
    }

    private fun answer(link: SecureLink, pull: SyncMessage.Pull, onPull: ((SyncMessage.Pull) -> List<SyncMessage>)?) {
        if (onPull == null || link.protocol < DataSync.VERSION_DATA) throw SyncException(SyncFailure.PROTOCOL)
        onPull(pull).forEach(link::send)
    }

    private fun changed(
        link: SecureLink,
        change: SyncMessage.Change,
        onChange: ((SyncMessage.Change) -> SyncMessage.Ack)?,
    ): SyncMessage.Ack {
        if (onChange == null || link.protocol < ChangeSync.VERSION_CHANGES) throw SyncException(SyncFailure.PROTOCOL)
        return onChange(change)
    }

    /** Message suivant, ou rien si le téléphone a fermé la liaison. */
    private fun next(link: SecureLink): SyncMessage? = try {
        link.receive()
    } catch (error: SyncException) {
        if (error.reason == SyncFailure.CLOSED) null else throw error
    }
}
