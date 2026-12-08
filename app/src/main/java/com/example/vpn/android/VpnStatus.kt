package com.example.vpn.android

/**
 * UI State and statistics model for active VPN connection.
 */
data class VpnStatus(
    val state: State = State.DISCONNECTED,
    val serverName: String = "Disconnected",
    val serverHost: String = "",
    val virtualIp: String = "0.0.0.0",
    val dns: String = "1.1.1.1",
    val mtu: Int = 1420,
    val latencyMs: Long = 0,
    val uploadSpeedBps: Long = 0,
    val downloadSpeedBps: Long = 0,
    val totalBytesSent: Long = 0,
    val totalBytesReceived: Long = 0,
    val packetsSent: Long = 0,
    val packetsReceived: Long = 0,
    val sessionDurationSeconds: Long = 0,
    val message: String = "Traffic is not tunneled."
) {
    enum class State {
        DISCONNECTED,
        CONNECTING,
        HANDSHAKING,
        CONNECTED,
        RECONNECTING,
        ERROR
    }

    val isConnected: Boolean
        get() = state == State.CONNECTED

    val formattedUploadSpeed: String
        get() = formatBytesPerSec(uploadSpeedBps)

    val formattedDownloadSpeed: String
        get() = formatBytesPerSec(downloadSpeedBps)

    val formattedBytesSent: String
        get() = formatBytes(totalBytesSent)

    val formattedBytesReceived: String
        get() = formatBytes(totalBytesReceived)

    val formattedDuration: String
        get() {
            val hours = sessionDurationSeconds / 3600
            val minutes = (sessionDurationSeconds % 3600) / 60
            val seconds = sessionDurationSeconds % 60
            return if (hours > 0) {
                String.format("%02d:%02d:%02d", hours, minutes, seconds)
            } else {
                String.format("%02d:%02d", minutes, seconds)
            }
        }

    companion object {
        fun formatBytes(bytes: Long): String {
            if (bytes < 1024) return "$bytes B"
            val kb = bytes / 1024.0
            if (kb < 1024) return String.format("%.1f KB", kb)
            val mb = kb / 1024.0
            if (mb < 1024) return String.format("%.2f MB", mb)
            val gb = mb / 1024.0
            return String.format("%.2f GB", gb)
        }

        fun formatBytesPerSec(bps: Long): String {
            if (bps < 1024) return "$bps B/s"
            val kb = bps / 1024.0
            if (kb < 1024) return String.format("%.1f KB/s", kb)
            val mb = kb / 1024.0
            return String.format("%.2f MB/s", mb)
        }
    }
}

data class LogEntry(
    val timestamp: Long = System.currentTimeMillis(),
    val level: String, // INFO, WARN, ERROR, PACKET, CRYPTO
    val tag: String,
    val message: String
)
