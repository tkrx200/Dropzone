package com.example.transfer

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import com.example.data.FileMetadataResolver
import com.example.data.TransferHistoryRepository
import com.example.domain.ActiveTransfer
import com.example.domain.ConnectionUiState
import com.example.domain.IncomingBatchOffer
import com.example.domain.OfferedFileItem
import com.example.domain.SelectedFile
import com.example.domain.TransferDirection
import com.example.domain.TransferHistoryItem
import com.example.domain.TransferStatus
import com.example.domain.WireControlMessage
import com.example.networking.NearbyConnectionsManager
import com.example.networking.NearbyEvent
import com.example.settings.SettingsRepository
import com.example.settings.UserSettings
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

class TransferCoordinator(
  private val context: Context,
  private val nearbyManager: NearbyConnectionsManager,
  private val fileStorageManager: FileStorageManager,
  private val historyRepository: TransferHistoryRepository,
  private val settingsRepository: SettingsRepository,
) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  private val _selectedFiles = MutableStateFlow<List<SelectedFile>>(emptyList())
  val selectedFiles: StateFlow<List<SelectedFile>> = _selectedFiles.asStateFlow()

  private val _incomingBatchOffer = MutableStateFlow<IncomingBatchOffer?>(null)
  val incomingBatchOffer: StateFlow<IncomingBatchOffer?> = _incomingBatchOffer.asStateFlow()

  private val _activeTransfers = MutableStateFlow<List<ActiveTransfer>>(emptyList())
  val activeTransfers: StateFlow<List<ActiveTransfer>> = _activeTransfers.asStateFlow()

  private val _statusMessage = MutableStateFlow<String?>(null)
  val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

  private val _isResolvingFiles = MutableStateFlow(false)
  val isResolvingFiles: StateFlow<Boolean> = _isResolvingFiles.asStateFlow()

  private data class PendingOutgoingBatch(
    val batchId: String,
    val endpointId: String,
    val peerName: String,
    val files: List<SelectedFile>,
  )

  private data class SpeedSample(
    var lastTimeMs: Long,
    var lastBytes: Long,
    var smoothedBytesPerSec: Long = 0L,
  )

  private val pendingOutgoingBatches = ConcurrentHashMap<String, PendingOutgoingBatch>()
  private val incomingFileHeaders = ConcurrentHashMap<Long, WireControlMessage.FileHeader>()
  private val speedSamples = ConcurrentHashMap<Long, SpeedSample>()
  private val cancelledPayloadIds = ConcurrentHashMap.newKeySet<Long>()
  private val recordedHistoryTransferIds = ConcurrentHashMap.newKeySet<String>()

  private var currentSettings = UserSettings(deviceName = settingsRepository.defaultDeviceName)

  init {
    scope.launch {
      settingsRepository.settings.collect { settings -> currentSettings = settings }
    }
    scope.launch {
      nearbyManager.events.collect { event -> handleNearbyEvent(event) }
    }
  }

  fun clearStatusMessage() {
    _statusMessage.value = null
  }

  fun postStatusMessage(message: String) {
    _statusMessage.value = message
  }

  fun addSelectedUris(uris: List<Uri>) {
    if (uris.isEmpty()) return
    scope.launch {
      _isResolvingFiles.value = true
      try {
        val existingUris = _selectedFiles.value.map { it.uriString }.toHashSet()
        val resolved =
          withContext(Dispatchers.IO) {
            uris
              .distinctBy { it.toString() }
              .filterNot { it.toString() in existingUris }
              .mapNotNull { uri -> FileMetadataResolver.resolveSelectedFile(context, uri) }
          }
        if (resolved.isEmpty() && uris.isNotEmpty()) {
          _statusMessage.value = "Selected files are already queued or unreadable."
        } else {
          _selectedFiles.update { it + resolved }
        }
      } finally {
        _isResolvingFiles.value = false
      }
    }
  }

  fun removeSelectedFile(uriString: String) {
    _selectedFiles.update { list -> list.filterNot { it.uriString == uriString } }
  }

  fun clearSelectedFiles() {
    _selectedFiles.value = emptyList()
  }

  fun sendSelectedFilesToConnectedPeer() {
    val conn = nearbyManager.connectionState.value
    if (conn !is ConnectionUiState.Connected) {
      _statusMessage.value = "Connect to a nearby DROPZONE receiver before sending."
      return
    }
    val files = _selectedFiles.value
    if (files.isEmpty()) {
      _statusMessage.value = "Select at least one file to send."
      return
    }

    // Prevent duplicate concurrent batch submission of the exact same files to the same endpoint
    val duplicatePending =
      pendingOutgoingBatches.values.any {
        it.endpointId == conn.endpointId &&
          it.files.map { f -> f.uriString } == files.map { f -> f.uriString }
      }
    val duplicateActive =
      _activeTransfers.value.any { active ->
        active.endpointId == conn.endpointId &&
          active.direction == TransferDirection.SEND &&
          (active.status == TransferStatus.PENDING ||
            active.status == TransferStatus.AWAITING_APPROVAL ||
            active.status == TransferStatus.TRANSFERRING) &&
          files.any { it.fileName == active.fileName && it.sizeBytes == active.totalBytes }
      }

    if (duplicatePending || duplicateActive) {
      _statusMessage.value = "This transfer is already in progress to ${conn.peerName}."
      return
    }

    val batchId = UUID.randomUUID().toString()
    val pendingBatch =
      PendingOutgoingBatch(
        batchId = batchId,
        endpointId = conn.endpointId,
        peerName = conn.peerName,
        files = files,
      )
    pendingOutgoingBatches[batchId] = pendingBatch

    val offer =
      WireControlMessage.BatchOffer(
        batchId = batchId,
        senderName = currentSettings.deviceName,
        files =
          files.mapIndexed { index, file ->
            OfferedFileItem(
              fileId = "${batchId}_$index",
              fileName = file.fileName,
              sizeBytes = file.sizeBytes,
              mimeType = file.mimeType,
            )
          },
      )

    val sentId = sendControlMessage(conn.endpointId, offer)
    if (sentId == null) {
      pendingOutgoingBatches.remove(batchId)
      return
    }

    val placeholderTransfers =
      files.mapIndexed { index, file ->
        ActiveTransfer(
          transferId = "${batchId}_$index",
          payloadId = -1L - index - System.currentTimeMillis().rem(10000),
          batchId = batchId,
          endpointId = conn.endpointId,
          peerName = conn.peerName,
          direction = TransferDirection.SEND,
          fileName = file.fileName,
          mimeType = file.mimeType,
          totalBytes = file.sizeBytes,
          bytesTransferred = 0L,
          speedBytesPerSec = 0L,
          etaSeconds = null,
          status = TransferStatus.AWAITING_APPROVAL,
        )
      }
    _activeTransfers.update { current -> placeholderTransfers + current }
    _statusMessage.value = "Waiting for ${conn.peerName} to accept ${files.size} file(s)…"
  }

  fun acceptIncomingBatch() {
    val offer = _incomingBatchOffer.value ?: return
    if (!offer.hasSufficientStorage) {
      _statusMessage.value =
        "Not enough storage on device to accept ${FileMetadataResolver.formatBytes(offer.totalBytes)}."
      return
    }
    _incomingBatchOffer.value = null
    sendControlMessage(offer.endpointId, WireControlMessage.BatchAccept(offer.batchId))
    _statusMessage.value = "Accepted transfer from ${offer.senderName}."
  }

  fun rejectIncomingBatch() {
    val offer = _incomingBatchOffer.value ?: return
    _incomingBatchOffer.value = null
    sendControlMessage(
      offer.endpointId,
      WireControlMessage.BatchReject(offer.batchId, "Rejected by receiver"),
    )
    _statusMessage.value = "Rejected transfer from ${offer.senderName}."
  }

  fun cancelTransfer(transferId: String) {
    val target = _activeTransfers.value.firstOrNull { it.transferId == transferId } ?: return
    if (target.status == TransferStatus.COMPLETED ||
      target.status == TransferStatus.FAILED ||
      target.status == TransferStatus.CANCELLED
    ) {
      return
    }

    if (target.payloadId > 0L) {
      cancelledPayloadIds.add(target.payloadId)
      nearbyManager.cancelPayload(target.payloadId)
    }

    sendControlMessage(
      target.endpointId,
      WireControlMessage.CancelTransfer(payloadId = target.payloadId, transferId = target.transferId),
    )

    if (target.direction == TransferDirection.RECEIVE && target.payloadId > 0L) {
      nearbyManager.consumeIncomingFilePayload(target.payloadId)?.asFile()?.asUri()?.let { uri ->
        scope.launch(Dispatchers.IO) { runCatching { context.contentResolver.delete(uri, null, null) } }
      }
    }

    updateTransferAndRecord(target.transferId) {
      it.copy(
        status = TransferStatus.CANCELLED,
        speedBytesPerSec = 0L,
        etaSeconds = null,
        errorMessage = "Cancelled by user",
      )
    }
  }

  fun clearFinishedSessionTransfers() {
    _activeTransfers.update { list ->
      list.filter {
        it.status == TransferStatus.PENDING ||
          it.status == TransferStatus.AWAITING_APPROVAL ||
          it.status == TransferStatus.TRANSFERRING
      }
    }
  }

  private suspend fun handleNearbyEvent(event: NearbyEvent) {
    when (event) {
      is NearbyEvent.BytesReceived -> handleBytesMessage(event.endpointId, event.bytes)
      is NearbyEvent.FilePayloadReceived -> handleFilePayloadStarted(event.endpointId, event.payload)
      is NearbyEvent.TransferUpdate -> handleTransferUpdate(event.endpointId, event.update)
      is NearbyEvent.Connected -> {
        _statusMessage.value = "Connected to ${event.peerName}."
      }
      is NearbyEvent.Disconnected -> handlePeerDisconnected(event.endpointId, event.peerName)
      is NearbyEvent.Error -> {
        _statusMessage.value = event.message
      }
    }
  }

  private suspend fun handleBytesMessage(endpointId: String, bytes: ByteArray) {
    val raw = String(bytes, StandardCharsets.UTF_8)
    val message = runCatching { json.decodeFromString<WireControlMessage>(raw) }.getOrNull() ?: return

    when (message) {
      is WireControlMessage.BatchOffer -> {
        val totalBytes = message.files.sumOf { it.sizeBytes.coerceAtLeast(0L) }
        val storage = FileMetadataResolver.getStorageInfo()
        val offer =
          IncomingBatchOffer(
            batchId = message.batchId,
            endpointId = endpointId,
            senderName = message.senderName,
            files = message.files,
            totalBytes = totalBytes,
            availableStorageBytes = storage.availableBytes,
          )
        val settings = settingsRepository.settings.first()
        if (!settings.requireTransferApproval && offer.hasSufficientStorage) {
          sendControlMessage(endpointId, WireControlMessage.BatchAccept(offer.batchId))
        } else {
          _incomingBatchOffer.value = offer
        }
      }

      is WireControlMessage.BatchAccept -> {
        val batch = pendingOutgoingBatches.remove(message.batchId) ?: return
        dispatchOutgoingBatch(batch)
      }

      is WireControlMessage.BatchReject -> {
        pendingOutgoingBatches.remove(message.batchId)
        _activeTransfers.update { list ->
          list.map { item ->
            if (item.batchId == message.batchId && item.status == TransferStatus.AWAITING_APPROVAL) {
              item.copy(status = TransferStatus.CANCELLED, errorMessage = message.reason)
            } else {
              item
            }
          }
        }
        _statusMessage.value = "Transfer declined by receiver."
      }

      is WireControlMessage.FileHeader -> {
        incomingFileHeaders[message.payloadId] = message
        val peerName =
          (nearbyManager.connectionState.value as? ConnectionUiState.Connected)?.peerName
            ?: "DROPZONE Sender"

        val existing = _activeTransfers.value.any { it.payloadId == message.payloadId }
        if (!existing) {
          val transfer =
            ActiveTransfer(
              transferId = message.transferId,
              payloadId = message.payloadId,
              batchId = message.batchId,
              endpointId = endpointId,
              peerName = peerName,
              direction = TransferDirection.RECEIVE,
              fileName = message.fileName,
              mimeType = message.mimeType,
              totalBytes = message.sizeBytes,
              bytesTransferred = 0L,
              speedBytesPerSec = 0L,
              etaSeconds = null,
              status = TransferStatus.PENDING,
            )
          _activeTransfers.update { current -> listOf(transfer) + current }
        } else {
          _activeTransfers.update { list ->
            list.map {
              if (it.payloadId == message.payloadId) {
                it.copy(
                  transferId = message.transferId,
                  batchId = message.batchId,
                  fileName = message.fileName,
                  mimeType = message.mimeType,
                  totalBytes = message.sizeBytes,
                )
              } else {
                it
              }
            }
          }
        }
      }

      is WireControlMessage.CancelTransfer -> {
        if (message.payloadId > 0L) {
          cancelledPayloadIds.add(message.payloadId)
          nearbyManager.cancelPayload(message.payloadId)
          nearbyManager.consumeIncomingFilePayload(message.payloadId)?.asFile()?.asUri()?.let { uri ->
            scope.launch(Dispatchers.IO) { runCatching { context.contentResolver.delete(uri, null, null) } }
          }
        }
        val target =
          _activeTransfers.value.firstOrNull {
            it.transferId == message.transferId ||
              (message.payloadId > 0L && it.payloadId == message.payloadId)
          }
        if (target != null &&
          target.status != TransferStatus.COMPLETED &&
          target.status != TransferStatus.CANCELLED
        ) {
          updateTransferAndRecord(target.transferId) {
            it.copy(
              status = TransferStatus.CANCELLED,
              speedBytesPerSec = 0L,
              etaSeconds = null,
              errorMessage = "Cancelled by peer",
            )
          }
        }
      }

      is WireControlMessage.TransferResultAck -> {
        if (!message.success) {
          val target =
            _activeTransfers.value.firstOrNull {
              it.transferId == message.transferId || it.payloadId == message.payloadId
            }
          if (target != null) {
            updateTransferAndRecord(target.transferId) {
              it.copy(
                status = TransferStatus.FAILED,
                errorMessage = message.errorMessage ?: "Receiver failed to save file",
              )
            }
          }
        }
      }
    }
  }

  private fun dispatchOutgoingBatch(batch: PendingOutgoingBatch) {
    scope.launch(Dispatchers.IO) {
      for ((index, file) in batch.files.withIndex()) {
        val transferId = "${batch.batchId}_$index"
        val currentConn = nearbyManager.connectionState.value
        if (currentConn !is ConnectionUiState.Connected || currentConn.endpointId != batch.endpointId) {
          updateTransferAndRecord(transferId) {
            it.copy(status = TransferStatus.FAILED, errorMessage = "Disconnected before send started")
          }
          continue
        }

        val pfd =
          runCatching { context.contentResolver.openFileDescriptor(Uri.parse(file.uriString), "r") }
            .getOrNull()

        if (pfd == null) {
          updateTransferAndRecord(transferId) {
            it.copy(status = TransferStatus.FAILED, errorMessage = "Unable to read selected file.")
          }
          continue
        }

        val filePayload = Payload.fromFile(pfd)
        val payloadId = filePayload.id

        _activeTransfers.update { list ->
          list.map { item ->
            if (item.transferId == transferId) {
              item.copy(
                payloadId = payloadId,
                status = TransferStatus.TRANSFERRING,
                startedAtMillis = System.currentTimeMillis(),
              )
            } else {
              item
            }
          }
        }

        val header =
          WireControlMessage.FileHeader(
            payloadId = payloadId,
            transferId = transferId,
            batchId = batch.batchId,
            fileName = file.fileName,
            sizeBytes = file.sizeBytes,
            mimeType = file.mimeType,
          )
        sendControlMessage(batch.endpointId, header)

        nearbyManager.sendFilePayload(batch.endpointId, filePayload) { error ->
          updateTransferAndRecord(transferId) {
            it.copy(
              status = TransferStatus.FAILED,
              speedBytesPerSec = 0L,
              etaSeconds = null,
              errorMessage = error.localizedMessage ?: "Failed to queue file payload",
            )
          }
        }
      }
    }
  }

  private fun handleFilePayloadStarted(endpointId: String, payload: Payload) {
    val header = incomingFileHeaders[payload.id]
    val peerName =
      (nearbyManager.connectionState.value as? ConnectionUiState.Connected)?.peerName
        ?: "DROPZONE Sender"

    val existing = _activeTransfers.value.any { it.payloadId == payload.id }
    if (!existing) {
      val transfer =
        ActiveTransfer(
          transferId = header?.transferId ?: UUID.randomUUID().toString(),
          payloadId = payload.id,
          batchId = header?.batchId ?: "",
          endpointId = endpointId,
          peerName = peerName,
          direction = TransferDirection.RECEIVE,
          fileName = header?.fileName ?: "incoming_${payload.id}",
          mimeType = header?.mimeType ?: "application/octet-stream",
          totalBytes = header?.sizeBytes ?: 0L,
          bytesTransferred = 0L,
          speedBytesPerSec = 0L,
          etaSeconds = null,
          status = TransferStatus.TRANSFERRING,
        )
      _activeTransfers.update { current -> listOf(transfer) + current }
    }
  }

  private fun handleTransferUpdate(endpointId: String, update: PayloadTransferUpdate) {
    val payloadId = update.payloadId
    val matchingTransfer = _activeTransfers.value.firstOrNull { it.payloadId == payloadId } ?: return

    when (update.status) {
      PayloadTransferUpdate.Status.IN_PROGRESS -> {
        if (payloadId in cancelledPayloadIds) return
        val total =
          if (update.totalBytes > 0L) update.totalBytes else matchingTransfer.totalBytes
        val transferred = update.bytesTransferred.coerceAtLeast(0L)
        val (speed, eta) = updateSpeedAndEta(payloadId, transferred, total)

        _activeTransfers.update { list ->
          list.map { item ->
            if (item.payloadId == payloadId &&
              item.status != TransferStatus.CANCELLED &&
              item.status != TransferStatus.FAILED
            ) {
              item.copy(
                totalBytes = total,
                bytesTransferred = transferred,
                speedBytesPerSec = speed,
                etaSeconds = eta,
                status = TransferStatus.TRANSFERRING,
              )
            } else {
              item
            }
          }
        }
      }

      PayloadTransferUpdate.Status.SUCCESS -> {
        speedSamples.remove(payloadId)
        if (payloadId in cancelledPayloadIds) {
          nearbyManager.consumeIncomingFilePayload(payloadId)
          return
        }

        if (matchingTransfer.direction == TransferDirection.SEND) {
          updateTransferAndRecord(matchingTransfer.transferId) {
            it.copy(
              bytesTransferred = it.totalBytes,
              speedBytesPerSec = 0L,
              etaSeconds = 0L,
              status = TransferStatus.COMPLETED,
            )
          }
        } else {
          finalizeReceivedFile(endpointId, matchingTransfer, payloadId)
        }
      }

      PayloadTransferUpdate.Status.FAILURE -> {
        speedSamples.remove(payloadId)
        incomingFileHeaders.remove(payloadId)
        nearbyManager.consumeIncomingFilePayload(payloadId)?.asFile()?.asUri()?.let { uri ->
          scope.launch(Dispatchers.IO) { runCatching { context.contentResolver.delete(uri, null, null) } }
        }
        if (matchingTransfer.status != TransferStatus.CANCELLED) {
          updateTransferAndRecord(matchingTransfer.transferId) {
            it.copy(
              status = TransferStatus.FAILED,
              speedBytesPerSec = 0L,
              etaSeconds = null,
              errorMessage = "Transfer interrupted or failed.",
            )
          }
        }
      }

      PayloadTransferUpdate.Status.CANCELED -> {
        speedSamples.remove(payloadId)
        incomingFileHeaders.remove(payloadId)
        nearbyManager.consumeIncomingFilePayload(payloadId)?.asFile()?.asUri()?.let { uri ->
          scope.launch(Dispatchers.IO) { runCatching { context.contentResolver.delete(uri, null, null) } }
        }
        updateTransferAndRecord(matchingTransfer.transferId) {
          it.copy(
            status = TransferStatus.CANCELLED,
            speedBytesPerSec = 0L,
            etaSeconds = null,
            errorMessage = it.errorMessage ?: "Transfer cancelled",
          )
        }
      }
    }
  }

  private fun finalizeReceivedFile(
    endpointId: String,
    transfer: ActiveTransfer,
    payloadId: Long,
  ) {
    val payload = nearbyManager.consumeIncomingFilePayload(payloadId)
    val header = incomingFileHeaders.remove(payloadId)
    if (payload == null) {
      updateTransferAndRecord(transfer.transferId) {
        it.copy(status = TransferStatus.FAILED, errorMessage = "Missing incoming file payload.")
      }
      return
    }

    val expectedName = header?.fileName ?: transfer.fileName
    val expectedMime = header?.mimeType ?: transfer.mimeType
    val expectedSize = header?.sizeBytes ?: transfer.totalBytes

    scope.launch {
      val saveResult =
        fileStorageManager.saveReceivedPayload(
          payload = payload,
          requestedFileName = expectedName,
          mimeType = expectedMime,
          expectedSizeBytes = expectedSize,
          verifyExactSize = currentSettings.autoVerifyFileSize,
        )

      saveResult
        .onSuccess { saved ->
          sendControlMessage(
            endpointId,
            WireControlMessage.TransferResultAck(
              payloadId = payloadId,
              transferId = transfer.transferId,
              success = true,
            ),
          )
          updateTransferAndRecord(transfer.transferId) {
            it.copy(
              fileName = saved.finalFileName,
              totalBytes = saved.bytesWritten,
              bytesTransferred = saved.bytesWritten,
              speedBytesPerSec = 0L,
              etaSeconds = 0L,
              status = TransferStatus.COMPLETED,
              savedUriString = saved.uriString,
            )
          }
        }
        .onFailure { error ->
          val msg = error.localizedMessage ?: "Failed to save received file."
          sendControlMessage(
            endpointId,
            WireControlMessage.TransferResultAck(
              payloadId = payloadId,
              transferId = transfer.transferId,
              success = false,
              errorMessage = msg,
            ),
          )
          updateTransferAndRecord(transfer.transferId) {
            it.copy(
              status = TransferStatus.FAILED,
              speedBytesPerSec = 0L,
              etaSeconds = null,
              errorMessage = msg,
            )
          }
        }
    }
  }

  private fun handlePeerDisconnected(endpointId: String, peerName: String) {
    if (_incomingBatchOffer.value?.endpointId == endpointId) {
      _incomingBatchOffer.value = null
    }

    pendingOutgoingBatches.entries
      .filter { it.value.endpointId == endpointId }
      .forEach { pendingOutgoingBatches.remove(it.key) }

    val affectedIds =
      _activeTransfers.value
        .filter {
          it.endpointId == endpointId &&
            (it.status == TransferStatus.PENDING ||
              it.status == TransferStatus.AWAITING_APPROVAL ||
              it.status == TransferStatus.TRANSFERRING)
        }
        .map { it.transferId }

    affectedIds.forEach { id ->
      updateTransferAndRecord(id) {
        it.copy(
          status = TransferStatus.FAILED,
          speedBytesPerSec = 0L,
          etaSeconds = null,
          errorMessage = "$peerName disconnected before transfer finished.",
        )
      }
    }
    _statusMessage.value = "$peerName disconnected."
  }

  private fun updateSpeedAndEta(
    payloadId: Long,
    bytesTransferred: Long,
    totalBytes: Long,
  ): Pair<Long, Long?> {
    val now = SystemClock.elapsedRealtime()
    val sample = speedSamples.getOrPut(payloadId) { SpeedSample(lastTimeMs = now, lastBytes = 0L) }
    val dtMs = now - sample.lastTimeMs
    if (dtMs >= 450L) {
      val dBytes = (bytesTransferred - sample.lastBytes).coerceAtLeast(0L)
      val instantSpeed = (dBytes * 1000L) / dtMs
      sample.smoothedBytesPerSec =
        if (sample.smoothedBytesPerSec == 0L) {
          instantSpeed
        } else {
          ((sample.smoothedBytesPerSec * 7L) + (instantSpeed * 3L)) / 10L
        }
      sample.lastTimeMs = now
      sample.lastBytes = bytesTransferred
    }

    val speed = sample.smoothedBytesPerSec
    val eta =
      if (speed > 2048L && totalBytes > bytesTransferred) {
        (totalBytes - bytesTransferred) / speed
      } else {
        null
      }
    return speed to eta
  }

  private fun sendControlMessage(endpointId: String, message: WireControlMessage): Long? {
    val encoded = json.encodeToString(WireControlMessage.serializer(), message)
    return nearbyManager.sendBytesPayload(endpointId, encoded.toByteArray(StandardCharsets.UTF_8))
  }

  private fun updateTransferAndRecord(
    transferId: String,
    transform: (ActiveTransfer) -> ActiveTransfer,
  ) {
    var updatedItem: ActiveTransfer? = null
    _activeTransfers.update { list ->
      list.map { item ->
        if (item.transferId == transferId) {
          transform(item).also { updatedItem = it }
        } else {
          item
        }
      }
    }

    val terminal = updatedItem ?: return
    if (terminal.status == TransferStatus.COMPLETED ||
      terminal.status == TransferStatus.FAILED ||
      terminal.status == TransferStatus.CANCELLED
    ) {
      if (recordedHistoryTransferIds.add(terminal.transferId)) {
        scope.launch {
          historyRepository.recordTransfer(
            TransferHistoryItem(
              id = 0L,
              transferId = terminal.transferId,
              fileName = terminal.fileName,
              sizeBytes = terminal.totalBytes,
              mimeType = terminal.mimeType,
              direction = terminal.direction,
              status = terminal.status,
              peerName = terminal.peerName,
              timestampMillis = System.currentTimeMillis(),
              savedUriString = terminal.savedUriString,
              errorMessage = terminal.errorMessage,
            ),
          )
        }
      }
    }
  }

  fun shutdown() {
    nearbyManager.shutdown()
  }
}
