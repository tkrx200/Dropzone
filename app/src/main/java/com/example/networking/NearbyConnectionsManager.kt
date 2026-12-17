package com.example.networking

import android.content.Context
import com.example.domain.ConnectionUiState
import com.example.domain.DiscoveredPeer
import com.example.domain.NearbyRadioState
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.ConnectionsClient
import com.google.android.gms.nearby.connection.ConnectionsStatusCodes
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadCallback
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import com.google.android.gms.nearby.connection.Strategy
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

sealed interface NearbyEvent {
  data class BytesReceived(val endpointId: String, val bytes: ByteArray) : NearbyEvent

  data class FilePayloadReceived(val endpointId: String, val payload: Payload) : NearbyEvent

  data class TransferUpdate(val endpointId: String, val update: PayloadTransferUpdate) : NearbyEvent

  data class Connected(val endpointId: String, val peerName: String) : NearbyEvent

  data class Disconnected(val endpointId: String, val peerName: String) : NearbyEvent

  data class Error(val message: String) : NearbyEvent
}

class NearbyConnectionsManager(context: Context) {
  companion object {
    const val SERVICE_ID = "com.aistudio.dropzone.vkmxqr.NEARBY"
    private val STRATEGY = Strategy.P2P_POINT_TO_POINT
  }

  private val connectionsClient: ConnectionsClient = Nearby.getConnectionsClient(context.applicationContext)

  private val _radioState = MutableStateFlow<NearbyRadioState>(NearbyRadioState.Idle)
  val radioState: StateFlow<NearbyRadioState> = _radioState.asStateFlow()

  private val _discoveredPeers = MutableStateFlow<List<DiscoveredPeer>>(emptyList())
  val discoveredPeers: StateFlow<List<DiscoveredPeer>> = _discoveredPeers.asStateFlow()

  private val _connectionState = MutableStateFlow<ConnectionUiState>(ConnectionUiState.Disconnected)
  val connectionState: StateFlow<ConnectionUiState> = _connectionState.asStateFlow()

  private val _events = MutableSharedFlow<NearbyEvent>(extraBufferCapacity = 128)
  val events: SharedFlow<NearbyEvent> = _events.asSharedFlow()

  private var isAdvertising = false
  private var isDiscovering = false
  private var autoAcceptOutgoingEndpointId: String? = null
  private val pendingEndpointNames = ConcurrentHashMap<String, String>()
  private val connectedEndpointNames = ConcurrentHashMap<String, String>()
  private val incomingFilePayloads = ConcurrentHashMap<Long, Payload>()

  private val payloadCallback =
    object : PayloadCallback() {
      override fun onPayloadReceived(endpointId: String, payload: Payload) {
        when (payload.type) {
          Payload.Type.BYTES -> {
            payload.asBytes()?.let { bytes ->
              _events.tryEmit(NearbyEvent.BytesReceived(endpointId, bytes))
            }
          }
          Payload.Type.FILE -> {
            incomingFilePayloads[payload.id] = payload
            _events.tryEmit(NearbyEvent.FilePayloadReceived(endpointId, payload))
          }
          else -> Unit
        }
      }

      override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) {
        _events.tryEmit(NearbyEvent.TransferUpdate(endpointId, update))
      }
    }

  private val connectionLifecycleCallback =
    object : ConnectionLifecycleCallback() {
      override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
        val peerName = info.endpointName.ifBlank { "DROPZONE Peer" }
        pendingEndpointNames[endpointId] = peerName

        val shouldAutoAcceptLocalSide =
          !info.isIncomingConnection && autoAcceptOutgoingEndpointId == endpointId

        if (shouldAutoAcceptLocalSide) {
          _connectionState.value =
            ConnectionUiState.PendingUserApproval(
              endpointId = endpointId,
              peerName = peerName,
              authDigits = info.authenticationDigits,
              isIncoming = false,
            )
          connectionsClient.acceptConnection(endpointId, payloadCallback).addOnFailureListener { e ->
            pendingEndpointNames.remove(endpointId)
            val msg = friendlyError("Failed to accept connection", e)
            _connectionState.value = ConnectionUiState.Error(msg)
            _events.tryEmit(NearbyEvent.Error(msg))
          }
        } else {
          // Incoming request on receiver: always require explicit user approval
          _connectionState.value =
            ConnectionUiState.PendingUserApproval(
              endpointId = endpointId,
              peerName = peerName,
              authDigits = info.authenticationDigits,
              isIncoming = true,
            )
        }
      }

      override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
        val peerName = pendingEndpointNames.remove(endpointId) ?: "DROPZONE Peer"
        if (autoAcceptOutgoingEndpointId == endpointId) {
          autoAcceptOutgoingEndpointId = null
        }

        when (result.status.statusCode) {
          ConnectionsStatusCodes.STATUS_OK -> {
            connectedEndpointNames[endpointId] = peerName
            _connectionState.value = ConnectionUiState.Connected(endpointId, peerName)
            // Stop advertising & discovery once connected for cleaner P2P_POINT_TO_POINT bandwidth
            stopAdvertising()
            stopDiscovery()
            _events.tryEmit(NearbyEvent.Connected(endpointId, peerName))
          }
          ConnectionsStatusCodes.STATUS_CONNECTION_REJECTED -> {
            val msg = "$peerName rejected the connection request."
            _connectionState.value = ConnectionUiState.Error(msg)
            _events.tryEmit(NearbyEvent.Error(msg))
          }
          ConnectionsStatusCodes.STATUS_ERROR -> {
            val msg = "Connection with $peerName failed. Please retry."
            _connectionState.value = ConnectionUiState.Error(msg)
            _events.tryEmit(NearbyEvent.Error(msg))
          }
          else -> {
            val msg = "Connection ended (${result.status.statusMessage ?: result.status.statusCode})."
            _connectionState.value = ConnectionUiState.Error(msg)
            _events.tryEmit(NearbyEvent.Error(msg))
          }
        }
      }

      override fun onDisconnected(endpointId: String) {
        val peerName =
          connectedEndpointNames.remove(endpointId)
            ?: pendingEndpointNames.remove(endpointId)
            ?: "Peer"
        if (autoAcceptOutgoingEndpointId == endpointId) {
          autoAcceptOutgoingEndpointId = null
        }
        if (connectedEndpointNames.isEmpty()) {
          _connectionState.value = ConnectionUiState.Disconnected
        }
        _events.tryEmit(NearbyEvent.Disconnected(endpointId, peerName))
      }
    }

  private val endpointDiscoveryCallback =
    object : EndpointDiscoveryCallback() {
      override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
        if (info.serviceId != SERVICE_ID) return
        val peer =
          DiscoveredPeer(
            endpointId = endpointId,
            deviceName = info.endpointName.ifBlank { "DROPZONE Device" },
          )
        _discoveredPeers.update { list ->
          val filtered = list.filterNot { it.endpointId == endpointId }
          filtered + peer
        }
      }

      override fun onEndpointLost(endpointId: String) {
        _discoveredPeers.update { list -> list.filterNot { it.endpointId == endpointId } }
      }
    }

  fun startAdvertising(deviceName: String) {
    if (isAdvertising) return
    val options = AdvertisingOptions.Builder().setStrategy(STRATEGY).build()
    try {
      connectionsClient
        .startAdvertising(
          deviceName.ifBlank { "DROPZONE Device" },
          SERVICE_ID,
          connectionLifecycleCallback,
          options,
        )
        .addOnSuccessListener {
          isAdvertising = true
          updateRadioState()
        }
        .addOnFailureListener { e ->
          isAdvertising = false
          updateRadioState()
          val msg = friendlyError("Unable to start advertising", e)
          _events.tryEmit(NearbyEvent.Error(msg))
        }
    } catch (sec: SecurityException) {
      val msg = "Missing required Nearby permissions to advertise (${sec.localizedMessage})."
      _events.tryEmit(NearbyEvent.Error(msg))
    }
  }

  fun stopAdvertising() {
    if (!isAdvertising) return
    runCatching { connectionsClient.stopAdvertising() }
    isAdvertising = false
    updateRadioState()
  }

  fun startDiscovery() {
    if (isDiscovering) return
    val options = DiscoveryOptions.Builder().setStrategy(STRATEGY).build()
    try {
      connectionsClient
        .startDiscovery(SERVICE_ID, endpointDiscoveryCallback, options)
        .addOnSuccessListener {
          isDiscovering = true
          updateRadioState()
        }
        .addOnFailureListener { e ->
          isDiscovering = false
          updateRadioState()
          val msg = friendlyError("Unable to start discovery", e)
          _events.tryEmit(NearbyEvent.Error(msg))
        }
    } catch (sec: SecurityException) {
      val msg = "Missing required Nearby permissions to discover devices (${sec.localizedMessage})."
      _events.tryEmit(NearbyEvent.Error(msg))
    }
  }

  fun stopDiscovery() {
    if (!isDiscovering) return
    runCatching { connectionsClient.stopDiscovery() }
    isDiscovering = false
    updateRadioState()
  }

  fun clearDiscoveredPeers() {
    _discoveredPeers.value = emptyList()
  }

  fun requestConnection(localDeviceName: String, endpointId: String, peerName: String) {
    val current = _connectionState.value
    if (current is ConnectionUiState.Connected && current.endpointId == endpointId) return
    if (current is ConnectionUiState.RequestingConnection) return

    autoAcceptOutgoingEndpointId = endpointId
    pendingEndpointNames[endpointId] = peerName
    _connectionState.value = ConnectionUiState.RequestingConnection(endpointId, peerName)

    try {
      connectionsClient
        .requestConnection(
          localDeviceName.ifBlank { "DROPZONE Sender" },
          endpointId,
          connectionLifecycleCallback,
        )
        .addOnFailureListener { e ->
          autoAcceptOutgoingEndpointId = null
          pendingEndpointNames.remove(endpointId)
          val msg = friendlyError("Failed to connect to $peerName", e)
          _connectionState.value = ConnectionUiState.Error(msg)
          _events.tryEmit(NearbyEvent.Error(msg))
        }
    } catch (sec: SecurityException) {
      autoAcceptOutgoingEndpointId = null
      pendingEndpointNames.remove(endpointId)
      val msg = "Missing Nearby permissions to request connection."
      _connectionState.value = ConnectionUiState.Error(msg)
      _events.tryEmit(NearbyEvent.Error(msg))
    }
  }

  fun acceptPendingConnection(endpointId: String) {
    try {
      connectionsClient.acceptConnection(endpointId, payloadCallback).addOnFailureListener { e ->
        val msg = friendlyError("Failed to accept connection", e)
        _connectionState.value = ConnectionUiState.Error(msg)
        _events.tryEmit(NearbyEvent.Error(msg))
      }
    } catch (sec: SecurityException) {
      _events.tryEmit(NearbyEvent.Error("Missing Nearby permissions to accept connection."))
    }
  }

  fun rejectPendingConnection(endpointId: String) {
    pendingEndpointNames.remove(endpointId)
    runCatching { connectionsClient.rejectConnection(endpointId) }
    _connectionState.value = ConnectionUiState.Disconnected
  }

  fun disconnectFromEndpoint(endpointId: String) {
    connectedEndpointNames.remove(endpointId)
    pendingEndpointNames.remove(endpointId)
    if (autoAcceptOutgoingEndpointId == endpointId) autoAcceptOutgoingEndpointId = null
    runCatching { connectionsClient.disconnectFromEndpoint(endpointId) }
    if (connectedEndpointNames.isEmpty()) {
      _connectionState.value = ConnectionUiState.Disconnected
    }
  }

  fun disconnectAll() {
    connectedEndpointNames.clear()
    pendingEndpointNames.clear()
    autoAcceptOutgoingEndpointId = null
    runCatching { connectionsClient.stopAllEndpoints() }
    _connectionState.value = ConnectionUiState.Disconnected
  }

  fun sendBytesPayload(endpointId: String, bytes: ByteArray): Long? {
    return runCatching {
        val payload = Payload.fromBytes(bytes)
        connectionsClient.sendPayload(endpointId, payload)
        payload.id
      }
      .onFailure { e ->
        _events.tryEmit(NearbyEvent.Error(friendlyError("Failed to send control message", e)))
      }
      .getOrNull()
  }

  fun sendFilePayload(endpointId: String, payload: Payload, onFailure: (Throwable) -> Unit): Long {
    connectionsClient.sendPayload(endpointId, payload).addOnFailureListener(onFailure)
    return payload.id
  }

  fun cancelPayload(payloadId: Long) {
    runCatching { connectionsClient.cancelPayload(payloadId) }
  }

  fun consumeIncomingFilePayload(payloadId: Long): Payload? = incomingFilePayloads.remove(payloadId)

  fun clearErrorState() {
    if (_connectionState.value is ConnectionUiState.Error) {
      _connectionState.value = ConnectionUiState.Disconnected
    }
  }

  fun shutdown() {
    stopAdvertising()
    stopDiscovery()
    disconnectAll()
    incomingFilePayloads.clear()
    _discoveredPeers.value = emptyList()
  }

  private fun updateRadioState() {
    _radioState.value =
      when {
        isAdvertising && isDiscovering -> NearbyRadioState.AdvertisingAndDiscovering
        isAdvertising -> NearbyRadioState.Advertising
        isDiscovering -> NearbyRadioState.Discovering
        else -> NearbyRadioState.Idle
      }
  }

  private fun friendlyError(prefix: String, throwable: Throwable): String {
    if (throwable is ApiException) {
      return when (throwable.statusCode) {
        ConnectionsStatusCodes.STATUS_BLUETOOTH_ERROR ->
          "$prefix: Bluetooth error. Ensure Bluetooth is turned on."
        ConnectionsStatusCodes.STATUS_ALREADY_ADVERTISING -> "$prefix: Already advertising."
        ConnectionsStatusCodes.STATUS_ALREADY_DISCOVERING -> "$prefix: Already discovering."
        ConnectionsStatusCodes.STATUS_ALREADY_CONNECTED_TO_ENDPOINT ->
          "$prefix: Already connected to this device."
        ConnectionsStatusCodes.STATUS_OUT_OF_ORDER_API_CALL ->
          "$prefix: Nearby radio state reset required."
        ConnectionsStatusCodes.MISSING_PERMISSION_NEARBY_WIFI_DEVICES,
        ConnectionsStatusCodes.MISSING_PERMISSION_BLUETOOTH_SCAN,
        ConnectionsStatusCodes.MISSING_PERMISSION_BLUETOOTH_ADVERTISE,
        ConnectionsStatusCodes.MISSING_PERMISSION_BLUETOOTH_CONNECT,
        ConnectionsStatusCodes.MISSING_PERMISSION_ACCESS_FINE_LOCATION ->
          "$prefix: Required Nearby permissions were denied."
        17 -> "$prefix: Google Play Services Nearby API unavailable on this device."
        else -> "$prefix (${ConnectionsStatusCodes.getStatusCodeString(throwable.statusCode)})."
      }
    }
    return "$prefix: ${throwable.localizedMessage ?: "Unknown error"}"
  }
}
