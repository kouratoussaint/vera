package com.fasosoft.vera.core.support

import java.security.MessageDigest

/**
 * v0.45 : le mot de passe de sauvegarde n'est gardé nulle part ; Vera propose de le vérifier
 * tous les [DAYS] jours, pour qu'il ne soit pas oublié le jour où il faut restaurer.
 */
object PasswordReminder {
    const val DAYS = 30L
    private const val DAY_MS = 24L * 60 * 60 * 1000

    /** Vrai si un mot de passe existe et n'a pas été vérifié (ou choisi) depuis [DAYS] jours. */
    fun due(passwordSet: Boolean, lastCheckMillis: Long?, nowMillis: Long): Boolean =
        passwordSet && (lastCheckMillis == null || nowMillis - lastCheckMillis >= DAYS * DAY_MS)

    /** Jours écoulés depuis la dernière vérification. */
    fun daysSince(lastCheckMillis: Long, nowMillis: Long): Long =
        ((nowMillis - lastCheckMillis) / DAY_MS).coerceAtLeast(0)
}

/** Vrai si [password] redonne cette clé (comparaison en temps constant). */
fun BackupKey.matches(password: CharArray): Boolean =
    MessageDigest.isEqual(BackupFormat.derive(password, salt, iterations), key)
