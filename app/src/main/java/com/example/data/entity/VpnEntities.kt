package com.example.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "vpn_servers")
data class VpnServerProfile(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val host: String,
    val port: Int = 51820,
    val pskSecret: String = "JavaVpnSecurePskSecretKey2026",
    val virtualSubnet: String = "10.8.0.0",
    val dns: String = "1.1.1.1",
    val mtu: Int = 1420,
    val autoReconnect: Boolean = true,
    val isDefault: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "vpn_logs")
data class VpnSessionLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val serverName: String,
    val serverAddress: String,
    val virtualIp: String,
    val durationSeconds: Long,
    val bytesSent: Long,
    val bytesReceived: Long,
    val disconnectReason: String,
    val timestamp: Long = System.currentTimeMillis()
)
