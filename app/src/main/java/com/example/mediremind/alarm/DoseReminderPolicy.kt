package com.example.mediremind.alarm

import com.example.mediremind.data.local.ActiveSchedule
import com.example.mediremind.data.repository.Recurrence
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

object DoseReminderPolicy {
    const val MISSED_ADVICE = "• Nếu còn xa liều kế tiếp và vẫn trong buổi sáng / chiều / tối của liều đã quên: uống ngay liều đã quên, rồi trở lại lịch bình thường.\n\n" +
        "• Nếu gần giờ liều tiếp theo: bỏ qua liều đã quên, uống liều kế tiếp đúng lịch.\n\n" +
        "• Tuyệt đối không uống gấp đôi liều cùng lúc.\n\n" +
        "Ưu tiên hướng dẫn quên liều của từng thuốc hoặc bác sĩ / dược sĩ. Nếu không rõ có được uống bù hay không, hãy hỏi trước khi uống."

    fun dueMillis(schedule: ActiveSchedule, day: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Long? {
        val time = runCatching { LocalTime.parse(schedule.reminderTime) }.getOrNull() ?: return null
        if (schedule.repeatType == "AS_NEEDED" || !Recurrence.isDue(schedule.repeatType, startDate(schedule, day, zone), day)) return null
        return day.atTime(time).atZone(zone).toInstant().toEpochMilli().takeIf { it >= schedule.createdAt }
    }

    internal fun startDate(schedule: ActiveSchedule, fallback: LocalDate, zone: ZoneId = ZoneId.systemDefault()): LocalDate = when {
        schedule.startDateEpochDay > 0 -> LocalDate.ofEpochDay(schedule.startDateEpochDay)
        schedule.createdAt > 0 -> Instant.ofEpochMilli(schedule.createdAt).atZone(zone).toLocalDate()
        else -> fallback
    }

    fun endOfDayMillis(instant: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        Instant.ofEpochMilli(instant).atZone(zone).toLocalDate().plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()

    fun isPendingToday(due: Long, now: Long, zone: ZoneId = ZoneId.systemDefault()): Boolean =
        due <= now && now < endOfDayMillis(due, zone)

    fun isAlarmDue(schedule: ActiveSchedule?, medicineId: Long, dueAtMillis: Long,
                  nowMillis: Long, isTaken: Boolean, zone: ZoneId = ZoneId.systemDefault()): Boolean {
        if (schedule == null || schedule.medicineId != medicineId || isTaken || dueAtMillis <= 0 || !isPendingToday(dueAtMillis, nowMillis, zone)) return false
        val day = Instant.ofEpochMilli(dueAtMillis).atZone(zone).toLocalDate()
        return dueMillis(schedule, day, zone) == dueAtMillis
    }

    fun alarmSpeech(name: String, dosage: String, instruction: String): String =
        "Đã đến giờ uống thuốc. ${doseDetailsForSpeech(name, dosage, instruction)}"

    fun nextDose(schedules: List<ActiveSchedule>, medicineId: Long, now: LocalDateTime): LocalDateTime? =
        schedules.filter { it.medicineId == medicineId }.mapNotNull { schedule ->
            val time = runCatching { LocalTime.parse(schedule.reminderTime) }.getOrNull() ?: return@mapNotNull null
            val start = startDate(schedule, now.toLocalDate())
            Recurrence.next(schedule.repeatType, start, time, now)
        }.minOrNull()
}
