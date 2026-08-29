package io.github.srikantakumar87.biopilot.feature.camera.respiratory

import android.graphics.Rect
import androidx.lifecycle.ViewModel
import io.github.srikantakumar87.biopilot.core.camera.FaceRespiratoryAnalyzer
import io.github.srikantakumar87.biopilot.core.camera.FaceRespiratoryProcessor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class CameraRespiratoryRateViewModel :
    ViewModel() {

    companion object {

        private const val TARGET_DURATION_SECONDS =
            60.0
    }

    private val faceRespiratoryProcessor =
        FaceRespiratoryProcessor()

    private val _uiState =
        MutableStateFlow(
            CameraRespiratoryUiState()
        )

    val uiState:
            StateFlow<CameraRespiratoryUiState> =
        _uiState.asStateFlow()

    /*
     * --------------------------------
     * Face respiratory sample
     * --------------------------------
     */

    fun onFaceRespiratorySample(
        sample: FaceRespiratoryAnalyzer.FaceRespiratorySample
    ) {

        /*
         * Do not collect samples until
         * the user presses Start.
         */
        if (
            !_uiState.value.isMeasuring
        ) {
            return
        }

        /*
         * Stop accepting samples after
         * measurement is complete.
         */
        if (
            _uiState.value.isComplete
        ) {
            return
        }

        val result =
            faceRespiratoryProcessor.addSample(
                sample
            )

        val progress =
            (
                    result.durationSeconds /
                            TARGET_DURATION_SECONDS
                    )
                .coerceIn(
                    0.0,
                    1.0
                )
                .toFloat()

        val remainingSeconds =
            (
                    TARGET_DURATION_SECONDS -
                            result.durationSeconds
                    )
                .coerceAtLeast(
                    0.0
                )
                .toInt()

        val isComplete =
            result.status ==
                    "MEASUREMENT_COMPLETE" ||
                    result.status ==
                    "LOW_CONFIDENCE" ||
                    result.status ==
                    "POOR_SIGNAL" ||
                    result.status ==
                    "NO_RESPIRATORY_SIGNAL" ||
                    result.status ==
                    "BOUNDARY_FREQUENCY"

        _uiState.value =
            _uiState.value.copy(

                faceDetected =
                    true,

                sampleCount =
                    faceRespiratoryProcessor.sampleCount,

                durationSeconds =
                    result.durationSeconds,

                sampleRate =
                    result.sampleRate,

                respiratoryRate =
                    result.respiratoryRate,

                frequencyHz =
                    result.frequencyHz,

                confidence =
                    result.confidence,

                status =
                    result.status,

                isComplete =
                    isComplete,

                isMeasuring =
                    !isComplete,

                progress =
                    progress,

                remainingSeconds =
                    remainingSeconds
            )
    }

    /*
     * --------------------------------
     * Face detected
     * --------------------------------
     */

    fun onFaceDetected(
        bounds: Rect
    ) {

        _uiState.value =
            _uiState.value.copy(

                faceDetected =
                    true,

                faceBounds =
                    Rect(bounds)
            )
    }

    /*
     * --------------------------------
     * No face detected
     * --------------------------------
     */

    fun onNoFaceDetected() {

        /*
         * Preserve the final result,
         * but remove the visible face box.
         */
        if (
            _uiState.value.isComplete
        ) {

            _uiState.value =
                _uiState.value.copy(

                    faceDetected =
                        false,

                    faceBounds =
                        null
                )

            return
        }

        _uiState.value =
            _uiState.value.copy(

                faceDetected =
                    false,

                faceBounds =
                    null,

                status =
                    if (
                        _uiState.value.isMeasuring
                    ) {
                        "WAITING_FOR_FACE"
                    } else {
                        _uiState.value.status
                    }
            )
    }

    /*
     * --------------------------------
     * Face motion detected
     * --------------------------------
     */

    fun onFaceMotionDetected() {

        if (
            !_uiState.value.isMeasuring
        ) {
            return
        }

        /*
         * Movement invalidates the
         * current measurement window.
         */
        faceRespiratoryProcessor.reset()

        _uiState.value =
            _uiState.value.copy(

                sampleCount =
                    0,

                durationSeconds =
                    0.0,

                sampleRate =
                    0.0,

                respiratoryRate =
                    null,

                frequencyHz =
                    null,

                confidence =
                    0.0,

                progress =
                    0f,

                remainingSeconds =
                    TARGET_DURATION_SECONDS.toInt(),

                status =
                    "FACE_MOVING"
            )
    }

    /*
     * --------------------------------
     * Start measurement
     * --------------------------------
     */

    fun startMeasurement() {

        faceRespiratoryProcessor.reset()

        _uiState.value =
            CameraRespiratoryUiState(

                cameraRunning =
                    true,

                isMeasuring =
                    true,

                isComplete =
                    false,

                faceDetected =
                    false,

                faceBounds =
                    null,

                progress =
                    0f,

                remainingSeconds =
                    TARGET_DURATION_SECONDS.toInt(),

                status =
                    "LOOK_AT_CAMERA"
            )
    }

    /*
     * --------------------------------
     * Reset measurement
     * --------------------------------
     */

    fun resetMeasurement() {

        faceRespiratoryProcessor.reset()

        _uiState.value =
            CameraRespiratoryUiState(

                cameraRunning =
                    false,

                isMeasuring =
                    false,

                isComplete =
                    false,

                faceDetected =
                    false,

                faceBounds =
                    null,

                progress =
                    0f,

                remainingSeconds =
                    TARGET_DURATION_SECONDS.toInt(),

                status =
                    "READY"
            )
    }
}