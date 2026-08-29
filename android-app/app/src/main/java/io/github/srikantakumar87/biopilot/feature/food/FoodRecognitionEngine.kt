package io.github.srikantakumar87.biopilot.feature.food

import android.graphics.Bitmap
import io.github.srikantakumar87.biopilot.feature.food.model.DetectedFood

interface FoodRecognitionEngine {

    suspend fun analyze(
        bitmap: Bitmap
    ): List<DetectedFood>
}