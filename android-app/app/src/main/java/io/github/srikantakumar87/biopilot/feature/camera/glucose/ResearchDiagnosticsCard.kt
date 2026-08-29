package io.github.srikantakumar87.biopilot.feature.camera.glucose

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun ResearchDiagnosticsCard(
    diagnosticMessage: String,

    respiratorySampleCount: Int = 0,

    respiratoryDurationSeconds: Double = 0.0,

    respiratorySampleRate: Double = 0.0,

    respiratoryFrequencyHz: Double? = null,

    respiratoryConfidence: Double? = null,

    respiratoryDiagnosticConfidence: Double? = null,

    respiratoryStatus: String = "NO_DATA",

    modifier: Modifier = Modifier
) {

    Card(
        modifier = modifier
    ) {

        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
        ) {

            Text(
                text = "Research Diagnostics",
                style =
                    MaterialTheme
                        .typography
                        .titleMedium
            )

            Spacer(
                modifier =
                    Modifier.height(8.dp)
            )

            Text(
                text = diagnosticMessage,
                style =
                    MaterialTheme
                        .typography
                        .bodyMedium
            )

            Spacer(
                modifier =
                    Modifier.height(16.dp)
            )

            Text(
                text = "Respiratory Diagnostics",
                style =
                    MaterialTheme
                        .typography
                        .titleSmall
            )

            Spacer(
                modifier =
                    Modifier.height(8.dp)
            )

            Text(
                text =
                    buildString {

                        append(
                            "Samples: "
                        )

                        append(
                            respiratorySampleCount
                        )

                        append("\n")

                        append(
                            "Duration: %.1f s".format(
                                respiratoryDurationSeconds
                            )
                        )

                        append("\n")

                        append(
                            "Sample rate: %.2f Hz".format(
                                respiratorySampleRate
                            )
                        )

                        append("\n")

                        append(
                            "Frequency: "
                        )

                        append(
                            respiratoryFrequencyHz
                                ?.let {
                                    "%.3f Hz".format(it)
                                }
                                ?: "--"
                        )

                        append("\n")

                        append(
                            "Confidence: "
                        )

                        append(
                            respiratoryDiagnosticConfidence
                                ?.let {
                                    "%.3f".format(it)
                                }
                                ?: respiratoryConfidence
                                    ?.let {
                                        "%.3f".format(it)
                                    }
                                ?: "--"
                        )

                        append("\n")

                        append(
                            "Status: "
                        )

                        append(
                            respiratoryStatus
                        )
                    },
                style =
                    MaterialTheme
                        .typography
                        .bodyMedium
            )
        }
    }
}