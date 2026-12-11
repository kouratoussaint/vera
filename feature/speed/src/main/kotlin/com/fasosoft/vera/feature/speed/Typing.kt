package com.fasosoft.vera.feature.speed

/**
 * v0.45 : aucune saisie au clavier au-dessus de [MAX_KMH] km/h, même sans le mode conduite ;
 * en roulant, on dit les choses à Vera. Sans vitesse connue (GPS absent), la saisie reste permise.
 */
object Typing {
    const val MAX_KMH = 10

    fun allowed(speedKmh: Int?): Boolean = speedKmh == null || speedKmh <= MAX_KMH
}
