package io.github.srikantakumar87.biopilot.feature.food

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.camera.core.ImageProxy

class FoodImageAnalyzer(
    private val onFoodImageReady:
        (Bitmap) -> Unit
) {

    fun analyze(
        image: ImageProxy
    ) {

        try {

            val bitmap =
                image.toBitmap()

            val rotatedBitmap =
                rotateBitmap(
                    bitmap = bitmap,
                    rotationDegrees =
                        image.imageInfo.rotationDegrees
                )

            onFoodImageReady(
                rotatedBitmap
            )

        } finally {

            image.close()
        }
    }

    private fun rotateBitmap(
        bitmap: Bitmap,
        rotationDegrees: Int
    ): Bitmap {

        if (
            rotationDegrees == 0
        ) {
            return bitmap
        }

        val matrix =
            Matrix()

        matrix.postRotate(
            rotationDegrees.toFloat()
        )

        return Bitmap.createBitmap(

            bitmap,

            0,
            0,

            bitmap.width,
            bitmap.height,

            matrix,

            true
        )
    }
}