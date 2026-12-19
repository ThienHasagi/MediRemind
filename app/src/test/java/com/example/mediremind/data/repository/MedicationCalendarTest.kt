package com.example.mediremind.data.repository

import com.example.mediremind.data.remote.MedicineModel
import com.example.mediremind.data.remote.RemoteDoseLog
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class MedicationCalendarTest {
    private val today = LocalDate.of(2026, 11, 26)
    private val start = today.plusDays(5)
    private val medicine = MedicineModel(id = "future-med", name = "Thuốc mẫu", dosage = "1 viên",
        instruction = "Sau ăn", startDateEpochDay = start.toEpochDay(), scheduleTimes = listOf("19:30", "07:00"))

    @Test fun futurePrescriptionDoesNotAppearBeforeStart() {
        assertTrue(MedicationCalendar.plannedDoses(listOf(medicine), start.minusDays(1), today).isEmpty())
    }
    @Test fun futurePrescriptionAppearsOnStartDateWithBothTimes() {
        val doses = MedicationCalendar.plannedDoses(listOf(medicine), start, today)
        assertEquals(listOf("07:00", "19:30"), doses.map { it.reminderTime })
        assertEquals(listOf("1 viên", "1 viên"), doses.map { it.dosage })
        assertEquals(2, doses.map { it.key }.distinct().size)
    }
    @Test fun weeklyPrescriptionOnlyAppearsOnItsDueDate() {
        val weekly = medicine.copy(repeatType = "WEEKLY")
        assertTrue(MedicationCalendar.plannedDoses(listOf(weekly), start.plusDays(6), today).isEmpty())
        assertEquals(2, MedicationCalendar.plannedDoses(listOf(weekly), start.plusDays(7), today).size)
    }
    @Test fun monthlyPrescriptionUsesMonthEnd() {
        val monthly = medicine.copy(repeatType = "MONTHLY", startDateEpochDay = LocalDate.of(2027, 1, 31).toEpochDay())
        assertEquals(2, MedicationCalendar.plannedDoses(listOf(monthly), LocalDate.of(2027, 2, 28), today).size)
        assertTrue(MedicationCalendar.plannedDoses(listOf(monthly), LocalDate.of(2027, 2, 27), today).isEmpty())
    }
    @Test fun yearlyPrescriptionSupportsLeapDay() {
        val yearly = medicine.copy(repeatType = "YEARLY", startDateEpochDay = LocalDate.of(2024, 2, 29).toEpochDay())
        assertEquals(2, MedicationCalendar.plannedDoses(listOf(yearly), LocalDate.of(2027, 2, 28), today).size)
    }
    @Test fun asNeededPrescriptionHasNoInventedClockTime() {
        val doses = MedicationCalendar.plannedDoses(listOf(medicine.copy(repeatType = "AS_NEEDED")), start, today)
        assertEquals(1, doses.size)
        assertTrue(doses.single().isAsNeeded)
        assertEquals("Khi cần", doses.single().reminderTime)
    }
    @Test fun pastDayUsesPrescriptionAtDoseTimeEvenAfterEditOrDeletion() {
        val noon = start.atTime(12, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val evening = start.atTime(20, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val versions = listOf(medicine.copy(effectiveUntil = noon),
            medicine.copy(dosage = "2 viên", effectiveFrom = noon, effectiveUntil = evening),
            medicine.copy(id = "optional", repeatType = "AS_NEEDED"))
        val later = start.plusDays(4)
        assertEquals(listOf("07:00" to "1 viên", "19:30" to "2 viên"),
            MedicationCalendar.plannedDoses(versions, start, later).map { it.reminderTime to it.dosage })
        assertTrue(MedicationCalendar.plannedDoses(versions, start.plusDays(1), later).isEmpty())
    }

    @Test fun duplicateAndInvalidTimesDoNotBecomeExtraPlannedDoses() {
        val doses = MedicationCalendar.plannedDoses(listOf(medicine.copy(scheduleTimes = listOf("07:00", "07:00", "25:99"))), start, today)
        assertEquals(1, doses.size)
    }
    @Test fun sameNameMedicinesKeepIndependentRows() {
        val doses = MedicationCalendar.plannedDoses(listOf(medicine, medicine.copy(id = "second-med")), start, today)
        assertEquals(4, doses.map { it.key }.distinct().size)
    }

    @Test fun confirmationMatchesOnlyItsMedicineAndTime() {
        val schedules = MedicationCalendar.plannedDoses(listOf(medicine, medicine.copy(id = "other-med")), start, today)
        val log = doseLog(remoteId = medicine.id)
        val recorded = MedicationCalendar.doseLogsBySchedule(schedules, listOf(log))
        assertEquals(mapOf("future-med_07:00" to log), recorded)
        assertEquals(3, schedules.count { it.key !in recorded })
    }

    @Test fun aLegacyPlaceholderCannotReplaceAConfirmation() {
        val schedules = MedicationCalendar.plannedDoses(listOf(medicine), start, today)
        val confirmation = doseLog(remoteId = medicine.id)
        val placeholder = doseLog(remoteId = "", id = 2, taken = false).copy(timestamp = 1_000)
        assertEquals(mapOf("future-med_07:00" to confirmation),
            MedicationCalendar.doseLogsBySchedule(schedules, listOf(placeholder, confirmation)))
    }

    @Test fun ambiguousLegacyLogIsShownWithoutAttributingItToEitherMedicine() {
        val schedules = MedicationCalendar.plannedDoses(listOf(medicine, medicine.copy(id = "other-med")), start, today)
        val log = doseLog(remoteId = "")
        assertEquals(listOf(log), MedicationCalendar.doseLogsBySchedule(schedules, listOf(log)).values.toList())
        assertTrue(schedules.none { it.key in MedicationCalendar.doseLogsBySchedule(schedules, listOf(log)) })
    }

    private fun doseLog(remoteId: String, id: Long = 1, taken: Boolean = true) =
        RemoteDoseLog(pairCode = "TEST", scheduleId = id, medicineName = medicine.name,
            dateEpochDay = start.toEpochDay(), isTaken = taken, takenTime = "", timestamp = 100,
            dosage = medicine.dosage, reminderTime = "07:00", remoteMedicineId = remoteId)
}
