package com.fasosoft.vera.feature.obd

/** Ce que le VIN apprend sans internet (F16). */
data class VinInfo(val make: String?, val country: String?, val modelYear: Int?)

/**
 * Décode un VIN de 17 caractères avec une table locale : constructeur (les 3 premiers caractères,
 * sinon les 2 premiers), pays (le premier caractère) et année modèle (le 10ᵉ caractère, qui se
 * répète tous les 30 ans : on garde l'année la plus récente qui ne dépasse pas l'an prochain).
 */
object VinDecoder {
    private val valid = Regex("^[A-HJ-NPR-Z0-9]{17}$")
    private const val YEAR_CODES = "ABCDEFGHJKLMNPRSTVWXY123456789"
    private const val FIRST_CYCLE = 1980
    private const val CYCLE = 30
    private const val WMI = 3
    private const val YEAR_POSITION = 9
    private const val SEVENTH = 6

    fun isValid(vin: String?): Boolean = vin != null && valid.matches(vin)

    fun decode(vin: String?, currentYear: Int): VinInfo? {
        if (!isValid(vin)) return null
        val code = checkNotNull(vin)
        val make = makes[code.take(WMI)] ?: makes[code.take(WMI - 1)]
        return VinInfo(make, country(code[0]), year(code, currentYear))
    }

    /**
     * Année modèle. En Amérique du Nord, le 7ᵉ caractère lève l'ambiguïté : chiffre pour 1980 à
     * 2009, lettre à partir de 2010. Ailleurs, on garde l'année la plus récente plausible.
     */
    private fun year(vin: String, currentYear: Int): Int? {
        val index = YEAR_CODES.indexOf(vin[YEAR_POSITION]).takeIf { it >= 0 } ?: return null
        val candidates = generateSequence(FIRST_CYCLE + index) {
            it + CYCLE
        }.takeWhile { it <= currentYear + 1 }.toList()
        val northAmerica = vin[0] in '1'..'5'
        return when {
            northAmerica && vin[SEVENTH].isDigit() -> candidates.firstOrNull()
            northAmerica -> candidates.firstOrNull { it >= FIRST_CYCLE + CYCLE }
            else -> candidates.lastOrNull()
        }
    }

    private val countries = listOf(
        'A'..'H' to "Afrique",
        'J'..'J' to "Japon",
        'K'..'K' to "Corée du Sud",
        'L'..'L' to "Chine",
        'M'..'M' to "Inde ou Asie du Sud-Est",
        'N'..'N' to "Turquie ou Asie",
        'P'..'R' to "Asie",
        'S'..'S' to "Royaume-Uni",
        'T'..'T' to "Suisse ou Europe centrale",
        'U'..'U' to "Roumanie ou Europe de l'Est",
        'V'..'V' to "France ou Espagne",
        'W'..'W' to "Allemagne",
        'X'..'X' to "Russie ou Europe de l'Est",
        'Y'..'Y' to "Suède ou Finlande",
        'Z'..'Z' to "Italie",
        '1'..'5' to "Amérique du Nord",
        '6'..'7' to "Océanie",
        '8'..'9' to "Amérique du Sud",
    )

    private fun country(c: Char): String? = countries.firstOrNull { c in it.first }?.second

    /** Constructeurs les plus courants au Burkina Faso et en Afrique de l'Ouest. */
    private val makes = mapOf(
        "JT" to "Toyota", "SB1" to "Toyota", "NMT" to "Toyota", "AHT" to "Toyota", "MR0" to "Toyota",
        "MR1" to "Toyota", "MHF" to "Toyota", "VNK" to "Toyota", "JTH" to "Lexus",
        "JN" to "Nissan", "SJN" to "Nissan", "VSK" to "Nissan", "MDH" to "Nissan", "ADN" to "Nissan",
        "VF1" to "Renault", "VF3" to "Peugeot", "VF7" to "Citroën", "VR3" to "Peugeot", "VR7" to "Citroën",
        "UU1" to "Dacia", "WDB" to "Mercedes-Benz", "WDD" to "Mercedes-Benz", "W1K" to "Mercedes-Benz",
        "WDC" to "Mercedes-Benz", "WBA" to "BMW", "WVW" to "Volkswagen", "WV1" to "Volkswagen",
        "WV2" to "Volkswagen", "AAV" to "Volkswagen", "WAU" to "Audi", "W0L" to "Opel", "WF0" to "Ford",
        "1FA" to "Ford", "1FT" to "Ford", "MNB" to "Ford", "KMH" to "Hyundai", "KMF" to "Hyundai",
        "MAL" to "Hyundai", "KNA" to "Kia", "KNE" to "Kia", "MZB" to "Kia", "JMB" to "Mitsubishi",
        "JA3" to "Mitsubishi", "MMB" to "Mitsubishi", "MMC" to "Mitsubishi", "JM1" to "Mazda", "JMZ" to "Mazda",
        "JS" to "Suzuki", "MA3" to "Suzuki", "JH" to "Honda", "SHH" to "Honda", "JAA" to "Isuzu",
        "MPA" to "Isuzu", "SAL" to "Land Rover", "ZFA" to "Fiat", "KL" to "Chevrolet", "1G1" to "Chevrolet",
        "LSV" to "Volkswagen (SAIC)", "LGX" to "BYD", "LVS" to "Ford (Chine)", "LS5" to "Changan",
        "LJD" to "Dongfeng", "LGW" to "Great Wall", "LB3" to "Geely", "LVV" to "Chery", "WMA" to "MAN",
        "YV1" to "Volvo", "TMB" to "Škoda", "VSS" to "Seat",
    )
}
