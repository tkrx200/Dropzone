package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.DropzoneApplication
import com.example.data.DeviceStorageInfo
import com.example.data.FileMetadataResolver
import com.example.domain.ActiveTransfer
import com.example.domain.ConnectionUiState
import com.example.domain.DiscoveredPeer
import com.example.domain.IncomingBatchOffer
import com.example.domain.NearbyRadioState
import com.example.domain.SelectedFile
import com.example.domain.TransferHistoryItem
import com.example.domain.TransferStatus
import com.example.permissions.NearbyPermissions
import com.example.permissions.PermissionStatus
import com.example.permissions.RadioEnvironmentStatus
import com.example.settings.UserSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DropzoneViewModel(application: Application) : AndroidViewModel(application) {
  private val app = application as DropzoneApplication
  private val nearbyManager = app.nearbyManager
  private val coordinator = app.transferCoordinator
  private val historyRepository = app.historyRepository
  private val settingsRepository = app.settingsRepository

  val settings: StateFlow<UserSettings> =
    settingsRepository.settings.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = UserSettings(deviceName = settingsRepository.defaultDeviceName),
    )

  val radioState: StateFlow<NearbyRadioState> = nearbyManager.radioState
  val discoveredPeers: StateFlow<List<DiscoveredPeer>> = nearbyManager.discoveredPeers
  val connectionState: StateFlow<ConnectionUiState> = nearbyManager.connectionState

  val selectedFiles: StateFlow<List<SelectedFile>> = coordinator.selectedFiles
  val isResolvingFiles: StateFlow<Boolean> = coordinator.isResolvingFiles
  val incomingBatchOffer: StateFlow<IncomingBatchOffer?> = coordinator.incomingBatchOffer
  val activeTransfers: StateFlow<List<ActiveTransfer>> = coordinator.activeTransfers
  val statusMessage: StateFlow<String?> = coordinator.statusMessage

  val activeTransferCount: StateFlow<Int> =
    coordinator.activeTransfers
      .map { list ->
        list.count {
          it.status == TransferStatus.PENDING ||
            it.status == TransferStatus.AWAITING_APPROVAL ||
            it.status == TransferStatus.TRANSFERRING
        }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

  val recentHistory: StateFlow<List<TransferHistoryItem>> =
    historyRepository
      .recentHistory(limit = 5)
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  val allHistory: StateFlow<List<TransferHistoryItem>> =
    historyRepository.allHistory.stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(5_000),
      emptyList(),
    )

  private val _permissionStatus = MutableStateFlow(NearbyPermissions.checkStatus(app))
  val permissionStatus: StateFlow<PermissionStatus> = _permissionStatus.asStateFlow()

  private val _radioEnvironment = MutableStateFlow(NearbyPermissions.checkRadioEnvironment(app))
  val radioEnvironment: StateFlow<RadioEnvironmentStatus> = _radioEnvironment.asStateFlow()

  private val _storageInfo = MutableStateFlow(FileMetadataResolver.getStorageInfo())
  val storageInfo: StateFlow<DeviceStorageInfo> = _storageInfo.asStateFlow()

  fun refreshEnvironmentChecks() {
    _permissionStatus.value = NearbyPermissions.checkStatus(app)
    _radioEnvironment.value = NearbyPermissions.checkRadioEnvironment(app)
    _storageInfo.value = FileMetadataResolver.getStorageInfo()
  }

  fun startDiscoveryIfPermitted() {
    refreshEnvironmentChecks()
    val perms = _permissionStatus.value
    val env = _radioEnvironment.value
    if (!perms.allGranted) {
      coordinator.postStatusMessage("Grant Nearby permissions to discover devices.")
      return
    }
    if (!env.playServicesAvailable) {
      coordinator.postStatusMessage(env.playServicesMessage ?: "Google Play Services unavailable.")
      return
    }
    nearbyManager.startDiscovery()
  }

  fun stopDiscovery() {
    nearbyManager.stopDiscovery()
  }

  fun startAdvertisingIfPermitted() {
    refreshEnvironmentChecks()
    val perms = _permissionStatus.value
    val env = _radioEnvironment.value
    if (!perms.allGranted) {
      coordinator.postStatusMessage("Grant Nearby permissions to advertise this device.")
      return
    }
    if (!env.playServicesAvailable) {
      coordinator.postStatusMessage(env.playServicesMessage ?: "Google Play Services unavailable.")
      return
    }
    nearbyManager.startAdvertising(settings.value.deviceName)
  }

  fun stopAdvertising() {
    nearbyManager.stopAdvertising()
  }

  fun connectToPeer(peer: DiscoveredPeer) {
    refreshEnvironmentChecks()
    if (!_permissionStatus.value.allGranted) {
      coordinator.postStatusMessage("Permissions are required before connecting.")
      return
    }
    nearbyManager.requestConnection(
      localDeviceName = settings.value.deviceName,
      endpointId = peer.endpointId,
      peerName = peer.deviceName,
    )
  }

  fun acceptPendingConnection(endpointId: String) {
    nearbyManager.acceptPendingConnection(endpointId)
  }

  fun rejectPendingConnection(endpointId: String) {
    nearbyManager.rejectPendingConnection(endpointId)
  }

  fun disconnectEndpoint(endpointId: String) {
    nearbyManager.disconnectFromEndpoint(endpointId)
  }

  fun clearConnectionError() {
    nearbyManager.clearErrorState()
  }

  fun addSelectedUris(uris: List<Uri>) {
    coordinator.addSelectedUris(uris)
  }

  fun removeSelectedFile(uriString: String) {
    coordinator.removeSelectedFile(uriString)
  }

  fun clearSelectedFiles() {
    coordinator.clearSelectedFiles()
  }

  fun sendSelectedFiles() {
    coordinator.sendSelectedFilesToConnectedPeer()
  }

  fun acceptIncomingBatch() {
    coordinator.acceptIncomingBatch()
  }

  fun rejectIncomingBatch() {
    coordinator.rejectIncomingBatch()
  }

  fun cancelTransfer(transferId: String) {
    coordinator.cancelTransfer(transferId)
  }

  fun clearFinishedSessionTransfers() {
    coordinator.clearFinishedSessionTransfers()
  }

  fun openHistoryFile(item: TransferHistoryItem) {
    val uri = item.savedUriString
    if (uri.isNullOrBlank()) {
      coordinator.postStatusMessage("No saved file path available for ${item.fileName}.")
      return
    }
    FileMetadataResolver.openFileWithIntent(app, uri, item.mimeType).onFailure { err ->
      coordinator.postStatusMessage(err.localizedMessage ?: "Unable to open ${item.fileName}.")
    }
  }

  fun openActiveTransferFile(transfer: ActiveTransfer) {
    val uri = transfer.savedUriString
    if (uri.isNullOrBlank()) {
      coordinator.postStatusMessage("File URI unavailable.")
      return
    }
    FileMetadataResolver.openFileWithIntent(app, uri, transfer.mimeType).onFailure { err ->
      coordinator.postStatusMessage(err.localizedMessage ?: "Unable to open ${transfer.fileName}.")
    }
  }

  fun deleteHistoryEntry(id: Long) {
    viewModelScope.launch { historyRepository.deleteEntry(id) }
  }

  fun clearAllHistory() {
    viewModelScope.launch { historyRepository.clearHistory() }
  }

  fun updateDeviceName(name: String) {
    viewModelScope.launch {
      settingsRepository.updateDeviceName(name)
      coordinator.postStatusMessage("Device name updated.")
    }
  }

  fun setRequireTransferApproval(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setRequireTransferApproval(enabled) }
  }

  fun setKeepScreenAwake(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setKeepScreenAwake(enabled) }
  }

  fun setAutoVerifyFileSize(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setAutoVerifyFileSize(enabled) }
  }

  fun clearStatusMessage() {
    coordinator.clearStatusMessage()
  }

  fun stopRadiosOnPause() {
    // Only stop scanning/advertising if not currently connected or transferring
    if (connectionState.value !is ConnectionUiState.Connected && activeTransferCount.value == 0) {
      nearbyManager.stopDiscovery()
      nearbyManager.stopAdvertising()
    }
  }

  override fun onCleared() {
    super.onCleared()
    // Keep coordinator alive in Application unless process ends; stop idle discovery/advertising
    stopRadiosOnPause()
  }
}
