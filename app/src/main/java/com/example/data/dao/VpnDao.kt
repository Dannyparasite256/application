package com.example.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.entity.VpnServerProfile
import com.example.data.entity.VpnSessionLog
import kotlinx.coroutines.flow.Flow

@Dao
interface VpnDao {
    @Query("SELECT * FROM vpn_servers ORDER BY isDefault DESC, name ASC")
    fun getAllServers(): Flow<List<VpnServerProfile>>

    @Query("SELECT * FROM vpn_servers WHERE id = :id")
    suspend fun getServerById(id: Long): VpnServerProfile?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertServer(server: VpnServerProfile): Long

    @Update
    suspend fun updateServer(server: VpnServerProfile)

    @Delete
    suspend fun deleteServer(server: VpnServerProfile)

    @Query("SELECT * FROM vpn_logs ORDER BY timestamp DESC LIMIT 100")
    fun getSessionLogs(): Flow<List<VpnSessionLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessionLog(log: VpnSessionLog): Long

    @Query("DELETE FROM vpn_logs")
    suspend fun clearSessionLogs()
}
