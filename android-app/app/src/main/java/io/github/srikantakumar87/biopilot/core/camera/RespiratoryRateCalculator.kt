package io.github.srikantakumar87.biopilot.core.camera

import io.github.srikantakumar87.biopilot.core.camera.model.PPGSample
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

@Singleton
class RespiratoryRateCalculator @Inject constructor() {

    companion object {

        // Plausible adult respiratory range:
        // 6 breaths/min -> 0.10 Hz
        // 30 breaths/min -> 0.50 Hz
        private const val MIN_RESP_HZ = 0.10
        private const val MAX_RESP_HZ = 0.50

        private const val MIN_SAMPLES = 300

        // Moving-average window used to extract
        // slow respiratory baseline from PPG.
        private const val BASELINE_WINDOW = 30

        // Minimum spectral power required relative
        // to total respiratory-band power.
        private const val MIN_CONFIDENCE = 0.20
    }

    data class Result(
        val breathsPerMinute: Double,
        val frequencyHz: Double,
        val confidence: Double
    )

    fun calculate(
        signal: List<PPGSample>
    ): Result? {

        if (signal.size < MIN_SAMPLES)
            return null

        val sorted =
            signal.sortedBy { it.timestamp }

        /*
         * -----------------------------------------
         * 1. Extract slow baseline / RIIV signal
         * -----------------------------------------
         */

        val baseline =
            mutableListOf<Double>()

        for (i in sorted.indices) {

            val start =
                maxOf(
                    0,
                    i - BASELINE_WINDOW + 1
                )

            val average =
                sorted
                    .subList(start, i + 1)
                    .map { it.raw }
                    .average()

            baseline += average
        }

        /*
         * -----------------------------------------
         * 2. Remove DC component
         * -----------------------------------------
         */

        val mean =
            baseline.average()

        val respiratorySignal =
            baseline.map {
                it - mean
            }

        /*
         * -----------------------------------------
         * 3. Estimate sampling frequency
         * -----------------------------------------
         */

        val durationMillis =
            sorted.last().timestamp -
                    sorted.first().timestamp

        if (durationMillis <= 0)
            return null

        val sampleRate =
            (sorted.size - 1) /
                    (durationMillis / 1000.0)

        if (!sampleRate.isFinite() ||
            sampleRate <= 0.0
        ) {
            return null
        }

        /*
         * -----------------------------------------
         * 4. Find strongest respiratory frequency
         * -----------------------------------------
         */

        val frequencyStep =
            1.0 /
                    (durationMillis / 1000.0)

        var bestFrequency = 0.0
        var bestPower = 0.0
        var totalPower = 0.0

        var frequency =
            MIN_RESP_HZ

        while (frequency <= MAX_RESP_HZ) {

            var real = 0.0
            var imag = 0.0

            for (i in respiratorySignal.indices) {

                val t =
                    i / sampleRate

                val angle =
                    2.0 *
                            Math.PI *
                            frequency *
                            t

                real +=
                    respiratorySignal[i] *
                            cos(angle)

                imag +=
                    respiratorySignal[i] *
                            sin(angle)
            }

            val power =
                real * real +
                        imag * imag

            totalPower += power

            if (power > bestPower) {

                bestPower = power

                bestFrequency =
                    frequency
            }

            frequency +=
                maxOf(
                    frequencyStep,
                    0.005
                )
        }

        if (bestFrequency <= 0.0 ||
            totalPower <= 0.0
        ) {
            return null
        }

        /*
         * -----------------------------------------
         * 5. Spectral confidence
         * -----------------------------------------
         */

        val confidence =
            bestPower /
                    totalPower

        if (confidence < MIN_CONFIDENCE)
            return null

        /*
         * -----------------------------------------
         * 6. Convert Hz -> breaths/min
         * -----------------------------------------
         */

        val breathsPerMinute =
            bestFrequency * 60.0

        return Result(
            breathsPerMinute =
                breathsPerMinute,

            frequencyHz =
                bestFrequency,

            confidence =
                confidence
        )
    }
}