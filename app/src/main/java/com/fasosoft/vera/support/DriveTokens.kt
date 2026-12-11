package com.fasosoft.vera.support

import android.content.Context
import android.util.Base64
import androidx.core.content.edit
import java.time.Instant

/**
 * Liaison Google Drive (v0.47) : le jeton de renouvellement, chiffré par la clé du coffre
 * d'Android ([KeystoreWrap]) ; il ne quitte jamais l'autoradio et n'entre ni dans les sauvegardes
 * ni dans le journal. Garde aussi l'heure du dernier envoi.
 */
object DriveTokens {
    const val FILE = "vera_drive"
    private const val IV = "iv"
    private const val TOKEN = "refresh"
    private const val LAST = "last_upload"

    fun connected(context: Context): Boolean = prefs(context).contains(TOKEN)

    fun save(context: Context, refreshToken: String) {
        val (iv, wrapped) = KeystoreWrap.wrap(refreshToken.toByteArray())
        prefs(context).edit {
            putString(IV, encode(iv))
            putString(TOKEN, encode(wrapped))
        }
    }

    fun refreshToken(context: Context): String? = runCatching {
        val prefs = prefs(context)
        val iv = prefs.getString(IV, null) ?: return null
        val wrapped = prefs.getString(TOKEN, null) ?: return null
        String(KeystoreWrap.unwrap(decode(iv), decode(wrapped)))
    }.getOrNull()

    fun clear(context: Context) = prefs(context).edit { clear() }

    fun markUploaded(context: Context) = prefs(context).edit { putLong(LAST, System.currentTimeMillis()) }

    fun lastUpload(context: Context): Instant? =
        prefs(context).getLong(LAST, 0L).takeIf { it > 0 }?.let(Instant::ofEpochMilli)

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    private fun encode(bytes: ByteArray) = Base64.encodeToString(bytes, Base64.NO_WRAP)

    private fun decode(text: String) = Base64.decode(text, Base64.NO_WRAP)
}
