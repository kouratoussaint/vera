package com.fasosoft.vera.feature.launcher

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Grand bloc (A) : Vera, avec ou sans la vitesse. */
enum class BigBlock { VERA_FULL, VERA_NO_SPEED }

/** Bloc média (B) : la source en cours, ou rien. */
enum class MediaBlock { AUTO, HIDDEN }

/** Bloc de droite (C) : navigation et véhicule, l'un des deux, ou rien. */
enum class SideBlock { BOTH, NAVIGATION, VEHICLE, HIDDEN }

/** Raccourcis par défaut de chaque maquette du Labo. */
enum class LauncherStyle(val defaults: List<ShortcutKind>) {
    AURORE(
        listOf(
            ShortcutKind.MUSIC,
            ShortcutKind.RADIO,
            ShortcutKind.NAVIGATION,
            ShortcutKind.PHONE,
            ShortcutKind.VIDEO,
            ShortcutKind.MIRROR,
            ShortcutKind.SETTINGS,
        ),
    ),
    CARBONE(
        listOf(
            ShortcutKind.MUSIC,
            ShortcutKind.RADIO,
            ShortcutKind.NAVIGATION,
            ShortcutKind.PHONE,
            ShortcutKind.DIAGNOSTIC,
            ShortcutKind.VIDEO,
            ShortcutKind.SETTINGS,
        ),
    ),
    HARMATTAN(
        listOf(
            ShortcutKind.MUSIC,
            ShortcutKind.RADIO,
            ShortcutKind.NAVIGATION,
            ShortcutKind.PHONE,
            ShortcutKind.VEHICLE,
            ShortcutKind.VIDEO,
            ShortcutKind.SETTINGS,
        ),
    ),

    /** v0.50 : pilules à gauche (Toutes les applis en haut) puis à droite. */
    LAGON(
        listOf(
            ShortcutKind.NAVIGATION,
            ShortcutKind.MUSIC,
            ShortcutKind.RADIO,
            ShortcutKind.PHONE,
            ShortcutKind.VEHICLE,
            ShortcutKind.VIDEO,
            ShortcutKind.SETTINGS,
        ),
    ),

    /** v0.51 : Néon, Cadran, Horizon et Course (ADR 0032) ; Toutes les applis toujours en tête. */
    NEON(
        listOf(
            ShortcutKind.NAVIGATION,
            ShortcutKind.MUSIC,
            ShortcutKind.RADIO,
            ShortcutKind.PHONE,
            ShortcutKind.VEHICLE,
            ShortcutKind.VIDEO,
            ShortcutKind.SETTINGS,
        ),
    ),
    CADRAN(
        listOf(
            ShortcutKind.NAVIGATION,
            ShortcutKind.MUSIC,
            ShortcutKind.RADIO,
            ShortcutKind.PHONE,
            ShortcutKind.VEHICLE,
            ShortcutKind.VIDEO,
            ShortcutKind.SETTINGS,
        ),
    ),
    HORIZON(
        listOf(
            ShortcutKind.NAVIGATION,
            ShortcutKind.MUSIC,
            ShortcutKind.RADIO,
            ShortcutKind.PHONE,
            ShortcutKind.VEHICLE,
            ShortcutKind.VIDEO,
            ShortcutKind.SETTINGS,
        ),
    ),
    COURSE(
        listOf(
            ShortcutKind.NAVIGATION,
            ShortcutKind.RADIO,
            ShortcutKind.MUSIC,
            ShortcutKind.PHONE,
            ShortcutKind.DIAGNOSTIC,
            ShortcutKind.MIRROR,
            ShortcutKind.SETTINGS,
        ),
    ),

    /** v0.57 : colonne de raccourcis du thème Synapse (accueil libre). */
    SYNAPSE(
        listOf(
            ShortcutKind.NAVIGATION,
            ShortcutKind.MUSIC,
            ShortcutKind.RADIO,
            ShortcutKind.PHONE,
            ShortcutKind.VEHICLE,
            ShortcutKind.VIDEO,
            ShortcutKind.SETTINGS,
        ),
    ),
}

/**
 * Ce que montre l'accueil du lanceur (écran « Personnaliser l'accueil »). Un raccourci laissé
 * à null suit le défaut du thème ; le huitième ouvre toujours toutes les applis.
 */
@Serializable
data class LauncherConfig(
    val big: BigBlock = BigBlock.VERA_FULL,
    val media: MediaBlock = MediaBlock.AUTO,
    val side: SideBlock = SideBlock.BOTH,
    val slots: List<ShortcutTarget?> = List(SETTABLE, { null }),
    val returnHome: Boolean = false,
    val hideUnused: Boolean = false,
    val keepMusic: Boolean = true,
) {
    /** Les huit raccourcis affichés pour [style]. */
    fun shortcuts(style: LauncherStyle): List<ShortcutTarget> =
        List(SETTABLE) { index -> slots.getOrNull(index) ?: ShortcutTarget.Auto(style.defaults[index]) } +
            ShortcutTarget.Auto(ShortcutKind.ALL)

    fun withSlot(index: Int, target: ShortcutTarget?): LauncherConfig {
        require(index in 0 until SETTABLE) { "Raccourci $index : seuls les 7 premiers se règlent" }
        return copy(slots = List(SETTABLE) { if (it == index) target else slots.getOrNull(it) })
    }

    fun encode(): String = JSON.encodeToString(serializer(), this)

    companion object {
        /** Raccourcis réglables ; le huitième est « Toutes les applis ». */
        const val SETTABLE = 7

        private val JSON = Json { ignoreUnknownKeys = true }

        /** Lit une configuration enregistrée ; une configuration illisible redonne les défauts. */
        fun decode(text: String?): LauncherConfig =
            text?.let { runCatching { JSON.decodeFromString(serializer(), it) }.getOrNull() } ?: LauncherConfig()
    }
}
