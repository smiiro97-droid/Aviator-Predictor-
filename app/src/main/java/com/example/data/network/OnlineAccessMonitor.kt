package com.example.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class OnlineStatus(
    val isNetworkAvailable: Boolean = false,
    val isServerReachable: Boolean = false,
    val isChecking: Boolean = true,
    val latencyMs: Long? = null,
    val serverTimeEat: String? = null,
    val transportLabel: String = "Checking…",
    val errorMessage: String? = null
) {
    val isOnline: Boolean
        get() = isNetworkAvailable && isServerReachable
}

data class OnlineProbeResult(
    val reachable: Boolean,
    val latencyMs: Long?,
    val serverTimeEat: String?,
    val errorMessage: String?
)

class OnlineAccessMonitor(context: Context) {

    private val connectivityManager =
        context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    fun observeNetworkSnapshot(): Flow<Pair<Boolean, String>> = callbackFlow {
        fun readCurrent(): Pair<Boolean, String> {
            val active = connectivityManager.activeNetwork ?: return false to "Offline"
            val caps = connectivityManager.getNetworkCapabilities(active) ?: return false to "Offline"
            val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            val validated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            val transport = when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile Data"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                else -> "Network"
            }
            return (hasInternet && validated) to if (hasInternet && validated) transport else "No Internet"
        }

        trySend(readCurrent())

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(readCurrent())
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                trySend(readCurrent())
            }

            override fun onLost(network: Network) {
                trySend(readCurrent())
            }
        }

        connectivityManager.registerDefaultNetworkCallback(callback)
        awaitClose {
            runCatching { connectivityManager.unregisterNetworkCallback(callback) }
        }
    }.distinctUntilChanged()

    suspend fun probeOnlineAccess(): OnlineProbeResult = withContext(Dispatchers.IO) {
        val endpoints = listOf(
            "https://clients3.google.com/generate_204",
            "https://www.gstatic.com/generate_204"
        )
        var lastError: String? = null

        for (endpoint in endpoints) {
            var connection: HttpURLConnection? = null
            try {
                val startNs = System.nanoTime()
                connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "HEAD"
                    connectTimeout = 4_000
                    readTimeout = 4_000
                    useCaches = false
                }
                val code = connection.responseCode
                val rttMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                if (code in 200..299) {
                    val serverDateMillis = connection.date.takeIf { it > 0L } ?: System.currentTimeMillis()
                    val eatFormatter = SimpleDateFormat("HH:mm:ss 'EAT'", Locale.US).apply {
                        timeZone = TimeZone.getTimeZone("Africa/Kampala")
                    }
                    return@withContext OnlineProbeResult(
                        reachable = true,
                        latencyMs = rttMs,
                        serverTimeEat = eatFormatter.format(Date(serverDateMillis)),
                        errorMessage = null
                    )
                } else {
                    lastError = "HTTP $code from online beacon"
                }
            } catch (e: Exception) {
                lastError = e.localizedMessage ?: "Unable to reach online servers"
            } finally {
                connection?.disconnect()
            }
        }

        OnlineProbeResult(
            reachable = false,
            latencyMs = null,
            serverTimeEat = null,
            errorMessage = lastError ?: "No internet connection"
        )
    }
}
