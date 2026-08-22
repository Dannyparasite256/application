package com.example.vpn.server

import java.util.concurrent.atomic.AtomicLong

/**
 * Real-time operational metrics and diagnostic statistics for the VPN Server.
 */
class ServerMetrics {
    val totalBytesReceived = AtomicLong(0L)
    val totalBytesSent = AtomicLong(0L)
    val totalPacketsReceived = AtomicLong(0L)
    val totalPacketsSent = AtomicLong(0L)
    val activeSessionsCount = AtomicLong(0L)
    val totalHandshakesCompleted = AtomicLong(0L)
    val totalAuthFailures = AtomicLong(0L)
    val totalReplayDrops = AtomicLong(0L)
    val totalDecryptionErrors = AtomicLong(0L)
    val startTime = System.currentTimeMillis()

    val uptimeSeconds: Long
        get() = (System.currentTimeMillis() - startTime) / 1000

    fun reset() {
        totalBytesReceived.set(0)
        totalBytesSent.set(0)
        totalPacketsReceived.set(0)
        totalPacketsSent.set(0)
        totalHandshakesCompleted.set(0)
        totalAuthFailures.set(0)
        totalReplayDrops.set(0)
        totalDecryptionErrors.set(0)
    }
}
