package com.example

import com.example.vpn.core.crypto.AntiReplayWindow
import com.example.vpn.core.crypto.VpnCrypto
import com.example.vpn.core.ip.IpPacket
import com.example.vpn.core.ip.VirtualIpPool
import com.example.vpn.core.protocol.PacketType
import com.example.vpn.core.protocol.VpnProtocol
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets

class VpnSecurityTest {

    @Test
    fun testEcdhKeyExchangeAndDerivation() {
        val clientPair = VpnCrypto.generateEcKeyPair()
        val serverPair = VpnCrypto.generateEcKeyPair()

        val clientShared = VpnCrypto.computeSharedSecret(clientPair.private, serverPair.public.encoded)
        val serverShared = VpnCrypto.computeSharedSecret(serverPair.private, clientPair.public.encoded)

        assertArrayEquals("ECDH shared secrets must match", clientShared, serverShared)

        val clientRandom = VpnCrypto.randomBytes(32)
        val serverRandom = VpnCrypto.randomBytes(32)

        val clientDerived = VpnCrypto.deriveSessionKeys(clientShared, clientRandom, serverRandom)
        val serverDerived = VpnCrypto.deriveSessionKeys(serverShared, clientRandom, serverRandom)

        assertArrayEquals(clientDerived.clientKey, serverDerived.clientKey)
        assertArrayEquals(clientDerived.serverKey, serverDerived.serverKey)
        assertArrayEquals(clientDerived.clientSalt, serverDerived.clientSalt)
        assertArrayEquals(clientDerived.serverSalt, serverDerived.serverSalt)
    }

    @Test
    fun testAes256GcmEncryptionDecryption() {
        val key = VpnCrypto.randomBytes(32)
        val salt = VpnCrypto.randomBytes(12)
        val seq = 42L
        val nonce = VpnCrypto.buildNonce(salt, seq)
        val aad = "JavaVPN-AAD-Header".toByteArray(StandardCharsets.UTF_8)
        val payload = "GET / HTTP/1.1\r\nHost: example.com\r\n\r\n".toByteArray(StandardCharsets.UTF_8)

        val ciphertext = VpnCrypto.encrypt(key, nonce, aad, payload, 0, payload.size)
        assertTrue(ciphertext.size >= payload.size + 16) // Includes 16-byte GCM auth tag

        val decrypted = VpnCrypto.decrypt(key, nonce, aad, ciphertext, 0, ciphertext.size)
        assertArrayEquals(payload, decrypted)
    }

    @Test
    fun testAntiReplaySlidingWindow() {
        val window = AntiReplayWindow(128)

        // Accept first packet
        assertTrue(window.checkAndAdvance(1))
        // Reject duplicate
        assertFalse(window.checkAndAdvance(1))

        // In-order advancement
        assertTrue(window.checkAndAdvance(2))
        assertTrue(window.checkAndAdvance(10))

        // Out-of-order within window
        assertTrue(window.checkAndAdvance(5))
        assertFalse(window.checkAndAdvance(5)) // Duplicate

        // Advance far ahead
        assertTrue(window.checkAndAdvance(200))
        assertFalse(window.checkAndAdvance(10)) // Too old (diff = 190 > 128)
        assertTrue(window.checkAndAdvance(195)) // Inside new window
        assertFalse(window.checkAndAdvance(195)) // Duplicate
    }

    @Test
    fun testHandshakeFramingAndHmacVerification() {
        val psk = "TestPskSecretKey2026".toByteArray(StandardCharsets.UTF_8)
        val clientPair = VpnCrypto.generateEcKeyPair()
        val clientRandom = VpnCrypto.randomBytes(32)
        val timestamp = System.currentTimeMillis()

        val initBytes = VpnProtocol.buildHandshakeInit(
            clientId = "test-client-1",
            ephemeralPubKey = clientPair.public.encoded,
            clientRandom = clientRandom,
            timestamp = timestamp,
            pskKey = psk
        )

        val buffer = ByteBuffer.wrap(initBytes)
        val parsed = VpnProtocol.parseHandshakeInit(buffer, psk)

        assertNotNull(parsed)
        assertEquals("test-client-1", parsed?.clientId)
        assertEquals(timestamp, parsed?.timestamp)

        // Test with wrong PSK (should fail HMAC validation)
        val wrongPsk = "WrongKey123".toByteArray(StandardCharsets.UTF_8)
        val wrongBuffer = ByteBuffer.wrap(initBytes)
        val failedParsed = VpnProtocol.parseHandshakeInit(wrongBuffer, wrongPsk)
        assertNull("Should fail on invalid PSK", failedParsed)
    }

    @Test
    fun testIpPoolAllocation() {
        val pool = VirtualIpPool("10.8.0.0", "255.255.255.0", startHost = 2, maxClients = 10)
        assertEquals("10.8.0.1", pool.serverGatewayIp)

        val ip1 = pool.allocateIp("client-A")
        val ip2 = pool.allocateIp("client-B")
        assertEquals("10.8.0.2", ip1)
        assertEquals("10.8.0.3", ip2)

        pool.releaseIp("client-A")
        val ip3 = pool.allocateIp("client-C")
        assertEquals("10.8.0.2", ip3) // Re-allocated released IP
    }

    @Test
    fun testIpPacketParsing() {
        // Construct a synthetic IPv4 header (20 bytes)
        val header = ByteArray(20)
        header[0] = 0x45.toByte() // IPv4, Header Length = 5 (20 bytes)
        header[1] = 0x00.toByte() // TOS
        header[2] = 0x00.toByte() // Total Length high
        header[3] = 0x14.toByte() // Total Length low = 20
        header[8] = 64.toByte()   // TTL
        header[9] = 6.toByte()    // TCP protocol
        // Source: 10.8.0.2
        header[12] = 10.toByte()
        header[13] = 8.toByte()
        header[14] = 0.toByte()
        header[15] = 2.toByte()
        // Destination: 1.1.1.1
        header[16] = 1.toByte()
        header[17] = 1.toByte()
        header[18] = 1.toByte()
        header[19] = 1.toByte()

        val packet = IpPacket(header)
        assertTrue(packet.isValidIpv4)
        assertEquals("10.8.0.2", packet.sourceIp)
        assertEquals("1.1.1.1", packet.destinationIp)
        assertEquals("TCP", packet.protocolName)
        assertEquals(64, packet.ttl)

        packet.recalculateChecksum()
        assertTrue(packet.isValidIpv4)
    }
}
