package io.github.srikantakumar87.biopilot.feature.food.data

import okhttp3.MultipartBody
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Query

interface FoodApiService {

    @Multipart
    @POST(
        "api/food/analyze"
    )
    suspend fun analyzeFood(

        @Query(
            "device_id"
        )
        deviceId: String,

        @Part
        file: MultipartBody.Part

    ): FoodAnalysisResponse
}