package io.github.srikantakumar87.biopilot.feature.camera.heartrate

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.srikantakumar87.biopilot.core.camera.model.MeasurementState
import io.github.srikantakumar87.biopilot.core.camera.model.SignalQuality
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.LaunchedEffect

@Composable
fun CameraDebugCard(
    modifier: Modifier = Modifier,
    viewModel: CameraHeartRateViewModel = hiltViewModel()
) {

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var showRRDiagnostics by remember {
        mutableStateOf(false)
    }
    var showDebugLogs by remember {
        mutableStateOf(false)
    }
    val backendConnected by
    viewModel.backendConnected.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.checkBackendConnection()
    }

    ElevatedCard(
        modifier = modifier
    ) {

        Column(
            modifier = Modifier
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {

            Text(
                "Frames : ${uiState.frameCount}"
            )

            Text(
                "Raw Intensity : %.2f"
                    .format(uiState.rawIntensity)
            )

            Text(
                "Filtered : %.2f"
                    .format(uiState.filteredIntensity)
            )

            Text(
                "Samples : ${uiState.sampleCount}"
            )

            Text(
                "Peaks : ${uiState.peakCount}"
            )

            val bpm =
                uiState.bpm ?: uiState.finalBpm

            Text(
                "BPM : ${bpm ?: "--"}"
            )

            Text(
                "Backend : ${
                    when (backendConnected) {
                        true -> "🟢 Connected"
                        false -> "🔴 Offline"
                        null -> "🟡 Checking..."
                    }
                }"
            )



            val qualityText =
                when (uiState.signalQuality) {

                    SignalQuality.NO_SIGNAL ->
                        "🔴 No Signal"

                    SignalQuality.POOR ->
                        "🟠 Poor"

                    SignalQuality.FAIR ->
                        "🟡 Fair"

                    SignalQuality.GOOD ->
                        "🟢 Good"

                    SignalQuality.EXCELLENT ->
                        "💚 Excellent"
                }

            Text(
                "Signal Quality: $qualityText"
            )

            Text(
                "Red : %.1f"
                    .format(uiState.red)
            )

            Text(
                "Green : %.1f"
                    .format(uiState.green)
            )

            Text(
                "Blue : %.1f"
                    .format(uiState.blue)
            )

            Text(
                "RR : ${
                    uiState.latestRR ?: "--"
                } ms"
            )

            Text(
                "Mean RR : ${
                    uiState.meanRR?.let {
                        "%.1f ms".format(it)
                    } ?: "--"
                }"
            )

            Text(
                "Mean HR : ${
                    uiState.meanHeartRate?.let {
                        "%.1f BPM".format(it)
                    } ?: "--"
                }"
            )

            Text(
                "RMSSD : ${
                    uiState.rmssd?.let {
                        "%.1f ms".format(it)
                    } ?: "--"
                }"
            )

            Text(
                "SDNN : ${
                    uiState.sdnn?.let {
                        "%.1f ms".format(it)
                    } ?: "--"
                }"
            )

            Text(
                "pNN50 : ${
                    uiState.pnn50?.let {
                        "%.1f %%".format(it)
                    } ?: "--"
                }"
            )



            Text(
                "RR Count : ${uiState.rrIntervals.size}"
            )

            Spacer(
                modifier = Modifier.height(8.dp)
            )

            Text(
                "Respiratory Rate : ${
                    uiState.respiratoryRate?.let {
                        "%.1f BPM".format(it)
                    } ?: "--"
                }"
            )

            Text(
                "Resp Confidence : ${
                    uiState.respiratoryConfidence?.let {
                        "%.3f".format(it)
                    } ?: "--"
                }"
            )

            Text(
                "Resp Samples : ${uiState.respiratorySampleCount}"
            )

            Text(
                "Resp Duration : ${
                    "%.1f s".format(
                        uiState.respiratoryDurationSeconds
                    )
                }"
            )

            Text(
                "Resp Sample Rate : ${
                    "%.1f Hz".format(
                        uiState.respiratorySampleRate
                    )
                }"
            )

            Text(
                "Resp Frequency : ${
                    uiState.respiratoryFrequencyHz?.let {
                        "%.3f Hz".format(it)
                    } ?: "--"
                }"
            )

            Text(
                "Resp Status : ${uiState.respiratoryStatus}"
            )

            Text(
                "RR Corrected Count : " +
                        uiState.correctedRRIntervals.size
            )

            Spacer(
                modifier = Modifier.height(8.dp)
            )

            Text(
                "Corrected RR:"
            )

            Text(
                if (
                    uiState.correctedRRIntervals.isEmpty()
                ) {
                    "--"
                } else {
                    uiState.correctedRRIntervals
                        .joinToString(", ") {
                            "${it.first} → ${it.second}"
                        }
                }
            )

            /*
             * ----------------------------------------
             * RR DIAGNOSTICS
             * ----------------------------------------
             */

            Spacer(
                modifier = Modifier.height(8.dp)
            )

            Button(
                onClick = {
                    showRRDiagnostics =
                        !showRRDiagnostics
                }
            ) {

                Text(
                    if (showRRDiagnostics)
                        "Hide RR Diagnostics"
                    else
                        "Show RR Diagnostics"
                )
            }

            if (showRRDiagnostics) {

                Spacer(
                    modifier = Modifier.height(8.dp)
                )

                Text(
                    "RR Raw Count : " +
                            uiState.rawRRIntervals.size
                )

                Text(
                    "RR Valid Count : " +
                            uiState.rrIntervals.size
                )

                Text(
                    "RR Rejected Count : " +
                            uiState.rejectedRRIntervals.size
                )

                Spacer(
                    modifier = Modifier.height(8.dp)
                )

                Text(
                    "Raw RR:"
                )

                Text(
                    if (
                        uiState.rawRRIntervals.isEmpty()
                    ) {
                        "--"
                    } else {
                        uiState.rawRRIntervals
                            .joinToString(", ")
                    }
                )

                Spacer(
                    modifier = Modifier.height(8.dp)
                )

                Text(
                    "Rejected RR:"
                )

                Text(
                    if (
                        uiState.rejectedRRIntervals.isEmpty()
                    ) {
                        "--"
                    } else {
                        uiState.rejectedRRIntervals
                            .joinToString(", ")
                    }
                )


            }


            Spacer(
                modifier =
                    Modifier.height(12.dp)
            )

            Text(
                text = "Face Respiratory",
                style =
                    MaterialTheme
                        .typography
                        .titleSmall
            )

            Text(
                text =
                    buildString {

                        append(
                            "Rate: "
                        )

                        append(
                            uiState
                                .respiratoryRate
                                ?.let {
                                    "%.1f BrPM".format(it)
                                }
                                ?: "--"
                        )

                        append("\n")

                        append(
                            "Confidence: "
                        )

                        append(
                            uiState
                                .respiratoryDiagnosticConfidence
                                ?.let {
                                    "%.3f".format(it)
                                }
                                ?: "--"
                        )

                        append("\n")

                        append(
                            "Samples: "
                        )

                        append(
                            uiState
                                .respiratorySampleCount
                        )

                        append("\n")

                        append(
                            "Duration: "
                        )

                        append(
                            "%.1f s".format(
                                uiState
                                    .respiratoryDurationSeconds
                            )
                        )

                        append("\n")

                        append(
                            "Sample rate: "
                        )

                        append(
                            "%.2f Hz".format(
                                uiState
                                    .respiratorySampleRate
                            )
                        )

                        append("\n")

                        append(
                            "Frequency: "
                        )

                        append(
                            uiState
                                .respiratoryFrequencyHz
                                ?.let {
                                    "%.3f Hz".format(it)
                                }
                                ?: "--"
                        )

                        append("\n")

                        append(
                            "Status: "
                        )

                        append(
                            uiState
                                .respiratoryStatus
                        )
                    },
                style =
                    MaterialTheme
                        .typography
                        .bodyMedium
            )







            /*
 * ----------------------------------------
 * DEBUG LOGS
 * ----------------------------------------
 */

            Spacer(
                modifier = Modifier.height(8.dp)
            )

            Button(
                onClick = {
                    showDebugLogs =
                        !showDebugLogs
                }
            ) {

                Text(
                    if (showDebugLogs)
                        "Hide Debug Logs"
                    else
                        "Show Debug Logs"
                )
            }

            if (showDebugLogs) {

                Spacer(
                    modifier = Modifier.height(8.dp)
                )

                Button(
                    onClick = {
                        viewModel.clearDebugLogs()
                    }
                ) {
                    Text("Clear Logs")
                }

                Spacer(
                    modifier = Modifier.height(8.dp)
                )

                Text(
                    "Log Count : ${uiState.debugLogs.size}"
                )

                Spacer(
                    modifier = Modifier.height(4.dp)
                )

                uiState.debugLogs
                    .takeLast(50)
                    .forEach { log ->

                        Text(
                            text = log,
                            style =
                                MaterialTheme.typography.bodySmall,
                            modifier =
                                Modifier.fillMaxWidth()
                        )
                    }
            }

            /*
             * ----------------------------------------
             * MEASUREMENT COMPLETE
             * ----------------------------------------
             */

            if (
                uiState.measurementState ==
                MeasurementState.COMPLETE
            ) {

                Spacer(
                    modifier = Modifier.height(8.dp)
                )

                Text(
                    text = "Measurement Complete",
                    style =
                        MaterialTheme.typography.titleMedium
                )

                Spacer(
                    modifier = Modifier.height(8.dp)
                )

                Button(
                    onClick = {
                        viewModel.restartMeasurement()
                    }
                ) {

                    Text(
                        "Measure Again"
                    )
                }
            }
        }
    }
}