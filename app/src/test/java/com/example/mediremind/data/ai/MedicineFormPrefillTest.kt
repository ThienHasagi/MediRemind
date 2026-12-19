package com.example.mediremind.data.ai

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class MedicineFormPrefillTest {
    private val full = ParsedMedicineUiModel(
        "Paracetamol 500mg", "1 viên", 2, listOf("19:45", "07:15"),
        "Sau ăn. Dùng trong 3 ngày.", "DAILY", "2026-12-02"
    )

    @Test fun completePrescriptionPrefillsEveryExistingField() {
        val form = MedicineFormPrefill.from(full)
        assertEquals(full.medicineName, form.name)
        assertEquals(full.dosage, form.dosage)
        assertEquals(full.instruction, form.instruction)
        assertEquals("DAILY", form.repeatType)
        assertEquals("2026-12-02", form.startDate)
        assertEquals(listOf("07:15", "19:45"), form.scheduleTimes)
        assertEquals(2, form.prescribedTimesPerDay)
    }

    @Test fun incompletePrescriptionDoesNotBecomeDailyOrStartTodayAtEight() {
        val form = MedicineFormPrefill.from(ParsedMedicineUiModel("Vitamin C", "", 0, emptyList(), ""))
        assertEquals("", form.repeatType)
        assertEquals("", form.startDate)
        assertEquals("", form.dosage)
        assertEquals("", form.instruction)
        assertTrue(form.scheduleTimes.isEmpty())
    }

    @Test fun dailyFrequencyAndMorningInstructionsDoNotInventClockTimes() {
        val form = MedicineFormPrefill.from(full.copy(scheduleTimes = emptyList(), instruction = "Sáng và tối, sau ăn."))
        assertEquals(2, form.prescribedTimesPerDay)
        assertTrue(form.scheduleTimes.isEmpty())
        assertEquals("Sáng và tối, sau ăn.", form.instruction)
    }

    @Test fun unreadableFieldsStayEmptyEvenWhenModelReturnsGuesses() {
        val form = MedicineFormPrefill.from(full.copy(uncertainFields = listOf(
            "medicineName", "dosage", "instruction", "scheduleTimes", "repeatType", "startDate", "timesPerDay")))
        assertEquals("", form.name)
        assertEquals("", form.dosage)
        assertEquals("", form.instruction)
        assertEquals("", form.startDate)
        assertEquals("", form.repeatType)
        assertEquals(0, form.prescribedTimesPerDay)
        assertTrue(form.scheduleTimes.isEmpty())
    }

    @Test fun invalidDateAndUnsupportedRecurrenceNeedManualCompletion() {
        val form = MedicineFormPrefill.from(full.copy(startDate = "2026-02-30", repeatType = "EVERY_TWO_DAYS",
            instruction = "Cách 2 ngày uống 1 lần."))
        assertEquals("", form.startDate)
        assertEquals("", form.repeatType)
        assertEquals("Cách 2 ngày uống 1 lần.", form.instruction)
    }

    @Test fun invalidAndDuplicateClockTimesAreRemoved() {
        val form = MedicineFormPrefill.from(full.copy(scheduleTimes = listOf("25:00", "08:00", "08:00", "7:00", "12:90")))
        assertEquals(listOf("08:00"), form.scheduleTimes)
    }

    @Test fun asNeededMedicineDoesNotAcquireFixedReminders() {
        val form = MedicineFormPrefill.from(full.copy(repeatType = "AS_NEEDED"))
        assertEquals("AS_NEEDED", form.repeatType)
        assertTrue(form.scheduleTimes.isEmpty())
    }

    @Test fun manualEntryKeepsExistingDefaults() {
        val form = MedicineFormPrefill.from(null, LocalDate.of(2026, 11, 26))
        assertEquals("DAILY", form.repeatType)
        assertEquals("2026-11-26", form.startDate)
        assertEquals(listOf("08:00"), form.scheduleTimes)
    }

    @Test fun creatingFromAFutureCalendarDateUsesThatStartDate() {
        val future = LocalDate.of(2027, 2, 15)
        assertEquals("2027-02-15", MedicineFormPrefill.from(null, future).startDate)
        // An explicitly prescribed date still takes priority over the calendar date.
        assertEquals(full.startDate, MedicineFormPrefill.from(full, future).startDate)
    }
}
