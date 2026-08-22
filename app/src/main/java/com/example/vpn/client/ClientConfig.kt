package com.example.vpn.client

import java.nio.charset.StandardCharsets

/**
 * Client Configuration for Java VPN.
 */
data class ClientConfig(
    val serverHost: String = "127.0.0.1",
    val serverPort: Int = 51820,
    val clientId: String = "client-" + System.currentTimeMillis().toString().takeLast(6),
    val pskSecret: String = "JavaVpnSecurePskSecretKey2026",
    val mtu: Int = 1420,
    val keepaliveIntervalSeconds: Int = 15,
    val autoReconnect: Boolean = true,
    val maxReconnectAttempts: Int = 10,
    val customDns: String? = null
) {
    val pskBytes: ByteArray
        get() = pskSecret.toByteArray(StandardCharsets.UTF_8)

    fun toConfigFileContent(): String {
        return buildString {
            appendLine("# Java VPN Client Configuration")
            appendLine("server_host = $serverHost")
            appendLine("server_port = $serverPort")
            appendLine("client_id = $clientId")
            appendLine("psk_secret = $pskSecret")
            appendLine("mtu = $mtu")
            appendLine("keepalive_interval = $keepaliveIntervalSeconds")
            appendLine("auto_reconnect = $autoReconnect")
            if (customDns != null) {
                appendLine("custom_dns = $customDns")
            }
        }
    }

    companion object {
        fun fromProperties(props: Map<String, String>): ClientConfig {
            return ClientConfig(
                serverHost = props["server_host"] ?: "127.0.0.1",
                serverPort = props["server_port"]?.toIntOrNull() ?: 51820,
                clientId = props["client_id"] ?: "client-user",
                pskSecret = props["psk_secret"] ?: "JavaVpnSecurePskSecretKey2026",
                mtu = props["mtu"]?.toIntOrNull() ?: 1420,
                keepaliveIntervalSeconds = props["keepalive_interval"]?.toIntOrNull() ?: 15,
                autoReconnect = props["auto_reconnect"]?.toBooleanStrictOrNull() ?: true,
                customDns = props["custom_dns"]
            )
        }
    }
}
