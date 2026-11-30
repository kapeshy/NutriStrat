package com.example.nutristrat.ui.dashboard

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.nutristrat.domain.FoodItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NutritionSummaryScreen(
    viewModel: DashboardViewModel = remember { DashboardViewModel() },
    onNavigateToScanner: () -> Unit = {},
    onNavigateToRecommendations: () -> Unit = {}
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        viewModel.loadCatalogFromAssets(context)
    }

    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Hello, ${uiState.userName}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Meal Balance Overview",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.End
            ) {
                SmallFloatingActionButton(
                    onClick = {
                        viewModel.addSampleMeal(
                            DashboardMealItem(
                                name = "Grilled Tilapia & Ugali",
                                time = "07:30 PM",
                                calories = 580,
                                protein = 42,
                                carbs = 65,
                                fat = 14
                            )
                        )
                    },
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Test Log")
                        Spacer(Modifier.width(4.dp))
                        Text("Test Log", style = MaterialTheme.typography.labelLarge)
                    }
                }

                ExtendedFloatingActionButton(
                    onClick = onNavigateToScanner,
                    icon = { Icon(Icons.Default.Add, contentDescription = "Scan Meal") },
                    text = { Text("Scan Meal") }
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    MealBalanceRing(summary = uiState.summary)
                }
            }

            item {
                NutrientGroupsSection(summary = uiState.summary)
            }

            item {
                NutritionCoachCard(recommendation = uiState.recommendation)
            }

            if (!uiState.recommendation.isBalanced && uiState.scannedFoods.isNotEmpty()) {
                item {
                    Button(
                        onClick = onNavigateToRecommendations,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("View Complementary Food Suggestions")
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Scanned Meal Items",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(
                        onClick = {
                            viewModel.addFoodToCurrentMeal(
                                FoodItem(
                                    id = 1003,
                                    name = "Grilled Beef & Avocado",
                                    category = "Kenyan Staple",
                                    isVeg = false,
                                    avgRating = 9.0,
                                    hasProtein = true,
                                    hasCarbs = false,
                                    hasFats = true,
                                    hasFiberVitamins = false
                                )
                            )
                        }
                    ) {
                        Text("+ Test Add Beef")
                    }
                }
            }

            if (uiState.scannedFoods.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        )
                    ) {
                        Text(
                            text = "No meal scanned yet. Tap 'Scan Meal' to analyze your plate.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(uiState.scannedFoods) { food ->
                    ScannedFoodRow(food = food)
                }
            }

            item {
                Spacer(modifier = Modifier.height(72.dp))
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun NutritionSummaryScreenPreview() {
    val previewViewModel = remember {
        DashboardViewModel().apply {
            onFoodNamesScanned(listOf("Ugali", "Sukuma Wiki"))
        }
    }
    MaterialTheme {
        NutritionSummaryScreen(viewModel = previewViewModel)
    }
}