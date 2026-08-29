package io.github.srikantakumar87.biopilot.core.camera

import io.github.srikantakumar87.biopilot.core.camera.model.HRVResult
import io.github.srikantakumar87.biopilot.core.camera.model.RRInterval
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt

@Singleton
class HRVCalculator @Inject constructor() {

    companion object {

        // Physiologically plausible RR range:
        // 40 BPM -> 1500 ms
        // 150 BPM -> 400 ms
        private const val MIN_RR_MS = 400.0
        private const val MAX_RR_MS = 1500.0

        // Maximum allowed beat-to-beat change
        // before treating the interval as an artifact.
        private const val MAX_RR_CHANGE_MS = 250.0

        // Minimum number of valid RR intervals
        // required for HRV calculation.
        private const val MIN_INTERVALS = 20
    }

    fun calculate(
        intervals: List<RRInterval>
    ): HRVResult? {

        if (intervals.size < 2)
            return null

        // --------------------------------------------------
        // 1. Extract physiologically plausible RR intervals
        // --------------------------------------------------

        val rr = intervals
            .map { it.intervalMillis.toDouble() }
            .filter {
                it in MIN_RR_MS..MAX_RR_MS
            }

        if (rr.size < MIN_INTERVALS)
            return null

        // --------------------------------------------------
        // 2. Remove sudden RR artifacts
        // --------------------------------------------------

        val cleanedRR =
            mutableListOf<Double>()

        for (value in rr) {

            if (cleanedRR.isEmpty()) {

                cleanedRR += value

                continue
            }

            val previous =
                cleanedRR.last()

            val difference =
                abs(value - previous)

            if (difference <= MAX_RR_CHANGE_MS) {

                cleanedRR += value
            }
        }

        // We need enough clean intervals for meaningful HRV.
        if (cleanedRR.size < MIN_INTERVALS)
            return null

        // --------------------------------------------------
        // 3. Mean RR
        // --------------------------------------------------

        val meanRR =
            cleanedRR.average()

        // --------------------------------------------------
        // 4. Mean Heart Rate
        // --------------------------------------------------

        val meanHeartRate =
            60000.0 / meanRR

        // --------------------------------------------------
        // 5. SDNN
        // --------------------------------------------------

        val variance =
            cleanedRR.sumOf { value ->

                (value - meanRR).pow(2)

            } / (cleanedRR.size - 1)

        val sdnn =
            sqrt(variance)

        // --------------------------------------------------
        // 6. Successive RR differences
        // --------------------------------------------------

        val successiveDiffs =
            cleanedRR.zipWithNext { a, b ->
                b - a
            }

        if (successiveDiffs.isEmpty())
            return null

        // --------------------------------------------------
        // 7. RMSSD
        // --------------------------------------------------

        val rmssd =
            sqrt(
                successiveDiffs.sumOf { difference ->
                    difference.pow(2)
                } / successiveDiffs.size
            )

        // --------------------------------------------------
        // 8. pNN50
        // --------------------------------------------------

        val nn50 =
            successiveDiffs.count {
                abs(it) > 50.0
            }

        val pnn50 =
            nn50 * 100.0 /
                    successiveDiffs.size

        // --------------------------------------------------
        // 9. Final validation
        // --------------------------------------------------

        val valid =
            cleanedRR.size >= MIN_INTERVALS &&
                    meanRR in MIN_RR_MS..MAX_RR_MS &&
                    rmssd.isFinite() &&
                    sdnn.isFinite() &&
                    pnn50.isFinite()

        if (!valid)
            return null

        // --------------------------------------------------
        // 10. Result
        // --------------------------------------------------

        return HRVResult(

            rmssd = rmssd,

            sdnn = sdnn,

            pnn50 = pnn50,

            meanRR = meanRR,

            meanHeartRate = meanHeartRate,

            intervalCount = cleanedRR.size,

            valid = true
        )
    }
}