package io.github.srikantakumar87.biopilot.core.camera

import android.graphics.Bitmap
import android.graphics.Rect
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Camera analyzer for experimental face-based respiratory
 * measurement.
 *
 * Responsibilities:
 *
 * 1. Detect the largest valid face.
 * 2. Notify the UI about the face bounds.
 * 3. Detect excessive face movement.
 * 4. Debounce movement detection to avoid resets caused
 *    by normal ML Kit bounding-box jitter.
 * 5. Extract RGB values from a forehead ROI.
 * 6. Produce respiratory optical samples.
 *
 * NOT clinically validated.
 */
class FaceCameraAnalyzer(

    private val onFaceRespiratorySample:
        (FaceRespiratoryAnalyzer.FaceRespiratorySample) -> Unit,

    private val onNoFaceDetected:
        () -> Unit = {},

    private val onFaceMotionDetected:
        () -> Unit = {},

    private val onFaceDetected:
        (Rect) -> Unit = {},

    private val onError:
        (Exception) -> Unit = {}

) : ImageAnalysis.Analyzer {

    companion object {

        /*
         * Ignore very small faces.
         */
        private const val MIN_FACE_WIDTH = 120

        private const val MIN_FACE_HEIGHT = 120

        /*
         * Sample every second pixel.
         */
        private const val PIXEL_STEP = 2

        /*
         * Maximum allowed center movement
         * relative to face size.
         */
        private const val MAX_CENTER_MOVEMENT_RATIO =
            0.08

        /*
         * Maximum allowed face size change.
         */
        private const val MAX_SIZE_CHANGE_RATIO =
            0.10

        /*
         * Number of consecutive unstable frames
         * required before reporting face movement.
         *
         * This prevents one noisy ML Kit bounding-box
         * update from resetting the measurement.
         */
        private const val MOTION_DEBOUNCE_FRAMES =
            3
    }

    /*
     * Prevent multiple ML Kit operations
     * from accumulating.
     */
    private val isProcessing =
        AtomicBoolean(false)

    /*
     * Previous face position.
     */
    private var previousCenterX:
            Double? = null

    private var previousCenterY:
            Double? = null

    private var previousFaceWidth:
            Double? = null

    private var previousFaceHeight:
            Double? = null

    /*
     * Motion debounce state.
     */
    private var consecutiveMotionFrames =
        0

    /*
     * Prevent repeated movement callbacks while
     * the face continues moving.
     */
    private var motionReported =
        false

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

            .setMinFaceSize(
                0.15f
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
         * Skip frames while ML Kit is processing.
         */
        if (
            !isProcessing.compareAndSet(
                false,
                true
            )
        ) {

            image.close()

            return
        }

        try {

            /*
             * Copy frame before closing ImageProxy.
             */
            val bitmap =
                image.toBitmap()

            val rotation =
                image.imageInfo.rotationDegrees

            val inputImage =
                InputImage.fromBitmap(
                    bitmap,
                    rotation
                )

            /*
             * ImageProxy is no longer needed.
             */
            image.close()

            faceDetector
                .process(inputImage)

                .addOnSuccessListener { faces ->

                    try {

                        val face =
                            selectBestFace(
                                faces
                            )

                        if (
                            face == null
                        ) {

                            resetFaceTracking()

                            onNoFaceDetected()

                            return@addOnSuccessListener
                        }

                        val bounds =
                            Rect(
                                face.boundingBox
                            )

                        /*
                         * Notify UI so the face box
                         * can be drawn.
                         */
                        onFaceDetected(
                            Rect(bounds)
                        )

                        /*
                         * Check face stability before
                         * updating the tracking values.
                         */
                        val stable =
                            isFaceStable(
                                bounds
                            )

                        /*
                         * Always update tracking so the
                         * next frame compares against
                         * the most recent face position.
                         */
                        updateFaceTracking(
                            bounds
                        )

                        if (
                            !stable
                        ) {

                            consecutiveMotionFrames++

                            /*
                             * Only report motion after
                             * several consecutive
                             * unstable frames.
                             */
                            if (
                                consecutiveMotionFrames >=
                                MOTION_DEBOUNCE_FRAMES &&
                                !motionReported
                            ) {

                                motionReported =
                                    true

                                onFaceMotionDetected()
                            }

                            return@addOnSuccessListener
                        }

                        /*
                         * Stable frame.
                         *
                         * Clear temporary motion state.
                         */
                        consecutiveMotionFrames =
                            0

                        motionReported =
                            false

                        /*
                         * Extract respiratory signal
                         * only when face is stable.
                         */
                        val sample =
                            extractFaceRespiratorySample(

                                bitmap =
                                    bitmap,

                                faceLeft =
                                    bounds.left,

                                faceTop =
                                    bounds.top,

                                faceRight =
                                    bounds.right,

                                faceBottom =
                                    bounds.bottom
                            )

                        if (
                            sample != null
                        ) {

                            onFaceRespiratorySample(
                                sample
                            )
                        }

                    } catch (
                        exception: Exception
                    ) {

                        onError(
                            exception
                        )
                    }
                }

                .addOnFailureListener {

                    resetFaceTracking()

                    onNoFaceDetected()

                    onError(
                        it
                    )
                }

                .addOnCompleteListener {

                    isProcessing.set(
                        false
                    )
                }

        } catch (
            exception: Exception
        ) {

            image.close()

            isProcessing.set(
                false
            )

            onError(
                exception
            )
        }
    }

    /**
     * Select the largest valid face.
     */
    private fun selectBestFace(
        faces: List<Face>
    ): Face? {

        return faces

            .filter {

                val bounds =
                    it.boundingBox

                bounds.width() >=
                        MIN_FACE_WIDTH &&

                        bounds.height() >=
                        MIN_FACE_HEIGHT
            }

            .maxByOrNull {

                val bounds =
                    it.boundingBox

                bounds.width() *
                        bounds.height()
            }
    }

    /**
     * Check whether the face moved too much
     * compared with the previous detected face.
     */
    private fun isFaceStable(
        bounds: Rect
    ): Boolean {

        val previousX =
            previousCenterX

        val previousY =
            previousCenterY

        val previousWidth =
            previousFaceWidth

        val previousHeight =
            previousFaceHeight

        /*
         * First frame is considered stable.
         */
        if (
            previousX == null ||
            previousY == null ||
            previousWidth == null ||
            previousHeight == null
        ) {

            return true
        }

        val centerX =
            (
                    bounds.left +
                            bounds.right
                    ).toDouble() / 2.0

        val centerY =
            (
                    bounds.top +
                            bounds.bottom
                    ).toDouble() / 2.0

        val faceWidth =
            bounds.width().toDouble()

        val faceHeight =
            bounds.height().toDouble()

        /*
         * Calculate center movement.
         */
        val deltaX =
            centerX -
                    previousX

        val deltaY =
            centerY -
                    previousY

        val movement =
            sqrt(

                deltaX * deltaX +
                        deltaY * deltaY
            )

        /*
         * Normalize movement by face size.
         */
        val referenceSize =
            minOf(
                faceWidth,
                faceHeight
            )

        val movementRatio =
            if (
                referenceSize > 0.0
            ) {

                movement /
                        referenceSize

            } else {

                1.0
            }

        /*
         * Detect face size changes.
         */
        val widthChange =
            if (
                previousWidth > 0.0
            ) {

                abs(
                    faceWidth -
                            previousWidth
                ) /
                        previousWidth

            } else {

                1.0
            }

        val heightChange =
            if (
                previousHeight > 0.0
            ) {

                abs(
                    faceHeight -
                            previousHeight
                ) /
                        previousHeight

            } else {

                1.0
            }

        return movementRatio <=
                MAX_CENTER_MOVEMENT_RATIO &&

                widthChange <=
                MAX_SIZE_CHANGE_RATIO &&

                heightChange <=
                MAX_SIZE_CHANGE_RATIO
    }

    /**
     * Save the current face position.
     */
    private fun updateFaceTracking(
        bounds: Rect
    ) {

        previousCenterX =
            (
                    bounds.left +
                            bounds.right
                    ).toDouble() / 2.0

        previousCenterY =
            (
                    bounds.top +
                            bounds.bottom
                    ).toDouble() / 2.0

        previousFaceWidth =
            bounds.width().toDouble()

        previousFaceHeight =
            bounds.height().toDouble()
    }

    /**
     * Clear face tracking and motion state.
     */
    private fun resetFaceTracking() {

        previousCenterX =
            null

        previousCenterY =
            null

        previousFaceWidth =
            null

        previousFaceHeight =
            null

        consecutiveMotionFrames =
            0

        motionReported =
            false
    }

    /**
     * Extract RGB optical signal
     * from the forehead region.
     */
    private fun extractFaceRespiratorySample(

        bitmap: Bitmap,

        faceLeft: Int,

        faceTop: Int,

        faceRight: Int,

        faceBottom: Int

    ): FaceRespiratoryAnalyzer.FaceRespiratorySample? {

        if (
            bitmap.width <= 1 ||
            bitmap.height <= 1
        ) {

            return null
        }

        val safeFaceLeft =
            faceLeft.coerceIn(
                0,
                bitmap.width - 1
            )

        val safeFaceRight =
            faceRight.coerceIn(
                safeFaceLeft + 1,
                bitmap.width
            )

        val safeFaceTop =
            faceTop.coerceIn(
                0,
                bitmap.height - 1
            )

        val safeFaceBottom =
            faceBottom.coerceIn(
                safeFaceTop + 1,
                bitmap.height
            )

        val faceWidth =
            safeFaceRight -
                    safeFaceLeft

        val faceHeight =
            safeFaceBottom -
                    safeFaceTop

        if (
            faceWidth < MIN_FACE_WIDTH ||
            faceHeight < MIN_FACE_HEIGHT
        ) {

            return null
        }

        /*
         * Forehead ROI.
         *
         * X: 20% -> 80%
         * Y: 8%  -> 32%
         */
        val roiLeft =
            (
                    safeFaceLeft +
                            faceWidth * 0.20
                    ).toInt()

        val roiRight =
            (
                    safeFaceLeft +
                            faceWidth * 0.80
                    ).toInt()

        val roiTop =
            (
                    safeFaceTop +
                            faceHeight * 0.08
                    ).toInt()

        val roiBottom =
            (
                    safeFaceTop +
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

        var redTotal =
            0L

        var greenTotal =
            0L

        var blueTotal =
            0L

        var count =
            0

        for (
        y in safeTop until safeBottom step PIXEL_STEP
        ) {

            for (
            x in safeLeft until safeRight step PIXEL_STEP
            ) {

                val pixel =
                    bitmap.getPixel(
                        x,
                        y
                    )

                val red =
                    (pixel shr 16) and
                            0xFF

                val green =
                    (pixel shr 8) and
                            0xFF

                val blue =
                    pixel and
                            0xFF

                redTotal +=
                    red

                greenTotal +=
                    green

                blueTotal +=
                    blue

                count++
            }
        }

        if (
            count == 0
        ) {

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
         * Combined optical signal.
         */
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

        isProcessing.set(
            false
        )

        resetFaceTracking()

        faceDetector.close()
    }
}