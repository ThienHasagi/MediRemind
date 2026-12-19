package com.example.mediremind.alarm

import com.example.mediremind.data.local.ActiveSchedule
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

object PreDoseReminder {
    const val LEAD_MILLIS = 30 * 60 * 1000L
    // Two finite pulses, never a repeating vibration.
    val VIBRATION_PATTERN get() = longArrayOf(0, 180, 160, 180)

    fun triggerAt(dueAtMillis: Long, nowMillis: Long): Long? =
        (dueAtMillis - LEAD_MILLIS).takeIf { it > nowMillis }

    fun speech(time: String, name: String, dosage: String, instruction: String): String {
        val parsed = LocalTime.parse(time)
        val clock = "${parsed.hour} giờ" + if (parsed.minute == 0) "" else " ${parsed.minute} phút"
        return "Sắp đến $clock. ${doseDetailsForSpeech(name, dosage, instruction)}"
    }

    fun isEligible(schedule: ActiveSchedule?, medicineId: Long, time: String?, dueAtMillis: Long,
                   nowMillis: Long, isTaken: Boolean, zone: ZoneId = ZoneId.systemDefault()): Boolean {
        if (schedule == null || schedule.medicineId != medicineId || isTaken || schedule.repeatType == "AS_NEEDED") return false
        if (nowMillis < dueAtMillis - LEAD_MILLIS || nowMillis >= dueAtMillis) return false
        val due = Instant.ofEpochMilli(dueAtMillis).atZone(zone)
        return schedule.reminderTime == time && DoseReminderPolicy.dueMillis(schedule, due.toLocalDate(), zone) == dueAtMillis
    }
}

internal fun doseDetailsForSpeech(name: String, dosage: String, instruction: String): String {
    fun clean(value: String) = value.trim().replace(Regex("\\s+"), " ")
    val details = listOf(clean(name), clean(dosage)).filter(String::isNotEmpty).joinToString(", ")
    val note = clean(instruction).let {
        // Keep a complete short instruction. Never truncate a medical warning or invent a summary.
        if (it.isEmpty() || (it.length <= 80 && it.split(' ').size <= 16)) it
        else "Xem lưu ý trong ứng dụng."
    }
    return "$details." + if (note.isEmpty()) "" else " $note" + if (note.last() in ".!?…") "" else "."
}
