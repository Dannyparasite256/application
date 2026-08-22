package com.example.vpn.android

import android.content.Context
import android.content.Intent
import android.net.VpnService
import com.example.vpn.server.JavaVpnServer
import com.example.vpn.server.ServerConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Collections
import java.util.concurrent.atomic.AtomicLong

/**
 * Singleton Controller for Java VPN application state, metrics calculation, and embedded server testing.
 */
object VpnManager {
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    private val _vpnStatus = MutableStateFlow(VpnStatus())
    val vpnStatus: StateFlow<VpnStatus> = _vpnStatus.asStateFlow()

    private val _logs = MutableStateFlow<List<LogEntry>>(emptyList())
    val logs: StateFlow<List<LogEntry>> = _logs.asStateFlow()

    private val maxLogs = 200
    private val logList = Collections.synchronizedList(mutableListOf<LogEntry>())

    // Embedded Server Controller (for hosting a Java VPN Server on device / testing)
    private var embeddedServer: JavaVpnServer? = null
    private val _isEmbeddedServerRunning = MutableStateFlow(false)
    val isEmbeddedServerRunning: StateFlow<Boolean> = _isEmbeddedServerRunning.asStateFlow()

    private val _embeddedServerClients = MutableStateFlow<List<String>>(emptyList())
    val embeddedServerClients: StateFlow<List<String>> = _embeddedServerClients.asStateFlow()

    private var lastBytesSent = 0L
    private var lastBytesReceived = 0L
    private var sessionStartTime = 0L

    init {
        // Periodic Throughput & Duration Speedometer Loop
        scope.launch {
            while (true) {
                delay(1000)
                val current = _vpnStatus.value
                if (current.isConnected) {
                    val duration = if (sessionStartTime > 0) (System.currentTimeMillis() - sessionStartTime) / 1000 else 0
                    val upBps = Math.max(0L, current.totalBytesSent - lastBytesSent)
                    val downBps = Math.max(0L, current.totalBytesReceived - lastBytesReceived)
                    lastBytesSent = current.totalBytesSent
                    lastBytesReceived = current.totalBytesReceived

                    _vpnStatus.update {
                        it.copy(
                            uploadSpeedBps = upBps,
                            downloadSpeedBps = downBps,
                            sessionDurationSeconds = duration
                        )
                    }
                } else {
                    lastBytesSent = 0L
                    lastBytesReceived = 0L
                }

                // Update embedded server clients
                embeddedServer?.let { server ->
                    if (server.isRunning.get()) {
                        val clients = server.getConnectedSessions().map {
                            "${it.clientId} (${it.virtualIp}) - ${it.remoteAddress}"
                        }
                        _embeddedServerClients.value = clients
                    }
                }
            }
        }
    }

    fun updateStatus(updater: (VpnStatus) -> VpnStatus) {
        _vpnStatus.update { old ->
            val newStatus = updater(old)
            if (!old.isConnected && newStatus.isConnected) {
                sessionStartTime = System.currentTimeMillis()
            } else if (old.isConnected && !newStatus.isConnected) {
                sessionStartTime = 0L
            }
            newStatus
        }
    }

    fun addLog(level: String, tag: String, message: String) {
        val entry = LogEntry(level = level, tag = tag, message = message)
        logList.add(0, entry)
        if (logList.size > maxLogs) {
            logList.removeAt(logList.size - 1)
        }
        _logs.value = ArrayList(logList)
    }

    fun clearLogs() {
        logList.clear()
        _logs.value = emptyList()
    }

    /**
     * Prepares Android VPN Intent. Returns null if already prepared, or Intent for user confirmation dialog.
     */
    fun prepareVpn(context: Context): Intent? {
        return VpnService.prepare(context)
    }

    fun startVpn(
        context: Context,
        host: String,
        port: Int,
        psk: String,
        serverName: String,
        dns: String? = null,
        mtu: Int = 1420
    ) {
        val intent = Intent(context, AndroidVpnService::class.java).apply {
            action = AndroidVpnService.ACTION_CONNECT
            putExtra(AndroidVpnService.EXTRA_HOST, host)
            putExtra(AndroidVpnService.EXTRA_PORT, port)
            putExtra(AndroidVpnService.EXTRA_PSK, psk)
            putExtra(AndroidVpnService.EXTRA_SERVER_NAME, serverName)
            putExtra(AndroidVpnService.EXTRA_DNS, dns)
            putExtra(AndroidVpnService.EXTRA_MTU, mtu)
        }
        context.startService(intent)
    }

    fun stopVpn(context: Context) {
        val intent = Intent(context, AndroidVpnService::class.java).apply {
            action = AndroidVpnService.ACTION_DISCONNECT
        }
        context.startService(intent)
    }

    // --- Embedded Server Control ---

    fun startEmbeddedServer(port: Int = 51820, psk: String = "JavaVpnSecurePskSecretKey2026") {
        if (_isEmbeddedServerRunning.value) return

        try {
            val config = ServerConfig(
                listenPort = port,
                bindAddress = "0.0.0.0",
                pskSecret = psk
            )
            embeddedServer = JavaVpnServer(
                config = config,
                onLogEvent = { level, msg ->
                    addLog(level, "EmbeddedServer", msg)
                }
            ).apply {
                start()
            }
            _isEmbeddedServerRunning.value = true
            addLog("INFO", "EmbeddedServer", "Local Java VPN Server started on port $port")
        } catch (e: Exception) {
            addLog("ERROR", "EmbeddedServer", "Failed to start local server: ${e.message}")
        }
    }

    fun stopEmbeddedServer() {
        embeddedServer?.stop()
        embeddedServer = null
        _isEmbeddedServerRunning.value = false
        _embeddedServerClients.value = emptyList()
        addLog("INFO", "EmbeddedServer", "Local Java VPN Server stopped.")
    }
}
