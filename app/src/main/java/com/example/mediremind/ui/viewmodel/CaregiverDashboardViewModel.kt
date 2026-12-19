package com.example.mediremind.ui.viewmodel

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.mediremind.data.remote.FirestoreMedicineModel
import com.example.mediremind.data.remote.FirestoreRepository
import com.example.mediremind.data.remote.MedicineCabinetSnapshot
import com.example.mediremind.data.remote.RemoteDoseLog
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import com.example.mediremind.data.isTemporaryFirestoreFailure
import com.example.mediremind.data.userMessage
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import com.example.mediremind.data.repository.MedicationCalendar
import com.example.mediremind.data.repository.PlannedDose
import com.example.mediremind.data.safety.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.tasks.await

data class CaregiverDashboardUiState(
    val pairCode: String = "",
    val selectedDateEpochDay: Long = LocalDate.now().toEpochDay(),
    val doseLogs: List<RemoteDoseLog> = emptyList(),
    val medicines: List<FirestoreMedicineModel> = emptyList(),
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val cabinetSyncPending: Boolean = false,
    val errorMessage: String? = null,
    val isRefreshing: Boolean = false,
    val plannedDoses: List<PlannedDose> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
class CaregiverDashboardViewModel(
    private val firestoreRepository: FirestoreRepository,
    private val drugSafetyService: DrugSafetyService
) : ViewModel() {
    private val pairCode = MutableStateFlow("")
    private val todayEpochDay = MutableStateFlow(LocalDate.now().toEpochDay())
    private val selectedDateEpochDay = MutableStateFlow<Long?>(null)
    private val refresh = MutableStateFlow(0)
    private val actionError = MutableStateFlow<String?>(null)
    private val saving = MutableStateFlow(false)
    private val refreshing = MutableStateFlow(false)
    private var draftId = java.util.UUID.randomUUID().toString()
    private var safetyJob: Job? = null
    private var suggestionJob: Job? = null
    private val _safetyState = MutableStateFlow(MedicineSafetyUiState())
    val safetyState: StateFlow<MedicineSafetyUiState> = _safetyState
    private data class Draft(val id: String, val code: String, val name: String, val dosage: String,
        val instruction: String, val times: List<String>, val repeat: String, val start: Long,
        val notes: String, val onSaved: () -> Unit, val createdAt: Long = System.currentTimeMillis())
    private var pendingDraft: Draft? = null
    // Acknowledgment of the write can arrive before the cabinet listener catches up.
    private var expectedCabinetRevision = 0L

    private data class ObservedCabinet(
        val pairCode: String = "",
        val snapshot: MedicineCabinetSnapshot? = null,
        val error: Throwable? = null
    )

    private val cabinetState = combine(pairCode, refresh) { code, _ -> code }
        .flatMapLatest { code ->
            if (code.isBlank()) flowOf(ObservedCabinet())
            else firestoreRepository.observeMedicineCabinet(code)
                .map { ObservedCabinet(pairCode = code, snapshot = it) }
                .onStart { emit(ObservedCabinet(pairCode = code)) }
                .catch { emit(ObservedCabinet(pairCode = code, error = it)) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000, replayExpirationMillis = 0), ObservedCabinet())

    private val doseHistory = combine(
        pairCode,
        combine(selectedDateEpochDay, todayEpochDay) { selected, today -> selected ?: today },
        refresh
    ) { code, epochDay, _ -> code to epochDay }
        .flatMapLatest { (code, epochDay) ->
            if (code.isBlank()) {
                flowOf(CaregiverDashboardUiState(isLoading = false))
            } else {
                val logs = if (epochDay > LocalDate.now().toEpochDay()) flowOf(emptyList())
                    else firestoreRepository.observeTodayDoseLogs(code, epochDay)
                val date = LocalDate.ofEpochDay(epochDay)
                val archived = if (date.isAfter(LocalDate.now())) flowOf(emptyList())
                    else firestoreRepository.observeMedicineHistory(code)
                combine(logs, archived) { records, versions -> CaregiverDashboardUiState(pairCode = code, selectedDateEpochDay = epochDay,
                    doseLogs = records, isLoading = false,
                    plannedDoses = MedicationCalendar.plannedDoses(versions.filterNot { it.repeatType == "AS_NEEDED" }, date)) }
                    .onStart { emit(CaregiverDashboardUiState(pairCode = code, selectedDateEpochDay = epochDay)) }
                    .catch { emit(CaregiverDashboardUiState(pairCode = code, selectedDateEpochDay = epochDay,
                        isLoading = false, errorMessage = it.userMessage())) }
            }
        }

    private val content = combine(doseHistory, cabinetState) { history, cabinet ->
        if (history.pairCode.isBlank()) return@combine history
        val current = cabinet.takeIf { it.pairCode == history.pairCode }
        val medicines = current?.snapshot?.medicines.orEmpty()
        val planned = (history.plannedDoses + MedicationCalendar.plannedDoses(
            medicines, LocalDate.ofEpochDay(history.selectedDateEpochDay)
        )).distinctBy { it.key }.sortedBy { it.reminderTime }
        val recorded = MedicationCalendar.doseLogsBySchedule(planned, history.doseLogs)
        history.copy(
            medicines = medicines,
            cabinetSyncPending = current?.snapshot?.hasPendingWrites == true,
            doseLogs = recorded.values.sortedBy { it.reminderTime },
            plannedDoses = planned.filterNot { it.key in recorded },
            isLoading = history.isLoading || (current?.snapshot == null && current?.error == null),
            errorMessage = history.errorMessage ?: current?.error?.userMessage()
        )
    }

    val uiState = combine(content, actionError, saving, refreshing) { state, error, busy, reloading ->
        state.copy(errorMessage = error ?: state.errorMessage, isSaving = busy, isRefreshing = reloading)
    }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = CaregiverDashboardUiState()
        )

    init {
        viewModelScope.launch {
            while (true) {
                delay(30_000)
                todayEpochDay.value = LocalDate.now().toEpochDay()
            }
        }
    }

    fun setPairCode(code: String) {
        val normalizedCode = code.trim().uppercase()
        if (pairCode.value != normalizedCode) {
            safetyJob?.cancel()
            suggestionJob?.cancel()
            _safetyState.value = MedicineSafetyUiState()
            pendingDraft = null
            expectedCabinetRevision = 0L
            saving.value = false
            actionError.value = null
            draftId = java.util.UUID.randomUUID().toString()
        }
        pairCode.value = normalizedCode
    }

    fun retry() { actionError.value = null; refresh.value++ }
    fun refreshFromServer() {
        val code = pairCode.value
        if (refreshing.value || code.isBlank()) return
        val restartListener = uiState.value.errorMessage != null
        refreshing.value = true
        actionError.value = null
        viewModelScope.launch {
            try {
                val date = selectedDateEpochDay.value ?: LocalDate.now().toEpochDay()
                withTimeout(20_000) { firestoreRepository.refreshCaregiverDashboard(code, date) }
                if (restartListener) refresh.value++
            } catch (cancelled: CancellationException) {
                if (cancelled is kotlinx.coroutines.TimeoutCancellationException) actionError.value = "Tải lại quá lâu. Vui lòng thử lại."
                else throw cancelled
            } catch (failure: Exception) { actionError.value = failure.userMessage() }
            finally { refreshing.value = false }
        }
    }
    fun newDraft() {
        safetyJob?.cancel()
        suggestionJob?.cancel()
        saving.value = false
        _safetyState.value = MedicineSafetyUiState()
        pendingDraft = null
        actionError.value = null
        draftId = java.util.UUID.randomUUID().toString()
    }

    fun setSelectedDate(epochDay: Long) {
        val today = LocalDate.now().toEpochDay()
        todayEpochDay.value = today
        selectedDateEpochDay.value = epochDay.takeUnless { it == today }
    }

    fun addMedicine(
        name: String,
        dosage: String,
        instruction: String,
        scheduleTimes: List<String>,
        repeatType: String = "DAILY",
        startDateEpochDay: Long = LocalDate.now().toEpochDay(),
        notes: String = "",
        onSaved: () -> Unit
    ) {
        val code = pairCode.value
        if (saving.value) return
        if (code.isBlank()) { actionError.value = "Chưa ghép đôi. Vui lòng ghép đôi lại."; return }
        pendingDraft = Draft(draftId, code, name, dosage, instruction, scheduleTimes.toList(), repeatType,
            startDateEpochDay, notes, onSaved)
        actionError.value = null
        prepareSafety()
    }

    fun prepareSafety() {
        val draft = pendingDraft ?: return
        if (saving.value) return
        val medicines = cabinetState.value.snapshot?.takeIf { it.pairCode == draft.code }
            ?.medicines.orEmpty()
        launchSafetyAction(draft, "Đang mở đối chiếu hoạt chất…") {
            prepareReview(draft, medicines)
        }
    }

    private suspend fun prepareReview(draft: Draft, medicines: List<FirestoreMedicineModel>, notice: String? = null) {
        val previous = _safetyState.value
        val previousRows = previous.review?.rows.orEmpty().associateBy { it.id }
        val previousCabinet = previous.review?.cabinet.orEmpty().associateBy { it.id }
        val review = drugSafetyService.prepare(draft.code, draft.id, draft.name, medicines)
        val newCabinet = review.cabinet.associateBy { it.id }
        val inputs = review.rows.associate { row ->
            val sameMedicine = previousRows[row.id]?.name == row.name &&
                (row.id == draft.id || previousCabinet[row.id] == newCabinet[row.id])
            val retained = previous.ingredients[row.id].takeIf { sameMedicine }
            row.id to (retained ?: row.ingredients.joinToString(", "))
        }
        _safetyState.value = MedicineSafetyUiState(review = review, ingredients = inputs, error = notice)
    }

    fun dismissSafety() {
        if (_safetyState.value.isCommitting) return
        safetyJob?.cancel()
        suggestionJob?.cancel()
        saving.value = false
        pendingDraft = null
        _safetyState.value = MedicineSafetyUiState()
    }

    fun updateSafetyIngredient(id: String, input: String) {
        val state = _safetyState.value
        if (saving.value || state.review?.report != null || id !in state.ingredients) return
        if (state.suggestingFor == id) suggestionJob?.cancel()
        _safetyState.value = state.copy(ingredients = state.ingredients + (id to input), error = null,
            suggestingFor = state.suggestingFor?.takeUnless { it == id })
    }

    fun suggestSafetyIngredients(id: String) {
        val state = _safetyState.value
        val review = state.review ?: return
        val row = review.rows.firstOrNull { it.id == id } ?: return
        if (saving.value || review.report != null || state.suggestingFor != null || !state.ingredients[id].isNullOrBlank()) return
        _safetyState.value = state.copy(suggestingFor = id, error = null)
        suggestionJob = viewModelScope.launch {
            val suggestions = try {
                drugSafetyService.suggestIngredients(row.name)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                emptyList()
            }
            val current = _safetyState.value
            if (current.review !== review || current.suggestingFor != id) return@launch
            _safetyState.value = when {
                !current.ingredients[id].isNullOrBlank() -> current.copy(suggestingFor = null)
                suggestions.isEmpty() -> current.copy(suggestingFor = null,
                    error = "Chưa có gợi ý AI cho ${row.name}. Bạn có thể nhập hoạt chất từ bao bì.")
                else -> {
                    val updatedRow = row.copy(ingredients = suggestions, source = "AI",
                        message = "AI gợi ý. Đối chiếu đủ hoạt chất trên bao bì.")
                    current.copy(review = review.copy(rows = review.rows.map { if (it.id == id) updatedRow else it }),
                        ingredients = current.ingredients + (id to suggestions.joinToString(", ")), suggestingFor = null)
                }
            }
        }
    }

    fun checkSafety() {
        val state = _safetyState.value
        val review = state.review ?: return
        val draft = pendingDraft ?: return
        if (saving.value || review.report != null) return
        launchSafetyAction(draft, CHECKING_INGREDIENTS) {
            val cabinet = readReviewedCabinet(draft, review) ?: return@launchSafetyAction
            _safetyState.value = _safetyState.value.copy(progress = CHECKING_INGREDIENTS)
            val checked = try {
                drugSafetyService.check(review, state.ingredients)
            } catch (failure: IllegalArgumentException) {
                _safetyState.value = state.copy(error = failure.message, suggestingFor = null)
                return@launchSafetyAction
            }
            // The dashboard may have received another change while the rules were running.
            val latest = latestConfirmedCabinet(draft.code)?.takeIf { it.revision >= cabinet.revision } ?: cabinet
            if (!matchesReviewedCabinet(draft, review, latest.medicines)) {
                prepareReview(draft, latest.medicines, CABINET_CHANGED)
                return@launchSafetyAction
            }
            if (checked.report?.requiresReview == true) {
                _safetyState.value = state.copy(review = checked, error = null, suggestingFor = null)
                return@launchSafetyAction
            }
            persistMedicine(draft, checked, latest)
        }
    }

    fun editSafetyIngredients() {
        if (!saving.value) _safetyState.value = _safetyState.value.copy(
            review = _safetyState.value.review?.copy(report = null), error = null)
    }

    fun saveReviewedMedicine(review: MedicineSafetyReview, acknowledgment: SafetyAcknowledgment) {
        val draft = pendingDraft ?: return
        val report = review.report ?: return
        if (saving.value || review !== _safetyState.value.review || review.pairCode != pairCode.value ||
            !report.canSave(acknowledgment, SystemClock.elapsedRealtime())) return
        launchSafetyAction(draft, "Đang kiểm tra thuốc…") {
            val cabinet = readReviewedCabinet(draft, review) ?: return@launchSafetyAction
            persistMedicine(draft, review, cabinet)
        }
    }

    private suspend fun readReviewedCabinet(draft: Draft, review: MedicineSafetyReview): MedicineCabinetSnapshot? {
        val cabinet = latestConfirmedCabinet(draft.code) ?: fetchConfirmedCabinet(draft.code)
        if (matchesReviewedCabinet(draft, review, cabinet.medicines)) return cabinet
        prepareReview(draft, cabinet.medicines, CABINET_CHANGED)
        return null
    }

    private suspend fun fetchConfirmedCabinet(code: String): MedicineCabinetSnapshot {
        _safetyState.value = _safetyState.value.copy(progress = SYNCING_CABINET, isCommitting = false)
        val snapshot = firestoreRepository.fetchCabinetSnapshotForSafety(code)
        if (cabinetState.value.error != null) refresh.value++
        return snapshot
    }

    private fun latestConfirmedCabinet(code: String): MedicineCabinetSnapshot? {
        if (firestoreRepository.hasPendingMedicineDeletes(code)) return null
        return cabinetState.value.snapshot?.takeIf {
            it.revision >= expectedCabinetRevision && it.confirmedMedicinesFor(code) != null
        }
    }

    private fun matchesReviewedCabinet(draft: Draft, review: MedicineSafetyReview, cabinet: List<FirestoreMedicineModel>) =
        review.cabinet == DrugSafetyService.cabinetIngredients(cabinet, draft.id)

    private suspend fun persistMedicine(draft: Draft, review: MedicineSafetyReview, cabinet: MedicineCabinetSnapshot) = coroutineScope {
        _safetyState.value = _safetyState.value.copy(progress = SAVING_MEDICINE, isCommitting = true)
        val confirmedAt = System.currentTimeMillis()
        val candidate = review.rows.first()
        val originalCreatedAt = cabinet.medicines.firstOrNull { it.id == draft.id }?.createdAt ?: draft.createdAt
        val medicine = FirestoreMedicineModel(id = draft.id, pairCode = draft.code,
                name = draft.name, dosage = draft.dosage, instruction = draft.instruction,
                scheduleTimes = draft.times, repeatType = draft.repeat, startDateEpochDay = draft.start,
                notes = draft.notes, activeIngredients = candidate.ingredients, ingredientStatus = "CONFIRMED",
                ingredientSource = candidate.source, ingredientsConfirmedAt = confirmedAt,
                safetyDatasetVersion = requireNotNull(review.report).datasetVersion, createdAt = originalCreatedAt)
        var current = cabinet
        var revision: Long? = null
        while (revision == null) {
            _safetyState.value = _safetyState.value.copy(progress = SAVING_MEDICINE, isCommitting = true)
            val showWaitingNotice = launch {
                delay(CABINET_SYNC_TIMEOUT_MILLIS)
                _safetyState.value = _safetyState.value.copy(progress = WAITING_FOR_SAVE)
            }
            try {
                revision = firestoreRepository.saveReviewedMedicine(medicine, current.revision).await()
            } catch (failure: Exception) {
                if (!failure.isTemporaryFirestoreFailure()) throw failure
                delay(1_000)
            } finally {
                showWaitingNotice.cancel()
            }
            if (revision == null) {
                current = fetchConfirmedCabinet(draft.code)
                if (current.medicines.any { it == medicine }) {
                    revision = current.revision
                } else if (!matchesReviewedCabinet(draft, review, current.medicines)) {
                    prepareReview(draft, current.medicines, CABINET_CHANGED)
                    return@coroutineScope
                }
            }
        }
        expectedCabinetRevision = revision
        // The server has committed the medicine. Local suggestions can be cached in the background.
        viewModelScope.launch {
            try {
                drugSafetyService.remember(review, confirmedAt)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Confirmed ingredients remain available from the cabinet.
            }
        }
        pendingDraft = null
        _safetyState.value = MedicineSafetyUiState()
        draftId = java.util.UUID.randomUUID().toString()
        saving.value = false
        draft.onSaved()
    }

    private fun launchSafetyAction(draft: Draft, progress: String, action: suspend () -> Unit) {
        suggestionJob?.cancel()
        saving.value = true
        _safetyState.value = _safetyState.value.copy(progress = progress, error = null, suggestingFor = null)
        safetyJob = viewModelScope.launch {
            try {
                action()
            } catch (_: TimeoutCancellationException) {
                val message = "Tủ thuốc chưa được Firebase xác nhận. Kiểm tra mạng rồi thử lại với hoạt chất đã nhập."
                _safetyState.value = _safetyState.value.copy(progress = null, error = message, isCommitting = false)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                _safetyState.value = _safetyState.value.copy(progress = null, error = failure.userMessage(), isCommitting = false)
            } finally { if (pendingDraft === draft) saving.value = false }
        }
    }

    fun deleteMedicine(medicineId: String) {
        val code = pairCode.value
        if (saving.value || code.isBlank()) return
        actionError.value = null
        viewModelScope.launch {
            try {
                firestoreRepository.deleteMedicine(code, medicineId)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                if (pairCode.value == code) actionError.value = failure.userMessage()
            }
        }
    }

    companion object {
        private const val CABINET_CHANGED = "Tủ thuốc đã thay đổi. Hãy đối chiếu lại hoạt chất theo danh sách mới."
        private const val CABINET_SYNC_TIMEOUT_MILLIS = 12_000L
        private const val SYNCING_CABINET = "Đang chờ kết nối để đối chiếu tủ thuốc. Có thể quay lại."
        private const val CHECKING_INGREDIENTS = "Đang kiểm tra hoạt chất…"
        private const val SAVING_MEDICINE = "Đang lưu thuốc…"
        private const val WAITING_FOR_SAVE = "Đang chờ máy chủ xác nhận lưu. Chưa thể bấm lưu lại."

        fun factory(firestoreRepository: FirestoreRepository, drugSafetyService: DrugSafetyService): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(CaregiverDashboardViewModel::class.java)) {
                        return CaregiverDashboardViewModel(firestoreRepository, drugSafetyService) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
                }
            }
        }
    }
}
