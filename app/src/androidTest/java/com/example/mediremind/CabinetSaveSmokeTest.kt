package com.example.mediremind

import android.app.Activity
import android.app.Instrumentation
import android.os.Bundle
import android.os.SystemClock
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import com.example.mediremind.data.local.AppDatabase
import com.example.mediremind.data.remote.FirestoreRepository
import com.example.mediremind.data.remote.MedicineModel
import com.example.mediremind.data.safety.DrugSafetyService
import com.example.mediremind.data.safety.SafetyAcknowledgment
import com.example.mediremind.ui.viewmodel.CaregiverDashboardViewModel
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

/** Uses the Firestore emulator on the Android emulator host for all writes. */
class CabinetSaveSmokeTest(private val instrumentation: Instrumentation) {
    fun run(port: Int) {
        val result = Bundle()
        val context = instrumentation.targetContext
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        val store = ViewModelStore()
        var success = false
        try {
            val firestore = FirebaseFirestore.getInstance()
            firestore.firestoreSettings = FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build()).build()
            firestore.useEmulator("10.0.2.2", port)
            val remote = FirestoreRepository(context)
            val safety = DrugSafetyService(database.drugSafetyDao()) { error("Save must work with local ingredients") }
            val child = CaregiverDashboardViewModel(remote, safety)
            runBlocking {
                withContext(Dispatchers.Main) { store.put("child", child) }
                val observer = launch(Dispatchers.Main, start = CoroutineStart.LAZY) { child.uiState.collect {} }
                try {
                    withTimeout(60_000) {
                        val pair = "TEST-${UUID.randomUUID()}".uppercase()
                        val saved = CompletableDeferred<Unit>()
                        val start = SystemClock.elapsedRealtime()
                        withContext(Dispatchers.Main) {
                            child.setPairCode(pair)
                            child.addMedicine("Betahistin dihydroclorid (Betaserc 24mg)", "Test", "", listOf("08:00", "20:00")) {
                                saved.complete(Unit)
                            }
                        }
                        val review = child.safetyState.first { it.review != null && it.progress == null }
                        val preparationMillis = SystemClock.elapsedRealtime() - start
                        check(review.ingredients.values.single() == "betahistine")
                        // Save before any dashboard listener has loaded this cabinet.
                        val submit = SystemClock.elapsedRealtime()
                        withContext(Dispatchers.Main) {
                            child.checkSafety()
                            child.checkSafety()
                        }
                        check(withTimeoutOrNull(26_000) { saved.await() } != null) {
                            child.safetyState.value.error ?: "The first save did not finish."
                        }
                        val saveMillis = SystemClock.elapsedRealtime() - submit
                        val firstMedicine = remote.fetchCabinetForSafety(pair).single()
                        check(firstMedicine.activeIngredients == listOf("betahistine"))
                        check(firstMedicine.scheduleTimes == listOf("08:00", "20:00"))
                        instrumentation.sendStatus(0, Bundle().apply {
                            putString("stream", "Emulator timings: prepare ${preparationMillis}ms, check and save ${saveMillis}ms.\n")
                        })
                        observer.start()
                        child.uiState.first { it.medicines.size == 1 }
                        checkBilomagReview(child, remote, pair)
                        checkCabinetChange(child, remote, pair)

                        val retryPair = "TEST-${UUID.randomUUID()}".uppercase()
                        val retried = CompletableDeferred<Unit>()
                        firestore.disableNetwork().await()
                        withContext(Dispatchers.Main) {
                            child.setPairCode(retryPair)
                            child.addMedicine("Betaserc 24mg", "Test", "", listOf("08:00")) { retried.complete(Unit) }
                        }
                        child.safetyState.first { it.review != null && it.progress == null }
                        withContext(Dispatchers.Main) { child.checkSafety() }
                        check(withTimeoutOrNull(1500) { retried.await() } == null)
                        check(child.safetyState.value.ingredients.values.single() == "betahistine")
                        firestore.enableNetwork().await()
                        withTimeout(20_000) { retried.await() }
                        check(remote.fetchCabinetForSafety(retryPair).single().activeIngredients == listOf("betahistine"))
                        verifyConcurrentWrites(remote, child)
                    }
                } finally {
                    observer.cancelAndJoin()
                }
            }
            result.putString("stream", "PASS: first Betaserc save, Bilomag review and save, changed cabinet with major warning, offline retry, concurrent writes.\n")
            success = true
        } catch (failure: Exception) {
            result.putString("stream", "FAIL: Cabinet save (${failure.javaClass.simpleName}): ${failure.message.orEmpty().take(300)}\n")
        } finally {
            runBlocking { withContext(Dispatchers.Main) { store.clear() } }
            database.close()
        }
        instrumentation.finish(if (success) Activity.RESULT_OK else Activity.RESULT_CANCELED, result)
    }

    private suspend fun checkBilomagReview(child: CaregiverDashboardViewModel, remote: FirestoreRepository, pair: String) {
        val saved = CompletableDeferred<Unit>()
        withContext(Dispatchers.Main) {
            child.addMedicine("Cao kho la bach qua da chuan hoa(Bilomag 80mg)", "Test", "", listOf("08:00")) {
                saved.complete(Unit)
            }
        }
        val prepared = child.safetyState.first { it.review != null && it.progress == null }
        val candidateId = requireNotNull(prepared.review).rows.first().id
        val extract = "ginkgo biloba leaf extract"
        check(prepared.ingredients[candidateId] == extract)
        withContext(Dispatchers.Main) {
            child.updateSafetyIngredient(candidateId, "Bilomag")
            child.checkSafety()
        }
        val result = withTimeout(18_000) {
            child.safetyState.first { it.review?.report != null || it.error != null }
        }
        check(result.error == null) { result.error.orEmpty() }
        val review = requireNotNull(result.review)
        check(requireNotNull(review.report).uncoveredIngredients == listOf(extract))
        check(review.rows.first().ingredients == listOf(extract))
        check(!saved.isCompleted)
        withContext(Dispatchers.Main) {
            child.saveReviewedMedicine(review, SafetyAcknowledgment())
        }
        withTimeout(20_000) { saved.await() }
        val medicines = remote.fetchCabinetForSafety(pair)
        check(medicines.size == 2 && medicines.single { it.id == candidateId }.activeIngredients == listOf(extract))
        child.uiState.first { it.medicines.size == medicines.size }
    }

    private suspend fun checkCabinetChange(child: CaregiverDashboardViewModel, remote: FirestoreRepository, pair: String) {
        val cabinetSize = child.uiState.value.medicines.size
        withContext(Dispatchers.Main) {
            child.addMedicine("Aspirin 81 mg", "Test", "", listOf("08:00")) { error("Unexpected save") }
        }
        child.safetyState.first { it.review?.cabinet?.size == cabinetSize }
        val candidateId = child.safetyState.value.review!!.rows.first().id
        withContext(Dispatchers.Main) { child.updateSafetyIngredient(candidateId, "aspirin") }
        remote.addOrUpdateMedicine(pairCode = pair, name = "Warfarin", dosage = "Test", instruction = "",
            scheduleTimes = listOf("08:00"), activeIngredients = listOf("warfarin"),
            ingredientStatus = "CONFIRMED", ingredientsConfirmedAt = 100)
        child.uiState.first { it.medicines.size == cabinetSize + 1 }
        withContext(Dispatchers.Main) { child.checkSafety() }
        val refreshed = child.safetyState.first { it.review?.cabinet?.size == cabinetSize + 1 && it.progress == null }
        check(refreshed.ingredients[candidateId] == "aspirin" && refreshed.review?.report == null)
        withContext(Dispatchers.Main) { child.checkSafety() }
        val warned = child.safetyState.first { it.review?.report?.hasMajorInteraction == true }
        withContext(Dispatchers.Main) {
            child.saveReviewedMedicine(requireNotNull(warned.review), SafetyAcknowledgment())
        }
        check(remote.fetchCabinetForSafety(pair).size == cabinetSize + 1)
    }

    private suspend fun verifyConcurrentWrites(remote: FirestoreRepository, child: CaregiverDashboardViewModel) = coroutineScope {
        for (ingredients in listOf(listOf("warfarin", "acetylsalicylic acid"), listOf("betahistine", "betahistine"))) {
            val pair = "TEST-${UUID.randomUUID()}".uppercase()
            val before = remote.fetchCabinetSnapshotForSafety(pair)
            check(before.medicines.isEmpty() && before.revision == 0L)
            val yesterday = java.time.LocalDate.now().minusDays(1).toEpochDay()
            val committed = ingredients.map { ingredient ->
                val medicine = MedicineModel(id = UUID.randomUUID().toString(), pairCode = pair, name = ingredient,
                    dosage = "Test", startDateEpochDay = yesterday, scheduleTimes = listOf("08:00", "14:00"), activeIngredients = listOf(ingredient),
                    ingredientStatus = "CONFIRMED", ingredientsConfirmedAt = 100)
                async { remote.saveReviewedMedicine(medicine, before.revision).await() }
            }.awaitAll()
            check(committed.count { it == 1L } == 1 && committed.count { it == null } == 1)
            val after = remote.fetchCabinetSnapshotForSafety(pair)
            val saved = after.medicines.single()
            check(after.revision == 1L)
            check(remote.fetchMedicinesFromServer(pair) == listOf(saved))
            check(remote.observeMedicines(pair).first { it.isNotEmpty() } == listOf(saved))
            val firestore = FirebaseFirestore.getInstance()
            firestore.disableNetwork().await()
            val deletion = async { remote.deleteMedicine(pair, saved.id) }
            try {
                remote.observeMedicineCabinet(pair).first { it.medicines.isEmpty() && it.hasPendingWrites }
                check(!deletion.isCompleted)
            } finally {
                firestore.enableNetwork().await()
            }
            deletion.await()
            val emptied = remote.fetchCabinetSnapshotForSafety(pair)
            check(emptied.medicines.isEmpty() && emptied.revision == 2L)
            val archived = remote.observeMedicineHistory(pair).first { it.isNotEmpty() }.single()
            check(archived.id == saved.id && archived.scheduleTimes == saved.scheduleTimes)
            check(archived.effectiveUntil in 1..System.currentTimeMillis())
            remote.syncDoseLog(pair, com.example.mediremind.data.remote.DoseLogModel(
                pairCode = pair, scheduleId = 1, medicineName = saved.name, dateEpochDay = yesterday,
                isTaken = true, takenTime = "08:05", timestamp = java.time.LocalDate.ofEpochDay(yesterday)
                    .atTime(8, 5).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli(),
                remoteMedicineId = saved.id, reminderTime = "08:00"))
            withContext(Dispatchers.Main) {
                child.setPairCode(pair)
                child.setSelectedDate(yesterday)
            }
            child.uiState.first { it.pairCode == pair && it.selectedDateEpochDay == yesterday &&
                it.medicines.isEmpty() && it.doseLogs.singleOrNull()?.isTaken == true &&
                it.plannedDoses.map { dose -> dose.reminderTime } == listOf("14:00") }
        }
    }
}
