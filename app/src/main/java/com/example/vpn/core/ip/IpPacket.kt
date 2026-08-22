package com.example.vpn.core.ip

import java.net.InetAddress
import java.nio.ByteBuffer

/**
 * High-performance IPv4 Packet parser and manipulator.
 *
 * Implements IPv4 header parsing, protocol inspection (TCP, UDP, ICMP),
 * checksum calculation, and packet routing inspection.
 */
class IpPacket(
    val rawBytes: ByteArray,
    val offset: Int = 0,
    val length: Int = rawBytes.size
) {
    val version: Int
    val headerLength: Int
    val totalLength: Int
    val protocol: Int
    val sourceIp: String
    val destinationIp: String
    val ttl: Int

    init {
        val firstByte = rawBytes[offset].toInt() and 0xFF
        version = (firstByte ushr 4) and 0x0F
        headerLength = (firstByte and 0x0F) * 4

        if (version == 4 && length >= 20) {
            totalLength = ((rawBytes[offset + 2].toInt() and 0xFF) shl 8) or
                    (rawBytes[offset + 3].toInt() and 0xFF)
            ttl = rawBytes[offset + 8].toInt() and 0xFF
            protocol = rawBytes[offset + 9].toInt() and 0xFF

            val srcBytes = ByteArray(4)
            val dstBytes = ByteArray(4)
            System.arraycopy(rawBytes, offset + 12, srcBytes, 0, 4)
            System.arraycopy(rawBytes, offset + 16, dstBytes, 0, 4)

            sourceIp = InetAddress.getByAddress(srcBytes).hostAddress ?: "0.0.0.0"
            destinationIp = InetAddress.getByAddress(dstBytes).hostAddress ?: "0.0.0.0"
        } else {
            totalLength = length
            ttl = 0
            protocol = 0
            sourceIp = "0.0.0.0"
            destinationIp = "0.0.0.0"
        }
    }

    val isValidIpv4: Boolean
        get() = version == 4 && length >= 20 && totalLength in 20..length

    val protocolName: String
        get() = when (protocol) {
            1 -> "ICMP"
            6 -> "TCP"
            17 -> "UDP"
            else -> "IP-$protocol"
        }

    fun recalculateChecksum() {
        if (!isValidIpv4) return
        // Reset checksum field
        rawBytes[offset + 10] = 0
        rawBytes[offset + 11] = 0

        var sum = 0
        for (i in 0 until headerLength step 2) {
            val word = ((rawBytes[offset + i].toInt() and 0xFF) shl 8) or
                    (rawBytes[offset + i + 1].toInt() and 0xFF)
            sum += word
        }

        while ((sum ushr 16) > 0) {
            sum = (sum and 0xFFFF) + (sum ushr 16)
        }

        val checksum = (sum.inv()) and 0xFFFF
        rawBytes[offset + 10] = ((checksum ushr 8) and 0xFF).toByte()
        rawBytes[offset + 11] = (checksum and 0xFF).toByte()
    }

    override fun toString(): String {
        return "IPv4 [Proto=$protocolName, Src=$sourceIp -> Dst=$destinationIp, Len=$totalLength, TTL=$ttl]"
    }
}
