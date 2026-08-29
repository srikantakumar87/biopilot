package io.github.srikantakumar87.biopilot.feature.camera.respiratory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.srikantakumar87.biopilot.core.camera.CameraController
import io.github.srikantakumar87.biopilot.core.camera.FaceCameraAnalyzer
import io.github.srikantakumar87.biopilot.feature.camera.heartrate.CameraPermission


@Composable
fun CameraRespiratoryRateScreen(

    viewModel:
    CameraRespiratoryRateViewModel =
        hiltViewModel()

) {

    val cameraController =
        remember {
            CameraController()
        }

    val analyzer =
        remember {

            FaceCameraAnalyzer(

                onFaceRespiratorySample =
                    viewModel::onFaceRespiratorySample,

                onNoFaceDetected =
                    viewModel::onNoFaceDetected,

                onFaceMotionDetected =
                    viewModel::onFaceMotionDetected,

                onFaceDetected =
                    viewModel::onFaceDetected
            )
        }

    val uiState =
        viewModel
            .uiState
            .collectAsStateWithLifecycle()
            .value

    val view =
        LocalView.current

    DisposableEffect(Unit) {

        view.keepScreenOn =
            true

        onDispose {

            analyzer.close()

            cameraController.stopCamera()

            view.keepScreenOn =
                false
        }
    }

    CameraPermission {

        Column(

            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(16.dp)

        ) {

            Text(

                text =
                    "Camera Respiratory Rate",

                style =
                    MaterialTheme
                        .typography
                        .headlineMedium
            )

            Spacer(
                modifier =
                    Modifier.height(16.dp)
            )

            Box(

                modifier =
                    Modifier
                        .weight(1f)

            ) {

                /*
                 * Front camera preview.
                 */
                CameraRespiratoryPreview(

                    modifier =
                        Modifier
                            .fillMaxSize(),

                    cameraController =
                        cameraController,

                    analyzer =
                        analyzer
                )

                /*
                 * Bottom diagnostic panel.
                 */
                RespiratoryDiagnosticsOverlay(

                    modifier =
                        Modifier
                            .align(
                                Alignment.BottomCenter
                            )
                            .padding(16.dp),

                    uiState =
                        uiState,

                    onStartMeasurement =
                        viewModel::startMeasurement,

                    onResetMeasurement =
                        viewModel::resetMeasurement
                )
            }
        }
    }
}


@Composable
private fun RespiratoryDiagnosticsOverlay(

    modifier: Modifier =
        Modifier,

    uiState:
    CameraRespiratoryUiState,

    onStartMeasurement:
        () -> Unit,

    onResetMeasurement:
        () -> Unit

) {

    Card(

        modifier =
            modifier
                .fillMaxWidth()

    ) {

        Column(

            modifier =
                Modifier
                    .padding(16.dp),

            verticalArrangement =
                Arrangement.spacedBy(
                    10.dp
                )

        ) {

            Text(

                text =
                    "Respiratory Diagnostics",

                style =
                    MaterialTheme
                        .typography
                        .titleMedium
            )

            /*
             * --------------------------------
             * Face status
             * --------------------------------
             */

            Text(

                text =
                    "Face: " +

                            if (
                                uiState.faceDetected
                            ) {

                                "DETECTED"

                            } else {

                                "NOT DETECTED"
                            }
            )

            /*
             * --------------------------------
             * Sample count
             * --------------------------------
             */

            Text(

                text =
                    "Samples: " +
                            uiState.sampleCount
            )

            /*
             * --------------------------------
             * Duration
             * --------------------------------
             */

            Text(

                text =
                    "Duration: %.1f s"
                        .format(
                            uiState.durationSeconds
                        )
            )

            /*
             * --------------------------------
             * Progress while measuring
             * --------------------------------
             */

            if (
                uiState.isMeasuring
            ) {

                Text(

                    text =
                        "Measuring: " +

                                (
                                        (
                                                uiState.progress *
                                                        100
                                                )
                                            .toInt()
                                        ) +

                                "%"
                )

                LinearProgressIndicator(

                    modifier =
                        Modifier
                            .fillMaxWidth(),

                    progress =
                        {
                            uiState.progress
                        }
                )

                Text(

                    text =
                        if (
                            uiState.remainingSeconds > 0
                        ) {

                            "Remaining: " +
                                    uiState.remainingSeconds +
                                    " seconds"

                        } else {

                            "Analyzing..."
                        }
                )
            }

            /*
             * --------------------------------
             * Completion message
             * --------------------------------
             */

            if (
                uiState.isComplete
            ) {

                Text(

                    text =
                        "Measurement Complete",

                    style =
                        MaterialTheme
                            .typography
                            .titleMedium
                )

                LinearProgressIndicator(

                    modifier =
                        Modifier
                            .fillMaxWidth(),

                    progress =
                        {
                            1f
                        }
                )
            }

            /*
             * --------------------------------
             * Sample rate
             * --------------------------------
             */

            Text(

                text =
                    "Sample rate: %.2f Hz"
                        .format(
                            uiState.sampleRate
                        )
            )

            /*
             * --------------------------------
             * Respiratory frequency
             * --------------------------------
             */

            Text(

                text =
                    "Frequency: " +

                            (
                                    uiState.frequencyHz
                                        ?.let {

                                            "%.3f Hz"
                                                .format(
                                                    it
                                                )
                                        }

                                        ?: "--"
                                    )
            )

            /*
             * --------------------------------
             * Respiratory rate
             * --------------------------------
             */

            Text(

                text =
                    "Respiratory Rate: " +

                            (
                                    uiState.respiratoryRate
                                        ?.let {

                                            "%.1f BPM"
                                                .format(
                                                    it
                                                )
                                        }

                                        ?: "--"
                                    )
            )

            /*
             * --------------------------------
             * Confidence
             * --------------------------------
             */

            Text(

                text =
                    "Confidence: %.3f"
                        .format(
                            uiState.confidence
                        )
            )

            /*
             * --------------------------------
             * Status
             * --------------------------------
             */

            Text(

                text =
                    "Status: " +
                            uiState.status
            )

            Spacer(
                modifier =
                    Modifier.height(8.dp)
            )

            /*
             * --------------------------------
             * Controls
             * --------------------------------
             */

            Row(

                modifier =
                    Modifier
                        .fillMaxWidth(),

                horizontalArrangement =
                    Arrangement.spacedBy(
                        12.dp
                    )

            ) {

                Button(

                    modifier =
                        Modifier
                            .weight(1f),

                    onClick =
                        onStartMeasurement,

                    enabled =
                        !uiState.isMeasuring &&
                                !uiState.isComplete

                ) {

                    Text(

                        "Start"
                    )
                }

                Button(

                    modifier =
                        Modifier
                            .weight(1f),

                    onClick =
                        onResetMeasurement

                ) {

                    Text(

                        "Reset"
                    )
                }
            }
        }
    }
}