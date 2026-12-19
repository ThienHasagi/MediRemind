package com.example.mediremind.ui.screens

import android.os.SystemClock
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.mediremind.data.safety.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

@Composable
fun MedicineSafetyDialog(
    state: MedicineSafetyUiState,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    onIngredientChange: (String, String) -> Unit,
    onSuggest: (String) -> Unit,
    onCheck: () -> Unit,
    onEdit: () -> Unit,
    onSave: (MedicineSafetyReview, SafetyAcknowledgment) -> Unit
) {
    val review = state.review
    val report = review?.report
    var showConfirmed by remember(review?.cabinet) { mutableStateOf(false) }
    var risksAcknowledged by remember(report) { mutableStateOf(false) }
    val hasMajorInteraction = report?.hasMajorInteraction == true
    val scrollState = key(report) { rememberScrollState() }
    var warningShownAt by remember(report) { mutableStateOf<Long?>(null) }
    var viewedToEnd by remember(report) { mutableStateOf(false) }
    var remainingSeconds by remember(report) { mutableIntStateOf((SafetyAcknowledgment.WAIT_MILLIS / 1_000).toInt()) }
    val acknowledgment = SafetyAcknowledgment(warningShownAt, viewedToEnd, risksAcknowledged)
    val busy = state.progress != null
    val focusManager = LocalFocusManager.current
    val uriHandler = LocalUriHandler.current

    LaunchedEffect(report, scrollState) {
        if (!hasMajorInteraction) return@LaunchedEffect
        snapshotFlow { scrollState.viewportSize > 0 }.first { it }
        val shownAt = SystemClock.elapsedRealtime()
        warningShownAt = shownAt
        val countdown = SafetyAcknowledgment(warningShownAtMillis = shownAt)
        while (true) {
            val remainingMillis = countdown.remainingMillis(SystemClock.elapsedRealtime())
            remainingSeconds = ((remainingMillis + 999) / 1_000).toInt()
            if (remainingMillis == 0L) break
            delay(minOf(remainingMillis, 1_000))
        }
    }
    LaunchedEffect(report, scrollState) {
        if (!hasMajorInteraction) return@LaunchedEffect
        snapshotFlow {
            scrollState.viewportSize > 0 && scrollState.maxValue != Int.MAX_VALUE &&
                scrollState.value == scrollState.maxValue
        }.first { it }
        viewedToEnd = true
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (hasMajorInteraction) {
                    Text("CẢNH BÁO TƯƠNG TÁC NGHIÊM TRỌNG", style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.error)
                } else {
                    Text(if (report == null) "Đối chiếu hoạt chất" else "Kết quả đối chiếu")
                }
                state.progress?.let { progress ->
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(progress, style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                }
                state.error?.let { error ->
                    Text(error, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                }
            }
        },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (report == null && review != null) {
                    Text("Đối chiếu hoạt chất với bao bì hoặc đơn gốc rồi bấm Kiểm tra và lưu. Các cảnh báo sẽ hiện trước khi lưu.")
                    val confirmedCount = review.rows.drop(1).count { it.previouslyConfirmed }
                    if (confirmedCount > 0) {
                        TextButton(onClick = { showConfirmed = !showConfirmed }) {
                            Text(if (showConfirmed) "Thu gọn thuốc đã đối chiếu" else "Xem $confirmedCount thuốc đã đối chiếu")
                        }
                    }
                    review.rows.forEachIndexed { index, row ->
                        if (index > 0 && row.previouslyConfirmed && !showConfirmed) return@forEachIndexed
                        val input = state.ingredients[row.id].orEmpty()
                        Text(if (index == 0) "Thuốc mới · ${row.name}" else "Trong tủ · ${row.name}", fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = input, onValueChange = { onIngredientChange(row.id, it) },
                            enabled = !busy, label = { Text("Hoạt chất, cách nhau bằng dấu phẩy") },
                            supportingText = {
                                if (row.message.isNotBlank()) Text(row.message)
                            }, modifier = Modifier.fillMaxWidth(), minLines = 1, maxLines = 4
                        )
                        if (input.isBlank() || state.suggestingFor == row.id) {
                            TextButton(onClick = { onSuggest(row.id) }, enabled = !busy && state.suggestingFor == null) {
                                Text(if (state.suggestingFor == row.id) "Đang tìm gợi ý…" else "Gợi ý hoạt chất bằng AI")
                            }
                        }
                    }
                }
                if (report != null) {
                    Text("Thuốc mới · ${review.rows.first().name}", fontWeight = FontWeight.Bold)
                    Text("Hoạt chất · ${review.rows.first().ingredients.joinToString(", ")}")
                    if (report.uncoveredIngredients.isNotEmpty()) {
                        Text("Ứng dụng chưa có dữ liệu tương tác cho ${report.uncoveredIngredients.joinToString(", ")}.",
                            fontWeight = FontWeight.Bold)
                    }
                    if (report.interactions.isNotEmpty()) Text("Tương tác gây hại", fontWeight = FontWeight.Bold)
                    report.interactions.forEach { finding ->
                        val severity = InteractionSeverity.valueOf(finding.rule.severity)
                        val major = severity == InteractionSeverity.MAJOR
                        Card(colors = CardDefaults.cardColors(containerColor = when (severity) {
                            InteractionSeverity.MAJOR -> MaterialTheme.colorScheme.errorContainer
                            InteractionSeverity.MODERATE -> MaterialTheme.colorScheme.tertiaryContainer
                            InteractionSeverity.MINOR -> MaterialTheme.colorScheme.surfaceVariant
                        })) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(severity.label, fontWeight = FontWeight.Bold,
                                    style = if (major) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium)
                                Text("${finding.newIngredient} ↔ ${finding.existingIngredient}", fontWeight = FontWeight.Bold,
                                    style = if (major) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium)
                                Text(if (finding.medicineId == review.rows.first().id) "Trong thuốc ${finding.medicineName}"
                                    else "Với thuốc ${finding.medicineName}")
                                val detailStyle = if (major) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium
                                Text(finding.rule.effect, style = detailStyle)
                                Text(finding.rule.recommendation, style = detailStyle)
                                TextButton(onClick = { runCatching { uriHandler.openUri(finding.rule.sourceUrl) } }) { Text("Xem nguồn hướng dẫn thuốc") }
                            }
                        }
                    }
                    Text("Trùng hoạt chất và nguy cơ quá liều", fontWeight = FontWeight.Bold)
                    if (report.duplicates.isEmpty()) Text("Chưa phát hiện hoạt chất trùng với các thuốc đã đối chiếu.")
                    report.duplicates.forEach { duplicate ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                            Column(Modifier.padding(12.dp)) {
                                Text("Trùng với ${duplicate.medicineName}", fontWeight = FontWeight.Bold)
                                Text(duplicate.ingredients.joinToString(", "))
                                Text("Khác biệt dược vẫn có thể chứa cùng hoạt chất. Không tự dùng thêm hoặc cộng liều; nhờ bác sĩ/dược sĩ kiểm tra tổng liều.")
                            }
                        }
                    }
                    if (report.uncheckedMedicines.isNotEmpty()) Text("Chưa kiểm tra được: ${report.uncheckedMedicines.joinToString(", ")}", color = MaterialTheme.colorScheme.error)
                    Text("Bộ dữ liệu chỉ bao phủ một số cặp. Hỏi bác sĩ hoặc dược sĩ về khả năng dùng chung và tổng liều.")
                    TextButton(onClick = onEdit, enabled = !busy) { Text("Sửa hoạt chất và kiểm tra lại") }
                    if (report.hasHighRisk) {
                        val label = if (hasMajorInteraction) "Tôi đã tham khảo ý kiến bác sĩ" else "Tôi đã đọc cảnh báo trùng hoạt chất"
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = risksAcknowledged, onCheckedChange = { risksAcknowledged = it },
                                enabled = !busy && (!hasMajorInteraction || viewedToEnd),
                                modifier = Modifier.semantics { contentDescription = label })
                            Text(label, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        },
        confirmButton = {
            when {
                report != null -> Column(horizontalAlignment = Alignment.End) {
                    if (hasMajorInteraction && !viewedToEnd) Text("Cuộn đến cuối để xem hết cảnh báo.")
                    if (hasMajorInteraction && remainingSeconds > 0) Text("Chờ $remainingSeconds giây")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (hasMajorInteraction) {
                            TextButton(onClick = onDismiss, enabled = !state.isCommitting) { Text("Quay lại") }
                        }
                        Button(onClick = { onSave(review, acknowledgment) },
                            enabled = !busy && report.canSave(acknowledgment, SystemClock.elapsedRealtime())) {
                            Text(if (hasMajorInteraction) "Xác nhận và tiếp tục" else "Lưu vào tủ thuốc")
                        }
                    }
                }
                review != null -> Button(
                    onClick = {
                        focusManager.clearFocus()
                        onCheck()
                    },
                    enabled = !busy && !state.ingredients[review.rows.first().id].isNullOrBlank()
                ) {
                    Text("Kiểm tra và lưu")
                }
                !busy -> TextButton(onClick = onRetry) { Text("Thử lại") }
            }
        },
        dismissButton = {
            if (!hasMajorInteraction) TextButton(onClick = onDismiss, enabled = !state.isCommitting) { Text("Quay lại") }
        }
    )
}
