package io.github.srikantakumar87.biopilot.core.camera

import android.graphics.Bitmap
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import io.github.srikantakumar87.biopilot.core.camera.model.PPGSample

class CameraFrameAnalyzer(

    private val onSample: (PPGSample) -> Unit,

    private val onFaceRespiratorySample:
        (FaceRespiratoryAnalyzer.FaceRespiratorySample) -> Unit = {}

) : ImageAnalysis.Analyzer {

    companion object {

        private const val ROI_SIZE = 80
    }

    private val faceDetectorOptions =
        FaceDetectorOptions.Builder()
            .setPerformanceMode(
                FaceDetectorOptions.PERFORMANCE_MODE_FAST
            )
            .setLandmarkMode(
                FaceDetectorOptions.LANDMARK_MODE_NONE
            )
            .setContourMode(
                FaceDetectorOptions.CONTOUR_MODE_NONE
            )
            .setClassificationMode(
                FaceDetectorOptions.CLASSIFICATION_MODE_NONE
            )
            .build()

    private val faceDetector =
        FaceDetection.getClient(
            faceDetectorOptions
        )

    override fun analyze(
        image: ImageProxy
    ) {

        /*
         * Copy the RGBA frame immediately.
         *
         * We do this before ImageProxy is closed.
         */
        val bitmap =
            image.toBitmap()

        /*
         * Finger PPG can be processed synchronously.
         */
        processFingerPpg(
            image
        )

        /*
         * Create ML Kit image from the copied bitmap.
         *
         * This avoids keeping ImageProxy open while
         * asynchronous ML Kit processing is running.
         */
        val inputImage =
            InputImage.fromBitmap(
                bitmap,
                image.imageInfo.rotationDegrees
            )

        /*
         * ImageProxy is no longer needed.
         */
        image.close()

        /*
         * Run ML Kit face detection.
         */
        faceDetector
            .process(inputImage)
            .addOnSuccessListener { faces ->

                val face =
                    faces.maxByOrNull {
                        it.boundingBox.width() *
                                it.boundingBox.height()
                    }

                if (face == null) {
                    return@addOnSuccessListener
                }

                val sample =
                    extractFaceRespiratorySample(
                        bitmap = bitmap,
                        faceLeft =
                            face.boundingBox.left,

                        faceTop =
                            face.boundingBox.top,

                        faceRight =
                            face.boundingBox.right,

                        faceBottom =
                            face.boundingBox.bottom
                    )

                if (sample != null) {

                    onFaceRespiratorySample(
                        sample
                    )
                }
            }
    }

    /*
     * --------------------------------
     * Finger PPG
     * --------------------------------
     */
    private fun processFingerPpg(
        image: ImageProxy
    ) {

        val plane =
            image.planes[0]

        val buffer =
            plane.buffer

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

        val startX =
            ((width - ROI_SIZE) / 2)
                .coerceAtLeast(0)

        val startY =
            ((height - ROI_SIZE) / 2)
                .coerceAtLeast(0)

        val endX =
            (startX + ROI_SIZE)
                .coerceAtMost(width)

        val endY =
            (startY + ROI_SIZE)
                .coerceAtMost(height)

        var red = 0L
        var green = 0L
        var blue = 0L

        var count = 0

        for (y in startY until endY) {

            val row =
                y * stride

            for (x in startX until endX) {

                val index =
                    row + x * 4

                if (
                    index + 2 >=
                    bytes.size
                ) {
                    continue
                }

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

        if (count > 0) {

            val avgRed =
                red.toDouble() / count

            val avgGreen =
                green.toDouble() / count

            val avgBlue =
                blue.toDouble() / count

            onSample(
                PPGSample(
                    timestamp =
                        System.currentTimeMillis(),

                    raw =
                        avgRed,

                    red =
                        avgRed,

                    green =
                        avgGreen,

                    blue =
                        avgBlue
                )
            )
        }
    }

    /*
     * --------------------------------
     * Face respiratory ROI
     * --------------------------------
     *
     * Extract a region from the upper
     * part of the detected face.
     */
    private fun extractFaceRespiratorySample(

        bitmap: Bitmap,

        faceLeft: Int,
        faceTop: Int,
        faceRight: Int,
        faceBottom: Int

    ): FaceRespiratoryAnalyzer.FaceRespiratorySample? {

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
         * Forehead / upper-face ROI.
         */
        val roiLeft =
            (
                    faceLeft +
                            faceWidth * 0.20
                    ).toInt()

        val roiRight =
            (
                    faceRight -
                            faceWidth * 0.20
                    ).toInt()

        val roiTop =
            (
                    faceTop +
                            faceHeight * 0.05
                    ).toInt()

        val roiBottom =
            (
                    faceTop +
                            faceHeight * 0.30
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

        var totalRed = 0L

        var totalGreen = 0L

        var totalBlue = 0L

        var count = 0

        for (y in safeTop until safeBottom) {

            for (x in safeLeft until safeRight) {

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

                totalRed +=
                    red

                totalGreen +=
                    green

                totalBlue +=
                    blue

                count++
            }
        }

        if (count == 0) {
            return null
        }

        val avgRed =
            totalRed.toDouble() /
                    count.toDouble()

        val avgGreen =
            totalGreen.toDouble() /
                    count.toDouble()

        val avgBlue =
            totalBlue.toDouble() /
                    count.toDouble()

        val intensity =
            avgRed * 0.20 +
                    avgGreen * 0.60 +
                    avgBlue * 0.20

        return FaceRespiratoryAnalyzer.FaceRespiratorySample(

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

    fun close() {

        faceDetector.close()
    }
}