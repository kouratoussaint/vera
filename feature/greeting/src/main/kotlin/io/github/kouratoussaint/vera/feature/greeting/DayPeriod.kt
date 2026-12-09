package io.github.kouratoussaint.vera.feature.greeting

/** Moment de la journée qui choisit la salutation et le conseil de Vera. */
enum class DayPeriod {
    /** De 5 h à 11 h 59. */
    MORNING,

    /** De 12 h à 17 h 59. */
    AFTERNOON,

    /** De 18 h à 21 h 59. */
    EVENING,

    /** De 22 h à 4 h 59. */
    NIGHT,
    ;

    companion object {
        private const val MORNING_START = 5
        private const val AFTERNOON_START = 12
        private const val EVENING_START = 18
        private const val NIGHT_START = 22
        private const val LAST_HOUR = 23

        fun of(hour: Int): DayPeriod {
            require(hour in 0..LAST_HOUR) { "Heure invalide : $hour" }
            return when (hour) {
                in MORNING_START until AFTERNOON_START -> MORNING
                in AFTERNOON_START until EVENING_START -> AFTERNOON
                in EVENING_START until NIGHT_START -> EVENING
                else -> NIGHT
            }
        }
    }
}
