package com.example.mediremind.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.mediremind.MediRemindApp
import com.example.mediremind.alarm.DoseReminderPolicy
import com.example.mediremind.alarm.PendingDoseReminders
import com.example.mediremind.alarm.MedicineReminderService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun MissedDoseOverlay(app: MediRemindApp) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val occurrences by PendingDoseReminders.pending.collectAsStateWithLifecycle()
    var dismissed by remember { mutableStateOf(false) }
    var revision by remember { mutableIntStateOf(0) }
    var saving by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) { dismissed = false; revision++ }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    var displayDay by remember(revision) { mutableStateOf(java.time.LocalDate.now()) }
    LaunchedEffect(revision) {
        while (true) {
            val now = System.currentTimeMillis()
            displayDay = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate()
            delay(minOf(30_000L, DoseReminderPolicy.endOfDayMillis(now) - now))
        }
    }
    val pending = occurrences.filter { it.dateEpochDay == displayDay.toEpochDay() }
    LaunchedEffect(revision, displayDay) {
        dismissed = false
        while (true) {
            try {
                withContext(Dispatchers.IO) { PendingDoseReminders.refresh(context) }
            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (_: Exception) { error = "Chưa kiểm tra được lịch nhắc. Vui lòng mở lại ứng dụng." }
            delay(30_000)
        }
    }
    if (pending.isEmpty() || dismissed) return
    Dialog(onDismissRequest = {}, properties = DialogProperties(
        dismissOnBackPress = false, dismissOnClickOutside = false, usePlatformDefaultWidth = false
    )) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Liều chưa xác nhận", modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.error)
                    IconButton(onClick = { dismissed = true; MedicineReminderService.silenceDueAlarms(context) }) {
                        Icon(Icons.Default.Close, contentDescription = "Đóng cảnh báo")
                    }
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text("Chỉ xác nhận liều đã uống. Không uống gấp đôi liều.")
                    var showAdvice by remember { mutableStateOf(false) }
                    OutlinedButton(onClick = { showAdvice = !showAdvice }) {
                        Text(if (showAdvice) "Thu gọn hướng dẫn" else "Hướng dẫn khi quên liều")
                    }
                    if (showAdvice) Text(DoseReminderPolicy.MISSED_ADVICE)
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    pending.forEach { dose ->
                        val payload = dose.payload
                        val due = Instant.ofEpochMilli(payload.dueAtMillis).atZone(ZoneId.systemDefault())
                            .format(DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy"))
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(payload.medicineName, style = MaterialTheme.typography.titleLarge)
                                Text("Giờ uống: $due")
                                Text("Liều: ${payload.dosage}")
                                if (payload.instruction.isNotBlank()) Text(payload.instruction)
                                Text("Liều kế tiếp: " + (dose.nextDose?.format(DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy")) ?: "Chưa có lịch tiếp theo"))
                                Button(enabled = saving == null, onClick = {
                                    saving = dose.key
                                    scope.launch {
                                        try {
                                            withContext(Dispatchers.IO) {
                                                app.repository.markDoseTaken(payload.medicineId, payload.scheduleId, dose.dateEpochDay)
                                            }
                                            error = null
                                        } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                                        catch (_: Exception) { error = "Chưa lưu được xác nhận. Vui lòng thử lại." }
                                        finally { saving = null }
                                    }
                                }, modifier = Modifier.fillMaxWidth()) {
                                    Text(if (saving == dose.key) "Đang lưu…" else "Tôi đã uống liều này")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
