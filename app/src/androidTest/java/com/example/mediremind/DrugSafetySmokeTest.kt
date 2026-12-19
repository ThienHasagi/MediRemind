package com.example.mediremind

import android.app.Activity
import android.app.Instrumentation
import android.os.Bundle
import androidx.room.Room
import com.example.mediremind.data.ai.*
import com.example.mediremind.data.local.AppDatabase
import com.example.mediremind.data.remote.FirestoreMedicineModel
import com.example.mediremind.data.repository.MedicineRepository
import com.example.mediremind.data.safety.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.util.UUID

/** Independent databases and synthetic names only. No Firestore writes or patient data. */
class DrugSafetySmokeTest(private val instrumentation: Instrumentation) {
    fun run(live: Boolean) {
        val report = Bundle()
        val context = instrumentation.targetContext
        val name = "drug-safety-test-${UUID.randomUUID()}.db"
        var database: AppDatabase? = null
        try {
            createVersion3Fixture(name)
            database = Room.databaseBuilder(context, AppDatabase::class.java, name)
                .addMigrations(AppDatabase.MIGRATION_3_4).build()
            val db = database
            runBlocking {
                withTimeout(150_000) {
                    // Opening through Room validates the entire migrated schema and preserves rows/IDs/FKs.
                    check(db.medicineDao().countMedicines() == 1)
                    check(db.medicineDao().getSchedulesForMedicine(41).single().id == 51L)
                    check(db.doseLogDao().getDoseLogsByDay(20_000).single().scheduleId == 51L)
                    val migrated = db.openHelper.readableDatabase.query("SELECT activeIngredientsJson, ingredientStatus FROM medicines WHERE id=41")
                    migrated.use { check(it.moveToFirst() && it.getString(0) == "[]" && it.getString(1) == "UNRESOLVED") }

                    val normalizer = IngredientNormalizer { "unused" }
                    val valid = normalizer.parse("""{"status":"RESOLVED","ingredients":["Acetaminophen","caffeine"],"note":""}""")
                    check(valid.ingredients == listOf("caffeine", "paracetamol"))
                    check(normalizer.parse("""{"status":"UNCERTAIN","ingredients":["paracetamol"],"note":"Unknown variant"}""").ingredients.isEmpty())
                    listOf(
                        """{"status":"RESOLVED","ingredients":[],"note":""}""",
                        """{"status":"RESOLVED","ingredients":["paracetamol 500mg"],"note":""}""",
                        """{"status":"SAFE","ingredients":["paracetamol"],"note":""}""",
                        """{"status":"RESOLVED","ingredients":[12],"note":""}""",
                        "not JSON"
                    ).forEach { check(runCatching { normalizer.parse(it) }.isFailure) }

                    var aiCalls = 0
                    val service = DrugSafetyService(db.drugSafetyDao()) { brand ->
                        aiCalls++
                        when (brand) {
                            "Panadol Extra" -> IngredientNormalization("RESOLVED", listOf("paracetamol", "caffeine"), "")
                            "Old pain medicine" -> IngredientNormalization("RESOLVED", listOf("paracetamol"), "")
                            else -> throw java.io.IOException("Synthetic offline failure")
                        }
                    }
                    val cabinet = listOf(FirestoreMedicineModel(id = "old", pairCode = "TEST", name = "Old pain medicine", repeatType = "AS_NEEDED"))
                    val first = service.prepare("EMPTY", "first", "Panadol 500mg", emptyList())
                    check(first.rows.single().ingredients == listOf("paracetamol"))
                    val firstReport = service.check(first, mapOf("first" to "paracetamol")).report!!
                    check(!firstReport.requiresReview && firstReport.canSave(SafetyAcknowledgment(), 0))

                    val review = service.prepare("TEST", "new", "Panadol Extra", cabinet)
                    check(review.report == null && review.rows.size == 2 && review.rows.none { it.previouslyConfirmed })
                    check(review.rows.last().ingredients.isEmpty() && aiCalls == 0)
                    val checked = service.check(review, mapOf("new" to "caffeine, paracetamol", "old" to "paracetamol"))
                    check(checked.report!!.duplicates.single().ingredients == listOf("paracetamol"))
                    check(runCatching { service.check(review, mapOf("new" to "paracetamol")) }.isFailure)
                    check(aiCalls == 0)
                    check(service.suggestIngredients("Old pain medicine") == listOf("paracetamol") && aiCalls == 1)
                    service.remember(checked, 123_456)
                    check(db.drugSafetyDao().getMedicineSafety("TEST").size == 2)

                    val offlineService = DrugSafetyService(db.drugSafetyDao()) { throw java.io.IOException("No network") }
                    val cached = offlineService.prepare("TEST", "new", "Panadol Extra", cabinet)
                    check(cached.rows.all { it.previouslyConfirmed && it.ingredients.isNotEmpty() })
                    val offlineChecked = offlineService.check(cached, cached.rows.associate { it.id to it.ingredients.joinToString(", ") })
                    check(offlineChecked.report!!.duplicates.size == 1)
                    val unknown = offlineService.prepare("OTHER-PAIR", "new", "Unknown variant", cabinet)
                    check(unknown.rows.all { it.ingredients.isEmpty() })
                    val manual = offlineService.check(unknown, mapOf("new" to "ibuprofen", "old" to "warfarin"))
                    check(manual.report!!.interactions.single().rule.severity == "MAJOR")
                    check(manual.rows.all { it.source == "MANUAL_CONFIRMED" })

                    val legacyCabinet = listOf(FirestoreMedicineModel(id = "old", name = "Diclofenac sodium 50 mg"))
                    val proposed = offlineService.prepare("TEST-LABELS", "new", "Xarelto 20 mg", legacyCabinet)
                    check(proposed.rows.all { it.source == "LABEL" && !it.previouslyConfirmed })
                    val checkedLabels = offlineService.check(proposed, proposed.rows.associate { it.id to it.ingredients.joinToString(", ") })
                    check(checkedLabels.report!!.interactions.single().rule.severity == "MAJOR")
                    check(checkedLabels.report!!.datasetVersion == DrugInteractionSeed.VERSION)

                    val repository = MedicineRepository(db.medicineDao(), db.doseLogDao())
                    val remote = FirestoreMedicineModel(id = "remote", name = "Synthetic medicine", dosage = "Test", instruction = "Test only",
                        scheduleTimes = listOf("08:00"), activeIngredients = listOf("paracetamol", "caffeine"), ingredientStatus = "CONFIRMED")
                    repository.syncRemoteMedicines(listOf(remote))
                    check(DrugSafetyService.decodeIngredients(db.medicineDao().getMedicineByRemoteId("remote")!!.activeIngredientsJson) == listOf("caffeine", "paracetamol"))
                    repository.syncRemoteMedicines(listOf(remote.copy(activeIngredients = listOf("paracetamol"))))
                    check(DrugSafetyService.decodeIngredients(db.medicineDao().getMedicineByRemoteId("remote")!!.activeIngredientsJson) == listOf("paracetamol"))

                    if (live) {
                        val ai = IngredientNormalizer(GeminiSettings(context)::apiKey)
                        val examples = listOf(
                            "Panadol Extra 500 mg / 65 mg viên nén tại Việt Nam" to setOf("paracetamol", "caffeine"),
                            "Augmentin 875 mg / 125 mg viên nén" to setOf("amoxicillin", "clavulanic acid"),
                            "Aspirin 81 mg viên nén" to setOf("acetylsalicylic acid")
                        )
                        examples.forEach { (brand, expected) ->
                            instrumentation.sendStatus(0, Bundle().apply { putString("stream", "Live normalization: $brand\n") })
                            val result = ai.normalize(brand)
                            check(result.status == "RESOLVED" && result.ingredients.toSet() == expected) { "Unexpected ingredient normalization for synthetic brand example" }
                        }
                        val unknownResult = ai.normalize("ThuocGiaLapKhongTonTaiXQZ-49382")
                        check(unknownResult.status != "RESOLVED" && unknownResult.ingredients.isEmpty())
                    }
                }
            }
            report.putString("stream", "PASS: Room migration, first medicine without AI, opt-in AI lookup, local duplicate and interaction checks, confirmed ingredient cache, INN sync" +
                if (live) "; live Gemini 3 brands + unknown.\n" else ".\n")
            instrumentation.finish(Activity.RESULT_OK, report)
        } catch (failure: Exception) {
            // Avoid printing raw provider exceptions or credentials.
            val detail = failure.message.orEmpty().lowercase()
            val category = when {
                "503" in detail || "unavailable" in detail || "overload" in detail -> "provider-unavailable"
                "500" in detail || "internal" in detail -> "provider-internal-error"
                "404" in detail || "not found" in detail -> "model-unavailable"
                "429" in detail || "quota" in detail -> "quota-or-rate-limit"
                "api key" in detail || "403" in detail || "401" in detail -> "credential-or-access-error"
                else -> "unspecified"
            }
            report.putString("stream", "FAIL: Drug safety suite (${failure.javaClass.simpleName}, $category); " +
                failure.stackTrace.take(4).joinToString { "${it.className}:${it.lineNumber}" } + "\n")
            instrumentation.finish(Activity.RESULT_CANCELED, report)
        } finally {
            database?.close()
            context.deleteDatabase(name)
        }
    }

    private fun createVersion3Fixture(name: String) {
        instrumentation.targetContext.openOrCreateDatabase(name, 0, null).use { db ->
            db.execSQL("CREATE TABLE medicines (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, remoteId TEXT, name TEXT NOT NULL, dosage TEXT NOT NULL, instruction TEXT NOT NULL, repeatType TEXT NOT NULL, startDateEpochDay INTEGER NOT NULL, notes TEXT NOT NULL, createdAt INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE schedules (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, medicineId INTEGER NOT NULL, reminderTime TEXT NOT NULL, isActive INTEGER NOT NULL, FOREIGN KEY(medicineId) REFERENCES medicines(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
            db.execSQL("CREATE INDEX index_schedules_medicineId ON schedules(medicineId)")
            db.execSQL("CREATE INDEX index_schedules_reminderTime ON schedules(reminderTime)")
            db.execSQL("CREATE TABLE dose_logs (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, medicineId INTEGER NOT NULL, scheduleId INTEGER NOT NULL, dateEpochDay INTEGER NOT NULL, isTaken INTEGER NOT NULL, takenTimestamp INTEGER, FOREIGN KEY(medicineId) REFERENCES medicines(id) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(scheduleId) REFERENCES schedules(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
            db.execSQL("CREATE INDEX index_dose_logs_medicineId ON dose_logs(medicineId)")
            db.execSQL("CREATE INDEX index_dose_logs_scheduleId ON dose_logs(scheduleId)")
            db.execSQL("CREATE UNIQUE INDEX index_dose_logs_scheduleId_dateEpochDay ON dose_logs(scheduleId,dateEpochDay)")
            db.execSQL("INSERT INTO medicines VALUES (41,NULL,'Migration fixture','Test','Synthetic data','DAILY',0,'',1)")
            db.execSQL("INSERT INTO schedules VALUES (51,41,'08:00',1)")
            db.execSQL("INSERT INTO dose_logs VALUES (61,41,51,20000,1,123456)")
            db.version = 3
        }
    }
}
