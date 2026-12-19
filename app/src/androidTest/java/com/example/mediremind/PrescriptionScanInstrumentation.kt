package com.example.mediremind

import android.app.Activity
import android.app.Instrumentation
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Bundle
import com.example.mediremind.data.ai.GeminiSettings
import com.example.mediremind.data.ai.PrescriptionParser
import com.example.mediremind.data.ai.MedicineFormPrefill
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/** Opt-in live Gemini smoke test. Uses a synthetic image and the configured test device key. */
class PrescriptionScanInstrumentation : Instrumentation() {
    private var dashboardSuite = false
    private var cabinetSavePort: Int? = null
    private var offline = false
    private var safetySuite = false
    private var safetyLive = false
    private var voiceSuite = false
    private var playAudio = false
    private var lockedDose = false
    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        dashboardSuite = arguments?.getString("suite") == "dashboard"
        if (arguments?.getString("suite") == "cabinet-save") {
            cabinetSavePort = requireNotNull(arguments.getString("firestorePort")?.toIntOrNull())
        }
        offline = arguments?.getString("offline") == "true"
        safetySuite = arguments?.getString("suite") == "safety"
        safetyLive = arguments?.getString("live") == "true"
        voiceSuite = arguments?.getString("suite") == "voice"
        playAudio = arguments?.getString("audio") == "true"
        lockedDose = arguments?.getString("lockedDose") == "true"
        start()
    }

    override fun onStart() {
        cabinetSavePort?.let { CabinetSaveSmokeTest(this).run(it); return }
        if (voiceSuite) { VoiceReminderSmokeTest(this).run(playAudio, lockedDose); return }
        if (safetySuite) { DrugSafetySmokeTest(this).run(safetyLive); return }
        if (dashboardSuite) { DashboardSmokeTest(this).run(offline); return }
        val report = Bundle()
        val bitmap = Bitmap.createBitmap(1600, 1600, Bitmap.Config.ARGB_8888)
        try {
            val parser = PrescriptionParser(GeminiSettings(targetContext)::apiKey)
            val unclear = parser.parseJsonArray("""[{"medicineName":"", "dosage":"1 vien", "instruction":null,
                "timesPerDay":2, "scheduleTimes":["25:00","07:15"], "repeatType":"DAILY",
                "startDate":"2026-02-30", "uncertainFields":["dosage"]}]""").single()
            check(unclear.medicineName.isEmpty() && unclear.dosage.isEmpty() && unclear.instruction.isEmpty())
            check(unclear.startDate.isEmpty() && unclear.scheduleTimes == listOf("07:15"))
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.WHITE)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 38f }
            listOf(
                "DON THUOC THU NGHIEM - KHONG DUNG DIEU TRI",
                "Du lieu gia lap de kiem tra OCR", "",
                "1. Paracetamol 500mg",
                "Moi lan 1 vien. Ngay 2 lan: 07h15 va 19h45. Sau an.",
                "Bat dau uong ngay 02/12/2026. Dung trong 3 ngay.", "",
                "2. Vitamin C 500mg",
                "Moi lan 1 vien. Ngay 1 lan: sang. Sau an.", "",
                "3. Cetirizine 10mg",
                "Chi uong khi ngua. Khong ghi lieu luong."
            ).forEachIndexed { index, line -> canvas.drawText(line, 55f, 90f + index * 100f, paint) }
            val medicines = runBlocking {
                withTimeout(45_000) {
                    parser.parsePrescription(bitmap).getOrThrow()
                }
            }
            check(medicines.size == 3) { "Expected all three medicines from image" }
            val paracetamol = medicines.single { it.medicineName.contains("Paracetamol", true) }
            val vitamin = medicines.single { it.medicineName.contains("Vitamin C", true) }
            check(paracetamol.medicineName.contains("500") && vitamin.medicineName.contains("500")) {
                "Medicine strengths must be preserved"
            }
            check(paracetamol.dosage.contains("1") && vitamin.dosage.contains("1")) { "Incorrect dose" }
            check(paracetamol.timesPerDay == 2 && vitamin.timesPerDay == 1) { "Incorrect frequency" }
            val completeForm = MedicineFormPrefill.from(paracetamol)
            check(completeForm.scheduleTimes == listOf("07:15", "19:45")) { "Incorrect explicit times" }
            check(completeForm.repeatType == "DAILY" && completeForm.startDate == "2026-12-02") { "Missing repeat/start date" }
            check(completeForm.instruction.contains("3")) { "Duration notes were lost" }
            val partialForm = MedicineFormPrefill.from(vitamin)
            check(partialForm.scheduleTimes.isEmpty() && partialForm.startDate.isEmpty()) { "Invented time/start date" }
            check(partialForm.instruction.contains("sáng", true) || partialForm.instruction.contains("sang", true)) {
                "Morning instructions were lost: ${partialForm.instruction}"
            }
            val asNeeded = MedicineFormPrefill.from(medicines.single { it.medicineName.contains("Cetirizine", true) })
            check(asNeeded.repeatType == "AS_NEEDED" && asNeeded.scheduleTimes.isEmpty() && asNeeded.dosage.isEmpty()) {
                "As-needed medicine received an invented dose or fixed schedule"
            }
            report.putString("stream", "PASS: Complete prescription prefills existing form fields; partial and as-needed prescriptions leave unknown values empty.\n")
            finish(Activity.RESULT_OK, report)
        } catch (failure: Exception) {
            val key = GeminiSettings(targetContext).apiKey()
            val detail = failure.message.orEmpty().let { if (key.isBlank()) it else it.replace(key, "[REDACTED]") }
                .replace(Regex("(?:AIza[0-9A-Za-z_-]+|AQ\\.[0-9A-Za-z_.-]+)"), "[REDACTED]")
            report.putString("stream", "FAIL: Prescription scan (${failure.javaClass.simpleName}): ${detail.take(1000)}\n")
            finish(Activity.RESULT_CANCELED, report)
        } finally {
            bitmap.recycle()
        }
    }
}
