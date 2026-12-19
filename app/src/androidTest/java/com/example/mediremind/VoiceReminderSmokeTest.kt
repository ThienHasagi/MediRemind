package com.example.mediremind

import android.app.*
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import androidx.room.Room
import com.example.mediremind.alarm.*
import com.example.mediremind.data.local.*
import com.example.mediremind.receiver.AlarmPayload
import com.example.mediremind.receiver.AlarmReceiver
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID

/** Synthetic alarms and a separate in-memory cabinet; never marks a real dose or edits patient data. */
class VoiceReminderSmokeTest(private val instrumentation: Instrumentation) {
    fun run(playAudio: Boolean, lockedDose: Boolean) {
        val context = instrumentation.targetContext
        val report = Bundle()
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        val scheduler = AndroidAlarmScheduler(context, database)
        val scheduleId = 8_765_432L
        var previewIntent: PendingIntent? = null
        try {
            runBlocking {
                withTimeout(180_000) {
                    val ledgerId = -UUID.randomUUID().mostSignificantBits.coerceAtLeast(1L)
                    val now = System.currentTimeMillis()
                    val ledger = PreReminderLedger(context)
                    check(ledger.claim(ledgerId, now + 300_000, now))
                    check(!PreReminderLedger(context).claim(ledgerId, now + 300_000, now))
                    check(ledger.claim(ledgerId, now + 400_000, now))
                    check(ledger.claim(ledgerId, now + 300_000, now, atDoseTime = true))
                    check(!ledger.claim(ledgerId, now + 300_000, now, atDoseTime = true))

                    context.resources.openRawResource(R.raw.reminder_ting).use {
                        val header = ByteArray(12)
                        check(it.read(header) == 12 && String(header, 0, 4, Charsets.US_ASCII) == "RIFF" && String(header, 8, 4, Charsets.US_ASCII) == "WAVE")
                    }
                    val manager = context.getSystemService(AlarmManager::class.java)
                    check(android.os.Build.VERSION.SDK_INT < 31 || manager.canScheduleExactAlarms()) { "Exact alarm permission required for device alarm test" }
                    val medicineId = database.medicineDao().insertMedicine(MedicineEntity(name = "Synthetic voice fixture", dosage = "Test only", instruction = "Synthetic data"))
                    val time = LocalTime.now().plusHours(2).withSecond(0).withNano(0).toString()
                    database.medicineDao().insertSchedule(ScheduleEntity(id = scheduleId, medicineId = medicineId, reminderTime = time))
                    scheduler.rescheduleAll()
                    fun pending(action: String): PendingIntent? = PendingIntent.getBroadcast(context, scheduleId.toInt(),
                        Intent(context, AlarmReceiver::class.java).setAction(action).setData(Uri.Builder()
                            .scheme("mediremind").authority("alarm").appendPath(action).appendPath(scheduleId.toString()).build()),
                        PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
                    val pre = pending(AlarmReceiver.ACTION_PRE_REMINDER)
                    val due = pending(AlarmReceiver.ACTION_ALARM_TRIGGER)
                    check(pre != null && due != null && pre != due)
                    scheduler.rescheduleAll()
                    check(pending(AlarmReceiver.ACTION_PRE_REMINDER) == pre && pending(AlarmReceiver.ACTION_ALARM_TRIGGER) == due)
                    scheduler.cancel(scheduleId)

                    val tomorrow = LocalDate.now().plusDays(1)
                    val dueAt = tomorrow.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    val payload = AlarmPayload(scheduleId, medicineId, "Synthetic", "1 viên", "Test", "00:00", false, dueAt)
                    check(AlarmPayload.from(payload.toReceiverIntent(context, AlarmReceiver.ACTION_PRE_REMINDER)) == payload)

                    if (playAudio) {
                        val started = async(start = CoroutineStart.UNDISPATCHED) {
                            withTimeout(20_000) { MedicineReminderService.isRunning.first { it } }
                        }
                        val preview = AlarmPayload(-900, -900, "Thuốc mẫu", "1 viên", "Đây là lời nhắc mẫu.", "08:00", true, now + 300_000)
                        previewIntent = PendingIntent.getBroadcast(context, -900,
                            preview.toReceiverIntent(context, AlarmReceiver.ACTION_PRE_REMINDER).setData(Uri.parse("mediremind://voice-smoke-test")),
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                        manager.setAlarmClock(AlarmManager.AlarmClockInfo(System.currentTimeMillis() + 2_000, null), previewIntent!!)
                        started.await()
                        withTimeout(60_000) { MedicineReminderService.isRunning.first { !it } }
                        val status = context.getSharedPreferences("pre-dose-reminders", Context.MODE_PRIVATE).getString("voice-status", "").orEmpty()
                        check(status.isNotBlank())
                        report.putString("voiceStatus", status)
                    }
                    if (lockedDose) report.putString("lockedDoseStatus", checkLockedDose(context))
                }
            }
            val preStatus = report.getString("voiceStatus")?.let { " Early reminder: $it" }.orEmpty()
            val lockedStatus = report.getString("lockedDoseStatus")?.let { " Alarm stream active while locked. $it" }.orEmpty()
            report.putString("stream", "PASS: separate pre/due alarm identities; idempotent rescheduling; persisted dedupe; original WAV; due-date payload.$preStatus$lockedStatus\n")
            instrumentation.finish(Activity.RESULT_OK, report)
        } catch (failure: Exception) {
            report.putString("stream", "FAIL: Voice reminder (${failure.javaClass.simpleName}); " + failure.stackTrace.take(4).joinToString { "${it.className}:${it.lineNumber}" } + "\n")
            instrumentation.finish(Activity.RESULT_CANCELED, report)
        } finally {
            scheduler.cancel(scheduleId)
            previewIntent?.let { context.getSystemService(AlarmManager::class.java).cancel(it); it.cancel() }
            database.close()
        }
    }

    // Opt-in on a clean test install with the screen turned off via adb.
    private suspend fun checkLockedDose(context: Context): String {
        val database = AppDatabase.getInstance(context)
        val preferences = UserPreferences(context)
        check(database.medicineDao().countMedicines() == 0 && preferences.userRoleFlow.first() == UserRole.NONE)
        val power = context.getSystemService(PowerManager::class.java)
        check(!power.isInteractive) { "Turn off the test device screen before running the locked dose test" }

        val due = LocalDateTime.now().plusSeconds(8).plusMinutes(1).withSecond(0).withNano(0)
        val medicineId = database.medicineDao().insertMedicineWithSchedules(
            MedicineEntity(name = "Thuốc mẫu", dosage = "1 viên", instruction = "Đây là báo thức mẫu.",
                startDateEpochDay = due.toLocalDate().toEpochDay()),
            listOf(due.toLocalTime().toString())
        )
        val scheduler = AndroidAlarmScheduler(context)
        val scheduleId = database.medicineDao().getSchedulesForMedicine(medicineId).single().id
        val audio = context.getSystemService(AudioManager::class.java)
        try {
            preferences.saveRole(UserRole.ELDERLY)
            PreReminderLedger(context).status("")
            scheduler.rescheduleAll()
            withTimeout(75_000) { MedicineReminderService.isRunning.first { it } }
            withTimeout(8_000) {
                while (audio.activePlaybackConfigurations.none { it.audioAttributes.usage == AudioAttributes.USAGE_ALARM }) {
                    delay(50)
                }
            }
            check(!power.isInteractive)
            withTimeout(60_000) { MedicineReminderService.isRunning.first { !it } }
            check(PendingDoseReminders.pending.value.any { it.payload.scheduleId == scheduleId })
            return context.getSharedPreferences("pre-dose-reminders", Context.MODE_PRIVATE).getString("voice-status", "").orEmpty()
        } finally {
            withContext(NonCancellable) {
                scheduler.cancel(scheduleId)
                database.medicineDao().deleteMedicineById(medicineId)
                PendingDoseReminders.refresh(context, database)
                preferences.saveRole(UserRole.NONE)
            }
        }
    }
}
