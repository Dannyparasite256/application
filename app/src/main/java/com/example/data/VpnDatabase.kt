package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.dao.VpnDao
import com.example.data.entity.VpnServerProfile
import com.example.data.entity.VpnSessionLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [VpnServerProfile::class, VpnSessionLog::class],
    version = 1,
    exportSchema = false
)
abstract class VpnDatabase : RoomDatabase() {
    abstract fun vpnDao(): VpnDao

    companion object {
        @Volatile
        private var INSTANCE: VpnDatabase? = null

        fun getInstance(context: Context): VpnDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    VpnDatabase::class.java,
                    "javavpn.db"
                ).addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        // Seed default VPN profiles
                        CoroutineScope(Dispatchers.IO).launch {
                            val dao = getInstance(context).vpnDao()
                            dao.insertServer(
                                VpnServerProfile(
                                    name = "Localhost / Embedded Server",
                                    host = "127.0.0.1",
                                    port = 51820,
                                    pskSecret = "JavaVpnSecurePskSecretKey2026",
                                    virtualSubnet = "10.8.0.0",
                                    dns = "1.1.1.1",
                                    mtu = 1420,
                                    isDefault = true
                                )
                            )
                            dao.insertServer(
                                VpnServerProfile(
                                    name = "Cloud Security Gateway",
                                    host = "192.168.1.100",
                                    port = 51820,
                                    pskSecret = "CloudPskSecretVaultKey2026",
                                    virtualSubnet = "10.8.0.0",
                                    dns = "1.1.1.1",
                                    mtu = 1420,
                                    isDefault = false
                                )
                            )
                            dao.insertServer(
                                VpnServerProfile(
                                    name = "Privacy DNS Shield",
                                    host = "10.0.2.2",
                                    port = 51820,
                                    pskSecret = "JavaVpnSecurePskSecretKey2026",
                                    virtualSubnet = "10.8.0.0",
                                    dns = "9.9.9.9",
                                    mtu = 1420,
                                    isDefault = false
                                )
                            )
                        }
                    }
                }).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
