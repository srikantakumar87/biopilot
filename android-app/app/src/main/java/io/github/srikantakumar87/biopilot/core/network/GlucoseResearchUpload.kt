package io.github.srikantakumar87.biopilot.core.network

/**
 * Research-only optical + physiological feature payload.
 * This is NOT a clinical glucose measurement.
 */
data class GlucoseResearchUpload(
    val device_id: String,
    val session_id: String? = null,
    val captured_at: String? = null,

    val sample_count: Int,
    val duration_ms: Long,

    val red_dc: Double? = null,
    val green_dc: Double? = null,
    val blue_dc: Double? = null,

    val red_ac_rms: Double? = null,
    val green_ac_rms: Double? = null,
    val blue_ac_rms: Double? = null,

    val red_ac_dc: Double? = null,
    val green_ac_dc: Double? = null,
    val blue_ac_dc: Double? = null,

    val red_green_ratio: Double? = null,
    val red_blue_ratio: Double? = null,
    val green_blue_ratio: Double? = null,

    val red_ppg_amplitude: Double? = null,
    val green_ppg_amplitude: Double? = null,
    val blue_ppg_amplitude: Double? = null,

    val red_signal_quality: Double? = null,
    val green_signal_quality: Double? = null,
    val blue_signal_quality: Double? = null,

    val rg_ac_correlation: Double? = null,
    val rb_ac_correlation: Double? = null,
    val gb_ac_correlation: Double? = null,

    val sampling_rate_hz: Double? = null,

    val reference_glucose_mg_dl: Double? = null,

    // Same camera-session physiological context
    val heart_rate_bpm: Double? = null,
    val mean_rr: Double? = null,
    val mean_hr: Double? = null,
    val rmssd: Double? = null,
    val sdnn: Double? = null,
    val pnn50: Double? = null,

    val respiratory_rate: Double? = null,
    val respiratory_confidence: Double? = null,

    val signal_quality: String? = null
)

data class GlucoseResearchUploadResponse(
    val id: Long,
    val device_id: String,
    val session_id: String,
    val created_at: String
)

data class GlucoseResearchRecord(
    val id: Long,
    val device_id: String?,
    val session_id: String?,
    val created_at: String?,
    val captured_at: String?,
    val sample_count: Int?,
    val duration_ms: Long?,
    val red_dc: Double?,
    val green_dc: Double?,
    val blue_dc: Double?,
    val red_ac_rms: Double?,
    val green_ac_rms: Double?,
    val blue_ac_rms: Double?,
    val red_ac_dc: Double?,
    val green_ac_dc: Double?,
    val blue_ac_dc: Double?,
    val red_green_ratio: Double?,
    val red_blue_ratio: Double?,
    val green_blue_ratio: Double?,
    val red_ppg_amplitude: Double?,
    val green_ppg_amplitude: Double?,
    val blue_ppg_amplitude: Double?,
    val red_signal_quality: Double?,
    val green_signal_quality: Double?,
    val blue_signal_quality: Double?,
    val rg_ac_correlation: Double?,
    val rb_ac_correlation: Double?,
    val gb_ac_correlation: Double?,
    val sampling_rate_hz: Double?,
    val reference_glucose_mg_dl: Double?,
    val heart_rate_bpm: Double?,
    val mean_rr: Double?,
    val mean_hr: Double?,
    val rmssd: Double?,
    val sdnn: Double?,
    val pnn50: Double?,
    val respiratory_rate: Double?,
    val respiratory_confidence: Double?,
    val signal_quality: String?
)
