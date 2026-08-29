package io.github.srikantakumar87.biopilot.core.camera

import android.util.Log
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import io.github.srikantakumar87.biopilot.core.camera.model.PPGSample

/**
 * Experimental camera analyzer for BioPilot glucose research.
 *
 * This analyzer is intentionally separate from CameraFrameAnalyzer so the
 * existing HR / RR / HRV production pipeline is not changed.
 *
 * Pipeline:
 *
 * CameraX
 *    ↓
 * ImageProxy
 *    ↓
 * RGB ROI extraction
 *    ↓
 * GlucoseResearchAnalyzer
 *    ↓
 * optical research features
 *
 * IMPORTANT:
 * This class does NOT measure blood glucose and does NOT estimate a
 * clinical glucose value.
 */
class CameraFrameAnalyzerWithGlucoseResearch(

    private val onFeatures:
    ((GlucoseResearchAnalyzer.GlucoseResearchFeatures) -> Unit)? = null,

    private val onSample:
    ((PPGSample) -> Unit)? = null

) : ImageAnalysis.Analyzer {

    companion object {

        private const val TAG =
            "GlucoseResearch"

        private const val ROI_SIZE = 80

        /*
         * Generate a feature snapshot every N frames after the
         * rolling analyzer has enough samples.
         */
        private const val FEATURE_INTERVAL = 30
    }

    private val analyzer =
        GlucoseResearchAnalyzer()



    private var framesSinceFeatures = 0

    override fun analyze(
        image: ImageProxy
    ) {

        try {

            /*
             * This intentionally follows the same RGB extraction
             * approach used by the current CameraFrameAnalyzer.
             *
             * It assumes the ImageAnalysis output is a 4-byte-per-pixel
             * format such as RGBA_8888.
             */
            val plane =
                image.planes[0]

            val buffer =
                plane.buffer

            /*
             * Reset buffer position so the complete available plane
             * can be copied.
             */
            buffer.rewind()

            val bytes =
                ByteArray(
                    buffer.remaining()
                )

            buffer.get(bytes)

            val width =
                image.width

            val height =
                image.height

            val stride =
                plane.rowStride

            val pixelStride =
                plane.pixelStride

            /*
             * Keep the ROI inside the image even if the camera
             * resolution is smaller than the configured ROI.
             */
            val roiWidth =
                minOf(
                    ROI_SIZE,
                    width
                )

            val roiHeight =
                minOf(
                    ROI_SIZE,
                    height
                )

            if (
                roiWidth <= 0 ||
                roiHeight <= 0
            ) {
                return
            }

            val startX =
                ((width - roiWidth) / 2)
                    .coerceAtLeast(0)

            val startY =
                ((height - roiHeight) / 2)
                    .coerceAtLeast(0)

            var red = 0.0
            var green = 0.0
            var blue = 0.0

            var count = 0

            /*
             * Use pixelStride rather than hard-coding x * 4.
             *
             * For RGBA_8888 this should normally be 4.
             */
            for (
            y in startY until
                    startY + roiHeight
            ) {

                val rowStart =
                    y * stride

                for (
                x in startX until
                        startX + roiWidth
                ) {

                    val index =
                        rowStart +
                                x * pixelStride

                    if (
                        index < 0 ||
                        index + 2 >= bytes.size
                    ) {
                        continue
                    }

                    /*
                     * Match the channel ordering already used by
                     * the existing BioPilot CameraFrameAnalyzer:
                     *
                     * byte 0 -> red
                     * byte 1 -> green
                     * byte 2 -> blue
                     */
                    red +=
                        bytes[index]
                            .toInt() and 0xFF

                    green +=
                        bytes[index + 1]
                            .toInt() and 0xFF

                    blue +=
                        bytes[index + 2]
                            .toInt() and 0xFF

                    count++
                }
            }

            if (count <= 0) {
                return
            }

            val averageRed =
                red / count

            val averageGreen =
                green / count

            val averageBlue =
                blue / count

            val timestamp =
                System.currentTimeMillis()

// ---------------------------------------------------------
// Send the SAME optical sample to the existing HR pipeline
// ---------------------------------------------------------

            val ppgSample =
                PPGSample(
                    timestamp = timestamp,
                    raw = averageRed,
                    red = averageRed,
                    green = averageGreen,
                    blue = averageBlue
                )

            onSample?.invoke(
                ppgSample
            )

// ---------------------------------------------------------
// Add the SAME sample to glucose research pipeline
// ---------------------------------------------------------

            analyzer.addSample(
                timestampMs = timestamp,
                red = averageRed,
                green = averageGreen,
                blue = averageBlue
            )

            framesSinceFeatures++

            /*
             * Generate a feature snapshot periodically.
             */
            if (
                framesSinceFeatures >=
                FEATURE_INTERVAL
            ) {

                framesSinceFeatures = 0

                val features =
                    analyzer.calculateFeatures()

                if (features != null) {

                    Log.d(
                        TAG,
                        "Research features: " +
                                "samples=${features.sampleCount}, " +
                                "duration=${features.durationMs}ms, " +
                                "R_AC_DC=${features.redAcDc}, " +
                                "G_AC_DC=${features.greenAcDc}, " +
                                "B_AC_DC=${features.blueAcDc}, " +
                                "RG=${features.redGreenRatio}, " +
                                "RB=${features.redBlueRatio}, " +
                                "GB=${features.greenBlueRatio}, " +
                                "sampling=${features.samplingRateHz}Hz"
                    )

                    onFeatures?.invoke(
                        features
                    )
                }
            }

        } catch (
            exception: Exception
        ) {

            /*
             * Research analysis must never crash the CameraX pipeline.
             */
            Log.e(
                TAG,
                "Glucose research frame analysis failed",
                exception
            )

        } finally {

            /*
             * ImageProxy must always be closed.
             */
            image.close()
        }
    }

    /**
     * Clear the current research window.
     *
     * Call this when starting a new experimental recording.
     */
    fun reset() {

        analyzer.clear()

        framesSinceFeatures = 0
    }

    /**
     * Number of RGB samples currently stored.
     */
    fun sampleCount(): Int {

        return analyzer.sampleCount()
    }

    /**
     * Return the current rolling RGB research samples.
     */
    fun getSamples():
            List<GlucoseResearchAnalyzer.RgbSample> {

        return analyzer.getSamples()
    }

    /**
     * Calculate a feature snapshot immediately.
     *
     * Returns null until the analyzer has enough samples.
     */
    fun calculateFeatures():
            GlucoseResearchAnalyzer.GlucoseResearchFeatures? {

        return analyzer.calculateFeatures()
    }

    /**
     * Calculate a feature snapshot paired with a reference
     * glucose measurement.
     *
     * The reference value should come from a separate validated
     * glucose measurement and is stored only as research metadata.
     */
    fun calculateFeaturesWithReference(
        referenceGlucoseMgDl: Double
    ):
            GlucoseResearchAnalyzer.GlucoseResearchFeatures? {

        return analyzer.calculateFeatures(
            referenceGlucoseMgDl =
                referenceGlucoseMgDl
        )
    }
}