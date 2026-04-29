package com.coscard.android.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.util.Locale
import java.util.UUID

private val Context.cosCardDataStore by preferencesDataStore(name = "coscard_settings")

class SettingsStore(private val context: Context) {
    private val publicProfileIdKey = stringPreferencesKey("publicProfileId")
    private val localPeerIdKey = stringPreferencesKey("localPeerId")

    suspend fun ensurePublicProfileId(): String {
        var ensured = ""
        context.cosCardDataStore.edit { preferences ->
            val current = preferences[publicProfileIdKey]
            ensured = if (current.isNullOrBlank()) {
                UUID.randomUUID().toString().uppercase(Locale.US).also {
                    preferences[publicProfileIdKey] = it
                }
            } else {
                current
            }
        }
        return ensured
    }

    suspend fun ensureLocalPeerId(): String {
        var ensured = ""
        context.cosCardDataStore.edit { preferences ->
            val current = preferences[localPeerIdKey]
            ensured = if (current.isNullOrBlank()) {
                UUID.randomUUID().toString().replace("-", "").take(12).lowercase(Locale.US).also {
                    preferences[localPeerIdKey] = it
                }
            } else {
                current
            }
        }
        return ensured
    }
}
