package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FileMetadataResolver
import com.example.domain.ActiveTransfer
import com.example.domain.TransferDirection
import com.example.domain.TransferStatus
import com.example.ui.components.DirectionTag
import com.example.ui.components.DropzonePanel
import com.example.ui.components.TransferStatusBadge
import com.example.ui.theme.DropzoneError
import com.example.ui.theme.DropzoneLime
import com.example.ui.theme.DropzoneSuccess

@Composable
fun TransfersScreen(
  transfers: List<ActiveTransfer>,
  onCancelTransfer: (String) -> Unit,
  onOpenCompletedFile: (ActiveTransfer) -> Unit,
  onClearFinished: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val hasFinished =
    transfers.any {
      it.status == TransferStatus.COMPLETED ||
        it.status == TransferStatus.FAILED ||
        it.status == TransferStatus.CANCELLED
    }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(R.string.transfers_active),
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        if (hasFinished) {
          TextButton(
            onClick = onClearFinished,
            modifier = Modifier.testTag("transfers_clear_finished_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.DeleteSweep,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text("Clear Done")
          }
        }
      }
    }

    if (transfers.isEmpty()) {
      item {
        DropzonePanel {
          Text(
            text = stringResource(R.string.transfers_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    } else {
      items(transfers, key = { it.transferId }) { transfer ->
        TransferCard(
          transfer = transfer,
          onCancel = { onCancelTransfer(transfer.transferId) },
          onOpenFile = { onOpenCompletedFile(transfer) },
        )
      }
    }
  }
}

@Composable
private fun TransferCard(
  transfer: ActiveTransfer,
  onCancel: () -> Unit,
  onOpenFile: () -> Unit,
) {
  val animatedProgress by
    animateFloatAsState(
      targetValue = transfer.progressFraction,
      label = "transfer_progress",
    )
  val isRunning =
    transfer.status == TransferStatus.PENDING ||
      transfer.status == TransferStatus.AWAITING_APPROVAL ||
      transfer.status == TransferStatus.TRANSFERRING

  val borderColor =
    when (transfer.status) {
      TransferStatus.COMPLETED -> DropzoneSuccess.copy(alpha = 0.6f)
      TransferStatus.FAILED -> DropzoneError.copy(alpha = 0.6f)
      TransferStatus.TRANSFERRING -> DropzoneLime.copy(alpha = 0.6f)
      else -> MaterialTheme.colorScheme.outlineVariant
    }

  DropzonePanel(borderColor = borderColor) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.weight(1f).padding(end = 8.dp),
      ) {
        DirectionTag(direction = transfer.direction)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = transfer.fileName,
          style = MaterialTheme.typography.titleMedium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      TransferStatusBadge(status = transfer.status)
    }

    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = "Peer: ${transfer.peerName} • ${FileMetadataResolver.formatBytes(transfer.totalBytes)}",
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    Spacer(modifier = Modifier.height(10.dp))
    LinearProgressIndicator(
      progress = { animatedProgress },
      modifier = Modifier.fillMaxWidth().height(6.dp),
      color =
        when (transfer.status) {
          TransferStatus.COMPLETED -> DropzoneSuccess
          TransferStatus.FAILED -> DropzoneError
          else -> DropzoneLime
        },
      trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )

    Spacer(modifier = Modifier.height(8.dp))
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text =
          "${transfer.progressPercent}% • ${
            FileMetadataResolver.formatBytes(transfer.bytesTransferred)
          } / ${FileMetadataResolver.formatBytes(transfer.totalBytes)}",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
      if (transfer.status == TransferStatus.TRANSFERRING) {
        val etaText = transfer.etaSeconds?.let { " • ETA ${FileMetadataResolver.formatEta(it)}" }.orEmpty()
        Text(
          text = "${FileMetadataResolver.formatSpeed(transfer.speedBytesPerSec)}$etaText",
          style = MaterialTheme.typography.labelMedium,
          color = DropzoneLime,
        )
      }
    }

    if (!transfer.errorMessage.isNullOrBlank()) {
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = transfer.errorMessage,
        style = MaterialTheme.typography.bodySmall,
        color = if (transfer.status == TransferStatus.FAILED) DropzoneError else MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    if (isRunning) {
      Spacer(modifier = Modifier.height(10.dp))
      OutlinedButton(
        onClick = onCancel,
        modifier = Modifier.fillMaxWidth().testTag("cancel_transfer_button"),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = DropzoneError),
      ) {
        Icon(
          imageVector = Icons.Filled.Cancel,
          contentDescription = null,
          modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(stringResource(R.string.action_cancel))
      }
    } else if (transfer.status == TransferStatus.COMPLETED &&
      transfer.direction == TransferDirection.RECEIVE &&
      !transfer.savedUriString.isNullOrBlank()
    ) {
      Spacer(modifier = Modifier.height(10.dp))
      OutlinedButton(
        onClick = onOpenFile,
        modifier = Modifier.fillMaxWidth().testTag("open_transfer_file_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.OpenInNew,
          contentDescription = null,
          modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text("Open Saved File")
      }
    }
  }
}
