package com.fasosoft.vera.mobile.data

import android.content.Context
import android.util.Base64
import com.fasosoft.vera.mobile.remote.SecretPrefs
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Dev Vera Mobile, Vera Mobile 0.15 : la copie des données de Vera (`copie_vera.json`) chiffrée sur
 * le téléphone. Une clé AES-256 propre à la copie, tirée au hasard, est gardée chiffrée par la clé
 * du coffre d'Android ([com.fasosoft.vera.mobile.KeyBox], par [SecretPrefs]) ; le fichier est chiffré
 * avec elle en AES-GCM (rapide même pour plusieurs Mo de trajets). Fichier : « VMC1 », 12 octets
 * d'IV, puis le chiffré.
 *
 * Un ancien fichier en clair (avant 0.15) se lit encore et est chiffré à la synchronisation suivante.
 * Sans coffre (essais sur ordinateur), la copie reste en clair plutôt que perdue. Une copie qu'on
 * ne peut plus déchiffrer est traitée comme vide : la prochaine synchronisation la refait.
 */
internal object CopyCipher {
    private val MAGIC = "VMC1".toByteArray(Charsets.US_ASCII)
    private const val PREFS = "vera_mobile_copie_cle"
    private const val KEY = "cle"
    private const val KEY_BYTES = 32
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128

    @Volatile
    private var cached: ByteArray? = null

    fun seal(context: Context, plain: ByteArray): ByteArray {
        val key = runCatching { key(context, create = true) }.getOrNull() ?: return plain
        val iv = ByteArray(IV_BYTES).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, iv))
        return MAGIC + iv + cipher.doFinal(plain)
    }

    /** Le texte de la copie ; null si elle est chiffrée et que sa clé manque ou ne convient plus. */
    fun open(context: Context, bytes: ByteArray): ByteArray? {
        if (!sealed(bytes)) return bytes
        return runCatching {
            val key = checkNotNull(key(context, create = false))
            val iv = bytes.copyOfRange(MAGIC.size, MAGIC.size + IV_BYTES)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, iv))
            cipher.doFinal(bytes, MAGIC.size + IV_BYTES, bytes.size - MAGIC.size - IV_BYTES)
        }.getOrNull()
    }

    fun sealed(bytes: ByteArray): Boolean =
        bytes.size > MAGIC.size + IV_BYTES && bytes.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)

    /** Vera oubliée : la clé de la copie part aussi. */
    fun clear(context: Context) {
        prefs(context).edit().clear().apply()
        cached = null
    }

    /** Essais sur ordinateur (pas de coffre) : une clé donnée à la main. */
    @androidx.annotation.VisibleForTesting
    fun useKey(key: ByteArray?) {
        cached = key
    }

    private fun key(context: Context, create: Boolean): ByteArray? {
        cached?.let { return it }
        val prefs = prefs(context)
        val stored = SecretPrefs.read(prefs, KEY)?.let { Base64.decode(it, Base64.NO_WRAP) }
        val key = stored ?: if (create) newKey().also { SecretPrefs.keep(prefs, KEY, encode(it)) } else null
        cached = key
        return key
    }

    private fun newKey() = ByteArray(KEY_BYTES).also { SecureRandom().nextBytes(it) }

    private fun encode(bytes: ByteArray) = Base64.encodeToString(bytes, Base64.NO_WRAP)

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
