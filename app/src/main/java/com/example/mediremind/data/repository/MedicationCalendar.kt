package com.example.mediremind.data.repository

import com.example.mediremind.data.remote.FirestoreMedicineModel
import com.example.mediremind.data.remote.RemoteDoseLog
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** A projection of the current prescription, never a record of a dose being taken. */
data class PlannedDose(
    val key: String,
    val medicineName: String,
    val dosage: String,
    val instruction: String,
    val reminderTime: String,
    val isAsNeeded: Boolean
)

object MedicationCalendar {
    fun plannedDoses(medicines: List<FirestoreMedicineModel>, date: LocalDate,
                     today: LocalDate = LocalDate.now()): List<PlannedDose> = medicines.flatMap { medicine ->
        val start = when {
            medicine.startDateEpochDay > 0 -> LocalDate.ofEpochDay(medicine.startDateEpochDay)
            medicine.createdAt > 0 -> Instant.ofEpochMilli(medicine.createdAt).atZone(ZoneId.systemDefault()).toLocalDate()
            else -> today
        }
        if (!Recurrence.isDue(medicine.repeatType, start, date)) return@flatMap emptyList()
        val asNeeded = medicine.repeatType == "AS_NEEDED"
        val times = if (asNeeded) listOf("Khi cần") else medicine.scheduleTimes.distinct()
            .filter { runCatching { LocalTime.parse(it) }.isSuccess }
        times.filter { time ->
            if (asNeeded) !date.isBefore(today)
            else {
                val due = date.atTime(LocalTime.parse(time)).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                due >= maxOf(medicine.createdAt, medicine.effectiveFrom) && due < medicine.effectiveUntil
            }
        }.map { time -> PlannedDose("${medicine.id}_$time", medicine.name, medicine.dosage,
            medicine.instruction, time, asNeeded) }
    }.sortedWith(compareBy<PlannedDose> { it.isAsNeeded }.thenBy { it.reminderTime }.thenBy { it.medicineName })

    fun doseLogsBySchedule(plannedDoses: List<PlannedDose>, logs: List<RemoteDoseLog>): Map<String, RemoteDoseLog> =
        logs.groupBy { log ->
            if (log.remoteMedicineId.isNotBlank()) {
                "${log.remoteMedicineId}_${log.reminderTime}"
            } else {
                // Old logs only contain a local schedule ID. Match a current schedule only when unambiguous.
                plannedDoses.filter { dose ->
                    dose.medicineName == log.medicineName && dose.reminderTime == log.reminderTime &&
                        (log.dosage.isBlank() || dose.dosage == log.dosage)
                }.singleOrNull()?.key ?: "log_${log.scheduleId}"
            }
        }.mapValues { (_, records) ->
            records.maxWith(compareBy<RemoteDoseLog> { it.isTaken }.thenBy { it.takenTimestamp ?: it.timestamp })
        }
}
