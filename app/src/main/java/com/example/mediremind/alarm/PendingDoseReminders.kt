package com.example.mediremind.alarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.mediremind.MainActivity
import com.example.mediremind.R
import com.example.mediremind.data.local.AppDatabase
import com.example.mediremind.data.local.UserPreferences
import com.example.mediremind.data.local.UserRole
import com.example.mediremind.receiver.AlarmPayload
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

data class PendingDose(val payload: AlarmPayload, val nextDose: LocalDateTime?) {
    val key get() = "${payload.scheduleId}:${payload.dueAtMillis}"
    val dateEpochDay get() = Instant.ofEpochMilli(payload.dueAtMillis).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
}

/** Notification keys are retained only to cancel reminders which have expired or been confirmed. */
object PendingDoseReminders {
    private const val CHANNEL = "pending-medicine-doses"
    private const val PRE_CHANNEL = "upcoming-medicine-doses"
    private const val ID = 1
    private val lock = Mutex()
    private val _pending = MutableStateFlow<List<PendingDose>>(emptyList())
    val pending = _pending.asStateFlow()

    suspend fun refresh(context: Context, database: AppDatabase = AppDatabase.getInstance(context)) = lock.withLock {
        if (UserPreferences(context).userRoleFlow.first() != UserRole.ELDERLY) {
            _pending.value = emptyList()
            return@withLock
        }
        val preferences = context.getSharedPreferences("pending-dose-reminders", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val schedules = database.medicineDao().getActiveSchedules()
        val previous = preferences.getStringSet("occurrences", emptySet()).orEmpty().toSet()
        val takenToday = database.doseLogDao().getDoseLogsByDay(today.toEpochDay())
            .filter { it.isTaken }.mapTo(mutableSetOf()) { it.scheduleId }
        val pending = schedules.mapNotNull { schedule ->
            val due = DoseReminderPolicy.dueMillis(schedule, today, zone) ?: return@mapNotNull null
            if (!DoseReminderPolicy.isPendingToday(due, now, zone) ||
                schedule.scheduleId in takenToday) return@mapNotNull null
            PendingDose(AlarmPayload(schedule.scheduleId, schedule.medicineId, schedule.medicineName, schedule.dosage,
                schedule.instruction, schedule.reminderTime, false, due),
                DoseReminderPolicy.nextDose(schedules, schedule.medicineId, LocalDateTime.now()))
        }.sortedBy { it.payload.dueAtMillis }
        _pending.value = pending
        val keys = pending.map { it.key }.toSet()
        val manager = NotificationManagerCompat.from(context)
        (previous - keys).forEach { manager.cancel(it, ID) }
        val previousUpcoming = preferences.getStringSet("upcoming", emptySet()).orEmpty()
        val upcoming = mutableSetOf<String>()
        schedules.forEach { schedule ->
            // Remove pre-reminders as soon as the window ends or the dose is confirmed.
            val day = today.plusDays(if (runCatching { java.time.LocalTime.parse(schedule.reminderTime) < java.time.LocalTime.now() }.getOrDefault(false)) 1 else 0)
            val due = DoseReminderPolicy.dueMillis(schedule, day, zone)
            val taken = database.doseLogDao().getDoseLog(schedule.scheduleId, day.toEpochDay())?.isTaken == true
            if (due != null && !taken && now >= due - PreDoseReminder.LEAD_MILLIS && now < due) {
                upcoming += schedule.scheduleId.toString()
                showUpcoming(context, AlarmPayload(schedule.scheduleId, schedule.medicineId, schedule.medicineName,
                    schedule.dosage, schedule.instruction, schedule.reminderTime, false, due))
            } else {
                manager.cancel("upcoming:${schedule.scheduleId}", ID)
                manager.cancel("pre-dose-failed", schedule.scheduleId.toInt())
            }
            // Discard notifications with the obsolete lock-screen confirmation/snooze actions.
            manager.cancel(schedule.scheduleId.toInt())
        }
        (previousUpcoming - upcoming).forEach { manager.cancel("upcoming:$it", ID) }
        pending.forEach { showPending(context, it, it.key !in previous) }
        preferences.edit().putStringSet("occurrences", keys).putStringSet("upcoming", upcoming).remove("checked-at").commit()
    }

    private fun openApp(context: Context, key: String): PendingIntent = PendingIntent.getActivity(context, 0,
        Intent(context, MainActivity::class.java).setData(Uri.parse("mediremind://dose/$key"))
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun channel(context: Context, id: String, name: String) {
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(id, name, NotificationManager.IMPORTANCE_HIGH).apply {
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            })
    }

    @Suppress("MissingPermission")
    private fun showPending(context: Context, dose: PendingDose, isNew: Boolean) {
        channel(context, CHANNEL, "Thuốc đến giờ / quên uống")
        val payload = dose.payload
        val date = Instant.ofEpochMilli(payload.dueAtMillis).atZone(ZoneId.systemDefault())
            .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm dd/MM"))
        val text = "${payload.medicineName} • ${payload.dosage} • Lịch $date. Mở app để xác nhận đã uống. Không uống gấp đôi liều."
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification_medicine)
            .setLargeIcon(BitmapFactory.decodeResource(context.resources, R.drawable.ic_notification_art))
            .setContentTitle("Thuốc đến giờ / chưa xác nhận đã uống")
            .setContentText(text).setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openApp(context, dose.key)).setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC).setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOngoing(true).setAutoCancel(false).setOnlyAlertOnce(true).setSilent(!isNew)
            .setTimeoutAfter((DoseReminderPolicy.endOfDayMillis(payload.dueAtMillis) - System.currentTimeMillis()).coerceAtLeast(1))
            .setWhen(payload.dueAtMillis).build()
        if (NotificationManagerCompat.from(context).areNotificationsEnabled())
            NotificationManagerCompat.from(context).notify(dose.key, ID, notification)
    }

    @Suppress("MissingPermission")
    fun showUpcoming(context: Context, payload: AlarmPayload) {
        val now = System.currentTimeMillis()
        if (now < payload.dueAtMillis - PreDoseReminder.LEAD_MILLIS || now >= payload.dueAtMillis) return
        channel(context, PRE_CHANNEL, "Thuốc sắp đến lịch trong 30 phút")
        val text = "${payload.medicineName} • ${payload.dosage} • Uống lúc ${payload.reminderTime}"
        val notification = NotificationCompat.Builder(context, PRE_CHANNEL)
            .setSmallIcon(R.drawable.ic_notification_medicine)
            .setLargeIcon(BitmapFactory.decodeResource(context.resources, R.drawable.ic_notification_art))
            .setContentTitle("Sắp đến lịch uống thuốc").setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text)).setContentIntent(openApp(context, "upcoming:${payload.scheduleId}"))
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC).setAutoCancel(true).setOnlyAlertOnce(true)
            .setTimeoutAfter(payload.dueAtMillis - now).build()
        if (NotificationManagerCompat.from(context).areNotificationsEnabled())
            NotificationManagerCompat.from(context).notify("upcoming:${payload.scheduleId}", ID, notification)
    }
}
