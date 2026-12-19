package com.example.mediremind.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.mediremind.data.remote.FirestoreRepository
import com.example.mediremind.data.repository.MedicineRepository
import com.example.mediremind.data.repository.TodayDose
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import com.example.mediremind.data.isTemporaryFirestoreFailure
import com.example.mediremind.data.userMessage
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withContext
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val repository: MedicineRepository,
    private val firestoreRepository: FirestoreRepository? = null
) : ViewModel() {
    private val day = MutableStateFlow(LocalDate.now().toEpochDay())
    private val error = MutableStateFlow<String?>(null)
    private data class RefreshState(val inProgress: Boolean = false, val completed: Int = 0)
    private val refresh = MutableStateFlow(RefreshState())
    private val waitingForDoseSync = MutableStateFlow(false)
    private var syncPairCode = ""
    private var uploadJob: Job? = null
    init {
        viewModelScope.launch {
            while (true) {
                delay(30_000)
                val today = LocalDate.now().toEpochDay()
                if (day.value != today) { optimisticTakenIds.value = emptySet(); day.value = today }
            }
        }
    }
    private val optimisticTakenIds = MutableStateFlow<Set<Long>>(emptySet())
    private var currentDoses: Map<Long, DoseUiItem> = emptyMap()
    private var displayedEpochDay = day.value
    private var remoteMedicineSyncJob: Job? = null

    val uiState: StateFlow<HomeUiState> = combine(
        day.flatMapLatest { date -> repository.observeTodayDoses(date).map { date to it } },
        optimisticTakenIds,
        error,
        refresh,
        waitingForDoseSync
    ) { (date, doses), optimisticIds, message, reloading, isWaitingForSync ->
            val uiItems = doses.map { it.toUiItem(optimisticIds) }
                .sortedBy { it.reminderTime }

            val confirmed = doses.filter { it.isTaken }.map { it.doseId }
            if (confirmed.any { it in optimisticTakenIds.value }) {
                optimisticTakenIds.value = optimisticTakenIds.value - confirmed.toSet()
            }
            currentDoses = uiItems.associateBy { it.doseId }
            displayedEpochDay = date
            val regularItems = uiItems.filterNot { it.isAsNeeded }
            val asNeededItems = uiItems.filter { it.isAsNeeded }

            HomeUiState(
                morningDoses = regularItems.filter { it.localTime()?.let { time -> time in morningRange } == true },
                afternoonDoses = regularItems.filter { it.localTime()?.let { time -> time in afternoonRange } == true },
                eveningDoses = regularItems.filter { it.localTime() == null || it.localTime()?.let { time -> time !in morningRange && time !in afternoonRange } == true },
                asNeededDoses = asNeededItems,
                isLoading = false,
                errorMessage = message,
                isRefreshing = reloading.inProgress,
                successfulRefreshes = reloading.completed,
                waitingForDoseSync = isWaitingForSync
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HomeUiState()
        )

    fun onTakeMedicine(doseId: Long, pairCode: String = "") {
        val dose = currentDoses[doseId] ?: return
        if (dose.isTaken) return
        if (doseId in optimisticTakenIds.value) return
        val date = displayedEpochDay
        optimisticTakenIds.value = optimisticTakenIds.value + doseId
        if (pairCode.isNotBlank()) startRemoteMedicineSync(pairCode)
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    repository.markDoseTaken(dose.medicineId, dose.scheduleId, date)
                }
            } catch (failure: Exception) {
                optimisticTakenIds.value = optimisticTakenIds.value - doseId
                error.value = failure.userMessage()
            }
        }
    }

    private fun startDoseUploads(pairCode: String, remote: FirestoreRepository) {
        if (uploadJob?.isActive == true) return
        uploadJob = viewModelScope.launch {
            try {
                repository.observeNextPendingDoseLog(pairCode).filterNotNull().collect { log ->
                    coroutineScope {
                        val showWaiting = launch {
                            delay(3_000)
                            waitingForDoseSync.value = true
                        }
                        try {
                            // Keep this write pending until Firestore acknowledges it, including after reconnect.
                            while (true) {
                                try {
                                    remote.syncDoseLog(pairCode, log)
                                    break
                                } catch (failure: Exception) {
                                    if (!failure.isTemporaryFirestoreFailure()) throw failure
                                    delay(3_000)
                                }
                            }
                            repository.markDoseLogUploaded(log)
                        } finally {
                            showWaiting.cancel()
                            waitingForDoseSync.value = false
                        }
                    }
                }
            } catch (failure: Exception) {
                error.value = failure.userMessage() + " Xác nhận đã lưu trên máy. Bấm Thử lại để gửi sang máy Con cái."
            }
        }
    }

    fun startRemoteMedicineSync(pairCode: String) {
        val code = pairCode.trim().uppercase()
        if (code.isBlank() || firestoreRepository == null) return
        if (syncPairCode != code) {
            stopRemoteMedicineSync()
            syncPairCode = code
        }
        if (remoteMedicineSyncJob?.isActive == true || refresh.value.inProgress) return

        remoteMedicineSyncJob = viewModelScope.launch {
            try {
                firestoreRepository.observeMedicines(code, protectLocalData = true).collect { remoteMedicines ->
                    withContext(Dispatchers.IO) { repository.syncRemoteMedicines(remoteMedicines) }
                    startDoseUploads(code, firestoreRepository)
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (failure: Exception) {
                error.value = failure.userMessage() + " Lịch đã lưu trên máy vẫn được giữ."
            }
        }
    }

    fun stopRemoteMedicineSync() {
        remoteMedicineSyncJob?.cancel()
        remoteMedicineSyncJob = null
        uploadJob?.cancel()
        uploadJob = null
        syncPairCode = ""
    }

    fun retry(pairCode: String) {
        error.value = null
        remoteMedicineSyncJob?.cancel()
        remoteMedicineSyncJob = null
        startRemoteMedicineSync(pairCode)
    }

    fun refreshFromServer(pairCode: String) {
        val code = pairCode.trim().uppercase()
        if (refresh.value.inProgress) return
        if (code.isBlank()) {
            error.value = "Chưa có mã ghép đôi."
            return
        }
        refresh.value = refresh.value.copy(inProgress = true)
        error.value = null
        val listener = remoteMedicineSyncJob
        val pairedWhenRequested = syncPairCode
        viewModelScope.launch {
            try {
                withTimeout(20_000) {
                    listener?.cancelAndJoin()
                    val remote = requireNotNull(firestoreRepository) { "Firebase chưa được cấu hình." }
                    val medicines = remote.fetchMedicinesFromServer(code)
                    if (syncPairCode != pairedWhenRequested) return@withTimeout
                    withContext(Dispatchers.IO) { repository.syncRemoteMedicines(medicines) }
                    day.value = LocalDate.now().toEpochDay()
                    refresh.value = refresh.value.copy(completed = refresh.value.completed + 1)
                }
            } catch (_: TimeoutCancellationException) {
                error.value = "Tải lại quá lâu. Lịch đã lưu vẫn được giữ."
            } catch (failure: Exception) { error.value = failure.userMessage() }
            finally {
                refresh.value = refresh.value.copy(inProgress = false)
                if (remoteMedicineSyncJob === listener) remoteMedicineSyncJob = null
                if (syncPairCode.isNotBlank()) startRemoteMedicineSync(syncPairCode)
            }
        }
    }

    fun seedSampleData() {
        viewModelScope.launch {
            repository.seedSampleDataIfNeeded()
        }
    }

    private fun TodayDose.toUiItem(optimisticTakenIds: Set<Long>): DoseUiItem {
        val isOptimisticTaken = doseId in optimisticTakenIds
        return DoseUiItem(
            doseId = doseId,
            medicineId = medicineId,
            scheduleId = scheduleId,
            medicineName = medicineName,
            dosage = dosage,
            instruction = instruction,
            reminderTime = reminderTime,
            isTaken = isTaken || isOptimisticTaken,
            takenTimestamp = takenTimestamp ?: if (isOptimisticTaken) System.currentTimeMillis() else null,
            repeatType = repeatType,
            notes = notes
        )
    }

    private fun DoseUiItem.localTime(): LocalTime? = runCatching { LocalTime.parse(reminderTime) }.getOrNull()

    private val morningRange = LocalTime.of(6, 0)..LocalTime.of(11, 59)
    private val afternoonRange = LocalTime.of(12, 0)..LocalTime.of(17, 59)
    private val eveningRange = LocalTime.of(18, 0)..LocalTime.of(23, 59)

    companion object {
        fun factory(
            repository: MedicineRepository,
            firestoreRepository: FirestoreRepository? = null
        ): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(HomeViewModel::class.java)) {
                        return HomeViewModel(
                            repository = repository,
                            firestoreRepository = firestoreRepository
                        ) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
                }
            }
        }
    }
}
