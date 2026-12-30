package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.stationSyncDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "py_station_sync_prefs"
)

data class AppSettings(
    val selectedStationCode: String = DEFAULT_STATION_CODE,
    val offlineMode: Boolean = false,
    val serverBaseUrl: String = DEFAULT_SERVER_URL,
    val lastSyncTimeMillis: Long? = null
) {
    companion object {
        const val DEFAULT_STATION_CODE = "PY23"
        const val DEFAULT_SERVER_URL = "http://10.0.2.2:5000/"
    }
}

interface SettingsRepository {
    val settingsFlow: Flow<AppSettings>
    suspend fun getSettings(): AppSettings
    suspend fun setSelectedStationCode(code: String)
    suspend fun setOfflineMode(offline: Boolean)
    suspend fun setServerBaseUrl(url: String)
    suspend fun setLastSyncTimeMillis(timestampMillis: Long)
}

class DataStoreSettingsRepository(private val context: Context) : SettingsRepository {
    private object Keys {
        val SELECTED_STATION = stringPreferencesKey("selected_station_code")
        val OFFLINE_MODE = booleanPreferencesKey("offline_mode")
        val SERVER_URL = stringPreferencesKey("server_base_url")
        val LAST_SYNC_MS = longPreferencesKey("last_sync_time_millis")
    }

    override val settingsFlow: Flow<AppSettings> = context.stationSyncDataStore.data.map { prefs ->
        AppSettings(
            selectedStationCode = prefs[Keys.SELECTED_STATION] ?: AppSettings.DEFAULT_STATION_CODE,
            offlineMode = prefs[Keys.OFFLINE_MODE] ?: false,
            serverBaseUrl = prefs[Keys.SERVER_URL] ?: AppSettings.DEFAULT_SERVER_URL,
            lastSyncTimeMillis = prefs[Keys.LAST_SYNC_MS]
        )
    }

    override suspend fun getSettings(): AppSettings = settingsFlow.first()

    override suspend fun setSelectedStationCode(code: String) {
        context.stationSyncDataStore.edit { it[Keys.SELECTED_STATION] = code }
    }

    override suspend fun setOfflineMode(offline: Boolean) {
        context.stationSyncDataStore.edit { it[Keys.OFFLINE_MODE] = offline }
    }

    override suspend fun setServerBaseUrl(url: String) {
        val normalized = normalizeServerUrl(url)
        context.stationSyncDataStore.edit { it[Keys.SERVER_URL] = normalized }
    }

    override suspend fun setLastSyncTimeMillis(timestampMillis: Long) {
        context.stationSyncDataStore.edit { it[Keys.LAST_SYNC_MS] = timestampMillis }
    }

    companion object {
        fun normalizeServerUrl(raw: String): String {
            val trimmed = raw.trim().ifEmpty { AppSettings.DEFAULT_SERVER_URL }
            val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                trimmed
            } else {
                "http://$trimmed"
            }
            return if (withScheme.endsWith("/")) withScheme else "$withScheme/"
        }
    }
}
