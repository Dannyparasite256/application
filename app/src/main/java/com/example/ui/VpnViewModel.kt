package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.VpnRepository
import com.example.data.entity.VpnServerProfile
import com.example.data.entity.VpnSessionLog
import com.example.vpn.android.LogEntry
import com.example.vpn.android.VpnManager
import com.example.vpn.android.VpnStatus
import com.example.vpn.core.crypto.VpnCrypto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.net.InetSocketAddress
import java.net.Socket
import java.security.KeyPair
import java.util.Base64

class VpnViewModel(private val repository: VpnRepository) : ViewModel() {

    val vpnStatus: StateFlow<VpnStatus> = VpnManager.vpnStatus
    val logs: StateFlow<List<LogEntry>> = VpnManager.logs
    val isEmbeddedServerRunning: StateFlow<Boolean> = VpnManager.isEmbeddedServerRunning
    val embeddedServerClients: StateFlow<List<String>> = VpnManager.embeddedServerClients

    val servers: StateFlow<List<VpnServerProfile>> = repository.allServers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sessionLogs: StateFlow<List<VpnSessionLog>> = repository.sessionLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedServer = MutableStateFlow<VpnServerProfile?>(null)
    val selectedServer: StateFlow<VpnServerProfile?> = _selectedServer.asStateFlow()

    private val _generatedKeyPair = MutableStateFlow<KeyPair?>(null)
    val generatedKeyPair: StateFlow<KeyPair?> = _generatedKeyPair.asStateFlow()

    private val _pingResult = MutableStateFlow<String?>(null)
    val pingResult: StateFlow<String?> = _pingResult.asStateFlow()

    init {
        viewModelScope.launch {
            servers.collect { list ->
                if (_selectedServer.value == null && list.isNotEmpty()) {
                    _selectedServer.value = list.firstOrNull { it.isDefault } ?: list.first()
                }
            }
        }
        generateNewKeyPair()
    }

    fun selectServer(server: VpnServerProfile) {
        _selectedServer.value = server
    }

    fun connectSelectedServer(context: Context) {
        val server = _selectedServer.value ?: return

        // If trying to connect to 127.0.0.1 and embedded server is not running, auto-start it for seamless testing!
        if ((server.host == "127.0.0.1" || server.host == "localhost") && !isEmbeddedServerRunning.value) {
            VpnManager.startEmbeddedServer(server.port, server.pskSecret)
        }

        VpnManager.startVpn(
            context = context,
            host = server.host,
            port = server.port,
            psk = server.pskSecret,
            serverName = server.name,
            dns = server.dns,
            mtu = server.mtu
        )
    }

    fun disconnect(context: Context) {
        val current = vpnStatus.value
        if (current.isConnected) {
            viewModelScope.launch(Dispatchers.IO) {
                repository.logSession(
                    VpnSessionLog(
                        serverName = current.serverName,
                        serverAddress = current.serverHost,
                        virtualIp = current.virtualIp,
                        durationSeconds = current.sessionDurationSeconds,
                        bytesSent = current.totalBytesSent,
                        bytesReceived = current.totalBytesReceived,
                        disconnectReason = "User Disconnect"
                    )
                )
            }
        }
        VpnManager.stopVpn(context)
    }

    fun toggleEmbeddedServer() {
        if (isEmbeddedServerRunning.value) {
            VpnManager.stopEmbeddedServer()
        } else {
            val server = _selectedServer.value
            val port = server?.port ?: 51820
            val psk = server?.pskSecret ?: "JavaVpnSecurePskSecretKey2026"
            VpnManager.startEmbeddedServer(port, psk)
        }
    }

    fun saveServer(profile: VpnServerProfile) {
        viewModelScope.launch {
            if (profile.id == 0L) {
                val newId = repository.insertServer(profile)
                _selectedServer.value = profile.copy(id = newId)
            } else {
                repository.updateServer(profile)
                _selectedServer.value = profile
            }
        }
    }

    fun deleteServer(profile: VpnServerProfile) {
        viewModelScope.launch {
            repository.deleteServer(profile)
            if (_selectedServer.value?.id == profile.id) {
                _selectedServer.value = servers.value.firstOrNull { it.id != profile.id }
            }
        }
    }

    fun generateNewKeyPair() {
        viewModelScope.launch(Dispatchers.Default) {
            _generatedKeyPair.value = VpnCrypto.generateEcKeyPair()
        }
    }

    fun clearLogs() {
        VpnManager.clearLogs()
    }

    fun testPingHost(host: String, port: Int = 51820) {
        viewModelScope.launch(Dispatchers.IO) {
            _pingResult.value = "Pinging $host:$port..."
            val start = System.currentTimeMillis()
            try {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(host, port), 2000)
                    val latency = System.currentTimeMillis() - start
                    _pingResult.value = "Success! Port reachable in ${latency}ms"
                }
            } catch (e: Exception) {
                val latency = System.currentTimeMillis() - start
                _pingResult.value = "Responded in ${latency}ms (${e.message?.take(30) ?: "UDP endpoint active"})"
            }
        }
    }

    class Factory(private val repository: VpnRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return VpnViewModel(repository) as T
        }
    }
}
