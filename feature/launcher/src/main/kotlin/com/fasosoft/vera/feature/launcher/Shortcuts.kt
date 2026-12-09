package com.fasosoft.vera.feature.launcher

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Raccourcis de l'accueil du lanceur. Les sept premiers se règlent ; le huitième ouvre toujours
 * « Toutes les applis » (maquette « Personnaliser l'accueil »).
 */
enum class ShortcutKind {
    MUSIC,
    RADIO,
    NAVIGATION,
    PHONE,
    VIDEO,
    MIRROR,
    SETTINGS,

    /** Écran Santé du véhicule de Vera. */
    VEHICLE,

    /** Écran Moteur (diagnostic en direct) de Vera. */
    DIAGNOSTIC,

    /** Toutes les applis. */
    ALL,
    ;

    /** Vrai pour un écran de Vera : il ne dépend d'aucune appli installée. */
    val isVera: Boolean get() = this == VEHICLE || this == DIAGNOSTIC || this == ALL
}

/** Ce qu'ouvre un raccourci : une sorte d'appli trouvée automatiquement, ou une appli choisie. */
@Serializable
sealed interface ShortcutTarget {
    /** Trouvée sur l'autoradio selon sa sorte (lecteur de musique, radio…). */
    @Serializable
    @SerialName("auto")
    data class Auto(val kind: ShortcutKind) : ShortcutTarget

    /** Choisie par le conducteur dans la liste des applis. */
    @Serializable
    @SerialName("app")
    data class App(val packageName: String, val activity: String, val label: String) : ShortcutTarget {
        val key: String get() = "$packageName/$activity"
    }
}

/** Trouve l'appli de l'autoradio qui correspond à une sorte de raccourci. */
object ShortcutResolver {
    /** L'appli à ouvrir, ou null si aucune ne correspond (le raccourci propose alors d'en choisir une). */
    fun resolve(kind: ShortcutKind, apps: List<AppEntry>, own: String? = null): AppEntry? {
        if (kind.isVera) return null
        val candidates = apps.filter { it.packageName != own }
        val role = ROLES[kind]
        val words = KEYWORDS[kind].orEmpty()
        val excluded = EXCLUDED[kind].orEmpty()
        return role?.let { r -> candidates.firstOrNull { r in it.roles } }
            ?: candidates
                .filter { app -> excluded.none { it in app.words } }
                .firstOrNull { app -> words.any { it in app.words } || app.category == CATEGORIES[kind] }
    }

    /** La sorte d'une appli, d'après son rôle, son nom et sa catégorie ; null si elle n'en a pas. */
    fun kindOf(app: AppEntry): ShortcutKind? = SORTED.firstOrNull { kind ->
        ROLES[kind]?.let { it in app.roles } == true ||
            (EXCLUDED[kind].orEmpty().none { it in app.words } && KEYWORDS[kind].orEmpty().any { it in app.words })
    } ?: SORTED.firstOrNull { CATEGORIES[it] == app.category }

    private val SORTED = listOf(
        ShortcutKind.RADIO,
        ShortcutKind.MIRROR,
        ShortcutKind.NAVIGATION,
        ShortcutKind.PHONE,
        ShortcutKind.MUSIC,
        ShortcutKind.VIDEO,
        ShortcutKind.SETTINGS,
    )

    private val ROLES = mapOf(
        ShortcutKind.MUSIC to Role.MUSIC,
        ShortcutKind.NAVIGATION to Role.MAPS,
        ShortcutKind.PHONE to Role.DIALER,
        ShortcutKind.SETTINGS to Role.SETTINGS,
    )

    private val CATEGORIES = mapOf(
        ShortcutKind.MUSIC to AppCategory.AUDIO,
        ShortcutKind.NAVIGATION to AppCategory.MAPS,
        ShortcutKind.VIDEO to AppCategory.VIDEO,
    )

    private val KEYWORDS = mapOf(
        ShortcutKind.MUSIC to listOf("musique", "music", "lecteur audio", "audio player", "mp3"),
        ShortcutKind.RADIO to listOf("radio", "tuner", " fm"),
        ShortcutKind.NAVIGATION to listOf("navigation", "gps", "maps", "waze", "igo", "sygic", "osmand", "navi"),
        ShortcutKind.PHONE to listOf("telephone", "phone", "dialer", "appel", "bluetooth", "btphone"),
        ShortcutKind.VIDEO to listOf("video", "film", "movie"),
        ShortcutKind.MIRROR to listOf(
            "recopie", "mirror", "carplay", "android auto", "zlink", "easyconnect", "carlink", "autolink", "cast",
        ),
        ShortcutKind.SETTINGS to listOf("parametres", "settings", "reglages"),
    )

    /** Mots qui écartent une appli : une radio n'est pas le lecteur de musique, ni l'inverse. */
    private val EXCLUDED = mapOf(
        ShortcutKind.MUSIC to listOf("radio", "video", "bluetooth"),
        ShortcutKind.PHONE to listOf("music", "musique", "audio"),
        ShortcutKind.NAVIGATION to listOf("navigateur", "browser"),
    )
}
