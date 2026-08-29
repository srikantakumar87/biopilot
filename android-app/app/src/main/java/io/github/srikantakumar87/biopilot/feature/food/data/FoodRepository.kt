package io.github.srikantakumar87.biopilot.feature.food.data

import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File

class FoodRepository {

    private val api =
        FoodApiClient.api

    suspend fun analyzeFood(
        imageFile: File,
        deviceId: String
    ): FoodAnalysisResponse {

        val requestBody =
            imageFile.asRequestBody(
                "image/jpeg"
                    .toMediaTypeOrNull()
            )

        val multipartFile =
            MultipartBody.Part.createFormData(

                "file",

                imageFile.name,

                requestBody
            )

        return api.analyzeFood(

            deviceId =
                deviceId,

            file =
                multipartFile
        )
    }
}