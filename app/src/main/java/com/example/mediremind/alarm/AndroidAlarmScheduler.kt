package com.example.mediremind.alarm

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.mediremind.data.local.ActiveSchedule
import com.example.mediremind.data.local.AppDatabase
import com.example.mediremind.receiver.AlarmReceiver
import com.example.mediremind.data.repository.Recurrence
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class AndroidAlarmScheduler(
    private val context: Context,
    private val database: AppDatabase = AppDatabase.getInstance(context)
) : AlarmScheduler {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    override fun schedule(
        scheduleId: Long,
        medicineId: Long,
        medicineName: String,
        dosage: String,
        instruction: String,
        time: String
    ) {
        val triggerAtMillis = nextTriggerMillis(time)
        scheduleAt(
            scheduleId = scheduleId,
            medicineId = medicineId,
            medicineName = medicineName,
            dosage = dosage,
            instruction = instruction,
            triggerAtMillis = triggerAtMillis,
            reminderTime = time,
            isTest = false
        )
    }

    override fun scheduleAfterDelay(
        scheduleId: Long,
        medicineId: Long,
        medicineName: String,
        dosage: String,
        instruction: String,
        delayMillis: Long,
        isTest: Boolean
    ) {
        scheduleAt(
            scheduleId = scheduleId,
            medicineId = medicineId,
            medicineName = medicineName,
            dosage = dosage,
            instruction = instruction,
            triggerAtMillis = System.currentTimeMillis() + delayMillis,
            reminderTime = null,
            isTest = isTest
        )
    }

    override fun cancel(scheduleId: Long) {
        // Cancel legacy identities too when upgrading from an older app version.
        alarmManager.cancel(pendingIntent(scheduleId, emptyAlarmIntent(scheduleId)))
        alarmManager.cancel(pendingIntent(scheduleId, alarmIntent(scheduleId, AlarmReceiver.ACTION_ALARM_TRIGGER)))
        alarmManager.cancel(pendingIntent(scheduleId, alarmIntent(scheduleId, AlarmReceiver.ACTION_PRE_REMINDER)))
    }

    override suspend fun rescheduleAll() {
        rescheduleLock.withLock {
            PendingDoseReminders.refresh(context, database)
            database.medicineDao().getActiveSchedules().forEach { reschedule(it) }
        }
    }

    suspend fun rescheduleAfterAlarm(scheduleId: Long) {
        rescheduleLock.withLock {
            PendingDoseReminders.refresh(context, database)
            // Other alarms may be firing this minute too.
            database.medicineDao().getActiveSchedules().firstOrNull { it.scheduleId == scheduleId }?.let { reschedule(it) }
        }
    }

    private suspend fun reschedule(schedule: ActiveSchedule) {
        val time = runCatching { LocalTime.parse(schedule.reminderTime) }.getOrNull()
        if (time == null) {
            cancel(schedule.scheduleId)
            return
        }
        val now = LocalDateTime.now()
        val start = DoseReminderPolicy.startDate(schedule, now.toLocalDate())
        var next = Recurrence.next(schedule.repeatType, start, time, now)
        while (next != null && database.doseLogDao().getDoseLog(schedule.scheduleId, next.toLocalDate().toEpochDay())?.isTaken == true) {
            next = Recurrence.next(schedule.repeatType, start, time, next)
        }
        if (next == null) {
            cancel(schedule.scheduleId)
            return
        }
        // Replacing the same pending intent updates future alarms without a cancel/recreate gap.
        scheduleAt(
            scheduleId = schedule.scheduleId,
            medicineId = schedule.medicineId,
            medicineName = schedule.medicineName,
            dosage = schedule.dosage,
            instruction = schedule.instruction,
            triggerAtMillis = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
            reminderTime = schedule.reminderTime,
            isTest = false
        )
    }

    private fun scheduleAt(
        scheduleId: Long,
        medicineId: Long,
        medicineName: String,
        dosage: String,
        instruction: String,
        triggerAtMillis: Long,
        reminderTime: String?,
        isTest: Boolean
    ) {
        if (!canScheduleExactAlarms()) return

        alarmManager.cancel(pendingIntent(scheduleId, emptyAlarmIntent(scheduleId)))

        val intent = alarmIntent(scheduleId, AlarmReceiver.ACTION_ALARM_TRIGGER).apply {
            putExtra(AlarmReceiver.EXTRA_SCHEDULE_ID, scheduleId)
            putExtra(AlarmReceiver.EXTRA_MEDICINE_ID, medicineId)
            putExtra(AlarmReceiver.EXTRA_MEDICINE_NAME, medicineName)
            putExtra(AlarmReceiver.EXTRA_DOSAGE, dosage)
            putExtra(AlarmReceiver.EXTRA_INSTRUCTION, instruction)
            putExtra(AlarmReceiver.EXTRA_REMINDER_TIME, reminderTime)
            putExtra(AlarmReceiver.EXTRA_IS_TEST, isTest)
            putExtra(AlarmReceiver.EXTRA_DUE_AT_MILLIS, triggerAtMillis)
        }

        // User-visible alarm clocks are exempt from Doze's allow-while-idle quota.
        // Keep both the pre-reminder and the due alarm reliable in Doze.
        val open = PendingIntent.getActivity(context, 0,
            Intent(context, com.example.mediremind.MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAtMillis, open), pendingIntent(scheduleId, intent))
        val preAt = if (!isTest && reminderTime != null) PreDoseReminder.triggerAt(triggerAtMillis, System.currentTimeMillis()) else null
        if (preAt != null) {
            val preIntent = Intent(intent).apply {
                action = AlarmReceiver.ACTION_PRE_REMINDER
                data = identity(scheduleId, AlarmReceiver.ACTION_PRE_REMINDER)
            }
            alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(preAt, open), pendingIntent(scheduleId, preIntent))
        } else {
            alarmManager.cancel(pendingIntent(scheduleId, alarmIntent(scheduleId, AlarmReceiver.ACTION_PRE_REMINDER)))
        }
    }

    private fun pendingIntent(scheduleId: Long, intent: Intent): PendingIntent {
        return PendingIntent.getBroadcast(
            context,
            scheduleId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun emptyAlarmIntent(scheduleId: Long): Intent {
        return Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_ALARM_TRIGGER
            putExtra(AlarmReceiver.EXTRA_SCHEDULE_ID, scheduleId)
        }
    }

    private fun identity(scheduleId: Long, action: String) = android.net.Uri.Builder()
        .scheme("mediremind").authority("alarm").appendPath(action).appendPath(scheduleId.toString()).build()

    private fun alarmIntent(scheduleId: Long, action: String) = Intent(context, AlarmReceiver::class.java).apply {
        this.action = action
        data = identity(scheduleId, action)
        putExtra(AlarmReceiver.EXTRA_SCHEDULE_ID, scheduleId)
    }

    private fun canScheduleExactAlarms(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.SCHEDULE_EXACT_ALARM
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            return true
        }
        return alarmManager.canScheduleExactAlarms()
    }

    private fun nextTriggerMillis(time: String): Long {
        val reminderTime = LocalTime.parse(time)
        var triggerDateTime = LocalDateTime.of(LocalDate.now(), reminderTime)
        if (!triggerDateTime.isAfter(LocalDateTime.now())) {
            triggerDateTime = triggerDateTime.plusDays(1)
        }
        return triggerDateTime
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
    }

    private companion object {
        val rescheduleLock = Mutex()
    }
}
