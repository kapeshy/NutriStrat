package com.example.nutristrat.domain

import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class NutrientGroup(val label: String) {
    PROTEIN("Protein"),
    CARBS("Carbohydrates"),
    FATS("Fats"),
    FIBER_VITAMINS("Fiber & Vitamins")
}

data class FoodItem(
    val id: Int,
    val name: String,
    val category: String,
    val isVeg: Boolean,
    val avgRating: Double,
    val hasProtein: Boolean,
    val hasCarbs: Boolean,
    val hasFats: Boolean,
    val hasFiberVitamins: Boolean
) {
    fun nutrientGroups(): List<NutrientGroup> = buildList {
        if (hasProtein) add(NutrientGroup.PROTEIN)
        if (hasCarbs) add(NutrientGroup.CARBS)
        if (hasFats) add(NutrientGroup.FATS)
        if (hasFiberVitamins) add(NutrientGroup.FIBER_VITAMINS)
    }

    fun toVector(): DoubleArray = doubleArrayOf(
        if (hasProtein) 1.0 else 0.0,
        if (hasCarbs) 1.0 else 0.0,
        if (hasFats) 1.0 else 0.0,
        if (hasFiberVitamins) 1.0 else 0.0
    )
}

data class MealBalanceSummary(
    val hasProtein: Boolean,
    val hasCarbs: Boolean,
    val hasFats: Boolean,
    val hasFiberVitamins: Boolean,
    val presentGroups: List<NutrientGroup>,
    val missingGroups: List<NutrientGroup>
) {
    val balanceProgress: Float
        get() = presentGroups.size / 4f
}

data class RecommendedFood(
    val name: String,
    val category: String,
    val matchPercent: Int,
    val suppliedGroups: List<NutrientGroup>
)

data class CoachRecommendation(
    val title: String,
    val message: String,
    val isBalanced: Boolean,
    val recommendedFoods: List<RecommendedFood>
)

class NutritionRecommender(
    private val catalog: List<FoodItem> = defaultPreviewCatalog()
) {

    fun analyzeMeal(scannedFoods: List<FoodItem>): Pair<MealBalanceSummary, CoachRecommendation> {
        val hasProtein = scannedFoods.any { it.hasProtein }
        val hasCarbs = scannedFoods.any { it.hasCarbs }
        val hasFats = scannedFoods.any { it.hasFats }
        val hasFiberVitamins = scannedFoods.any { it.hasFiberVitamins }

        val present = buildList {
            if (hasProtein) add(NutrientGroup.PROTEIN)
            if (hasCarbs) add(NutrientGroup.CARBS)
            if (hasFats) add(NutrientGroup.FATS)
            if (hasFiberVitamins) add(NutrientGroup.FIBER_VITAMINS)
        }
        val missing = NutrientGroup.entries.filterNot { it in present }

        val summary = MealBalanceSummary(
            hasProtein = hasProtein,
            hasCarbs = hasCarbs,
            hasFats = hasFats,
            hasFiberVitamins = hasFiberVitamins,
            presentGroups = present,
            missingGroups = missing
        )

        if (scannedFoods.isEmpty()) {
            return summary to CoachRecommendation(
                title = "Ready to Scan",
                message = "Scan a meal to analyze its 4 core nutrient groups and get tailored food suggestions.",
                isBalanced = false,
                recommendedFoods = emptyList()
            )
        }

        if (missing.isEmpty()) {
            return summary to CoachRecommendation(
                title = "Balanced Meal!",
                message = "Great job! Your plate covers Protein, Carbohydrates, Fats, and Fiber & Vitamins.",
                isBalanced = true,
                recommendedFoods = emptyList()
            )
        }

        val missingVector = doubleArrayOf(
            if (!hasProtein) 1.0 else 0.0,
            if (!hasCarbs) 1.0 else 0.0,
            if (!hasFats) 1.0 else 0.0,
            if (!hasFiberVitamins) 1.0 else 0.0
        )

        val scannedNames = scannedFoods.map { it.name.lowercase() }.toSet()

        val topMatches = catalog
            .filter { item ->
                item.name.lowercase() !in scannedNames &&
                        !item.category.equals("Dessert", ignoreCase = true)
            }
            .mapNotNull { item ->
                val similarity = cosineSimilarity(missingVector, item.toVector())
                if (similarity <= 0.0) return@mapNotNull null

                val supplied = item.nutrientGroups().filter { it in missing }
                if (supplied.isEmpty()) return@mapNotNull null

                Pair(
                    similarity * 0.85 + (item.avgRating / 10.0) * 0.15,
                    RecommendedFood(
                        name = item.name,
                        category = item.category,
                        matchPercent = (similarity * 100).roundToInt().coerceIn(1, 100),
                        suppliedGroups = supplied
                    )
                )
            }
            .sortedByDescending { it.first }
            .take(5)
            .map { it.second }

        val missingText = missing.joinToString(" & ") { it.label }
        val recommendation = CoachRecommendation(
            title = "Missing $missingText",
            message = "Your meal is missing $missingText. Add one of the complementary foods below to balance your plate.",
            isBalanced = false,
            recommendedFoods = topMatches
        )

        return summary to recommendation
    }

    private fun cosineSimilarity(a: DoubleArray, b: DoubleArray): Double {
        var dot = 0.0
        var magA = 0.0
        var magB = 0.0
        for (i in a.indices) {
            dot += a[i] * b[i]
            magA += a[i] * a[i]
            magB += b[i] * b[i]
        }
        val denom = sqrt(magA) * sqrt(magB)
        return if (denom == 0.0) 0.0 else dot / denom
    }

    companion object {
        fun loadCatalogFromCsv(inputStream: InputStream): List<FoodItem> {
            val items = mutableListOf<FoodItem>()
            BufferedReader(InputStreamReader(inputStream)).use { reader ->
                val headerLine = reader.readLine() ?: return emptyList()
                val headers = parseCsvLine(headerLine).map { it.trim().lowercase() }

                val idIdx = headers.indexOfFirst { it == "food_id" || it == "id" }.takeIf { it >= 0 } ?: 0
                val nameIdx = headers.indexOfFirst { it == "name" || it == "food_name" }.takeIf { it >= 0 } ?: 1
                val catIdx = headers.indexOfFirst { it == "c_type" || it == "category" }.takeIf { it >= 0 } ?: 2
                val vegIdx = headers.indexOfFirst { it == "veg_non" || it == "is_veg" }.takeIf { it >= 0 } ?: 3
                val ratingIdx = headers.indexOfFirst { it == "avg_rating" || it == "rating" }
                val proteinIdx = headers.indexOfFirst { it == "protein" || it == "has_protein" }
                val carbsIdx = headers.indexOfFirst { it == "carbs" || it == "carbohydrates" }
                val fatsIdx = headers.indexOfFirst { it == "fats" || it == "fat" }
                val fiberIdx = headers.indexOfFirst { it.contains("fiber") || it.contains("vitamin") }

                var lineIndex = 1
                reader.forEachLine { line ->
                    if (line.isBlank()) return@forEachLine
                    val cols = parseCsvLine(line)
                    if (cols.size <= maxOf(nameIdx, catIdx)) return@forEachLine

                    val id = cols.getOrNull(idIdx)?.trim()?.toIntOrNull() ?: lineIndex
                    val name = cols.getOrNull(nameIdx)?.trim().orEmpty()
                    if (name.isEmpty()) return@forEachLine

                    val category = cols.getOrNull(catIdx)?.trim().orEmpty()
                    val vegRaw = cols.getOrNull(vegIdx)?.trim()?.lowercase().orEmpty()
                    val isVeg = vegRaw == "veg" || vegRaw == "true" || vegRaw == "1"
                    val avgRating = cols.getOrNull(ratingIdx)?.trim()?.toDoubleOrNull() ?: 7.0

                    val hasProtein = parseFlag(cols.getOrNull(proteinIdx))
                    val hasCarbs = parseFlag(cols.getOrNull(carbsIdx))
                    val hasFats = parseFlag(cols.getOrNull(fatsIdx))
                    val hasFiberVitamins = parseFlag(cols.getOrNull(fiberIdx))

                    items.add(
                        FoodItem(
                            id = id,
                            name = name,
                            category = category,
                            isVeg = isVeg,
                            avgRating = avgRating,
                            hasProtein = hasProtein,
                            hasCarbs = hasCarbs,
                            hasFats = hasFats,
                            hasFiberVitamins = hasFiberVitamins
                        )
                    )
                    lineIndex++
                }
            }
            return items
        }

        private fun parseFlag(raw: String?): Boolean {
            val cleaned = raw?.trim()?.lowercase() ?: return false
            return cleaned == "1" || cleaned == "1.0" || cleaned == "true" || cleaned == "yes"
        }

        private fun parseCsvLine(line: String): List<String> {
            val result = mutableListOf<String>()
            val current = StringBuilder()
            var inQuotes = false
            for (ch in line) {
                when {
                    ch == '"' -> inQuotes = !inQuotes
                    ch == ',' && !inQuotes -> {
                        result.add(current.toString())
                        current.clear()
                    }
                    else -> current.append(ch)
                }
            }
            result.add(current.toString())
            return result
        }

        fun defaultPreviewCatalog(): List<FoodItem> = listOf(
            FoodItem(1, "Grilled Beef & Avocado", "Main", false, 9.0, true, false, true, false),
            FoodItem(2, "Fried Tilapia", "Main", false, 8.8, true, false, true, false),
            FoodItem(3, "Boiled Eggs & Nuts", "Snack", false, 8.5, true, false, true, false),
            FoodItem(4, "Stewed Beans (Maharagwe)", "Main", true, 8.2, true, true, false, true),
            FoodItem(5, "Avocado Kachumbari", "Salad", true, 8.6, false, false, true, true)
        )
    }
}