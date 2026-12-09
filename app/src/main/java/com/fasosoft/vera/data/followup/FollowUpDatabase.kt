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

    @Query("DELETE FROM fuel_fill WHERE id = :id")
    suspend fun deleteFuel(id: Long)
}

/** Base locale du suivi de la voiture (ADR 0006). Rien ne quitte l'appareil. v2 : pleins de carburant. */
@Database(
    entities = [TaskRow::class, DeadlineRow::class, LogRow::class, FuelRow::class],
    version = 2,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class FollowUpDatabase : RoomDatabase() {
    abstract fun dao(): FollowUpDao

    abstract fun fuelDao(): FuelDao

    companion object {
        /** Une base par véhicule (F19) ; le premier garde `vera-suivi.db`. */
        fun open(context: Context, vehicleId: Int): FollowUpDatabase = Room.databaseBuilder(
            context.applicationContext,
            FollowUpDatabase::class.java,
            GarageFiles.database(vehicleId),
        ).build()
    }
}
