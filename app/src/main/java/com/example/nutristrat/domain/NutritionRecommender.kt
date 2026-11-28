package com.example.nutristrat.domain

import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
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
    fun toVector(): DoubleArray = doubleArrayOf(
        if (hasProtein) 1.0 else 0.0,
        if (hasCarbs) 1.0 else 0.0,
        if (hasFats) 1.0 else 0.0,
        if (hasFiberVitamins) 1.0 else 0.0
    )

    fun nutrientGroups(): List<NutrientGroup> = buildList {
        if (hasProtein) add(NutrientGroup.PROTEIN)
        if (hasCarbs) add(NutrientGroup.CARBS)
        if (hasFats) add(NutrientGroup.FATS)
        if (hasFiberVitamins) add(NutrientGroup.FIBER_VITAMINS)
    }
}

data class MealBalanceSummary(
    val scannedFoods: List<String>,
    val hasProtein: Boolean,
    val hasCarbs: Boolean,
    val hasFats: Boolean,
    val hasFiberVitamins: Boolean
) {
    val presentGroups: List<NutrientGroup>
        get() = buildList {
            if (hasProtein) add(NutrientGroup.PROTEIN)
            if (hasCarbs) add(NutrientGroup.CARBS)
            if (hasFats) add(NutrientGroup.FATS)
            if (hasFiberVitamins) add(NutrientGroup.FIBER_VITAMINS)
        }

    val missingGroups: List<NutrientGroup>
        get() = NutrientGroup.entries.filterNot { it in presentGroups }

    val balanceProgress: Float
        get() = presentGroups.size / 4f
}

data class RecommendedFood(
    val name: String,
    val suppliedGroups: List<NutrientGroup>,
    val matchPercent: Int,
    val rating: Double
)

data class CoachRecommendation(
    val title: String,
    val message: String,
    val isBalanced: Boolean,
    val recommendedFoods: List<RecommendedFood>
)

class NutritionRecommender(
    private val foodCatalog: List<FoodItem> = defaultPreviewCatalog()
) {

    /**
     * Takes the list of food names detected by the camera AI, determines which of the
     * 4 nutrient groups are present/missing, and recommends complementary foods.
     */
    fun analyzeMeal(detectedFoods: List<FoodItem>): Pair<MealBalanceSummary, CoachRecommendation> {
        val summary = MealBalanceSummary(
            scannedFoods = detectedFoods.map { it.name },
            hasProtein = detectedFoods.any { it.hasProtein },
            hasCarbs = detectedFoods.any { it.hasCarbs },
            hasFats = detectedFoods.any { it.hasFats },
            hasFiberVitamins = detectedFoods.any { it.hasFiberVitamins }
        )

        val recommendation = generateRecommendation(summary)
        return summary to recommendation
    }

    fun generateRecommendation(summary: MealBalanceSummary): CoachRecommendation {
        val missing = summary.missingGroups

        if (missing.isEmpty()) {
            return CoachRecommendation(
                title = "Balanced Meal!",
                message = "Great job! Your meal covers all 4 essential nutrient groups: Protein, Carbohydrates, Fats, and Fiber & Vitamins.",
                isBalanced = true,
                recommendedFoods = emptyList()
            )
        }

        // 4D target vector: 1.0 for each missing nutrient group, 0.0 for groups already present
        val missingVector = doubleArrayOf(
            if (!summary.hasProtein) 1.0 else 0.0,
            if (!summary.hasCarbs) 1.0 else 0.0,
            if (!summary.hasFats) 1.0 else 0.0,
            if (!summary.hasFiberVitamins) 1.0 else 0.0
        )

        val scannedNamesLower = summary.scannedFoods.map { it.lowercase() }.toSet()

        val recommendations = foodCatalog
            .filter { it.name.lowercase() !in scannedNamesLower }
            .filter { !it.category.equals("Dessert", ignoreCase = true) }
            .map { food ->
                val score = cosineSimilarity(missingVector, food.toVector())
                food to score
            }
            .filter { (_, score) -> score > 0.0 }
            .sortedWith(
                compareByDescending<Pair<FoodItem, Double>> { it.second }
                    .thenByDescending { it.first.avgRating }
            )
            .take(5)
            .map { (food, score) ->
                RecommendedFood(
                    name = food.name.replaceFirstChar { it.uppercase() },
                    suppliedGroups = food.nutrientGroups().filter { it in missing },
                    matchPercent = (score * 100).toInt(),
                    rating = food.avgRating
                )
            }

        val missingText = missing.joinToString(" & ") { it.label }

        return CoachRecommendation(
            title = "Missing $missingText",
            message = "Your scanned meal lacks $missingText. Add one of these complementary foods to make it a balanced diet:",
            isBalanced = false,
            recommendedFoods = recommendations
        )
    }

    internal fun cosineSimilarity(vecA: DoubleArray, vecB: DoubleArray): Double {
        var dot = 0.0
        var normA = 0.0
        var normB = 0.0
        for (i in vecA.indices) {
            dot += vecA[i] * vecB[i]
            normA += vecA[i] * vecA[i]
            normB += vecB[i] * vecB[i]
        }
        val denom = sqrt(normA) * sqrt(normB)
        return if (denom == 0.0) 0.0 else dot / denom
    }

    companion object {
        /**
         * Loads enriched_food_data.csv from app/src/main/assets/
         * Columns: Food_ID,Name,C_Type,Veg_Non,Describe,Avg_Rating,Rating_Count,Protein,Carbs,Fats,Fiber_Vitamins
         */
        fun loadCatalogFromCsv(inputStream: InputStream): List<FoodItem> {
            val items = mutableListOf<FoodItem>()
            BufferedReader(InputStreamReader(inputStream)).useLines { lines ->
                lines.drop(1).forEach { line ->
                    if (line.isBlank()) return@forEach
                    val cols = parseCsvLine(line)
                    if (cols.size >= 11) {
                        items.add(
                            FoodItem(
                                id = cols[0].toIntOrNull() ?: 0,
                                name = cols[1].trim(),
                                category = cols[2].trim(),
                                isVeg = cols[3].trim().equals("veg", ignoreCase = true),
                                avgRating = cols[5].toDoubleOrNull() ?: 0.0,
                                hasProtein = cols[7].trim() == "1",
                                hasCarbs = cols[8].trim() == "1",
                                hasFats = cols[9].trim() == "1",
                                hasFiberVitamins = cols[10].trim() == "1"
                            )
                        )
                    }
                }
            }
            return items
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

        // Small fallback used only in Android Studio @Preview when assets aren't loaded
        fun defaultPreviewCatalog(): List<FoodItem> = listOf(
            FoodItem(1, "Avocado Slices", "Healthy Food", true, 8.5, hasProtein = false, hasCarbs = false, hasFats = true, hasFiberVitamins = true),
            FoodItem(2, "Grilled Beef", "Healthy Food", false, 8.2, hasProtein = true, hasCarbs = false, hasFats = true, hasFiberVitamins = false),
            FoodItem(3, "Boiled Eggs", "Healthy Food", false, 7.9, hasProtein = true, hasCarbs = false, hasFats = true, hasFiberVitamins = false),
            FoodItem(4, "Grilled Tilapia", "Healthy Food", false, 8.4, hasProtein = true, hasCarbs = false, hasFats = false, hasFiberVitamins = false),
            FoodItem(5, "Roasted Groundnuts", "Snack", true, 7.5, hasProtein = true, hasCarbs = false, hasFats = true, hasFiberVitamins = false)
        )
    }
}