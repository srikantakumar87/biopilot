package io.github.srikantakumar87.biopilot.core.camera.model

data class RespiratoryResult(

    val rateBpm: Double,

    val frequencyHz: Double,

    val confidence: Double,

    val sampleCount: Int,

    val durationSeconds: Double
)