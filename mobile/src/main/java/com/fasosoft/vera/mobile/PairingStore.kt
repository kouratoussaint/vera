package com.fasosoft.vera.mobile

import android.content.Context
import android.util.Base64
import androidx.core.content.edit
import com.fasosoft.vera.core.sync.PairingCode

/**
 * La Vera associée (une seule pour l'instant) : ce que disait son QR code, le secret chiffré par le
 * coffre d'Android, et l'adresse Bluetooth trouvée à la première liaison si le QR ne la donnait pas.
 */
internal object PairingStore {
    private const val FILE = "vera_mobile_association"

    fun save(context: Context, code: PairingCode) {
        val (iv, wrapped) = KeyBox.wrap(code.secret)
        prefs(context).edit {
            clear()
            putString("id", code.pairId)
            putString("secret", encode(wrapped))
            putString("iv", encode(iv))
            putString("name", code.veraName)
            putString("address", code.address)
            putString("btName", code.bluetoothName)
        }
    }

    fun load(context: Context): PairingCode? {
        val prefs = prefs(context)
        val id = prefs.getString("id", null)
        val secret = id?.let {
            runCatching {
                KeyBox.unwrap(
                    decode(prefs.getString("iv", "").orEmpty()),
                    decode(prefs.getString("secret", "").orEmpty()),
                )
            }.getOrNull()
        }
        return if (id != null && secret != null) {
            PairingCode(
                id,
                secret,
                prefs.getString("name", null) ?: "Vera",
                prefs.getString("address", null) ?: prefs.getString("found", null),
                prefs.getString("btName", null),
            )
        } else {
            null
        }
    }

    /** Adresse de l'autoradio trouvée en cherchant son nom : plus besoin de chercher ensuite. */
    fun found(context: Context, address: String) = prefs(context).edit { putString("found", address) }

    /** Canal qui a marché la dernière fois (essayé en premier ensuite). */
    fun lastChannel(context: Context): String? = prefs(context).getString("channel", null)

    fun channelWorked(context: Context, channel: String) = prefs(context).edit { putString("channel", channel) }

    fun forget(context: Context) = prefs(context).edit { clear() }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    private fun encode(bytes: ByteArray) = Base64.encodeToString(bytes, Base64.NO_WRAP)

    private fun decode(text: String) = Base64.decode(text, Base64.NO_WRAP)
}
