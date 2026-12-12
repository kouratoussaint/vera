package com.fasosoft.vera.data.followup

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import com.fasosoft.vera.data.GarageFiles
import kotlinx.coroutines.flow.Flow

/**
 * Ce que le conducteur a renseigné pour un entretien. Une ligne n'existe qu'une fois l'entretien
 * modifié : sinon, les valeurs par défaut du catalogue s'appliquent. Dates en jours depuis 1970.
 */
@Entity(tableName = "maintenance_task")
data class TaskRow(
    @PrimaryKey val id: String,
    val intervalKm: Int?,
    val intervalMonths: Int?,
    val lastKm: Int?,
    val lastDay: Long?,
    val remindedDay: Long?,
)

/** Date limite d'une échéance administrative. */
@Entity(tableName = "deadline")
data class DeadlineRow(@PrimaryKey val id: String, val dueDay: Long?, val remindedDay: Long?)

/** Une ligne du carnet d'entretien. */
@Entity(tableName = "maintenance_log")
data class LogRow(@PrimaryKey(autoGenerate = true) val id: Long = 0, val taskId: String, val km: Int?, val day: Long)

/** Un plein de carburant (v0.6). [amount] en francs CFA. */
@Entity(tableName = "fuel_fill")
data class FuelRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val day: Long,
    val km: Int,
    val liters: Double,
    val amount: Int?,
    val full: Boolean,
)

@Dao
interface FollowUpDao {
    @Query("SELECT * FROM maintenance_task")
    fun tasks(): Flow<List<TaskRow>>

    @Query("SELECT * FROM deadline")
    fun deadlines(): Flow<List<DeadlineRow>>

    @Query("SELECT * FROM maintenance_log ORDER BY day DESC, id DESC LIMIT :limit")
    fun log(limit: Int): Flow<List<LogRow>>

    @Query("SELECT * FROM maintenance_task WHERE id = :id")
    suspend fun task(id: String): TaskRow?

    @Query("SELECT * FROM deadline WHERE id = :id")
    suspend fun deadline(id: String): DeadlineRow?

    @Upsert
    suspend fun upsert(row: TaskRow)

    @Upsert
    suspend fun upsert(row: DeadlineRow)

    @Insert
    suspend fun insert(row: LogRow)
}

/** Pleins de carburant. */
@Dao
interface FuelDao {
    @Query("SELECT * FROM fuel_fill ORDER BY km, day, id")
    fun fuel(): Flow<List<FuelRow>>

    @Insert
    suspend fun insert(row: FuelRow)

    /** v0.44 : plein modifié, ou remis après « Annuler » (même identifiant). */
    @Upsert
    suspend fun upsert(row: FuelRow)

    @Query("DELETE FROM fuel_fill WHERE id = :id")
    suspend fun deleteFuel(id: Long)
}

/** Un trajet du carnet (v0.19) : jour, minute de départ, durée, mètres, carburant. Aucune position. */
@Entity(tableName = "trip")
data class TripRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val day: Long,
    val startMinute: Int,
    val minutes: Int,
    val meters: Int,
    val liters: Double?,
    val amount: Int?,
    /** v0.29 : « PRO » ou « PERSO », null tant que le conducteur ne l'a pas dit. */
    val purpose: String? = null,
    /** v0.60 : note de conduite sur 10, null pour un trajet sans bilan. */
    val score: Int? = null,
)

/** Carnet de trajets (v0.19). */
@Dao
interface TripDao {
    @Query("SELECT * FROM trip ORDER BY day DESC, startMinute DESC, id DESC")
    fun trips(): Flow<List<TripRow>>

    @Insert
    suspend fun insert(row: TripRow)

    /** v0.44 : trajet remis après « Annuler » (même identifiant). */
    @Upsert
    suspend fun upsert(row: TripRow)

    @Query("DELETE FROM trip WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE trip SET purpose = :purpose WHERE id = :id")
    suspend fun setPurpose(id: Long, purpose: String?)

    @Query("DELETE FROM trip WHERE day < :day")
    suspend fun deleteBefore(day: Long)
}

/**
 * Base locale du suivi de la voiture (ADR 0006). Rien ne quitte l'appareil. v2 : pleins de
 * carburant ; v3 : carnet de trajets (nouvelle table seulement, migration automatique) ; v4 : motif
 * des trajets, pro ou perso (nouvelle colonne, migration automatique) ; v5 : note de conduite des
 * trajets (v0.60, nouvelle colonne, migration automatique).
 */
@Database(
    entities = [TaskRow::class, DeadlineRow::class, LogRow::class, FuelRow::class, TripRow::class],
    version = 5,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4),
        AutoMigration(from = 4, to = 5),
    ],
)
abstract class FollowUpDatabase : RoomDatabase() {
    abstract fun dao(): FollowUpDao

    abstract fun fuelDao(): FuelDao

    abstract fun tripDao(): TripDao

    companion object {
        /** Une base par véhicule (F19) ; le premier garde `vera-suivi.db`. */
        fun open(context: Context, vehicleId: Int): FollowUpDatabase = Room.databaseBuilder(
            context.applicationContext,
            FollowUpDatabase::class.java,
            GarageFiles.database(vehicleId),
        ).build()
    }
}
