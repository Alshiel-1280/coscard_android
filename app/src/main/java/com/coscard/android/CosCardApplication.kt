package com.coscard.android

import android.app.Application
import androidx.room.Room
import com.coscard.android.data.AppDatabase
import com.coscard.android.data.CosCardRepository
import com.coscard.android.data.SettingsStore

class CosCardApplication : Application() {
    lateinit var repository: CosCardRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val database = Room.databaseBuilder(
            applicationContext,
            AppDatabase::class.java,
            "coscard.db"
        ).build()
        repository = CosCardRepository(
            profileDao = database.profileDao(),
            peerDao = database.peerDao(),
            sessionDao = database.exchangeSessionDao(),
            tokenDao = database.tokenDao(),
            settingsStore = SettingsStore(applicationContext)
        )
    }
}
