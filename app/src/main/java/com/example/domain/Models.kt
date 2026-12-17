package com.example.domain

import kotlinx.serialization.Serializable

enum class TransferDirection {
  SEND,
  RECEIVE,
}

enum class TransferStatus {
  PENDING,
  AWAITING_APPROVAL,
  TRANSFERRING,
  COMPLETED,
  FAILED,
  CANCELLED,
}

enum class FileCategory(val label: String) {
  IMAGE("IMG"),
  VIDEO("VID"),
  AUDIO("AUD"),
  DOCUMENT("DOC"),
  APK("APK"),
  ARCHIVE("ARC"),
  OTHER("BIN"),
}

data class SelectedFile(
  val uriString: String,
  val fileName: String,
  val sizeBytes: Long,
  val mimeType: String,
  val category: FileCategory,
)

data class DiscoveredPeer(
  val endpointId: String,
  val deviceName: String,
  val discoveredAtMillis: Long = System.currentTimeMillis(),
)

sealed interface NearbyRadioState {
  data object Idle : NearbyRadioState

  data object Advertising : NearbyRadioState

  data object Discovering : NearbyRadioState

  data object AdvertisingAndDiscovering : NearbyRadioState
}

sealed interface ConnectionUiState {
  data object Disconnected : ConnectionUiState

  data class RequestingConnection(val endpointId: String, val peerName: String) : ConnectionUiState

  data class PendingUserApproval(
    val endpointId: String,
    val peerName: String,
    val authDigits: String,
    val isIncoming: Boolean,
  ) : ConnectionUiState

  data class Connected(val endpointId: String, val peerName: String) : ConnectionUiState

  data class Error(val message: String) : ConnectionUiState
}

@Serializable
data class OfferedFileItem(
  val fileId: String,
  val fileName: String,
  val sizeBytes: Long,
  val mimeType: String,
)

data class IncomingBatchOffer(
  val batchId: String,
  val endpointId: String,
  val senderName: String,
  val files: List<OfferedFileItem>,
  val totalBytes: Long,
  val availableStorageBytes: Long,
) {
  val hasSufficientStorage: Boolean
    get() = availableStorageBytes > totalBytes + STORAGE_SAFETY_MARGIN_BYTES

  companion object {
    const val STORAGE_SAFETY_MARGIN_BYTES = 10L * 1024L * 1024L
  }
}

data class ActiveTransfer(
  val transferId: String,
  val payloadId: Long,
  val batchId: String,
  val endpointId: String,
  val peerName: String,
  val direction: TransferDirection,
  val fileName: String,
  val mimeType: String,
  val totalBytes: Long,
  val bytesTransferred: Long,
  val speedBytesPerSec: Long,
  val etaSeconds: Long?,
  val status: TransferStatus,
  val errorMessage: String? = null,
  val savedUriString: String? = null,
  val startedAtMillis: Long = System.currentTimeMillis(),
) {
  val progressFraction: Float
    get() =
      when {
        status == TransferStatus.COMPLETED -> 1f
        totalBytes <= 0L -> 0f
        else -> (bytesTransferred.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
      }

  val progressPercent: Int
    get() = (progressFraction * 100f).toInt().coerceIn(0, 100)
}

data class TransferHistoryItem(
  val id: Long,
  val transferId: String,
  val fileName: String,
  val sizeBytes: Long,
  val mimeType: String,
  val direction: TransferDirection,
  val status: TransferStatus,
  val peerName: String,
  val timestampMillis: Long,
  val savedUriString: String?,
  val errorMessage: String?,
)

@Serializable
sealed interface WireControlMessage {
  @Serializable
  data class BatchOffer(
    val batchId: String,
    val senderName: String,
    val files: List<OfferedFileItem>,
  ) : WireControlMessage

  @Serializable
  data class BatchAccept(val batchId: String) : WireControlMessage

  @Serializable
  data class BatchReject(val batchId: String, val reason: String) : WireControlMessage

  @Serializable
  data class FileHeader(
    val payloadId: Long,
    val transferId: String,
    val batchId: String,
    val fileName: String,
    val sizeBytes: Long,
    val mimeType: String,
  ) : WireControlMessage

  @Serializable
  data class CancelTransfer(val payloadId: Long, val transferId: String) : WireControlMessage

  @Serializable
  data class TransferResultAck(
    val payloadId: Long,
    val transferId: String,
    val success: Boolean,
    val errorMessage: String? = null,
  ) : WireControlMessage
}
