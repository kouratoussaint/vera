package com.fasosoft.vera.mobile.scanner

import com.fasosoft.vera.feature.obd.ElmResponse
import com.fasosoft.vera.feature.obd.EngineReadings
import com.fasosoft.vera.feature.obd.litersPerHourFromMaf

/**
 * Relevé en direct à deux vitesses (Vera Mobile 0.11). D'après le trajet du 14 décembre (boîtier
 * Wi-Fi : 0,27 s par question, 7 questions, 1,9 s par relevé) : ce qui change en une seconde
 * (vitesse, régime, charge, débit d'essence ou d'air) est demandé à chaque relevé ; ce qui bouge
 * lentement (liquide, air d'admission, réservoir, air extérieur, batterie et [slowExtras]) une
 * fois tous les [SLOW_EVERY] relevés, la dernière valeur restant valable entre deux. Seuls les PID
 * que la voiture fournit sont demandés.
 */
internal class LiveReader(private val tap: ValueTap, private val supported: Set<Int>) {
    private var turn = 0
    private var voltage: Double? = null
    private var slowRounds = 1

    /** PID lus au rythme lent en plus (tuiles qui remplacent une valeur absente). */
    var slowExtras: Set<Int> = emptySet()

    fun read(): EngineReadings {
        val slow = turn % SLOW_EVERY == 0
        turn++
        FAST.filter(::has).forEach { tap.ask(it) }
        if (!has(FUEL_RATE) && has(MAF)) tap.ask(MAF)
        if (slow) {
            (SLOW + slowExtras).filter { has(it) && it <= LAST_PID }.forEach { tap.ask(it) }
            ElmResponse.voltage(tap.send("ATRV"))?.let { voltage = it }
            // 0.21 : réservoir Toyota (déjà lu à la liaison), puis une fois tous les TANK_EVERY relevés lents
            if (ToyotaTank.CODE in supported && slowRounds % TANK_EVERY == 0) ToyotaTank.read(tap)
            slowRounds++
        }
        val v = tap.values
        val fresh = tap.fresh
        fun now(code: Int) = v[code]?.takeIf { code in fresh }
        return EngineReadings(
            coolantC = v[COOLANT]?.toInt(),
            rpm = now(RPM)?.toInt(),
            speedKmh = now(SPEED)?.toInt(),
            voltage = voltage,
            loadPercent = now(LOAD)?.toInt(),
            fuelRateLh = now(FUEL_RATE) ?: now(MAF)?.let(::litersPerHourFromMaf),
            fuelLevelPercent = v[FUEL_LEVEL]?.toInt(),
            ambientC = v[AMBIENT]?.toInt(),
            intakeC = v[INTAKE]?.toInt(),
        )
    }

    /** Sans liste de la voiture (rare), on demande l'essentiel quand même. */
    private fun has(code: Int) = if (supported.isEmpty()) code in BASIC else code in supported

    private companion object {
        const val SLOW_EVERY = 5
        const val TANK_EVERY = 6
        const val LAST_PID = 0xFF
        const val LOAD = 0x04
        const val COOLANT = 0x05
        const val RPM = 0x0C
        const val SPEED = 0x0D
        const val INTAKE = 0x0F
        const val MAF = 0x10
        const val FUEL_LEVEL = 0x2F
        const val AMBIENT = 0x46
        const val FUEL_RATE = 0x5E
        val FAST = listOf(SPEED, RPM, LOAD, FUEL_RATE)
        val SLOW = listOf(COOLANT, INTAKE, FUEL_LEVEL, AMBIENT)
        val BASIC = setOf(COOLANT, RPM, SPEED)
    }
}
