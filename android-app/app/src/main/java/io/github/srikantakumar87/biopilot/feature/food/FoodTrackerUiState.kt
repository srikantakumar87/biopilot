package io.github.srikantakumar87.biopilot.feature.food

import android.graphics.Bitmap
import io.github.srikantakumar87.biopilot.feature.food.data.FoodCandidateResponse
import io.github.srikantakumar87.biopilot.feature.food.model.FoodItem

data class FoodTrackerUiState(

    /*
     * Camera state.
     */
    val cameraRunning: Boolean = false,

    /*
     * Food analysis state.
     */
    val isAnalyzing: Boolean = false,

    val capturedBitmap: Bitmap? = null,

    /*
     * Whether analysis has completed.
     */
    val isComplete: Boolean = false,

    /*
     * Detected food items.
     */
    val foodItems: List<FoodItem> =
        emptyList(),

    /*
     * Estimated food portion.
     */
    val estimatedWeightG: Double? =
        null,

    /*
     * Top AI predictions returned
     * from the backend.
     */
    val candidates: List<FoodCandidateResponse> =
        emptyList(),

    /*
     * Combined nutrition for the meal.
     */
    val totalCalories: Double = 0.0,

    val totalProtein: Double = 0.0,

    val totalCarbohydrates: Double = 0.0,

    val totalFat: Double = 0.0,

    val totalFiber: Double = 0.0,

    /*
     * Current UI status.
     */
    val status: String = "READY",


)