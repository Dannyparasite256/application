package com.example.vpn.client

import com.example.vpn.core.crypto.AntiReplayWindow
import com.example.vpn.core.crypto.VpnCrypto
import com.example.vpn.core.protocol.PacketType
import com.example.vpn.core.protocol.SessionState
import com.example.vpn.core.protocol.VpnProtocol
import java.net.InetSocketAddress
import java.net.SocketAddress
import java.nio.ByteBuffer
import java.nio.channels.DatagramChannel
import java.security.KeyPair
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * High-Performance Java VPN Client Engine.
 *
 * Implements:
 * - NIO DatagramChannel tunnel
 * - Authenticated ECDH Diffie-Hellman handshake
 * - AES-256-GCM authenticated encryption/decryption
 * - Anti-replay protection
 * - Keepalive / Ping latency monitoring
 * - Automatic reconnection with backoff
 * - Interface with TUN/Virtual Network Device (raw IP packet transfer)
 */
class JavaVpnClient(
    val config: ClientConfig = ClientConfig(),
    private val onLogEvent: ((level: String, message: String) -> Unit)? = null
) {
    enum class ConnectionState {
        DISCONNECTED,
        CONNECTING,
        HANDSHAKING,
        CONNECTED,
        RECONNECTING,
        FAILED
    }

    var connectionState = ConnectionState.DISCONNECTED
        private set

    val isConnected: Boolean
        get() = connectionState == ConnectionState.CONNECTED

    private val isRunning = AtomicBoolean(false)
    private var channel: DatagramChannel? = null
    private var serverAddress: SocketAddress? = null
    private var clientKeyPair: KeyPair? = null
    private var activeSession: SessionState? = null

    var assignedVirtualIp: String? = null
        private set
    var assignedDns: String? = null
        private set
    var negotiatedMtu: Int = config.mtu
        private set

    val bytesSent = AtomicLong(0L)
    val bytesReceived = AtomicLong(0L)
    val packetsSent = AtomicLong(0L)
    val packetsReceived = AtomicLong(0L)
    var currentLatencyMs = AtomicLong(0L)

    private var receiverThread: Thread? = null
    private var scheduler: ScheduledExecutorService? = null
    private var reconnectAttempts = 0

    interface ClientEventListener {
        fun onStateChanged(state: ConnectionState, message: String)
        fun onTunnelEstablished(virtualIp: String, dns: String, mtu: Int)
        fun onPacketReceivedFromTunnel(ipPacketBytes: ByteArray)
        fun onLatencyUpdated(latencyMs: Long)
        fun onDisconnected(reason: String)
    }

    var eventListener: ClientEventListener? = null

    private fun log(level: String, msg: String) {
        onLogEvent?.invoke(level, msg)
    }

    private fun setState(state: ConnectionState, msg: String, detail: String = msg) {
        connectionState = state
        log("INFO", "Client State: $state - $detail")
        eventListener?.onStateChanged(state, msg)
    }

    @Synchronized
    fun connect() {
        if (isRunning.get()) return
        isRunning.set(true)
        reconnectAttempts = 0
        doConnect()
    }

    private fun doConnect() {
        setState(
            ConnectionState.CONNECTING,
            "Opening a private route.",
            "Connecting to ${config.serverHost}:${config.serverPort}"
        )

        try {
            serverAddress = InetSocketAddress(config.serverHost, config.serverPort)
            clientKeyPair = VpnCrypto.generateEcKeyPair()

            channel = DatagramChannel.open().apply {
                configureBlocking(true)
                connect(serverAddress)
                socket().receiveBufferSize = 2 * 1024 * 1024
                socket().sendBufferSize = 2 * 1024 * 1024
            }

            // Start UDP Receiver Loop
            receiverThread = Thread({ runReceiverLoop() }, "VpnClient-Receiver").apply {
                isDaemon = true
                start()
            }

            // Initiate Handshake
            initiateHandshake()

            // Start Keepalive & Healthcheck Scheduler
            scheduler = Executors.newSingleThreadScheduledExecutor().apply {
                scheduleAtFixedRate({ sendKeepalivePing() }, config.keepaliveIntervalSeconds.toLong(), config.keepaliveIntervalSeconds.toLong(), TimeUnit.SECONDS)
            }
        } catch (e: Exception) {
            log("ERROR", "Connection error: ${e.message}")
            handleConnectionFailure("Socket error: ${e.message}")
        }
    }

    private var clientRandom = ByteArray(32)

    private fun initiateHandshake() {
        setState(ConnectionState.HANDSHAKING, "Agreeing on keys.", "Negotiating cryptographic keys")
        clientRandom = VpnCrypto.randomBytes(32)

        val handshakeInit = VpnProtocol.buildHandshakeInit(
            clientId = config.clientId,
            ephemeralPubKey = clientKeyPair!!.public.encoded,
            clientRandom = clientRandom,
            timestamp = System.currentTimeMillis(),
            pskKey = config.pskBytes
        )

        try {
            channel?.send(ByteBuffer.wrap(handshakeInit), serverAddress)
        } catch (e: Exception) {
            log("ERROR", "Failed to send handshake init: ${e.message}")
        }
    }

    private fun runReceiverLoop() {
        val buffer = ByteBuffer.allocateDirect(VpnProtocol.MAX_PACKET_SIZE)

        while (isRunning.get()) {
            try {
                buffer.clear()
                val readBytes = channel?.read(buffer) ?: -1
                if (readBytes <= 0) continue

                buffer.flip()
                if (buffer.remaining() < VpnProtocol.HEADER_MIN_SIZE) continue

                bytesReceived.addAndGet(buffer.remaining().toLong())
                packetsReceived.incrementAndGet()

                val magic = buffer.getInt(0)
                if (magic != VpnProtocol.MAGIC_HEADER) continue

                val packetType = PacketType.fromCode(buffer.get(4)) ?: continue

                when (packetType) {
                    PacketType.HANDSHAKE_RESP -> handleHandshakeResponse(buffer)
                    PacketType.DATA_PACKET -> handleDataPacket(buffer)
                    PacketType.KEEPALIVE_PONG -> handleKeepalivePong(buffer)
                    PacketType.DISCONNECT -> handleDisconnect(buffer)
                    else -> {}
                }
            } catch (e: Exception) {
                if (isRunning.get()) {
                    log("WARN", "Receiver error: ${e.message}")
                    handleConnectionFailure("Receiver error: ${e.message}")
                    break
                }
            }
        }
    }

    private fun handleHandshakeResponse(buffer: ByteBuffer) {
        val parsed = VpnProtocol.parseHandshakeResponse(buffer, config.pskBytes)
        if (parsed == null) {
            log("ERROR", "Invalid handshake response / HMAC authentication failed!")
            handleConnectionFailure("Handshake verification failed")
            return
        }

        try {
            // Compute Shared Secret via ECDH
            val sharedSecret = VpnCrypto.computeSharedSecret(clientKeyPair!!.private, parsed.serverEphemeralPubKey)

            // Derive Symmetric Keys: Client TX = Client Key, Client RX = Server Key
            val derivedKeys = VpnCrypto.deriveSessionKeys(sharedSecret, clientRandom, parsed.serverRandom)
            VpnCrypto.wipe(sharedSecret)

            activeSession = SessionState(
                sessionId = parsed.sessionId,
                clientId = config.clientId,
                virtualIp = parsed.virtualIp,
                remoteAddress = serverAddress,
                txKey = derivedKeys.clientKey,
                rxKey = derivedKeys.serverKey,
                txSalt = derivedKeys.clientSalt,
                rxSalt = derivedKeys.serverSalt
            )

            assignedVirtualIp = parsed.virtualIp
            assignedDns = config.customDns ?: parsed.dnsServer
            negotiatedMtu = parsed.mtu

            reconnectAttempts = 0
            setState(
                ConnectionState.CONNECTED,
                "Traffic is inside the tunnel.",
                "Virtual IP: ${parsed.virtualIp}, DNS: $assignedDns, MTU: $negotiatedMtu"
            )
            eventListener?.onTunnelEstablished(parsed.virtualIp, assignedDns!!, negotiatedMtu)
        } catch (e: Exception) {
            log("ERROR", "Failed to finalize crypto handshake: ${e.message}")
            handleConnectionFailure("Crypto key negotiation error")
        }
    }

    private fun handleDataPacket(buffer: ByteBuffer) {
        val session = activeSession ?: return
        if (buffer.remaining() < VpnProtocol.DATA_HEADER_SIZE + 16) return

        buffer.position(5)
        val sessionId = buffer.getInt()
        if (sessionId != session.sessionId) return

        val seqNum = buffer.getLong()

        // Anti-replay check
        if (!session.antiReplayWindow.checkAndAdvance(seqNum)) {
            log("WARN", "Dropped replayed packet with seq $seqNum")
            return
        }

        val aad = ByteArray(13)
        buffer.position(0)
        buffer.get(aad, 0, 13)

        val ciphertextLen = buffer.remaining()
        val ciphertext = ByteArray(ciphertextLen)
        buffer.get(ciphertext)

        val nonce = VpnCrypto.buildNonce(session.rxSalt, seqNum)

        try {
            val decryptedIpPacket = VpnCrypto.decrypt(
                key = session.rxKey,
                nonce = nonce,
                associatedData = aad,
                ciphertext = ciphertext,
                offset = 0,
                length = ciphertextLen
            )

            session.recordRx(decryptedIpPacket.size)
            // Deliver decrypted IP packet to TUN interface
            eventListener?.onPacketReceivedFromTunnel(decryptedIpPacket)
        } catch (e: Exception) {
            log("WARN", "Data packet decryption failed: ${e.message}")
        }
    }

    /**
     * Called by TUN interface reader to send outgoing raw IP packet through the encrypted tunnel.
     */
    fun sendIpPacket(rawIpPacket: ByteArray, offset: Int = 0, length: Int = rawIpPacket.size) {
        val session = activeSession ?: return
        if (!isConnected) return

        val seq = session.nextTxSequence()
        val encrypted = VpnProtocol.buildEncryptedDataPacket(
            sessionId = session.sessionId,
            sequenceNumber = seq,
            key = session.txKey,
            ivSalt = session.txSalt,
            ipPayload = rawIpPacket,
            offset = offset,
            length = length
        )

        try {
            channel?.send(ByteBuffer.wrap(encrypted), serverAddress)
            session.recordTx(length)
            bytesSent.addAndGet(encrypted.size.toLong())
            packetsSent.incrementAndGet()
        } catch (e: Exception) {
            log("WARN", "Failed to send packet: ${e.message}")
        }
    }

    private fun sendKeepalivePing() {
        val session = activeSession ?: return
        if (!isConnected) return

        val seq = session.nextTxSequence()
        val pingBytes = VpnProtocol.buildKeepalivePing(session.sessionId, seq)
        try {
            channel?.send(ByteBuffer.wrap(pingBytes), serverAddress)
        } catch (_: Exception) {}
    }

    private fun handleKeepalivePong(buffer: ByteBuffer) {
        if (buffer.remaining() < 4 + 8 + 8) return
        buffer.position(5 + 4 + 8)
        val sentTime = buffer.getLong()
        val latency = Math.max(0, System.currentTimeMillis() - sentTime)
        currentLatencyMs.set(latency)
        activeSession?.currentPingMs = latency
        eventListener?.onLatencyUpdated(latency)
    }

    private fun handleDisconnect(buffer: ByteBuffer) {
        log("INFO", "Received disconnect signal from server.")
        handleConnectionFailure("Server requested disconnect")
    }

    private fun handleConnectionFailure(reason: String) {
        if (!isRunning.get()) return

        cleanupResources()

        if (config.autoReconnect && reconnectAttempts < config.maxReconnectAttempts) {
            reconnectAttempts++
            val backoffSeconds = Math.min(30, 2 * reconnectAttempts)
            setState(
                ConnectionState.RECONNECTING,
                "The route dropped. Trying again.",
                "Reconnecting in ${backoffSeconds}s (attempt $reconnectAttempts)"
            )

            Executors.newSingleThreadScheduledExecutor().schedule({
                if (isRunning.get()) {
                    doConnect()
                }
            }, backoffSeconds.toLong(), TimeUnit.SECONDS)
        } else {
            setState(ConnectionState.FAILED, "Could not connect.", "Connection failed: $reason")
            eventListener?.onDisconnected(reason)
        }
    }

    @Synchronized
    fun disconnect() {
        if (!isRunning.getAndSet(false)) return

        setState(ConnectionState.DISCONNECTED, "Closing.", "Disconnecting")

        activeSession?.let { session ->
            try {
                val discBytes = VpnProtocol.buildDisconnect(session.sessionId, 0x00)
                channel?.send(ByteBuffer.wrap(discBytes), serverAddress)
            } catch (_: Exception) {}
            session.wipe()
        }

        cleanupResources()
        eventListener?.onDisconnected("User disconnected")
        setState(ConnectionState.DISCONNECTED, "Traffic is not tunneled.", "Disconnected")
    }

    private fun cleanupResources() {
        activeSession = null
        try {
            channel?.close()
        } catch (_: Exception) {}
        channel = null

        scheduler?.shutdownNow()
        scheduler = null

        receiverThread?.interrupt()
        receiverThread = null
    }
}
