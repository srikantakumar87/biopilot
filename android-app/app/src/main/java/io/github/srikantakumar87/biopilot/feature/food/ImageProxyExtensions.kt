package io.github.srikantakumar87.biopilot.feature.food

import android.graphics.Bitmap
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.YuvImage
import androidx.camera.core.ImageProxy
import java.io.ByteArrayOutputStream

fun ImageProxy.toBitmap(): Bitmap {

    val nv21 =
        yuv420888ToNv21(
            imageProxy = this
        )

    val yuvImage =
        YuvImage(
            nv21,
            ImageFormat.NV21,
            width,
            height,
            null
        )

    val outputStream =
        ByteArrayOutputStream()

    yuvImage.compressToJpeg(

        android.graphics.Rect(
            0,
            0,
            width,
            height
        ),

        100,

        outputStream
    )

    val jpegBytes =
        outputStream.toByteArray()

    val bitmap =
        android.graphics.BitmapFactory.decodeByteArray(
            jpegBytes,
            0,
            jpegBytes.size
        )

    return bitmap
}

private fun yuv420888ToNv21(
    imageProxy: ImageProxy
): ByteArray {

    val width =
        imageProxy.width

    val height =
        imageProxy.height

    val ySize =
        width * height

    val uvSize =
        width * height / 4

    val nv21 =
        ByteArray(
            ySize + uvSize * 2
        )

    /*
     * Y plane
     */
    val yPlane =
        imageProxy.planes[0]

    val yBuffer =
        yPlane.buffer

    val yRowStride =
        yPlane.rowStride

    val yPixelStride =
        yPlane.pixelStride

    var outputIndex =
        0

    for (
    row in 0 until height
    ) {

        val rowStart =
            row * yRowStride

        for (
        column in 0 until width
        ) {

            val inputIndex =
                rowStart +
                        column * yPixelStride

            nv21[outputIndex++] =
                yBuffer.get(
                    inputIndex
                )
        }
    }

    /*
     * U and V planes.
     *
     * NV21 expects:
     *
     * VU VU VU...
     */
    val uPlane =
        imageProxy.planes[1]

    val vPlane =
        imageProxy.planes[2]

    val uBuffer =
        uPlane.buffer

    val vBuffer =
        vPlane.buffer

    val uRowStride =
        uPlane.rowStride

    val vRowStride =
        vPlane.rowStride

    val uPixelStride =
        uPlane.pixelStride

    val vPixelStride =
        vPlane.pixelStride

    for (
    row in 0 until height / 2
    ) {

        val uRowStart =
            row * uRowStride

        val vRowStart =
            row * vRowStride

        for (
        column in 0 until width / 2
        ) {

            val uIndex =
                uRowStart +
                        column * uPixelStride

            val vIndex =
                vRowStart +
                        column * vPixelStride

            nv21[outputIndex++] =
                vBuffer.get(
                    vIndex
                )

            nv21[outputIndex++] =
                uBuffer.get(
                    uIndex
                )
        }
    }

    return nv21
}