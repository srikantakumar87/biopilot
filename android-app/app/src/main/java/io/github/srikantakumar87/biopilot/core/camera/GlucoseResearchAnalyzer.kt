package io.github.srikantakumar87.biopilot.core.camera

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Experimental camera-based glucose research feature extractor.
 *
 * IMPORTANT:
 * This class DOES NOT measure or clinically estimate blood glucose.
 * It extracts optical/PPG features that can later be correlated with
 * a paired reference glucose measurement for research/ML.
 *
 * Intended input:
 * - Finger covering camera + flash
 * - One RGB sample per camera frame
 * - Timestamp in milliseconds
 *
 * The analyzer deliberately has no Android CameraX dependency so it can
 * be unit-tested independently and fed from the existing camera pipeline.
 *
 * Research window:
 * - 600 samples
 * - approximately 20 seconds at 30 FPS
 *
 * The longer window is intentional because the respiratory research
 * pipeline requires at least 15 seconds of signal.
 */
class GlucoseResearchAnalyzer {

    companion object {

        /*
         * Approximately 20 seconds at ~30 FPS.
         *
         * This is intentionally larger than the previous 300-sample
         * (~10 second) window so the research recording has enough
         * temporal information for respiratory analysis.
         */
        private const val DEFAULT_WINDOW_SIZE = 600

        /*
         * Do not generate an optical research feature snapshot until
         * the full research window is available.
         */
        private const val MIN_SAMPLES = 600

        private const val EPSILON = 1e-9
    }

    data class RgbSample(
        val timestampMs: Long,
        val red: Double,
        val green: Double,
        val blue: Double
    )

    data class GlucoseResearchFeatures(
        val sampleCount: Int,
        val durationMs: Long,

        // DC components
        val redDc: Double?,
        val greenDc: Double?,
        val blueDc: Double?,

        // AC/RMS components
        val redAcRms: Double?,
        val greenAcRms: Double?,
        val blueAcRms: Double?,

        // AC/DC normalized optical features
        val redAcDc: Double?,
        val greenAcDc: Double?,
        val blueAcDc: Double?,

        // Channel ratios
        val redGreenRatio: Double?,
        val redBlueRatio: Double?,
        val greenBlueRatio: Double?,

        // PPG-oriented normalized features
        val redPpgAmplitude: Double?,
        val greenPpgAmplitude: Double?,
        val bluePpgAmplitude: Double?,

        // Simple waveform quality indicators
        val redSignalQuality: Double?,
        val greenSignalQuality: Double?,
        val blueSignalQuality: Double?,

        // Cross-channel features
        val rgAcCorrelation: Double?,
        val rbAcCorrelation: Double?,
        val gbAcCorrelation: Double?,

        // Sampling information
        val samplingRateHz: Double?,

        /**
         * Optional paired reference glucose value.
         *
         * This should only be populated when a researcher intentionally
         * pairs this optical recording with a reference measurement.
         */
        val referenceGlucoseMgDl: Double? = null
    )

    private val samples =
        ArrayDeque<RgbSample>()

    /**
     * Add one camera RGB sample.
     */
    fun addSample(
        timestampMs: Long,
        red: Double,
        green: Double,
        blue: Double
    ) {

        if (!timestampMs.isFiniteLong()) {
            return
        }

        val r =
            red.coerceAtLeast(0.0)

        val g =
            green.coerceAtLeast(0.0)

        val b =
            blue.coerceAtLeast(0.0)

        samples.addLast(
            RgbSample(
                timestampMs = timestampMs,
                red = r,
                green = g,
                blue = b
            )
        )

        /*
         * Keep the latest 600 RGB samples.
         *
         * At approximately 30 FPS this corresponds to about
         * 20 seconds of optical data.
         */
        while (
            samples.size >
            DEFAULT_WINDOW_SIZE
        ) {
            samples.removeFirst()
        }
    }

    /**
     * Add a complete sample object.
     */
    fun addSample(
        sample: RgbSample
    ) {

        addSample(
            timestampMs =
                sample.timestampMs,

            red =
                sample.red,

            green =
                sample.green,

            blue =
                sample.blue
        )
    }

    /**
     * Calculate research features from the current rolling window.
     *
     * Returns null until the complete 600-sample research window
     * has been collected.
     */
    fun calculateFeatures(
        referenceGlucoseMgDl: Double? = null
    ): GlucoseResearchFeatures? {

        /*
         * Require the full research window.
         */
        if (
            samples.size <
            MIN_SAMPLES
        ) {
            return null
        }

        val data =
            samples.toList()

        val timestamps =
            data.map {
                it.timestampMs
            }

        val red =
            data.map {
                it.red
            }

        val green =
            data.map {
                it.green
            }

        val blue =
            data.map {
                it.blue
            }

        /*
         * ---------------------------------------------------------
         * DC components
         * ---------------------------------------------------------
         */

        val redDc =
            mean(red)

        val greenDc =
            mean(green)

        val blueDc =
            mean(blue)

        /*
         * ---------------------------------------------------------
         * AC components
         * ---------------------------------------------------------
         */

        val redAc =
            detrended(red)

        val greenAc =
            detrended(green)

        val blueAc =
            detrended(blue)

        /*
         * ---------------------------------------------------------
         * AC RMS
         * ---------------------------------------------------------
         */

        val redAcRms =
            rms(redAc)

        val greenAcRms =
            rms(greenAc)

        val blueAcRms =
            rms(blueAc)

        /*
         * ---------------------------------------------------------
         * Duration
         * ---------------------------------------------------------
         */

        val durationMs =
            max(
                0L,
                timestamps.last() -
                        timestamps.first()
            )

        /*
         * ---------------------------------------------------------
         * Sampling rate
         *
         * Calculated from timestamps rather than assuming 30 FPS.
         * ---------------------------------------------------------
         */

        val samplingRateHz =
            if (
                durationMs > 0L
            ) {

                (data.size - 1) *
                        1000.0 /
                        durationMs

            } else {

                null
            }

        /*
         * ---------------------------------------------------------
         * Research feature set
         * ---------------------------------------------------------
         */

        return GlucoseResearchFeatures(

            sampleCount =
                data.size,

            durationMs =
                durationMs,

            // -----------------------------------------------------
            // DC
            // -----------------------------------------------------

            redDc =
                redDc,

            greenDc =
                greenDc,

            blueDc =
                blueDc,

            // -----------------------------------------------------
            // AC RMS
            // -----------------------------------------------------

            redAcRms =
                redAcRms,

            greenAcRms =
                greenAcRms,

            blueAcRms =
                blueAcRms,

            // -----------------------------------------------------
            // AC/DC
            // -----------------------------------------------------

            redAcDc =
                safeDivide(
                    redAcRms,
                    redDc
                ),

            greenAcDc =
                safeDivide(
                    greenAcRms,
                    greenDc
                ),

            blueAcDc =
                safeDivide(
                    blueAcRms,
                    blueDc
                ),

            // -----------------------------------------------------
            // Channel ratios
            // -----------------------------------------------------

            redGreenRatio =
                safeDivide(
                    redDc,
                    greenDc
                ),

            redBlueRatio =
                safeDivide(
                    redDc,
                    blueDc
                ),

            greenBlueRatio =
                safeDivide(
                    greenDc,
                    blueDc
                ),

            // -----------------------------------------------------
            // PPG amplitude
            // -----------------------------------------------------

            redPpgAmplitude =
                peakToPeak(
                    redAc
                ),

            greenPpgAmplitude =
                peakToPeak(
                    greenAc
                ),

            bluePpgAmplitude =
                peakToPeak(
                    blueAc
                ),

            // -----------------------------------------------------
            // Signal quality
            // -----------------------------------------------------

            redSignalQuality =
                signalQuality(
                    redAc
                ),

            greenSignalQuality =
                signalQuality(
                    greenAc
                ),

            blueSignalQuality =
                signalQuality(
                    blueAc
                ),

            // -----------------------------------------------------
            // Cross-channel correlations
            // -----------------------------------------------------

            rgAcCorrelation =
                correlation(
                    redAc,
                    greenAc
                ),

            rbAcCorrelation =
                correlation(
                    redAc,
                    blueAc
                ),

            gbAcCorrelation =
                correlation(
                    greenAc,
                    blueAc
                ),

            // -----------------------------------------------------
            // Sampling
            // -----------------------------------------------------

            samplingRateHz =
                samplingRateHz,

            // -----------------------------------------------------
            // Reference glucose
            // -----------------------------------------------------

            referenceGlucoseMgDl =
                referenceGlucoseMgDl
        )
    }

    /**
     * Return the current raw RGB research window.
     */
    fun getSamples():
            List<RgbSample> {

        return samples.toList()
    }

    /**
     * Number of samples currently retained.
     */
    fun sampleCount(): Int {

        return samples.size
    }

    /**
     * Remove all samples.
     */
    fun clear() {

        samples.clear()
    }

    // =============================================================
    // Internal calculations
    // =============================================================

    private fun detrended(
        values: List<Double>
    ): List<Double> {

        val average =
            mean(values)

        return values.map {
            it - average
        }
    }

    private fun mean(
        values: List<Double>
    ): Double {

        if (
            values.isEmpty()
        ) {
            return 0.0
        }

        return values.sum() /
                values.size
    }

    private fun rms(
        values: List<Double>
    ): Double {

        if (
            values.isEmpty()
        ) {
            return 0.0
        }

        val sumSquares =
            values.sumOf {
                it * it
            }

        return sqrt(
            sumSquares /
                    values.size
        )
    }

    private fun peakToPeak(
        values: List<Double>
    ): Double? {

        if (
            values.isEmpty()
        ) {
            return null
        }

        return (
                values.maxOrNull()!! -
                        values.minOrNull()!!
                )
    }

    /**
     * Simple research-only waveform quality metric.
     *
     * It is NOT a validated clinical signal-quality index.
     *
     * Approximate range: 0..1.
     */
    private fun signalQuality(
        ac: List<Double>
    ): Double? {

        if (
            ac.size < 2
        ) {
            return null
        }

        val rmsValue =
            rms(ac)

        val meanAbs =
            ac.sumOf {
                abs(it)
            } /
                    ac.size

        if (
            rmsValue <
            EPSILON
        ) {
            return 0.0
        }

        val ratio =
            meanAbs /
                    rmsValue

        return ratio.coerceIn(
            0.0,
            1.0
        )
    }

    private fun correlation(
        a: List<Double>,
        b: List<Double>
    ): Double? {

        if (
            a.size != b.size ||
            a.size < 2
        ) {
            return null
        }

        val meanA =
            mean(a)

        val meanB =
            mean(b)

        var numerator =
            0.0

        var sumA =
            0.0

        var sumB =
            0.0

        for (
        i in a.indices
        ) {

            val da =
                a[i] -
                        meanA

            val db =
                b[i] -
                        meanB

            numerator +=
                da * db

            sumA +=
                da * da

            sumB +=
                db * db
        }

        val denominator =
            sqrt(
                sumA *
                        sumB
            )

        if (
            denominator <
            EPSILON
        ) {
            return null
        }

        return (
                numerator /
                        denominator
                ).coerceIn(
                -1.0,
                1.0
            )
    }

    private fun safeDivide(
        numerator: Double?,
        denominator: Double?
    ): Double? {

        if (
            numerator == null ||
            denominator == null ||
            !numerator.isFinite() ||
            !denominator.isFinite() ||
            abs(denominator) <
            EPSILON
        ) {
            return null
        }

        return numerator /
                denominator
    }

    private fun Long.isFiniteLong(): Boolean {

        /*
         * Long is always finite.
         *
         * Kept as a helper so the timestamp validation remains
         * explicit at the input boundary.
         */
        return true
    }
}