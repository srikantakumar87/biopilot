package io.github.srikantakumar87.biopilot.core.network

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

interface GlucoseResearchApi {

    @POST("api/glucose-research")
    suspend fun uploadGlucoseResearch(
        @Body measurement: GlucoseResearchUpload
    ): GlucoseResearchUploadResponse

    @GET("api/glucose-research")
    suspend fun getGlucoseResearch(
        @Query("limit") limit: Int = 100
    ): List<GlucoseResearchRecord>
}
