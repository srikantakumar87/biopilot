package io.github.srikantakumar87.biopilot.core.camera

import android.util.Log
import io.github.srikantakumar87.biopilot.core.camera.model.PPGSample
import io.github.srikantakumar87.biopilot.core.camera.model.Peak
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

@Singleton
class PeakDetector @Inject constructor() {

    companion object {

        // At ~10 samples/sec:
        // 500 ms = ~5 samples
        //
        // This prevents double-counting the same pulse.
        private const val MIN_PEAK_DISTANCE_MS = 500L

        // Local maximum search radius.
        private const val LOCAL_RADIUS = 2

        // Minimum prominence as fraction of signal range.
        private const val PROMINENCE_FRACTION = 0.015

        // Minimum amplitude above the minimum signal level.
        private const val HEIGHT_FRACTION = 0.03
    }

    fun detect(
        signal: List<PPGSample>
    ): List<Peak> {

        if (signal.size < 7)
            return emptyList()

        val values =
            signal.map { it.smoothed }

        val minimum =
            values.minOrNull() ?: return emptyList()

        val maximum =
            values.maxOrNull() ?: return emptyList()

        val range =
            maximum - minimum

        if (range <= 0.0)
            return emptyList()

        val heightThreshold =
            minimum + range * HEIGHT_FRACTION

        val minimumProminence =
            range * PROMINENCE_FRACTION

        /*
         * ------------------------------------------------
         * STEP 1
         *
         * Find ALL local maxima.
         * Do NOT apply distance filtering yet.
         * ------------------------------------------------
         */

        data class Candidate(
            val index: Int,
            val timestamp: Long,
            val value: Double,
            val prominence: Double
        )

        val candidates =
            mutableListOf<Candidate>()

        for (
        i in LOCAL_RADIUS until
                signal.size - LOCAL_RADIUS
        ) {

            val current =
                values[i]

            /*
             * Local maximum.
             */
            var isMaximum = true

            for (
            j in
            i - LOCAL_RADIUS..i + LOCAL_RADIUS
            ) {

                if (j == i)
                    continue

                if (values[j] > current) {

                    isMaximum = false
                    break
                }
            }

            if (!isMaximum)
                continue

            /*
             * Reject extremely low fluctuations.
             */
            if (current < heightThreshold)
                continue

            /*
             * Find valleys around the candidate.
             *
             * Use a wider region than the local maximum
             * window so broad PPG pulses get proper
             * prominence.
             */
            val valleyRadius = 8

            val leftStart =
                maxOf(0, i - valleyRadius)

            val rightEnd =
                minOf(
                    signal.lastIndex,
                    i + valleyRadius
                )

            val leftValley =
                values
                    .subList(leftStart, i)
                    .minOrNull()
                    ?: current

            val rightValley =
                values
                    .subList(i + 1, rightEnd + 1)
                    .minOrNull()
                    ?: current

            /*
             * Use the higher valley as baseline.
             */
            val baseline =
                maxOf(
                    leftValley,
                    rightValley
                )

            val prominence =
                current - baseline

            if (prominence < minimumProminence)
                continue

            candidates += Candidate(
                index = i,
                timestamp = signal[i].timestamp,
                value = current,
                prominence = prominence
            )
        }

        /*
         * ------------------------------------------------
         * STEP 2
         *
         * Sort candidates by amplitude.
         *
         * Strongest peaks are selected first.
         * ------------------------------------------------
         */

        val sortedCandidates =
            candidates.sortedByDescending {
                it.value
            }

        /*
         * ------------------------------------------------
         * STEP 3
         *
         * Non-maximum suppression.
         *
         * If two candidates are closer than the minimum
         * physiological distance, keep the stronger one.
         * ------------------------------------------------
         */

        val selected =
            mutableListOf<Candidate>()

        for (candidate in sortedCandidates) {

            val tooClose =
                selected.any {

                    abs(
                        candidate.timestamp -
                                it.timestamp
                    ) < MIN_PEAK_DISTANCE_MS
                }

            if (tooClose)
                continue

            selected += candidate
        }

        /*
         * Return peaks in chronological order.
         */
        val peaks =
            selected
                .sortedBy { it.timestamp }
                .map {

                    Peak(
                        timestamp = it.timestamp,
                        value = it.value
                    )
                }

        Log.d(
            "PeakDetector",
            "Samples=${signal.size} " +
                    "Range=${"%.4f".format(range)} " +
                    "Candidates=${candidates.size} " +
                    "Peaks=${peaks.size}"
        )

        for (peak in peaks) {

            Log.d(
                "PeakDetector",
                "PEAK timestamp=${peak.timestamp} " +
                        "value=${"%.4f".format(peak.value)}"
            )
        }

        return peaks
    }
}