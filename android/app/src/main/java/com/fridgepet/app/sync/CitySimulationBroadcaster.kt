package com.fridgepet.app.sync

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * CitySimulationBroadcaster
 *
 * Lightweight, zero-overhead debug bridge connecting Android app events
 * (receipt scanning, item saving, rescue recipe cooking, pet pampering)
 * to the live 3D City Simulation & Zoo visualization at reports/city_simulation.html.
 *
 * Uses non-blocking background coroutines so it never delays the main UI or app operations.
 */
object CitySimulationBroadcaster {

    private const val TAG = "CitySimulationSync"

    // Candidate endpoints for emulator (10.0.2.2) and local Wi-Fi host machine
    private val TARGET_URLS = listOf(
        "http://10.0.2.2:5500/api/event",
        "http://192.168.1.135:5500/api/event",
        "http://127.0.0.1:5500/api/event"
    )

    fun emit(event: String, payload: Map<String, Any> = emptyMap()) {
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                val json = JSONObject()
                json.put("event", event)
                json.put("timestamp", System.currentTimeMillis())
                payload.forEach { (k, v) -> json.put(k, v) }
                val jsonString = json.toString()

                for (target in TARGET_URLS) {
                    try {
                        val url = URL(target)
                        val conn = (url.openConnection() as HttpURLConnection).apply {
                            requestMethod = "POST"
                            connectTimeout = 1200
                            readTimeout = 1200
                            doOutput = true
                            setRequestProperty("Content-Type", "application/json; charset=utf-8")
                            setRequestProperty("Accept", "application/json")
                        }
                        OutputStreamWriter(conn.outputStream, "UTF-8").use { it.write(jsonString) }
                        val code = conn.responseCode
                        conn.disconnect()
                        if (code in 200..299) {
                            Log.d(TAG, "Successfully synced event [$event] to $target")
                            break // Successfully broadcasted to server!
                        }
                    } catch (_: Exception) {
                        // Silent fallback to next target
                    }
                }
            }.onFailure { err ->
                Log.d(TAG, "City broadcast skipped: ${err.message}")
            }
        }
    }
}
