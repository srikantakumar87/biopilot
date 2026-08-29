package io.github.srikantakumar87.biopilot.core.camera

import io.github.srikantakumar87.biopilot.core.camera.model.RespiratoryResult
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class CameraRespiratorySignalProcessor {

    companion object {

        private const val MIN_RESP_HZ = 0.10
        private const val MAX_RESP_HZ = 0.70

        private const val MIN_RATE_BPM = 6.0
        private const val MAX_RATE_BPM = 42.0

        private const val MIN_SAMPLES = 300

        private const val MIN_DURATION_SECONDS = 15.0

        private const val MIN_CONFIDENCE = 0.15
    }

    private val samples =
        mutableListOf<Double>()

    private val timestamps =
        mutableListOf<Long>()

    var lastStatus: String = "NO_DATA"
        private set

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

    fun addSample(

        value: Double,

        timestampMillis: Long
    ) {

        if (!value.isFinite()) {
            return
        }

        samples.add(value)

        timestamps.add(timestampMillis)

        /*
         * Keep approximately the last 60 seconds.
         */

        while (
            timestamps.isNotEmpty() &&
            timestampMillis -
            timestamps.first() > 60_000L
        ) {

            timestamps.removeAt(0)

            samples.removeAt(0)
        }

        updateDiagnostics()
    }

    fun calculate(): RespiratoryResult? {

        updateDiagnostics()

        if (
            samples.size <
            MIN_SAMPLES
        ) {

            lastStatus =
                "INSUFFICIENT_SAMPLES"

            return null
        }

        if (
            lastDurationSeconds <
            MIN_DURATION_SECONDS
        ) {

            lastStatus =
                "INSUFFICIENT_DURATION"

            return null
        }

        val sampleRate =
            lastSampleRate

        if (
            sampleRate <= 0.0 ||
            !sampleRate.isFinite()
        ) {

            lastStatus =
                "INVALID_SAMPLE_RATE"

            return null
        }

        /*
         * Copy signal.
         */

        val signal =
            samples.toMutableList()

        /*
         * Remove DC component.
         */

        val mean =
            signal.average()

        for (
        i in signal.indices
        ) {

            signal[i] -= mean
        }

        /*
         * Remove linear trend.
         */

        val first =
            signal.first()

        val last =
            signal.last()

        val slope =
            (last - first) /
                    signal.size.toDouble()

        for (
        i in signal.indices
        ) {

            signal[i] -=
                first +
                        slope * i
        }

        /*
         * Frequency search.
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
                frequencyStep
        }

        if (
            bestPower <= 0.0 ||
            totalPower <= 0.0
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

        val rateBpm =
            bestFrequency * 60.0

        if (
            rateBpm <
            MIN_RATE_BPM ||
            rateBpm >
            MAX_RATE_BPM
        ) {

            lastStatus =
                "RATE_OUT_OF_RANGE"

            return null
        }

        if (
            confidence <
            MIN_CONFIDENCE
        ) {

            lastStatus =
                "LOW_CONFIDENCE"

            return null
        }

        lastStatus =
            "OK"

        return RespiratoryResult(

            rateBpm =
                rateBpm,

            frequencyHz =
                bestFrequency,

            confidence =
                confidence,

            sampleCount =
                samples.size,

            durationSeconds =
                lastDurationSeconds
        )
    }

    private fun updateDiagnostics() {

        lastSampleCount =
            samples.size

        if (
            timestamps.size < 2
        ) {

            lastDurationSeconds =
                0.0

            lastSampleRate =
                0.0

            return
        }

        lastDurationSeconds =
            (
                    timestamps.last() -
                            timestamps.first()
                    ) / 1000.0

        if (
            lastDurationSeconds > 0.0
        ) {

            lastSampleRate =
                (
                        samples.size - 1
                        ) / lastDurationSeconds
        }
    }

    fun clear() {

        samples.clear()

        timestamps.clear()

        lastStatus =
            "NO_DATA"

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
    }
}