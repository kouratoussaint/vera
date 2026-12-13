package com.fasosoft.vera.mobile.changes

import android.content.Context
import android.util.AtomicFile
import androidx.annotation.VisibleForTesting
import com.fasosoft.vera.core.sync.ChangeStates
import com.fasosoft.vera.core.sync.SyncMessage
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

/**
 * La file des changements faits sur le téléphone (lot M2, protocole 4), gardée dans un fichier privé.
 * Chaque changement garde son message (même identifiant) jusqu'à un état définitif : renvoyé à chaque
 * liaison tant qu'il est en attente. Appliqué, il quitte la file ; refusé, il y reste jusqu'à ce que
 * le conducteur l'efface.
 */
internal object ChangeQueue {
    private const val FILE = "changements.json"
    private var cached: List<PendingChange>? = null

    @Synchronized
    fun all(context: Context): List<PendingChange> = cached ?: read(context).also { cached = it }

    fun open(context: Context): List<PendingChange> = all(context).filter { it.open }

    fun rejected(context: Context): List<PendingChange> = all(context).filter { it.rejected }

    @Synchronized
    fun add(context: Context, pending: PendingChange) = write(context, all(context) + pending)

    /** États reçus de Vera ; renvoie le nombre de changements tout juste appliqués. */
    @Synchronized
    fun settle(context: Context, acks: List<SyncMessage.Ack>): Int {
        val before = all(context)
        val after = before.map { pending -> acks.fold(pending) { item, ack -> item.with(ack) } }
        val applied = after.count { it.state == ChangeStates.APPLIED }
        write(context, after.filter { it.state != ChangeStates.APPLIED })
        return applied
    }

    @Synchronized
    fun clearRejected(context: Context) = write(context, all(context).filterNot { it.rejected })

    @Synchronized
    fun clear(context: Context) {
        AtomicFile(File(context.filesDir, FILE)).delete()
        cached = emptyList()
    }

    @VisibleForTesting
    fun reset() {
        cached = null
    }

    private fun write(context: Context, items: List<PendingChange>) {
        val file = AtomicFile(File(context.filesDir, FILE))
        val out = file.startWrite()
        out.write(ChangeJson.encode(items).toByteArray(Charsets.UTF_8))
        file.finishWrite(out)
        cached = items
    }

    private fun read(context: Context): List<PendingChange> = runCatching {
        ChangeJson.decode(String(AtomicFile(File(context.filesDir, FILE)).readFully(), Charsets.UTF_8))
    }.getOrDefault(emptyList())
}

/** La file en JSON : chaque changement garde son message tel quel (même identifiant). */
internal object ChangeJson {
    fun encode(items: List<PendingChange>): String {
        val array = JSONArray()
        items.forEach { item ->
            array.put(
                JSONObject()
                    .put("message", String(SyncMessage.encode(item.change), Charsets.UTF_8))
                    .put("label", item.label)
                    .put("state", item.state ?: JSONObject.NULL)
                    .put("reason", item.reason ?: JSONObject.NULL)
                    .put("at", item.at ?: JSONObject.NULL),
            )
        }
        return array.toString()
    }

    fun decode(text: String): List<PendingChange> {
        val array = JSONArray(text)
        return (0 until array.length()).mapNotNull { index -> item(array.getJSONObject(index)) }
    }

    private fun item(json: JSONObject): PendingChange? {
        val change = SyncMessage.decode(json.getString("message").toByteArray(Charsets.UTF_8)) as? SyncMessage.Change
        return change?.let {
            PendingChange(it, json.getString("label"), text(json, "state"), text(json, "reason"), long(json, "at"))
        }
    }

    private fun text(json: JSONObject, key: String): String? = if (json.isNull(key)) null else json.optString(key)

    private fun long(json: JSONObject, key: String): Long? = if (json.isNull(key)) null else json.optLong(key)
}
