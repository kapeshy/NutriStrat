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

    // Default initial scan: Ugali (Carbs) + Sukuma Wiki (Fiber & Vitamins)
    private val initialScannedFoods = listOf(
        FoodItem(
            id = 1001,
            name = "Ugali",
            category = "Kenyan Staple",
            isVeg = true,
            avgRating = 8.5,
            hasProtein = false,
            hasCarbs = true,
            hasFats = false,
            hasFiberVitamins = false
        ),
        FoodItem(
            id = 1002,
            name = "Sukuma Wiki",
            category = "Kenyan Staple",
            isVeg = true,
            avgRating = 8.0,
            hasProtein = false,
            hasCarbs = false,
            hasFats = false,
            hasFiberVitamins = true
        )
    )

    private val _uiState = MutableStateFlow(createInitialState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    private fun createInitialState(): DashboardUiState {
        val (summary, recommendation) = recommender.analyzeMeal(initialScannedFoods)
        return DashboardUiState(
            summary = summary,
            recommendation = recommendation,
            scannedFoods = initialScannedFoods
        )
    }

    /**
     * Loads enriched_food_data.csv from app/src/main/assets/ once when the screen opens.
     */
    fun loadCatalogFromAssets(context: Context) {
        if (_uiState.value.isCatalogLoaded) return
        try {
            context.assets.open("enriched_food_data.csv").use { stream ->
                val catalog = NutritionRecommender.loadCatalogFromCsv(stream)
                if (catalog.isNotEmpty()) {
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
            // Keeps fallback preview catalog if running in @Preview
        }
    }

    /**
     * Called when Member 2's camera scanner detects a new meal.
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
     * Demo helper: adds a complementary food (e.g. Beef or Avocado) to the current meal
     * so you can test the balance ring and AI recommendations updating live.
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
}