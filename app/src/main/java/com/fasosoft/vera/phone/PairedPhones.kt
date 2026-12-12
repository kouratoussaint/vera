package com.fasosoft.vera.phone

import android.content.Context
import android.util.Base64
import androidx.core.content.edit
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.sync.PairingCode
import com.fasosoft.vera.support.DiagnosticLog
import com.fasosoft.vera.support.KeystoreWrap

/**
 * Un téléphone associé à Vera (ADR 0041). [name] reste vide tant que le conducteur n'a pas
 * confirmé le code à 6 chiffres : l'association est alors « en attente », et son QR code ne vaut
 * que jusqu'à [expiresAt] (secondes depuis 1970, protocole 2).
 */
data class PairedPhone(
    val pairId: String,
    val name: String?,
    val addedAt: Long,
    val lastSeenAt: Long,
    val connections: Int,
    val expiresAt: Long = 0,
) {
    val pending: Boolean get() = name == null
}

/**
 * Téléphones associés (v0.67, Vera Mobile M0 ; trois au plus depuis v0.69). Le secret de chaque
 * association est chiffré par une clé du coffre d'Android (comme la clé de sauvegarde) ; ce fichier
 * n'entre jamais dans les sauvegardes : une autre Vera restaurée devra associer le téléphone de nouveau.
 */
object PairedPhones {
    const val FILE = "vera_telephones"
    private const val IDS = "ids"
    private const val MAX_NAME = 40

    /** Un seul QR code en attente à la fois : le précédent ne sert plus. */
    fun create(context: Context, code: PairingCode) {
        list(context).filter { it.pending }.forEach { remove(context, it.pairId) }
        val wrapped = runCatching { KeystoreWrap.wrap(code.secret) }
            .onFailure { DiagnosticLog.warn(Area.TELEPHONE, "Coffre Android indisponible : secret gardé sans lui") }
            .getOrNull()
        val id = code.pairId
        prefs(context).edit {
            putStringSet(IDS, ids(context) + id)
            putString("$id.secret", encode(wrapped?.second ?: code.secret))
            putString("$id.iv", wrapped?.first?.let(::encode))
            putLong("$id.added", System.currentTimeMillis())
            putLong("$id.exp", code.expiresAt ?: 0)
        }
    }

    fun list(context: Context): List<PairedPhone> {
        val prefs = prefs(context)
        return ids(context).map { id ->
            PairedPhone(
                id,
                prefs.getString("$id.name", null),
                prefs.getLong("$id.added", 0),
                prefs.getLong("$id.seen", 0),
                prefs.getInt("$id.count", 0),
                prefs.getLong("$id.exp", 0),
            )
        }.sortedByDescending { it.addedAt }
    }

    fun any(context: Context) = ids(context).isNotEmpty()

    /** Secret d'une association, ou rien si elle est inconnue (retirée, jamais faite). */
    fun secret(context: Context, pairId: String): ByteArray? {
        val prefs = prefs(context)
        val stored = prefs.getString("$pairId.secret", null)?.takeIf { pairId in ids(context) }?.let(::decode)
        val iv = prefs.getString("$pairId.iv", null)?.let(::decode)
        return when {
            stored == null -> null
            iv == null -> stored
            else -> runCatching { KeystoreWrap.unwrap(iv, stored) }
                .onFailure { DiagnosticLog.error(Area.TELEPHONE, "Secret d'un téléphone illisible", it) }
                .getOrNull()
        }
    }

    /** Liaison réussie (et, à la première, association confirmée) : nom du téléphone, heure, nombre de liaisons. */
    fun seen(context: Context, pairId: String, name: String) {
        val prefs = prefs(context)
        prefs.edit {
            putString("$pairId.name", name.take(MAX_NAME).ifBlank { "Téléphone" })
            putLong("$pairId.seen", System.currentTimeMillis())
            putInt("$pairId.count", prefs.getInt("$pairId.count", 0) + 1)
        }
    }

    fun remove(context: Context, pairId: String) = prefs(context).edit {
        putStringSet(IDS, ids(context) - pairId)
        listOf("secret", "iv", "added", "name", "seen", "count", "exp").forEach { remove("$pairId.$it") }
    }

    private fun ids(context: Context): Set<String> = prefs(context).getStringSet(IDS, emptySet()).orEmpty().toSet()

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    private fun encode(bytes: ByteArray) = Base64.encodeToString(bytes, Base64.NO_WRAP)

    private fun decode(text: String) = Base64.decode(text, Base64.NO_WRAP)
}
