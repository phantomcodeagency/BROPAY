package com.brootp.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [ForwardedMessageEntity::class, ConnectedDeviceEntity::class],
    version = 1,
    exportSchema = true
)
abstract class BroOtpDatabase : RoomDatabase() {
    abstract fun forwardedMessageDao(): ForwardedMessageDao
    abstract fun connectedDeviceDao(): ConnectedDeviceDao

    companion object {
        @Volatile
        private var instance: BroOtpDatabase? = null

        fun getInstance(context: Context): BroOtpDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    BroOtpDatabase::class.java,
                    "bro_otp_database.db"
                ).build().also { instance = it }
            }
        }
    }
}
