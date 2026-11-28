package com.brootp.app.data

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.telephony.SubscriptionManager
import androidx.core.content.ContextCompat
import com.brootp.app.data.local.BroOtpDatabase
import com.brootp.app.data.local.ConnectedDeviceEntity
import com.brootp.app.data.local.DeliveryStatus
import com.brootp.app.data.local.ForwardedMessageEntity
import com.brootp.app.data.preferences.RelayPreferences
import com.brootp.app.data.preferences.RelaySettings
import com.brootp.app.domain.OtpExtractor
import com.brootp.app.network.TelegramGatewayClient
import com.brootp.app.network.TelegramSendResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class RelayRepository(
    private val context: Context,
    private val database: BroOtpDatabase,
    val preferences: RelayPreferences,
    val telegramClient: TelegramGatewayClient
) {
    private val messageDao = database.forwardedMessageDao()
    private val deviceDao = database.connectedDeviceDao()

    val messagesFlow: Flow<List<ForwardedMessageEntity>> = messageDao.observeMessages()
    val devicesFlow: Flow<List<ConnectedDeviceEntity>> = deviceDao.observeDevices()
    val settingsFlow: Flow<RelaySettings> = preferences.settingsFlow

    suspend fun ensureLocalDeviceRegistered() {
        val deviceId = preferences.getOrCreateDeviceId()
        val settings = preferences.settingsFlow.first()
        val existing = deviceDao.getById(deviceId)
        val battery = readBatteryLevel()
        val simInfo = readSimSummary(settings.simLabel)
        val phoneNumber = readPhoneNumberFallback()
        val now = System.currentTimeMillis()

        if (existing == null) {
            deviceDao.upsert(
                ConnectedDeviceEntity(
                    deviceId = deviceId,
                    deviceName = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
                    phoneNumber = phoneNumber,
                    simInfo = simInfo,
                    batteryLevel = battery,
                    lastSeenEpochMs = now,
                    isBlocked = settings.isDeviceRevoked,
                    registeredAtEpochMs = now
                )
            )
        } else {
            deviceDao.updateHeartbeat(
                deviceId = deviceId,
                simInfo = simInfo,
                batteryLevel = battery,
                phoneNumber = if (phoneNumber != "Restricted") phoneNumber else existing.phoneNumber,
                lastSeenEpochMs = now
            )
        }
    }

    suspend fun recordHeartbeat() {
        ensureLocalDeviceRegistered()
    }

    suspend fun processIncomingSms(sender: String, body: String) {
        val settings = preferences.settingsFlow.first()
        val deviceId = preferences.getOrCreateDeviceId()
        val localDevice = deviceDao.getById(deviceId)

        if (settings.isDeviceRevoked || localDevice?.isBlocked == true) {
            preferences.setDeviceRevoked(true)
            return
        }
        if (!settings.relayEnabled) return

        val extractedOtp = OtpExtractor.extractOtp(body)
        val shouldForward = OtpExtractor.shouldForward(sender, body, extractedOtp, settings)

        if (!shouldForward) {
            messageDao.insert(
                ForwardedMessageEntity(
                    sender = sender,
                    simLabel = settings.simLabel,
                    body = body,
                    extractedOtp = extractedOtp,
                    deliveryStatus = DeliveryStatus.FILTERED.name,
                    errorMessage = "Excluded by active rule (${settings.filterMode.label})"
                )
            )
            return
        }

        val rowId = messageDao.insert(
            ForwardedMessageEntity(
                sender = sender,
                simLabel = settings.simLabel,
                body = body,
                extractedOtp = extractedOtp,
                deliveryStatus = DeliveryStatus.PENDING.name
            )
        )

        deliverMessageRow(
            rowId = rowId,
            sender = sender,
            simLabel = settings.simLabel,
            extractedOtp = extractedOtp,
            body = body,
            incrementAttempt = 0
        )
    }

    suspend fun sendTestOtp() {
        val settings = preferences.settingsFlow.first()
        if (settings.isDeviceRevoked) return

        val code = (100000..999999).random().toString()
        val sender = "BRO-OTP-TEST"
        val body = "Your BRO OTP gateway verification code is $code. Valid for 5 minutes."

        val rowId = messageDao.insert(
            ForwardedMessageEntity(
                sender = sender,
                simLabel = settings.simLabel,
                body = body,
                extractedOtp = code,
                deliveryStatus = DeliveryStatus.PENDING.name
            )
        )

        deliverMessageRow(
            rowId = rowId,
            sender = sender,
            simLabel = settings.simLabel,
            extractedOtp = code,
            body = body,
            incrementAttempt = 0
        )
    }

    suspend fun retryMessage(messageId: Long) {
        val settings = preferences.settingsFlow.first()
        if (settings.isDeviceRevoked) return

        val existing = messageDao.getById(messageId) ?: return
        messageDao.updateDeliveryResult(
            id = messageId,
            status = DeliveryStatus.PENDING.name,
            telegramMessageId = existing.telegramMessageId,
            errorMessage = null,
            incrementAttempt = 1
        )
        deliverMessageRow(
            rowId = messageId,
            sender = existing.sender,
            simLabel = existing.simLabel,
            extractedOtp = existing.extractedOtp,
            body = existing.body,
            incrementAttempt = 0
        )
    }

    suspend fun removeAndBlockDevice(deviceId: String) {
        val localDeviceId = preferences.getOrCreateDeviceId()
        deviceDao.setBlocked(deviceId, true)
        deviceDao.deleteById(deviceId)
        if (deviceId == localDeviceId) {
            preferences.setDeviceRevoked(true)
        }
    }

    suspend fun restoreLocalDevice() {
        preferences.setDeviceRevoked(false)
        ensureLocalDeviceRegistered()
    }

    private suspend fun deliverMessageRow(
        rowId: Long,
        sender: String,
        simLabel: String,
        extractedOtp: String?,
        body: String,
        incrementAttempt: Int
    ) {
        when (val result = telegramClient.sendSmsRelayMessage(sender, simLabel, extractedOtp, body)) {
            is TelegramSendResult.Delivered -> {
                messageDao.updateDeliveryResult(
                    id = rowId,
                    status = DeliveryStatus.SENT.name,
                    telegramMessageId = result.telegramMessageId,
                    errorMessage = null,
                    incrementAttempt = incrementAttempt
                )
            }
            is TelegramSendResult.Failure -> {
                messageDao.updateDeliveryResult(
                    id = rowId,
                    status = DeliveryStatus.FAILED.name,
                    telegramMessageId = null,
                    errorMessage = result.reason,
                    incrementAttempt = incrementAttempt
                )
            }
        }
    }

    private fun readBatteryLevel(): Int {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        return if (level >= 0 && scale > 0) (level * 100) / scale else 100
    }

    private fun readSimSummary(simLabel: String): String {
        val hasPhonePerm = ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.READ_PHONE_STATE
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED

        if (!hasPhonePerm) return simLabel

        return try {
            val subMgr = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? SubscriptionManager
            val subs = subMgr?.activeSubscriptionInfoList.orEmpty()
            if (subs.isEmpty()) simLabel
            else subs.joinToString(" / ") { "${it.carrierName} (SIM ${it.simSlotIndex + 1})" }
        } catch (_: SecurityException) {
            simLabel
        }
    }

    private fun readPhoneNumberFallback(): String {
        val hasPhonePerm = ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.READ_PHONE_NUMBERS
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED

        if (!hasPhonePerm) return "Restricted"

        return try {
            val subMgr = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? SubscriptionManager
            val firstSub = subMgr?.activeSubscriptionInfoList?.firstOrNull()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && firstSub != null) {
                subMgr.getPhoneNumber(firstSub.subscriptionId).ifBlank { "Restricted" }
            } else {
                @Suppress("DEPRECATION")
                firstSub?.number?.takeIf { it.isNotBlank() } ?: "Restricted"
            }
        } catch (_: Exception) {
            "Restricted"
        }
    }
}
