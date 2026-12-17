package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FileMetadataResolver
import com.example.domain.ConnectionUiState
import com.example.domain.NearbyRadioState
import com.example.domain.TransferHistoryItem
import com.example.permissions.PermissionStatus
import com.example.permissions.RadioEnvironmentStatus
import com.example.ui.components.ConnectionStatusBadge
import com.example.ui.components.DirectionTag
import com.example.ui.components.DropzonePanel
import com.example.ui.components.PermissionAndRadioGuardCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.TransferStatusBadge
import com.example.ui.theme.DropzoneLime
import com.example.ui.theme.DropzoneOnLime

@Composable
fun HomeScreen(
  deviceName: String,
  connectionState: ConnectionUiState,
  radioState: NearbyRadioState,
  activeTransferCount: Int,
  recentHistory: List<TransferHistoryItem>,
  permissionStatus: PermissionStatus,
  radioEnvironment: RadioEnvironmentStatus,
  onNavigateSend: () -> Unit,
  onNavigateReceive: () -> Unit,
  onNavigateTransfers: () -> Unit,
  onNavigateHistory: () -> Unit,
  onNavigateSettings: () -> Unit,
  onRequestPermissions: () -> Unit,
  onOpenAppSettings: () -> Unit,
  onOpenHistoryFile: (TransferHistoryItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
              text = "DROPZONE",
              style = MaterialTheme.typography.displaySmall,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
              shape = MaterialTheme.shapes.extraSmall,
              color = MaterialTheme.colorScheme.surfaceContainer,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
              Text(
                text = "v1.0",
                style = MaterialTheme.typography.labelSmall,
                color = DropzoneLime,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
              )
            }
          }
          Text(
            text = stringResource(R.string.app_tagline),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(
          onClick = onNavigateSettings,
          modifier = Modifier.testTag("home_settings_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Settings,
            contentDescription = "Settings",
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(22.dp),
          )
        }
      }
    }

    item {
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
            Icon(
              imageVector = Icons.Filled.Devices,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
              Text(
                text = "LOCAL DEVICE",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                text = deviceName,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
          ConnectionStatusBadge(
            connectionState = connectionState,
            radioState = radioState,
          )
        }
      }
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Surface(
          onClick = onNavigateSend,
          modifier = Modifier.weight(1f).testTag("home_send_button"),
          shape = MaterialTheme.shapes.medium,
          color = DropzoneLime,
          contentColor = DropzoneOnLime,
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.CallMade,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
              )
              Text(
                text = "TX",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              )
            }
            Spacer(modifier = Modifier.height(20.dp))
            Text(
              text = stringResource(R.string.action_send),
              style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = "Pick files & discover",
              style = MaterialTheme.typography.bodySmall,
              color = DropzoneOnLime.copy(alpha = 0.8f),
            )
          }
        }

        Surface(
          onClick = onNavigateReceive,
          modifier = Modifier.weight(1f).testTag("home_receive_button"),
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.surfaceContainer,
          contentColor = MaterialTheme.colorScheme.onSurface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.CallReceived,
                contentDescription = null,
                tint = DropzoneLime,
                modifier = Modifier.size(24.dp),
              )
              Text(
                text = "RX",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Spacer(modifier = Modifier.height(20.dp))
            Text(
              text = stringResource(R.string.action_receive),
              style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = "Advertise & accept",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    if (!permissionStatus.allGranted || !radioEnvironment.playServicesAvailable) {
      item {
        PermissionAndRadioGuardCard(
          permissionStatus = permissionStatus,
          radioEnvironment = radioEnvironment,
          onRequestPermissions = onRequestPermissions,
          onOpenAppSettings = onOpenAppSettings,
        )
      }
    }

    if (activeTransferCount > 0) {
      item {
        Surface(
          onClick = onNavigateTransfers,
          modifier = Modifier.fillMaxWidth().testTag("home_active_transfers_banner"),
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.primaryContainer,
          border = BorderStroke(1.dp, DropzoneLime.copy(alpha = 0.7f)),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Filled.SwapVert,
                contentDescription = null,
                tint = DropzoneLime,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(10.dp))
              Text(
                text = "$activeTransferCount active transfer(s) in progress",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowForward,
              contentDescription = "View transfers",
              tint = DropzoneLime,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }
    }

    item {
      SectionHeader(
        title = stringResource(R.string.home_recent_transfers),
        trailing = {
          TextButton(
            onClick = onNavigateHistory,
            modifier = Modifier.testTag("home_view_all_history_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.History,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(stringResource(R.string.home_view_all_history))
          }
        },
      )
    }

    if (recentHistory.isEmpty()) {
      item {
        DropzonePanel {
          Text(
            text = stringResource(R.string.home_no_recent_transfers),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    } else {
      items(recentHistory, key = { it.id }) { item ->
        DropzonePanel(
          modifier =
            Modifier.clickable(enabled = !item.savedUriString.isNullOrBlank()) {
              onOpenHistoryFile(item)
            },
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                DirectionTag(direction = item.direction)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = item.fileName,
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text =
                  "${FileMetadataResolver.formatBytes(item.sizeBytes)} • ${item.peerName} • ${
                    FileMetadataResolver.formatTimestamp(item.timestampMillis)
                  }",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            TransferStatusBadge(status = item.status)
          }
        }
      }
    }

    item {
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text = "Direct P2P over Wi-Fi Direct & Bluetooth • Zero cloud uploads",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
