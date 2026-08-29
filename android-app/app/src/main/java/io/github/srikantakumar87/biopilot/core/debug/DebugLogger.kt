package io.github.srikantakumar87.biopilot.core.debug

import android.util.Log
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DebugLogger @Inject constructor() {

    private val logs =
        mutableListOf<String>()

    fun log(
        tag: String,
        message: String
    ) {

        Log.d(tag, message)

        synchronized(logs) {

            logs.add(
                "${System.currentTimeMillis()} [$tag] $message"
            )

            // Keep memory usage bounded
            if (logs.size > 500) {
                logs.removeAt(0)
            }
        }
    }

    fun getLogs(): List<String> =
        synchronized(logs) {
            logs.toList()
        }

    fun clear() {

        synchronized(logs) {
            logs.clear()
        }
    }
}