package io.github.srikantakumar87.biopilot.feature.food

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.io.File

class FoodCameraController(
    private val context: Context,
    private val lifecycleOwner: LifecycleOwner
) {

    private var cameraProvider:
            ProcessCameraProvider? = null

    private var camera:
            Camera? = null

    private var imageCapture:
            ImageCapture? = null

    private var isCameraRunning =
        false


    fun startCamera(
        previewView: PreviewView,
        onImageAvailable: (
            androidx.camera.core.ImageProxy
        ) -> Unit
    ) {

        if (
            isCameraRunning
        ) {
            return
        }

        val cameraProviderFuture =
            ProcessCameraProvider.getInstance(
                context
            )

        cameraProviderFuture.addListener(

            {

                val provider =
                    cameraProviderFuture.get()

                cameraProvider =
                    provider

                bindCameraUseCases(
                    previewView =
                        previewView,

                    provider =
                        provider
                )
            },

            ContextCompat.getMainExecutor(
                context
            )
        )
    }


    private fun bindCameraUseCases(
        previewView: PreviewView,
        provider: ProcessCameraProvider
    ) {

        provider.unbindAll()


        /*
         * Camera preview.
         */

        val preview =
            Preview.Builder()
                .build()
                .also {

                    it.setSurfaceProvider(
                        previewView.surfaceProvider
                    )
                }


        /*
         * Still image capture.
         */

        imageCapture =
            ImageCapture.Builder()

                .setCaptureMode(
                    ImageCapture
                        .CAPTURE_MODE_MINIMIZE_LATENCY
                )

                .build()


        val cameraSelector =
            CameraSelector.DEFAULT_BACK_CAMERA


        camera =
            provider.bindToLifecycle(

                lifecycleOwner,

                cameraSelector,

                preview,

                imageCapture
            )


        isCameraRunning =
            true
    }


    /*
     * =================================
     * Capture food image
     * =================================
     */

    fun captureFood(

        onSuccess: (
            Bitmap
        ) -> Unit,

        onError: (
            Exception
        ) -> Unit
    ) {

        val capture =
            imageCapture

        if (
            capture == null
        ) {

            onError(
                IllegalStateException(
                    "Camera is not ready"
                )
            )

            return
        }


        val photoFile =
            File.createTempFile(

                "food_capture_",

                ".jpg",

                context.cacheDir
            )


        val outputOptions =
            ImageCapture.OutputFileOptions
                .Builder(
                    photoFile
                )
                .build()


        capture.takePicture(

            outputOptions,

            ContextCompat.getMainExecutor(
                context
            ),

            object :
                ImageCapture.OnImageSavedCallback {


                override fun onImageSaved(

                    outputFileResults:
                    ImageCapture.OutputFileResults
                ) {

                    try {

                        val bitmap =
                            BitmapFactory.decodeFile(
                                photoFile.absolutePath
                            )

                        if (
                            bitmap == null
                        ) {

                            onError(
                                IllegalStateException(
                                    "Failed to decode captured image"
                                )
                            )

                            return
                        }


                        onSuccess(
                            bitmap
                        )

                    } catch (
                        exception: Exception
                    ) {

                        onError(
                            exception
                        )
                    }
                }


                override fun onError(

                    exception:
                    ImageCaptureException
                ) {

                    onError(
                        exception
                    )
                }
            }
        )
    }


    fun stopCamera() {

        cameraProvider
            ?.unbindAll()

        camera =
            null

        imageCapture =
            null

        cameraProvider =
            null

        isCameraRunning =
            false
    }


    fun isRunning(): Boolean {

        return isCameraRunning
    }


    fun release() {

        stopCamera()
    }
}