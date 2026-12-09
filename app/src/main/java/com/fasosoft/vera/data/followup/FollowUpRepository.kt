package com.fasosoft.vera.data.followup

import android.content.Context
import com.fasosoft.vera.feature.followup.Deadline
import com.fasosoft.vera.feature.followup.FollowUp
import com.fasosoft.vera.feature.followup.FollowUpCatalog
import com.fasosoft.vera.feature.followup.FuelFill
import com.fasosoft.vera.feature.followup.MaintenanceTask
import com.fasosoft.vera.feature.followup.Odometer
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Le suivi tel qu'il est enregistré, avec le jour du dernier rappel de chaque élément. */
data class FollowUpSnapshot(val followUp: FollowUp, val remindedOn: Map<String, LocalDate>)

/** Une ligne du carnet, prête à afficher. */
data class LogEntry(val taskName: String, val km: Int?, val date: LocalDate)

/** Accès au suivi de la voiture : catalogue par défaut, base Room et compteur estimé. */
class FollowUpRepository(context: Context, private val scope: CoroutineScope) {
    private val catalog = FollowUpCatalog.loadFrench()
    private val database = FollowUpDatabase.open(context)
    private val dao = database.dao()
    private val fuelDao = database.fuelDao()
    private val odometerStore = OdometerStore(context)
    private val odometer = MutableStateFlow(odometerStore.load())

    /** Compteur arrondi au kilomètre : évite de tout recalculer à chaque position GPS. */
    private val odometerKm = MutableStateFlow(odometer.value)

    /** `null` tant que la base n'est pas lue. */
    val snapshot: StateFlow<FollowUpSnapshot?> =
        combine(dao.tasks(), dao.deadlines(), fuelDao.fuel(), odometerKm) { tasks, deadlines, fuel, odo ->
            catalog.merge(tasks, deadlines, odo).let { snapshot ->
                snapshot.copy(followUp = snapshot.followUp.copy(fuel = fuel.map { it.toFill() }))
            }
        }.stateIn(scope, SharingStarted.Eagerly, null)

    val log: StateFlow<List<LogEntry>> = dao.log(LOG_SIZE)
        .map { rows -> rows.map { LogEntry(catalog.taskName(it.taskId), it.km, LocalDate.ofEpochDay(it.day)) } }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    fun recordDone(taskId: String, km: Int?, date: LocalDate) = scope.launch {
        val current = dao.task(taskId) ?: catalog.defaultRow(taskId) ?: return@launch
        dao.upsert(current.copy(lastKm = km, lastDay = date.toEpochDay()))
        dao.insert(LogRow(taskId = taskId, km = km, day = date.toEpochDay()))
    }

    fun updateTask(task: MaintenanceTask) = scope.launch {
        val reminded = dao.task(task.id)?.remindedDay
        dao.upsert(
            TaskRow(task.id, task.intervalKm, task.intervalMonths, task.lastKm, task.lastDate?.toEpochDay(), reminded),
        )
    }

    /** Nouveau plein ; s'il est daté d'aujourd'hui, son kilométrage corrige aussi le compteur. */
    fun addFuel(fill: FuelFill) = scope.launch {
        fuelDao.insert(FuelRow(0, fill.date.toEpochDay(), fill.km, fill.liters, fill.amount, fill.full))
        if (fill.date == LocalDate.now()) setOdometer(fill.km, fill.date)
    }

    fun deleteFuel(id: Long) = scope.launch { fuelDao.deleteFuel(id) }

    fun setDeadline(id: String, date: LocalDate?) = scope.launch {
        dao.upsert(DeadlineRow(id, date?.toEpochDay(), dao.deadline(id)?.remindedDay))
    }

    fun markReminded(ids: List<String>, date: LocalDate) = scope.launch {
        ids.forEach { id ->
            val day = date.toEpochDay()
            when {
                catalog.entretiens.any { it.id == id } ->
                    (dao.task(id) ?: catalog.defaultRow(id))?.let { dao.upsert(it.copy(remindedDay = day)) }
                else -> dao.upsert(DeadlineRow(id, dao.deadline(id)?.dueDay, day))
            }
        }
    }

    /** Nouveau relevé du compteur saisi par le conducteur. */
    fun setOdometer(km: Int, date: LocalDate) {
        publish(odometer.value.corrected(km, date))
        odometerStore.save(odometer.value)
    }

    /** Distance mesurée par le GPS ; sans relevé de départ, elle est ignorée. */
    fun addDistance(meters: Double) {
        if (odometer.value.readingKm == null) return
        odometerStore.added(meters)
        publish(odometer.value.plus(meters))
        odometerStore.save(odometer.value, force = false)
    }

    fun flush() = odometerStore.save(odometer.value)

    private fun publish(value: Odometer) {
        odometer.value = value
        if (value.estimateKm != odometerKm.value.estimateKm || value.readingDate != odometerKm.value.readingDate) {
            odometerKm.value = value
        }
    }

    private companion object {
        const val LOG_SIZE = 8
    }
}

private fun FollowUpCatalog.merge(tasks: List<TaskRow>, deadlines: List<DeadlineRow>, odo: Odometer): FollowUpSnapshot {
    val taskRows = tasks.associateBy { it.id }
    val deadlineRows = deadlines.associateBy { it.id }
    val mergedTasks = defaultTasks().map { task ->
        taskRows[task.id]?.let { row ->
            task.copy(
                intervalKm = row.intervalKm,
                intervalMonths = row.intervalMonths,
                lastKm = row.lastKm,
                lastDate = row.lastDay?.let(LocalDate::ofEpochDay),
            )
        } ?: task
    }
    val mergedDeadlines = defaultDeadlines().map { deadline: Deadline ->
        deadline.copy(dueDate = deadlineRows[deadline.id]?.dueDay?.let(LocalDate::ofEpochDay))
    }
    val reminded = (tasks.map { it.id to it.remindedDay } + deadlines.map { it.id to it.remindedDay })
        .mapNotNull { (id, day) -> day?.let { id to LocalDate.ofEpochDay(it) } }
        .toMap()
    return FollowUpSnapshot(FollowUp(odo, mergedTasks, mergedDeadlines), reminded)
}

private fun FollowUpCatalog.defaultRow(taskId: String): TaskRow? = entretiens.firstOrNull { it.id == taskId }
    ?.let { TaskRow(it.id, it.intervalleKm, it.intervalleMois, null, null, null) }

private fun FollowUpCatalog.taskName(id: String) = entretiens.firstOrNull { it.id == id }?.nom ?: id

private fun FuelRow.toFill() = FuelFill(id, LocalDate.ofEpochDay(day), km, liters, amount, full)
