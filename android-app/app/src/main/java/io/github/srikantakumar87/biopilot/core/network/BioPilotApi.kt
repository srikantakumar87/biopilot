package io.github.srikantakumar87.biopilot.core.network

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

data class MeasurementUpload(

    val device_id: String,

    val session_id: String? = null,

    val bpm: Double? = null,
    val mean_rr: Double? = null,
    val mean_hr: Double? = null,

    val rmssd: Double? = null,
    val sdnn: Double? = null,
    val pnn50: Double? = null,

    val respiratory_rate: Double? = null,
    val respiratory_confidence: Double? = null,

    val peak_count: Int? = null,
    val rr_count: Int? = null,

    val signal_quality: String? = null,

    // -----------------------------------------
    // RR quality metrics
    // -----------------------------------------

    val rr_quality: String? = null,

    val rr_valid_count: Int? = null,

    val rr_rejected_count: Int? = null,

    val rr_corrected_count: Int? = null,

    val rr_inferred_count: Int? = null,

    val rr_acceptance_rate: Double? = null,

    val rr_correction_rate: Double? = null,

    val rr_median: Long? = null,

    val rr_min: Long? = null,

    val rr_max: Long? = null,

    // -----------------------------------------
    // RR diagnostics
    // -----------------------------------------

    val raw_rr_intervals: List<Long> = emptyList(),

    // Complete inferred RR sequence used by HRV
    val corrected_rr_intervals: List<Long> = emptyList(),

    val rejected_rr_intervals: List<Long> = emptyList(),

    // Original RR -> representative corrected RR
    val corrected_rr_mappings: List<CorrectedRRMapping> = emptyList(),

    // Rolling local cardiac reference used during validation
    val rr_reference_history: List<Long> = emptyList()
)

data class CorrectedRRMapping(
    val original: Long,
    val corrected: Long
)

data class MeasurementUploadResponse(
    val id: Long,
    val session_id: String,
    val created_at: String
)

data class HealthResponse(
    val status: String
)

interface BioPilotApi {

    @GET("api/health")
    suspend fun health(): HealthResponse

    @POST("api/measurements")
    suspend fun uploadMeasurement(
        @Body measurement: MeasurementUpload
    ): MeasurementUploadResponse

    @GET("api/measurements")
    suspend fun getMeasurements(
        @Query("limit") limit: Int = 50
    ): List<Map<String, Any?>>
}
