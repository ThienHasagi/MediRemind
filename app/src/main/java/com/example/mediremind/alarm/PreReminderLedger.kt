package com.example.mediremind.alarm

import android.content.Context

/** Duplicate broadcasts or process restarts do not speak the same occurrence twice. */
class PreReminderLedger(context: Context) {
    private val preferences = context.getSharedPreferences("pre-dose-reminders", Context.MODE_PRIVATE)
    @Synchronized fun claim(scheduleId: Long, dueAtMillis: Long, nowMillis: Long, atDoseTime: Boolean = false): Boolean {
        val prefix = if (atDoseTime) "alarm-played:" else "played:"
        val key = "$prefix$scheduleId:$dueAtMillis"
        if (preferences.contains(key)) return false
        val editor = preferences.edit()
        preferences.all.filter { (key, value) ->
            (key.startsWith("played:") || key.startsWith("alarm-played:")) &&
                value is Long && value < nowMillis - 32L * 24 * 60 * 60 * 1000
        }
            .keys.forEach(editor::remove)
        return editor.putLong(key, nowMillis).commit()
    }
    fun status(message: String) { preferences.edit().putString("voice-status", message).commit() }
}
