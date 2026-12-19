package com.example.mediremind.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

data class PendingDoseLog(
    val medicineId: Long,
    val scheduleId: Long,
    val dateEpochDay: Long,
    val takenTimestamp: Long?,
    val remoteMedicineId: String?,
    val medicineName: String,
    val dosage: String,
    val instruction: String,
    val reminderTime: String
)

@Dao
interface DoseLogDao {
    @Query("""
        SELECT logs.medicineId, logs.scheduleId, logs.dateEpochDay, logs.takenTimestamp,
               medicines.remoteId AS remoteMedicineId, medicines.name AS medicineName,
               medicines.dosage, medicines.instruction, schedules.reminderTime
        FROM dose_logs AS logs
        JOIN schedules ON schedules.id = logs.scheduleId
        JOIN medicines ON medicines.id = logs.medicineId
        WHERE logs.isTaken = 1 AND logs.uploaded = 0 AND schedules.isActive = 1
        ORDER BY logs.dateEpochDay DESC, logs.takenTimestamp DESC, logs.id DESC
        LIMIT 1
    """)
    fun observeNextPendingDoseLog(): Flow<PendingDoseLog?>

    @Query("""
        UPDATE dose_logs SET uploaded = 1
        WHERE scheduleId = :scheduleId AND dateEpochDay = :dateEpochDay
          AND isTaken = 1 AND takenTimestamp IS :takenTimestamp
    """)
    suspend fun markUploaded(scheduleId: Long, dateEpochDay: Long, takenTimestamp: Long?)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDoseLog(log: DoseLogEntity): Long

    @Query(
        """
        SELECT * FROM dose_logs
        WHERE dateEpochDay = :dateEpochDay
        ORDER BY takenTimestamp DESC
        """
    )
    fun observeDoseLogsByDay(dateEpochDay: Long): Flow<List<DoseLogEntity>>

    @Query(
        """
        SELECT * FROM dose_logs
        WHERE scheduleId = :scheduleId AND dateEpochDay = :dateEpochDay
        LIMIT 1
        """
    )
    suspend fun getDoseLog(scheduleId: Long, dateEpochDay: Long): DoseLogEntity?

    @Query(
        """
        SELECT * FROM dose_logs
        WHERE dateEpochDay = :dateEpochDay
        """
    )
    suspend fun getDoseLogsByDay(dateEpochDay: Long): List<DoseLogEntity>

    @Query(
        """
        DELETE FROM dose_logs
        WHERE scheduleId = :scheduleId AND dateEpochDay = :dateEpochDay
        """
    )
    suspend fun deleteDoseLog(scheduleId: Long, dateEpochDay: Long)

    @Transaction
    suspend fun markDoseTaken(
        medicineId: Long,
        scheduleId: Long,
        dateEpochDay: Long,
        takenTimestamp: Long = System.currentTimeMillis()
    ) {
        val existing = getDoseLog(scheduleId, dateEpochDay)
        if (existing?.isTaken == true) return
        upsertDoseLog(
            DoseLogEntity(
                id = existing?.id ?: 0,
                medicineId = medicineId,
                scheduleId = scheduleId,
                dateEpochDay = dateEpochDay,
                isTaken = true,
                takenTimestamp = takenTimestamp
            )
        )
    }

    suspend fun markDoseNotTaken(
        medicineId: Long,
        scheduleId: Long,
        dateEpochDay: Long
    ) {
        val existing = getDoseLog(scheduleId, dateEpochDay)
        upsertDoseLog(
            DoseLogEntity(
                id = existing?.id ?: 0,
                medicineId = medicineId,
                scheduleId = scheduleId,
                dateEpochDay = dateEpochDay,
                isTaken = false,
                takenTimestamp = null
            )
        )
    }
}
