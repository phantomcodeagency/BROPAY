package com.brootp.app

import android.app.Application
import com.brootp.app.data.RelayRepository
import com.brootp.app.data.local.BroOtpDatabase
import com.brootp.app.data.preferences.RelayPreferences
import com.brootp.app.network.TelegramGatewayClient
import com.brootp.app.security.AdminAuthManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class BroOtpApplication : Application() {

    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: BroOtpDatabase by lazy { BroOtpDatabase.getInstance(this) }
    val preferences: RelayPreferences by lazy { RelayPreferences(this) }
    val telegramClient: TelegramGatewayClient by lazy { TelegramGatewayClient(preferences) }
    val adminAuthManager: AdminAuthManager by lazy { AdminAuthManager(preferences) }
    val repository: RelayRepository by lazy {
        RelayRepository(
            context = this,
            database = database,
            preferences = preferences,
            telegramClient = telegramClient
        )
    }

    override fun onCreate() {
        super.onCreate()
        applicationScope.launch {
            repository.ensureLocalDeviceRegistered()
        }
    }
}
