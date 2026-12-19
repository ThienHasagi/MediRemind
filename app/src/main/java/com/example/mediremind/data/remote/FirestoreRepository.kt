package com.example.mediremind.data.remote

import android.content.Context
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.Transaction
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.tasks.await
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.ConcurrentHashMap

data class ElderlyProfileModel(
    val pairCode: String = "",
    val emergencyPhone: String = "",
    val createdAt: Long = 0L
)

data class MedicineModel(
    val id: String = "",
    val pairCode: String = "",
    val name: String = "",
    val dosage: String = "",
    val instruction: String = "",
    val scheduleTimes: List<String> = emptyList(),
    val repeatType: String = "DAILY",
    val startDateEpochDay: Long = 0L,
    val notes: String = "",
    val createdAt: Long = 0L,
    val activeIngredients: List<String> = emptyList(),
    val ingredientStatus: String = "UNRESOLVED",
    val ingredientSource: String = "",
    val ingredientsConfirmedAt: Long = 0L,
    val safetyDatasetVersion: String = "",
    val effectiveFrom: Long = 0L,
    val effectiveUntil: Long = Long.MAX_VALUE
)

data class DoseLogModel(
    val pairCode: String,
    val scheduleId: Long,
    val medicineName: String,
    val dateEpochDay: Long,
    val isTaken: Boolean,
    val takenTime: String,
    val timestamp: Long,
    val medicineId: Long = -1L,
    val dosage: String = "",
    val instruction: String = "",
    val reminderTime: String = "",
    val takenTimestamp: Long? = if (timestamp > 0L) timestamp else null,
    val remoteMedicineId: String = ""
)

typealias ElderlyProfile = ElderlyProfileModel
typealias FirestoreMedicineModel = MedicineModel
typealias RemoteDoseLog = DoseLogModel

data class MedicineCabinetSnapshot(
    val pairCode: String,
    val medicines: List<MedicineModel>,
    val isFromCache: Boolean,
    val hasPendingWrites: Boolean,
    val revision: Long = 0L
) {
    fun confirmedMedicinesFor(pairCode: String): List<MedicineModel>? =
        medicines.takeIf { this.pairCode == pairCode.trim().uppercase() && !isFromCache && !hasPendingWrites }
}

class FirestoreRepository(
    context: Context
) {
    private val pendingMedicineDeletes = ConcurrentHashMap<Pair<String, String>, Task<Void>>()

    /** Force a server read. Offline cache must not report a successful manual refresh. */
    suspend fun refreshCaregiverDashboard(pairCode: String, epochDay: Long) = coroutineScope {
        val db = requireNotNull(firestore) { "Firebase chưa được cấu hình." }
        val code = pairCode.trim().uppercase()
        val medicines = async { db.cabinetQuery(code).get(Source.SERVER).await() }
        val logs = async { db.collection(DOSE_LOGS).whereEqualTo("pairCode", code)
            .whereEqualTo("dateEpochDay", epochDay).get(Source.SERVER).await() }
        medicines.await()
        logs.await()
        // Server reads update the local cache and the active screen snapshot listeners.
        Unit
    }

    suspend fun fetchMedicinesFromServer(pairCode: String): List<MedicineModel> {
        val db = requireNotNull(firestore) { "Firebase chưa được cấu hình." }
        val code = pairCode.trim().uppercase()
        val snapshot = db.collection(MEDICINES).whereEqualTo("pairCode", code).get(Source.SERVER).await()
        return snapshot.documents.mapNotNull { it.toMedicineModel() }
    }

    suspend fun fetchCabinetForSafety(pairCode: String): List<MedicineModel> =
        fetchCabinetSnapshotForSafety(pairCode).medicines

    suspend fun fetchCabinetSnapshotForSafety(pairCode: String): MedicineCabinetSnapshot {
        val code = pairCode.trim().uppercase()
        // A locally deleted document may already be absent from the query snapshot.
        pendingMedicineDeletes.forEach { (key, deletion) ->
            if (key.first == code) deletion.await()
        }
        return observeMedicineCabinet(code).first { it.confirmedMedicinesFor(code) != null }
    }

    fun hasPendingMedicineDeletes(pairCode: String): Boolean =
        pendingMedicineDeletes.any { (key, deletion) -> key.first == pairCode && !deletion.isComplete }

    private val firestore: FirebaseFirestore? by lazy {
        runCatching {
            if (FirebaseApp.getApps(context).isEmpty()) {
                FirebaseApp.initializeApp(context)
            }
            FirebaseFirestore.getInstance()
        }.getOrNull()
    }

    suspend fun createElderlyProfile(pairCode: String) {
        val db = requireNotNull(firestore) { "Firebase chưa được cấu hình." }
        val normalizedPairCode = pairCode.trim().uppercase()
        val data = mapOf(
            "pairCode" to normalizedPairCode,
            "emergencyPhone" to "",
            "createdAt" to System.currentTimeMillis(),
            "serverCreatedAt" to Timestamp.now()
        )
        db.collection(ELDERLY_PROFILES)
            .document(normalizedPairCode)
            .set(data)
            .await()
    }

    suspend fun connectCaregiver(pairCode: String, caregiverPhone: String): Boolean {
        val db = requireNotNull(firestore) { "Firebase chưa được cấu hình." }
        val normalizedPairCode = pairCode.trim().uppercase()
        val document = db.collection(ELDERLY_PROFILES)
            .document(normalizedPairCode)
            .get()
            .await()

        if (!document.exists()) return false

        db.collection(ELDERLY_PROFILES)
            .document(normalizedPairCode)
            .update("emergencyPhone", caregiverPhone)
            .await()

        return true
    }

    fun observeElderlyProfile(pairCode: String): Flow<ElderlyProfileModel?> = callbackFlow {
        val db = firestore
        if (db == null) {
            close(IllegalStateException("Không thể kết nối Firebase."))
            awaitClose { }
            return@callbackFlow
        }
        val normalizedPairCode = pairCode.trim().uppercase()
        val registration = db.collection(ELDERLY_PROFILES)
            .document(normalizedPairCode)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }

                if (snapshot?.exists() != true) {
                    trySend(null)
                } else {
                    trySend(
                        ElderlyProfileModel(
                            pairCode = snapshot.getString("pairCode").orEmpty(),
                            emergencyPhone = snapshot.getString("emergencyPhone").orEmpty(),
                            createdAt = snapshot.getLong("createdAt") ?: 0L
                        )
                    )
                }
            }

        awaitClose { registration.remove() }
    }.retryConnection()

    suspend fun addOrUpdateMedicine(
        pairCode: String,
        id: String? = null,
        name: String,
        dosage: String,
        instruction: String,
        scheduleTimes: List<String>,
        repeatType: String = "DAILY",
        startDateEpochDay: Long = LocalDate.now().toEpochDay(),
        notes: String = "",
        activeIngredients: List<String> = emptyList(),
        ingredientStatus: String = "UNRESOLVED",
        ingredientSource: String = "",
        ingredientsConfirmedAt: Long = 0L,
        safetyDatasetVersion: String = "",
        createdAt: Long = System.currentTimeMillis()
    ): String {
        val db = requireNotNull(firestore) { "Firebase chưa được cấu hình." }
        val document = if (id.isNullOrBlank()) {
            db.collection(MEDICINES).document()
        } else {
            db.collection(MEDICINES).document(id)
        }
        val medicine = MedicineModel(
            id = document.id,
            pairCode = pairCode,
            name = name,
            dosage = dosage,
            instruction = instruction,
            scheduleTimes = scheduleTimes,
            repeatType = repeatType,
            startDateEpochDay = startDateEpochDay,
            notes = notes,
            createdAt = createdAt,
            activeIngredients = activeIngredients,
            ingredientStatus = ingredientStatus,
            ingredientSource = ingredientSource,
            ingredientsConfirmedAt = ingredientsConfirmedAt,
            safetyDatasetVersion = safetyDatasetVersion
        )
        writeMedicine(medicine).await()
        return document.id
    }

    /** The task returns the new revision after the server commits, or null if the check is stale. */
    fun saveReviewedMedicine(medicine: MedicineModel, expectedRevision: Long): Task<Long?> =
        writeMedicine(medicine, expectedRevision)

    private fun writeMedicine(medicine: MedicineModel, expectedRevision: Long? = null): Task<Long?> {
        val db = requireNotNull(firestore) { "Firebase chưa được cấu hình." }
        val normalized = medicine.copy(
            pairCode = medicine.pairCode.trim().uppercase(),
            name = medicine.name.trim(),
            dosage = medicine.dosage.trim(),
            instruction = medicine.instruction.trim(),
            scheduleTimes = medicine.scheduleTimes.map(String::trim).filter(String::isNotBlank).sorted(),
            repeatType = medicine.repeatType.trim(),
            notes = medicine.notes.trim()
        )
        require(!normalized.id.startsWith(CABINET_REVISION_PREFIX))
        val document = db.collection(MEDICINES).document(normalized.id)
        return changeCabinet(db, normalized.pairCode, expectedRevision) { transaction ->
            val old = transaction.get(document)
            val changedAt = System.currentTimeMillis()
            if (old.exists() && !old.getString("name").isNullOrBlank()) {
                val archive = db.collection(MEDICINES).document()
                val history = old.data.orEmpty() + mapOf("id" to document.id,
                    "pairCode" to historyKey(normalized.pairCode),
                    "effectiveUntil" to (minOf(old.endOfPrescription(), changedAt)))
                transaction.set(archive, history)
            }
            val start = if (old.exists()) changedAt else 0L
            transaction.set(document, normalized.toMap() + ("effectiveFrom" to start))
        }
    }

    suspend fun deleteMedicine(pairCode: String, docId: String) {
        val db = requireNotNull(firestore) { "Firebase chưa được cấu hình." }
        val code = pairCode.trim().uppercase()
        require(!docId.startsWith(CABINET_REVISION_PREFIX))
        val key = code to docId
        val deletion = pendingMedicineDeletes.computeIfAbsent(key) {
            val revision = db.collection(MEDICINES).document(cabinetRevisionKey(code))
            db.batch()
                // Move the document out of the active cabinet while keeping the prescription
                // that actually applied on past dates.
                .update(db.collection(MEDICINES).document(docId), mapOf(
                    "pairCode" to historyKey(code),
                    "endedAt" to com.google.firebase.firestore.FieldValue.arrayUnion(System.currentTimeMillis())
                ))
                .set(revision, mapOf("pairCode" to revision.id,
                    CABINET_REVISION to com.google.firebase.firestore.FieldValue.increment(1L)),
                    com.google.firebase.firestore.SetOptions.merge())
                .commit()
        }
        deletion.addOnCompleteListener { pendingMedicineDeletes.remove(key, it) }
        deletion.await()
    }

    private fun changeCabinet(
        db: FirebaseFirestore,
        code: String,
        expectedRevision: Long? = null,
        write: (Transaction) -> Unit
    ): Task<Long?> {
        val revisionDocument = db.collection(MEDICINES).document(cabinetRevisionKey(code))
        return db.runTransaction { transaction ->
            val revision = transaction.get(revisionDocument).getLong(CABINET_REVISION) ?: 0L
            if (expectedRevision != null && expectedRevision != revision) return@runTransaction null
            val nextRevision = revision + 1
            write(transaction)
            transaction.set(revisionDocument, mapOf("pairCode" to revisionDocument.id, CABINET_REVISION to nextRevision))
            nextRevision
        }
    }

    fun observeMedicineHistory(pairCode: String): Flow<List<MedicineModel>> = callbackFlow {
        val db = requireNotNull(firestore) { "Firebase chưa được cấu hình." }
        val registration = db.collection(MEDICINES).whereEqualTo("pairCode", historyKey(pairCode))
            .addSnapshotListener { snapshot, error ->
                if (error != null) close(error)
                else if (snapshot != null) trySend(snapshot.documents.mapNotNull { it.toMedicineModel() })
            }
        awaitClose { registration.remove() }
    }.retryConnection()

    fun observeMedicines(pairCode: String, protectLocalData: Boolean = false): Flow<List<MedicineModel>> =
        observeMedicineCabinet(pairCode, includeRevision = false)
            // An empty offline cache is not evidence that the caregiver deleted medicines.
            .filter { !protectLocalData || !it.isFromCache || it.medicines.isNotEmpty() }
            .map { it.medicines }
            .distinctUntilChanged()

    fun observeMedicineCabinet(pairCode: String, includeRevision: Boolean = true): Flow<MedicineCabinetSnapshot> = callbackFlow {
        val db = firestore
        if (db == null) {
            close(IllegalStateException("Không thể kết nối Firebase."))
            awaitClose { }
            return@callbackFlow
        }

        val code = pairCode.trim().uppercase()
        val query = if (includeRevision) db.cabinetQuery(code) else db.collection(MEDICINES).whereEqualTo("pairCode", code)
        val registration = query
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }

                if (snapshot == null) return@addSnapshotListener
                trySend(snapshot.toCabinetSnapshot(code))
            }

        awaitClose { registration.remove() }
    }.retryConnection()

    suspend fun syncDoseLog(pairCode: String, log: DoseLogModel) {
        val db = requireNotNull(firestore) { "Firebase chưa được cấu hình." }
        val normalizedPairCode = pairCode.trim().uppercase().ifBlank { log.pairCode }
        val syncedLog = log.copy(pairCode = normalizedPairCode)

        db.collection(DOSE_LOGS)
            .document(syncedLog.documentId())
            .set(syncedLog.toMap())
            .await()
    }

    suspend fun upsertDoseLog(log: RemoteDoseLog) {
        syncDoseLog(log.pairCode, log)
    }

    fun observeTodayDoseLogs(
        pairCode: String,
        dateEpochDay: Long = LocalDate.now().toEpochDay()
    ): Flow<List<DoseLogModel>> = callbackFlow {
        val db = firestore
        if (db == null) {
            close(IllegalStateException("Không thể kết nối Firebase."))
            awaitClose { }
            return@callbackFlow
        }
        val registration = db.collection(DOSE_LOGS)
            .whereEqualTo("pairCode", pairCode.trim().uppercase())
            .whereEqualTo("dateEpochDay", dateEpochDay)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }

                val logs = snapshot?.documents.orEmpty().mapNotNull { document ->
                    val timestamp = document.getLong("timestamp")
                        ?: document.getLong("takenTimestamp")
                        ?: 0L
                    DoseLogModel(
                        pairCode = document.getString("pairCode") ?: return@mapNotNull null,
                        scheduleId = document.getLong("scheduleId") ?: return@mapNotNull null,
                        medicineName = document.getString("medicineName").orEmpty(),
                        dateEpochDay = document.getLong("dateEpochDay") ?: dateEpochDay,
                        isTaken = document.getBoolean("isTaken") == true,
                        takenTime = document.getString("takenTime").orEmpty(),
                        timestamp = timestamp,
                        medicineId = document.getLong("medicineId") ?: -1L,
                        dosage = document.getString("dosage").orEmpty(),
                        instruction = document.getString("instruction").orEmpty(),
                        reminderTime = document.getString("reminderTime").orEmpty(),
                        takenTimestamp = document.getLong("takenTimestamp") ?: timestamp.takeIf { it > 0L },
                        remoteMedicineId = document.getString("remoteMedicineId").orEmpty()
                    )
                }.sortedBy { it.reminderTime }
                trySend(logs)
            }

        awaitClose { registration.remove() }
    }.buffer(Channel.CONFLATED).distinctUntilChanged().retryConnection()

    private fun <T> Flow<T>.retryConnection(): Flow<T> = retryWhen { cause, attempt ->
        val retryable = cause is FirebaseFirestoreException &&
            (cause.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                cause.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED)
        if (retryable) delay(1_000L * (attempt + 1).coerceAtMost(5))
        retryable
    }

    suspend fun addMedicine(
        pairCode: String,
        name: String,
        dosage: String,
        instruction: String,
        times: List<String>
    ): String {
        return addOrUpdateMedicine(
            pairCode = pairCode,
            name = name,
            dosage = dosage,
            instruction = instruction,
            scheduleTimes = times
        )
    }

    private fun DoseLogModel.documentId(): String {
        return "${pairCode}_${dateEpochDay}_${scheduleId}"
    }

    companion object {
        private const val ELDERLY_PROFILES = "elderly_profiles"
        private const val DOSE_LOGS = "dose_logs"
        private const val MEDICINES = "medicines"

        // Read the version in the same query snapshot as the medicines. The lowercase key
        // keeps metadata outside legacy queries that use the uppercase pairing code.
        private fun FirebaseFirestore.cabinetQuery(code: String) =
            collection(MEDICINES).whereIn("pairCode", listOf(code, cabinetRevisionKey(code)))
    }
}

private const val CABINET_REVISION_PREFIX = "cabinet-revision:"
private const val CABINET_REVISION = "cabinetRevision"

private fun historyKey(code: String) = "history:${code.trim().uppercase()}"

private fun cabinetRevisionKey(code: String) = "$CABINET_REVISION_PREFIX$code"

private fun QuerySnapshot.toCabinetSnapshot(code: String): MedicineCabinetSnapshot {
    val documents = documents
    val revisionId = cabinetRevisionKey(code)
    return MedicineCabinetSnapshot(
        pairCode = code,
        medicines = documents.filterNot { it.id == revisionId }
            .mapNotNull { it.toMedicineModel() }.sortedByDescending { it.createdAt },
        isFromCache = metadata.isFromCache,
        hasPendingWrites = metadata.hasPendingWrites(),
        revision = documents.firstOrNull { it.id == revisionId }?.getLong(CABINET_REVISION) ?: 0L
    )
}

// Concurrent offline deletes keep the earliest end of the same prescription.
private fun DocumentSnapshot.endOfPrescription(): Long =
    minOf(getLong("effectiveUntil") ?: Long.MAX_VALUE,
        (get("endedAt") as? List<*>)?.filterIsInstance<Long>()?.minOrNull() ?: Long.MAX_VALUE)

private fun DocumentSnapshot.toMedicineModel(): MedicineModel? {
    val pairCode = getString("pairCode") ?: return null
    return MedicineModel(
        id = getString("id") ?: id,
        pairCode = pairCode,
        name = getString("name").orEmpty(),
        dosage = getString("dosage").orEmpty(),
        instruction = getString("instruction").orEmpty(),
        scheduleTimes = getStringListField("scheduleTimes"),
        repeatType = getString("repeatType") ?: "DAILY",
        startDateEpochDay = getLong("startDateEpochDay") ?: 0L,
        notes = getString("notes").orEmpty(),
        createdAt = getLong("createdAt") ?: 0L,
        activeIngredients = getStringListField("activeIngredients"),
        ingredientStatus = getString("ingredientStatus") ?: "UNRESOLVED",
        ingredientSource = getString("ingredientSource").orEmpty(),
        ingredientsConfirmedAt = getLong("ingredientsConfirmedAt") ?: 0L,
        safetyDatasetVersion = getString("safetyDatasetVersion").orEmpty(),
        effectiveFrom = getLong("effectiveFrom") ?: 0L,
        effectiveUntil = endOfPrescription()
    )
}

private fun MedicineModel.toMap(): Map<String, Any> {
    return mapOf(
        "id" to id,
        "pairCode" to pairCode,
        "name" to name,
        "dosage" to dosage,
        "instruction" to instruction,
        "scheduleTimes" to scheduleTimes,
        "repeatType" to repeatType,
        "startDateEpochDay" to startDateEpochDay,
        "notes" to notes,
        "activeIngredients" to activeIngredients,
        "ingredientStatus" to ingredientStatus,
        "ingredientSource" to ingredientSource,
        "ingredientsConfirmedAt" to ingredientsConfirmedAt,
        "safetyDatasetVersion" to safetyDatasetVersion,
        "createdAt" to createdAt
    )
}

private fun DoseLogModel.toMap(): Map<String, Any?> {
    val effectiveTimestamp = takenTimestamp ?: timestamp.takeIf { it > 0L } ?: 0L
    return mapOf(
        "pairCode" to pairCode,
        "scheduleId" to scheduleId,
        "medicineName" to medicineName,
        "dateEpochDay" to dateEpochDay,
        "isTaken" to isTaken,
        "takenTime" to takenTime.ifBlank {
            if (isTaken && effectiveTimestamp > 0L) effectiveTimestamp.formatHourMinute() else ""
        },
        "timestamp" to effectiveTimestamp,
        "medicineId" to medicineId,
        "dosage" to dosage,
        "instruction" to instruction,
        "reminderTime" to reminderTime,
        "takenTimestamp" to takenTimestamp,
        "remoteMedicineId" to remoteMedicineId,
        "updatedAt" to Timestamp.now()
    )
}

private fun Long.formatHourMinute(): String {
    return DateTimeFormatter.ofPattern("HH:mm")
        .withZone(ZoneId.systemDefault())
        .format(Instant.ofEpochMilli(this))
}

private fun com.google.firebase.firestore.DocumentSnapshot.getStringListField(
    field: String
): List<String> {
    return (get(field) as? List<*>)
        .orEmpty()
        .mapNotNull { it as? String }
}
