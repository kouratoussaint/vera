package com.fasosoft.vera.launcher

import com.fasosoft.vera.feature.launcher.LauncherConfig
import com.fasosoft.vera.ui.home.HomeUi

/** Tout ce que l'accueil du lanceur affiche, en plus de l'accueil de Vera ([HomeUi]). */
data class LauncherUi(
    val home: HomeUi,
    val config: LauncherConfig,
    val media: MediaNow?,
    val mediaAccess: Boolean,
    val phone: Boolean,
    val shortcuts: List<ShortcutButton>,
)

/** Ce que font les blocs et les boutons du lanceur ; l'activité les relie aux applis et écrans. */
interface LauncherActions {
    fun talk()

    fun navigation()

    /** Barre du bas : Musique (Aurore, Harmattan) ou Radio (Carbone). */
    fun media(radio: Boolean)

    fun apps()

    fun vehicle()

    /** Bloc média : ouvre l'appli qui joue, l'accès aux sessions média, ou la musique. */
    fun mediaBlock()

    fun shortcut(index: Int)

    /** Appui long sur un raccourci réglable : choisir son appli. */
    fun pickShortcut(index: Int)
}
