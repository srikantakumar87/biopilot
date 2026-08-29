package io.github.srikantakumar87.biopilot.core.camera

import io.github.srikantakumar87.biopilot.core.camera.model.PPGSample
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Singleton
class RespiratorySignalProcessor @Inject constructor() {

    companion object {

        // Adult respiratory frequency range
        // 6 BrPM  = 0.10 Hz
        // 30 BrPM = 0.50 Hz
        private const val MIN_RESP_HZ = 0.10
        private const val MAX_RESP_HZ = 0.50

        private const val MIN_SAMPLES = 300

        private const val MIN_DURATION_SECONDS = 15.0

        /*
         * Long window for extracting slow respiratory
         * modulation from the PPG signal.
         *
         * At ~30 FPS:
         *
         * 60 samples ~= 2 seconds
         */
        private const val RESP_BASELINE_WINDOW = 60

        private const val MIN_CONFIDENCE = 0.20

        private const val BOUNDARY_MARGIN_HZ = 0.015

        private const val MIN_RATE_BPM = 6.0
        private const val MAX_RATE_BPM = 30.0
    }

    data class RespiratoryResult(
        val rateBpm: Double,
        val frequencyHz: Double,
        val confidence: Double
    )

    /*
     * -----------------------------------------
     * Diagnostics
     * -----------------------------------------
     */

    var lastSampleCount: Int = 0
        private set

    var lastDurationSeconds: Double = 0.0
        private set

    var lastSampleRate: Double = 0.0
        private set

    var lastFrequencyHz: Double? = null
        private set

    var lastConfidence: Double? = null
        private set

    var lastBestPower: Double? = null
        private set

    var lastTotalPower: Double? = null
        private set

    var lastAmplitude: Double? = null
        private set

    var lastStatus: String = "NO_DATA"
        private set

    /*
     * -----------------------------------------
     * Main calculation
     * -----------------------------------------
     */

    fun calculate(
        signal: List<PPGSample>
    ): RespiratoryResult? {

        lastSampleCount = signal.size

        lastFrequencyHz = null
        lastConfidence = null
        lastBestPower = null
        lastTotalPower = null
        lastAmplitude = null

        /*
         * -----------------------------------------
         * 1. Minimum samples
         * -----------------------------------------
         */

        if (signal.size < MIN_SAMPLES) {

            lastStatus = "INSUFFICIENT_SAMPLES"

            return null
        }

        /*
         * -----------------------------------------
         * 2. Sort by timestamp
         * -----------------------------------------
         */

        val sorted =
            signal.sortedBy {
                it.timestamp
            }

        /*
         * -----------------------------------------
         * 3. Measurement duration
         * -----------------------------------------
         */

        val durationMs =
            sorted.last().timestamp -
                    sorted.first().timestamp

        if (durationMs <= 0L) {

            lastDurationSeconds = 0.0
            lastStatus = "INVALID_TIMESTAMP"

            return null
        }

        val durationSeconds =
            durationMs / 1000.0

        lastDurationSeconds =
            durationSeconds

        if (
            durationSeconds <
            MIN_DURATION_SECONDS
        ) {

            lastStatus =
                "INSUFFICIENT_DURATION"

            return null
        }

        /*
         * -----------------------------------------
         * 4. Sampling rate
         * -----------------------------------------
         */

        val sampleRate =
            (sorted.size - 1) /
                    durationSeconds

        lastSampleRate =
            sampleRate

        if (
            !sampleRate.isFinite() ||
            sampleRate <= 0.0
        ) {

            lastStatus =
                "INVALID_SAMPLE_RATE"

            return null
        }

        /*
         * -----------------------------------------
         * 5. Extract PPG signal
         * -----------------------------------------
         *
         * IMPORTANT:
         *
         * Do not use raw camera intensity here.
         *
         * The PPG processor has already removed
         * most of the DC component and produced
         * a normalized/smoothed waveform.
         */

        val ppg =
            sorted.map {
                it.smoothed
            }

        if (ppg.isEmpty()) {

            lastStatus =
                "EMPTY_PPG"

            return null
        }

        /*
         * -----------------------------------------
         * 6. Extract slow respiratory modulation
         * -----------------------------------------
         *
         * We calculate a moving average of the
         * PPG waveform.
         *
         * This suppresses fast cardiac variation
         * and preserves slower respiratory variation.
         */

        val respiratorySignal =
            mutableListOf<Double>()

        for (i in ppg.indices) {

            val start =
                maxOf(
                    0,
                    i - RESP_BASELINE_WINDOW + 1
                )

            val average =
                ppg
                    .subList(
                        start,
                        i + 1
                    )
                    .average()

            respiratorySignal +=
                average
        }

        /*
         * -----------------------------------------
         * 7. Remove DC component
         * -----------------------------------------
         */

        val mean =
            respiratorySignal.average()

        for (i in respiratorySignal.indices) {

            respiratorySignal[i] -= mean
        }

        /*
         * -----------------------------------------
         * 8. Signal amplitude
         * -----------------------------------------
         */

        val minValue =
            respiratorySignal.minOrNull()
                ?: 0.0

        val maxValue =
            respiratorySignal.maxOrNull()
                ?: 0.0

        val amplitude =
            maxValue - minValue

        lastAmplitude =
            amplitude

        if (
            !amplitude.isFinite() ||
            amplitude <= 0.000001
        ) {

            lastStatus =
                "NO_RESPIRATORY_VARIATION"

            return null
        }

        /*
         * -----------------------------------------
         * 9. Frequency search
         * -----------------------------------------
         */

        var bestFrequency =
            0.0

        var bestPower =
            0.0

        var totalPower =
            0.0

        var frequency =
            MIN_RESP_HZ

        val frequencyStep =
            0.005

        while (
            frequency <=
            MAX_RESP_HZ
        ) {

            var real =
                0.0

            var imaginary =
                0.0

            for (i in respiratorySignal.indices) {

                val time =
                    i / sampleRate

                val angle =
                    2.0 *
                            PI *
                            frequency *
                            time

                real +=
                    respiratorySignal[i] *
                            cos(angle)

                imaginary +=
                    respiratorySignal[i] *
                            sin(angle)
            }

            val power =
                (
                        real * real +
                                imaginary * imaginary
                        ) / respiratorySignal.size

            totalPower +=
                power

            if (power > bestPower) {

                bestPower =
                    power

                bestFrequency =
                    frequency
            }

            frequency +=
                frequencyStep
        }

        /*
         * Save diagnostics regardless of result.
         */

        lastBestPower =
            bestPower

        lastTotalPower =
            totalPower

        /*
         * -----------------------------------------
         * 10. Validate spectrum
         * -----------------------------------------
         */

        if (
            bestFrequency <= 0.0 ||
            bestPower <= 0.0 ||
            totalPower <= 0.0
        ) {

            lastStatus =
                "NO_RESPIRATORY_PEAK"

            return null
        }

        /*
         * -----------------------------------------
         * 11. Confidence
         * -----------------------------------------
         */

        val confidence =
            bestPower /
                    totalPower

        lastFrequencyHz =
            bestFrequency

        lastConfidence =
            confidence

        if (!confidence.isFinite()) {

            lastStatus =
                "INVALID_CONFIDENCE"

            return null
        }

        /*
         * -----------------------------------------
         * 12. Reject boundary frequencies
         * -----------------------------------------
         */

        if (
            bestFrequency <=
            MIN_RESP_HZ +
            BOUNDARY_MARGIN_HZ ||
            bestFrequency >=
            MAX_RESP_HZ -
            BOUNDARY_MARGIN_HZ
        ) {

            lastStatus =
                "BOUNDARY_FREQUENCY"

            return null
        }

        /*
         * -----------------------------------------
         * 13. Convert Hz -> BrPM
         * -----------------------------------------
         */

        val rate =
            bestFrequency * 60.0

        if (
            rate < MIN_RATE_BPM ||
            rate > MAX_RATE_BPM
        ) {

            lastStatus =
                "RATE_OUT_OF_RANGE"

            return null
        }

        /*
         * -----------------------------------------
         * 14. Confidence validation
         * -----------------------------------------
         */

        if (
            confidence <
            MIN_CONFIDENCE
        ) {

            lastStatus =
                "LOW_CONFIDENCE"

            return null
        }

        /*
         * -----------------------------------------
         * 15. Success
         * -----------------------------------------
         */

        lastStatus =
            "OK"

        return RespiratoryResult(

            rateBpm =
                rate,

            frequencyHz =
                bestFrequency,

            confidence =
                confidence
        )
    }

    fun clearDiagnostics() {

        lastSampleCount = 0

        lastDurationSeconds = 0.0

        lastSampleRate = 0.0

        lastFrequencyHz = null

        lastConfidence = null

        lastBestPower = null

        lastTotalPower = null

        lastAmplitude = null

        lastStatus =
            "NO_DATA"
    }
}