package io.github.srikantakumar87.biopilot.feature.food.data

data class FoodCandidateResponse(

    val food_name: String,

    val confidence: Double
)

data class FoodAnalysisResponse(

    val id: Int?,

    val device_id: String,

    val session_id: String,

    val created_at: String,

    val image_filename: String?,

    val estimated_weight_g: Double,

    val food_name: String,

    val calories: Double,

    val protein: Double,

    val carbohydrates: Double,

    val fat: Double,

    val fiber: Double,

    val confidence: Double,

    val candidates: List<FoodCandidateResponse>
)