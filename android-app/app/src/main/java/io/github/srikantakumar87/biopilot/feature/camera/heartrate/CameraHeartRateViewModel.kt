package io.github.srikantakumar87.biopilot.feature.camera.heartrate

import android.util.Log
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.srikantakumar87.biopilot.R
import io.github.srikantakumar87.biopilot.core.audio.AudioPlayer
import io.github.srikantakumar87.biopilot.core.camera.FingerDetector
import io.github.srikantakumar87.biopilot.core.camera.HRVCalculator
import io.github.srikantakumar87.biopilot.core.camera.HeartRateCalculator
import io.github.srikantakumar87.biopilot.core.camera.MeasurementTimer
import io.github.srikantakumar87.biopilot.core.camera.PPGSignalProcessor
import io.github.srikantakumar87.biopilot.core.camera.PeakDetector
import io.github.srikantakumar87.biopilot.core.camera.RRIntervalCalculator
import io.github.srikantakumar87.biopilot.core.camera.RespiratorySignalProcessor
import io.github.srikantakumar87.biopilot.core.camera.SignalQualityAnalyzer
import io.github.srikantakumar87.biopilot.core.camera.StabilizationTimer
import io.github.srikantakumar87.biopilot.core.camera.model.MeasurementState
import io.github.srikantakumar87.biopilot.core.camera.model.PPGSample
import io.github.srikantakumar87.biopilot.core.camera.model.SignalQuality
import io.github.srikantakumar87.biopilot.core.camera.model.WavePoint
import jakarta.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import io.github.srikantakumar87.biopilot.core.debug.DebugLogger
import io.github.srikantakumar87.biopilot.core.network.BackendConnectivity
import kotlinx.coroutines.launch
import androidx.lifecycle.viewModelScope
import io.github.srikantakumar87.biopilot.core.camera.model.HRVResult
import io.github.srikantakumar87.biopilot.core.network.BioPilotApi
import io.github.srikantakumar87.biopilot.core.network.CorrectedRRMapping
import io.github.srikantakumar87.biopilot.core.network.MeasurementUpload
import io.github.srikantakumar87.biopilot.core.camera.FaceRespiratoryAnalyzer
import kotlinx.coroutines.flow.update
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import io.github.srikantakumar87.biopilot.core.camera.model.FaceRespiratorySample


import io.github.srikantakumar87.biopilot.core.camera.FaceRespiratorySignalProcessor



@HiltViewModel
class CameraHeartRateViewModel @Inject constructor(

    private val signalProcessor: PPGSignalProcessor,

    private val peakDetector: PeakDetector,

    private val heartRateCalculator: HeartRateCalculator,

    private val signalQualityAnalyzer: SignalQualityAnalyzer,

    private val fingerDetector: FingerDetector,

    private val measurementTimer: MeasurementTimer,

    private val stabilizationTimer: StabilizationTimer,

    private val audioPlayer: AudioPlayer,

    private val rrIntervalCalculator: RRIntervalCalculator,

    private val hrvCalculator: HRVCalculator,

    private val respiratorySignalProcessor: RespiratorySignalProcessor,



    private val debugLogger: DebugLogger,

    private val backendConnectivity: BackendConnectivity,

    private val bioPilotApi: BioPilotApi,






    ) : ViewModel() {

    private val _backendConnected =
        MutableStateFlow<Boolean?>(null)



    private val faceRespiratorySignalProcessor =
        FaceRespiratorySignalProcessor()

    val backendConnected =
        _backendConnected.asStateFlow()

    private val faceRespiratorySamples =
        ArrayDeque<FaceRespiratoryAnalyzer.FaceRespiratorySample>()


    private companion object {

        const val FACE_RESP_WINDOW_MS =
            30_000L

        const val MIN_FACE_RESP_SAMPLES =
            150

        private const val MIN_FACE_RESPIRATORY_SAMPLES =
            60

        const val MIN_FACE_RESP_HZ =
            0.10

        const val MAX_FACE_RESP_HZ =
            0.50

        const val FACE_RESP_CONFIDENCE_THRESHOLD =
            0.15
    }

    private fun uploadMeasurement(
        bpm: Int?,
        meanRR: Double?,
        meanHeartRate: Double?,
        hrv: HRVResult?,
        respiratoryRate: Double?,
        respiratoryConfidence: Double?,
        respiratoryDiagnosticConfidence: Double?,
        peakCount: Int,
        rrCount: Int,
        signalQuality: SignalQuality,

    ) {

        viewModelScope.launch {

            try {

                val response =
                    bioPilotApi.uploadMeasurement(

                        MeasurementUpload(

                            device_id =
                                "biopilot-emulator",

                            bpm =
                                bpm?.toDouble(),

                            mean_rr =
                                meanRR,

                            mean_hr =
                                meanHeartRate,

                            rmssd =
                                hrv?.rmssd,

                            sdnn =
                                hrv?.sdnn,

                            pnn50 =
                                hrv?.pnn50,

                            respiratory_rate =
                                respiratoryRate,

                            respiratory_confidence =
                                respiratoryConfidence,

                            peak_count =
                                peakCount,

                            rr_count =
                                rrCount,

                            signal_quality =
                                signalQuality.name,

                            // -----------------------------------------
                            // RR quality metrics
                            // -----------------------------------------

                            rr_quality =
                                rrIntervalCalculator.lastQuality.name,

                            rr_valid_count =
                                rrIntervalCalculator.lastValidCount,

                            rr_rejected_count =
                                rrIntervalCalculator.lastRejectedCount,

                            rr_corrected_count =
                                rrIntervalCalculator.lastCorrectedCount,

                            rr_inferred_count =
                                rrIntervalCalculator.lastInferredCount,

                            rr_acceptance_rate =
                                rrIntervalCalculator.lastAcceptanceRate,

                            rr_correction_rate =
                                rrIntervalCalculator.lastCorrectionRate,

                            rr_median =
                                rrIntervalCalculator.lastMedianRR,

                            rr_min =
                                rrIntervalCalculator.lastMinRR,

                            rr_max =
                                rrIntervalCalculator.lastMaxRR,

                            // -----------------------------------------
                            // RR diagnostics
                            // -----------------------------------------

                            raw_rr_intervals =
                                rrIntervalCalculator.lastRawIntervals,

                            // Complete inferred/corrected RR sequence
                            // used by the HRV calculation.
                            corrected_rr_intervals =
                                rrIntervalCalculator.lastInferredRRIntervals,

                            rejected_rr_intervals =
                                rrIntervalCalculator.lastRejectedIntervals,

                            // Original long RR -> representative corrected RR
                            corrected_rr_mappings =
                                rrIntervalCalculator
                                    .lastCorrectedIntervals
                                    .map {
                                        CorrectedRRMapping(
                                            original =
                                                it.first,

                                            corrected =
                                                it.second
                                        )
                                    },

                            // Rolling local cardiac reference
                            rr_reference_history =
                                rrIntervalCalculator.lastRRReferenceHistory

                        )
                    )

                Log.d(
                    "BioPilotBackend",
                    "Measurement uploaded: id=${response.id}"
                )

            } catch (e: Exception) {

                Log.e(
                    "BioPilotBackend",
                    "Measurement upload failed",
                    e
                )
            }
        }
    }
    fun checkBackendConnection() {

        viewModelScope.launch {

            _backendConnected.value = null

            _backendConnected.value =
                backendConnectivity.check()
        }
    }




    fun clearDebugLogs() {

        debugLogger.clear()

        _uiState.value =
            _uiState.value.copy(
                debugLogs = emptyList()
            )
    }

    private val _uiState =
        MutableStateFlow(
            CameraHeartRateUiState()
        )

    val uiState =
        _uiState.asStateFlow()

    private var measurementCompleted =
        false

    private var lastRespiratoryLogTime = 0L

    override fun onCleared() {

        super.onCleared()

        stabilizationTimer.reset()

        measurementTimer.reset()

        signalProcessor.clear()

        rrIntervalCalculator.clearDiagnostics()

        measurementCompleted = false
    }

    fun onFrame(
        sample: PPGSample
    ) {

        /*
         * Always update RGB values.
         */
        _uiState.value =
            _uiState.value.copy(

                red = sample.red,

                green = sample.green,

                blue = sample.blue
            )

        /*
         * No finger.
         */
        if (!fingerDetector.hasFinger(sample)) {

            handleNoFinger()

            return
        }

        processMeasurement(sample)
    }

    private fun handleNoFinger() {

        /*
         * Play error only if a measurement was
         * already in progress.
         */
        if (
            _uiState.value.measurementState ==
            MeasurementState.STABILIZING ||

            _uiState.value.measurementState ==
            MeasurementState.MEASURING ||

            _uiState.value.measurementState ==
            MeasurementState.PROCESSING
        ) {

            audioPlayer.play(
                R.raw.error
            )
        }

        lastRespiratoryLogTime = 0L

        measurementCompleted = false

        stabilizationTimer.reset()

        measurementTimer.reset()

        signalProcessor.clear()

        rrIntervalCalculator.clearDiagnostics()

        respiratorySignalProcessor.clearDiagnostics()

        _uiState.value =
            _uiState.value.copy(

                measurementState =
                    MeasurementState.WAITING_FOR_FINGER,

                waveform =
                    emptyList(),

                bpm =
                    null,

                finalBpm =
                    null,

                measurementProgress =
                    0f,

                elapsedSeconds =
                    0,

                remainingSeconds =
                    30,

                sampleCount =
                    0,

                peakCount =
                    0,

                rrIntervals =
                    emptyList(),

                rawRRIntervals =
                    emptyList(),

                rejectedRRIntervals =
                    emptyList(),

                latestRR =
                    null,

                rmssd =
                    null,

                sdnn =
                    null,

                pnn50 =
                    null,



                signalQuality =
                    SignalQuality.NO_SIGNAL,


            )
    }

    private fun processMeasurement(
        sample: PPGSample
    ) {

        /*
         * Do nothing after completion until
         * the user presses "Measure Again".
         */
        if (measurementCompleted) {
            return
        }

        /*
         * Process PPG sample.
         */
        val processedSample =
            signalProcessor.addSample(sample)

        val signal =
            signalProcessor.getSignal()

        val respiratoryResult =
            respiratorySignalProcessor.calculate(signal)

        val respiratoryRate =
            respiratoryResult?.rateBpm
                ?: respiratorySignalProcessor
                    .lastFrequencyHz
                    ?.times(60.0)

        val respiratoryConfidence =
            respiratoryResult?.confidence

        val respiratoryDiagnosticConfidence =
            respiratorySignalProcessor.lastConfidence

        val now =
            System.currentTimeMillis()



        if (
            now - lastRespiratoryLogTime >= 1000L
        ) {

            debugLogger.log(
                "RESP",
                "Samples=${respiratorySignalProcessor.lastSampleCount}, " +
                        "Duration=${
                            "%.1f".format(
                                respiratorySignalProcessor
                                    .lastDurationSeconds
                            )
                        }s, " +
                        "SampleRate=${
                            "%.1f".format(
                                respiratorySignalProcessor
                                    .lastSampleRate
                            )
                        }Hz, " +
                        "Frequency=${
                            respiratorySignalProcessor
                                .lastFrequencyHz
                                ?.let {
                                    "%.3f".format(it)
                                }
                                ?: "--"
                        }Hz, " +
                        "Rate=${
                            respiratoryResult
                                ?.rateBpm
                                ?.let {
                                    "%.1f".format(it)
                                }
                                ?: "--"
                        }BrPM, " +
                        "Confidence=${
                            respiratorySignalProcessor
                                .lastConfidence
                                ?.let {
                                    "%.3f".format(it)
                                }
                                ?: "--"
                        }, " +
                        "Status=${
                            respiratorySignalProcessor
                                .lastStatus
                        }"
            )

            lastRespiratoryLogTime =
                now
        }

        /*
         * Analyze signal quality.
         */
        val quality =
            signalQualityAnalyzer.analyze(signal)

        /*
         * --------------------------------------------------
         * STABILIZATION
         * --------------------------------------------------
         */
        if (!measurementTimer.isRunning()) {

            if (
                quality == SignalQuality.GOOD ||
                quality == SignalQuality.EXCELLENT
            ) {

                if (!stabilizationTimer.isRunning()) {

                    stabilizationTimer.start()

                    _uiState.value =
                        _uiState.value.copy(

                            measurementState =
                                MeasurementState.STABILIZING,

                            signalQuality =
                                quality
                        )

                    return
                }

                if (!stabilizationTimer.finished()) {

                    _uiState.value =
                        _uiState.value.copy(

                            measurementState =
                                MeasurementState.STABILIZING,

                            signalQuality =
                                quality
                        )

                    return
                }

                /*
                 * Stabilization complete.
                 */
                stabilizationTimer.reset()

                measurementTimer.start()

                audioPlayer.play(
                    R.raw.measurement_started
                )

            } else {

                stabilizationTimer.reset()

                _uiState.value =
                    _uiState.value.copy(

                        measurementState =
                            MeasurementState.WAITING_FOR_FINGER,

                        signalQuality =
                            quality
                    )

                return
            }
        }

        /*
         * --------------------------------------------------
         * PEAK DETECTION
         * --------------------------------------------------
         */
        val peaks =
            peakDetector.detect(signal)

        debugLogger.log(
            "PEAK",
            "Samples=${signal.size}, Peaks=${peaks.size}"
        )

        /*
         * Peak timestamps for waveform visualization.
         */
        val peakTimestamps =
            peaks
                .map { it.timestamp }
                .toSet()

        /*
         * Build waveform.
         */
        val waveform =
            signal.mapIndexed { index, point ->

                WavePoint(
                    x = index.toFloat(),
                    y = point.smoothed.toFloat(),
                    isPeak =
                        point.timestamp in peakTimestamps
                )
            }

        /*
         * --------------------------------------------------
         * RR INTERVAL CALCULATION
         * --------------------------------------------------
         *
         * IMPORTANT:
         * This must happen BEFORE reading the diagnostic
         * properties from RRIntervalCalculator.
         */
        val rrIntervals =
            rrIntervalCalculator.calculate(
                peaks
            )

        debugLogger.log(
            "RR",
            "Raw=${rrIntervalCalculator.lastRawIntervals.size}, " +
                    "Valid=${rrIntervals.size}, " +
                    "Rejected=${rrIntervalCalculator.lastRejectedIntervals.size}"
        )

        val meanRR =
            rrIntervals
                .map { it.intervalMillis.toDouble() }
                .average()
                .takeIf { rrIntervals.isNotEmpty() }

        val meanHeartRate =
            meanRR
                ?.let { 60000.0 / it }

        /*
         * Diagnostics generated by RRIntervalCalculator.
         */
        val rawRRIntervals =
            rrIntervalCalculator.lastRawIntervals

        val rejectedRRIntervals =
            rrIntervalCalculator.lastRejectedIntervals

        /*
         * Log RR information.
         */
        Log.d(
            "HRV",
            "Peaks=${peaks.size}, " +
                    "RawRR=${rawRRIntervals.size}, " +
                    "ValidRR=${rrIntervals.size}, " +
                    "RejectedRR=${rejectedRRIntervals.size}"
        )

        Log.d(
            "HRV",
            "Valid RR = ${
                rrIntervals.joinToString {
                    it.intervalMillis.toString()
                }
            }"
        )

        Log.d(
            "HRV",
            "Rejected RR = ${
                rejectedRRIntervals.joinToString()
            }"
        )

        /*
         * --------------------------------------------------
         * HRV
         * --------------------------------------------------
         *
         * Don't calculate HRV until we have enough
         * valid RR intervals.
         */
        val hrv =
            if (rrIntervals.size >= 20) {

                hrvCalculator.calculate(
                    rrIntervals
                )

            } else {

                null
            }

        debugLogger.log(
            "HRV",
            "RR=${rrIntervals.size}, " +
                    "MeanRR=${hrv?.meanRR}, " +
                    "MeanHR=${hrv?.meanHeartRate}, " +
                    "RMSSD=${hrv?.rmssd}, " +
                    "SDNN=${hrv?.sdnn}, " +
                    "pNN50=${hrv?.pnn50}"
        )

        /*
         * --------------------------------------------------
         * HEART RATE
         * --------------------------------------------------
         */
        val bpm =
            heartRateCalculator.calculate(rrIntervals)

        /*
         * --------------------------------------------------
         * TIMER
         * --------------------------------------------------
         */
        val elapsed =
            measurementTimer.elapsedSeconds()

        val state =
            if (elapsed < 2) {

                MeasurementState.DETECTING

            } else {

                MeasurementState.MEASURING
            }

        /*
         * --------------------------------------------------
         * MEASUREMENT COMPLETE
         * --------------------------------------------------
         */
        if (measurementTimer.finished()) {

            measurementCompleted =
                true

            audioPlayer.play(
                R.raw.measurement_complete
            )

            _uiState.value =
                _uiState.value.copy(

                    measurementState =
                        MeasurementState.COMPLETE,

                    finalBpm =
                        bpm,

                    bpm =
                        null,

                    waveform =
                        waveform,

                    signalQuality =
                        quality,

                    sampleCount =
                        signal.size,

                    peakCount =
                        peaks.size,

                    rrIntervals =
                        rrIntervals,

                    rawRRIntervals =
                        rawRRIntervals,

                    rejectedRRIntervals =
                        rejectedRRIntervals,

                    latestRR =
                        rrIntervals
                            .lastOrNull()
                            ?.intervalMillis,



                    rmssd =
                        hrv?.rmssd,

                    sdnn =
                        hrv?.sdnn,

                    pnn50 =
                        hrv?.pnn50,

                    hrvReady = hrv != null,

                    hrvValidRRCount = rrIntervals.size,

                    meanRR =
                        meanRR,

                    meanHeartRate =
                        meanHeartRate,

                    measurementProgress =
                        1f,

                    respiratoryRate =
                        respiratoryRate,

                    respiratoryConfidence =
                        respiratoryConfidence,

                    respiratoryDiagnosticConfidence =
                        respiratoryDiagnosticConfidence,

                    respiratorySampleCount =
                        respiratorySignalProcessor.lastSampleCount,








                    respiratoryDurationSeconds =
                        respiratorySignalProcessor.lastDurationSeconds,

                    respiratorySampleRate =
                        respiratorySignalProcessor.lastSampleRate,

                    respiratoryFrequencyHz =
                        respiratorySignalProcessor.lastFrequencyHz,

                    respiratoryStatus =
                        respiratorySignalProcessor.lastStatus,

                    correctedRRIntervals =
                        rrIntervalCalculator.lastCorrectedIntervals,








                )

            measurementTimer.reset()


            uploadMeasurement(
                bpm = bpm,

                meanRR =
                    meanRR,

                meanHeartRate =
                    meanHeartRate,

                hrv = hrv,

                respiratoryRate =
                    respiratoryRate,

                respiratoryConfidence =
                    respiratoryConfidence,

                respiratoryDiagnosticConfidence =
                    respiratoryDiagnosticConfidence,



                peakCount =
                    peaks.size,

                rrCount =
                    rrIntervals.size,

                signalQuality =
                    quality
            )

            return
        }

        /*
         * --------------------------------------------------
         * UPDATE UI
         * --------------------------------------------------
         */
        _uiState.value =
            _uiState.value.copy(

                measurementState =
                    state,

                frameCount =
                    _uiState.value.frameCount + 1,

                rawIntensity =
                    processedSample.raw,

                filteredIntensity =
                    processedSample.dcRemoved,

                normalizedIntensity =
                    processedSample.normalized,

                sampleCount =
                    signal.size,

                peakCount =
                    peaks.size,

                bpm =
                    bpm,

                waveform =
                    waveform,

                signalQuality =
                    quality,

                measurementProgress =
                    measurementTimer.progress(),

                elapsedSeconds =
                    elapsed,

                remainingSeconds =
                    measurementTimer.remainingSeconds(),

                rrIntervals =
                    rrIntervals,

                rawRRIntervals =
                    rawRRIntervals,

                rejectedRRIntervals =
                    rejectedRRIntervals,

                latestRR =
                    rrIntervals
                        .lastOrNull()
                        ?.intervalMillis,

                rmssd =
                    hrv?.rmssd,

                sdnn =
                    hrv?.sdnn,

                pnn50 =
                    hrv?.pnn50,

                hrvReady =
                    hrv != null,

                hrvValidRRCount =
                    rrIntervals.size,

                meanRR = meanRR,
                meanHeartRate = meanHeartRate,

                respiratoryRate =
                    respiratoryResult?.rateBpm,

                respiratoryDiagnosticConfidence =
                    respiratorySignalProcessor.lastConfidence,




                respiratorySampleCount =
                    respiratorySignalProcessor.lastSampleCount,

                respiratoryConfidence =
                    respiratoryResult?.confidence,



                respiratoryDurationSeconds =
                    respiratorySignalProcessor.lastDurationSeconds,

                respiratorySampleRate =
                    respiratorySignalProcessor.lastSampleRate,

                respiratoryFrequencyHz =
                    respiratorySignalProcessor.lastFrequencyHz,

                respiratoryStatus =
                    respiratorySignalProcessor.lastStatus,



                debugLogs =
                    debugLogger.getLogs()
            )
    }


    fun onFaceRespiratorySample(
        sample: FaceRespiratoryAnalyzer.FaceRespiratorySample
    ) {

        /*
         * Store latest face respiratory sample.
         */
        faceRespiratorySamples.addLast(
            sample
        )

        /*
         * Keep only the latest 30 seconds.
         */
        val cutoff =
            sample.timestamp -
                    FACE_RESP_WINDOW_MS

        while (
            faceRespiratorySamples.isNotEmpty() &&
            faceRespiratorySamples
                .first()
                .timestamp < cutoff
        ) {
            faceRespiratorySamples.removeFirst()
        }

        val samples =
            faceRespiratorySamples.toList()

        /*
         * Not enough data yet.
         */
        if (
            samples.size <
            MIN_FACE_RESP_SAMPLES
        ) {

            _uiState.update {

                it.copy(

                    respiratorySampleCount =
                        samples.size,

                    respiratoryStatus =
                        "FACE_COLLECTING"
                )
            }

            return
        }

        val firstTimestamp =
            samples.first().timestamp

        val lastTimestamp =
            samples.last().timestamp

        val durationMs =
            lastTimestamp -
                    firstTimestamp

        if (durationMs <= 0L) {

            _uiState.update {

                it.copy(
                    respiratoryStatus =
                        "FACE_INVALID_TIMESTAMP"
                )
            }

            return
        }

        val durationSeconds =
            durationMs / 1000.0

        val sampleRate =
            (samples.size - 1) /
                    durationSeconds

        /*
         * Convert to signal values.
         */
        val values =
            samples.map {
                it.intensity
            }

        /*
         * Remove DC component.
         */
        val mean =
            values.average()

        val signal =
            values.map {
                it - mean
            }

        /*
         * Search respiratory frequencies.
         *
         * 0.10 Hz = 6 breaths/min
         * 0.50 Hz = 30 breaths/min
         */
        var bestFrequency =
            0.0

        var bestPower =
            0.0

        var totalPower =
            0.0

        var frequency =
            MIN_FACE_RESP_HZ

        val frequencyStep =
            0.005

        while (
            frequency <=
            MAX_FACE_RESP_HZ
        ) {

            var real =
                0.0

            var imaginary =
                0.0

            for (
            i in signal.indices
            ) {

                val time =
                    i / sampleRate

                val angle =
                    2.0 *
                            PI *
                            frequency *
                            time

                real +=
                    signal[i] *
                            cos(angle)

                imaginary +=
                    signal[i] *
                            sin(angle)
            }

            val power =
                (
                        real * real +
                                imaginary * imaginary
                        ) / signal.size

            totalPower +=
                power

            if (
                power >
                bestPower
            ) {

                bestPower =
                    power

                bestFrequency =
                    frequency
            }

            frequency +=
                frequencyStep
        }

        /*
         * Validate spectrum.
         */
        if (
            bestPower <= 0.0 ||
            totalPower <= 0.0
        ) {

            _uiState.update {

                it.copy(

                    respiratorySampleCount =
                        samples.size,

                    respiratoryDurationSeconds =
                        durationSeconds,

                    respiratorySampleRate =
                        sampleRate,

                    respiratoryStatus =
                        "FACE_NO_RESPIRATORY_PEAK"
                )
            }

            return
        }

        val confidence =
            bestPower /
                    totalPower

        /*
         * Convert Hz to breaths/minute.
         */
        val respiratoryRate =
            bestFrequency * 60.0

        val status =
            when {

                confidence <
                        FACE_RESP_CONFIDENCE_THRESHOLD ->
                    "FACE_LOW_CONFIDENCE"

                respiratoryRate < 6.0 ||
                        respiratoryRate > 30.0 ->
                    "FACE_RATE_OUT_OF_RANGE"

                else ->
                    "FACE_OK"
            }

        val valid =
            status == "FACE_OK"

        /*
         * Update UI.
         */
        _uiState.update {

            it.copy(

                respiratoryRate =
                    if (valid)
                        respiratoryRate
                    else
                        null,

                respiratoryConfidence =
                    confidence,

                respiratorySampleCount =
                    samples.size,

                respiratoryDurationSeconds =
                    durationSeconds,

                respiratorySampleRate =
                    sampleRate,

                respiratoryFrequencyHz =
                    bestFrequency,

                respiratoryStatus =
                    status
            )
        }
    }

    private fun calculateFaceRespiratoryRate() {

        if (
            faceRespiratorySamples.size <  MIN_FACE_RESPIRATORY_SAMPLES
        ) {
            return
        }

        val samples =
            faceRespiratorySamples.toList()

        val firstTimestamp =
            samples.first().timestamp

        val lastTimestamp =
            samples.last().timestamp

        val durationMs =
            lastTimestamp - firstTimestamp

        if (durationMs <= 0L) {
            return
        }

        val sampleRate =
            (samples.size - 1) *
                    1000.0 /
                    durationMs

        if (
            sampleRate <= 0.0 ||
            !sampleRate.isFinite()
        ) {
            return
        }

        val signal =
            samples.map {
                it.intensity
            }.toMutableList()

        /*
         * Remove DC component.
         */
        val mean =
            signal.average()

        for (i in signal.indices) {

            signal[i] -= mean
        }

        /*
         * Find signal amplitude.
         */
        val minValue =
            signal.minOrNull()
                ?: return

        val maxValue =
            signal.maxOrNull()
                ?: return

        val amplitude =
            maxValue - minValue

        if (
            amplitude <= 0.000001
        ) {
            return
        }

        /*
         * Search normal respiratory range:
         *
         * 6 to 30 breaths/min
         *
         * = 0.10 to 0.50 Hz
         */
        val minFrequency =
            0.10

        val maxFrequency =
            0.50

        val frequencyStep =
            0.005

        var bestFrequency =
            0.0

        var bestPower =
            0.0

        var totalPower =
            0.0

        var frequency =
            minFrequency

        while (
            frequency <= maxFrequency
        ) {

            var real =
                0.0

            var imaginary =
                0.0

            for (i in signal.indices) {

                val time =
                    i / sampleRate

                val angle =
                    2.0 *
                            Math.PI *
                            frequency *
                            time

                real +=
                    signal[i] *
                            kotlin.math.cos(angle)

                imaginary +=
                    signal[i] *
                            kotlin.math.sin(angle)
            }

            val power =
                (
                        real * real +
                                imaginary * imaginary
                        ) / signal.size

            totalPower += power

            if (
                power > bestPower
            ) {

                bestPower =
                    power

                bestFrequency =
                    frequency
            }

            frequency +=
                frequencyStep
        }

        if (
            bestPower <= 0.0 ||
            totalPower <= 0.0
        ) {
            return
        }

        val confidence =
            bestPower / totalPower

        val respiratoryRate =
            bestFrequency * 60.0

        /*
         * Update UI.
         */
        _uiState.update {

            it.copy(

                respiratoryRate =
                    respiratoryRate,

                respiratoryConfidence =
                    confidence,

                respiratorySampleCount =
                    samples.size,

                respiratoryDurationSeconds =
                    durationMs / 1000.0,

                respiratorySampleRate =
                    sampleRate,

                respiratoryFrequencyHz =
                    bestFrequency,

                respiratoryStatus =
                    if (
                        confidence >= 0.20
                    ) {
                        "FACE_OK"
                    } else {
                        "FACE_LOW_CONFIDENCE"
                    },

                respiratoryDiagnosticConfidence =
                    confidence
            )
        }
    }




    fun restartMeasurement() {

        measurementCompleted = false

        lastRespiratoryLogTime = 0L

        stabilizationTimer.reset()
        measurementTimer.reset()
        signalProcessor.clear()
        rrIntervalCalculator.clearDiagnostics()
        respiratorySignalProcessor.clearDiagnostics()
        faceRespiratorySignalProcessor.clear()
        faceRespiratorySamples.clear()

        _uiState.value =
            CameraHeartRateUiState()
    }
}

