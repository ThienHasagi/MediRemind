package com.example.mediremind.alarm

import com.example.mediremind.data.local.ActiveSchedule
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class PreDoseReminderTest {
    private val zone = ZoneId.of("Asia/Ho_Chi_Minh")
    private val day = LocalDate.of(2026, 12, 6)
    private val due = day.atTime(8, 0).atZone(zone).toInstant().toEpochMilli()
    private fun schedule(type: String = "DAILY", start: LocalDate = day, time: String = "08:00") =
        ActiveSchedule(12, 34, "Thuốc mẫu", "1 viên", "Uống sau ăn.", time, type, start.toEpochDay())
    private fun eligible(schedule: ActiveSchedule? = schedule(), now: Long = due - 1_800_000, taken: Boolean = false,
                         medicineId: Long = 34, time: String = "08:00", dueAt: Long = due) =
        PreDoseReminder.isEligible(schedule, medicineId, time, dueAt, now, taken, zone)

    @Test fun preReminderIsExactlyThirtyMinutesBeforeDue() {
        assertEquals(due - 1_800_000, PreDoseReminder.triggerAt(due, due - 1_860_000))
    }
    @Test fun openingAppInsideThirtyMinuteWindowDoesNotReplayLatePreReminder() {
        assertNull(PreDoseReminder.triggerAt(due, due - 1_799_999))
        assertNull(PreDoseReminder.triggerAt(due, due - 1_800_000))
    }
    @Test fun rejectsEarlyLateAndDueTimeDeliveries() {
        assertFalse(eligible(now = due - 1_800_001))
        assertFalse(eligible(now = due))
        assertFalse(eligible(now = due + 1))
        assertTrue(eligible())
    }
    @Test fun takenDoseNeverSpeaks() { assertFalse(eligible(taken = true)) }
    @Test fun deletedScheduleNeverSpeaks() { assertFalse(eligible(schedule = null)) }
    @Test fun staleMedicineOrTimeNeverSpeaks() {
        assertFalse(eligible(medicineId = 99))
        assertFalse(eligible(schedule(time = "09:00")))
        assertFalse(eligible(time = "bad time"))
    }
    @Test fun asNeededHasNoPreReminder() { assertFalse(eligible(schedule("AS_NEEDED"))) }
    @Test fun recurrenceIsValidatedOnOccurrenceDate() {
        assertFalse(eligible(schedule("WEEKLY", day.minusDays(1))))
        assertTrue(eligible(schedule("WEEKLY", day.minusDays(7))))
        assertFalse(eligible(schedule(start = day.plusDays(1))))
    }
    @Test fun midnightUsesTomorrowDoseDate() {
        val tomorrow = day.plusDays(1)
        val midnight = tomorrow.atStartOfDay(zone).toInstant().toEpochMilli()
        assertTrue(PreDoseReminder.isEligible(schedule(start = tomorrow, time = "00:00"), 34, "00:00",
            midnight, midnight - 1_800_000, false, zone))
    }
    @Test fun vibrationContainsExactlyTwoFinitePulses() {
        val pattern = PreDoseReminder.VIBRATION_PATTERN
        assertEquals(4, pattern.size)
        assertTrue(pattern[1] > 0 && pattern[3] > 0 && pattern[2] > 0)
        assertEquals(0, pattern[0])
    }
    @Test fun speechIncludesFutureTimeExactNameDoseAndShortNote() {
        assertEquals("Sắp đến 8 giờ. Amlodipine, 1 viên. Uống sau ăn.",
            PreDoseReminder.speech("08:00", "Amlodipine", "1 viên", "Uống sau ăn."))
    }
    @Test fun speechPreservesMinuteAndFractionalDose() {
        val text = PreDoseReminder.speech("07:05", "Thuốc mẫu 2,5 mg", "nửa viên", "Trước ăn")
        assertTrue(text.contains("7 giờ 5 phút"))
        assertTrue(text.contains("Thuốc mẫu 2,5 mg, nửa viên"))
        assertTrue(text.endsWith("Trước ăn."))
    }
    @Test fun longMedicalInstructionsAreNotSummarizedOrCutMidWarning() {
        val note = "Không dùng nếu có triệu chứng được bác sĩ ghi chú. " + "Lưu ý theo đúng đơn và hỏi bác sĩ khi chưa rõ. ".repeat(3)
        val text = PreDoseReminder.speech("08:00", "Thuốc mẫu", "1 viên", note)
        assertTrue(text.endsWith("Xem lưu ý trong ứng dụng."))
        assertFalse(text.contains("Không dùng nếu"))
    }
    @Test fun shortNegationIsPreservedVerbatim() {
        assertTrue(PreDoseReminder.speech("08:00", "Thuốc mẫu", "1 viên", "Không uống cùng sữa.").endsWith("Không uống cùng sữa."))
    }
    @Test fun emptyNoteDoesNotInventAdvice() {
        assertEquals("Sắp đến 8 giờ. Thuốc mẫu, 1 viên.", PreDoseReminder.speech("08:00", "Thuốc mẫu", "1 viên", ""))
    }
}
