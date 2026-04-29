package com.coscard.android.data

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        UserProfileEntity::class,
        PeerContactEntity::class,
        ExchangeSessionEntity::class,
        ExchangeTokenEntity::class,
        LightweightProfileSnapshotEntity::class,
        BusinessCardHistoryEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun peerDao(): PeerDao
    abstract fun exchangeSessionDao(): ExchangeSessionDao
    abstract fun tokenDao(): TokenDao
}
