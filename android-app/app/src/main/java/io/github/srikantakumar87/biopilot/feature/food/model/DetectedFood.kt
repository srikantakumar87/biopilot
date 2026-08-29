package io.github.srikantakumar87.biopilot.feature.food.model

data class DetectedFood(

    val id: String,

    val name: String,

    /*
     * User-confirmed or estimated quantity.
     */
    val quantityGrams: Double,

    /*
     * AI detection confidence.
     *
     * Range:
     * 0.0 -> 1.0
     */
    val confidence: Double = 0.0
)