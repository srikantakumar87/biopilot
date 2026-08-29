    package io.github.srikantakumar87.biopilot.feature.food

    import androidx.camera.view.PreviewView
    import androidx.compose.foundation.Image
    import androidx.compose.foundation.background
    import androidx.compose.foundation.layout.Arrangement
    import androidx.compose.foundation.layout.Box
    import androidx.compose.foundation.layout.Column
    import androidx.compose.foundation.layout.Spacer
    import androidx.compose.foundation.layout.fillMaxSize
    import androidx.compose.foundation.layout.fillMaxWidth
    import androidx.compose.foundation.layout.height
    import androidx.compose.foundation.layout.padding
    import androidx.compose.foundation.rememberScrollState
    import androidx.compose.foundation.verticalScroll
    import androidx.compose.material3.Button
    import androidx.compose.material3.Card
    import androidx.compose.material3.CardDefaults
    import androidx.compose.material3.CircularProgressIndicator
    import androidx.compose.material3.MaterialTheme
    import androidx.compose.material3.Text
    import androidx.compose.runtime.Composable
    import androidx.compose.runtime.DisposableEffect
    import androidx.compose.runtime.getValue
    import androidx.compose.runtime.remember
    import androidx.compose.ui.Alignment
    import androidx.compose.ui.Modifier
    import androidx.compose.ui.graphics.Color
    import androidx.compose.ui.graphics.asImageBitmap
    import androidx.compose.ui.layout.ContentScale
    import androidx.compose.ui.platform.LocalContext
    import androidx.compose.ui.platform.LocalLifecycleOwner
    import androidx.compose.ui.unit.dp
    import androidx.compose.ui.viewinterop.AndroidView
    import androidx.lifecycle.compose.collectAsStateWithLifecycle
    import androidx.lifecycle.viewmodel.compose.viewModel

    @Composable
    fun FoodTrackerScreen(
        viewModel: FoodTrackerViewModel =
            viewModel()
    ) {

        val lifecycleOwner =
            LocalLifecycleOwner.current

        val uiState by
        viewModel.uiState
            .collectAsStateWithLifecycle()

        val context =
            LocalContext.current

        val previewView =
            remember {
                PreviewView(
                    context
                )
            }

        val cameraController =
            remember(
                context,
                lifecycleOwner
            ) {

                FoodCameraController(
                    context = context,
                    lifecycleOwner = lifecycleOwner
                )
            }

        DisposableEffect(
            cameraController
        ) {

            cameraController.startCamera(
                previewView = previewView,

                onImageAvailable = {
                        image ->

                    /*
                     * We are not doing continuous
                     * food analysis yet.
                     *
                     * Close every frame immediately.
                     */
                    image.close()
                }
            )

            viewModel.startCamera()

            onDispose {

                cameraController.release()
            }
        }

        Box(
            modifier =
                Modifier
                    .fillMaxSize()
        ) {

            /*
             * --------------------------------
             * Camera preview or captured image
             * --------------------------------
             */

            val capturedBitmap =
                uiState.capturedBitmap

            if (
                capturedBitmap != null
            ) {

                Image(

                    bitmap =
                        capturedBitmap
                            .asImageBitmap(),

                    contentDescription =
                        "Captured food",

                    modifier =
                        Modifier.fillMaxSize(),

                    contentScale =
                        ContentScale.Crop
                )

            } else {

                AndroidView(

                    modifier =
                        Modifier.fillMaxSize(),

                    factory = {
                        previewView
                    }
                )
            }

            /*
             * --------------------------------
             * Bottom UI
             * --------------------------------
             */

            when {

                /*
                 * -----------------------------
                 * Analysis complete
                 * -----------------------------
                 */

                uiState.isComplete &&
                        uiState.foodItems.isNotEmpty() -> {

                    FoodAnalysisResult(

                        uiState =
                            uiState,

                        onRetake = {

                            viewModel.retakePhoto()
                        },

                        modifier =
                            Modifier
                                .align(
                                    Alignment.BottomCenter
                                )
                                .fillMaxWidth()
                    )
                }

                /*
                 * -----------------------------
                 * Photo captured
                 *
                 * User can now either analyze
                 * the image or retake it.
                 * -----------------------------
                 */

                capturedBitmap != null -> {

                    FoodCapturedControls(

                        onAnalyze = {

                            viewModel.startAnalysis()
                        },

                        onRetake = {

                            viewModel.retakePhoto()
                        },

                        modifier =
                            Modifier
                                .align(
                                    Alignment.BottomCenter
                                )
                                .fillMaxWidth()
                    )
                }

                /*
                 * -----------------------------
                 * Live camera
                 * -----------------------------
                 */

                else -> {

                    FoodCaptureControls(

                        uiState =
                            uiState,

                        onCapture = {

                            cameraController.captureFood(

                                onSuccess = {
                                        bitmap ->

                                    viewModel
                                        .onFoodImageCaptured(
                                            bitmap
                                        )
                                },

                                onError = {

                                    viewModel.reset()
                                }
                            )
                        },

                        modifier =
                            Modifier
                                .align(
                                    Alignment.BottomCenter
                                )
                                .fillMaxWidth()
                    )
                }
            }

            /*
             * --------------------------------
             * Loading overlay
             * --------------------------------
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
                                    alpha = 0.45f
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
     * Captured photo controls
     * ====================================
     */

    @Composable
    private fun FoodCapturedControls(

        onAnalyze: () -> Unit,

        onRetake: () -> Unit,

        modifier: Modifier =
            Modifier
    ) {

        Card(

            modifier =
                modifier,

            colors =
                CardDefaults.cardColors(

                    containerColor =
                        MaterialTheme
                            .colorScheme
                            .surface
                )
        ) {

            Column(

                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(
                            24.dp
                        ),

                horizontalAlignment =
                    Alignment.CenterHorizontally,

                verticalArrangement =
                    Arrangement.spacedBy(
                        12.dp
                    )
            ) {

                Text(

                    text =
                        "Photo captured",

                    style =
                        MaterialTheme
                            .typography
                            .titleMedium
                )

                Button(

                    onClick =
                        onAnalyze,

                    modifier =
                        Modifier.fillMaxWidth()
                ) {

                    Text(
                        "Analyze Food"
                    )
                }

                Button(

                    onClick =
                        onRetake,

                    modifier =
                        Modifier.fillMaxWidth()
                ) {

                    Text(
                        "Retake Photo"
                    )
                }
            }
        }
    }


    /*
     * ====================================
     * Live camera controls
     * ====================================
     */

    @Composable
    private fun FoodCaptureControls(

        uiState: FoodTrackerUiState,

        onCapture: () -> Unit,

        modifier: Modifier =
            Modifier
    ) {

        Card(

            modifier =
                modifier,

            colors =
                CardDefaults.cardColors(

                    containerColor =
                        Color.Black.copy(
                            alpha = 0.70f
                        )
                )
        ) {

            Column(

                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(
                            24.dp
                        ),

                horizontalAlignment =
                    Alignment.CenterHorizontally
            ) {

                Text(

                    text =
                        when (
                            uiState.status
                        ) {

                            "READY" ->
                                "Ready to scan food"

                            "LOOK_AT_FOOD" ->
                                "Point the camera at your food"

                            "ANALYZING_FOOD" ->
                                "Analyzing food..."

                            "ANALYSIS_FAILED" ->
                                "Food analysis failed"

                            "NO_PHOTO_CAPTURED" ->
                                "No photo captured"

                            else ->
                                uiState.status
                        },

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

                    onClick =
                        onCapture,

                    enabled =
                        uiState.cameraRunning &&
                                !uiState.isAnalyzing
                ) {

                    Text(
                        text =
                            "Capture Food"
                    )
                }
            }
        }
    }


    /*
     * ====================================
     * Food analysis result
     * ====================================
     */

    @Composable
    private fun FoodAnalysisResult(

        uiState: FoodTrackerUiState,

        onRetake: () -> Unit,

        modifier: Modifier =
            Modifier
    ) {

        val foodItem =
            uiState
                .foodItems
                .first()

        val food =
            foodItem.detectedFood

        val nutrition =
            foodItem.nutrition

        Card(

            modifier =
                modifier
                    .height(
                        500.dp
                    ),

            colors =
                CardDefaults.cardColors(

                    containerColor =
                        MaterialTheme
                            .colorScheme
                            .surface
                )
        ) {

            Column(

                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(
                            20.dp
                        )
                        .verticalScroll(
                            rememberScrollState()
                        )
            ) {

                /*
                 * Food name
                 */

                Text(

                    text =
                        food.name,

                    style =
                        MaterialTheme
                            .typography
                            .headlineMedium
                )

                Spacer(
                    modifier =
                        Modifier.height(
                            8.dp
                        )
                )

                /*
                 * Confidence
                 */

                Text(

                    text =
                        "Confidence: %.1f%%"
                            .format(
                                food.confidence *
                                        100.0
                            )
                )

                Spacer(
                    modifier =
                        Modifier.height(
                            8.dp
                        )
                )

                /*
                 * Estimated portion
                 */

                uiState
                    .estimatedWeightG
                    ?.let {
                            weight ->

                        Text(

                            text =
                                "Estimated portion: %.0f g"
                                    .format(
                                        weight
                                    )
                        )
                    }

                Spacer(
                    modifier =
                        Modifier.height(
                            20.dp
                        )
                )

                /*
                 * Nutrition
                 */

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
                            8.dp
                        )
                )

                Text(

                    text =
                        "🔥 Calories: %.0f kcal"
                            .format(
                                nutrition.calories
                            )
                )

                Text(

                    text =
                        "💪 Protein: %.1f g"
                            .format(
                                nutrition.protein
                            )
                )

                Text(

                    text =
                        "🍚 Carbohydrates: %.1f g"
                            .format(
                                nutrition.carbohydrates
                            )
                )

                Text(

                    text =
                        "🥑 Fat: %.1f g"
                            .format(
                                nutrition.fat
                            )
                )

                Text(

                    text =
                        "🌿 Fiber: %.1f g"
                            .format(
                                nutrition.fiber
                            )
                )

                /*
                 * -----------------------------
                 * AI alternative predictions
                 * -----------------------------
                 */

                if (
                    uiState.candidates.isNotEmpty()
                ) {

                    Spacer(
                        modifier =
                            Modifier.height(
                                20.dp
                            )
                    )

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
                                8.dp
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
                                                            100.0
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

                /*
                 * -----------------------------
                 * Scan another food
                 * -----------------------------
                 */

                Spacer(
                    modifier =
                        Modifier.height(
                            24.dp
                        )
                )

                Button(

                    onClick =
                        onRetake,

                    modifier =
                        Modifier.fillMaxWidth()
                ) {

                    Text(
                        "Scan Another Food"
                    )
                }
            }
        }
    }