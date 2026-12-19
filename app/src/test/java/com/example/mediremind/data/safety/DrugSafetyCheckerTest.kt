package com.example.mediremind.data.safety

import com.example.mediremind.data.remote.FirestoreMedicineModel
import org.junit.Assert.*
import org.junit.Test

class DrugSafetyCheckerTest {
    private val rules = DrugInteractionSeed.rules()
    private fun med(id: String, name: String, vararg inn: String) = SafetyMedicine(id, name, inn.toList())

    @Test fun panadolExtraFindsParacetamolAcrossBrands() {
        val result = DrugSafetyChecker.check(med("new", "Panadol Extra", "paracetamol", "caffeine"),
            listOf(med("old", "Efferalgan", "paracetamol")), rules)
        assertEquals(listOf("paracetamol"), result.duplicates.single().ingredients)
        assertEquals("Efferalgan", result.duplicates.single().medicineName)
    }
    @Test fun acetaminophenAndParacetamolAreSameIngredient() {
        val result = DrugSafetyChecker.check(med("new", "Tylenol", "Acetaminophen"),
            listOf(med("old", "Panadol", "paracetamol")), rules)
        assertEquals(1, result.duplicates.size)
    }
    @Test fun aspirinAliasMatchesWarfarinInteraction() {
        val result = DrugSafetyChecker.check(med("new", "Aspirin", "aspirin"),
            listOf(med("old", "Coumadin", "warfarin sodium")), rules)
        assertEquals("MAJOR", result.interactions.single().rule.severity)
        assertTrue(result.hasHighRisk)
    }
    @Test fun interactionLookupWorksBothDirections() {
        val a = med("new", "One", "clarithromycin")
        val b = med("old", "Two", "simvastatin")
        assertEquals(DrugSafetyChecker.check(a, listOf(b), rules).interactions.single().rule,
            DrugSafetyChecker.check(b, listOf(a), rules).interactions.single().rule)
    }
    @Test fun everyIngredientOfAugmentinIsChecked() {
        val result = DrugSafetyChecker.check(med("new", "Augmentin", "amoxicillin", "clavulanic acid"),
            listOf(med("old1", "Zyloric", "allopurinol"), med("old2", "Amoxil", "amoxicillin")), rules)
        assertEquals("allopurinol", result.interactions.single().existingIngredient)
        assertEquals(listOf("amoxicillin"), result.duplicates.single().ingredients)
    }
    @Test fun distinctRisksAreBothReported() {
        val result = DrugSafetyChecker.check(med("new", "Combination", "aspirin", "paracetamol"),
            listOf(med("1", "Warfarin", "warfarin"), med("2", "Panadol", "paracetamol")), rules)
        assertEquals(listOf("MAJOR", "MODERATE"), result.interactions.map { it.rule.severity })
        assertEquals(1, result.duplicates.size)
    }
    @Test fun allCabinetMedicinesAreCheckedEvenAsNeededOrFuture() {
        val result = DrugSafetyChecker.check(med("new", "Ibuprofen", "ibuprofen"),
            listOf(med("first", "Other", "paracetamol"), med("last", "Anticoagulant", "warfarin")), rules)
        assertEquals("last", result.interactions.single().medicineId)
    }
    @Test fun unknownOldFormulaRemainsExplicitlyUnchecked() {
        val result = DrugSafetyChecker.check(med("new", "Aspirin", "aspirin"), listOf(med("old", "Unknown brand")), rules)
        assertEquals(listOf("Unknown brand"), result.uncheckedMedicines)
    }
    @Test fun unavailableRulesNeverMeanSafe() {
        val result = DrugSafetyChecker.check(med("new", "Unknown compound", "new compound"), emptyList(), rules)
        assertEquals(listOf("new compound"), result.uncoveredIngredients)
        assertTrue(result.requiresReview)
    }
    @Test fun firstSingleIngredientHasNoPairToReview() {
        val result = DrugSafetyChecker.check(med("new", "Betaserc 24mg", "betahistine"), emptyList(), rules)
        assertFalse(result.requiresReview)
    }
    @Test fun unsupportedIngredientStillTriggersDuplicate() {
        val result = DrugSafetyChecker.check(med("new", "One", "caffeine"), listOf(med("old", "Two", "caffeine")), rules)
        assertEquals(1, result.duplicates.size)
        assertTrue("caffeine" in result.uncoveredIngredients)
    }
    @Test fun threeSeverityLevelsAreSortedWithMajorFirst() {
        fun rule(b: String, severity: String) = DrugInteractionEntity("one", b, severity, "Test only", "Test only", "https://example.test", "test")
        val result = DrugSafetyChecker.check(med("new", "New", "one"), listOf(med("old", "Old", "two", "three", "four")),
            listOf(rule("two", "MINOR"), rule("three", "MAJOR"), rule("four", "MODERATE")))
        assertEquals(listOf("MAJOR", "MODERATE", "MINOR"), result.interactions.map { it.rule.severity })
    }
    @Test fun sameMedicineDoesNotDuplicateItself() {
        val medicine = med("same", "Panadol", "paracetamol")
        assertTrue(DrugSafetyChecker.check(medicine, listOf(medicine), rules).duplicates.isEmpty())
    }
    @Test fun duplicateAliasesDoNotProduceRepeatedFindings() {
        val result = DrugSafetyChecker.check(med("new", "A", "paracetamol", "acetaminophen"),
            listOf(med("old", "B", "paracetamol", "acetaminophen")), rules)
        assertEquals(listOf("paracetamol"), result.duplicates.single().ingredients)
    }
    @Test fun interactionsInsideNewFixedDoseCombinationAreNotIgnored() {
        val result = DrugSafetyChecker.check(med("new", "Combination", "tramadol", "sertraline"), emptyList(), rules)
        assertEquals(1, result.interactions.size)
        assertTrue(result.requiresReview)
        assertFalse(result.canSave(SafetyAcknowledgment(), 6_000))
    }

    @Test fun recognizesExactProductNamesWithPrintedStrengths() {
        assertEquals(listOf("paracetamol"), InnNames.suggestFromName("Panadol 500mg"))
        assertEquals(listOf("caffeine", "paracetamol"), InnNames.suggestFromName("Panadol Extra 500mg / 65 mg"))
        assertEquals(listOf("amoxicillin", "clavulanic acid"), InnNames.suggestFromName("Augmentin 875/125 mg"))
        assertTrue(InnNames.suggestFromName("Panadol Cold 500mg").isEmpty())
    }

    @Test fun recognizesBetasercOnlyWhenBothPrintedLabelsAgree() {
        val printed = "Betahistin dihydroclorid (Betaserc 24mg)"
        assertEquals(listOf("betahistine"), InnNames.suggestFromName(printed))
        assertEquals(listOf("betahistine"), InnNames.parseInput("Betahistine dihydrochloride 24 mg"))
        assertTrue(InnNames.suggestFromName("Betahistin dihydroclorid (Augmentin 875/125 mg)").isEmpty())
        val result = DrugSafetyChecker.check(med("new", printed, "Betahistin dihydroclorid"),
            listOf(med("old", "Other medicine", "selegiline hydrochloride")), rules)
        assertEquals("MODERATE", result.interactions.single().rule.severity)
    }

    @Test fun recognizesCompactAndHyphenatedStrengths() {
        assertEquals(listOf("betahistine"), InnNames.suggestFromName("Betaserc24mg"))
        assertEquals(listOf("betahistine"), InnNames.suggestFromName("Betaserc-24 mg"))
        assertEquals(listOf("miconazole"), InnNames.suggestFromName("Miconazole nitrate 2%"))
    }

    @Test(expected = IllegalArgumentException::class) fun ambiguousPanadolNameRequiresAnIngredient() {
        InnNames.parseInput("Panadol")
    }

    @Test fun newlyCoveredInteractionsRequireMajorReviewInBothDirections() {
        listOf("warfarin" to "miconazole nitrate", "linezolid" to "sertraline hydrochloride").forEach { (a, b) ->
            val first = med("a", a, a)
            val second = med("b", b, b)
            for ((candidate, other) in listOf(first to second, second to first)) {
                val result = DrugSafetyChecker.check(candidate, listOf(other), rules)
                assertTrue(result.hasMajorInteraction)
                assertFalse(result.canSave(SafetyAcknowledgment(), 6_000))
                assertTrue(result.uncoveredIngredients.isEmpty())
            }
        }
    }

    @Test fun recognizesBilomagBrandAndTheIngredientPrintedOnItsLabel() {
        val extract = listOf("ginkgo biloba leaf extract")
        assertEquals(extract, InnNames.suggestFromName("Cao kho la bach qua da chuan hoa(Bilomag 80mg)"))
        assertEquals(extract, InnNames.parseInput("Bilomag"))
        assertEquals(extract, InnNames.parseInput("Cao khô lá bạch quả đã chuẩn hóa 80 mg"))
        assertTrue(InnNames.suggestFromName("Paracetamol (Bilomag 80mg)").isEmpty())
    }

    @Test fun cabinetReviewChangesWhenMedicinesOrConfirmedIngredientsChange() {
        val old = FirestoreMedicineModel(id = "old", name = "Aspirin", activeIngredients = listOf("aspirin"),
            ingredientStatus = "CONFIRMED", ingredientsConfirmedAt = 100)
        val original = DrugSafetyService.cabinetIngredients(listOf(old), "new")
        assertEquals(original, DrugSafetyService.cabinetIngredients(listOf(old.copy(dosage = "changed")), "new"))
        assertEquals(original, DrugSafetyService.cabinetIngredients(listOf(old, old.copy(id = "new")), "new"))
        assertNotEquals(original, DrugSafetyService.cabinetIngredients(listOf(old.copy(activeIngredients = listOf("paracetamol"))), "new"))
        assertNotEquals(original, DrugSafetyService.cabinetIngredients(listOf(old.copy(ingredientStatus = "UNRESOLVED")), "new"))
        assertNotEquals(original, DrugSafetyService.cabinetIngredients(emptyList(), "new"))
    }
    @Test fun noSubstringMatchingOfNames() {
        val result = DrugSafetyChecker.check(med("new", "Warfarin", "not warfarin"), listOf(med("old", "Aspirin", "aspirin")), rules)
        assertTrue(result.interactions.isEmpty())
    }
    @Test fun spacingAdviceOnlyForSupportedPairs() {
        val thyroid = DrugSafetyChecker.check(med("new", "Thyroid", "levothyroxine"), listOf(med("old", "Calcium", "calcium carbonate")), rules)
        assertTrue(thyroid.interactions.single().rule.recommendation.contains("4 giờ"))
        val renal = DrugSafetyChecker.check(med("new", "ACE", "lisinopril"), listOf(med("old", "NSAID", "ibuprofen")), rules)
        assertTrue(renal.interactions.single().rule.recommendation.contains("không loại bỏ"))
    }
    @Test fun seedHasUniqueCanonicalPairsSourcesAndValidSeverity() {
        assertTrue(rules.size >= 40)
        assertEquals(rules.size, rules.map { it.ingredientA to it.ingredientB }.toSet().size)
        rules.forEach {
            assertTrue(it.ingredientA < it.ingredientB)
            assertTrue(InnNames.isValid(it.ingredientA) && InnNames.isValid(it.ingredientB))
            assertTrue(it.sourceUrl.startsWith("https://"))
            assertNotNull(InteractionSeverity.valueOf(it.severity))
        }
    }
    @Test fun manualInputsNormalizeExactAliasesAndPreserveDistinctSalts() {
        assertEquals(listOf("caffeine", "paracetamol"), InnNames.parseInput(" Acetaminophen ; CAFFEINE "))
        assertNotEquals(InnNames.canonical("calcium carbonate"), InnNames.canonical("calcium citrate"))
    }

    @Test fun knownBrandsAndSaltNamesFindTheSameInteractionInEitherOrder() {
        val anticoagulant = med("a", "Xarelto 20 mg", *InnNames.suggestFromName("Xarelto 20 mg").toTypedArray())
        val painMedicine = med("b", "Diclofenac sodium 50 mg", *InnNames.suggestFromName("Diclofenac sodium 50 mg").toTypedArray())
        val first = DrugSafetyChecker.check(anticoagulant, listOf(painMedicine), rules)
        val second = DrugSafetyChecker.check(painMedicine, listOf(anticoagulant), rules)
        assertEquals(first.interactions.single().rule, second.interactions.single().rule)
        assertTrue(first.hasMajorInteraction && second.hasMajorInteraction)
        assertTrue(InnNames.suggestFromName("ibuprofen unknown variant").isEmpty())
    }

    @Test fun cotrimoxazoleIncludesBothIngredientsWhenCheckingOlderRecords() {
        assertEquals(listOf("sulfamethoxazole", "trimethoprim"), InnNames.parseInput("Co‑trimoxazole"))
        val result = DrugSafetyChecker.check(med("a", "Cotrimoxazole", "co-trimoxazole"),
            listOf(med("b", "Methotrexate", "methotrexate")), rules)
        assertEquals(setOf("sulfamethoxazole", "trimethoprim"), result.interactions.map { it.newIngredient }.toSet())
        assertTrue(result.hasMajorInteraction)
    }

    @Test fun severeInteractionRequiresFullWaitEndOfWarningAndManualAcknowledgment() {
        val result = DrugSafetyChecker.check(med("a", "Aspirin", "aspirin"), listOf(med("b", "Warfarin", "warfarin")), rules)
        val acknowledgment = SafetyAcknowledgment(warningShownAtMillis = 300, viewedToEnd = true, checked = true)
        assertFalse(result.canSave(acknowledgment, 6_299))
        assertFalse(result.canSave(acknowledgment.copy(viewedToEnd = false), 6_300))
        assertFalse(result.canSave(acknowledgment.copy(checked = false), 6_300))
        assertFalse(result.canSave(acknowledgment.copy(warningShownAtMillis = null), 6_300))
        assertTrue(result.canSave(acknowledgment, 6_300))
    }
    @Test(expected = IllegalArgumentException::class) fun rejectsEmptyFormula() { InnNames.parseInput(" , ; ") }
    @Test fun normalizesPastedIngredientsWithStrengthsAndCombinations() {
        assertEquals(listOf("paracetamol"), InnNames.parseInput("paracetamol 500mg"))
        assertEquals(listOf("amoxicillin", "clavulanic acid"), InnNames.parseInput("amoxicillin 875mg + clavulanic acid 125mg"))
        assertEquals(listOf("paracetamol", "warfarin"), InnNames.parseInput("warfarin 2,5 mg, paracetamol"))
    }

    @Test(expected = IllegalArgumentException::class) fun rejectsPartialRecognitionOfCombination() {
        InnNames.parseInput("amoxicillin 500 mg + unrecognized product 125 mg")
    }
}
