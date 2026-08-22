package com.example.vpn.core.ip

import java.net.InetAddress
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Thread-safe IPv4 Address Pool and Lease Manager for VPN Clients.
 *
 * Allocates Virtual IPs from subnets like 10.8.0.0/24 (10.8.0.2 to 10.8.0.254).
 * 10.8.0.1 is reserved for the VPN Gateway / Server TUN interface.
 */
class VirtualIpPool(
    val baseSubnet: String = "10.8.0.0",
    val subnetMask: String = "255.255.255.0",
    val startHost: Int = 2,
    val maxClients: Int = 250
) {
    private val allocatedIps = ConcurrentHashMap<String, String>() // IP -> ClientId
    private val clientToIp = ConcurrentHashMap<String, String>()   // ClientId -> IP
    private val prefix: String

    init {
        val parts = baseSubnet.split(".")
        prefix = "${parts[0]}.${parts[1]}.${parts[2]}."
    }

    val serverGatewayIp: String
        get() = "${prefix}1"

    @Synchronized
    fun allocateIp(clientId: String): String? {
        // If client already has a lease, return it
        val existingIp = clientToIp[clientId]
        if (existingIp != null) return existingIp

        for (host in startHost..(startHost + maxClients)) {
            val candidateIp = "$prefix$host"
            if (!allocatedIps.containsKey(candidateIp)) {
                allocatedIps[candidateIp] = clientId
                clientToIp[clientId] = candidateIp
                return candidateIp
            }
        }
        return null // Subnet pool exhausted
    }

    @Synchronized
    fun releaseIp(clientId: String): String? {
        val ip = clientToIp.remove(clientId)
        if (ip != null) {
            allocatedIps.remove(ip)
        }
        return ip
    }

    fun getClientByIp(virtualIp: String): String? = allocatedIps[virtualIp]

    val activeLeaseCount: Int
        get() = allocatedIps.size

    val activeLeases: Map<String, String>
        get() = HashMap(allocatedIps)
}
