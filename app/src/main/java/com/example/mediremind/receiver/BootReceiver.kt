package com.example.mediremind.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.mediremind.alarm.AndroidAlarmScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in setOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
                Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
                "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED")) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { AndroidAlarmScheduler(context).rescheduleAll() }
            catch (_: Exception) {
                com.example.mediremind.alarm.PreReminderLedger(context).status("Chưa đặt lại được lịch nhắc. Mở app để kiểm tra quyền Báo thức.")
            } finally { pendingResult.finish() }
        }
    }
}
