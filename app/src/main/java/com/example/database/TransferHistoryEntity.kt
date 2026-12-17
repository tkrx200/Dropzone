package com.example.database

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.TransferDirection
import com.example.domain.TransferHistoryItem
import com.example.domain.TransferStatus

@Entity(tableName = "transfer_history")
data class TransferHistoryEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val transferId: String,
  val fileName: String,
  val sizeBytes: Long,
  val mimeType: String,
  val direction: String,
  val status: String,
  val peerName: String,
  val timestampMillis: Long,
  val savedUriString: String? = null,
  val errorMessage: String? = null,
) {
  fun toDomain(): TransferHistoryItem {
    val parsedDirection =
      runCatching { TransferDirection.valueOf(direction) }.getOrDefault(TransferDirection.RECEIVE)
    val parsedStatus =
      runCatching { TransferStatus.valueOf(status) }.getOrDefault(TransferStatus.FAILED)
    return TransferHistoryItem(
      id = id,
      transferId = transferId,
      fileName = fileName,
      sizeBytes = sizeBytes,
      mimeType = mimeType,
      direction = parsedDirection,
      status = parsedStatus,
      peerName = peerName,
      timestampMillis = timestampMillis,
      savedUriString = savedUriString,
      errorMessage = errorMessage,
    )
  }

  companion object {
    fun fromDomain(item: TransferHistoryItem): TransferHistoryEntity =
      TransferHistoryEntity(
        id = item.id,
        transferId = item.transferId,
        fileName = item.fileName,
        sizeBytes = item.sizeBytes,
        mimeType = item.mimeType,
        direction = item.direction.name,
        status = item.status.name,
        peerName = item.peerName,
        timestampMillis = item.timestampMillis,
        savedUriString = item.savedUriString,
        errorMessage = item.errorMessage,
      )
  }
}
