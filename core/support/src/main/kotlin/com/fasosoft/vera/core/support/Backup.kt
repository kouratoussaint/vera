package com.fasosoft.vera.core.support

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Clé de chiffrement dérivée du mot de passe, avec son sel et son nombre d'itérations. */
class BackupKey(val key: ByteArray, val salt: ByteArray, val iterations: Int)

/** Pourquoi une sauvegarde ne peut pas être relue. */
enum class BackupError { NOT_A_BACKUP, WRONG_PASSWORD_OR_DAMAGED, UNSAFE_CONTENT }

class BackupException(val reason: BackupError, cause: Throwable? = null) : IOException(reason.name, cause)

/**
 * Sauvegarde chiffrée de Vera (F30). Fichier `.vera` :
 *
 * - en-tête : `VERASAV1`, nombre d'itérations PBKDF2, sel (16 octets), IV (12 octets) ;
 * - puis une archive ZIP chiffrée en AES-256-GCM, l'en-tête servant de données authentifiées.
 *
 * La clé vient du mot de passe du conducteur par PBKDF2-HMAC-SHA256 ; sans lui, rien n'est lisible
 * et toute modification du fichier est détectée. Seuls des fichiers de `databases/` et de
 * `shared_prefs/` aux noms simples sont acceptés à la relecture, plus, depuis la v0.75, la copie
 * pour le téléphone [PHONE_COPY], que la restauration de Vera ignore ([restorable]).
 */
object BackupFormat {
    const val EXTENSION = ".vera"
    const val MIN_PASSWORD = 6
    const val DEFAULT_ITERATIONS = 150_000
    private val MAGIC = "VERASAV1".toByteArray(Charsets.US_ASCII)
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val KEY_BITS = 256
    private const val TAG_BITS = 128
    private const val MAX_ITERATIONS = 10_000_000
    private val SAFE_NAME = Regex("^(databases|shared_prefs)/[A-Za-z0-9][A-Za-z0-9_.-]{0,80}$")

    fun isValidPassword(password: CharArray) = password.size >= MIN_PASSWORD

    /**
     * v0.75 (demande 1 de « Dev Vera Mobile », lot M4) : les données de Vera au format de
     * `PhoneCopy.save()`, sans positions, pour que Vera Mobile les lise depuis Google Drive.
     */
    const val PHONE_COPY = "vera-mobile/copie.json"

    fun isSafeName(name: String) = name == PHONE_COPY || SAFE_NAME.matches(name) && ".." !in name

    /** Vrai si la restauration de Vera reprend ce fichier ; la copie pour le téléphone est laissée de côté. */
    fun restorable(name: String) = isSafeName(name) && name != PHONE_COPY

    fun newKey(password: CharArray, iterations: Int = DEFAULT_ITERATIONS, random: SecureRandom = SecureRandom()) =
        ByteArray(SALT_BYTES).also(random::nextBytes).let { salt ->
            BackupKey(derive(password, salt, iterations), salt, iterations)
        }

    fun derive(password: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(password, salt, iterations, KEY_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    fun encrypt(files: Map<String, ByteArray>, key: BackupKey, random: SecureRandom = SecureRandom()): ByteArray {
        require(files.keys.all(::isSafeName)) { "Nom de fichier refusé" }
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        val header = header(key.iterations, key.salt, iv)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key.key, "AES"), GCMParameterSpec(TAG_BITS, iv))
        cipher.updateAAD(header)
        return header + cipher.doFinal(BackupArchive.zip(files))
    }

    /** Relit une sauvegarde ; renvoie aussi la clé pour reprendre les sauvegardes automatiques. */
    fun decrypt(data: ByteArray, password: CharArray): Pair<Map<String, ByteArray>, BackupKey> {
        val header = readHeader(data)
        val key = BackupKey(derive(password, header.salt, header.iterations), header.salt, header.iterations)
        val plain = try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key.key, "AES"), GCMParameterSpec(TAG_BITS, header.iv))
            cipher.updateAAD(data, 0, header.size)
            cipher.doFinal(data, header.size, data.size - header.size)
        } catch (error: GeneralSecurityException) {
            throw BackupException(BackupError.WRONG_PASSWORD_OR_DAMAGED, error)
        }
        return BackupArchive.unzip(plain) to key
    }

    /** v0.72 : l'en-tête d'une sauvegarde de Vera est-il là (sans mot de passe, rien n'est déchiffré) ? */
    fun looksLike(data: ByteArray): Boolean = runCatching { readHeader(data) }.isSuccess

    private class Header(val iterations: Int, val salt: ByteArray, val iv: ByteArray, val size: Int)

    private fun readHeader(data: ByteArray): Header {
        val size = MAGIC.size + Int.SIZE_BYTES + SALT_BYTES + IV_BYTES
        if (data.size <= size || !data.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)) {
            throw BackupException(BackupError.NOT_A_BACKUP)
        }
        val input = DataInputStream(ByteArrayInputStream(data, MAGIC.size, size))
        val iterations = input.readInt()
        val salt = ByteArray(SALT_BYTES).also(input::readFully)
        val iv = ByteArray(IV_BYTES).also(input::readFully)
        if (iterations !in 1..MAX_ITERATIONS) throw BackupException(BackupError.NOT_A_BACKUP)
        return Header(iterations, salt, iv, size)
    }

    private fun header(iterations: Int, salt: ByteArray, iv: ByteArray): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use {
            it.write(MAGIC)
            it.writeInt(iterations)
            it.write(salt)
            it.write(iv)
        }
        return bytes.toByteArray()
    }
}

/** Noms des fichiers de sauvegarde, datés pour se trier tout seuls. */
object BackupFiles {
    private const val PREFIX = "vera-sauvegarde-"

    /** Nom du fichier du jour : `vera-sauvegarde-2026-12-09.vera`. */
    fun name(date: LocalDate) = "$PREFIX$date${BackupFormat.EXTENSION}"

    fun isBackup(name: String) = name.startsWith(PREFIX) && name.endsWith(BackupFormat.EXTENSION)

    /** Sauvegardes à effacer pour n'en garder que les [keep] plus récentes. */
    fun outdated(names: List<String>, keep: Int): List<String> = names.filter(::isBackup).sortedDescending().drop(keep)
}

/** Archive ZIP en mémoire ; à la relecture, noms et tailles sont vérifiés avant tout. */
private object BackupArchive {
    private const val MAX_ENTRY_BYTES = 64L * 1024 * 1024

    fun zip(files: Map<String, ByteArray>): ByteArray {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { zip ->
            files.toSortedMap().forEach { (name, content) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(content)
                zip.closeEntry()
            }
        }
        return bytes.toByteArray()
    }

    fun unzip(data: ByteArray): Map<String, ByteArray> {
        val files = linkedMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(data)).use { zip ->
            generateSequence { zip.nextEntry }.forEach { entry ->
                if (entry.isDirectory || !BackupFormat.isSafeName(entry.name)) {
                    throw BackupException(BackupError.UNSAFE_CONTENT)
                }
                files[entry.name] = read(zip)
            }
        }
        return files
    }

    private fun read(zip: ZipInputStream): ByteArray {
        val content = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var read = zip.read(buffer)
        while (read >= 0) {
            content.write(buffer, 0, read)
            if (content.size() > MAX_ENTRY_BYTES) throw BackupException(BackupError.UNSAFE_CONTENT)
            read = zip.read(buffer)
        }
        return content.toByteArray()
    }
}
