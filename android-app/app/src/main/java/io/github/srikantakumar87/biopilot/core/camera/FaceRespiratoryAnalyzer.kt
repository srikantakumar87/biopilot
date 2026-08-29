package io.github.srikantakumar87.biopilot.core.camera

import android.graphics.Bitmap
import android.graphics.Rect

/**
 * Experimental face-based respiratory signal extractor.
 *
 * A forehead / upper-face ROI is extracted from the detected face.
 *
 * NOT clinically validated.
 */
class FaceRespiratoryAnalyzer {

    data class FaceRespiratorySample(

        val timestamp: Long,

        val intensity: Double,

        val red: Double,

        val green: Double,

        val blue: Double
    )

    fun analyze(
        bitmap: Bitmap,
        faceBounds: Rect
    ): FaceRespiratorySample? {

        if (
            bitmap.width <= 0 ||
            bitmap.height <= 0
        ) {
            return null
        }

        /*
         * Clamp face bounds.
         */
        val faceLeft =
            faceBounds.left.coerceIn(
                0,
                bitmap.width - 1
            )

        val faceTop =
            faceBounds.top.coerceIn(
                0,
                bitmap.height - 1
            )

        val faceRight =
            faceBounds.right.coerceIn(
                faceLeft + 1,
                bitmap.width
            )

        val faceBottom =
            faceBounds.bottom.coerceIn(
                faceTop + 1,
                bitmap.height
            )

        val faceWidth =
            faceRight - faceLeft

        val faceHeight =
            faceBottom - faceTop

        if (
            faceWidth <= 0 ||
            faceHeight <= 0
        ) {
            return null
        }

        /*
         * Forehead ROI.
         *
         * Avoid:
         * - hair at the top
         * - eyebrows
         * - eyes
         *
         * X: 25% -> 75%
         * Y: 12% -> 32%
         */
        val roiLeft =
            (
                    faceLeft +
                            faceWidth * 0.25
                    ).toInt()

        val roiRight =
            (
                    faceLeft +
                            faceWidth * 0.75
                    ).toInt()

        val roiTop =
            (
                    faceTop +
                            faceHeight * 0.12
                    ).toInt()

        val roiBottom =
            (
                    faceTop +
                            faceHeight * 0.32
                    ).toInt()

        val safeLeft =
            roiLeft.coerceIn(
                0,
                bitmap.width - 1
            )

        val safeRight =
            roiRight.coerceIn(
                safeLeft + 1,
                bitmap.width
            )

        val safeTop =
            roiTop.coerceIn(
                0,
                bitmap.height - 1
            )

        val safeBottom =
            roiBottom.coerceIn(
                safeTop + 1,
                bitmap.height
            )

        var redTotal = 0L
        var greenTotal = 0L
        var blueTotal = 0L

        var count = 0

        /*
         * Sample every second pixel.
         *
         * This reduces CPU load without significantly
         * affecting the average ROI signal.
         */
        for (
        y in safeTop until safeBottom step 2
        ) {

            for (
            x in safeLeft until safeRight step 2
            ) {

                val pixel =
                    bitmap.getPixel(
                        x,
                        y
                    )

                val red =
                    (pixel shr 16) and 0xFF

                val green =
                    (pixel shr 8) and 0xFF

                val blue =
                    pixel and 0xFF

                redTotal += red
                greenTotal += green
                blueTotal += blue

                count++
            }
        }

        if (count == 0) {
            return null
        }

        val avgRed =
            redTotal.toDouble() /
                    count.toDouble()

        val avgGreen =
            greenTotal.toDouble() /
                    count.toDouble()

        val avgBlue =
            blueTotal.toDouble() /
                    count.toDouble()

        /*
         * Green usually provides a useful optical
         * signal, but retain RGB information.
         */
        val intensity =
            avgRed * 0.15 +
                    avgGreen * 0.70 +
                    avgBlue * 0.15

        return FaceRespiratorySample(

            timestamp =
                System.currentTimeMillis(),

            intensity =
                intensity,

            red =
                avgRed,

            green =
                avgGreen,

            blue =
                avgBlue
        )
    }
}