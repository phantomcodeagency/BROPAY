package com.brootp.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class DeliveryStatus {
    PENDING,
    SENT,
    FAILED,
    FILTERED,
    REVOKED
}

@Entity(tableName = "forwarded_messages")
data class ForwardedMessageEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val sender: String,
    val simLabel: String,
    val body: String,
    val extractedOtp: String?,
    val deliveryStatus: String,
    val telegramMessageId: Long? = null,
    val errorMessage: String? = null,
    val attemptCount: Int = 1,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "connected_devices")
data class ConnectedDeviceEntity(
    @PrimaryKey
    val deviceId: String,
    val deviceName: String,
    val phoneNumber: String,
    val simInfo: String,
    val batteryLevel: Int,
    val lastSeenEpochMs: Long,
    val isBlocked: Boolean = false,
    val registeredAtEpochMs: Long = System.currentTimeMillis()
)
