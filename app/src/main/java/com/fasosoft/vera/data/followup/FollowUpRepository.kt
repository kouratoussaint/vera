package com.fasosoft.vera.data.followup

import android.content.Context
import com.fasosoft.vera.feature.followup.Deadline
import com.fasosoft.vera.feature.followup.FollowUp
import com.fasosoft.vera.feature.followup.FollowUpCatalog
import com.fasosoft.vera.feature.followup.FuelFill
import com.fasosoft.vera.feature.followup.MaintenanceTask
import com.fasosoft.vera.feature.followup.Odometer
import com.fasosoft.vera.feature.followup.TrackPoint
import com.fasosoft.vera.feature.followup.TripEntry
import com.fasosoft.vera.feature.followup.TripLog
import com.fasosoft.vera.feature.followup.TripPurpose
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Le suivi tel qu'il est enregistré, avec le jour du dernier rappel de chaque élément. */
data class FollowUpSnapshot(val followUp: FollowUp, val remindedOn: Map<String, LocalDate>)

/** Une ligne du carnet, prête à afficher. */
data class LogEntry(val taskName: String, val km: Int?, val date: LocalDate)

/** Base et compteur d'un véhicule du garage (F19). */
internal class VehicleStore(context: Context, val vehicleId: Int) {
    val database = FollowUpDatabase.open(context, vehicleId)
    val dao = database.dao()
    val fuelDao = database.fuelDao()
    val tripDao = database.tripDao()
    val pointDao = database.tripPointDao()
    val odometerStore = OdometerStore(context, vehicleId)
    val odometer = MutableStateFlow(odometerStore.load())

    /** Compteur arrondi au kilomètre : évite de tout recalculer à chaque position GPS. */
    val odometerKm = MutableStateFlow(odometer.value)

    fun publish(value: Odometer) {
        odometer.value = value
        if (value.estimateKm != odometerKm.value.estimateKm || value.readingDate != odometerKm.value.readingDate) {
            odometerKm.value = value
        }
    }

    fun flush() = odometerStore.save(odometer.value)
}

/**
 * Accès au suivi du véhicule actif : catalogue par défaut, base Room et compteur estimé.
 * [switchTo] passe à un autre véhicule du garage ; les flux suivent tout seuls.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FollowUpRepository(context: Context, internal val scope: CoroutineScope, vehicleId: Int) {
    private val appContext = context.applicationContext
    private val catalog = FollowUpCatalog.loadFrench()
    private val current = MutableStateFlow(VehicleStore(appContext, vehicleId))
    internal val store get() = current.value
    private val dao get() = store.dao

    /** `null` tant que la base du véhicule actif n'est pas lue. */
    val snapshot: StateFlow<FollowUpSnapshot?> = current.flatMapLatest { vehicle ->
        flow {
            emit(null)
            emitAll(
                combine(vehicle.dao.tasks(), vehicle.dao.deadlines(), vehicle.fuelDao.fuel(), vehicle.odometerKm) {
                        tasks,
                        deadlines,
                        fuel,
                        odo,
                    ->
                    catalog.merge(tasks, deadlines, odo).let { snapshot ->
                        snapshot.copy(followUp = snapshot.followUp.copy(fuel = fuel.map { it.toFill() }))
                    }
                },
            )
        }
    }.stateIn(scope, SharingStarted.Eagerly, null)

    /** Carnet de trajets du véhicule actif (v0.19), du plus récent au plus ancien. */
    val trips: StateFlow<List<TripEntry>> = current.flatMapLatest { it.tripDao.trips() }
        .map { rows -> rows.map { it.toEntry() } }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    /** v0.62 : trajets du véhicule actif qui ont des positions. */
    val placedTrips: StateFlow<Set<Long>> = current.flatMapLatest { it.pointDao.placedTrips() }
        .map { it.toSet() }
        .stateIn(scope, SharingStarted.Eagerly, emptySet())

    /** Carnet du véhicule actif, du plus récent au plus ancien. */
    val log: StateFlow<List<LogEntry>> = current.flatMapLatest { it.dao.log(LOG_SIZE) }
        .map { rows -> rows.map { LogEntry(catalog.taskName(it.taskId), it.km, LocalDate.ofEpochDay(it.day)) } }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    /**
     * Passe au véhicule [vehicleId]. L'ancienne base est fermée un peu plus tard, une fois ses
     * lectures en cours terminées ; [onClosed] s'exécute ensuite (effacement d'un véhicule retiré).
     */
    fun switchTo(vehicleId: Int, onClosed: (Int) -> Unit = {}) {
        val previous = store
        if (previous.vehicleId == vehicleId) return
        previous.flush()
        current.value = VehicleStore(appContext, vehicleId)
        scope.launch {
            delay(CLOSE_DELAY_MS)
            withContext(Dispatchers.IO) { previous.database.close() }
            onClosed(previous.vehicleId)
        }
    }

    /** Vide le journal de la base du véhicule actif dans son fichier, avant une sauvegarde (F30). */
    suspend fun checkpoint() = withContext(Dispatchers.IO) {
        store.flush()
        store.database.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() }
    }

    fun recordDone(taskId: String, km: Int?, date: LocalDate) {
        val dao = dao
        scope.launch {
            val current = dao.task(taskId) ?: catalog.defaultRow(taskId) ?: return@launch
            dao.upsert(current.copy(lastKm = km, lastDay = date.toEpochDay()))
            dao.insert(LogRow(taskId = taskId, km = km, day = date.toEpochDay()))
        }
    }

    fun updateTask(task: MaintenanceTask) {
        val dao = dao
        scope.launch {
            val reminded = dao.task(task.id)?.remindedDay
            dao.upsert(
                TaskRow(
                    task.id,
                    task.intervalKm,
                    task.intervalMonths,
                    task.lastKm,
                    task.lastDate?.toEpochDay(),
                    reminded,
                ),
            )
        }
    }

    /** Nouveau plein ; s'il est daté d'aujourd'hui, son kilométrage corrige aussi le compteur. */
    fun addFuel(fill: FuelFill) {
        val fuelDao = store.fuelDao
        scope.launch {
            fuelDao.insert(FuelRow(0, fill.date.toEpochDay(), fill.km, fill.liters, fill.amount, fill.full))
        }
        if (fill.date == LocalDate.now()) setOdometer(fill.km, fill.date)
    }

    /**
     * Note un trajet terminé, avec ses positions (v0.62, selon le choix du conducteur) ; efface au
     * passage les trajets sans position de plus de treize mois et les positions des trajets effacés.
     */
    fun addTrip(trip: TripEntry, points: List<TrackPoint> = emptyList()) {
        val tripDao = store.tripDao
        val pointDao = store.pointDao
        scope.launch {
            val id = tripDao.insert(trip.toRow())
            if (points.isNotEmpty()) {
                pointDao.insertPoints(
                    points.mapIndexed { seq, point -> TripPointRow(0, id, seq, point.latitude, point.longitude) },
                )
            }
            pointDao.deleteOrphanPoints()
            tripDao.deleteBefore(TripLog.oldest(trip.date).toEpochDay())
        }
    }

    fun deleteTrip(id: Long) {
        val tripDao = store.tripDao
        scope.launch { tripDao.delete(id) }
    }

    fun deleteFuel(id: Long) {
        val fuelDao = store.fuelDao
        scope.launch { fuelDao.deleteFuel(id) }
    }

    fun setDeadline(id: String, date: LocalDate?) {
        val dao = dao
        scope.launch { dao.upsert(DeadlineRow(id, date?.toEpochDay(), dao.deadline(id)?.remindedDay)) }
    }

    fun markReminded(ids: List<String>, date: LocalDate) {
        val dao = dao
        scope.launch {
            ids.forEach { id ->
                val day = date.toEpochDay()
                when {
                    catalog.entretiens.any { it.id == id } ->
                        (dao.task(id) ?: catalog.defaultRow(id))?.let { dao.upsert(it.copy(remindedDay = day)) }
                    else -> dao.upsert(DeadlineRow(id, dao.deadline(id)?.dueDay, day))
                }
            }
        }
    }

    private companion object {
        const val LOG_SIZE = 200
        const val CLOSE_DELAY_MS = 2_000L
    }
}

/** Nouveau relevé du compteur saisi, dicté ou lu par l'OBD. */
fun FollowUpRepository.setOdometer(km: Int, date: LocalDate) {
    val vehicle = store
    vehicle.publish(vehicle.odometer.value.corrected(km, date))
    vehicle.flush()
}

/** Distance mesurée par le GPS ; sans relevé de départ, elle est ignorée. */
fun FollowUpRepository.addDistance(meters: Double) {
    val vehicle = store
    if (vehicle.odometer.value.readingKm == null) return
    vehicle.odometerStore.added(meters)
    vehicle.publish(vehicle.odometer.value.plus(meters))
    vehicle.odometerStore.save(vehicle.odometer.value, force = false)
}

/** Enregistre le compteur du véhicule actif (arrêt du service). */
fun FollowUpRepository.flush() = store.flush()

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

/** v0.29 : trajet marqué professionnel, personnel, ou sans motif. */
fun FollowUpRepository.setTripPurpose(id: Long, purpose: TripPurpose?) {
    val tripDao = store.tripDao
    scope.launch { tripDao.setPurpose(id, purpose?.name) }
}

/** Ligne de la base d'un trajet ; garde son identifiant (0 pour un nouveau). */
internal fun TripEntry.toRow() = TripRow(
    id = id,
    day = date.toEpochDay(),
    startMinute = start.toSecondOfDay() / SECONDS_PER_MINUTE,
    minutes = minutes,
    meters = (km * METERS_PER_KM).roundToInt(),
    liters = liters,
    amount = amount,
    purpose = purpose?.name,
    score = score,
)

private fun FuelRow.toFill() = FuelFill(id, LocalDate.ofEpochDay(day), km, liters, amount, full)

private const val SECONDS_PER_MINUTE = 60
private const val METERS_PER_KM = 1_000.0

private fun TripRow.toEntry() = TripEntry(
    id = id,
    date = LocalDate.ofEpochDay(day),
    start = LocalTime.ofSecondOfDay(startMinute.toLong() * SECONDS_PER_MINUTE),
    minutes = minutes,
    km = meters / METERS_PER_KM,
    liters = liters,
    amount = amount,
    purpose = TripPurpose.entries.firstOrNull { it.name == purpose },
    score = score,
)
