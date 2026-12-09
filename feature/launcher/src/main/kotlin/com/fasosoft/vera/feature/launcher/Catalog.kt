package com.fasosoft.vera.feature.launcher

/** Filtres de « Toutes les applis » (maquette LanceurApplis). */
enum class AppFilter { ALL, DRIVING, MEDIA, CAR, TOOLS }

/** Famille de couleur d'une appli dans la grille : conduite, médias et voiture, outils. */
enum class AppGroup { DRIVING, MEDIA, TOOLS }

/** Range les applis de l'autoradio par filtre et par famille. */
object AppCatalog {
    /** Applis du filtre, Vera d'abord, puis par famille (conduite, médias et voiture, outils) et par nom. */
    fun filter(
        apps: List<AppEntry>,
        filter: AppFilter,
        own: String,
        query: String = "",
        hidden: Set<String> = emptySet(),
    ): List<AppEntry> {
        val words = normalize(query.trim())
        return apps
            .filter { it.key !in hidden }
            .filter { words.isEmpty() || words in normalize(it.label) }
            .filter {
                filter == AppFilter.ALL ||
                    filterOf(it, own) == filter ||
                    (filter == AppFilter.CAR && isCar(it, own))
            }
            .sortedWith(compareBy<AppEntry>({ it.packageName != own }, { groupOf(it, own) }, { normalize(it.label) }))
    }

    /** Filtre principal d'une appli : en roulant, musique et vidéo, voiture ou outils. */
    fun filterOf(app: AppEntry, own: String): AppFilter {
        val kind = ShortcutResolver.kindOf(app)
        return when {
            app.packageName == own || kind in DRIVING -> AppFilter.DRIVING
            kind == ShortcutKind.VIDEO ||
                app.category in MEDIA_CATEGORIES ||
                Role.GALLERY in app.roles ||
                MEDIA_WORDS.any { it in app.words } -> AppFilter.MEDIA
            isCar(app, own) -> AppFilter.CAR
            else -> AppFilter.TOOLS
        }
    }

    fun groupOf(app: AppEntry, own: String): AppGroup = when (filterOf(app, own)) {
        AppFilter.DRIVING -> AppGroup.DRIVING
        AppFilter.MEDIA, AppFilter.CAR -> AppGroup.MEDIA
        else -> AppGroup.TOOLS
    }

    /** Applis de la voiture : radio, caméra de recul, égaliseur, recopie d'écran, Vera… */
    fun isCar(app: AppEntry, own: String): Boolean =
        app.packageName == own || ShortcutResolver.kindOf(app) in CAR_KINDS || CAR_WORDS.any { it in app.words }

    private val DRIVING = setOf(ShortcutKind.MUSIC, ShortcutKind.RADIO, ShortcutKind.NAVIGATION, ShortcutKind.PHONE)
    private val CAR_KINDS = setOf(ShortcutKind.RADIO, ShortcutKind.MIRROR)
    private val MEDIA_CATEGORIES = setOf(AppCategory.AUDIO, AppCategory.VIDEO, AppCategory.IMAGE)
    private val MEDIA_WORDS = listOf("galerie", "gallery", "photo", "image", "fichiers", "files", "explorateur")
    private val CAR_WORDS = listOf(
        "camera", "recul", "dvr", "egaliseur", "equalizer", "volant", "steering", "tpms", "avin", "canbus",
        "voiture", "vehicle", "car settings", "obd",
    )
}
