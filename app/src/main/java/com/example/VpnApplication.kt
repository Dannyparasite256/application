package com.example

import android.app.Application
import com.example.data.VpnDatabase
import com.example.data.VpnRepository

class VpnApplication : Application() {
    val database: VpnDatabase by lazy { VpnDatabase.getInstance(this) }
    val repository: VpnRepository by lazy { VpnRepository(database.vpnDao()) }

    override fun onCreate() {
        super.onCreate()
    }
}
