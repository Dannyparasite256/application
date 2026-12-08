package com.example.vpn.android

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.vpn.client.ClientConfig
import com.example.vpn.client.JavaVpnClient
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Native Android VpnService implementation.
 *
 * Establishes real Android OS TUN virtual interface via `VpnService.Builder`,
 * and bridges IP packets between system TUN interface and the Java VPN encrypted tunnel.
 */
class AndroidVpnService : VpnService() {

    private var vpnInterface: ParcelFileDescriptor? = null
    private var vpnClient: JavaVpnClient? = null
    private var tunReaderThread: Thread? = null
    private var tunWriterStream: FileOutputStream? = null
    private val isServiceRunning = AtomicBoolean(false)

    companion object {
        const val ACTION_CONNECT = "com.example.vpn.CONNECT"
        const val ACTION_DISCONNECT = "com.example.vpn.DISCONNECT"
        const val EXTRA_HOST = "EXTRA_HOST"
        const val EXTRA_PORT = "EXTRA_PORT"
        const val EXTRA_PSK = "EXTRA_PSK"
        const val EXTRA_SERVER_NAME = "EXTRA_SERVER_NAME"
        const val EXTRA_DNS = "EXTRA_DNS"
        const val EXTRA_MTU = "EXTRA_MTU"
        const val CHANNEL_ID = "vpn_service_channel"
        const val NOTIFICATION_ID = 1010
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_CONNECT

        if (action == ACTION_DISCONNECT) {
            stopVpn()
            stopSelf()
            return START_NOT_STICKY
        }

        if (action == ACTION_CONNECT) {
            val host = intent?.getStringExtra(EXTRA_HOST) ?: "127.0.0.1"
            val port = intent?.getIntExtra(EXTRA_PORT, 51820) ?: 51820
            val psk = intent?.getStringExtra(EXTRA_PSK) ?: "JavaVpnSecurePskSecretKey2026"
            val serverName = intent?.getStringExtra(EXTRA_SERVER_NAME) ?: "Java VPN"
            val dns = intent?.getStringExtra(EXTRA_DNS)
            val mtu = intent?.getIntExtra(EXTRA_MTU, 1420) ?: 1420

            startForeground(NOTIFICATION_ID, buildNotification("Connecting to $serverName..."))
            startVpn(host, port, psk, serverName, dns, mtu)
        }

        return START_STICKY
    }

    private fun startVpn(
        host: String,
        port: Int,
        psk: String,
        serverName: String,
        dns: String?,
        mtu: Int
    ) {
        if (isServiceRunning.getAndSet(true)) {
            stopVpn()
            isServiceRunning.set(true)
        }

        VpnManager.updateStatus {
            it.copy(
                state = VpnStatus.State.CONNECTING,
                serverName = serverName,
                serverHost = "$host:$port",
                message = "Opening a private route."
            )
        }

        val config = ClientConfig(
            serverHost = host,
            serverPort = port,
            pskSecret = psk,
            mtu = mtu,
            customDns = dns
        )

        vpnClient = JavaVpnClient(
            config = config,
            onLogEvent = { level, msg ->
                VpnManager.addLog(level, "Client", msg)
            }
        ).apply {
            eventListener = object : JavaVpnClient.ClientEventListener {
                override fun onStateChanged(state: JavaVpnClient.ConnectionState, message: String) {
                    val mappedState = when (state) {
                        JavaVpnClient.ConnectionState.DISCONNECTED -> VpnStatus.State.DISCONNECTED
                        JavaVpnClient.ConnectionState.CONNECTING -> VpnStatus.State.CONNECTING
                        JavaVpnClient.ConnectionState.HANDSHAKING -> VpnStatus.State.HANDSHAKING
                        JavaVpnClient.ConnectionState.CONNECTED -> VpnStatus.State.CONNECTED
                        JavaVpnClient.ConnectionState.RECONNECTING -> VpnStatus.State.RECONNECTING
                        JavaVpnClient.ConnectionState.FAILED -> VpnStatus.State.ERROR
                    }
                    VpnManager.updateStatus {
                        it.copy(state = mappedState, message = message)
                    }
                    val note = when (mappedState) {
                        VpnStatus.State.CONNECTED -> "Protected · $serverName"
                        VpnStatus.State.CONNECTING, VpnStatus.State.HANDSHAKING -> "Connecting · $serverName"
                        VpnStatus.State.RECONNECTING -> "Reconnecting · $serverName"
                        else -> "Not connected"
                    }
                    updateNotification(note)
                }

                override fun onTunnelEstablished(virtualIp: String, dns: String, mtu: Int) {
                    try {
                        setupTunInterface(virtualIp, dns, mtu, serverName)
                    } catch (e: Exception) {
                        VpnManager.addLog("ERROR", "AndroidVpn", "Failed to configure Android TUN: ${e.message}")
                    }
                }

                override fun onPacketReceivedFromTunnel(ipPacketBytes: ByteArray) {
                    // Write decrypted raw IP packet into Android TUN interface
                    try {
                        tunWriterStream?.write(ipPacketBytes)
                    } catch (_: Exception) {}
                }

                override fun onLatencyUpdated(latencyMs: Long) {
                    VpnManager.updateStatus { it.copy(latencyMs = latencyMs) }
                }

                override fun onDisconnected(reason: String) {
                    stopVpn()
                }
            }
            connect()
        }
    }

    private fun setupTunInterface(virtualIp: String, dns: String, mtu: Int, serverName: String) {
        VpnManager.addLog("INFO", "AndroidVpn", "Configuring Android TUN interface (VIP=$virtualIp, DNS=$dns, MTU=$mtu)...")

        val builder = Builder()
            .addAddress(virtualIp, 24)
            .addRoute("0.0.0.0", 0)
            .addDnsServer(dns)
            .setMtu(mtu)
            .setSession("Java VPN - $serverName")
            .setBlocking(true)

        vpnInterface = builder.establish()

        if (vpnInterface == null) {
            VpnManager.addLog("ERROR", "AndroidVpn", "System denied VPN interface establishment.")
            stopVpn()
            return
        }

        tunWriterStream = FileOutputStream(vpnInterface!!.fileDescriptor)
        val tunReaderStream = FileInputStream(vpnInterface!!.fileDescriptor)

        // Start TUN Reader Loop
        tunReaderThread = Thread({
            val packetBuffer = ByteArray(mtu + 100)
            while (isServiceRunning.get()) {
                try {
                    val bytesRead = tunReaderStream.read(packetBuffer)
                    if (bytesRead > 0) {
                        // Pass raw outbound IP packet to encrypted tunnel
                        vpnClient?.sendIpPacket(packetBuffer, 0, bytesRead)
                    }
                } catch (e: Exception) {
                    if (isServiceRunning.get()) {
                        VpnManager.addLog("WARN", "AndroidVpn", "TUN read error: ${e.message}")
                    }
                    break
                }
            }
        }, "Android-TUN-Reader").apply {
            isDaemon = true
            start()
        }

        VpnManager.updateStatus {
            it.copy(
                state = VpnStatus.State.CONNECTED,
                virtualIp = virtualIp,
                dns = dns,
                mtu = mtu,
                message = "Traffic is inside the tunnel."
            )
        }
        updateNotification("Protected · $serverName")
    }

    private fun stopVpn() {
        if (!isServiceRunning.getAndSet(false)) return

        try {
            vpnClient?.disconnect()
        } catch (_: Exception) {}
        vpnClient = null

        tunReaderThread?.interrupt()
        tunReaderThread = null

        try {
            tunWriterStream?.close()
        } catch (_: Exception) {}
        tunWriterStream = null

        try {
            vpnInterface?.close()
        } catch (_: Exception) {}
        vpnInterface = null

        VpnManager.updateStatus {
            it.copy(
                state = VpnStatus.State.DISCONNECTED,
                virtualIp = "0.0.0.0",
                latencyMs = 0,
                uploadSpeedBps = 0,
                downloadSpeedBps = 0,
                message = "Traffic is not tunneled."
            )
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    override fun onDestroy() {
        stopVpn()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Connection",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Status for the private tunnel"
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(statusText: String): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val disconnectIntent = Intent(this, AndroidVpnService::class.java).apply {
            action = ACTION_DISCONNECT
        }
        val disconnectPendingIntent = PendingIntent.getService(
            this, 1, disconnectIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Java VPN")
            .setContentText(statusText)
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Disconnect", disconnectPendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun updateNotification(statusText: String) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        manager?.notify(NOTIFICATION_ID, buildNotification(statusText))
    }
}
