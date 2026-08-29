package io.github.srikantakumar87.biopilot.core.camera

import io.github.srikantakumar87.biopilot.core.camera.model.RRInterval
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

@Singleton
class HeartRateCalculator @Inject constructor() {

    fun calculate(
        intervals: List<RRInterval>
    ): Int? {

        if (intervals.isEmpty()) {
            return null
        }

        val validRR =
            intervals
                .map { it.intervalMillis.toDouble() }
                .filter {
                    it in 400.0..1500.0
                }

        if (validRR.isEmpty()) {
            return null
        }

        val meanRR =
            validRR.average()

        if (meanRR <= 0.0) {
            return null
        }

        val heartRate =
            60000.0 / meanRR

        return heartRate
            .roundToInt()
            .coerceIn(40, 150)
    }
}