package com.example.ui.screens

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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FileMetadataResolver
import com.example.domain.TransferDirection
import com.example.domain.TransferHistoryItem
import com.example.domain.TransferStatus
import com.example.ui.components.DirectionTag
import com.example.ui.components.DropzonePanel
import com.example.ui.components.TransferStatusBadge
import com.example.ui.theme.DropzoneError
import com.example.ui.theme.DropzoneLime
import com.example.ui.theme.DropzoneOnLime

private enum class HistoryFilter(val label: String) {
  ALL("ALL"),
  SENT("SENT"),
  RECEIVED("RECEIVED"),
}

@Composable
fun HistoryScreen(
  historyItems: List<TransferHistoryItem>,
  onOpenFile: (TransferHistoryItem) -> Unit,
  onDeleteEntry: (Long) -> Unit,
  onClearAll: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedFilter by remember { mutableStateOf(HistoryFilter.ALL) }
  var showClearConfirm by remember { mutableStateOf(false) }

  val filteredItems =
    remember(historyItems, selectedFilter) {
      when (selectedFilter) {
        HistoryFilter.ALL -> historyItems
        HistoryFilter.SENT -> historyItems.filter { it.direction == TransferDirection.SEND }
        HistoryFilter.RECEIVED -> historyItems.filter { it.direction == TransferDirection.RECEIVE }
      }
    }

  if (showClearConfirm) {
    AlertDialog(
      onDismissRequest = { showClearConfirm = false },
      containerColor = MaterialTheme.colorScheme.surfaceContainer,
      title = { Text("Clear Transfer History?") },
      text = {
        Text(
          "This removes transfer log entries from DROPZONE. Previously saved files in Downloads/DROPZONE are not deleted.",
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            showClearConfirm = false
            onClearAll()
          },
          modifier = Modifier.testTag("confirm_clear_history_button"),
        ) {
          Text("Clear All", color = DropzoneError)
        }
      },
      dismissButton = {
        TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
      },
    )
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
          text = "HISTORY",
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        if (historyItems.isNotEmpty()) {
          TextButton(
            onClick = { showClearConfirm = true },
            modifier = Modifier.testTag("history_clear_all_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Delete,
              contentDescription = null,
              tint = DropzoneError,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(stringResource(R.string.action_clear_history), color = DropzoneError)
          }
        }
      }
    }

    item {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        HistoryFilter.entries.forEach { filter ->
          val selected = selectedFilter == filter
          FilterChip(
            selected = selected,
            onClick = { selectedFilter = filter },
            label = {
              Text(
                text = filter.label,
                style = MaterialTheme.typography.labelMedium,
              )
            },
            modifier = Modifier.testTag("history_filter_${filter.name.lowercase()}"),
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = DropzoneLime,
                selectedLabelColor = DropzoneOnLime,
              ),
          )
        }
      }
    }

    if (filteredItems.isEmpty()) {
      item {
        DropzonePanel {
          Text(
            text = stringResource(R.string.history_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    } else {
      items(filteredItems, key = { it.id }) { item ->
        DropzonePanel {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.weight(1f).padding(end = 8.dp),
            ) {
              DirectionTag(direction = item.direction)
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = item.fileName,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            TransferStatusBadge(status = item.status)
          }

          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text =
              "${FileMetadataResolver.formatBytes(item.sizeBytes)} • ${item.peerName} • ${
                FileMetadataResolver.formatTimestamp(item.timestampMillis)
              }",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          if (!item.errorMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = item.errorMessage,
              style = MaterialTheme.typography.bodySmall,
              color = DropzoneError,
            )
          }

          Spacer(modifier = Modifier.height(8.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            if (item.status == TransferStatus.COMPLETED &&
              item.direction == TransferDirection.RECEIVE &&
              !item.savedUriString.isNullOrBlank()
            ) {
              OutlinedButton(
                onClick = { onOpenFile(item) },
                modifier = Modifier.testTag("history_open_file_button"),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.action_open_file))
              }
            } else {
              Spacer(modifier = Modifier.width(1.dp))
            }

            IconButton(
              onClick = { onDeleteEntry(item.id) },
              modifier = Modifier.testTag("history_delete_entry_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.DeleteOutline,
                contentDescription = "Delete history entry",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }
    }
  }
}
