package com.example.nutristrat.ui.dashboard

import android.content.Context
import androidx.lifecycle.ViewModel
import com.example.nutristrat.domain.CoachRecommendation
import com.example.nutristrat.domain.FoodItem
import com.example.nutristrat.domain.MealBalanceSummary
import com.example.nutristrat.domain.NutritionRecommender
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class DashboardUiState(
    val userName: String = "Alex",
    val summary: MealBalanceSummary,
    val recommendation: CoachRecommendation,
    val scannedFoods: List<FoodItem>,
    val isCatalogLoaded: Boolean = false
)

class DashboardViewModel(
    private var recommender: NutritionRecommender = NutritionRecommender()
) : ViewModel() {

    private var loadedCatalog: List<FoodItem> = NutritionRecommender.defaultPreviewCatalog()

    // Starts empty so real scans aren't confused with hardcoded placeholder meals
    private val _uiState = MutableStateFlow(createState(emptyList()))
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    private fun createState(foods: List<FoodItem>, catalogLoaded: Boolean = false): DashboardUiState {
        val (summary, recommendation) = recommender.analyzeMeal(foods)
        return DashboardUiState(
            summary = summary,
            recommendation = recommendation,
            scannedFoods = foods,
            isCatalogLoaded = catalogLoaded
        )
    }

    fun loadCatalogFromAssets(context: Context) {
        if (_uiState.value.isCatalogLoaded) return
        try {
            context.assets.open("enriched_food_data.csv").use { stream ->
                val catalog = NutritionRecommender.loadCatalogFromCsv(stream)
                if (catalog.isNotEmpty()) {
                    loadedCatalog = catalog
                    recommender = NutritionRecommender(catalog)
                    _uiState.update { current ->
                        val (summary, recommendation) = recommender.analyzeMeal(current.scannedFoods)
                        current.copy(
                            summary = summary,
                            recommendation = recommendation,
                            isCatalogLoaded = true
                        )
                    }
                }
            }
        } catch (_: Exception) {
            // Keeps fallback catalog in @Preview
        }
    }

    /**
     * Option 1: Call this if the Camera AI returns full FoodItem objects.
     */
    fun onFoodsScanned(detectedFoods: List<FoodItem>) {
        _uiState.update { current ->
            val (summary, recommendation) = recommender.analyzeMeal(detectedFoods)
            current.copy(
                summary = summary,
                recommendation = recommendation,
                scannedFoods = detectedFoods
            )
        }
    }

    /**
     * Option 2: Call this if the Camera AI only returns food names (e.g. ["Ugali", "Sukuma"]).
     * Matches each name against enriched_food_data.csv (plus common Kenyan staples).
     */
    fun onFoodNamesScanned(detectedNames: List<String>) {
        val matchedFoods = detectedNames.mapIndexed { index, rawName ->
            val query = rawName.trim().lowercase()
            loadedCatalog.firstOrNull { it.name.lowercase().contains(query) }
                ?: mapCommonLocalFood(index, rawName.trim())
        }
        onFoodsScanned(matchedFoods)
    }

    /**
     * Demo helper for testing live updates on the Dashboard.
     */
    fun addFoodToCurrentMeal(food: FoodItem) {
        _uiState.update { current ->
            val updatedFoods = current.scannedFoods + food
            val (summary, recommendation) = recommender.analyzeMeal(updatedFoods)
            current.copy(
                summary = summary,
                recommendation = recommendation,
                scannedFoods = updatedFoods
            )
        }
    }

    private fun mapCommonLocalFood(index: Int, name: String): FoodItem {
        val lower = name.lowercase()
        val hasProtein = listOf("beef", "chicken", "fish", "tilapia", "egg", "beans", "ndengu", "omena", "meat", "githeri", "milk", "yogurt").any { it in lower }
        val hasCarbs = listOf("ugali", "rice", "chapati", "bread", "mandazi", "potato", "pilau", "githeri", "matoke", "pasta", "nduma", "sweet potato").any { it in lower }
        val hasFats = listOf("avocado", "oil", "butter", "nut", "groundnut", "peanut", "beef", "egg", "mandazi", "chapati", "cheese").any { it in lower }
        val hasFiber = listOf("sukuma", "spinach", "cabbage", "salad", "kachumbari", "tomato", "managu", "terere", "vegetable", "fruit", "avocado", "mango", "banana").any { it in lower }

        return FoodItem(
            id = 9000 + index,
            name = name,
            category = "Scanned Food",
            isVeg = !listOf("beef", "chicken", "fish", "tilapia", "omena", "meat", "egg").any { it in lower },
            avgRating = 7.5,
            hasProtein = hasProtein,
            hasCarbs = hasCarbs,
            hasFats = hasFats,
            hasFiberVitamins = hasFiber
        )
    }
}