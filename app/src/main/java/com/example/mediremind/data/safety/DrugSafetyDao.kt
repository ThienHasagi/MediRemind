package com.example.mediremind.data.safety

import androidx.room.*

@Entity(tableName = "drug_interactions", primaryKeys = ["ingredientA", "ingredientB"])
data class DrugInteractionEntity(
    val ingredientA: String, val ingredientB: String, val severity: String,
    val effect: String, val recommendation: String, val sourceUrl: String,
    val datasetVersion: String
)

@Entity(tableName = "medicine_safety", primaryKeys = ["pairCode", "medicineId"])
data class MedicineSafetyEntity(
    val pairCode: String, val medicineId: String, val medicineName: String,
    val ingredientsJson: String, val source: String, val confirmedAt: Long
)

@Dao
interface DrugSafetyDao {
    @Query("SELECT * FROM medicine_safety WHERE pairCode = :pairCode")
    suspend fun getMedicineSafety(pairCode: String): List<MedicineSafetyEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveMedicineSafety(medicines: List<MedicineSafetyEntity>)
}
