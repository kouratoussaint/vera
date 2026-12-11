package com.fasosoft.vera.core.support

import java.net.URI

/**
 * Internet (v0.46, décision du porteur) : coupé par défaut. Autorisé par le conducteur, Vera ne
 * joint que des services nommés, en HTTPS : GitHub pour les mises à jour (v0.46), Google Drive
 * pour la sauvegarde (v0.47). Le boîtier OBD, sur son réseau local, ne passe pas par ici.
 */
object OnlinePolicy {
    /** Services joignables, et leurs sous-domaines. */
    val HOSTS = setOf(
        "api.github.com",
        "github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com",
        // v0.47 : sauvegarde sur Google Drive (connexion, puis fichiers créés par Vera)
        "oauth2.googleapis.com",
        "www.googleapis.com",
    )

    /** Vrai si [url] peut être jointe : internet autorisé, HTTPS, service connu, sans identifiant dans l'adresse. */
    fun allows(url: String, internetAllowed: Boolean): Boolean {
        if (!internetAllowed) return false
        val uri = runCatching { URI(url) }.getOrNull()
        val host = uri?.host?.lowercase()
        return uri != null &&
            host != null &&
            uri.scheme == "https" &&
            uri.userInfo == null &&
            (uri.port == -1 || uri.port == HTTPS_PORT) &&
            HOSTS.any { host == it || host.endsWith(".$it") }
    }

    private const val HTTPS_PORT = 443
}
