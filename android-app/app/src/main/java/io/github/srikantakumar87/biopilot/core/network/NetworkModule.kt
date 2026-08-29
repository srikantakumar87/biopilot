package io.github.srikantakumar87.biopilot.core.network

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    private const val BASE_URL =
        "http://192.168.0.104:8000/"

    @Provides
    @Singleton
    fun provideRetrofit(): Retrofit {

        return Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(
                GsonConverterFactory.create()
            )
            .build()
    }

    @Provides
    @Singleton
    fun provideBioPilotApi(
        retrofit: Retrofit
    ): BioPilotApi {

        return retrofit.create(
            BioPilotApi::class.java
        )
    }

    // -----------------------------------------
    // Glucose research API
    // -----------------------------------------

    @Provides
    @Singleton
    fun provideGlucoseResearchApi(
        retrofit: Retrofit
    ): GlucoseResearchApi {

        return retrofit.create(
            GlucoseResearchApi::class.java
        )
    }
}