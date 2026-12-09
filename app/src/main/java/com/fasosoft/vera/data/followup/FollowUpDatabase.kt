package com.fasosoft.vera.data.followup

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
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

/** Base locale du suivi de la voiture (ADR 0006). Rien ne quitte l'appareil. */
@Database(entities = [TaskRow::class, DeadlineRow::class, LogRow::class], version = 1, exportSchema = true)
abstract class FollowUpDatabase : RoomDatabase() {
    abstract fun dao(): FollowUpDao

    companion object {
        fun open(context: Context): FollowUpDatabase =
            Room.databaseBuilder(context.applicationContext, FollowUpDatabase::class.java, "vera-suivi.db").build()
    }
}
