package com.example.mediremind.alarm

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.*
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.mediremind.MainActivity
import com.example.mediremind.R
import com.example.mediremind.data.local.AppDatabase
import com.example.mediremind.data.local.UserPreferences
import com.example.mediremind.data.local.UserRole
import com.example.mediremind.receiver.AlarmPayload
import com.example.mediremind.receiver.AlarmReceiver
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant
import java.time.ZoneId
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Foreground playback lets both reminders use the alarm stream while the screen is locked. */
class MedicineReminderService : Service() {
    private data class Reminder(val payload: AlarmPayload, val atDoseTime: Boolean)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val waiting = mutableListOf<Reminder>()
    private var playing: Reminder? = null
    private var playbackJob: Job? = null
    private var latestStartId = 0
    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        latestStartId = startId
        if (intent == null) {
            playNext()
            return START_NOT_STICKY
        }
        val atDoseTime = when (intent.action) {
            AlarmReceiver.ACTION_ALARM_TRIGGER -> true
            AlarmReceiver.ACTION_PRE_REMINDER -> false
            else -> {
                if (intent.action == ACTION_SILENCE_ALARM) {
                    waiting.removeAll { it.atDoseTime }
                    if (playing?.atDoseTime == true) playbackJob?.cancel()
                }
                playNext()
                return START_NOT_STICKY
            }
        }

        val reminder = Reminder(AlarmPayload.from(intent), atDoseTime)
        if (playing == null) {
            try {
                startForeground(NOTIFICATION_ID, notification(this, reminder, playbackStatus(reminder)))
            } catch (_: Exception) {
                fallback(this, reminder, "Không khởi động được âm thanh nhắc thuốc. Kiểm tra quyền Báo thức và cài đặt pin.")
                stopSelfResult(startId)
                return START_NOT_STICKY
            }
        }
        waiting += reminder
        _isRunning.value = true
        // A 30-minute reminder for another medicine must not hold up a due alarm.
        if (atDoseTime && playing?.atDoseTime == false) playbackJob?.cancel()
        playNext()
        return START_NOT_STICKY
    }

    private fun playNext() {
        if (playbackJob != null) return
        if (waiting.isEmpty()) {
            _isRunning.value = false
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelfResult(latestStartId)
            return
        }
        val nextAlarm = waiting.indexOfFirst { it.atDoseTime }
        val reminder = waiting.removeAt(nextAlarm.coerceAtLeast(0))
        playing = reminder
        playbackJob = scope.launch {
            try {
                play(reminder)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                fallback(this@MedicineReminderService, reminder, "Không kiểm tra được lịch nhắc. Mở ứng dụng rồi thử lại.")
            }
        }.also { job ->
            job.invokeOnCompletion {
                scope.launch {
                    playing = null
                    playbackJob = null
                    playNext()
                }
            }
        }
    }

    private suspend fun eligiblePayload(reminder: Reminder): AlarmPayload? {
        val payload = reminder.payload
        if (payload.isTest) return payload
        if (UserPreferences(this).userRoleFlow.first() != UserRole.ELDERLY) return null
        return withContext(Dispatchers.IO) {
            val db = AppDatabase.getInstance(this@MedicineReminderService)
            val schedule = db.medicineDao().getActiveSchedules().firstOrNull { it.scheduleId == payload.scheduleId }
                ?: return@withContext null
            val day = Instant.ofEpochMilli(payload.dueAtMillis).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
            val isTaken = db.doseLogDao().getDoseLog(payload.scheduleId, day)?.isTaken == true
            val now = System.currentTimeMillis()
            val eligible = if (reminder.atDoseTime) {
                DoseReminderPolicy.isAlarmDue(schedule, payload.medicineId, payload.dueAtMillis, now, isTaken)
            } else {
                PreDoseReminder.isEligible(schedule, payload.medicineId, payload.reminderTime, payload.dueAtMillis, now, isTaken)
            }
            if (!eligible) return@withContext null
            payload.copy(medicineName = schedule.medicineName, dosage = schedule.dosage,
                instruction = schedule.instruction, reminderTime = schedule.reminderTime)
        }
    }

    private suspend fun play(reminder: Reminder) {
        val payload = eligiblePayload(reminder) ?: return
        val audio = getSystemService(AudioManager::class.java)
        val processingJob = currentCoroutineContext()[Job]!!
        val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(VietnameseSpeech.audioAttributes())
            .setOnAudioFocusChangeListener { if (it == AudioManager.AUDIOFOCUS_LOSS || it == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) processingJob.cancel() }
            .build()
        val speech = VietnameseSpeech(this)
        var wake: PowerManager.WakeLock? = null
        var watcher: Job? = null
        var expiry: Job? = null
        val ledger = PreReminderLedger(this)
        try {
            withTimeout(50_000) {
                val hasFocus = audio.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
                check(hasFocus || reminder.atDoseTime) {
                    "Chưa phát được lời nhắc do âm thanh đang bận. Kiểm tra âm lượng Báo thức và nghe thử lại."
                }
                if (!payload.isTest && !ledger.claim(payload.scheduleId, payload.dueAtMillis, System.currentTimeMillis(), reminder.atDoseTime)) return@withTimeout
                wake = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "$packageName:medicine-reminder")
                    .apply { acquire(55_000) }
                if (!payload.isTest) {
                    val db = AppDatabase.getInstance(this@MedicineReminderService)
                    val day = Instant.ofEpochMilli(payload.dueAtMillis).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
                    watcher = scope.launch {
                        db.doseLogDao().observeDoseLogsByDay(day).first { logs -> logs.any { it.scheduleId == payload.scheduleId && it.isTaken } }
                        processingJob.cancel()
                    }
                    if (!reminder.atDoseTime) {
                        expiry = scope.launch {
                            delay((payload.dueAtMillis - System.currentTimeMillis()).coerceAtLeast(1L))
                            processingJob.cancel()
                        }
                    }
                }
                if (reminder.atDoseTime) {
                    try {
                        AlarmSoundController.start(this@MedicineReminderService)
                        delay(ALARM_RING_MILLIS)
                    } finally {
                        AlarmSoundController.stop()
                    }
                } else {
                    vibrateTwice()
                    playTing()
                }
                val voice = speech.initialize()
                val current = eligiblePayload(reminder) ?: return@withTimeout
                val text = if (reminder.atDoseTime) {
                    DoseReminderPolicy.alarmSpeech(current.medicineName, current.dosage, current.instruction)
                } else {
                    PreDoseReminder.speech(current.reminderTime ?: "08:00", current.medicineName, current.dosage, current.instruction)
                }
                speech.speak(text)
                val label = if (reminder.atDoseTime) "Đã phát báo thức đúng giờ" else "Đã phát lời nhắc trước giờ uống"
                ledger.status("$label bằng giọng nữ Google tiếng Việt" + if (voice.offline) " ngoại tuyến." else " qua mạng.")
            }
        } catch (cancelled: CancellationException) {
            if (cancelled is TimeoutCancellationException) fallback(this, reminder, "Giọng đọc phản hồi quá lâu. Kiểm tra gói giọng tiếng Việt rồi nghe thử lại.")
            else throw cancelled
        } catch (failure: Exception) {
            fallback(this, reminder, if (failure is IllegalStateException) failure.message.orEmpty() else "Không phát được lời nhắc. Kiểm tra âm lượng và giọng tiếng Việt rồi nghe thử lại.")
        } finally {
            watcher?.cancel(); expiry?.cancel()
            speech.close()
            audio.abandonAudioFocusRequest(focus)
            wake?.let { if (it.isHeld) it.release() }
        }
    }

    private fun vibrateTwice() {
        val vibrator = if (Build.VERSION.SDK_INT >= 31) getSystemService(VibratorManager::class.java).defaultVibrator
            else @Suppress("DEPRECATION") getSystemService(Vibrator::class.java)
        vibrator?.vibrate(VibrationEffect.createWaveform(PreDoseReminder.VIBRATION_PATTERN, -1), VietnameseSpeech.audioAttributes())
    }

    private suspend fun playTing() = suspendCancellableCoroutine<Unit> { continuation ->
        val player = MediaPlayer()
        fun release() { runCatching { player.release() } }
        continuation.invokeOnCancellation { release() }
        try {
            player.setAudioAttributes(VietnameseSpeech.audioAttributes())
            resources.openRawResourceFd(R.raw.reminder_ting).use { player.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            player.setVolume(1f, 1f)
            player.isLooping = false
            player.setOnCompletionListener { release(); if (continuation.isActive) continuation.resume(Unit) }
            player.setOnErrorListener { _, _, _ -> release(); if (continuation.isActive) continuation.resumeWithException(IllegalStateException("Không phát được tiếng báo. Kiểm tra âm lượng Báo thức.")); true }
            player.setOnPreparedListener { it.start() }
            player.prepareAsync()
        } catch (failure: Exception) { release(); if (continuation.isActive) continuation.resumeWithException(failure) }
    }

    override fun onDestroy() { scope.cancel(); _isRunning.value = false; super.onDestroy() }

    companion object {
        const val CHANNEL_ID = "pre-dose-voice"
        private const val NOTIFICATION_ID = 0x70524
        private const val ALARM_RING_MILLIS = 4_000L
        private const val ACTION_SILENCE_ALARM = "com.example.mediremind.action.SILENCE_ALARM"
        private val _isRunning = MutableStateFlow(false)
        val isRunning = _isRunning.asStateFlow()
        fun start(context: Context, payload: AlarmPayload, atDoseTime: Boolean = false) {
            val action = if (atDoseTime) AlarmReceiver.ACTION_ALARM_TRIGGER else AlarmReceiver.ACTION_PRE_REMINDER
            val intent = payload.toReceiverIntent(context, action).setClass(context, MedicineReminderService::class.java)
            try { ContextCompat.startForegroundService(context, intent) }
            catch (_: Exception) { fallback(context, Reminder(payload, atDoseTime), "Không phát được âm thanh nền. Kiểm tra quyền Báo thức và cài đặt pin.") }
        }

        fun silenceDueAlarms(context: Context) {
            if (!isRunning.value) return
            runCatching {
                context.startService(Intent(context, MedicineReminderService::class.java).setAction(ACTION_SILENCE_ALARM))
            }
        }

        private fun playbackStatus(reminder: Reminder) =
            if (reminder.atDoseTime) "Đang phát báo thức uống thuốc" else "Đang phát lời nhắc trước giờ uống"

        private fun notification(context: Context, reminder: Reminder, text: String): Notification {
            val payload = reminder.payload
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Phát âm thanh nhắc uống thuốc", NotificationManager.IMPORTANCE_LOW).apply {
                setSound(null, null); enableVibration(false)
            })
            val open = PendingIntent.getActivity(context, 0,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            return NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_medicine)
                .setLargeIcon(BitmapFactory.decodeResource(context.resources, R.drawable.ic_notification_art))
                .setContentTitle(when {
                    payload.isTest -> "Nghe thử âm thanh nhắc thuốc"
                    reminder.atDoseTime -> "Đến giờ uống thuốc • ${payload.medicineName}"
                    else -> "Sắp đến ${payload.reminderTime} • ${payload.medicineName}"
                })
                .setContentText(text).setStyle(NotificationCompat.BigTextStyle().bigText("${payload.dosage}. $text"))
                .setCategory(if (reminder.atDoseTime) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setContentIntent(open).setSilent(true).setAutoCancel(true).build()
        }
        private fun fallback(context: Context, reminder: Reminder, message: String) {
            val payload = reminder.payload
            PreReminderLedger(context).status(message)
            if (!payload.isTest) {
                // Due doses already have an ongoing notification handled by PendingDoseReminders.
                val now = System.currentTimeMillis()
                if (reminder.atDoseTime || now < payload.dueAtMillis - PreDoseReminder.LEAD_MILLIS || now >= payload.dueAtMillis) return
            }
            if (NotificationManagerCompat.from(context).areNotificationsEnabled()) {
                @Suppress("MissingPermission")
                fun notify() { NotificationManagerCompat.from(context).notify("pre-dose-failed", payload.scheduleId.toInt(), notification(context, reminder, message)) }
                runCatching { notify() }
            }
        }
    }
}
