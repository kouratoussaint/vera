package com.fasosoft.vera.feature.assistant

/** Ce que Vera dit quand elle ouvre une appli ou pilote la musique (v0.17). */
class LauncherSpeech(private val phrases: AssistantPhrases) {
    fun opened(app: String): String = phrases.ouvre.replace("{app}", app)

    fun missing(app: String): String = phrases.appIntrouvable.replace("{app}", app)

    fun noMusic(): String = phrases.musiqueAucune

    fun needAccess(): String = phrases.musiqueAcces

    /** « C'est « titre », de l'artiste, sur la source. » ; sans titre, la source seule. */
    fun nowPlaying(title: String?, artist: String?, source: String): String = when {
        title.isNullOrBlank() -> phrases.musiqueEnCoursTitre.replace("{titre}", source).replace("{source}", source)
        artist.isNullOrBlank() -> phrases.musiqueEnCoursTitre.replace("{titre}", title).replace("{source}", source)
        else -> phrases.musiqueEnCours.replace(
            "{titre}",
            title,
        ).replace("{artiste}", artist).replace("{source}", source)
    }
}
