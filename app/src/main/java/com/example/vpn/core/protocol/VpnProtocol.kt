package com.example.vpn.core.protocol

import java.net.InetAddress
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets

/**
 * Binary wire protocol specification for Java VPN.
 *
 * Header Format:
 * [0..3] Magic Bytes: 0x56504E31 ("VPN1")
 * [4]    Packet Type (1 byte)
 * [5..]  Type-specific payload
 */
enum class PacketType(val code: Byte) {
    HANDSHAKE_INIT(0x01),
    HANDSHAKE_RESP(0x02),
    DATA_PACKET(0x03),
    KEEPALIVE_PING(0x04),
    KEEPALIVE_PONG(0x05),
    DISCONNECT(0x06),
    REKEY_INIT(0x07),
    REKEY_RESP(0x08);

    companion object {
        fun fromCode(code: Byte): PacketType? {
            return entries.firstOrNull { it.code == code }
        }
    }
}

object VpnProtocol {
    const val MAGIC_HEADER: Int = 0x56504E31 // "VPN1" in ASCII
    const val HEADER_MIN_SIZE = 5
    const val DATA_HEADER_SIZE = 1 + 4 + 8 // Type (1) + SessionId (4) + SeqNum (8) = 13 bytes
    const val DEFAULT_MTU = 1420
    const val MAX_PACKET_SIZE = 2048

    /**
     * Serializes a Handshake Init message.
     */
    fun buildHandshakeInit(
        clientId: String,
        ephemeralPubKey: ByteArray,
        clientRandom: ByteArray,
        timestamp: Long,
        pskKey: ByteArray
    ): ByteArray {
        val clientBytes = clientId.toByteArray(StandardCharsets.UTF_8)
        val buffer = ByteBuffer.allocate(4 + 1 + 2 + clientBytes.size + 2 + ephemeralPubKey.size + clientRandom.size + 8 + 32)
        buffer.putInt(MAGIC_HEADER)
        buffer.put(PacketType.HANDSHAKE_INIT.code)

        buffer.putShort(clientBytes.size.toShort())
        buffer.put(clientBytes)

        buffer.putShort(ephemeralPubKey.size.toShort())
        buffer.put(ephemeralPubKey)

        buffer.put(clientRandom) // 32 bytes
        buffer.putLong(timestamp)

        // Compute HMAC over the message content up to this point
        val content = buffer.array().copyOf(buffer.position())
        val hmac = com.example.vpn.core.crypto.VpnCrypto.computeHmac(pskKey, content)
        buffer.put(hmac)

        return buffer.array()
    }

    /**
     * Parsed Handshake Init.
     */
    data class ParsedHandshakeInit(
        val clientId: String,
        val ephemeralPubKey: ByteArray,
        val clientRandom: ByteArray,
        val timestamp: Long,
        val hmac: ByteArray
    )

    fun parseHandshakeInit(buffer: ByteBuffer, pskKey: ByteArray): ParsedHandshakeInit? {
        if (buffer.remaining() < 4 + 1 + 2 + 2 + 32 + 8 + 32) return null
        val magic = buffer.getInt()
        if (magic != MAGIC_HEADER) return null
        val type = buffer.get()
        if (type != PacketType.HANDSHAKE_INIT.code) return null

        val startPos = 0
        val clientLen = buffer.getShort().toInt() and 0xFFFF
        if (buffer.remaining() < clientLen + 2) return null
        val clientBytes = ByteArray(clientLen)
        buffer.get(clientBytes)
        val clientId = String(clientBytes, StandardCharsets.UTF_8)

        val keyLen = buffer.getShort().toInt() and 0xFFFF
        if (buffer.remaining() < keyLen + 32 + 8 + 32) return null
        val pubKey = ByteArray(keyLen)
        buffer.get(pubKey)

        val clientRandom = ByteArray(32)
        buffer.get(clientRandom)

        val timestamp = buffer.getLong()
        val contentEndPos = buffer.position()

        val hmac = ByteArray(32)
        buffer.get(hmac)

        // Verify HMAC
        val content = ByteArray(contentEndPos)
        System.arraycopy(buffer.array(), startPos, content, 0, contentEndPos)
        val expectedHmac = com.example.vpn.core.crypto.VpnCrypto.computeHmac(pskKey, content)

        if (!com.example.vpn.core.crypto.VpnCrypto.constantTimeEquals(hmac, expectedHmac)) {
            return null // Invalid authentication tag
        }

        return ParsedHandshakeInit(clientId, pubKey, clientRandom, timestamp, hmac)
    }

    /**
     * Serializes a Handshake Response message.
     */
    fun buildHandshakeResponse(
        sessionId: Int,
        serverEphemeralPubKey: ByteArray,
        serverRandom: ByteArray,
        virtualIp: String,
        subnetMask: String,
        dnsServer: String,
        mtu: Int,
        pskKey: ByteArray
    ): ByteArray {
        val vipBytes = InetAddress.getByName(virtualIp).address
        val maskBytes = InetAddress.getByName(subnetMask).address
        val dnsBytes = InetAddress.getByName(dnsServer).address

        val buffer = ByteBuffer.allocate(4 + 1 + 4 + 2 + serverEphemeralPubKey.size + serverRandom.size + 4 + 4 + 4 + 2 + 32)
        buffer.putInt(MAGIC_HEADER)
        buffer.put(PacketType.HANDSHAKE_RESP.code)
        buffer.putInt(sessionId)

        buffer.putShort(serverEphemeralPubKey.size.toShort())
        buffer.put(serverEphemeralPubKey)
        buffer.put(serverRandom) // 32 bytes

        buffer.put(vipBytes) // 4 bytes
        buffer.put(maskBytes) // 4 bytes
        buffer.put(dnsBytes) // 4 bytes
        buffer.putShort(mtu.toShort()) // 2 bytes

        val content = buffer.array().copyOf(buffer.position())
        val hmac = com.example.vpn.core.crypto.VpnCrypto.computeHmac(pskKey, content)
        buffer.put(hmac)

        return buffer.array()
    }

    data class ParsedHandshakeResponse(
        val sessionId: Int,
        val serverEphemeralPubKey: ByteArray,
        val serverRandom: ByteArray,
        val virtualIp: String,
        val subnetMask: String,
        val dnsServer: String,
        val mtu: Int
    )

    fun parseHandshakeResponse(buffer: ByteBuffer, pskKey: ByteArray): ParsedHandshakeResponse? {
        if (buffer.remaining() < 4 + 1 + 4 + 2 + 32 + 4 + 4 + 4 + 2 + 32) return null
        val magic = buffer.getInt()
        if (magic != MAGIC_HEADER) return null
        val type = buffer.get()
        if (type != PacketType.HANDSHAKE_RESP.code) return null

        val sessionId = buffer.getInt()

        val keyLen = buffer.getShort().toInt() and 0xFFFF
        if (buffer.remaining() < keyLen + 32 + 4 + 4 + 4 + 2 + 32) return null
        val pubKey = ByteArray(keyLen)
        buffer.get(pubKey)

        val serverRandom = ByteArray(32)
        buffer.get(serverRandom)

        val vipBytes = ByteArray(4)
        buffer.get(vipBytes)
        val virtualIp = InetAddress.getByAddress(vipBytes).hostAddress ?: "10.8.0.2"

        val maskBytes = ByteArray(4)
        buffer.get(maskBytes)
        val subnetMask = InetAddress.getByAddress(maskBytes).hostAddress ?: "255.255.255.0"

        val dnsBytes = ByteArray(4)
        buffer.get(dnsBytes)
        val dnsServer = InetAddress.getByAddress(dnsBytes).hostAddress ?: "1.1.1.1"

        val mtu = buffer.getShort().toInt() and 0xFFFF
        val contentEndPos = buffer.position()

        val hmac = ByteArray(32)
        buffer.get(hmac)

        val content = ByteArray(contentEndPos)
        System.arraycopy(buffer.array(), 0, content, 0, contentEndPos)
        val expectedHmac = com.example.vpn.core.crypto.VpnCrypto.computeHmac(pskKey, content)

        if (!com.example.vpn.core.crypto.VpnCrypto.constantTimeEquals(hmac, expectedHmac)) {
            return null
        }

        return ParsedHandshakeResponse(sessionId, pubKey, serverRandom, virtualIp, subnetMask, dnsServer, mtu)
    }

    /**
     * Builds an Encrypted Data Packet.
     * Wire format: [Magic: 4 bytes] [Type: 0x03] [SessionId: 4 bytes] [SequenceNumber: 8 bytes] [AES-GCM Ciphertext + 16-byte Tag]
     */
    fun buildEncryptedDataPacket(
        sessionId: Int,
        sequenceNumber: Long,
        key: ByteArray,
        ivSalt: ByteArray,
        ipPayload: ByteArray,
        offset: Int,
        length: Int
    ): ByteArray {
        val aad = ByteBuffer.allocate(4 + 1 + 4 + 8)
        aad.putInt(MAGIC_HEADER)
        aad.put(PacketType.DATA_PACKET.code)
        aad.putInt(sessionId)
        aad.putLong(sequenceNumber)
        val aadBytes = aad.array()

        val nonce = com.example.vpn.core.crypto.VpnCrypto.buildNonce(ivSalt, sequenceNumber)
        val encrypted = com.example.vpn.core.crypto.VpnCrypto.encrypt(key, nonce, aadBytes, ipPayload, offset, length)

        val packet = ByteBuffer.allocate(aadBytes.size + encrypted.size)
        packet.put(aadBytes)
        packet.put(encrypted)
        return packet.array()
    }

    /**
     * Builds a Keepalive Ping packet.
     */
    fun buildKeepalivePing(sessionId: Int, sequenceNumber: Long): ByteArray {
        val buffer = ByteBuffer.allocate(4 + 1 + 4 + 8 + 8)
        buffer.putInt(MAGIC_HEADER)
        buffer.put(PacketType.KEEPALIVE_PING.code)
        buffer.putInt(sessionId)
        buffer.putLong(sequenceNumber)
        buffer.putLong(System.currentTimeMillis())
        return buffer.array()
    }

    /**
     * Builds a Keepalive Pong packet.
     */
    fun buildKeepalivePong(sessionId: Int, sequenceNumber: Long, pingTimestamp: Long): ByteArray {
        val buffer = ByteBuffer.allocate(4 + 1 + 4 + 8 + 8)
        buffer.putInt(MAGIC_HEADER)
        buffer.put(PacketType.KEEPALIVE_PONG.code)
        buffer.putInt(sessionId)
        buffer.putLong(sequenceNumber)
        buffer.putLong(pingTimestamp)
        return buffer.array()
    }

    /**
     * Builds a Disconnect message.
     */
    fun buildDisconnect(sessionId: Int, reasonCode: Byte): ByteArray {
        val buffer = ByteBuffer.allocate(4 + 1 + 4 + 1)
        buffer.putInt(MAGIC_HEADER)
        buffer.put(PacketType.DISCONNECT.code)
        buffer.putInt(sessionId)
        buffer.put(reasonCode)
        return buffer.array()
    }
}
