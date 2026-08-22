package com.example.data

import com.example.data.dao.VpnDao
import com.example.data.entity.VpnServerProfile
import com.example.data.entity.VpnSessionLog
import kotlinx.coroutines.flow.Flow

class VpnRepository(private val vpnDao: VpnDao) {
    val allServers: Flow<List<VpnServerProfile>> = vpnDao.getAllServers()
    val sessionLogs: Flow<List<VpnSessionLog>> = vpnDao.getSessionLogs()

    suspend fun getServerById(id: Long): VpnServerProfile? = vpnDao.getServerById(id)

    suspend fun insertServer(server: VpnServerProfile): Long = vpnDao.insertServer(server)

    suspend fun updateServer(server: VpnServerProfile) = vpnDao.updateServer(server)

    suspend fun deleteServer(server: VpnServerProfile) = vpnDao.deleteServer(server)

    suspend fun logSession(log: VpnSessionLog): Long = vpnDao.insertSessionLog(log)

    suspend fun clearLogs() = vpnDao.clearSessionLogs()
}
