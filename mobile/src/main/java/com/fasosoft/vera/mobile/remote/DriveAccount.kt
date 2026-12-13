package com.fasosoft.vera.mobile.remote

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import androidx.core.content.edit
import com.fasosoft.vera.mobile.KeyBox

/**
 * Le compte Google relié sur le téléphone (lot M4) : jeton de renouvellement et, si le conducteur
 * le veut, mot de passe de sauvegarde ; les deux chiffrés par le coffre d'Android. Le jeton d'accès
 * (une heure) reste en mémoire.
 */
internal object DriveAccount {
    private const val PREFS = "vera_mobile_drive"
    private const val REFRESH = "renouvellement"
    private const val PASSWORD = "mot_de_passe"

    @Volatile
    var accessToken: String? = null
        private set

    @Volatile
    private var expiresAt = 0L

    fun linked(context: Context): Boolean = prefs(context).contains(REFRESH)

    fun refreshToken(context: Context): String? = SecretPrefs.read(prefs(context), REFRESH)

    fun token(now: Long): String? = accessToken?.takeIf { now < expiresAt }

    fun granted(context: Context, access: String, refresh: String?, seconds: Int, now: Long) {
        accessToken = access
        expiresAt = now + seconds * MS - MARGIN_MS
        refresh?.let { SecretPrefs.keep(prefs(context), REFRESH, it) }
    }

    fun password(context: Context): CharArray? = SecretPrefs.read(prefs(context), PASSWORD)?.toCharArray()

    fun rememberPassword(context: Context, password: CharArray) =
        SecretPrefs.keep(prefs(context), PASSWORD, String(password))

    fun forgetPassword(context: Context) = prefs(context).edit { remove(PASSWORD) }

    fun unlink(context: Context) {
        accessToken = null
        expiresAt = 0L
        prefs(context).edit { clear() }
        DriveHistory.clear(context)
    }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private const val MS = 1000L
    private const val MARGIN_MS = 60_000L
}

/** Textes gardés chiffrés par le coffre d'Android ([KeyBox]) dans des préférences. */
internal object SecretPrefs {
    fun keep(prefs: SharedPreferences, key: String, value: String) {
        val (iv, wrapped) = KeyBox.wrap(value.toByteArray(Charsets.UTF_8))
        prefs.edit { putString(key, encode(iv) + ":" + encode(wrapped)) }
    }

    fun read(prefs: SharedPreferences, key: String): String? = prefs.getString(key, null)?.let { text ->
        runCatching {
            val (iv, wrapped) = text.split(':').map { Base64.decode(it, Base64.NO_WRAP) }
            String(KeyBox.unwrap(iv, wrapped), Charsets.UTF_8)
        }.getOrNull()
    }

    private fun encode(bytes: ByteArray) = Base64.encodeToString(bytes, Base64.NO_WRAP)
}

/** Dernière sauvegarde lue sur Drive : son nom et l'heure de la lecture. */
internal object DriveHistory {
    private const val PREFS = "vera_mobile_drive_lu"
    private const val READ_AT = "lu"
    private const val FILE = "fichier"

    fun read(context: Context, name: String, at: Long) = prefs(context).edit {
        putString(FILE, name)
        putLong(READ_AT, at)
    }

    fun last(context: Context): Pair<String, Long>? = prefs(context).let { prefs ->
        prefs.getString(FILE, null)?.let { it to prefs.getLong(READ_AT, 0L) }
    }

    fun clear(context: Context) = prefs(context).edit { clear() }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
