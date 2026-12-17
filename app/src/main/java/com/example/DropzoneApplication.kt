package com.example

import android.app.Application
import com.example.data.TransferHistoryRepository
import com.example.database.DropzoneDatabase
import com.example.networking.NearbyConnectionsManager
import com.example.settings.SettingsRepository
import com.example.transfer.FileStorageManager
import com.example.transfer.TransferCoordinator

class DropzoneApplication : Application() {
  lateinit var database: DropzoneDatabase
    private set

  lateinit var historyRepository: TransferHistoryRepository
    private set

  lateinit var settingsRepository: SettingsRepository
    private set

  lateinit var nearbyManager: NearbyConnectionsManager
    private set

  lateinit var fileStorageManager: FileStorageManager
    private set

  lateinit var transferCoordinator: TransferCoordinator
    private set

  override fun onCreate() {
    super.onCreate()
    database = DropzoneDatabase.getInstance(this)
    historyRepository = TransferHistoryRepository(database.transferHistoryDao())
    settingsRepository = SettingsRepository(this)
    nearbyManager = NearbyConnectionsManager(this)
    fileStorageManager = FileStorageManager(this)
    transferCoordinator =
      TransferCoordinator(
        context = this,
        nearbyManager = nearbyManager,
        fileStorageManager = fileStorageManager,
        historyRepository = historyRepository,
        settingsRepository = settingsRepository,
      )
  }
}
