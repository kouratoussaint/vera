package com.fasosoft.vera.support

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.support.BackupKey
import java.security.KeyStore
import java.time.Instant
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Clé des sauvegardes automatiques (F30). Le mot de passe n'est jamais gardé : seule la clé qui
 * en dérive l'est, elle-même chiffrée par une clé du coffre d'Android (Keystore) qui ne quitte
 * pas l'appareil. Ce fichier n'est jamais sauvegardé.
 */
object BackupKeys {
    const val FILE = "vera_backup"
    private const val KEY = "key"
    private const val IV = "iv"
    private const val WRAPPED = "wrapped"
    private const val SALT = "salt"
    private const val ITERATIONS = "iterations"
    private const val LAST_AT = "last_at"
    private const val LAST_PLACE = "last_place"

    fun save(context: Context, key: BackupKey) {
        val wrapped = runCatching { KeystoreWrap.wrap(key.key) }
            .onFailure { DiagnosticLog.warn(Area.APP, "Coffre Android indisponible : clé gardée sans lui") }
            .getOrNull()
        prefs(context).edit {
            putString(KEY, encode(wrapped?.second ?: key.key))
            putString(IV, wrapped?.first?.let(::encode))
            putBoolean(WRAPPED, wrapped != null)
            putString(SALT, encode(key.salt))
            putInt(ITERATIONS, key.iterations)
        }
    }

    fun load(context: Context): BackupKey? {
        val prefs = prefs(context)
        val stored = prefs.getString(KEY, null)?.let(::decode)
        val salt = prefs.getString(SALT, null)?.let(::decode)
        if (stored == null || salt == null) return null
        val key = if (prefs.getBoolean(WRAPPED, false)) {
            prefs.getString(IV, null)?.let(::decode)?.let { iv ->
                runCatching { KeystoreWrap.unwrap(iv, stored) }
                    .onFailure { DiagnosticLog.error(Area.APP, "Clé de sauvegarde illisible", it) }
                    .getOrNull()
            }
        } else {
            stored
        }
        return key?.let { BackupKey(it, salt, prefs.getInt(ITERATIONS, 0)) }
    }

    fun isSet(context: Context) = prefs(context).contains(KEY)

    fun clear(context: Context) = prefs(context).edit {
        remove(KEY)
        remove(IV)
        remove(WRAPPED)
        remove(SALT)
        remove(ITERATIONS)
    }

    /** Dernière sauvegarde réussie et l'endroit (« carte SD », nom du fichier choisi…). */
    fun markDone(context: Context, place: String) = prefs(context).edit {
        putLong(LAST_AT, System.currentTimeMillis())
        putString(LAST_PLACE, place)
    }

    fun last(context: Context): Pair<Instant, String>? {
        val prefs = prefs(context)
        val at = prefs.getLong(LAST_AT, 0L).takeIf { it > 0 } ?: return null
        return Instant.ofEpochMilli(at) to prefs.getString(LAST_PLACE, "").orEmpty()
    }

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    private fun encode(bytes: ByteArray) = Base64.encodeToString(bytes, Base64.NO_WRAP)

    private fun decode(text: String) = Base64.decode(text, Base64.NO_WRAP)
}

/** Clé AES du coffre d'Android : elle ne sort jamais de l'appareil, même pour Vera. */
internal object KeystoreWrap {
    private const val ALIAS = "vera_backup_wrap"
    private const val KEY_BITS = 256
    private const val TAG_BITS = 128

    fun wrap(plain: ByteArray): Pair<ByteArray, ByteArray> {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, wrappingKey())
        return cipher.iv to cipher.doFinal(plain)
    }

    fun unwrap(iv: ByteArray, wrapped: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, wrappingKey(), GCMParameterSpec(TAG_BITS, iv))
        return cipher.doFinal(wrapped)
    }

    private fun wrappingKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(KEY_BITS)
                .build(),
        )
        return generator.generateKey()
    }
}
