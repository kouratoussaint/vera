package com.fasosoft.vera.ui.home

import com.fasosoft.vera.feature.followup.Urgency

/** Couleur d'une ligne du bloc Voiture : normale, à surveiller (orange) ou alerte (rouge). */
enum class CarLevel { OK, WATCH, ALERT }

/** Une ligne du bloc Voiture du lanceur (v0.49), avant mise en mots. */
sealed interface CarItem {
    val level: CarLevel

    /** Code défaut, surchauffe ou batterie faible moteur tournant. */
    data class EngineAlert(val codes: List<String>, val hotC: Int?, val lowVolts: Double?) : CarItem {
        override val level = CarLevel.ALERT
    }

    /** Assurance, visite technique… à 30 jours ou moins (négatif une fois dépassée). */
    data class Deadline(val name: String, val days: Long) : CarItem {
        override val level = if (days <= CarBoard.URGENT_DAYS) CarLevel.ALERT else CarLevel.WATCH
    }

    /** Niveau et autonomie lus par l'OBD, sinon la consommation moyenne. */
    data class Fuel(val percent: Int?, val rangeKm: Int?, val averageL100: Double?) : CarItem {
        override val level = if ((percent ?: Int.MAX_VALUE) <=
            CarBoard.LOW_FUEL_PERCENT
        ) {
            CarLevel.WATCH
        } else {
            CarLevel.OK
        }
    }

    /** Trajet en cours (affiché à part, à côté du profil de route). */
    data class Trip(val minutes: Int, val km: Double) : CarItem {
        override val level = CarLevel.OK
    }

    /** Prochain entretien. */
    data class Service(val name: String, val remainingKm: Int?, val remainingDays: Long?, val due: Boolean) : CarItem {
        override val level = if (due) CarLevel.ALERT else CarLevel.WATCH
    }

    /** Moteur relié et sans souci : température et tension. */
    data class EngineOk(val coolantC: Int?, val volts: Double?) : CarItem {
        override val level = CarLevel.OK
    }
}

/**
 * Bloc Voiture vivant du lanceur (v0.49) : ce qui presse le plus, dans cet ordre — alerte moteur,
 * échéance proche, carburant, entretien, moteur en bonne santé. Le trajet en cours a sa propre
 * place dans chaque thème, à côté du profil de route. Une information
 * sans donnée laisse sa place à la suivante. Sans Android, donc entièrement testable.
 */
object CarBoard {
    const val LINES = 3
    const val DEADLINE_DAYS = 30L
    const val URGENT_DAYS = 7L
    const val HOT_C = 105
    const val WEAK_VOLTS = 12.0
    const val LOW_FUEL_PERCENT = 15

    fun items(ui: HomeUi, max: Int = LINES): List<CarItem> = listOfNotNull(
        engineAlert(ui),
        deadline(ui),
        fuel(ui),
        ui.maintenance?.let {
            CarItem.Service(it.task.name, it.remainingKm, it.remainingDays, it.urgency == Urgency.DUE)
        },
        engineOk(ui),
    ).take(max)

    /** Bandeau au-dessus du lanceur : alerte moteur, ou échéance à 7 jours ou moins. */
    fun banner(ui: HomeUi): CarItem? = engineAlert(ui) ?: deadline(ui)?.takeIf { it.level == CarLevel.ALERT }

    private fun engineAlert(ui: HomeUi): CarItem.EngineAlert? {
        val snapshot = ui.obd.snapshot.takeIf { ui.obdConnected } ?: return null
        val codes = snapshot.codes.orEmpty()
        val readings = snapshot.readings
        val hot = readings?.coolantC?.takeIf { it >= HOT_C }
        val running = (readings?.rpm ?: 0) > 0
        val low = readings?.voltage?.takeIf { running && it < WEAK_VOLTS }
        return CarItem.EngineAlert(codes, hot, low).takeIf { codes.isNotEmpty() || hot != null || low != null }
    }

    private fun deadline(ui: HomeUi): CarItem.Deadline? = ui.deadline?.let { status ->
        status.remainingDays?.takeIf { it <= DEADLINE_DAYS }?.let { CarItem.Deadline(status.deadline.name, it) }
    }

    private fun fuel(ui: HomeUi): CarItem.Fuel? {
        val percent = ui.readings?.fuelLevelPercent
        val average = ui.averageL100
        return CarItem.Fuel(percent, ui.rangeKm, average).takeIf { percent != null || average != null }
    }

    private fun engineOk(ui: HomeUi): CarItem.EngineOk? = ui.readings?.let { CarItem.EngineOk(it.coolantC, it.voltage) }
}
