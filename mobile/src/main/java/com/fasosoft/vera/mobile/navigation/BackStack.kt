package com.fasosoft.vera.mobile.navigation

/**
 * Les écrans visités, pour que le bouton retour ramène au précédent. Un écran déjà dans la pile
 * n'y figure qu'une fois (sa dernière visite) ; la pile se vide en revenant à l'accueil.
 */
internal class BackStack<T>(items: List<T> = emptyList()) {
    private val visited = ArrayDeque(items)

    val items: List<T> get() = visited.toList()

    /** On passe de [from] à [to] : retour à [from] ensuite, et [to] n'est plus « derrière ». */
    fun move(from: T, to: T) {
        visited.remove(to)
        visited.remove(from)
        visited.addLast(from)
        while (visited.size > MAX) visited.removeFirst()
    }

    /** L'écran où revenir, ou rien s'il n'y en a plus. */
    fun back(): T? = visited.removeLastOrNull()

    fun clear() = visited.clear()

    private companion object {
        const val MAX = 10
    }
}

/**
 * Quitter sur double appui : le premier appui sur retour avertit, le second dans les
 * [windowMs] ms qui suivent quitte. [now] donne l'heure en millisecondes.
 */
internal class ExitGuard(private val windowMs: Long = WINDOW_MS, private val now: () -> Long) {
    private var armedAt: Long? = null

    /** Vrai s'il faut quitter ; faux si c'est le premier appui (afficher l'avertissement). */
    fun press(): Boolean {
        val time = now()
        val armed = armedAt
        val exit = armed != null && time - armed <= windowMs
        armedAt = if (exit) null else time
        return exit
    }

    /** Un autre geste annule l'avertissement. */
    fun reset() {
        armedAt = null
    }

    companion object {
        /** Le message « Appuie encore… » reste environ 2 s à l'écran. */
        const val WINDOW_MS = 2_000L
    }
}
