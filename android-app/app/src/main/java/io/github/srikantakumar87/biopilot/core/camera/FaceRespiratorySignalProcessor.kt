package io.github.srikantakumar87.biopilot.core.camera

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Experimental face-based respiratory signal processor.
 *
 * Uses temporal changes in face ROI optical intensity to estimate
 * a dominant respiratory frequency.
 *
 * This is a research feature and is NOT clinically validated.
 */
class FaceRespiratorySignalProcessor {

    data class Result(

        val rateBpm: Double,

        val frequencyHz: Double,

        val confidence: Double
    )

    private data class Sample(

        val timestamp: Long,

        val intensity: Double
    )

    private val samples =
        ArrayDeque<Sample>()

    companion object {

        private const val WINDOW_MS =
            30_000L

        private const val MIN_SAMPLES =
            150

        private const val MIN_RESP_HZ =
            0.10

        private const val MAX_RESP_HZ =
            0.50

        private const val FREQUENCY_STEP =
            0.005

        private const val MIN_CONFIDENCE =
            0.10

        private const val EPSILON =
            1e-9
    }

    var lastSampleCount: Int =
        0
        private set

    var lastDurationSeconds: Double =
        0.0
        private set

    var lastSampleRate: Double =
        0.0
        private set

    var lastFrequencyHz: Double? =
        null
        private set

    var lastConfidence: Double? =
        null
        private set

    var lastStatus: String =
        "NO_DATA"
        private set

    /**
     * Add one face respiratory sample.
     */
    fun addSample(

        timestamp: Long,

        intensity: Double
    ) {

        if (
            !intensity.isFinite()
        ) {
            return
        }

        samples.addLast(

            Sample(

                timestamp =
                    timestamp,

                intensity =
                    intensity
            )
        )

        val cutoff =
            timestamp - WINDOW_MS

        while (
            samples.isNotEmpty() &&
            samples.first().timestamp < cutoff
        ) {

            samples.removeFirst()
        }
    }

    /**
     * Calculate respiratory rate from the current rolling window.
     */
    fun calculate(): Result? {

        lastSampleCount =
            samples.size

        if (
            samples.size < MIN_SAMPLES
        ) {

            lastStatus =
                "INSUFFICIENT_SAMPLES"

            return null
        }

        val data =
            samples.toList()

        val durationMs =
            data.last().timestamp -
                    data.first().timestamp

        if (
            durationMs <= 0L
        ) {

            lastStatus =
                "INVALID_TIMESTAMP"

            return null
        }

        val durationSeconds =
            durationMs / 1000.0

        val sampleRate =
            (data.size - 1) /
                    durationSeconds

        lastDurationSeconds =
            durationSeconds

        lastSampleRate =
            sampleRate

        if (
            sampleRate <= 0.0 ||
            !sampleRate.isFinite()
        ) {

            lastStatus =
                "INVALID_SAMPLE_RATE"

            return null
        }

        /*
         * Remove DC component.
         */
        val mean =
            data
                .map {
                    it.intensity
                }
                .average()

        val signal =
            data.map {

                it.intensity -
                        mean
            }

        val amplitude =
            signal.maxOrNull()!! -
                    signal.minOrNull()!!

        if (
            amplitude <= EPSILON
        ) {

            lastStatus =
                "NO_VARIATION"

            return null
        }

        /*
         * Search respiratory frequency.
         */
        var bestFrequency =
            0.0

        var bestPower =
            0.0

        var totalPower =
            0.0

        var frequency =
            MIN_RESP_HZ

        while (
            frequency <= MAX_RESP_HZ
        ) {

            var real =
                0.0

            var imaginary =
                0.0

            for (
            i in signal.indices
            ) {

                val time =
                    i / sampleRate

                val angle =
                    2.0 *
                            PI *
                            frequency *
                            time

                real +=
                    signal[i] *
                            cos(angle)

                imaginary +=
                    signal[i] *
                            sin(angle)
            }

            val power =
                (
                        real * real +
                                imaginary * imaginary
                        ) / signal.size

            totalPower +=
                power

            if (
                power > bestPower
            ) {

                bestPower =
                    power

                bestFrequency =
                    frequency
            }

            frequency +=
                FREQUENCY_STEP
        }

        if (
            bestPower <= EPSILON ||
            totalPower <= EPSILON
        ) {

            lastStatus =
                "NO_RESPIRATORY_PEAK"

            return null
        }

        val confidence =
            bestPower /
                    totalPower

        lastFrequencyHz =
            bestFrequency

        lastConfidence =
            confidence

        if (
            confidence <
            MIN_CONFIDENCE
        ) {

            lastStatus =
                "LOW_CONFIDENCE"

            return null
        }

        val rate =
            bestFrequency * 60.0

        lastStatus =
            "OK"

        return Result(

            rateBpm =
                rate,

            frequencyHz =
                bestFrequency,

            confidence =
                confidence
        )
    }

    fun clear() {

        samples.clear()

        lastSampleCount =
            0

        lastDurationSeconds =
            0.0

        lastSampleRate =
            0.0

        lastFrequencyHz =
            null

        lastConfidence =
            null

        lastStatus =
            "NO_DATA"
    }
}