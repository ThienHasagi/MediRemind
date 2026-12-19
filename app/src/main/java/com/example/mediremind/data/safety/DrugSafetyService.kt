package com.example.mediremind.data.safety

import com.example.mediremind.data.ai.IngredientNormalization
import com.example.mediremind.data.remote.FirestoreMedicineModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import java.util.Locale

data class IngredientReviewRow(
    val id: String, val name: String, val ingredients: List<String>, val source: String,
    val message: String = "", val previouslyConfirmed: Boolean = false
)
data class MedicineSafetyReview(
    val pairCode: String, val rows: List<IngredientReviewRow>,
    val cabinet: List<SafetyMedicine>, val report: SafetyReport? = null
)
data class MedicineSafetyUiState(
    val review: MedicineSafetyReview? = null,
    val ingredients: Map<String, String> = emptyMap(),
    val progress: String? = null,
    val error: String? = null,
    val suggestingFor: String? = null,
    val isCommitting: Boolean = false
)

class DrugSafetyService(
    private val dao: DrugSafetyDao,
    private val normalize: suspend (String) -> IngredientNormalization
) {
    private val rules by lazy { DrugInteractionSeed.rules() }

    suspend fun prepare(
        pairCode: String, candidateId: String, name: String, cabinet: List<FirestoreMedicineModel>
    ): MedicineSafetyReview = withContext(Dispatchers.IO) {
        val all = listOf(FirestoreMedicineModel(id = candidateId, name = name)) + cabinet.filterNot { it.id == candidateId }
        val confirmed = cabinetIngredients(cabinet, candidateId)
        val confirmedById = confirmed.associate { it.id to it.ingredients }
        val namesToLookUp = all.filter { confirmedById[it.id].isNullOrEmpty() }.mapTo(mutableSetOf()) { exactName(it.name) }
        val savedProfiles = try {
            dao.getMedicineSafety(pairCode)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Confirmed ingredients from Firebase and manual entry are still available.
            emptyList()
        }
        val profilesByName = savedProfiles.filter { it.confirmedAt > 0 && exactName(it.medicineName) in namesToLookUp }
            .mapNotNull { profile ->
                runCatching { decodeIngredients(profile.ingredientsJson) }.getOrNull()?.let { profile to it }
            }.groupBy { (profile, _) -> exactName(profile.medicineName) }
        val rows = all.map { medicine ->
            val remoteIngredients = confirmedById[medicine.id].orEmpty()
            if (remoteIngredients.isNotEmpty()) {
                return@map IngredientReviewRow(medicine.id, medicine.name,
                    remoteIngredients, medicine.ingredientSource, previouslyConfirmed = true)
            }
            val sameName = profilesByName[exactName(medicine.name)].orEmpty()
            val saved = sameName.firstOrNull { (profile, _) -> profile.medicineId == medicine.id }
                ?: sameName.distinctBy { (_, ingredients) -> ingredients }.singleOrNull()
            if (saved == null) localSuggestion(medicine)
            else IngredientReviewRow(medicine.id, medicine.name, saved.second, saved.first.source,
                previouslyConfirmed = saved.first.medicineId == medicine.id)
        }
        MedicineSafetyReview(pairCode, rows, confirmed)
    }

    private fun localSuggestion(medicine: FirestoreMedicineModel): IngredientReviewRow {
        val suggested = InnNames.suggestFromName(medicine.name)
        if (suggested.isNotEmpty()) return IngredientReviewRow(medicine.id, medicine.name, suggested, "LABEL",
            "Gợi ý theo tên thuốc. Đối chiếu đủ hoạt chất trên bao bì hoặc đơn gốc.")
        return IngredientReviewRow(medicine.id, medicine.name, emptyList(), "MANUAL",
            "Nhập hoạt chất từ bao bì hoặc dùng gợi ý AI.")
    }

    suspend fun suggestIngredients(name: String): List<String> = withContext(Dispatchers.IO) {
        val suggestion = withTimeoutOrNull(6_000) { normalize(name) }
        suggestion?.takeIf { it.status == "RESOLVED" }?.ingredients.orEmpty()
    }

    suspend fun check(review: MedicineSafetyReview, inputs: Map<String, String>): MedicineSafetyReview = withContext(Dispatchers.Default) {
        val rows = review.rows.map { row ->
            val ingredients = try { InnNames.parseInput(inputs[row.id].orEmpty()) }
            catch (failure: IllegalArgumentException) { throw IllegalArgumentException("${row.name}: ${failure.message}") }
            row.copy(ingredients = ingredients,
                source = when {
                    ingredients != row.ingredients || row.ingredients.isEmpty() -> "MANUAL_CONFIRMED"
                    row.source == "AI" -> "AI_CONFIRMED"
                    row.source == "LABEL" -> "LABEL_CONFIRMED"
                    else -> row.source
                },
                message = "", previouslyConfirmed = true)
        }
        val candidate = rows.first()
        val report = DrugSafetyChecker.check(SafetyMedicine(candidate.id, candidate.name, candidate.ingredients),
            rows.drop(1).map { SafetyMedicine(it.id, it.name, it.ingredients) }, rules)
        review.copy(rows = rows, report = report)
    }

    suspend fun remember(review: MedicineSafetyReview, confirmedAt: Long) = withContext(Dispatchers.IO) {
        require(review.report != null && review.rows.all { it.previouslyConfirmed && it.ingredients.isNotEmpty() })
        dao.saveMedicineSafety(review.rows.map {
            MedicineSafetyEntity(review.pairCode, it.id, it.name, JSONArray(it.ingredients).toString(), it.source, confirmedAt)
        })
    }

    companion object {
        private val whitespace = Regex("\\s+")
        private fun exactName(name: String) = name.trim().lowercase(Locale.ROOT).replace(whitespace, " ")

        fun cabinetIngredients(cabinet: List<FirestoreMedicineModel>, candidateId: String): List<SafetyMedicine> =
            cabinet.filterNot { it.id == candidateId }
                .map { SafetyMedicine(it.id, it.name, it.confirmedIngredients()) }
                .sortedBy { it.id }

        private fun FirestoreMedicineModel.confirmedIngredients(): List<String> {
            if (ingredientStatus != "CONFIRMED" || ingredientsConfirmedAt <= 0) return emptyList()
            return InnNames.list(activeIngredients).takeIf { it.size <= 20 && it.all(InnNames::isValid) }.orEmpty()
        }

        fun decodeIngredients(json: String): List<String> {
            val array = JSONArray(json)
            return InnNames.list((0 until array.length()).map { array.getString(it) })
                .also { require(it.isNotEmpty() && it.all(InnNames::isValid)) }
        }
    }
}
