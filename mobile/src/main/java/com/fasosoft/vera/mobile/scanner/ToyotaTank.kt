package com.fasosoft.vera.mobile.scanner

import com.fasosoft.vera.feature.obd.ElmResponse

/**
 * Dev Vera Mobile, Vera Mobile 0.21 (planche MobileWidgetReservoir) : le réservoir lu au tableau de
 * bord des Toyota, que la Corolla ne donne pas en mode 01 (PID 2F). Demande propre à Toyota :
 * en-tête `7C0` (combiné d'instruments), demande `21 29`, réponse `61 29 A`, litres = A ÷ 2
 * (constaté sur une Yaris 2023 : 0x38 = 28 L comme la jauge). C'est un essai : une voiture qui ne
 * répond pas n'est plus jamais interrogée pendant la liaison, et l'en-tête habituel (`7DF`) est
 * toujours remis.
 */
internal object ToyotaTank {
    /** Code interne, hors du mode 01 (00 à FF), sous lequel la valeur est rangée. */
    const val CODE = 0x2129

    /** Pour la tuile (jauge de 0 à 60 L) et la colonne du CSV. */
    val PID = Pid(
        code = CODE,
        key = "reservoir_toyota_l",
        name = "Réservoir (tableau de bord Toyota)",
        unit = "L",
        size = 1,
        scale = 0.5,
        offset = 0.0,
        digits = 1,
        group = PidGroup.CARBURANT,
        gauge = 0.0..TANK_MAX_L,
        tile = "Réservoir",
        tileNote = "Toyota",
    )

    private val ASK = listOf("ATSH7C0", "ATCRA7C8")
    private const val REQUEST = "2129"
    private const val ANSWER = "6129"
    private val BACK = listOf("ATCRA", "ATSH7DF")

    /** Litres dans le réservoir, rangés dans [tap] ; null si le tableau de bord ne répond pas. */
    fun read(tap: ValueTap): Double? {
        ASK.forEach { tap.send(it) }
        val answer = try {
            tap.send(REQUEST)
        } finally {
            BACK.forEach { tap.send(it) }
        }
        return liters(answer)?.also { tap.put(CODE, it) }
    }

    /** « 61 29 38 » → 28 L ; null pour « NO DATA », un refus (« 7F 21 12 ») ou une réponse illisible. */
    fun liters(answer: String): Double? =
        ElmResponse.payload(answer, ANSWER)?.firstOrNull()?.let { PID.decode(listOf(it)) }
}

private const val TANK_MAX_L = 60.0
