package io.github.srikantakumar87.biopilot.feature.camera.glucose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.srikantakumar87.biopilot.core.camera.CameraController
import io.github.srikantakumar87.biopilot.core.camera.CameraFrameAnalyzerWithGlucoseResearch
import io.github.srikantakumar87.biopilot.feature.camera.heartrate.CameraHeartRateViewModel
import io.github.srikantakumar87.biopilot.feature.camera.heartrate.CameraPermission
import io.github.srikantakumar87.biopilot.feature.camera.heartrate.CameraPreview


@Composable
fun GlucoseResearchScreen(
    viewModel: GlucoseResearchViewModel =
        hiltViewModel()
) {


    val diagnosticMessage by
    viewModel.diagnosticMessage
        .collectAsStateWithLifecycle()

    // =========================================================
    // VIEW MODELS
    // =========================================================

    val heartRateViewModel:
            CameraHeartRateViewModel = hiltViewModel()

    // =========================================================
    // CAMERA
    // =========================================================

    val cameraController =
        remember {
            CameraController()
        }

    /*
     * One camera sample is sent to:
     *
     * 1. Glucose research analyzer
     * 2. Existing HR / HRV / respiration pipeline
     */
    val analyzer =
        remember {
            CameraFrameAnalyzerWithGlucoseResearch(

                onFeatures =
                    viewModel.featureCallback,

                onSample =
                    heartRateViewModel::onFrame
            )
        }

    // =========================================================
    // HEART RATE STATE
    // =========================================================

    val heartRateUiState by
    heartRateViewModel.uiState
        .collectAsStateWithLifecycle()

    // =========================================================
    // SYNCHRONIZE HR / HRV / RESPIRATION
    // WITH GLUCOSE RESEARCH VIEWMODEL
    // =========================================================

    LaunchedEffect(
        heartRateUiState.bpm,
        heartRateUiState.meanRR,
        heartRateUiState.meanHeartRate,
        heartRateUiState.rmssd,
        heartRateUiState.sdnn,
        heartRateUiState.pnn50,
        heartRateUiState.respiratoryRate,
        heartRateUiState.respiratoryConfidence,
        heartRateUiState.signalQuality
    ) {

        viewModel.updatePhysiology(

            heartRateBpm  =
                heartRateUiState.bpm
                    ?.toDouble()
                    ?: heartRateUiState.meanHeartRate,

            meanRR =
                heartRateUiState.meanRR,

            meanHR =
                heartRateUiState.meanHeartRate,

            rmssd =
                heartRateUiState.rmssd,

            sdnn =
                heartRateUiState.sdnn,

            pnn50 =
                heartRateUiState.pnn50,



            respiratoryRate =
                heartRateUiState.respiratoryRate,

            respiratoryConfidence =
                heartRateUiState.respiratoryConfidence,

            signalQuality =
                heartRateUiState.signalQuality.name
        )
    }

    // =========================================================
    // GLUCOSE VIEWMODEL STATE
    // =========================================================

    val sessionState by
    viewModel.sessionState
        .collectAsStateWithLifecycle()

    val sessionId by
    viewModel.sessionId
        .collectAsStateWithLifecycle()

    val sampleCount by
    viewModel.sampleCount
        .collectAsStateWithLifecycle()

    val uploadedCount by
    viewModel.uploadedCount
        .collectAsStateWithLifecycle()

    val lastUploadId by
    viewModel.lastUploadId
        .collectAsStateWithLifecycle()

    val lastError by
    viewModel.lastError
        .collectAsStateWithLifecycle()

    val referenceGlucose by
    viewModel.referenceGlucoseMgDl
        .collectAsStateWithLifecycle()

    val participant by
    viewModel.participant
        .collectAsStateWithLifecycle()

    // =========================================================
    // FORM STATE
    // =========================================================

    var name by
    remember {
        mutableStateOf("")
    }

    var gender by
    remember {
        mutableStateOf(
            GlucoseResearchViewModel.Gender.OTHER
        )
    }

    var heightText by
    remember {
        mutableStateOf("")
    }

    var weightText by
    remember {
        mutableStateOf("")
    }

    var glucoseText by
    remember {
        mutableStateOf("")
    }

    var glucoseCondition by
    remember {
        mutableStateOf(
            GlucoseResearchViewModel
                .GlucoseCondition
                .FASTING
        )
    }

    var validationError by
    remember {
        mutableStateOf<String?>(null)
    }

    // =========================================================
    // KEEP SCREEN ON
    // =========================================================

    val view =
        LocalView.current

    DisposableEffect(Unit) {

        view.keepScreenOn = true

        onDispose {

            view.keepScreenOn = false

            cameraController.stopCamera()

            viewModel.stopResearchSession()

            analyzer.reset()
        }
    }

    // =========================================================
    // SCREEN STATE
    // =========================================================

    when (sessionState) {

        // =====================================================
        // IDLE
        // =====================================================

        GlucoseResearchViewModel
            .SessionState
            .IDLE -> {

            ParticipantSetupCard(

                name =
                    name,

                onNameChange = {
                    name = it
                    validationError = null
                },

                gender =
                    gender,

                onGenderChange = {
                    gender = it
                },

                heightText =
                    heightText,

                onHeightChange = {
                    heightText = it
                    validationError = null
                },

                weightText =
                    weightText,

                onWeightChange = {
                    weightText = it
                    validationError = null
                },

                glucoseCondition =
                    glucoseCondition,

                onGlucoseConditionChange = {
                    glucoseCondition = it
                },

                glucoseText =
                    glucoseText,

                onGlucoseChange = {
                    glucoseText = it
                    validationError = null
                },

                validationError =
                    validationError,

                onStart = {

                    val cleanName =
                        name.trim()

                    val height =
                        heightText
                            .toDoubleOrNull()

                    val weight =
                        weightText
                            .toDoubleOrNull()

                    val glucose =
                        glucoseText
                            .toDoubleOrNull()

                    validationError =
                        when {

                            cleanName.isEmpty() ->
                                "Please enter participant name."

                            height == null ||
                                    height <= 0.0 ->
                                "Please enter a valid height."

                            weight == null ||
                                    weight <= 0.0 ->
                                "Please enter a valid weight."

                            glucose == null ||
                                    glucose <= 0.0 ->
                                "Please enter the glucometer reading."

                            else ->
                                null
                        }

                    if (
                        validationError == null &&
                        height != null &&
                        weight != null &&
                        glucose != null
                    ) {

                        val participantSession =
                            GlucoseResearchViewModel
                                .ParticipantSession(

                                    name =
                                        cleanName,

                                    gender =
                                        gender,

                                    heightCm =
                                        height,

                                    weightKg =
                                        weight,

                                    glucoseCondition =
                                        glucoseCondition,

                                    referenceGlucoseMgDl =
                                        glucose
                                )

                        analyzer.reset()

                        viewModel.startResearchSession(
                            participant =
                                participantSession
                        )
                    }
                }
            )
        }

        // =====================================================
        // RUNNING
        // =====================================================

        GlucoseResearchViewModel
            .SessionState
            .RUNNING -> {

            CameraPermission {

                Column(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                ) {

                    Text(
                        text =
                            "Glucose Research",

                        style =
                            MaterialTheme
                                .typography
                                .headlineMedium
                    )

                    Spacer(
                        modifier =
                            Modifier.height(4.dp)
                    )

                    Text(
                        text =
                            participant?.name
                                ?: "Participant",

                        style =
                            MaterialTheme
                                .typography
                                .bodyMedium
                    )

                    Spacer(
                        modifier =
                            Modifier.height(8.dp)
                    )

                    Box(
                        modifier =
                            Modifier
                                .weight(1f)
                                .fillMaxWidth()
                    ) {

                        CameraPreview(

                            modifier =
                                Modifier.fillMaxSize(),

                            cameraController =
                                cameraController,

                            analyzer =
                                analyzer
                        )

                        Column(
                            modifier =
                                Modifier
                                    .align(
                                        Alignment.BottomCenter
                                    )
                                    .padding(12.dp),

                            verticalArrangement =
                                Arrangement.spacedBy(8.dp)
                        ) {

                            ResearchDiagnosticsCard(
                                diagnosticMessage = diagnosticMessage,

                                respiratorySampleCount =
                                    heartRateUiState.respiratorySampleCount,

                                respiratoryDurationSeconds =
                                    heartRateUiState.respiratoryDurationSeconds,

                                respiratorySampleRate =
                                    heartRateUiState.respiratorySampleRate,

                                respiratoryFrequencyHz =
                                    heartRateUiState.respiratoryFrequencyHz,

                                respiratoryConfidence =
                                    heartRateUiState.respiratoryConfidence,

                                respiratoryStatus =
                                    heartRateUiState.respiratoryStatus,

                                modifier =
                                    Modifier.fillMaxWidth()
                            )

                            ResearchStatusCard(
                                modifier =
                                    Modifier.fillMaxWidth(),

                                sessionId =
                                    sessionId,

                                sampleCount =
                                    sampleCount,

                                uploadedCount =
                                    uploadedCount,

                                lastUploadId =
                                    lastUploadId,

                                lastError =
                                    lastError,

                                referenceGlucose =
                                    referenceGlucose,

                                participant =
                                    participant,

                                heartRate =
                                    heartRateUiState.bpm
                                        ?.toDouble()
                                        ?: heartRateUiState.meanHeartRate,

                                respiratoryRate =
                                    heartRateUiState
                                        .respiratoryRate,

                                respiratoryConfidence =
                                    heartRateUiState
                                        .respiratoryConfidence,

                                rmssd =
                                    heartRateUiState.rmssd,

                                sdnn =
                                    heartRateUiState.sdnn,

                                pnn50 =
                                    heartRateUiState.pnn50,

                                hrvReady =
                                    heartRateUiState.hrvReady,

                                hrvValidRRCount =
                                    heartRateUiState.hrvValidRRCount,

                                onStop = {

                                    viewModel
                                        .stopResearchSession()

                                    analyzer.reset()
                                }
                            )
                        }
                    }
                }
            }
        }

        // =====================================================
        // STOPPED
        // =====================================================

        GlucoseResearchViewModel
            .SessionState
            .STOPPED -> {

            ResearchCompleteCard(

                participant =
                    participant,

                sessionId =
                    sessionId,

                sampleCount =
                    sampleCount,

                uploadedCount =
                    uploadedCount,

                lastUploadId =
                    lastUploadId,

                onNewMeasurement = {

                    analyzer.reset()

                    viewModel.reset()

                    name = ""

                    heightText = ""

                    weightText = ""

                    glucoseText = ""

                    gender =
                        GlucoseResearchViewModel
                            .Gender
                            .OTHER

                    glucoseCondition =
                        GlucoseResearchViewModel
                            .GlucoseCondition
                            .FASTING

                    validationError = null
                }
            )
        }
    }
}


// =================================================================
// PARTICIPANT SETUP
// =================================================================

@Composable
private fun ParticipantSetupCard(

    name: String,

    onNameChange:
        (String) -> Unit,

    gender:
    GlucoseResearchViewModel.Gender,

    onGenderChange:
        (GlucoseResearchViewModel.Gender) -> Unit,

    heightText:
    String,

    onHeightChange:
        (String) -> Unit,

    weightText:
    String,

    onWeightChange:
        (String) -> Unit,

    glucoseCondition:
    GlucoseResearchViewModel.GlucoseCondition,

    onGlucoseConditionChange:
        (
        GlucoseResearchViewModel.GlucoseCondition
    ) -> Unit,

    glucoseText:
    String,

    onGlucoseChange:
        (String) -> Unit,

    validationError:
    String?,

    onStart:
        () -> Unit
) {

    Column(

        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(
                    rememberScrollState()
                )
                .padding(20.dp),

        verticalArrangement =
            Arrangement.spacedBy(12.dp)
    ) {

        Text(
            text =
                "Glucose Research",

            style =
                MaterialTheme
                    .typography
                    .headlineMedium
        )

        Text(
            text =
                "Participant & measurement setup",

            style =
                MaterialTheme
                    .typography
                    .bodyMedium
        )

        Spacer(
            modifier =
                Modifier.height(4.dp)
        )

        // -----------------------------------------------------
        // PARTICIPANT
        // -----------------------------------------------------

        Card(
            modifier =
                Modifier.fillMaxWidth()
        ) {

            Column(

                modifier =
                    Modifier.padding(16.dp),

                verticalArrangement =
                    Arrangement.spacedBy(10.dp)
            ) {

                Text(
                    text =
                        "Participant",

                    style =
                        MaterialTheme
                            .typography
                            .titleMedium
                )

                OutlinedTextField(

                    value =
                        name,

                    onValueChange =
                        onNameChange,

                    modifier =
                        Modifier.fillMaxWidth(),

                    label = {
                        Text("Name")
                    },

                    singleLine = true
                )

                Text(
                    text =
                        "Gender",

                    style =
                        MaterialTheme
                            .typography
                            .bodyMedium
                )

                Row(

                    modifier =
                        Modifier.fillMaxWidth(),

                    horizontalArrangement =
                        Arrangement.spacedBy(8.dp)
                ) {

                    GenderButton(
                        modifier =
                            Modifier.weight(1f),

                        text =
                            "Male",

                        selected =
                            gender ==
                                    GlucoseResearchViewModel
                                        .Gender
                                        .MALE,

                        onClick = {
                            onGenderChange(
                                GlucoseResearchViewModel
                                    .Gender
                                    .MALE
                            )
                        }
                    )

                    GenderButton(
                        modifier =
                            Modifier.weight(1f),

                        text =
                            "Female",

                        selected =
                            gender ==
                                    GlucoseResearchViewModel
                                        .Gender
                                        .FEMALE,

                        onClick = {
                            onGenderChange(
                                GlucoseResearchViewModel
                                    .Gender
                                    .FEMALE
                            )
                        }
                    )

                    GenderButton(
                        modifier =
                            Modifier.weight(1f),

                        text =
                            "Other",

                        selected =
                            gender ==
                                    GlucoseResearchViewModel
                                        .Gender
                                        .OTHER,

                        onClick = {
                            onGenderChange(
                                GlucoseResearchViewModel
                                    .Gender
                                    .OTHER
                            )
                        }
                    )
                }

                Row(

                    modifier =
                        Modifier.fillMaxWidth(),

                    horizontalArrangement =
                        Arrangement.spacedBy(8.dp)
                ) {

                    OutlinedTextField(

                        value =
                            heightText,

                        onValueChange =
                            onHeightChange,

                        modifier =
                            Modifier.weight(1f),

                        label = {
                            Text("Height (cm)")
                        },

                        singleLine = true,

                        keyboardOptions =
                            KeyboardOptions(
                                keyboardType =
                                    KeyboardType.Decimal
                            )
                    )

                    OutlinedTextField(

                        value =
                            weightText,

                        onValueChange =
                            onWeightChange,

                        modifier =
                            Modifier.weight(1f),

                        label = {
                            Text("Weight (kg)")
                        },

                        singleLine = true,

                        keyboardOptions =
                            KeyboardOptions(
                                keyboardType =
                                    KeyboardType.Decimal
                            )
                    )
                }
            }
        }

        // -----------------------------------------------------
        // GLUCOSE
        // -----------------------------------------------------

        Card(
            modifier =
                Modifier.fillMaxWidth()
        ) {

            Column(

                modifier =
                    Modifier.padding(16.dp),

                verticalArrangement =
                    Arrangement.spacedBy(10.dp)
            ) {

                Text(
                    text =
                        "Glucose Reference",

                    style =
                        MaterialTheme
                            .typography
                            .titleMedium
                )

                Text(
                    text =
                        "Enter the value measured by your glucometer.",

                    style =
                        MaterialTheme
                            .typography
                            .bodySmall
                )

                Text(
                    text =
                        "Measurement condition",

                    style =
                        MaterialTheme
                            .typography
                            .bodyMedium
                )

                ConditionButton(
                    text =
                        "Fasting",

                    selected =
                        glucoseCondition ==
                                GlucoseResearchViewModel
                                    .GlucoseCondition
                                    .FASTING,

                    onClick = {
                        onGlucoseConditionChange(
                            GlucoseResearchViewModel
                                .GlucoseCondition
                                .FASTING
                        )
                    }
                )

                ConditionButton(
                    text =
                        "Before meal",

                    selected =
                        glucoseCondition ==
                                GlucoseResearchViewModel
                                    .GlucoseCondition
                                    .PRE_MEAL,

                    onClick = {
                        onGlucoseConditionChange(
                            GlucoseResearchViewModel
                                .GlucoseCondition
                                .PRE_MEAL
                        )
                    }
                )

                ConditionButton(
                    text =
                        "After meal",

                    selected =
                        glucoseCondition ==
                                GlucoseResearchViewModel
                                    .GlucoseCondition
                                    .POST_MEAL,

                    onClick = {
                        onGlucoseConditionChange(
                            GlucoseResearchViewModel
                                .GlucoseCondition
                                .POST_MEAL
                        )
                    }
                )

                OutlinedTextField(

                    value =
                        glucoseText,

                    onValueChange =
                        onGlucoseChange,

                    modifier =
                        Modifier.fillMaxWidth(),

                    label = {
                        Text(
                            "Glucometer reading (mg/dL)"
                        )
                    },

                    placeholder = {
                        Text("Example: 96")
                    },

                    singleLine = true,

                    keyboardOptions =
                        KeyboardOptions(
                            keyboardType =
                                KeyboardType.Decimal
                        )
                )
            }
        }

        // -----------------------------------------------------
        // VALIDATION
        // -----------------------------------------------------

        if (
            validationError != null
        ) {

            Text(
                text =
                    validationError,

                color =
                    MaterialTheme
                        .colorScheme
                        .error,

                style =
                    MaterialTheme
                        .typography
                        .bodySmall
            )
        }

        // -----------------------------------------------------
        // START
        // -----------------------------------------------------

        Button(

            onClick =
                onStart,

            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(52.dp)
        ) {

            Text(
                text =
                    "START MEASUREMENT"
            )
        }

        Text(
            text =
                "Research only — the camera does not currently measure blood glucose.",

            style =
                MaterialTheme
                    .typography
                    .bodySmall
        )
    }
}


// =================================================================
// GENDER BUTTON
// =================================================================

@Composable
private fun GenderButton(

    modifier:
    Modifier = Modifier,

    text:
    String,

    selected:
    Boolean,

    onClick:
        () -> Unit
) {

    if (selected) {

        Button(

            onClick =
                onClick,

            modifier =
                modifier
        ) {

            Text(text)
        }

    } else {

        TextButton(

            onClick =
                onClick,

            modifier =
                modifier
        ) {

            Text(text)
        }
    }
}


// =================================================================
// CONDITION BUTTON
// =================================================================

@Composable
private fun ConditionButton(

    text:
    String,

    selected:
    Boolean,

    onClick:
        () -> Unit
) {

    if (selected) {

        Button(

            onClick =
                onClick,

            modifier =
                Modifier.fillMaxWidth()
        ) {

            Text(text)
        }

    } else {

        TextButton(

            onClick =
                onClick,

            modifier =
                Modifier.fillMaxWidth()
        ) {

            Text(text)
        }
    }
}


// =================================================================
// RUNNING STATUS
// =================================================================

@Composable
private fun ResearchStatusCard(

    modifier:
    Modifier,

    sessionId:
    String?,

    sampleCount:
    Int,

    uploadedCount:
    Int,

    lastUploadId:
    Long?,

    lastError:
    String?,

    referenceGlucose:
    Double?,

    participant:
    GlucoseResearchViewModel
    .ParticipantSession?,

    heartRate:
    Double?,

    respiratoryRate:
    Double?,

    respiratoryConfidence:
    Double?,

    rmssd:
    Double?,

    sdnn:
    Double?,

    pnn50:
    Double?,

    hrvReady:
    Boolean,

    hrvValidRRCount:
    Int,

    onStop:
        () -> Unit
) {

    Card(
        modifier =
            modifier.fillMaxWidth()
    ) {

        Column(
            modifier =
                Modifier.padding(16.dp)
        ) {

            Text(
                text =
                    "Research Measurement",

                style =
                    MaterialTheme
                        .typography
                        .titleMedium
            )



            Spacer(
                modifier =
                    Modifier.height(6.dp)
            )

            if (
                participant != null
            ) {

                Text(
                    text =
                        "Participant: " +
                                participant.name
                )

                Text(
                    text =
                        "Glucometer: " +
                                "%.1f".format(
                                    participant
                                        .referenceGlucoseMgDl
                                ) +
                                " mg/dL"
                )

                Text(
                    text =
                        "Condition: " +
                                participant
                                    .glucoseCondition
                                    .name
                )
            }

            Spacer(
                modifier =
                    Modifier.height(6.dp)
            )

            // -------------------------------------------------
            // PHYSIOLOGY
            // -------------------------------------------------

            Text(
                text =
                    "Live physiology",

                style =
                    MaterialTheme
                        .typography
                        .titleSmall
            )

            Text(
                text =
                    "Heart rate: " +
                            (
                                    heartRate
                                        ?.let {
                                            "%.1f BPM"
                                                .format(it)
                                        }
                                        ?: "--"
                                    )
            )

            Text(
                text =
                    "HRV: " +
                            if (hrvReady)
                                "READY"
                            else
                                "WAITING"
            )

            Text(
                text =
                    "Valid RR: $hrvValidRRCount / 20"
            )

            Text(
                text =
                    "Respiration: " +
                            (
                                    respiratoryRate
                                        ?.let {
                                            "%.1f /min"
                                                .format(it)
                                        }
                                        ?: "--"
                                    )
            )

            Text(
                text =
                    "Resp. confidence: " +
                            (
                                    respiratoryConfidence
                                        ?.let {
                                            "%.2f"
                                                .format(it)
                                        }
                                        ?: "--"
                                    )
            )

            Text(
                text =
                    "RMSSD: " +
                            (
                                    rmssd
                                        ?.let {
                                            "%.1f ms"
                                                .format(it)
                                        }
                                        ?: "--"
                                    )
            )

            Text(
                text =
                    "SDNN: " +
                            (
                                    sdnn
                                        ?.let {
                                            "%.1f ms"
                                                .format(it)
                                        }
                                        ?: "--"
                                    )
            )

            Text(
                text =
                    "pNN50: " +
                            (
                                    pnn50
                                        ?.let {
                                            "%.1f%%"
                                                .format(it)
                                        }
                                        ?: "--"
                                    )
            )

            Spacer(
                modifier =
                    Modifier.height(6.dp)
            )

            // -------------------------------------------------
            // RESEARCH STATUS
            // -------------------------------------------------

            if (
                sessionId != null
            ) {

                Text(
                    text =
                        "Session: " +
                                sessionId.take(8) +
                                "…"
                )
            }

            Text(
                text =
                    "Samples: $sampleCount"
            )

            Text(
                text =
                    "Uploaded: $uploadedCount"
            )

            if (
                lastUploadId != null
            ) {

                Text(
                    text =
                        "Last upload ID: " +
                                lastUploadId
                )
            }

            if (
                referenceGlucose != null
            ) {

                Text(
                    text =
                        "Reference: " +
                                "%.1f".format(
                                    referenceGlucose
                                ) +
                                " mg/dL"
                )
            }

            if (
                lastError != null
            ) {

                Spacer(
                    modifier =
                        Modifier.height(6.dp)
                )

                Text(
                    text =
                        "Upload error: " +
                                lastError,

                    color =
                        MaterialTheme
                            .colorScheme
                            .error,

                    style =
                        MaterialTheme
                            .typography
                            .bodySmall
                )
            }

            Spacer(
                modifier =
                    Modifier.height(10.dp)
            )

            Button(

                onClick =
                    onStop,

                modifier =
                    Modifier.fillMaxWidth()
            ) {

                Text(
                    "STOP MEASUREMENT"
                )
            }
        }
    }
}


// =================================================================
// COMPLETE
// =================================================================

@Composable
private fun ResearchCompleteCard(

    participant:
    GlucoseResearchViewModel
    .ParticipantSession?,

    sessionId:
    String?,

    sampleCount:
    Int,

    uploadedCount:
    Int,

    lastUploadId:
    Long?,

    onNewMeasurement:
        () -> Unit
) {

    Column(

        modifier =
            Modifier
                .fillMaxSize()
                .padding(20.dp),

        verticalArrangement =
            Arrangement.spacedBy(12.dp)
    ) {

        Text(
            text =
                "Measurement Complete",

            style =
                MaterialTheme
                    .typography
                    .headlineMedium
        )

        Card(
            modifier =
                Modifier.fillMaxWidth()
        ) {

            Column(

                modifier =
                    Modifier.padding(16.dp),

                verticalArrangement =
                    Arrangement.spacedBy(6.dp)
            ) {

                if (
                    participant != null
                ) {

                    Text(
                        text =
                            "Participant: " +
                                    participant.name
                    )

                    Text(
                        text =
                            "Gender: " +
                                    participant.gender.name
                    )

                    Text(
                        text =
                            "Height: " +
                                    participant.heightCm +
                                    " cm"
                    )

                    Text(
                        text =
                            "Weight: " +
                                    participant.weightKg +
                                    " kg"
                    )

                    Text(
                        text =
                            "Condition: " +
                                    participant
                                        .glucoseCondition
                                        .name
                    )

                    Text(
                        text =
                            "Glucometer: " +
                                    "%.1f".format(
                                        participant
                                            .referenceGlucoseMgDl
                                    ) +
                                    " mg/dL"
                    )
                }

                Spacer(
                    modifier =
                        Modifier.height(6.dp)
                )

                Text(
                    text =
                        "Samples: $sampleCount"
                )

                Text(
                    text =
                        "Uploaded: $uploadedCount"
                )

                if (
                    lastUploadId != null
                ) {

                    Text(
                        text =
                            "Last upload ID: " +
                                    lastUploadId
                    )
                }

                if (
                    sessionId != null
                ) {

                    Text(
                        text =
                            "Session: " +
                                    sessionId.take(8) +
                                    "…"
                    )
                }
            }
        }

        Spacer(
            modifier =
                Modifier.height(8.dp)
        )

        Button(

            onClick =
                onNewMeasurement,

            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(52.dp)
        ) {

            Text(
                "NEW MEASUREMENT"
            )
        }

        Text(
            text =
                "Research only — camera RGB features are not a glucose measurement.",

            style =
                MaterialTheme
                    .typography
                    .bodySmall
        )
    }
}