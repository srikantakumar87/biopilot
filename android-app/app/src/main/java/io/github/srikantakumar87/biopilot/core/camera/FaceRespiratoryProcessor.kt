package io.github.srikantakumar87.biopilot.core.camera

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Experimental face-based respiratory signal processor.
 *
 * Pipeline:
 *
 * 1. Collect timestamped optical samples
 * 2. Keep a rolling 60-second window
 * 3. Resample irregular camera frames to 10 Hz
 * 4. Remove DC component
 * 5. Remove linear drift
 * 6. Remove slow baseline drift
 * 7. Smooth high-frequency noise
 * 8. Estimate signal quality
 * 9. Apply Hann window
 * 10. Search respiratory frequency band
 * 11. Refine dominant frequency peak
 * 12. Reject suspicious boundary peaks
 * 13. Calculate spectral confidence
 *
 * NOT clinically validated.
 */
class FaceRespiratoryProcessor {

    data class Result(

        val respiratoryRate: Double?,

        val frequencyHz: Double?,

        val confidence: Double,

        val signalQuality: Double,

        val signalStable: Boolean,

        val durationSeconds: Double,

        val sampleRate: Double,

        val status: String
    )

    private data class Sample(

        val timestamp: Long,

        val value: Double
    )

    private data class FrequencyResult(

        val frequencyHz: Double,

        val confidence: Double
    )

    private val samples =
        mutableListOf<Sample>()

    val sampleCount: Int
        get() = samples.size

    companion object {

        /*
         * Start analysis after this duration.
         */
        private const val MIN_ANALYSIS_DURATION_SECONDS =
            30.0

        /*
         * Final measurement duration.
         */
        private const val MEASUREMENT_DURATION_SECONDS =
            60.0

        /*
         * Minimum number of original camera samples.
         */
        private const val MIN_SAMPLES =
            300

        /*
         * Fixed sample rate used after timestamp
         * based resampling.
         *
         * 10 Hz is more than sufficient for
         * respiratory frequencies up to 0.50 Hz.
         */
        private const val TARGET_SAMPLE_RATE =
            10.0

        /*
         * Respiratory frequency range.
         *
         * 0.10 Hz = 6 BPM
         * 0.50 Hz = 30 BPM
         */
        private const val MIN_RESPIRATORY_HZ =
            0.10

        private const val MAX_RESPIRATORY_HZ =
            0.50

        /*
         * Frequency search resolution.
         */
        private const val FREQUENCY_STEP =
            0.005

        /*
         * Peaks too close to the boundaries are
         * often caused by residual drift or noise.
         */
        private const val BOUNDARY_GUARD_HZ =
            0.015

        /*
         * Signal quality threshold.
         */
        private const val MIN_SIGNAL_QUALITY =
            0.20

        /*
         * Spectral confidence threshold.
         */
        private const val MIN_CONFIDENCE =
            0.15

        /*
         * Short smoothing duration.
         */
        private const val SMOOTHING_SECONDS =
            0.5

        /*
         * Slow baseline removal duration.
         */
        private const val BASELINE_WINDOW_SECONDS =
            8.0
    }

    /**
     * Add a new timestamped optical sample.
     */
    fun addSample(
        sample: FaceRespiratoryAnalyzer.FaceRespiratorySample
    ): Result {

        samples.add(

            Sample(

                timestamp =
                    sample.timestamp,

                value =
                    sample.intensity
            )
        )

        trimOldSamples()

        return analyze()
    }

    /**
     * Reset measurement.
     */
    fun reset() {

        samples.clear()
    }

    /**
     * Keep only the latest measurement window.
     */
    private fun trimOldSamples() {

        while (
            samples.size > 1
        ) {

            val durationSeconds =
                (
                        samples.last().timestamp -
                                samples.first().timestamp
                        ).toDouble() / 1000.0

            if (
                durationSeconds <=
                MEASUREMENT_DURATION_SECONDS
            ) {
                break
            }

            samples.removeAt(0)
        }
    }

    /**
     * Main analysis pipeline.
     */
    private fun analyze(): Result {

        if (
            samples.size < 2
        ) {
            return collectingResult()
        }

        val firstTimestamp =
            samples.first().timestamp

        val lastTimestamp =
            samples.last().timestamp

        val durationSeconds =
            (
                    lastTimestamp -
                            firstTimestamp
                    ).toDouble() / 1000.0

        if (
            durationSeconds <= 0.0
        ) {
            return collectingResult()
        }

        /*
         * Actual camera sample rate.
         *
         * This is retained for diagnostics/UI.
         */
        val actualSampleRate =
            (
                    samples.size - 1
                    ).toDouble() /
                    durationSeconds

        /*
         * Wait until sufficient raw camera data
         * has been collected.
         */
        if (
            samples.size < MIN_SAMPLES ||
            durationSeconds <
            MIN_ANALYSIS_DURATION_SECONDS
        ) {

            return Result(

                respiratoryRate =
                    null,

                frequencyHz =
                    null,

                confidence =
                    0.0,

                signalQuality =
                    0.0,

                signalStable =
                    false,

                durationSeconds =
                    durationSeconds,

                sampleRate =
                    actualSampleRate,

                status =
                    "COLLECTING"
            )
        }

        /*
         * --------------------------------
         * Timestamp-aware resampling
         *
         * Camera frames are not perfectly
         * evenly spaced.
         *
         * Convert the irregular samples into
         * a uniformly spaced 10 Hz signal.
         * --------------------------------
         */
        val resampledSignal =
            resampleSignal(
                samples = samples,
                targetSampleRate =
                    TARGET_SAMPLE_RATE
            )

        if (
            resampledSignal.size < 10
        ) {

            return Result(

                respiratoryRate =
                    null,

                frequencyHz =
                    null,

                confidence =
                    0.0,

                signalQuality =
                    0.0,

                signalStable =
                    false,

                durationSeconds =
                    durationSeconds,

                sampleRate =
                    actualSampleRate,

                status =
                    "INSUFFICIENT_DATA"
            )
        }

        /*
         * --------------------------------
         * Remove DC component
         * --------------------------------
         */
        val mean =
            resampledSignal.average()

        val centered =
            resampledSignal.map {

                it - mean
            }

        /*
         * --------------------------------
         * Remove linear trend
         * --------------------------------
         */
        val detrended =
            detrendSignal(
                centered
            )

        /*
         * --------------------------------
         * Remove slow baseline drift
         * --------------------------------
         */
        val baselineWindow =
            (
                    TARGET_SAMPLE_RATE *
                            BASELINE_WINDOW_SECONDS
                    )
                .roundToInt()
                .coerceAtLeast(3)

        val baselineRemoved =
            removeSlowBaseline(

                signal =
                    detrended,

                windowSize =
                    baselineWindow
            )

        /*
         * --------------------------------
         * Smooth high-frequency noise
         * --------------------------------
         */
        val smoothingWindow =
            (
                    TARGET_SAMPLE_RATE *
                            SMOOTHING_SECONDS
                    )
                .roundToInt()
                .coerceAtLeast(1)

        val filtered =
            smoothSignal(

                signal =
                    baselineRemoved,

                windowSize =
                    smoothingWindow
            )

        /*
         * --------------------------------
         * Signal quality
         * --------------------------------
         */
        val signalQuality =
            calculateSignalQuality(
                filtered
            )

        val signalStable =
            signalQuality >=
                    MIN_SIGNAL_QUALITY

        if (
            !signalStable
        ) {

            return Result(

                respiratoryRate =
                    null,

                frequencyHz =
                    null,

                confidence =
                    0.0,

                signalQuality =
                    signalQuality,

                signalStable =
                    false,

                durationSeconds =
                    durationSeconds,

                sampleRate =
                    actualSampleRate,

                status =
                    if (
                        durationSeconds >=
                        MEASUREMENT_DURATION_SECONDS
                    ) {
                        "POOR_SIGNAL"
                    } else {
                        "ANALYZING"
                    }
            )
        }

        /*
         * --------------------------------
         * Apply Hann window
         * --------------------------------
         */
        val windowedSignal =
            applyHannWindow(
                filtered
            )

        /*
         * --------------------------------
         * Find dominant respiratory frequency
         *
         * Important:
         *
         * The signal is now uniformly sampled
         * at TARGET_SAMPLE_RATE.
         * --------------------------------
         */
        val dominantResult =
            findDominantFrequency(

                signal =
                    windowedSignal,

                sampleRate =
                    TARGET_SAMPLE_RATE
            )

        if (
            dominantResult == null
        ) {

            return Result(

                respiratoryRate =
                    null,

                frequencyHz =
                    null,

                confidence =
                    0.0,

                signalQuality =
                    signalQuality,

                signalStable =
                    signalStable,

                durationSeconds =
                    durationSeconds,

                sampleRate =
                    actualSampleRate,

                status =
                    if (
                        durationSeconds >=
                        MEASUREMENT_DURATION_SECONDS
                    ) {
                        "NO_RESPIRATORY_SIGNAL"
                    } else {
                        "ANALYZING"
                    }
            )
        }

        val frequencyHz =
            dominantResult.frequencyHz

        val confidence =
            dominantResult.confidence

        val respiratoryRate =
            frequencyHz * 60.0

        /*
         * Reject suspicious boundary peaks.
         */
        val nearLowerBoundary =
            frequencyHz <
                    MIN_RESPIRATORY_HZ +
                    BOUNDARY_GUARD_HZ

        val nearUpperBoundary =
            frequencyHz >
                    MAX_RESPIRATORY_HZ -
                    BOUNDARY_GUARD_HZ

        val boundaryPeak =
            nearLowerBoundary ||
                    nearUpperBoundary

        /*
         * Do not complete before 60 seconds.
         */
        val hasEnoughDuration =
            durationSeconds >=
                    MEASUREMENT_DURATION_SECONDS

        val validMeasurement =
            hasEnoughDuration &&
                    signalStable &&
                    confidence >=
                    MIN_CONFIDENCE &&
                    !boundaryPeak

        /*
         * Show preliminary analysis while
         * collecting the full measurement.
         */
        if (
            !hasEnoughDuration
        ) {

            return Result(

                respiratoryRate =
                    respiratoryRate,

                frequencyHz =
                    frequencyHz,

                confidence =
                    confidence,

                signalQuality =
                    signalQuality,

                signalStable =
                    signalStable,

                durationSeconds =
                    durationSeconds,

                sampleRate =
                    actualSampleRate,

                status =
                    "ANALYZING"
            )
        }

        return Result(

            respiratoryRate =
                if (
                    validMeasurement
                ) {
                    respiratoryRate
                } else {
                    null
                },

            frequencyHz =
                if (
                    validMeasurement
                ) {
                    frequencyHz
                } else {
                    null
                },

            confidence =
                confidence,

            signalQuality =
                signalQuality,

            signalStable =
                signalStable,

            durationSeconds =
                durationSeconds,

            sampleRate =
                actualSampleRate,

            status =
                when {

                    boundaryPeak ->
                        "BOUNDARY_FREQUENCY"

                    !signalStable ->
                        "POOR_SIGNAL"

                    confidence <
                            MIN_CONFIDENCE ->
                        "LOW_CONFIDENCE"

                    else ->
                        "MEASUREMENT_COMPLETE"
                }
        )
    }

    /**
     * Resample irregular timestamped camera
     * samples to a fixed sample rate using
     * linear interpolation.
     */
    private fun resampleSignal(

        samples: List<Sample>,

        targetSampleRate: Double

    ): List<Double> {

        if (
            samples.size < 2 ||
            targetSampleRate <= 0.0
        ) {
            return emptyList()
        }

        val firstTimestamp =
            samples.first().timestamp

        val lastTimestamp =
            samples.last().timestamp

        val durationSeconds =
            (
                    lastTimestamp -
                            firstTimestamp
                    ).toDouble() / 1000.0

        if (
            durationSeconds <= 0.0
        ) {
            return emptyList()
        }

        val outputCount =
            floor(
                durationSeconds *
                        targetSampleRate
            )
                .toInt() + 1

        val result =
            ArrayList<Double>(
                outputCount
            )

        var sourceIndex =
            0

        for (
        outputIndex in
        0 until outputCount
        ) {

            val targetTime =
                firstTimestamp.toDouble() +
                        (
                                outputIndex.toDouble() /
                                        targetSampleRate
                                ) * 1000.0

            while (
                sourceIndex <
                samples.lastIndex - 1 &&
                samples[
                    sourceIndex + 1
                ].timestamp < targetTime
            ) {

                sourceIndex++
            }

            val left =
                samples[sourceIndex]

            val right =
                samples[
                    (
                            sourceIndex + 1
                            ).coerceAtMost(
                            samples.lastIndex
                        )
                ]

            val leftTime =
                left.timestamp.toDouble()

            val rightTime =
                right.timestamp.toDouble()

            val value =
                if (
                    rightTime <= leftTime
                ) {

                    /*
                     * Duplicate timestamps.
                     */
                    left.value

                } else {

                    val fraction =
                        (
                                targetTime -
                                        leftTime
                                ) /
                                (
                                        rightTime -
                                                leftTime
                                        )

                    left.value +
                            (
                                    right.value -
                                            left.value
                                    ) *
                            fraction.coerceIn(
                                0.0,
                                1.0
                            )
                }

            result.add(
                value
            )
        }

        return result
    }

    /**
     * Default result while collecting.
     */
    private fun collectingResult(): Result {

        return Result(

            respiratoryRate =
                null,

            frequencyHz =
                null,

            confidence =
                0.0,

            signalQuality =
                0.0,

            signalStable =
                false,

            durationSeconds =
                0.0,

            sampleRate =
                0.0,

            status =
                "COLLECTING"
        )
    }

    /**
     * Remove linear trend.
     */
    private fun detrendSignal(
        signal: List<Double>
    ): List<Double> {

        if (
            signal.size < 2
        ) {
            return signal
        }

        val n =
            signal.size

        val meanX =
            (n - 1) / 2.0

        val meanY =
            signal.average()

        var numerator =
            0.0

        var denominator =
            0.0

        for (
        index in signal.indices
        ) {

            val x =
                index.toDouble()

            numerator +=
                (x - meanX) *
                        (
                                signal[index] -
                                        meanY
                                )

            denominator +=
                (x - meanX) *
                        (x - meanX)
        }

        if (
            denominator <= 0.0
        ) {
            return signal
        }

        val slope =
            numerator /
                    denominator

        val intercept =
            meanY -
                    slope * meanX

        return signal.mapIndexed {

                index,
                value ->

            value -
                    (
                            slope *
                                    index.toDouble() +
                                    intercept
                            )
        }
    }

    /**
     * Remove slow baseline drift.
     */
    private fun removeSlowBaseline(

        signal: List<Double>,

        windowSize: Int

    ): List<Double> {

        if (
            signal.isEmpty() ||
            windowSize <= 1
        ) {
            return signal
        }

        val result =
            MutableList(
                signal.size
            ) {
                0.0
            }

        val halfWindow =
            windowSize / 2

        for (
        index in signal.indices
        ) {

            val start =
                (
                        index -
                                halfWindow
                        ).coerceAtLeast(0)

            val end =
                (
                        index +
                                halfWindow
                        ).coerceAtMost(
                        signal.lastIndex
                    )

            var sum =
                0.0

            var count =
                0

            for (
            sampleIndex in start..end
            ) {

                sum +=
                    signal[sampleIndex]

                count++
            }

            val baseline =
                sum / count

            result[index] =
                signal[index] -
                        baseline
        }

        return result
    }

    /**
     * Moving-average smoothing.
     */
    private fun smoothSignal(

        signal: List<Double>,

        windowSize: Int

    ): List<Double> {

        if (
            signal.isEmpty() ||
            windowSize <= 1
        ) {
            return signal
        }

        val result =
            MutableList(
                signal.size
            ) {
                0.0
            }

        val halfWindow =
            windowSize / 2

        for (
        index in signal.indices
        ) {

            val start =
                (
                        index -
                                halfWindow
                        ).coerceAtLeast(0)

            val end =
                (
                        index +
                                halfWindow
                        ).coerceAtMost(
                        signal.lastIndex
                    )

            var sum =
                0.0

            var count =
                0

            for (
            sampleIndex in start..end
            ) {

                sum +=
                    signal[sampleIndex]

                count++
            }

            result[index] =
                sum / count
        }

        return result
    }

    /**
     * Apply Hann window.
     */
    private fun applyHannWindow(
        signal: List<Double>
    ): List<Double> {

        if (
            signal.size < 2
        ) {
            return signal
        }

        val lastIndex =
            signal.lastIndex.toDouble()

        return signal.mapIndexed {

                index,
                value ->

            val window =
                0.5 *
                        (
                                1.0 -
                                        cos(
                                            2.0 *
                                                    PI *
                                                    index /
                                                    lastIndex
                                        )
                                )

            value * window
        }
    }

    /**
     * Estimate signal quality.
     */
    private fun calculateSignalQuality(
        signal: List<Double>
    ): Double {

        if (
            signal.size < 10
        ) {
            return 0.0
        }

        val mean =
            signal.average()

        var variance =
            0.0

        for (
        value in signal
        ) {

            val difference =
                value - mean

            variance +=
                difference *
                        difference
        }

        variance /=
            signal.size

        val standardDeviation =
            sqrt(
                variance
            )

        if (
            standardDeviation <
            0.0001
        ) {
            return 0.0
        }

        var differenceTotal =
            0.0

        for (
        index in
        1 until signal.size
        ) {

            differenceTotal +=
                abs(
                    signal[index] -
                            signal[index - 1]
                )
        }

        val averageDifference =
            differenceTotal /
                    (
                            signal.size - 1
                            )

        val noiseRatio =
            averageDifference /
                    standardDeviation

        val stability =
            exp(
                -noiseRatio
            )

        val amplitudeScore =
            (
                    standardDeviation /
                            (
                                    standardDeviation +
                                            1.0
                                    )
                    )
                .coerceIn(
                    0.0,
                    1.0
                )

        return (
                stability * 0.8 +
                        amplitudeScore * 0.2
                )
            .coerceIn(
                0.0,
                1.0
            )
    }

    /**
     * Find dominant respiratory frequency.
     */
    private fun findDominantFrequency(

        signal: List<Double>,

        sampleRate: Double

    ): FrequencyResult? {

        if (
            signal.size < 3 ||
            sampleRate <= 0.0
        ) {
            return null
        }

        val powers =
            mutableListOf<Double>()

        val frequencies =
            mutableListOf<Double>()

        var frequency =
            MIN_RESPIRATORY_HZ

        while (
            frequency <=
            MAX_RESPIRATORY_HZ +
            0.000001
        ) {

            var real =
                0.0

            var imaginary =
                0.0

            for (
            index in signal.indices
            ) {

                val time =
                    index.toDouble() /
                            sampleRate

                val angle =
                    2.0 *
                            PI *
                            frequency *
                            time

                real +=
                    signal[index] *
                            cos(angle)

                imaginary +=
                    signal[index] *
                            sin(angle)
            }

            val power =
                real * real +
                        imaginary * imaginary

            powers.add(
                power
            )

            frequencies.add(
                frequency
            )

            frequency +=
                FREQUENCY_STEP
        }

        if (
            powers.size < 3
        ) {
            return null
        }

        val bestIndex =
            powers.indices.maxByOrNull {

                powers[it]
            }
                ?: return null

        val bestPower =
            powers[bestIndex]

        if (
            bestPower <= 0.0
        ) {
            return null
        }

        /*
         * Refine the frequency estimate using
         * quadratic interpolation around the
         * strongest spectral peak.
         */
        val refinedFrequency =
            refinePeakFrequency(

                frequencies =
                    frequencies,

                powers =
                    powers,

                peakIndex =
                    bestIndex
            )

        /*
         * Background power excludes the dominant
         * peak and immediate neighbours.
         */
        val backgroundValues =
            powers.filterIndexed {

                    index,
                    _ ->

                abs(
                    index -
                            bestIndex
                ) > 1
            }

        val background =
            if (
                backgroundValues.isNotEmpty()
            ) {

                backgroundValues.average()

            } else {
                0.0
            }

        val confidence =
            if (
                background <= 0.0
            ) {

                1.0

            } else {

                val peakRatio =
                    bestPower /
                            background

                (
                        (
                                peakRatio -
                                        1.0
                                ) /
                                (
                                        peakRatio +
                                                1.0
                                        )
                        )
                    .coerceIn(
                        0.0,
                        1.0
                    )
            }

        return FrequencyResult(

            frequencyHz =
                refinedFrequency,

            confidence =
                confidence
        )
    }

    /**
     * Quadratic interpolation gives a frequency
     * estimate between the fixed search steps.
     */
    private fun refinePeakFrequency(

        frequencies: List<Double>,

        powers: List<Double>,

        peakIndex: Int

    ): Double {

        if (
            peakIndex <= 0 ||
            peakIndex >= powers.lastIndex
        ) {

            return frequencies[peakIndex]
        }

        val left =
            powers[peakIndex - 1]

        val center =
            powers[peakIndex]

        val right =
            powers[peakIndex + 1]

        val denominator =
            left -
                    2.0 * center +
                    right

        if (
            abs(denominator) <
            1e-12
        ) {

            return frequencies[peakIndex]
        }

        val offset =
            0.5 *
                    (
                            left -
                                    right
                            ) /
                    denominator

        val clampedOffset =
            offset.coerceIn(
                -1.0,
                1.0
            )

        val refined =
            frequencies[peakIndex] +
                    clampedOffset *
                    FREQUENCY_STEP

        return refined.coerceIn(
            MIN_RESPIRATORY_HZ,
            MAX_RESPIRATORY_HZ
        )
    }
}