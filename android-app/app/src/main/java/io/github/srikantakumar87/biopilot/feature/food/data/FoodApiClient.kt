package io.github.srikantakumar87.biopilot.feature.food.data

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object FoodApiClient {

    /*
     * Android Emulator:
     *
     * 10.0.2.2 points to the host machine.
     *
     * Backend:
     * http://127.0.0.1:8000
     */

    private const val BASE_URL =
        "http://192.168.0.104:8000/"

    val api: FoodApiService by lazy {

        Retrofit.Builder()

            .baseUrl(
                BASE_URL
            )

            .addConverterFactory(
                GsonConverterFactory
                    .create()
            )

            .build()

            .create(
                FoodApiService::class.java
            )
    }
}