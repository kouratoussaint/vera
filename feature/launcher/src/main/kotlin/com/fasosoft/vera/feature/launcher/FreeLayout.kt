package com.fasosoft.vera.feature.launcher

import kotlin.math.roundToInt

/** Un bloc de l'accueil libre (v0.57, thème Synapse), en dp sur l'écran de 1280 × 800. */
data class FreeBlock(val id: String, val x: Int, val y: Int, val w: Int, val h: Int, val hidden: Boolean = false) {
    fun overlaps(other: FreeBlock): Boolean =
        x < other.x + other.w && other.x < x + w && y < other.y + other.h && other.y < y + h
}

/**
 * Accueil libre (v0.57) : chaque bloc se place et se redimensionne au doigt, en mode édition, à
 * l'arrêt. Positions calées sur une grille de [GRID] dp, dans la zone entre l'en-tête et la barre du
 * bas ; un bloc ne peut ni chevaucher un autre bloc visible ni sortir de la zone. Taille entre
 * [MIN_SCALE] et [MAX_SCALE] fois celle de départ (le contenu suit, textes compris).
 */
object FreeLayout {
    /** Disposition de départ, celle de la maquette « Synapse » (x, y, largeur, hauteur, masqué). */
    private const val START_TEXT = "rail:24,96,128,604,0;core:176,96,560,330,0;speed:760,96,496,330,0;" +
        "media:176,446,360,254,0;car:552,446,372,254,0;trip:940,446,316,254,0"
    const val GRID = 16
    const val LEFT = 16
    const val TOP = 96
    const val RIGHT = 1264
    const val BOTTOM = 704
    const val MIN_SCALE = 0.8f
    const val MAX_SCALE = 1.6f

    val START: List<FreeBlock> = START_TEXT.split(';').mapNotNull(::parse)

    fun start(id: String): FreeBlock = START.first { it.id == id }

    fun snap(value: Float): Int = (value / GRID).roundToInt() * GRID

    /** Déplacé à ([x], [y]) : calé sur la grille et gardé dans la zone. */
    fun moved(block: FreeBlock, x: Float, y: Float): FreeBlock = block.copy(
        x = snap(x).coerceIn(LEFT, RIGHT - block.w),
        y = snap(y).coerceIn(TOP, BOTTOM - block.h),
    )

    /** Redimensionné par son coin bas-droit à ([w], [h]) : entre les tailles permises, dans la zone. */
    fun resized(block: FreeBlock, w: Float, h: Float): FreeBlock {
        val base = start(block.id)
        val minW = (base.w * MIN_SCALE).roundToInt()
        val minH = (base.h * MIN_SCALE).roundToInt()
        val maxW = minOf((base.w * MAX_SCALE).roundToInt(), RIGHT - block.x)
        val maxH = minOf((base.h * MAX_SCALE).roundToInt(), BOTTOM - block.y)
        return block.copy(w = snap(w).coerceIn(minW, maxW), h = snap(h).coerceIn(minH, maxH))
    }

    /** Vrai si [block] chevauche un autre bloc visible de [blocks]. */
    fun collides(block: FreeBlock, blocks: List<FreeBlock>): Boolean =
        blocks.any { it.id != block.id && !it.hidden && !block.hidden && it.overlaps(block) }

    /** Agrandissement du contenu : le même dans les deux sens, pour garder ses proportions. */
    fun scale(block: FreeBlock): Float {
        val base = start(block.id)
        return minOf(block.w.toFloat() / base.w, block.h.toFloat() / base.h).coerceIn(MIN_SCALE, MAX_SCALE)
    }

    /** « core:176,96,560,330,0;… » ; un bloc inconnu ou abîmé reprend sa place de départ. */
    fun encode(blocks: List<FreeBlock>): String =
        blocks.joinToString(";") { "${it.id}:${it.x},${it.y},${it.w},${it.h},${if (it.hidden) 1 else 0}" }

    fun decode(text: String?): List<FreeBlock> {
        val saved = text.orEmpty().split(';').mapNotNull(::parse).associateBy { it.id }
            .filterKeys { id -> START.any { it.id == id } }
        val blocks = START.map { saved[it.id] ?: it }
        // Une disposition abîmée (chevauchement, hors zone) repart de zéro
        val sound = blocks.all { inside(it) } && blocks.none { collides(it, blocks) }
        return if (sound) blocks else START
    }

    private fun inside(block: FreeBlock) =
        block.x >= LEFT && block.y >= TOP && block.x + block.w <= RIGHT && block.y + block.h <= BOTTOM

    private fun parse(item: String): FreeBlock? {
        val parts = item.split(':')
        val numbers = parts.getOrNull(1)?.split(',')?.mapNotNull(String::toIntOrNull).orEmpty()
        return if (parts.size == 2 && numbers.size == FIELDS) {
            FreeBlock(parts[0], numbers[0], numbers[1], numbers[2], numbers[H], numbers[HIDDEN] == 1)
        } else {
            null
        }
    }

    private const val FIELDS = 5
    private const val H = 3
    private const val HIDDEN = 4
}
