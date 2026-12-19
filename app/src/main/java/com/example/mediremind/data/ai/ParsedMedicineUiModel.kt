package com.example.mediremind.data.ai

import java.time.LocalDate
import java.time.LocalTime

data class ParsedMedicineUiModel(
    val medicineName: String,
    val dosage: String,
    val timesPerDay: Int,
    val scheduleTimes: List<String>,
    val instruction: String,
    val repeatType: String = "",
    val startDate: String = "",
    val uncertainFields: List<String> = emptyList()
) {
    /** Unreadable and invalid values must never look like confirmed prescription data. */
    fun normalized(): ParsedMedicineUiModel {
        fun clear(field: String, value: String) = if (field in uncertainFields) "" else value.trim()
        val times = if ("scheduleTimes" in uncertainFields) emptyList() else scheduleTimes
            .filter { it.matches(Regex("\\d{2}:\\d{2}")) && runCatching { LocalTime.parse(it) }.isSuccess }
            .distinct().sorted()
        val repeat = clear("repeatType", repeatType).takeIf { it in REPEAT_TYPES }.orEmpty()
        return copy(
            medicineName = clear("medicineName", medicineName),
            dosage = clear("dosage", dosage),
            instruction = clear("instruction", instruction),
            timesPerDay = if ("timesPerDay" in uncertainFields) 0 else timesPerDay.takeIf { it in 1..24 } ?: 0,
            scheduleTimes = if (repeat == "AS_NEEDED") emptyList() else times,
            repeatType = repeat,
            startDate = clear("startDate", startDate).takeIf {
                it.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) && runCatching { LocalDate.parse(it) }.isSuccess
            }.orEmpty()
        )
    }

    companion object {
        val REPEAT_TYPES = setOf("DAILY", "WEEKLY", "MONTHLY", "YEARLY", "AS_NEEDED")
    }
}

/** The existing form fields; no guessed repeat type, date or time for a scanned prescription. */
data class MedicineFormPrefill(
    val name: String,
    val dosage: String,
    val instruction: String,
    val repeatType: String,
    val startDate: String,
    val scheduleTimes: List<String>,
    val prescribedTimesPerDay: Int = 0
) {
    companion object {
        fun from(medicine: ParsedMedicineUiModel?, today: LocalDate = LocalDate.now()): MedicineFormPrefill {
            if (medicine == null) return MedicineFormPrefill("", "", "", "DAILY", today.toString(), listOf("08:00"))
            val parsed = medicine.normalized()
            return MedicineFormPrefill(parsed.medicineName, parsed.dosage, parsed.instruction,
                parsed.repeatType, parsed.startDate, parsed.scheduleTimes, parsed.timesPerDay)
        }
    }
}
