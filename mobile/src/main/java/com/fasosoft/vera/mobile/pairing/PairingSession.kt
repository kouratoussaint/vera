package com.fasosoft.vera.mobile.pairing

import android.bluetooth.BluetoothSocket
import android.content.Context
import android.os.Build
import android.provider.Settings
import com.fasosoft.vera.core.sync.ChangeSync
import com.fasosoft.vera.core.sync.DataSync
import com.fasosoft.vera.core.sync.Handshake
import com.fasosoft.vera.core.sync.PairingCode
import com.fasosoft.vera.core.sync.PairingFlow
import com.fasosoft.vera.core.sync.PhoneCopy
import com.fasosoft.vera.core.sync.SecureLink
import com.fasosoft.vera.core.sync.SyncMessage
import com.fasosoft.vera.mobile.BuildConfig
import com.fasosoft.vera.mobile.VeraConnector
import java.io.IOException

/** Une liaison ouverte avec Vera : la prise Bluetooth, le canal chiffré, et ce que Vera a dit en premier. */
internal class OpenLink(private val socket: BluetoothSocket, val link: SecureLink, val welcome: SyncMessage.Welcome) {
    /** Fin polie (« bye »), puis la prise est fermée. */
    fun close() {
        link.close()
        abort()
    }

    /** Coupe tout de suite : une lecture en attente s'arrête avec une erreur. */
    fun abort() {
        runCatching { socket.close() }
    }
}

/**
 * Association et liaison avec Vera, protocole 2 (document commun du protocole, ADR 0042) : trouver
 * l'autoradio, ouvrir l'unique canal, poignée de main chiffrée. Pendant une association, Vera répond
 * « welcome » avec `pairing` : le téléphone affiche le code à 6 chiffres, puis [confirm] envoie
 * « confirm » et attend la réponse du conducteur. Tout est bloquant : à appeler hors du fil principal.
 */
internal class PairingSession(private val context: Context) {
    fun open(code: PairingCode): OpenLink {
        val connection = VeraConnector(context).connect(code)
        return try {
            val (link, welcome) = Handshake.connect(
                connection.socket.inputStream,
                connection.socket.outputStream,
                code.credentials(),
                SyncMessage.Auth(phoneName(context), BuildConfig.VERSION_NAME),
            )
            OpenLink(connection.socket, link, welcome)
        } catch (error: IOException) {
            runCatching { connection.socket.close() }
            throw error
        }
    }

    /** Le code est le même sur les deux écrans : Vera demande au conducteur, puis répond. */
    fun confirm(open: OpenLink) {
        try {
            PairingFlow.phone(open.link)
        } finally {
            open.close()
        }
    }

    /**
     * Liaison, envoi des changements en attente ([outgoing], protocole 4), puis copie des données
     * (protocole 3) dans [copy] : `pull`, `snapshot`/`delta` jusqu'à `synced`. Si la copie diffère
     * encore de Vera, une seconde demande la corrige.
     */
    fun sync(code: PairingCode, copy: PhoneCopy, places: Boolean, outgoing: List<SyncMessage.Change>): SyncOutcome =
        try {
            val open = open(code)
            try {
                // Protocole 4 : les changements d'abord (Vera les note ou les applique), puis la copie à jour
                val acks = outgoing.map { ChangeSync.phone(open.link, it) }
                var result = DataSync.phone(open.link, copy, places)
                if (!result.identical) result = DataSync.phone(open.link, copy, places)
                SyncOutcome(null, result.received + result.removed > 0, acks)
            } finally {
                open.close()
            }
        } catch (error: IOException) {
            SyncOutcome(Problem.of(error), changed = false)
        }
}

/**
 * Bilan d'une synchronisation : [problem] si elle a échoué, [changed] si des données sont arrivées,
 * [acks] : l'état donné par Vera à chaque changement envoyé.
 */
internal data class SyncOutcome(
    val problem: Problem?,
    val changed: Boolean,
    val acks: List<SyncMessage.Ack> = emptyList(),
    val applied: Int = 0,
)

/** Nom du téléphone, montré dans la liste des téléphones de Vera. */
internal fun phoneName(context: Context): String =
    Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME) ?: Build.MODEL
