package com.brootp.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ForwardedMessageDao {
    @Query("SELECT * FROM forwarded_messages ORDER BY createdAtEpochMs DESC LIMIT 200")
    fun observeMessages(): Flow<List<ForwardedMessageEntity>>

    @Query("SELECT * FROM forwarded_messages WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ForwardedMessageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: ForwardedMessageEntity): Long

    @Query(
        """
        UPDATE forwarded_messages
        SET deliveryStatus = :status,
            telegramMessageId = :telegramMessageId,
            errorMessage = :errorMessage,
            attemptCount = attemptCount + :incrementAttempt
        WHERE id = :id
        """
    )
    suspend fun updateDeliveryResult(
        id: Long,
        status: String,
        telegramMessageId: Long?,
        errorMessage: String?,
        incrementAttempt: Int = 0
    )

    @Query("DELETE FROM forwarded_messages")
    suspend fun clearAll()
}

@Dao
interface ConnectedDeviceDao {
    @Query("SELECT * FROM connected_devices ORDER BY lastSeenEpochMs DESC")
    fun observeDevices(): Flow<List<ConnectedDeviceEntity>>

    @Query("SELECT * FROM connected_devices WHERE deviceId = :deviceId LIMIT 1")
    suspend fun getById(deviceId: String): ConnectedDeviceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(device: ConnectedDeviceEntity)

    @Query(
        """
        UPDATE connected_devices
        SET simInfo = :simInfo,
            batteryLevel = :batteryLevel,
            phoneNumber = :phoneNumber,
            lastSeenEpochMs = :lastSeenEpochMs
        WHERE deviceId = :deviceId
        """
    )
    suspend fun updateHeartbeat(
        deviceId: String,
        simInfo: String,
        batteryLevel: Int,
        phoneNumber: String,
        lastSeenEpochMs: Long
    )

    @Query("UPDATE connected_devices SET isBlocked = :blocked WHERE deviceId = :deviceId")
    suspend fun setBlocked(deviceId: String, blocked: Boolean)

    @Query("DELETE FROM connected_devices WHERE deviceId = :deviceId")
    suspend fun deleteById(deviceId: String)
}
