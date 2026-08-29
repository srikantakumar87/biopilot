package io.github.srikantakumar87.biopilot.feature.camera.respiratory

import android.graphics.Rect

data class CameraRespiratoryUiState(

    /*
     * Camera state
     */
    val cameraRunning: Boolean = false,

    /*
     * Measurement state
     */
    val isMeasuring: Boolean = false,

    val isComplete: Boolean = false,

    /*
     * Face detection
     */
    val faceDetected: Boolean = false,

    /*
     * Sample information
     */
    val sampleCount: Int = 0,

    val durationSeconds: Double = 0.0,

    val sampleRate: Double = 0.0,

    /*
     * Respiratory analysis result
     */
    val respiratoryRate: Double? = null,

    val frequencyHz: Double? = null,

    /*
     * Signal confidence
     */
    val confidence: Double = 0.0,

    /*
     * Measurement progress
     *
     * Range:
     * 0.0 -> 1.0
     */
    val progress: Float = 0f,

    /*
     * Remaining measurement time
     */
    val remainingSeconds: Int = 30,

    /*
     * Current processor/UI status
     */
    val status: String = "READY",

    val faceBounds: Rect? = null,
    val signalPoints: List<Float> = emptyList()
)