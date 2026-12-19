package com.example.mediremind

import android.app.Activity
import android.app.Instrumentation
import android.os.Bundle
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import com.example.mediremind.data.local.AppDatabase
import com.example.mediremind.data.remote.FirestoreRepository
import com.example.mediremind.data.repository.MedicineRepository
import com.example.mediremind.ui.viewmodel.CaregiverDashboardViewModel
import com.example.mediremind.ui.viewmodel.HomeViewModel
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/** Server reads only; a separate in-memory database protects the user's medicines and journal. */
class DashboardSmokeTest(private val instrumentation: Instrumentation) {
    fun run(offline: Boolean) {
        val result = Bundle()
        val database = Room.inMemoryDatabaseBuilder(instrumentation.targetContext, AppDatabase::class.java).build()
        val store = ViewModelStore()
        val observers = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        var success = false
        try {
            runBlocking {
                withTimeout(60_000) {
                    if (offline) FirebaseFirestore.getInstance().disableNetwork().await()
                    val repository = MedicineRepository(database.medicineDao(), database.doseLogDao())
                    repository.addMedicineWithSchedules("Thuốc kiểm thử cục bộ", "1 viên", "Dữ liệu giả lập", listOf("08:00"))
                    val remote = FirestoreRepository(instrumentation.targetContext)
                    val child = CaregiverDashboardViewModel(remote, (instrumentation.targetContext.applicationContext as MediRemindApp).drugSafetyService)
                    val parent = HomeViewModel(repository, remote)
                    withContext(Dispatchers.Main) {
                        store.put("child", child)
                        store.put("parent", parent)
                    }
                    observers.launch { child.uiState.collect {} }
                    observers.launch { parent.uiState.collect {} }
                    parent.uiState.first { !it.isLoading }
                    val dose = parent.uiState.value.morningDoses.single()
                    withContext(Dispatchers.Main) { parent.onTakeMedicine(dose.doseId) }
                    parent.uiState.first { it.morningDoses.single().isTaken }
                    repository.observeTodayDoses().first { it.single().isTaken }
                    val future = LocalDate.now().plusDays(10).toEpochDay()
                    // A nonexistent pair keeps this test read-only in the real Firestore project.
                    val code = "SMOKE_READ_ONLY_NO_PROFILE"
                    val cabinet = withTimeout(15_000) {
                        remote.observeMedicineCabinet(code).first { offline || it.confirmedMedicinesFor(code) != null }
                    }
                    check(cabinet.medicines.isEmpty())
                    check((cabinet.confirmedMedicinesFor(code) == null) == offline)
                    withContext(Dispatchers.Main) {
                        child.setPairCode(code)
                        child.setSelectedDate(future)
                    }
                    check(child.uiState.first { it.selectedDateEpochDay == future }.selectedDateEpochDay == future)

                    val childRefresh = async(start = CoroutineStart.UNDISPATCHED) {
                        child.uiState.first { it.isRefreshing }
                        child.uiState.first { !it.isRefreshing }
                    }
                    withContext(Dispatchers.Main) { child.refreshFromServer() }
                    val childState = childRefresh.await()
                    check((childState.errorMessage != null) == offline) { "Unexpected child refresh result" }
                    check(childState.selectedDateEpochDay == future) { "Refresh lost selected future date" }
                    check(childState.doseLogs.isEmpty()) { "Future calendar must not show intake history" }

                    val parentRefresh = async(start = CoroutineStart.UNDISPATCHED) {
                        parent.uiState.first { it.isRefreshing }
                        parent.uiState.first { !it.isRefreshing }
                    }
                    withContext(Dispatchers.Main) { parent.refreshFromServer(code) }
                    val parentState = parentRefresh.await()
                    check((parentState.errorMessage != null) == offline) { "Unexpected parent refresh result" }
                    check(database.medicineDao().countMedicines() == 1) { "Refresh erased local medicines" }
                }
            }
            result.putString("stream", "PASS: ${if (offline) "Offline" else "Online"} cabinet metadata and refresh, with local medicines and future selection preserved.\n")
            success = true
        } catch (failure: Exception) {
            result.putString("stream", "FAIL: Dashboard refresh (${failure.javaClass.simpleName}): ${failure.message.orEmpty().take(300)}\n")
        } finally {
            runBlocking {
                withContext(Dispatchers.Main) { store.clear(); observers.cancel() }
                if (offline) FirebaseFirestore.getInstance().enableNetwork().await()
            }
            database.close()
        }
        instrumentation.finish(if (success) Activity.RESULT_OK else Activity.RESULT_CANCELED, result)
    }
}
