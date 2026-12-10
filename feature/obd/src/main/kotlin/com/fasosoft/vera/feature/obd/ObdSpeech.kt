package com.fasosoft.vera.feature.obd

import java.util.Locale
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Phrases du diagnostic, lues depuis `obd/phrases_fr.json`. */
@Serializable
data class ObdPhrases(
    val aucunCode: String,
    val unCode: String,
    val plusieursCodes: String,
    val codeLigne: String,
    val conseilGrave: String,
    val conseil: String,
    val nouveauDefaut: String,
    val voyantSansCode: String,
    val nonConnecte: String,
    val temperature: String,
    val temperatureFroid: String,
    val temperatureInconnue: String,
    val surchauffe: String,
    val batterie: String,
    val batterieFaible: String,
    val chargeFaible: String,
    val batterieInconnue: String,
    val carburantBas: String,
    val carburantBasAutonomie: String,
) {
    companion object {
        fun loadFrench(): ObdPhrases = Json.decodeFromString(serializer(), obdResource("/obd/phrases_fr.json"))
    }
}

/** Ce que Vera dit du moteur : codes défaut expliqués, température, batterie. */
class ObdSpeech(private val phrases: ObdPhrases, private val catalog: DtcCatalog) {
    /** Réponse à « Vera, codes défaut » ; [codes] `null` si le boîtier n'est pas connecté. */
    fun codes(codes: List<String>?, milOn: Boolean = false): String = when {
        codes == null -> phrases.nonConnecte
        codes.isEmpty() && milOn -> phrases.voyantSansCode
        codes.isEmpty() -> phrases.aucunCode
        else -> describe(codes)
    }

    /** Annonce spontanée quand de nouveaux codes apparaissent. */
    fun newCodes(codes: List<String>): String = "${phrases.nouveauDefaut} ${describe(codes)}"

    fun temperature(temperatureC: Int?, connected: Boolean): String = when {
        !connected -> phrases.nonConnecte
        temperatureC == null -> phrases.temperatureInconnue
        temperatureC < COLD_C -> phrases.temperatureFroid.replace("{temp}", temperatureC.toString())
        else -> phrases.temperature.replace("{temp}", temperatureC.toString())
    }

    fun overheating(temperatureC: Int): String = phrases.surchauffe.replace("{temp}", temperatureC.toString())

    /** Alerte de carburant bas (v0.17), avec l'autonomie estimée quand elle est connue. */
    fun lowFuel(warning: LowFuelWatch.Warning): String =
        (if (warning.rangeKm != null) phrases.carburantBasAutonomie else phrases.carburantBas)
            .replace("{pct}", warning.percent.toString())
            .replace("{km}", warning.rangeKm?.toString().orEmpty())

    fun battery(volts: Double?, rpm: Int?, connected: Boolean): String {
        val text = volts?.let { String.format(Locale.FRENCH, "%.1f", it) }.orEmpty()
        val running = (rpm ?: 0) > 0
        val template = when {
            !connected -> phrases.nonConnecte
            volts == null -> phrases.batterieInconnue
            running && volts < CHARGING_MIN_V -> phrases.chargeFaible
            !running && volts < BATTERY_LOW_V -> phrases.batterieFaible
            else -> phrases.batterie
        }
        return template.replace("{volts}", text)
    }

    private fun describe(codes: List<String>): String {
        val dtcs = codes.map(catalog::explain)
        val list = dtcs.joinToString(" ") { dtc ->
            phrases.codeLigne.replace("{code}", spelled(dtc.code)).replace("{texte}", lowerFirst(dtc.description))
        }
        val head = if (dtcs.size == 1) {
            phrases.unCode.replace("{liste}", list)
        } else {
            phrases.plusieursCodes.replace("{n}", dtcs.size.toString()).replace("{liste}", list)
        }
        val advice = if (dtcs.any { it.serious }) phrases.conseilGrave else phrases.conseil
        return "$head $advice"
    }

    companion object {
        const val COLD_C = 60
        const val BATTERY_LOW_V = BatteryMonitor.LOW_OFF_V
        const val CHARGING_MIN_V = BatteryMonitor.LOW_RUNNING_V

        fun french() = ObdSpeech(ObdPhrases.loadFrench(), DtcCatalog.loadFrench())

        /** « P0301 » → « P 0 3 0 1 » : la synthèse lit chaque caractère au lieu d'un nombre. */
        fun spelled(code: String) = code.toCharArray().joinToString(" ")

        private fun lowerFirst(text: String) = text.replaceFirstChar { it.lowercaseChar() }
    }
}
