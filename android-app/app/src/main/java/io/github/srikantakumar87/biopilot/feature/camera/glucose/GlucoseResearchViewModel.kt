package io.github.srikantakumar87.biopilot.feature.camera.glucose

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.srikantakumar87.biopilot.core.camera.GlucoseResearchAnalyzer
import io.github.srikantakumar87.biopilot.core.network.GlucoseResearchRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.util.UUID
import javax.inject.Inject

/**
 * Controls an experimental camera-based glucose research session.
 *
 * The camera collects optical research features.
 *
 * The glucometer value is the independent reference measurement.
 *
 * Heart rate / HRV / respiratory measurements are collected from
 * the same camera session and attached to the optical feature window.
 *
 * IMPORTANT:
 * No camera-derived glucose value is calculated here.
 */
@HiltViewModel
class GlucoseResearchViewModel @Inject constructor(
    private val repository: GlucoseResearchRepository
) : ViewModel() {

    // ---------------------------------------------------------
    // Session state
    // ---------------------------------------------------------

    enum class SessionState {
        IDLE,
        RUNNING,
        STOPPED
    }

    // ---------------------------------------------------------
    // Participant information
    // ---------------------------------------------------------

    enum class Gender {
        MALE,
        FEMALE,
        OTHER
    }

    enum class GlucoseCondition {
        FASTING,
        PRE_MEAL,
        POST_MEAL
    }

    data class ParticipantSession(
        val name: String,
        val gender: Gender,
        val heightCm: Double,
        val weightKg: Double,
        val glucoseCondition: GlucoseCondition,
        val referenceGlucoseMgDl: Double
    )

    // ---------------------------------------------------------
    // Physiology
    // ---------------------------------------------------------

    data class PhysiologySnapshot(
        val heartRateBpm: Double? = null,
        val meanRR: Double? = null,
        val meanHR: Double? = null,
        val rmssd: Double? = null,
        val sdnn: Double? = null,
        val pnn50: Double? = null,
        val respiratoryRate: Double? = null,
        val respiratoryConfidence: Double? = null,
        val respiratoryDiagnosticConfidence: Double? = null,
        val signalQuality: String? = null
    )

    private val _diagnosticMessage =
        MutableStateFlow("Waiting for physiology...")

    val diagnosticMessage: StateFlow<String> =
        _diagnosticMessage.asStateFlow()

    private val _physiology =
        MutableStateFlow(
            PhysiologySnapshot()
        )

    val physiology: StateFlow<PhysiologySnapshot> =
        _physiology.asStateFlow()

    // ---------------------------------------------------------
    // Participant
    // ---------------------------------------------------------

    private val _participant =
        MutableStateFlow<ParticipantSession?>(null)

    val participant: StateFlow<ParticipantSession?> =
        _participant.asStateFlow()

    // ---------------------------------------------------------
    // Session
    // ---------------------------------------------------------

    private val _sessionState =
        MutableStateFlow(SessionState.IDLE)

    val sessionState: StateFlow<SessionState> =
        _sessionState.asStateFlow()

    private val _sessionId =
        MutableStateFlow<String?>(null)

    val sessionId: StateFlow<String?> =
        _sessionId.asStateFlow()

    // ---------------------------------------------------------
    // Reference glucose
    // ---------------------------------------------------------

    private val _referenceGlucoseMgDl =
        MutableStateFlow<Double?>(null)

    val referenceGlucoseMgDl: StateFlow<Double?> =
        _referenceGlucoseMgDl.asStateFlow()

    // ---------------------------------------------------------
    // Research statistics
    // ---------------------------------------------------------

    private val _sampleCount =
        MutableStateFlow(0)

    val sampleCount: StateFlow<Int> =
        _sampleCount.asStateFlow()

    private val _uploadedCount =
        MutableStateFlow(0)

    val uploadedCount: StateFlow<Int> =
        _uploadedCount.asStateFlow()

    private val _lastUploadId =
        MutableStateFlow<Long?>(null)

    val lastUploadId: StateFlow<Long?> =
        _lastUploadId.asStateFlow()

    private val _lastError =
        MutableStateFlow<String?>(null)

    val lastError: StateFlow<String?> =
        _lastError.asStateFlow()

    // ---------------------------------------------------------
    // Internal
    // ---------------------------------------------------------

    private val uploadMutex =
        Mutex()

    private var deviceId =
        "biopilot-emulator"

    /**
     * Optical feature window that arrived before physiology
     * was ready.
     *
     * We hold only the latest pending window.
     */
    private var pendingFeatures:
            GlucoseResearchAnalyzer.GlucoseResearchFeatures? =
        null

    /**
     * Reference glucose associated with the pending feature window.
     */
    private var pendingReferenceGlucoseMgDl:
            Double? = null

    // ---------------------------------------------------------
    // Physiology
    // ---------------------------------------------------------

    /**
     * Update the latest physiological measurements coming from
     * CameraHeartRateViewModel.
     *
     * If an optical feature window was received before usable
     * physiology was available, it will be uploaded here once
     * minimum physiology requirements are satisfied.
     */
    fun updatePhysiology(
        heartRateBpm: Double?,
        meanRR: Double?,
        meanHR: Double?,
        rmssd: Double?,
        sdnn: Double?,
        pnn50: Double?,
        respiratoryRate: Double?,
        respiratoryConfidence: Double?,
        signalQuality: String?
    ) {

        /*
         * The HR pipeline can have a valid meanHR before the
         * instantaneous BPM field becomes available.
         * Use meanHR as the research-session HR fallback.
         */
        val resolvedHeartRateBpm =
            heartRateBpm
                ?.takeIf {
                    it.isFinite() &&
                            it > 0.0
                }
                ?: meanHR
                    ?.takeIf {
                        it.isFinite() &&
                                it > 0.0
                    }

        val snapshot =
            PhysiologySnapshot(
                heartRateBpm =
                    resolvedHeartRateBpm,

                meanRR =
                    meanRR,

                meanHR =
                    meanHR,

                rmssd =
                    rmssd,

                sdnn =
                    sdnn,

                pnn50 =
                    pnn50,

                respiratoryRate =
                    respiratoryRate,

                respiratoryConfidence =
                    respiratoryConfidence,

                signalQuality =
                    signalQuality
            )

        _physiology.value =
            snapshot

        _diagnosticMessage.value =
            buildDiagnosticText(snapshot)

        /*
         * If an optical feature window was waiting for physiology,
         * release it now.
         */
        val waitingFeatures =
            pendingFeatures

        if (
            waitingFeatures != null &&
            hasUsablePhysiology(snapshot)
        ) {

            pendingFeatures =
                null

            val waitingReference =
                pendingReferenceGlucoseMgDl

            pendingReferenceGlucoseMgDl =
                null

            uploadFeatureWindow(
                features =
                    waitingFeatures,

                referenceGlucoseMgDl =
                    waitingReference
            )
        }
    }


    private fun buildDiagnosticText(
        p: PhysiologySnapshot
    ): String {

        return """
        HR: ${p.heartRateBpm ?: "--"} BPM
        Mean RR: ${p.meanRR ?: "--"} ms
        Mean HR: ${p.meanHR ?: "--"} BPM
        RMSSD: ${p.rmssd ?: "--"} ms
        SDNN: ${p.sdnn ?: "--"} ms
        pNN50: ${p.pnn50 ?: "--"} %

        Respiration: ${p.respiratoryRate ?: "--"} /min
        Resp confidence: ${p.respiratoryConfidence ?: "--"}

        Signal quality: ${p.signalQuality ?: "--"}

        Minimum physiology:
        ${
            if (hasUsablePhysiology(p))
                "READY"
            else
                "WAITING"
        }
    """.trimIndent()
    }

    /**
     * Minimum physiology required before pairing an optical
     * feature window with physiology.
     *
     * HR + mean RR + mean HR are required.
     *
     * HRV and respiration are allowed to remain null because
     * those measurements may require a longer valid sequence.
     */
    private fun hasUsablePhysiology(
        physiology:
        PhysiologySnapshot
    ): Boolean {

        val heartRate =
            physiology.heartRateBpm
                ?: physiology.meanHR

        val heartRateReady =
            heartRate != null &&
                    heartRate.isFinite() &&
                    heartRate > 0.0

        val meanRRReady =
            physiology.meanRR != null &&
                    physiology.meanRR.isFinite() &&
                    physiology.meanRR > 0.0

        val hrvReady =
            physiology.rmssd != null &&
                    physiology.sdnn != null &&
                    physiology.pnn50 != null

        return heartRateReady &&
                meanRRReady &&
                hrvReady
    }

    // ---------------------------------------------------------
    // Start research session
    // ---------------------------------------------------------

    /**
     * Starts a new research session using participant information
     * collected from the setup screen.
     *
     * The reference glucose must come from the glucometer.
     */
    fun startResearchSession(
        participant: ParticipantSession,
        deviceId: String = "biopilot-emulator"
    ) {

        this.deviceId =
            deviceId

        _participant.value =
            participant

        _sessionId.value =
            UUID.randomUUID().toString()

        _referenceGlucoseMgDl.value =
            participant.referenceGlucoseMgDl

        _sampleCount.value =
            0

        _uploadedCount.value =
            0

        _lastUploadId.value =
            null

        _lastError.value =
            null

        /*
         * Clear anything left from a previous session.
         */
        pendingFeatures =
            null

        pendingReferenceGlucoseMgDl =
            null

        /*
         * Reset physiology so values from the previous session
         * cannot accidentally be attached to this session.
         */
        _physiology.value =
            PhysiologySnapshot()

        _sessionState.value =
            SessionState.RUNNING
    }

    // ---------------------------------------------------------
    // Stop
    // ---------------------------------------------------------

    /**
     * Stops accepting new optical feature windows.
     *
     * Uploads already started in viewModelScope are allowed
     * to finish.
     */
    fun stopResearchSession() {

        _sessionState.value =
            SessionState.STOPPED

        /*
         * If a feature is still waiting for physiology, don't
         * upload it after the session has been explicitly stopped.
         *
         * The data can still be discarded safely because no
         * camera-derived glucose value is being calculated.
         */
        pendingFeatures =
            null

        pendingReferenceGlucoseMgDl =
            null
    }

    // ---------------------------------------------------------
    // Reference glucose
    // ---------------------------------------------------------

    /**
     * Set the independent glucometer measurement.
     */
    fun setReferenceGlucose(
        glucoseMgDl: Double?
    ) {

        _referenceGlucoseMgDl.value =
            glucoseMgDl
                ?.takeIf {
                    it.isFinite() &&
                            it > 0.0
                }
    }

    /**
     * Clear the current reference glucose.
     */
    fun clearReferenceGlucose() {

        _referenceGlucoseMgDl.value =
            null
    }

    // ---------------------------------------------------------
    // Receive optical research features
    // ---------------------------------------------------------

    /**
     * Receives one feature window from
     * CameraFrameAnalyzerWithGlucoseResearch.
     *
     * If physiology is already available, the feature window is
     * uploaded immediately.
     *
     * If physiology is not ready, the feature window is retained
     * until updatePhysiology() receives usable HR/RR data.
     */
    fun onFeatures(
        features:
        GlucoseResearchAnalyzer.GlucoseResearchFeatures
    ) {

        if (
            _sessionState.value !=
            SessionState.RUNNING
        ) {
            return
        }

        _sampleCount.value =
            features.sampleCount

        val currentPhysiology =
            _physiology.value

        /*
         * Physiology isn't ready yet.
         *
         * Hold this feature window instead of uploading a record
         * with null physiological values.
         */
        if (
            !hasUsablePhysiology(
                currentPhysiology
            )
        ) {

            pendingFeatures =
                features

            pendingReferenceGlucoseMgDl =
                _referenceGlucoseMgDl.value

            return
        }

        /*
         * Physiology is already available.
         */
        uploadFeatureWindow(
            features =
                features,

            referenceGlucoseMgDl =
                _referenceGlucoseMgDl.value
        )
    }

    // ---------------------------------------------------------
    // Upload
    // ---------------------------------------------------------

    /**
     * Upload one optical feature window together with the latest
     * physiological snapshot.
     */
    private fun uploadFeatureWindow(
        features:
        GlucoseResearchAnalyzer.GlucoseResearchFeatures,

        referenceGlucoseMgDl:
        Double?
    ) {

        /*
         * Don't upload anything after the session has stopped.
         */
        if (
            _sessionState.value !=
            SessionState.RUNNING
        ) {
            return
        }

        val currentSessionId =
            _sessionId.value
                ?: return

        val currentDeviceId =
            deviceId

        val currentPhysiology =
            _physiology.value

        android.util.Log.d(
            "GlucoseResearch",
            """
            UPLOAD PHYSIOLOGY
            session=$currentSessionId
            glucose=$referenceGlucoseMgDl
            heartRate=${currentPhysiology.heartRateBpm}
            meanRR=${currentPhysiology.meanRR}
            meanHR=${currentPhysiology.meanHR}
            rmssd=${currentPhysiology.rmssd}
            sdnn=${currentPhysiology.sdnn}
            pnn50=${currentPhysiology.pnn50}
            respiratoryRate=${currentPhysiology.respiratoryRate}
            respiratoryConfidence=${currentPhysiology.respiratoryConfidence}
            signalQuality=${currentPhysiology.signalQuality}
            """.trimIndent()
        )

        /*
         * The upload is only allowed when the minimum physiology
         * requirement is satisfied.
         */
        if (
            !hasUsablePhysiology(
                currentPhysiology
            )
        ) {

            /*
             * Keep the feature pending in case this function was
             * called directly before physiology became available.
             */
            pendingFeatures =
                features

            pendingReferenceGlucoseMgDl =
                referenceGlucoseMgDl

            return
        }

        /*
         * Use the feature-window timestamp when available.
         *
         * GlucoseResearchFeatures currently exposes duration and
         * sample information but not a capturedAt field, so the
         * current time remains the upload timestamp.
         */
        val capturedAt =
            Instant.now().toString()

        viewModelScope.launch {

            uploadMutex.withLock {

                try {

                    _lastError.value =
                        null

                    val response =
                        repository.upload(

                            features =
                                features,

                            deviceId =
                                currentDeviceId,

                            sessionId =
                                currentSessionId,

                            capturedAt =
                                capturedAt,

                            referenceGlucoseMgDl =
                                referenceGlucoseMgDl,

                            heartRateBpm =
                                currentPhysiology
                                    .heartRateBpm,

                            meanRR =
                                currentPhysiology
                                    .meanRR,

                            meanHR =
                                currentPhysiology
                                    .meanHR,

                            rmssd =
                                currentPhysiology
                                    .rmssd,

                            sdnn =
                                currentPhysiology
                                    .sdnn,

                            pnn50 =
                                currentPhysiology
                                    .pnn50,

                            respiratoryRate =
                                currentPhysiology
                                    .respiratoryRate,

                            respiratoryConfidence =
                                currentPhysiology
                                    .respiratoryConfidence,

                            signalQuality =
                                currentPhysiology
                                    .signalQuality
                        )

                    _lastUploadId.value =
                        response.id

                    _uploadedCount.value =
                        _uploadedCount.value + 1

                } catch (
                    exception: Exception
                ) {

                    _lastError.value =
                        exception.message
                            ?: exception
                                .javaClass
                                .simpleName
                }
            }
        }
    }

    // ---------------------------------------------------------
    // Analyzer callback
    // ---------------------------------------------------------

    /**
     * Callback passed directly to
     * CameraFrameAnalyzerWithGlucoseResearch.
     */
    val featureCallback:
                (
        GlucoseResearchAnalyzer
        .GlucoseResearchFeatures
    ) -> Unit =
        { features ->

            onFeatures(
                features
            )
        }

    // ---------------------------------------------------------
    // Reset
    // ---------------------------------------------------------

    /**
     * Clears the current research session.
     *
     * Already-uploaded backend records are not deleted.
     */
    fun reset() {

        _sessionState.value =
            SessionState.IDLE

        _sessionId.value =
            null

        _participant.value =
            null

        _referenceGlucoseMgDl.value =
            null

        _sampleCount.value =
            0

        _uploadedCount.value =
            0

        _lastUploadId.value =
            null

        _lastError.value =
            null

        _physiology.value =
            PhysiologySnapshot()

        pendingFeatures =
            null

        pendingReferenceGlucoseMgDl =
            null
    }

    override fun onCleared() {
        super.onCleared()
    }
}

