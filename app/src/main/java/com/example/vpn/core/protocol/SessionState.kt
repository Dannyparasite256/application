package com.example.vpn.core.protocol

import com.example.vpn.core.crypto.AntiReplayWindow
import com.example.vpn.core.crypto.VpnCrypto
import java.net.SocketAddress
import java.util.concurrent.atomic.AtomicLong

/**
 * Manages active cryptographic session state for connected peers (Client or Server).
 */
class SessionState(
    val sessionId: Int,
    val clientId: String,
    val virtualIp: String,
    var remoteAddress: SocketAddress?,
    val txKey: ByteArray,
    val rxKey: ByteArray,
    val txSalt: ByteArray,
    val rxSalt: ByteArray
) {
    val txSequence = AtomicLong(1L)
    val antiReplayWindow = AntiReplayWindow(128)

    val createdAt = System.currentTimeMillis()
    var lastActiveTimestamp: Long = System.currentTimeMillis()

    val bytesSent = AtomicLong(0L)
    val bytesReceived = AtomicLong(0L)
    val packetsSent = AtomicLong(0L)
    val packetsReceived = AtomicLong(0L)

    var currentPingMs: Long = 0

    fun updateActivity() {
        lastActiveTimestamp = System.currentTimeMillis()
    }

    fun nextTxSequence(): Long = txSequence.getAndIncrement()

    fun recordTx(bytes: Int) {
        bytesSent.addAndGet(bytes.toLong())
        packetsSent.incrementAndGet()
        updateActivity()
    }

    fun recordRx(bytes: Int) {
        bytesReceived.addAndGet(bytes.toLong())
        packetsReceived.incrementAndGet()
        updateActivity()
    }

    fun wipe() {
        VpnCrypto.wipe(txKey)
        VpnCrypto.wipe(rxKey)
        VpnCrypto.wipe(txSalt)
        VpnCrypto.wipe(rxSalt)
    }
}
