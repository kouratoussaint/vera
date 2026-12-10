package com.fasosoft.vera.core.support

/**
 * Identité d'une appli Android : nom du paquet, version et empreintes SHA-256 des certificats
 * qui l'ont signée.
 */
data class AppIdentity(
    val packageName: String,
    val versionCode: Long,
    val versionName: String?,
    val signatures: Set<String>,
)

/** Verdict sur un APK trouvé sur une clé USB (F33). */
sealed interface UpdateDecision {
    data class Install(val candidate: AppIdentity) : UpdateDecision

    data class Refuse(val reason: Reason, val candidate: AppIdentity?) : UpdateDecision

    enum class Reason {
        /** Fichier abîmé, incomplet ou qui n'est pas un APK. */
        UNREADABLE,

        /** APK d'une autre appli (ou de l'autre variante, débogage ou publication). */
        OTHER_APP,

        /** APK sans signature lisible. */
        UNSIGNED,

        /** Signé par une autre clé que la version installée : peut-être une copie modifiée. */
        OTHER_SIGNATURE,

        /** Même version ou plus ancienne que celle installée. */
        NOT_NEWER,
    }
}

/**
 * Règles de la mise à jour par clé USB : on n'installe que Vera, signée par la même clé que la
 * version installée, et plus récente. Android refuserait de toute façon une autre signature ; la
 * vérification préalable permet d'expliquer clairement le refus au conducteur.
 */
object UpdateRules {
    fun decide(installed: AppIdentity, candidate: AppIdentity?): UpdateDecision {
        val reason = when {
            candidate == null -> UpdateDecision.Reason.UNREADABLE
            candidate.packageName != installed.packageName -> UpdateDecision.Reason.OTHER_APP
            candidate.signatures.isEmpty() -> UpdateDecision.Reason.UNSIGNED
            candidate.signatures != installed.signatures -> UpdateDecision.Reason.OTHER_SIGNATURE
            candidate.versionCode <= installed.versionCode -> UpdateDecision.Reason.NOT_NEWER
            else -> null
        }
        return if (reason == null) {
            UpdateDecision.Install(checkNotNull(candidate))
        } else {
            UpdateDecision.Refuse(reason, candidate)
        }
    }

    /** Fichiers proposés quand une clé est branchée : `vera…apk` à la racine, le plus récent d'abord. */
    fun candidates(fileNames: List<String>): List<String> = fileNames
        .filter { it.startsWith("vera", ignoreCase = true) && it.endsWith(".apk", ignoreCase = true) }
        .sortedByDescending { it.lowercase() }

    /**
     * Racine d'un support à partir du dossier de Vera qu'Android y donne
     * (`/storage/XXXX-XXXX/Android/data/com.fasosoft.vera/files` → `/storage/XXXX-XXXX`), ou null.
     */
    fun volumeRoot(appDir: String): String? = appDir.trimEnd('/').substringBefore("/Android/data/", "")
        .takeIf { it.isNotEmpty() }

    /** Empreinte lisible d'un certificat : SHA-256 en hexadécimal, octets séparés par « : ». */
    fun fingerprint(sha256: ByteArray): String = sha256.joinToString(":") { "%02X".format(it) }
}
