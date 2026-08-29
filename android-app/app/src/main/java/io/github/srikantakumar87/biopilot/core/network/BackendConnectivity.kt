package io.github.srikantakumar87.biopilot.core.network

import android.util.Log
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BackendConnectivity @Inject constructor(
    private val api: BioPilotApi
) {

    suspend fun check(): Boolean {

        return try {

            val response = api.health()

            Log.d(
                "BioPilotBackend",
                "Backend response: ${response.status}"
            )

            response.status == "ok"

        } catch (e: Exception) {

            Log.e(
                "BioPilotBackend",
                "Backend connection failed",
                e
            )

            false
        }
    }
}