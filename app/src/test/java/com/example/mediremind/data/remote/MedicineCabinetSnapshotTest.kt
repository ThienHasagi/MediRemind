package com.example.mediremind.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class MedicineCabinetSnapshotTest {
    private val code = "BA-1234"
    private val medicines = listOf(MedicineModel(id = "one", pairCode = code, name = "Thuốc mẫu"))

    @Test fun acceptsLiveMedicinesForTheCurrentPair() {
        val snapshot = MedicineCabinetSnapshot(code, medicines, isFromCache = false, hasPendingWrites = false)

        assertSame(medicines, snapshot.confirmedMedicinesFor(" ba-1234 "))
        assertNull(snapshot.confirmedMedicinesFor("BA-5678"))
    }

    @Test fun acceptsEmptyCabinetOnceTheServerConfirmsIt() {
        val snapshot = MedicineCabinetSnapshot(code, emptyList(), isFromCache = true, hasPendingWrites = false)

        assertNull(snapshot.confirmedMedicinesFor(code))
        assertEquals(emptyList<MedicineModel>(), snapshot.copy(isFromCache = false).confirmedMedicinesFor(code))
    }

    @Test fun requiresSynchronizationForCachedOrPendingMedicineData() {
        val snapshot = MedicineCabinetSnapshot(code, medicines, isFromCache = false, hasPendingWrites = false)

        assertNull(snapshot.copy(isFromCache = true).confirmedMedicinesFor(code))
        assertNull(snapshot.copy(hasPendingWrites = true).confirmedMedicinesFor(code))
    }
}
