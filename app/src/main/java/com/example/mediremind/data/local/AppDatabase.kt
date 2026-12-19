package com.example.mediremind.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.mediremind.data.safety.DrugInteractionEntity
import com.example.mediremind.data.safety.MedicineSafetyEntity
import com.example.mediremind.data.safety.DrugSafetyDao

@Database(
    entities = [
        MedicineEntity::class,
        ScheduleEntity::class,
        DoseLogEntity::class,
        DrugInteractionEntity::class,
        MedicineSafetyEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun medicineDao(): MedicineDao
    abstract fun doseLogDao(): DoseLogDao
    abstract fun drugSafetyDao(): DrugSafetyDao

    companion object {
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE dose_logs ADD COLUMN uploaded INTEGER NOT NULL DEFAULT 0")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_dose_logs_isTaken_uploaded_dateEpochDay_takenTimestamp " +
                    "ON dose_logs (isTaken, uploaded, dateEpochDay, takenTimestamp)")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE medicines ADD COLUMN activeIngredientsJson TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE medicines ADD COLUMN ingredientStatus TEXT NOT NULL DEFAULT 'UNRESOLVED'")
                db.execSQL("CREATE TABLE IF NOT EXISTS drug_interactions (ingredientA TEXT NOT NULL, ingredientB TEXT NOT NULL, severity TEXT NOT NULL, effect TEXT NOT NULL, recommendation TEXT NOT NULL, sourceUrl TEXT NOT NULL, datasetVersion TEXT NOT NULL, PRIMARY KEY(ingredientA, ingredientB))")
                db.execSQL("CREATE TABLE IF NOT EXISTS medicine_safety (pairCode TEXT NOT NULL, medicineId TEXT NOT NULL, medicineName TEXT NOT NULL, ingredientsJson TEXT NOT NULL, source TEXT NOT NULL, confirmedAt INTEGER NOT NULL, PRIMARY KEY(pairCode, medicineId))")
            }
        }
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "medi_remind.db"
                )
                    .addMigrations(MIGRATION_3_4, MIGRATION_4_5)
                    .fallbackToDestructiveMigrationFrom(1, 2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
