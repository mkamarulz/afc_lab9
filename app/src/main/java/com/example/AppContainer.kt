package com.example

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.local.DataStoreSettingsRepository
import com.example.data.local.StationAssetLoader
import com.example.data.remote.RetrofitCentralServerApiProvider
import com.example.data.repository.TransitRepository
import com.example.data.sync.SyncEngine
import com.example.data.sync.WorkManagerSyncScheduler

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: AppDatabase = AppDatabase.create(appContext)
    val settingsRepository = DataStoreSettingsRepository(appContext)
    private val apiProvider = RetrofitCentralServerApiProvider()
    val stations = StationAssetLoader().loadFromAssets(appContext)

    val syncEngine = SyncEngine(
        dao = database.gateTransactionDao(),
        settingsRepository = settingsRepository,
        apiProvider = apiProvider
    )

    val syncScheduler = WorkManagerSyncScheduler(appContext)

    val repository = TransitRepository(
        stations = stations,
        dao = database.gateTransactionDao(),
        settingsRepository = settingsRepository,
        syncEngine = syncEngine,
        syncScheduler = syncScheduler
    )
}
