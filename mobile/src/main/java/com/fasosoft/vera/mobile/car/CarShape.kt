package com.fasosoft.vera.mobile.car

import androidx.annotation.StringRes
import com.fasosoft.vera.mobile.R

/**
 * Dev Vera Mobile, Vera Mobile 0.12 (planches MobileVoitureAuto et MobileMaVoiture) : les sept
 * silhouettes de la voiture de l'accueil, dessinées sur 320 × 110, l'avant à droite. Formes
 * génériques, sans logo ni dessin d'un constructeur.
 *
 * [geometry] : montant de porte (999 : aucun), centres des deux roues, rayon, hauteur des moyeux,
 * feu arrière et phare avant (x).
 */
internal enum class CarShape(@StringRes val label: Int, val body: String, val glass: String, geometry: String) {
    BERLINE(
        R.string.car_shape_berline,
        "M16 76 C15 69 16 62 20 57 C24 52 34 49 50 48 L98 45 C110 34 122 26 138 23 C154 20 186 20 204 22 " +
            "C218 24 232 32 248 45 L286 49 C298 51 305 56 307 64 L308 74 C308 79 305 82 300 82 L268 82 " +
            "A26 26 0 0 0 216 82 L104 82 A26 26 0 0 0 52 82 L22 82 C18 82 16 80 16 76 Z",
        "M106 45 C116 36 126 30 140 27 L168 26 L168 45 Z M176 26 L202 26 C214 27 226 33 238 45 L176 45 Z",
        "172 78 242 19 82 16 308",
    ),
    CITADINE(
        R.string.car_shape_citadine,
        "M34 76 C33 66 34 54 38 46 C42 36 48 27 62 24 C80 20 150 20 176 23 C192 25 206 33 224 46 L270 51 " +
            "C282 53 290 59 292 66 L293 75 C293 79 290 82 286 82 L258 82 A25 25 0 0 0 208 82 L110 82 " +
            "A25 25 0 0 0 60 82 L40 82 C36 82 34 80 34 76 Z",
        "M48 44 C50 36 54 30 64 28 L116 26 L116 45 Z M124 26 L172 26 C186 27 200 34 212 45 L124 45 Z",
        "120 85 233 18 82 34 293",
    ),
    SUV(
        R.string.car_shape_suv,
        "M16 78 L17 52 C18 44 24 40 34 38 L58 36 C70 24 80 15 98 13 C130 10 196 10 218 13 C234 15 246 24 " +
            "262 36 L292 40 C302 42 307 48 308 58 L309 76 C309 80 306 83 301 83 L273 83 A28 28 0 0 0 217 83 " +
            "L105 83 A28 28 0 0 0 49 83 L22 83 C18 83 16 81 16 78 Z",
        "M64 36 C74 26 84 19 100 18 L158 17 L158 37 Z M166 17 L214 17 C228 18 240 26 252 37 L166 37 Z",
        "162 77 245 21 83 16 308",
    ),
    PICKUP(
        R.string.car_shape_pickup,
        "M14 76 L15 52 C15 49 17 48 20 48 L150 48 L152 30 C154 20 160 16 172 15 L214 15 C226 15 234 21 " +
            "244 32 L254 44 L292 48 C302 50 307 56 308 64 L309 75 C309 80 306 83 301 83 L274 83 " +
            "A27 27 0 0 0 220 83 L104 83 A27 27 0 0 0 50 83 L20 83 C16 83 14 80 14 76 Z",
        "M160 44 L162 28 C164 22 168 20 176 20 L210 20 C220 20 226 25 234 33 L242 44 Z",
        "999 77 247 20 83 16 308",
    ),
    BREAK(
        R.string.car_shape_break,
        "M16 76 C15 66 16 54 20 47 C24 38 32 29 46 26 C64 22 160 21 196 22 C214 23 230 32 248 45 L286 49 " +
            "C298 51 305 56 307 64 L308 74 C308 79 305 82 300 82 L268 82 A26 26 0 0 0 216 82 L104 82 " +
            "A26 26 0 0 0 52 82 L22 82 C18 82 16 80 16 76 Z",
        "M30 44 C32 36 38 30 48 29 L110 27 L110 45 Z M118 27 L168 27 L168 45 L118 45 Z " +
            "M176 27 L198 27 C212 28 224 34 238 45 L176 45 Z",
        "114 78 242 19 82 16 308",
    ),
    MONOSPACE(
        R.string.car_shape_monospace,
        "M18 78 L19 40 C19 26 26 18 40 17 C80 13 150 12 180 14 C200 16 214 24 232 40 L280 48 C296 51 305 57 " +
            "307 66 L308 76 C308 80 305 83 300 83 L270 83 A26 26 0 0 0 218 83 L104 83 A26 26 0 0 0 52 83 " +
            "L24 83 C20 83 18 81 18 78 Z",
        "M30 42 L31 28 C32 22 36 20 44 20 L100 19 L100 42 Z M108 19 L160 19 L160 42 L108 42 Z " +
            "M168 19 L180 19 C196 20 208 28 222 42 L168 42 Z",
        "104 78 244 19 82 16 308",
    ),
    UTILITAIRE(
        R.string.car_shape_utilitaire,
        "M14 78 L14 22 C14 14 18 10 26 10 L196 10 C210 10 220 16 230 28 L250 46 L290 52 C302 54 307 60 " +
            "308 68 L308 77 C308 81 305 83 300 83 L272 83 A26 26 0 0 0 220 83 L104 83 A26 26 0 0 0 52 83 " +
            "L20 83 C16 83 14 81 14 78 Z",
        "M204 18 L214 18 C222 19 230 26 238 38 L242 46 L204 46 Z",
        "999 78 246 19 82 16 308",
    ),
    ;

    private val numbers = geometry.split(' ').map { it.toFloat() }

    /** Montant entre les vitres, ou null (pick-up, utilitaire). */
    val pillar: Float? get() = numbers[0].takeIf { it < NO_PILLAR }
    val wheels: List<Float> get() = numbers.subList(1, WHEEL_END)
    val radius: Float get() = numbers[WHEEL_END]
    val hub: Float get() = numbers[HUB]
    val rear: Float get() = numbers[REAR]
    val front: Float get() = numbers[FRONT]

    companion object {
        fun of(key: String?): CarShape? = entries.firstOrNull { it.name == key }
    }
}

private const val NO_PILLAR = 400f
private const val WHEEL_END = 3
private const val HUB = 4
private const val REAR = 5
private const val FRONT = 6

/**
 * Les huit couleurs (planche MobileVoitureAuto) : haut et bas du dégradé de la carrosserie, puis
 * son contour, en hexadécimal.
 */
internal enum class CarColor(@StringRes val label: Int, colors: String) {
    BLANC(R.string.car_color_blanc, "F7F9FC C8D0E0 8D99B6"),
    ARGENT(R.string.car_color_argent, "DDE3EC 9EA9BE 6E7A96"),
    GRIS(R.string.car_color_gris, "9AA3B5 5E677D 48506A"),
    NOIR(R.string.car_color_noir, "3A4258 141A2C 5B6FA8"),
    BLEU(R.string.car_color_bleu, "4F7BD6 22377A 2B4C9A"),
    ROUGE(R.string.car_color_rouge, "E25555 8E1E2A A83240"),
    BEIGE(R.string.car_color_beige, "E9DCC2 B9A47E 8E7C5C"),
    VERT(R.string.car_color_vert, "5BAA86 255A45 2F6E55"),
    ;

    private val argb = colors.split(' ').map { (OPAQUE or it.toLong(HEX_RADIX)).toInt() }
    val top: Int get() = argb[0]
    val bottom: Int get() = argb[1]
    val stroke: Int get() = argb[2]

    companion object {
        fun of(key: String?): CarColor = entries.firstOrNull { it.name == key } ?: BLANC
    }
}

private const val OPAQUE = 0xFF000000L
private const val HEX_RADIX = 16
