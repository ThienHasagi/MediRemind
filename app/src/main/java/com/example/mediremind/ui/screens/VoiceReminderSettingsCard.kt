package com.example.mediremind.ui.screens

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.mediremind.alarm.MedicineReminderService
import com.example.mediremind.alarm.VietnameseSpeech
import com.example.mediremind.receiver.AlarmPayload
import kotlinx.coroutines.CancellationException

@Composable
fun VoiceReminderSettingsCard() {
    val context = LocalContext.current
    var expanded by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    if (!expanded) {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Cài đặt âm thanh")
        }
        return
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var revision by remember { mutableIntStateOf(0) }
    var voiceStatus by remember { mutableStateOf("Đang kiểm tra giọng tiếng Việt…") }
    val preferences = remember { context.getSharedPreferences("pre-dose-reminders", Context.MODE_PRIVATE) }
    var lastStatus by remember { mutableStateOf(preferences.getString("voice-status", "").orEmpty()) }
    val busy by MedicineReminderService.isRunning.collectAsStateWithLifecycle()
    DisposableEffect(lifecycle, preferences) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) revision++ }
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == "voice-status") lastStatus = preferences.getString(key, "").orEmpty()
        }
        lifecycle.addObserver(observer)
        preferences.registerOnSharedPreferenceChangeListener(listener)
        onDispose { lifecycle.removeObserver(observer); preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    LaunchedEffect(revision) {
        val speech = VietnameseSpeech(context)
        try {
            val selected = speech.initialize()
            voiceStatus = "Giọng nữ Google tiếng Việt" +
                if (selected.offline) ", đã có dữ liệu ngoại tuyến." else ", cần mạng. Nên tải giọng ngoại tuyến."
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { voiceStatus = "Hãy tải giọng nữ tiếng Việt của Google rồi bấm Nghe thử." }
        finally { speech.close() }
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { expanded = false }) { Text("Thu gọn cài đặt âm thanh") }
            Text("Trước 30 phút có tiếng ting và lời nhắc. Đến giờ uống có chuông báo thức và lời nhắc.")
            Text(voiceStatus)
            Text("Âm lượng dùng mức Báo thức của điện thoại. Hãy nghe thử để chỉnh cho rõ.")
            if (lastStatus.isNotBlank()) Text(lastStatus)
            val preview = AlarmPayload(-500, -500, "Thuốc mẫu", "1 viên", "Đây là lời nhắc mẫu.", "08:00", true)
            Button(onClick = { MedicineReminderService.start(context, preview) }, enabled = !busy) {
                Text("Nghe thử nhắc trước 30 phút")
            }
            Button(onClick = { MedicineReminderService.start(context, preview, atDoseTime = true) }, enabled = !busy) {
                Text("Nghe thử báo thức đúng giờ")
            }
            TextButton(onClick = {
                val install = Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).setPackage(VietnameseSpeech.GOOGLE_ENGINE)
                runCatching { context.startActivity(install) }.onFailure {
                    runCatching { context.startActivity(Intent("com.android.settings.TTS_SETTINGS")) }
                        .onFailure { voiceStatus = "Mở Cài đặt điện thoại → Chuyển văn bản thành giọng nói để cài giọng tiếng Việt." }
                }
            }) { Text("Tải giọng nữ Google tiếng Việt") }
            TextButton(onClick = {
                runCatching { context.startActivity(Intent(Settings.ACTION_SOUND_SETTINGS)) }
                    .onFailure { voiceStatus = "Mở Cài đặt âm thanh trên điện thoại để chỉnh âm lượng Báo thức." }
            }) { Text("Chỉnh âm lượng Báo thức") }
        }
    }
}
