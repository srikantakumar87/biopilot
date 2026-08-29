package io.github.srikantakumar87.biopilot.feature.food

import android.graphics.Bitmap
import io.github.srikantakumar87.biopilot.feature.food.model.DetectedFood
import kotlinx.coroutines.delay

class MockFoodRecognitionEngine :
    FoodRecognitionEngine {

    override suspend fun analyze(
        bitmap: Bitmap
    ): List<DetectedFood> {

        /*
         * Simulate AI processing.
         */
        delay(
            1500
        )

        return listOf(

            DetectedFood(

                id =
                    "rice",

                name =
                    "Rice",

                quantityGrams =
                    150.0,

                confidence =
                    0.92
            ),

            DetectedFood(

                id =
                    "dal",

                name =
                    "Dal",

                quantityGrams =
                    200.0,

                confidence =
                    0.88
            )
        )
    }
}