package io.github.srikantakumar87.biopilot.feature.food

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun FoodCameraScreen(
    viewModel: FoodTrackerViewModel,
    modifier: Modifier = Modifier
) {

    val context =
        LocalContext.current

    val lifecycleOwner =
        LocalLifecycleOwner.current

    /*
     * --------------------------------
     * Observe ViewModel state
     * --------------------------------
     */

    val uiState by
    viewModel.uiState
        .collectAsStateWithLifecycle()

    /*
     * --------------------------------
     * Camera permission
     * --------------------------------
     */

    var hasCameraPermission by remember {

        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher =
        rememberLauncherForActivityResult(

            ActivityResultContracts.RequestPermission()

        ) { granted ->

            hasCameraPermission =
                granted
        }

    /*
     * --------------------------------
     * Captured bitmap
     * --------------------------------
     */

    var capturedBitmap by remember {

        mutableStateOf<Bitmap?>(
            null
        )
    }

    /*
     * --------------------------------
     * Camera controller
     * --------------------------------
     */

    val cameraController =
        remember(
            context,
            lifecycleOwner
        ) {

            FoodCameraController(

                context =
                    context,

                lifecycleOwner =
                    lifecycleOwner
            )
        }

    /*
     * --------------------------------
     * Release camera
     * --------------------------------
     */

    DisposableEffect(
        cameraController
    ) {

        onDispose {

            cameraController.release()
        }
    }

    /*
     * --------------------------------
     * Request permission
     * --------------------------------
     */

    LaunchedEffect(
        Unit
    ) {

        if (
            !hasCameraPermission
        ) {

            permissionLauncher.launch(
                Manifest.permission.CAMERA
            )
        }
    }

    Box(
        modifier =
            modifier
                .fillMaxSize()
    ) {

        /*
         * =================================
         * Permission screen
         * =================================
         */

        if (
            !hasCameraPermission
        ) {

            Column(

                modifier =
                    Modifier
                        .fillMaxSize(),

                verticalArrangement =
                    Arrangement.Center,

                horizontalAlignment =
                    Alignment.CenterHorizontally
            ) {

                Text(
                    "Camera permission is required"
                )

                Spacer(
                    modifier =
                        Modifier.height(
                            16.dp
                        )
                )

                Button(

                    onClick = {

                        permissionLauncher.launch(
                            Manifest.permission.CAMERA
                        )
                    }
                ) {

                    Text(
                        "Allow Camera"
                    )
                }
            }

            return@Box
        }


        /*
         * =================================
         * ANALYSIS RESULT
         * =================================
         */

        if (
            uiState.isComplete &&
            uiState.foodItems.isNotEmpty()
        ) {

            FoodResultContent(

                uiState =
                    uiState,

                onScanAgain = {

                    capturedBitmap =
                        null

                    viewModel.retakePhoto()
                }
            )

            return@Box
        }


        /*
         * =================================
         * CAPTURED PHOTO / CAMERA
         * =================================
         */

        if (
            capturedBitmap == null
        ) {

            /*
             * -----------------------------
             * Live camera
             * -----------------------------
             */

            AndroidView(

                modifier =
                    Modifier.fillMaxSize(),

                factory = {

                    PreviewView(
                        context
                    ).apply {

                        scaleType =
                            PreviewView
                                .ScaleType
                                .FILL_CENTER

                        cameraController
                            .startCamera(

                                previewView =
                                    this,

                                onImageAvailable = {
                                        image ->

                                    /*
                                     * ImageAnalysis
                                     * isn't required
                                     * for still capture.
                                     */
                                }
                            )
                    }
                }
            )


            /*
             * -----------------------------
             * Capture button
             * -----------------------------
             */

            Column(

                modifier =
                    Modifier
                        .align(
                            Alignment.BottomCenter
                        )
                        .fillMaxWidth()
                        .background(
                            Color.Black.copy(
                                alpha = 0.45f
                            )
                        )
                        .padding(
                            24.dp
                        ),

                horizontalAlignment =
                    Alignment.CenterHorizontally
            ) {

                Text(

                    text =
                        "Point the camera at your food",

                    color =
                        Color.White
                )

                Spacer(
                    modifier =
                        Modifier.height(
                            16.dp
                        )
                )

                Button(

                    modifier =
                        Modifier.fillMaxWidth(),

                    onClick = {

                        cameraController
                            .captureFood(

                                onSuccess = {
                                        bitmap ->

                                    capturedBitmap =
                                        bitmap
                                },

                                onError = {
                                        exception ->

                                    exception
                                        .printStackTrace()
                                }
                            )
                    }
                ) {

                    Text(
                        "Capture Food"
                    )
                }
            }

        } else {

            /*
             * =================================
             * CAPTURED PHOTO
             * =================================
             */

            val bitmap =
                capturedBitmap

            if (
                bitmap != null
            ) {

                Image(

                    bitmap =
                        bitmap
                            .asImageBitmap(),

                    contentDescription =
                        "Captured food",

                    modifier =
                        Modifier.fillMaxSize(),

                    contentScale =
                        ContentScale.Crop
                )
            }


            /*
             * -----------------------------
             * Captured photo controls
             * -----------------------------
             */

            Column(

                modifier =
                    Modifier
                        .align(
                            Alignment.BottomCenter
                        )
                        .fillMaxWidth()
                        .background(
                            Color.Black.copy(
                                alpha = 0.55f
                            )
                        )
                        .padding(
                            24.dp
                        ),

                horizontalAlignment =
                    Alignment.CenterHorizontally
            ) {

                /*
                 * Analyze Food
                 */

                Button(

                    modifier =
                        Modifier.fillMaxWidth(),

                    enabled =
                        !uiState.isAnalyzing,

                    onClick = {

                        val bitmapToAnalyze =
                            capturedBitmap

                        if (
                            bitmapToAnalyze != null
                        ) {

                            viewModel
                                .onFoodImageCaptured(
                                    bitmapToAnalyze
                                )

                            viewModel
                                .startAnalysis()
                        }
                    }
                ) {

                    Text(
                        "Analyze Food"
                    )
                }


                /*
                 * Retake
                 */

                Button(

                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(
                                top = 12.dp
                            ),

                    enabled =
                        !uiState.isAnalyzing,

                    onClick = {

                        capturedBitmap =
                            null

                        viewModel
                            .retakePhoto()
                    }
                ) {

                    Text(
                        "Retake Photo"
                    )
                }
            }
        }


        /*
         * =================================
         * ANALYZING OVERLAY
         * =================================
         */

        if (
            uiState.isAnalyzing
        ) {

            Box(

                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(
                            Color.Black.copy(
                                alpha = 0.55f
                            )
                        ),

                contentAlignment =
                    Alignment.Center
            ) {

                Column(

                    horizontalAlignment =
                        Alignment.CenterHorizontally
                ) {

                    CircularProgressIndicator()

                    Spacer(
                        modifier =
                            Modifier.height(
                                16.dp
                            )
                    )

                    Text(

                        text =
                            "Analyzing food...",

                        color =
                            Color.White
                    )
                }
            }
        }
    }
}


/*
 * ====================================
 * Food result
 * ====================================
 */

@Composable
private fun FoodResultContent(

    uiState: FoodTrackerUiState,

    onScanAgain: () -> Unit
) {

    val foodItem =
        uiState.foodItems.first()

    val food =
        foodItem.detectedFood

    val nutrition =
        foodItem.nutrition

    Column(

        modifier =
            Modifier
                .fillMaxSize()
                .padding(
                    20.dp
                )
                .verticalScroll(
                    androidx.compose.foundation
                        .rememberScrollState()
                )
    ) {

        Text(

            text =
                "Food Analysis",

            style =
                MaterialTheme
                    .typography
                    .headlineMedium
        )

        Spacer(
            modifier =
                Modifier.height(
                    20.dp
                )
        )

        Card(
            modifier =
                Modifier.fillMaxWidth()
        ) {

            Column(

                modifier =
                    Modifier.padding(
                        20.dp
                    )
            ) {

                Text(

                    text =
                        food.name,

                    style =
                        MaterialTheme
                            .typography
                            .headlineSmall
                )

                Spacer(
                    modifier =
                        Modifier.height(
                            8.dp
                        )
                )

                Text(

                    text =
                        "Confidence: %.1f%%"
                            .format(
                                food.confidence * 100
                            )
                )

                uiState
                    .estimatedWeightG
                    ?.let {
                            weight ->

                        Spacer(
                            modifier =
                                Modifier.height(
                                    4.dp
                                )
                        )

                        Text(

                            text =
                                "Estimated portion: %.0f g"
                                    .format(
                                        weight
                                    )
                        )
                    }
            }
        }

        Spacer(
            modifier =
                Modifier.height(
                    16.dp
                )
        )

        Card(
            modifier =
                Modifier.fillMaxWidth()
        ) {

            Column(

                modifier =
                    Modifier.padding(
                        20.dp
                    )
            ) {

                Text(

                    text =
                        "Nutrition",

                    style =
                        MaterialTheme
                            .typography
                            .titleLarge
                )

                Spacer(
                    modifier =
                        Modifier.height(
                            12.dp
                        )
                )

                Text(
                    "Calories: %.0f kcal"
                        .format(
                            nutrition.calories
                        )
                )

                Text(
                    "Protein: %.1f g"
                        .format(
                            nutrition.protein
                        )
                )

                Text(
                    "Carbohydrates: %.1f g"
                        .format(
                            nutrition.carbohydrates
                        )
                )

                Text(
                    "Fat: %.1f g"
                        .format(
                            nutrition.fat
                        )
                )

                Text(
                    "Fiber: %.1f g"
                        .format(
                            nutrition.fiber
                        )
                )
            }
        }

        /*
         * AI candidates
         */

        if (
            uiState.candidates.isNotEmpty()
        ) {

            Spacer(
                modifier =
                    Modifier.height(
                        16.dp
                    )
            )

            Card(
                modifier =
                    Modifier.fillMaxWidth()
            ) {

                Column(

                    modifier =
                        Modifier.padding(
                            20.dp
                        )
                ) {

                    Text(

                        text =
                            "Other AI Predictions",

                        style =
                            MaterialTheme
                                .typography
                                .titleLarge
                    )

                    Spacer(
                        modifier =
                            Modifier.height(
                                12.dp
                            )
                    )

                    uiState
                        .candidates
                        .forEachIndexed {
                                index,
                                candidate ->

                            Text(

                                text =
                                    "${index + 1}. " +
                                            candidate.food_name +
                                            " — " +
                                            "%.2f%%"
                                                .format(
                                                    candidate.confidence *
                                                            100
                                                )
                            )

                            Spacer(
                                modifier =
                                    Modifier.height(
                                        4.dp
                                    )
                            )
                        }
                }
            }
        }

        Spacer(
            modifier =
                Modifier.height(
                    24.dp
                )
        )

        Button(

            modifier =
                Modifier.fillMaxWidth(),

            onClick =
                onScanAgain
        ) {

            Text(
                "Scan Another Food"
            )
        }
    }
}