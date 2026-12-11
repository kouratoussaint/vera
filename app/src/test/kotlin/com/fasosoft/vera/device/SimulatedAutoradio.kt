package com.fasosoft.vera.device

import android.content.Context
import com.fasosoft.vera.core.support.InputGuard

/**
 * Autoradio simulé (v0.41) : garde les commandes reçues, répond avec les valeurs qu'on lui donne
 * et envoie des mises à jour comme le service FYT, bornées de la même façon.
 */
class SimulatedAutoradio(override var available: Boolean = true) : Autoradio {
    data class Command(val module: Int, val code: Int, val ints: List<Int>, val strings: List<String>)

    val commands = mutableListOf<Command>()
    private val values = mutableMapOf<Pair<Int, Int>, Int>()
    private val listeners = mutableListOf<UnitListener>()
    var connected = false
        private set

    override fun connect(context: Context) {
        connected = true
    }

    override fun value(module: Int, code: Int): Int? = values[module to code]

    override fun cmd(module: Int, code: Int, ints: IntArray?, strings: Array<String>?): Boolean {
        if (!available) return false
        commands += Command(module, code, ints?.toList().orEmpty(), strings?.toList().orEmpty())
        return true
    }

    override fun listen(listener: UnitListener) {
        listeners += listener
    }

    /** Valeur connue sans mise à jour envoyée. */
    fun set(module: Int, code: Int, value: Int) {
        values[module to code] = value
    }

    /** Mise à jour envoyée par l'autoradio. */
    fun push(module: Int, code: Int, ints: IntArray? = null, strings: Array<String?>? = null) {
        val safeInts = InputGuard.ints(ints)
        safeInts?.firstOrNull()?.let { values[module to code] = it }
        val safeStrings = InputGuard.strings(strings)
        listeners.toList().forEach { it(module, code, safeInts, safeStrings) }
    }
}
