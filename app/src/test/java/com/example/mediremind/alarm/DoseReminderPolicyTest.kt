package com.example.mediremind.alarm

import com.example.mediremind.data.local.ActiveSchedule
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class DoseReminderPolicyTest {
    private val day = LocalDate.of(2026, 12, 6)
    private val zone = ZoneId.of("Asia/Ho_Chi_Minh")
    private fun schedule(id: Long = 1, medicine: Long = 10, time: String = "08:00", type: String = "DAILY") =
        ActiveSchedule(id, medicine, "Thuốc", "1 viên", "", time, type, day.toEpochDay())

    @Test fun futureStartAndAsNeededDoNotProduceMissedDoses() {
        assertNull(DoseReminderPolicy.dueMillis(schedule(), day.minusDays(1), zone))
        assertNull(DoseReminderPolicy.dueMillis(schedule(type = "AS_NEEDED"), day, zone))
        assertNull(DoseReminderPolicy.dueMillis(schedule(time = "không có giờ"), day, zone))
    }

    @Test fun doesNotInventMissedDoseBeforeMedicineWasCreated() {
        val created = day.atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
        assertNull(DoseReminderPolicy.dueMillis(schedule().copy(createdAt = created), day, zone))
        assertNotNull(DoseReminderPolicy.dueMillis(schedule(time = "10:00").copy(createdAt = created), day, zone))
    }

    @Test fun midnightBelongsToItsOwnOccurrenceDay() {
        val due = DoseReminderPolicy.dueMillis(schedule(time = "00:00"), day.plusDays(1), zone)!!
        assertEquals(day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(), due)
    }

    @Test fun morningAndAfternoonRemainUntilLocalMidnight() {
        val morning = DoseReminderPolicy.dueMillis(schedule(), day, zone)!!
        val afternoon = DoseReminderPolicy.dueMillis(schedule(time = "14:00"), day, zone)!!
        val noon = day.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        val midnight = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        assertTrue(DoseReminderPolicy.isPendingToday(morning, noon, zone))
        assertFalse(DoseReminderPolicy.isPendingToday(afternoon, noon, zone))
        for (due in listOf(morning, afternoon)) {
            assertTrue(DoseReminderPolicy.isPendingToday(due, midnight - 1, zone))
            assertFalse(DoseReminderPolicy.isPendingToday(due, midnight, zone))
            assertFalse(DoseReminderPolicy.isPendingToday(due, midnight + 3 * 86_400_000L, zone))
        }
        assertTrue(DoseReminderPolicy.isPendingToday(midnight, midnight, zone))
    }

    @Test fun weeklyScheduleOnlyProducesOccurrencesOnScheduledDay() {
        assertNotNull(DoseReminderPolicy.dueMillis(schedule(type = "WEEKLY"), day.plusDays(7), zone))
        assertNull(DoseReminderPolicy.dueMillis(schedule(type = "WEEKLY"), day.plusDays(1), zone))
    }

    @Test fun nextDoseUsesAllTimesOfSameMedicineAndExcludesOtherMedicines() {
        val schedules = listOf(schedule(), schedule(2, time = "20:00"), schedule(3, medicine = 20, time = "09:00"))
        assertEquals(day.atTime(20, 0), DoseReminderPolicy.nextDose(schedules, 10, day.atTime(8, 30)))
        assertEquals(day.plusDays(1).atTime(8, 0), DoseReminderPolicy.nextDose(schedules, 10, day.atTime(21, 0)))
    }

    @Test fun alarmsPlayOnlyForTheCurrentPendingOccurrence() {
        val schedule = schedule()
        val due = DoseReminderPolicy.dueMillis(schedule, day, zone)!!
        assertTrue(DoseReminderPolicy.isAlarmDue(schedule, 10, due, due, false, zone))
        assertFalse(DoseReminderPolicy.isAlarmDue(schedule, 10, due, due - 1, false, zone))
        assertFalse(DoseReminderPolicy.isAlarmDue(schedule, 10, due, due, true, zone))
        assertFalse(DoseReminderPolicy.isAlarmDue(schedule.copy(reminderTime = "09:00"), 10, due, due, false, zone))
        assertFalse(DoseReminderPolicy.isAlarmDue(schedule.copy(repeatType = "AS_NEEDED"), 10, due, due, false, zone))
        assertFalse(DoseReminderPolicy.isAlarmDue(null, 10, due, due, false, zone))
    }

    @Test fun dueAlarmSaysTheDoseIsDueAndReadsTheSavedDetails() {
        assertEquals("Đã đến giờ uống thuốc. Thuốc mẫu, 1 viên. Uống sau ăn.",
            DoseReminderPolicy.alarmSpeech("Thuốc mẫu", "1 viên", "Uống sau ăn."))
    }

    @Test fun femaleGoogleVoiceSelectionRejectsThePreviouslyPreferredMaleVoice() {
        assertTrue(VietnameseSpeech.isGoogleFemaleVoice("vi-vn-x-vie-local"))
        assertTrue(VietnameseSpeech.isGoogleFemaleVoice("vi-vn-x-vic-network"))
        assertFalse(VietnameseSpeech.isGoogleFemaleVoice("vi-vn-x-vif-local"))
        assertFalse(VietnameseSpeech.isGoogleFemaleVoice("vi-VN-language"))
    }
}
