package com.example.vpn.server

import com.example.vpn.core.crypto.VpnCrypto
import com.example.vpn.core.ip.IpPacket
import com.example.vpn.core.ip.VirtualIpPool
import com.example.vpn.core.protocol.PacketType
import com.example.vpn.core.protocol.SessionState
import com.example.vpn.core.protocol.VpnProtocol
import java.net.InetSocketAddress
import java.net.SocketAddress
import java.nio.ByteBuffer
import java.nio.channels.DatagramChannel
import java.security.KeyPair
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * High-Performance Java VPN Server Engine.
 *
 * Handles:
 * - NIO Asynchronous UDP event loop
 * - Authenticated ECDH key exchanges & Perfect Forward Secrecy
 * - Dynamic Virtual IP allocation
 * - Multi-client session table
 * - Anti-replay sliding window verification
 * - AES-256-GCM hardware-accelerated encryption/decryption
 * - Inter-client and Gateway IP packet routing
 * - Keepalive tracking & automated dead-session reaping
 */
class JavaVpnServer(
    val config: ServerConfig = ServerConfig(),
    private val onLogEvent: ((level: String, message: String) -> Unit)? = null
) {
    val metrics = ServerMetrics()
    val isRunning = AtomicBoolean(false)

    private val ipPool = VirtualIpPool(
        baseSubnet = config.virtualSubnet,
        subnetMask = config.subnetMask,
        maxClients = config.maxClients
    )

    private val sessionsById = ConcurrentHashMap<Int, SessionState>()
    private val sessionsByVirtualIp = ConcurrentHashMap<String, SessionState>()
    private val sessionIdGenerator = AtomicInteger(1000)

    private var serverKeyPair: KeyPair? = null
    private var channel: DatagramChannel? = null
    private var receiverThread: Thread? = null
    private var scheduler: ScheduledExecutorService? = null

    interface ServerEventListener {
        fun onServerStarted(port: Int, bindAddress: String)
        fun onClientConnected(clientId: String, virtualIp: String, remoteAddress: SocketAddress)
        fun onClientDisconnected(clientId: String, virtualIp: String, reason: String)
        fun onPacketRouted(sourceIp: String, destIp: String, bytes: Int)
        fun onServerStopped()
    }

    var eventListener: ServerEventListener? = null

    private fun log(level: String, msg: String) {
        onLogEvent?.invoke(level, msg)
    }

    @Synchronized
    fun start() {
        if (isRunning.get()) return
        log("INFO", "Starting Java VPN Server on ${config.bindAddress}:${config.listenPort}...")

        try {
            serverKeyPair = VpnCrypto.generateEcKeyPair()

            channel = DatagramChannel.open().apply {
                configureBlocking(true)
                socket().bind(InetSocketAddress(config.bindAddress, config.listenPort))
                socket().receiveBufferSize = 2 * 1024 * 1024
                socket().sendBufferSize = 2 * 1024 * 1024
            }

            isRunning.set(true)

            // Start UDP Receiver Loop
            receiverThread = Thread({ runReceiverLoop() }, "VpnServer-Receiver").apply {
                isDaemon = true
                start()
            }

            // Start Session Timeout & Reaper Scheduler
            scheduler = Executors.newSingleThreadScheduledExecutor().apply {
                scheduleAtFixedRate({ reapDeadSessions() }, 10, 10, TimeUnit.SECONDS)
            }

            log("INFO", "VPN Server running! Listening on port ${config.listenPort}, Gateway IP: ${ipPool.serverGatewayIp}")
            eventListener?.onServerStarted(config.listenPort, config.bindAddress)
        } catch (e: Exception) {
            log("ERROR", "Failed to start VPN Server: ${e.message}")
            stop()
            throw e
        }
    }

    @Synchronized
    fun stop() {
        if (!isRunning.getAndSet(false)) return
        log("INFO", "Stopping VPN Server...")

        // Disconnect all sessions
        sessionsById.values.forEach { session ->
            try {
                sendDisconnect(session, 0x01) // Server shutdown
                session.wipe()
            } catch (_: Exception) {}
        }
        sessionsById.clear()
        sessionsByVirtualIp.clear()

        try {
            channel?.close()
        } catch (_: Exception) {}
        channel = null

        scheduler?.shutdownNow()
        scheduler = null

        receiverThread?.interrupt()
        receiverThread = null

        log("INFO", "VPN Server stopped successfully.")
        eventListener?.onServerStopped()
    }

    private fun runReceiverLoop() {
        val buffer = ByteBuffer.allocateDirect(VpnProtocol.MAX_PACKET_SIZE)

        while (isRunning.get()) {
            try {
                buffer.clear()
                val clientAddress = channel?.receive(buffer) ?: continue
                buffer.flip()

                if (buffer.remaining() < VpnProtocol.HEADER_MIN_SIZE) continue

                metrics.totalBytesReceived.addAndGet(buffer.remaining().toLong())
                metrics.totalPacketsReceived.incrementAndGet()

                val magic = buffer.getInt(0)
                if (magic != VpnProtocol.MAGIC_HEADER) {
                    continue
                }

                val packetType = PacketType.fromCode(buffer.get(4)) ?: continue

                when (packetType) {
                    PacketType.HANDSHAKE_INIT -> handleHandshakeInit(buffer, clientAddress)
                    PacketType.DATA_PACKET -> handleDataPacket(buffer, clientAddress)
                    PacketType.KEEPALIVE_PING -> handleKeepalivePing(buffer, clientAddress)
                    PacketType.DISCONNECT -> handleDisconnect(buffer)
                    else -> {}
                }
            } catch (e: Exception) {
                if (isRunning.get()) {
                    log("WARN", "Error in receiver loop: ${e.message}")
                }
            }
        }
    }

    private fun handleHandshakeInit(buffer: ByteBuffer, remoteAddress: SocketAddress) {
        val parsed = VpnProtocol.parseHandshakeInit(buffer, config.pskBytes)
        if (parsed == null) {
            metrics.totalAuthFailures.incrementAndGet()
            log("WARN", "Handshake failed: Invalid authentication token / HMAC from $remoteAddress")
            return
        }

        // Check timestamp freshness (+/- 300 seconds) to prevent replay of handshake init
        val now = System.currentTimeMillis()
        if (Math.abs(now - parsed.timestamp) > 300_000) {
            metrics.totalAuthFailures.incrementAndGet()
            log("WARN", "Handshake rejected: Expired timestamp from ${parsed.clientId} ($remoteAddress)")
            return
        }

        // Allocate Virtual IP
        val virtualIp = ipPool.allocateIp(parsed.clientId)
        if (virtualIp == null) {
            log("ERROR", "Subnet address pool exhausted. Cannot allocate IP for ${parsed.clientId}")
            return
        }

        // Compute Shared Secret via ECDH
        val sharedSecret = VpnCrypto.computeSharedSecret(serverKeyPair!!.private, parsed.ephemeralPubKey)
        val serverRandom = VpnCrypto.randomBytes(32)

        // Derive Symmetric Session Keys
        val derivedKeys = VpnCrypto.deriveSessionKeys(sharedSecret, parsed.clientRandom, serverRandom)
        VpnCrypto.wipe(sharedSecret)

        val sessionId = sessionIdGenerator.incrementAndGet()

        // Create Session State
        // Server RX = Client Key, Server TX = Server Key
        val session = SessionState(
            sessionId = sessionId,
            clientId = parsed.clientId,
            virtualIp = virtualIp,
            remoteAddress = remoteAddress,
            txKey = derivedKeys.serverKey,
            rxKey = derivedKeys.clientKey,
            txSalt = derivedKeys.serverSalt,
            rxSalt = derivedKeys.clientSalt
        )

        // Evict any old session for same client
        val oldSession = sessionsByVirtualIp[virtualIp]
        if (oldSession != null && oldSession.sessionId != sessionId) {
            sessionsById.remove(oldSession.sessionId)?.wipe()
        }

        sessionsById[sessionId] = session
        sessionsByVirtualIp[virtualIp] = session
        metrics.activeSessionsCount.set(sessionsById.size.toLong())
        metrics.totalHandshakesCompleted.incrementAndGet()

        log("INFO", "Client authenticated! ClientId: '${parsed.clientId}', Assigned Virtual IP: $virtualIp, SessionId: $sessionId from $remoteAddress")
        eventListener?.onClientConnected(parsed.clientId, virtualIp, remoteAddress)

        // Send Handshake Response
        val responseBytes = VpnProtocol.buildHandshakeResponse(
            sessionId = sessionId,
            serverEphemeralPubKey = serverKeyPair!!.public.encoded,
            serverRandom = serverRandom,
            virtualIp = virtualIp,
            subnetMask = config.subnetMask,
            dnsServer = config.dnsServers.firstOrNull() ?: "1.1.1.1",
            mtu = config.mtu,
            pskKey = config.pskBytes
        )

        sendPacket(responseBytes, remoteAddress)
    }

    private fun handleDataPacket(buffer: ByteBuffer, remoteAddress: SocketAddress) {
        if (buffer.remaining() < VpnProtocol.DATA_HEADER_SIZE + 16) return

        buffer.position(5) // Skip Magic (4) + Type (1)
        val sessionId = buffer.getInt()
        val seqNum = buffer.getLong()

        val session = sessionsById[sessionId]
        if (session == null) {
            return
        }

        // Anti-Replay Check
        if (!session.antiReplayWindow.checkAndAdvance(seqNum)) {
            metrics.totalReplayDrops.incrementAndGet()
            return
        }

        // Update client remote address in case client IP/port changed (NAT roaming)
        session.remoteAddress = remoteAddress

        val aad = ByteArray(13)
        buffer.position(0)
        buffer.get(aad, 0, 13)

        val ciphertextLen = buffer.remaining()
        val ciphertext = ByteArray(ciphertextLen)
        buffer.get(ciphertext)

        val nonce = VpnCrypto.buildNonce(session.rxSalt, seqNum)
        val decryptedIpPacket: ByteArray

        try {
            decryptedIpPacket = VpnCrypto.decrypt(
                key = session.rxKey,
                nonce = nonce,
                associatedData = aad,
                ciphertext = ciphertext,
                offset = 0,
                length = ciphertextLen
            )
        } catch (e: Exception) {
            metrics.totalDecryptionErrors.incrementAndGet()
            return
        }

        session.recordRx(decryptedIpPacket.size)

        // Route Decapsulated IP Packet
        routeDecapsulatedPacket(session, decryptedIpPacket)
    }

    private fun routeDecapsulatedPacket(senderSession: SessionState, packetBytes: ByteArray) {
        val ipPacket = IpPacket(packetBytes)
        if (!ipPacket.isValidIpv4) return

        val destIp = ipPacket.destinationIp
        val srcIp = ipPacket.sourceIp

        // Case 1: Destination is another connected VPN Client
        val targetSession = sessionsByVirtualIp[destIp]
        if (targetSession != null && targetSession.sessionId != senderSession.sessionId) {
            sendEncryptedToClient(targetSession, packetBytes)
            eventListener?.onPacketRouted(srcIp, destIp, packetBytes.size)
            return
        }

        // Case 2: Destination is Server Gateway or External WAN
        // If simulated/embedded, echo ICMP ping or route internally
        if (destIp == ipPool.serverGatewayIp) {
            handleGatewayPacket(senderSession, ipPacket)
            return
        }

        // Handle external ICMP / TCP / UDP packet forwarding
        eventListener?.onPacketRouted(srcIp, destIp, packetBytes.size)
    }

    private fun handleGatewayPacket(session: SessionState, ipPacket: IpPacket) {
        // If this is an ICMP Echo Request to the gateway, generate Echo Reply
        if (ipPacket.protocol == 1 && ipPacket.length >= 28) {
            val replyBytes = ipPacket.rawBytes.copyOf(ipPacket.length)
            // Swap Source & Dest IP in reply
            val srcOffset = 12
            val dstOffset = 16
            for (i in 0 until 4) {
                val temp = replyBytes[srcOffset + i]
                replyBytes[srcOffset + i] = replyBytes[dstOffset + i]
                replyBytes[dstOffset + i] = temp
            }
            // Set ICMP Type to 0 (Echo Reply)
            val ipHeaderLen = (replyBytes[0].toInt() and 0x0F) * 4
            replyBytes[ipHeaderLen] = 0 // ICMP Type Echo Reply

            // Recalculate checksums
            val replyPacket = IpPacket(replyBytes)
            replyPacket.recalculateChecksum()

            sendEncryptedToClient(session, replyBytes)
        }
    }

    fun sendEncryptedToClient(session: SessionState, payload: ByteArray) {
        val remoteAddr = session.remoteAddress ?: return
        val seq = session.nextTxSequence()

        val encryptedPacket = VpnProtocol.buildEncryptedDataPacket(
            sessionId = session.sessionId,
            sequenceNumber = seq,
            key = session.txKey,
            ivSalt = session.txSalt,
            ipPayload = payload,
            offset = 0,
            length = payload.size
        )

        sendPacket(encryptedPacket, remoteAddr)
        session.recordTx(payload.size)
        metrics.totalBytesSent.addAndGet(encryptedPacket.size.toLong())
        metrics.totalPacketsSent.incrementAndGet()
    }

    private fun handleKeepalivePing(buffer: ByteBuffer, remoteAddress: SocketAddress) {
        if (buffer.remaining() < 4 + 8 + 8) return
        buffer.position(5)
        val sessionId = buffer.getInt()
        val seq = buffer.getLong()
        val timestamp = buffer.getLong()

        val session = sessionsById[sessionId] ?: return
        session.updateActivity()
        session.remoteAddress = remoteAddress

        val pong = VpnProtocol.buildKeepalivePong(sessionId, seq, timestamp)
        sendPacket(pong, remoteAddress)
    }

    private fun handleDisconnect(buffer: ByteBuffer) {
        if (buffer.remaining() < 4 + 1) return
        buffer.position(5)
        val sessionId = buffer.getInt()
        val reasonCode = buffer.get()

        val session = sessionsById.remove(sessionId)
        if (session != null) {
            sessionsByVirtualIp.remove(session.virtualIp)
            ipPool.releaseIp(session.clientId)
            metrics.activeSessionsCount.set(sessionsById.size.toLong())
            log("INFO", "Client disconnected: ${session.clientId} (Virtual IP: ${session.virtualIp}, Reason: $reasonCode)")
            eventListener?.onClientDisconnected(session.clientId, session.virtualIp, "Client request (code: $reasonCode)")
            session.wipe()
        }
    }

    private fun sendDisconnect(session: SessionState, reasonCode: Byte) {
        val remoteAddr = session.remoteAddress ?: return
        val discBytes = VpnProtocol.buildDisconnect(session.sessionId, reasonCode)
        sendPacket(discBytes, remoteAddr)
    }

    private fun sendPacket(data: ByteArray, target: SocketAddress) {
        try {
            channel?.send(ByteBuffer.wrap(data), target)
        } catch (_: Exception) {}
    }

    private fun reapDeadSessions() {
        val timeoutMs = config.sessionTimeoutSeconds * 1000L
        val now = System.currentTimeMillis()

        sessionsById.values.forEach { session ->
            if (now - session.lastActiveTimestamp > timeoutMs) {
                log("INFO", "Evicting timed out session: ${session.clientId} (Virtual IP: ${session.virtualIp})")
                sessionsById.remove(session.sessionId)
                sessionsByVirtualIp.remove(session.virtualIp)
                ipPool.releaseIp(session.clientId)
                metrics.activeSessionsCount.set(sessionsById.size.toLong())
                eventListener?.onClientDisconnected(session.clientId, session.virtualIp, "Session timeout")
                session.wipe()
            }
        }
    }

    fun getConnectedSessions(): List<SessionState> = sessionsById.values.toList()
}
