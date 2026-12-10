package com.fasosoft.vera.ui

/** Vrai quand un écran de Vera est visible (lanceur compris) ; tenu à jour par [VeraActivity]. */
object AppForeground {
    @Volatile
    private var started = 0

    val visible: Boolean get() = started > 0

    fun onStart() {
        started++
    }

    fun onStop() {
        started = (started - 1).coerceAtLeast(0)
        // v0.27 : hors de Vera, plus d'écran ouvert pour l'aide de l'écran
        if (started == 0) VoiceScreens.hidden()
    }
}
