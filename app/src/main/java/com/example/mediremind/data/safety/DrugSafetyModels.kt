package com.example.mediremind.data.safety

import java.text.Normalizer
import java.util.Locale

enum class InteractionSeverity(val label: String, val rank: Int) {
    MAJOR("Nguy hiểm — tránh tự dùng chung", 3),
    MODERATE("Cần thận trọng", 2),
    MINOR("Nhẹ", 1)
}

/** Use exact names for ingredient aliases and label-based suggestions. */
object InnNames {
    private const val GINKGO_LEAF_EXTRACT = "ginkgo biloba leaf extract"
    private val aliases = mapOf(
        "acetaminophen" to "paracetamol", "aspirin" to "acetylsalicylic acid",
        "acetylsalicylate" to "acetylsalicylic acid", "clavulanate" to "clavulanic acid",
        "potassium clavulanate" to "clavulanic acid", "amoxycillin" to "amoxicillin",
        "levothyroxine sodium" to "levothyroxine", "warfarin sodium" to "warfarin",
        "metformin hydrochloride" to "metformin", "tramadol hydrochloride" to "tramadol",
        "sertraline hydrochloride" to "sertraline", "amlodipine besilate" to "amlodipine",
        "amlodipine besylate" to "amlodipine", "clopidogrel bisulfate" to "clopidogrel",
        "clopidogrel hydrogen sulfate" to "clopidogrel", "l-thyroxine" to "levothyroxine",
        "clopidogrel hydrogen sulphate" to "clopidogrel", "clopidogrel bisulphate" to "clopidogrel",
        "acid acetylsalicylic" to "acetylsalicylic acid", "axit acetylsalicylic" to "acetylsalicylic acid",
        "diclofenac sodium" to "diclofenac", "diclofenac potassium" to "diclofenac",
        "naproxen sodium" to "naproxen", "amoxicillin trihydrate" to "amoxicillin",
        "amiodarone hydrochloride" to "amiodarone", "sildenafil citrate" to "sildenafil",
        "glyceryl trinitrate" to "nitroglycerin", "phenytoin sodium" to "phenytoin",
        "omeprazole magnesium" to "omeprazole", "esomeprazole magnesium" to "esomeprazole",
        "esomeprazole magnesium trihydrate" to "esomeprazole", "esomeprazole sodium" to "esomeprazole",
        "sulfamethoxazol" to "sulfamethoxazole", "metronidazol" to "metronidazole",
        "rifampicin" to "rifampin", "lithium carbonate" to "lithium", "lithium citrate" to "lithium",
        "enoxaparin sodium" to "enoxaparin", "miconazole nitrate" to "miconazole",
        "betahistin" to "betahistine", "betahistin dihydroclorid" to "betahistine",
        "betahistine dihydrochloride" to "betahistine", "selegiline hydrochloride" to "selegiline",
        "cao khô lá bạch quả đã chuẩn hóa" to GINKGO_LEAF_EXTRACT,
        "cao khô lá bạch quả đã chuẩn hoá" to GINKGO_LEAF_EXTRACT,
        "cao kho la bach qua da chuan hoa" to GINKGO_LEAF_EXTRACT,
        "cao khô lá ginkgo biloba" to GINKGO_LEAF_EXTRACT,
        "ginkgo biloba leaf dry extract" to GINKGO_LEAF_EXTRACT,
        "ginkgonis extractum siccum raffinatum et quantificatum" to GINKGO_LEAF_EXTRACT
    )
    private val cotrimoxazoleNames = setOf("co-trimoxazole", "cotrimoxazole", "co trimoxazole")
    private val cotrimoxazole = listOf("sulfamethoxazole", "trimethoprim")
    private val productIngredients = mapOf(
        // Label suggestions are reviewed with the package before every check.
        "panadol extra" to listOf("paracetamol", "caffeine"),
        "panadol extra with optizorb" to listOf("paracetamol", "caffeine"),
        "augmentin" to listOf("amoxicillin", "clavulanic acid"),
        "bactrim" to cotrimoxazole,
        "bactrim ds" to cotrimoxazole,
        "coumadin" to listOf("warfarin"),
        "eliquis" to listOf("apixaban"),
        "xarelto" to listOf("rivaroxaban"),
        "plavix" to listOf("clopidogrel"),
        "zocor" to listOf("simvastatin"),
        "viagra" to listOf("sildenafil"),
        "betaserc" to listOf("betahistine"),
        // Drug Administration of Vietnam, Decision 805/QD-QLD, Appendix II.
        "bilomag" to listOf(GINKGO_LEAF_EXTRACT)
    )
    private val knownIngredients by lazy {
        DrugInteractionSeed.rules().flatMap { listOf(it.ingredientA, it.ingredientB) }.toSet() +
            productIngredients.values.flatten() + aliases.values
    }
    private const val STRENGTH_AMOUNT = "\\d+(?:[.,]\\d+)?"
    private const val STRENGTH_UNIT = "(?:mg|mcg|μg|g|%)"
    private val strengthSuffix = Regex("(?:[\\s-]+|(?<=\\p{L}))$STRENGTH_AMOUNT\\s*$STRENGTH_UNIT$")
    private val pairedStrengthSuffix = Regex("\\s+$STRENGTH_AMOUNT\\s*(?:$STRENGTH_UNIT)?\\s*/\\s*$STRENGTH_AMOUNT\\s*$STRENGTH_UNIT$")
    private val panadolTabletName = Regex("panadol[\\s-]*500\\s*mg")
    private val nameWithAlternateLabel = Regex("([^()]+)\\(([^()]+)\\)")
    private val dashVariants = Regex("[‐‑–]")
    private val whitespace = Regex("\\s+")
    private val ingredientName = Regex("[a-z][a-z -]*[a-z]")
    private val ingredientSeparator = Regex("[;\\n]|(?<!\\d),|,(?!\\d)")

    fun canonical(value: String): String {
        val clean = Normalizer.normalize(value, Normalizer.Form.NFKC)
            .lowercase(Locale.ROOT).trim().replace(dashVariants, "-").replace(whitespace, " ")
        return aliases[clean] ?: clean
    }

    fun list(values: List<String>): List<String> = values.map(::canonical).filter(String::isNotBlank)
        .flatMap { if (it in cotrimoxazoleNames) cotrimoxazole else listOf(it) }.distinct().sorted()

    fun suggestFromName(name: String): List<String> {
        val normalizedName = canonical(name)
        nameWithAlternateLabel.matchEntire(normalizedName)?.let { match ->
            val (mainLabel, alternateLabel) = match.destructured
            val ingredients = suggestFromLabel(mainLabel.trim())
            return ingredients.takeIf { it == suggestFromLabel(alternateLabel.trim()) }.orEmpty()
        }
        return suggestFromLabel(normalizedName)
    }

    private fun suggestFromLabel(normalizedName: String): List<String> {
        if (panadolTabletName.matches(normalizedName)) return listOf("paracetamol")
        productIngredients[normalizedName.replace(pairedStrengthSuffix, "")]?.let { return list(it) }
        val names = normalizedName.split('+', '/').map { canonical(it.trim().replace(strengthSuffix, "")) }
        val ingredients = names.flatMap { part ->
            productIngredients[part] ?: when (part) {
                in cotrimoxazoleNames -> cotrimoxazole
                in knownIngredients -> listOf(part)
                else -> return emptyList()
            }
        }
        return list(ingredients).takeIf { it.size <= 20 }.orEmpty()
    }

    fun isValid(value: String): Boolean = value.length in 2..80 && value.matches(ingredientName)
    fun parseInput(value: String): List<String> {
        val values = value.split(ingredientSeparator).map(String::trim).filter(String::isNotBlank)
        require(values.isNotEmpty() && values.size <= 20) { "Nhập đầy đủ tên hoạt chất, cách nhau bằng dấu phẩy." }
        val normalized = list(values.flatMap { input ->
            val name = canonical(input)
            if (isValid(name) && name !in productIngredients && name != "panadol") listOf(name) else {
                val recognized = suggestFromName(input)
                require(recognized.isNotEmpty()) { "Chưa nhận diện được hoạt chất trong “$input”. Nhập tên hoạt chất trên bao bì." }
                recognized
            }
        })
        require(normalized.size <= 20) { "Có thể đối chiếu tối đa 20 hoạt chất cho mỗi thuốc." }
        return normalized
    }
}

data class SafetyMedicine(val id: String, val name: String, val ingredients: List<String>)
data class InteractionFinding(
    val medicineId: String, val medicineName: String, val newIngredient: String,
    val existingIngredient: String, val rule: DrugInteractionEntity
)
data class DuplicateFinding(val medicineId: String, val medicineName: String, val ingredients: List<String>)
data class SafetyReport(
    val interactions: List<InteractionFinding>,
    val duplicates: List<DuplicateFinding>,
    val uncheckedMedicines: List<String>,
    val uncoveredIngredients: List<String>,
    val datasetVersion: String
) {
    val hasMajorInteraction get() = interactions.any { it.rule.severity == InteractionSeverity.MAJOR.name }
    val hasHighRisk get() = duplicates.isNotEmpty() || hasMajorInteraction
    val requiresReview get() = interactions.isNotEmpty() || duplicates.isNotEmpty() ||
        uncheckedMedicines.isNotEmpty() || uncoveredIngredients.isNotEmpty()

    fun canSave(acknowledgment: SafetyAcknowledgment, nowMillis: Long): Boolean = when {
        hasMajorInteraction -> acknowledgment.checked && acknowledgment.viewedToEnd &&
            acknowledgment.remainingMillis(nowMillis) == 0L
        duplicates.isNotEmpty() -> acknowledgment.checked
        else -> true
    }
}

data class SafetyAcknowledgment(
    val warningShownAtMillis: Long? = null,
    val viewedToEnd: Boolean = false,
    val checked: Boolean = false
) {
    fun remainingMillis(nowMillis: Long): Long = warningShownAtMillis?.let { shownAt ->
        (WAIT_MILLIS - (nowMillis - shownAt).coerceAtLeast(0)).coerceAtLeast(0)
    } ?: WAIT_MILLIS

    companion object {
        const val WAIT_MILLIS = 6_000L
    }
}

/** No rule found means no match in this finite dataset, never a clinical all-clear. */
object DrugSafetyChecker {
    fun check(candidate: SafetyMedicine, cabinet: List<SafetyMedicine>, rules: List<DrugInteractionEntity>): SafetyReport {
        val newIngredients = InnNames.list(candidate.ingredients).toSet()
        val findings = mutableListOf<InteractionFinding>()
        val duplicates = mutableListOf<DuplicateFinding>()
        val existing = cabinet.filterNot { it.id == candidate.id }
        if (existing.isEmpty() && newIngredients.size == 1) {
            val ingredient = newIngredients.single()
            val covered = rules.any { it.ingredientA == ingredient || it.ingredientB == ingredient }
            return SafetyReport(emptyList(), emptyList(), emptyList(),
                if (covered) emptyList() else listOf(ingredient), DrugInteractionSeed.VERSION)
        }
        val rulesByPair = rules.associateBy { ingredientPair(it.ingredientA, it.ingredientB) }
        existing.forEach { medicine ->
            val ingredients = InnNames.list(medicine.ingredients).toSet()
            val shared = newIngredients.intersect(ingredients)
            if (shared.isNotEmpty()) duplicates += DuplicateFinding(medicine.id, medicine.name, shared.sorted())
            for (first in newIngredients) {
                for (second in ingredients) {
                    val rule = rulesByPair[ingredientPair(first, second)] ?: continue
                    findings += InteractionFinding(medicine.id, medicine.name, first, second, rule)
                }
            }
        }
        // Also check the ingredients inside the new fixed-dose combination itself.
        rules.filter { it.ingredientA in newIngredients && it.ingredientB in newIngredients }.forEach {
            findings += InteractionFinding(candidate.id, candidate.name, it.ingredientA, it.ingredientB, it)
        }
        val covered = rules.flatMap { listOf(it.ingredientA, it.ingredientB) }.toSet()
        return SafetyReport(
            findings.distinctBy { "${it.medicineId}:${it.rule.ingredientA}:${it.rule.ingredientB}" }
                .sortedByDescending { InteractionSeverity.valueOf(it.rule.severity).rank },
            duplicates, existing.filter { it.ingredients.isEmpty() }.map { it.name },
            (newIngredients + existing.flatMap { InnNames.list(it.ingredients) }).filterNot { it in covered }.sorted(),
            DrugInteractionSeed.VERSION
        )
    }

    private fun ingredientPair(first: String, second: String): Pair<String, String> =
        if (first <= second) first to second else second to first
}
