package com.fasosoft.vera.feature.assistant.trip

/**
 * Compagnon de route (F12) : propose une pause après de longues heures de conduite et salue la
 * fin du trajet. Suit seulement la durée et la distance, jamais les positions.
 *
 * - Le trajet commence quand la voiture roule à plus de [MOVING_KMH] (6 km/h depuis la v0.29, pour
 *   noter aussi les petits déplacements).
 * - Après [BREAK_AFTER_MS] de conduite, propose une pause, puis toutes les [BREAK_REMINDER_MS].
 *   v0.55 : un arrêt de moins de [REST_MS] (plein, course rapide) n'est pas une vraie pause : le
 *   temps de conduite continue de compter d'un trajet au suivant.
 * - Arrêt d'au moins [ARRIVAL_STOP_MS], ou [finish] (écran éteint, contact coupé) : fin du trajet,
 *   gardée pour le carnet dans [takeEnded] quelle que soit sa longueur (v0.29) ; au moins
 *   [MIN_TRIP_METERS] : Vera salue l'arrivée.
 *
 * Temps en millisecondes d'une horloge monotone.
 */
class TripCompanion {
    sealed interface Event {
        /** [night] : de 22 h à 6 h, Vera insiste sur la vigilance (v0.55). */
        data class Break(val drivingMinutes: Int, val night: Boolean = false) : Event

        data class Arrived(val km: Int, val minutes: Int) : Event
    }

    /** Trajet terminé, pour le carnet (v0.29) : distance, durée et temps écoulé depuis le dernier mouvement. */
    data class Ended(val meters: Double, val minutes: Int, val stoppedMs: Long)

    private var ended: Ended? = null

    /** Dernier trajet terminé pas encore noté au carnet, puis null. */
    fun takeEnded(): Ended? = ended.also { ended = null }

    /** Termine le trajet en cours tout de suite (écran éteint, contact coupé) ; l'événement d'arrivée éventuel. */
    fun finish(nowMillis: Long): Event? = startedAt?.let { start -> arrive(start, lastMovingAt ?: start, nowMillis) }

    private var startedAt: Long? = null
    private var lastMovingAt: Long? = null
    private var meters = 0.0
    private var nextBreakAt: Long? = null
    private var breakProposed = false

    /** v0.55 : début de la conduite sans vraie pause, et dernier mouvement du trajet précédent. */
    private var drivingSince: Long? = null
    private var previousMovingAt: Long? = null

    /** Vrai entre le départ et la fin du trajet. */
    val inProgress: Boolean get() = startedAt != null

    /** Durée et distance du trajet en cours, `null` hors trajet. */
    fun progress(nowMillis: Long): Progress? = startedAt?.let { start ->
        Progress(((nowMillis - start) / MINUTE_MS).toInt(), meters / METERS_PER_KM)
    }

    /** Trajet en cours : minutes depuis le départ et kilomètres parcourus. */
    data class Progress(val minutes: Int, val km: Double)

    /** Distance parcourue depuis l'appel précédent, mesurée par le GPS. */
    fun onMoved(distanceMeters: Double) {
        if (startedAt != null) meters += distanceMeters
    }

    /**
     * À appeler régulièrement ; [speedKmh] `null` quand le GPS ne donne plus de position.
     * [night] : de 22 h à 6 h, la première pause est proposée après 1 h 30 au lieu de 2 h (v0.17).
     */
    fun onTick(nowMillis: Long, speedKmh: Double?, night: Boolean = false): Event? {
        val moving = (speedKmh ?: 0.0) >= MOVING_KMH
        if (moving) {
            if (startedAt == null) start(nowMillis)
            lastMovingAt = nowMillis
        }
        val start = startedAt ?: return null
        if (night) earlierAtNight(start)
        val lastMoving = lastMovingAt ?: start
        return when {
            !moving && nowMillis - lastMoving >= ARRIVAL_STOP_MS -> arrive(start, lastMoving, nowMillis)
            moving && nowMillis >= (nextBreakAt ?: Long.MAX_VALUE) -> {
                nextBreakAt = nowMillis + BREAK_REMINDER_MS
                breakProposed = true
                Event.Break(((nowMillis - (drivingSince ?: start)) / MINUTE_MS).toInt(), night)
            }
            else -> null
        }
    }

    /** De nuit, la première pause vient après 1 h 30 de route. */
    private fun earlierAtNight(start: Long) {
        if (!breakProposed) {
            nextBreakAt = minOf(nextBreakAt ?: Long.MAX_VALUE, (drivingSince ?: start) + NIGHT_BREAK_AFTER_MS)
        }
    }

    private fun start(nowMillis: Long) {
        startedAt = nowMillis
        meters = 0.0
        // v0.55 : arrêt court depuis le trajet précédent : la conduite continue, la pause reste due
        val rested = previousMovingAt?.let { nowMillis - it >= REST_MS } ?: true
        if (rested) {
            drivingSince = nowMillis
            breakProposed = false
            nextBreakAt = nowMillis + BREAK_AFTER_MS
        } else {
            nextBreakAt = nextBreakAt ?: ((drivingSince ?: nowMillis) + BREAK_AFTER_MS)
        }
    }

    private fun arrive(start: Long, lastMoving: Long, nowMillis: Long): Event? {
        val minutes = ((lastMoving - start) / MINUTE_MS).toInt()
        ended = Ended(meters, minutes, nowMillis - lastMoving)
        val event = if (meters >= MIN_TRIP_METERS) Event.Arrived((meters / METERS_PER_KM).toInt(), minutes) else null
        startedAt = null
        lastMovingAt = null
        previousMovingAt = lastMoving
        meters = 0.0
        return event
    }

    companion object {
        const val MOVING_KMH = 6.0
        const val MIN_TRIP_METERS = 3_000.0
        const val ARRIVAL_STOP_MS = 4 * 60_000L
        const val BREAK_AFTER_MS = 2 * 60 * 60_000L
        const val NIGHT_BREAK_AFTER_MS = 90 * 60_000L
        const val BREAK_REMINDER_MS = 30 * 60_000L

        /** v0.55 : arrêt qui compte comme une vraie pause. */
        const val REST_MS = 15 * 60_000L
        private const val MINUTE_MS = 60_000L
        private const val METERS_PER_KM = 1_000.0
    }
}
