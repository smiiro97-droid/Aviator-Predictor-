package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.network.OnlineAccessMonitor
import com.example.data.network.OnlineStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ConnectivityViewModel(application: Application) : AndroidViewModel(application) {

    private val onlineMonitor = OnlineAccessMonitor(application)
    private val _onlineStatus = MutableStateFlow(OnlineStatus())
    val onlineStatus: StateFlow<OnlineStatus> = _onlineStatus.asStateFlow()

    init {
        viewModelScope.launch {
            onlineMonitor.observeNetworkSnapshot().collect { (available, transport) ->
                if (!available) {
                    _onlineStatus.value = OnlineStatus(
                        isNetworkAvailable = false,
                        isServerReachable = false,
                        isChecking = false,
                        transportLabel = transport,
                        errorMessage = "Device is offline. Enable Wi-Fi or mobile data."
                    )
                } else {
                    verifyOnlineConnectivity(transport)
                }
            }
        }

        viewModelScope.launch {
            while (true) {
                delay(30_000L)
                val current = _onlineStatus.value
                if (current.isNetworkAvailable && !current.isChecking) {
                    verifyOnlineConnectivity(current.transportLabel, silent = true)
                }
            }
        }
    }

    fun retryOnlineCheck() {
        viewModelScope.launch {
            verifyOnlineConnectivity(_onlineStatus.value.transportLabel)
        }
    }

    private suspend fun verifyOnlineConnectivity(
        transportLabel: String,
        silent: Boolean = false
    ) {
        if (!silent) {
            _onlineStatus.update {
                it.copy(
                    isNetworkAvailable = true,
                    isChecking = true,
                    transportLabel = transportLabel,
                    errorMessage = null
                )
            }
        }
        val probe = onlineMonitor.probeOnlineAccess()
        _onlineStatus.value = OnlineStatus(
            isNetworkAvailable = true,
            isServerReachable = probe.reachable,
            isChecking = false,
            latencyMs = probe.latencyMs,
            serverTimeEat = probe.serverTimeEat,
            transportLabel = transportLabel,
            errorMessage = probe.errorMessage
        )
    }
}
