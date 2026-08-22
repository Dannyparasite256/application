package com.example.vpn.server

import java.nio.charset.StandardCharsets

/**
 * Complete VPN Server Configuration.
 */
data class ServerConfig(
    val listenPort: Int = 51820,
    val bindAddress: String = "0.0.0.0",
    val virtualSubnet: String = "10.8.0.0",
    val subnetMask: String = "255.255.255.0",
    val dnsServers: List<String> = listOf("1.1.1.1", "8.8.8.8"),
    val mtu: Int = 1420,
    val maxClients: Int = 250,
    val pskSecret: String = "JavaVpnSecurePskSecretKey2026",
    val enableRouting: Boolean = true,
    val keepaliveIntervalSeconds: Int = 15,
    val sessionTimeoutSeconds: Int = 60,
    val tunDeviceName: String = "tun0"
) {
    val pskBytes: ByteArray
        get() = pskSecret.toByteArray(StandardCharsets.UTF_8)

    fun toConfigFileContent(): String {
        return buildString {
            appendLine("# Java VPN Server Configuration File")
            appendLine("listen_port = $listenPort")
            appendLine("bind_address = $bindAddress")
            appendLine("virtual_subnet = $virtualSubnet")
            appendLine("subnet_mask = $subnetMask")
            appendLine("dns_servers = ${dnsServers.joinToString(",")}")
            appendLine("mtu = $mtu")
            appendLine("max_clients = $maxClients")
            appendLine("psk_secret = $pskSecret")
            appendLine("enable_routing = $enableRouting")
            appendLine("keepalive_interval = $keepaliveIntervalSeconds")
            appendLine("session_timeout = $sessionTimeoutSeconds")
            appendLine("tun_device = $tunDeviceName")
        }
    }

    companion object {
        fun fromProperties(props: Map<String, String>): ServerConfig {
            return ServerConfig(
                listenPort = props["listen_port"]?.toIntOrNull() ?: 51820,
                bindAddress = props["bind_address"] ?: "0.0.0.0",
                virtualSubnet = props["virtual_subnet"] ?: "10.8.0.0",
                subnetMask = props["subnet_mask"] ?: "255.255.255.0",
                dnsServers = props["dns_servers"]?.split(",")?.map { it.trim() } ?: listOf("1.1.1.1", "8.8.8.8"),
                mtu = props["mtu"]?.toIntOrNull() ?: 1420,
                maxClients = props["max_clients"]?.toIntOrNull() ?: 250,
                pskSecret = props["psk_secret"] ?: "JavaVpnSecurePskSecretKey2026",
                enableRouting = props["enable_routing"]?.toBooleanStrictOrNull() ?: true,
                keepaliveIntervalSeconds = props["keepalive_interval"]?.toIntOrNull() ?: 15,
                sessionTimeoutSeconds = props["session_timeout"]?.toIntOrNull() ?: 60,
                tunDeviceName = props["tun_device"] ?: "tun0"
            )
        }
    }
}
