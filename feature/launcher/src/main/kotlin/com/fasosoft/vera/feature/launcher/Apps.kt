package com.fasosoft.vera.feature.launcher

import java.text.Normalizer

/**
 * Une appli installée, telle que le lanceur la voit : Android fournit le nom, la catégorie
 * déclarée par l'appli et les rôles qu'elle remplit (lecteur de musique, cartes, téléphone…).
 */
data class AppEntry(
    val packageName: String,
    val activity: String,
    val label: String,
    val category: AppCategory = AppCategory.UNDEFINED,
    val roles: Set<Role> = emptySet(),
) {
    /** Clé stable d'une appli : paquet et activité de lancement. */
    val key: String get() = "$packageName/$activity"

    internal val words: String by lazy { normalize("$label $packageName") }
}

/** Catégorie déclarée par l'appli (`ApplicationInfo.category`, Android 8). */
enum class AppCategory { AUDIO, VIDEO, IMAGE, MAPS, SOCIAL, NEWS, PRODUCTIVITY, GAME, UNDEFINED }

/** Rôle trouvé par Android pour une intention standard (lecteur de musique, cartes, numéroteur…). */
enum class Role { MUSIC, MAPS, DIALER, SETTINGS, BROWSER, GALLERY }

/** Minuscules sans accents : « Téléphone » et « telephone » se valent. */
fun normalize(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFD)
    .replace(DIACRITICS, "")
    .lowercase()

private val DIACRITICS = Regex("\\p{M}+")
