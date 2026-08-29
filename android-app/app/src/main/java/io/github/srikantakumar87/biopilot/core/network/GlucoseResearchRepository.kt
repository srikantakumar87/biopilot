package io.github.srikantakumar87.biopilot.core.network

import io.github.srikantakumar87.biopilot.core.camera.GlucoseResearchAnalyzer
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GlucoseResearchRepository @Inject constructor(
    private val api: GlucoseResearchApi
) {

    suspend fun upload(

        features:
        GlucoseResearchAnalyzer.GlucoseResearchFeatures,

        deviceId: String,

        sessionId: String? = null,

        capturedAt: String? = null,

        referenceGlucoseMgDl: Double? = null,

        // -----------------------------------------
        // Heart / HRV
        // -----------------------------------------

        heartRateBpm: Double? = null,

        meanRR: Double? = null,

        meanHR: Double? = null,

        rmssd: Double? = null,

        sdnn: Double? = null,

        pnn50: Double? = null,

        // -----------------------------------------
        // Respiratory
        // -----------------------------------------

        respiratoryRate: Double? = null,

        respiratoryConfidence: Double? = null,

        // -----------------------------------------
        // Signal quality
        // -----------------------------------------

        signalQuality: String? = null

    ): GlucoseResearchUploadResponse {

        val request =
            features.toUpload(

                deviceId =
                    deviceId,

                sessionId =
                    sessionId,

                capturedAt =
                    capturedAt,

                referenceGlucoseMgDl =
                    referenceGlucoseMgDl,

                // -----------------------------------------
                // Heart / HRV
                // -----------------------------------------

                heartRateBpm =
                    heartRateBpm,

                meanRR =
                    meanRR,

                meanHR =
                    meanHR,

                rmssd =
                    rmssd,

                sdnn =
                    sdnn,

                pnn50 =
                    pnn50,

                // -----------------------------------------
                // Respiratory
                // -----------------------------------------

                respiratoryRate =
                    respiratoryRate,

                respiratoryConfidence =
                    respiratoryConfidence,

                // -----------------------------------------
                // Signal quality
                // -----------------------------------------

                signalQuality =
                    signalQuality
            )

        return api.uploadGlucoseResearch(
            request
        )
    }

    suspend fun getRecent(
        limit: Int = 100
    ): List<GlucoseResearchRecord> {

        return api.getGlucoseResearch(
            limit = limit
        )
    }
}