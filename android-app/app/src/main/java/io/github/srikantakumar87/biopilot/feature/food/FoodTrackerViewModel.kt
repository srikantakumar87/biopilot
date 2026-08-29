package io.github.srikantakumar87.biopilot.feature.food

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.srikantakumar87.biopilot.feature.food.data.FoodCandidateResponse
import io.github.srikantakumar87.biopilot.feature.food.data.FoodRepository
import io.github.srikantakumar87.biopilot.feature.food.model.DetectedFood
import io.github.srikantakumar87.biopilot.feature.food.model.FoodItem
import io.github.srikantakumar87.biopilot.feature.food.model.FoodNutrition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class FoodTrackerViewModel :
    ViewModel() {

    private val repository =
        FoodRepository()

    private val _uiState =
        MutableStateFlow(
            FoodTrackerUiState()
        )

    val uiState:
            StateFlow<FoodTrackerUiState> =
        _uiState.asStateFlow()

    fun startCamera() {

        _uiState.value =
            _uiState.value.copy(

                cameraRunning =
                    true,

                isAnalyzing =
                    false,

                isComplete =
                    false,

                status =
                    "LOOK_AT_FOOD"
            )
    }

    /*
     * --------------------------------
     * Start analysis
     * --------------------------------
     */

    fun startAnalysis() {

        val bitmap =
            _uiState.value.capturedBitmap

        if (bitmap == null) {

            _uiState.value =
                _uiState.value.copy(
                    status = "NO_PHOTO_CAPTURED"
                )

            return
        }

        if (
            _uiState.value.isAnalyzing
        ) {
            return
        }

        _uiState.value =
            _uiState.value.copy(

                isAnalyzing =
                    true,

                isComplete =
                    false,

                status =
                    "ANALYZING_FOOD"
            )

        viewModelScope.launch {

            var imageFile: File? = null

            try {

                imageFile =
                    withContext(
                        Dispatchers.IO
                    ) {
                        bitmapToFile(
                            bitmap
                        )
                    }

                val analysis =
                    repository.analyzeFood(
                        imageFile = imageFile,
                        deviceId = "biopilot-android"
                    )

                val detectedFood =
                    DetectedFood(

                        id =
                            analysis.food_name
                                .lowercase()
                                .replace(
                                    " ",
                                    "_"
                                ),

                        name =
                            analysis.food_name,

                        confidence =
                            analysis.confidence,

                        quantityGrams =
                            analysis.estimated_weight_g
                    )

                val nutrition =
                    FoodNutrition(

                        calories =
                            analysis.calories,

                        protein =
                            analysis.protein,

                        carbohydrates =
                            analysis.carbohydrates,

                        fat =
                            analysis.fat,

                        fiber =
                            analysis.fiber
                    )

                val foodItem =
                    FoodItem(
                        detectedFood = detectedFood,
                        nutrition = nutrition
                    )

                onFoodDetected(

                    foodItems =
                        listOf(foodItem),

                    estimatedWeightG =
                        analysis.estimated_weight_g,

                    candidates =
                        analysis.candidates
                )

            } catch (
                exception: Exception
            ) {

                exception.printStackTrace()

                _uiState.value =
                    _uiState.value.copy(

                        isAnalyzing =
                            false,

                        isComplete =
                            false,

                        status =
                            "ANALYSIS_FAILED"
                    )

            } finally {

                withContext(
                    Dispatchers.IO
                ) {

                    imageFile?.delete()
                }
            }
        }
    }

    /*
     * --------------------------------
     * Image captured from camera
     * --------------------------------
     */


    fun retakePhoto() {

        _uiState.value =
            _uiState.value.copy(

                capturedBitmap = null,

                isAnalyzing = false,

                isComplete = false,

                foodItems = emptyList(),

                estimatedWeightG = null,

                candidates = emptyList(),

                totalCalories = 0.0,

                totalProtein = 0.0,

                totalCarbohydrates = 0.0,

                totalFat = 0.0,

                totalFiber = 0.0,

                status = "LOOK_AT_FOOD"
            )
    }

    fun onFoodImageCaptured(
        bitmap: Bitmap
    ) {

        if (
            _uiState.value.isAnalyzing
        ) {
            return
        }

        /*
         * Only store the captured photo.
         *
         * Do NOT send it to the backend yet.
         */
        _uiState.value =
            _uiState.value.copy(

                capturedBitmap =
                    bitmap,

                isAnalyzing =
                    false,

                isComplete =
                    false,

                status =
                    "PHOTO_CAPTURED"
            )
    }

    /*
     * --------------------------------
     * Convert bitmap to JPEG file
     * --------------------------------
     */

    private fun bitmapToFile(
        bitmap: Bitmap
    ): File {

        val file =
            File.createTempFile(

                "food_",

                ".jpg"
            )

        FileOutputStream(
            file
        ).use { outputStream ->

            bitmap.compress(

                Bitmap.CompressFormat.JPEG,

                90,

                outputStream
            )
        }

        return file
    }

    /*
     * --------------------------------
     * Food detected
     * --------------------------------
     */

    fun onFoodDetected(

        foodItems: List<FoodItem>,

        estimatedWeightG: Double? =
            null,

        candidates: List<FoodCandidateResponse> =
            emptyList()

    ) {

        _uiState.value =
            _uiState.value.copy(

                isAnalyzing =
                    false,

                isComplete =
                    true,

                foodItems =
                    foodItems,

                estimatedWeightG =
                    estimatedWeightG,

                candidates =
                    candidates,

                totalCalories =
                    foodItems.sumOf {
                        it.nutrition.calories
                    },

                totalProtein =
                    foodItems.sumOf {
                        it.nutrition.protein
                    },

                totalCarbohydrates =
                    foodItems.sumOf {
                        it.nutrition.carbohydrates
                    },

                totalFat =
                    foodItems.sumOf {
                        it.nutrition.fat
                    },

                totalFiber =
                    foodItems.sumOf {
                        it.nutrition.fiber
                    },

                status =
                    "ANALYSIS_COMPLETE"
            )
    }

    fun reset() {

        _uiState.value =
            FoodTrackerUiState(

                status =
                    "READY"
            )
    }
}