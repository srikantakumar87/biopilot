package io.github.srikantakumar87.biopilot.core.network

import io.github.srikantakumar87.biopilot.core.camera.GlucoseResearchAnalyzer

fun GlucoseResearchAnalyzer.GlucoseResearchFeatures.toUpload(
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
    // Overall signal quality
    // -----------------------------------------

    signalQuality: String? = null

): GlucoseResearchUpload {

    return GlucoseResearchUpload(

        device_id =
            deviceId,

        session_id =
            sessionId,

        captured_at =
            capturedAt,

        // -----------------------------------------
        // Optical research data
        // -----------------------------------------

        sample_count =
            sampleCount,

        duration_ms =
            durationMs,

        red_dc =
            redDc,

        green_dc =
            greenDc,

        blue_dc =
            blueDc,

        red_ac_rms =
            redAcRms,

        green_ac_rms =
            greenAcRms,

        blue_ac_rms =
            blueAcRms,

        red_ac_dc =
            redAcDc,

        green_ac_dc =
            greenAcDc,

        blue_ac_dc =
            blueAcDc,

        red_green_ratio =
            redGreenRatio,

        red_blue_ratio =
            redBlueRatio,

        green_blue_ratio =
            greenBlueRatio,

        red_ppg_amplitude =
            redPpgAmplitude,

        green_ppg_amplitude =
            greenPpgAmplitude,

        blue_ppg_amplitude =
            bluePpgAmplitude,

        red_signal_quality =
            redSignalQuality,

        green_signal_quality =
            greenSignalQuality,

        blue_signal_quality =
            blueSignalQuality,

        rg_ac_correlation =
            rgAcCorrelation,

        rb_ac_correlation =
            rbAcCorrelation,

        gb_ac_correlation =
            gbAcCorrelation,

        sampling_rate_hz =
            samplingRateHz,

        // -----------------------------------------
        // Reference glucose
        // -----------------------------------------

        reference_glucose_mg_dl =
            referenceGlucoseMgDl
                ?: this.referenceGlucoseMgDl,

        // -----------------------------------------
        // Heart / HRV
        // -----------------------------------------

        heart_rate_bpm =
            heartRateBpm,

        mean_rr =
            meanRR,

        mean_hr =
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

        respiratory_rate =
            respiratoryRate,

        respiratory_confidence =
            respiratoryConfidence,

        // -----------------------------------------
        // Signal quality
        // -----------------------------------------

        signal_quality =
            signalQuality
    )
}