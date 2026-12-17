package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BroadcastOnPersonal
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.domain.IncomingBatchOffer
import com.example.domain.NearbyRadioState
import com.example.permissions.PermissionStatus
import com.example.permissions.RadioEnvironmentStatus
import com.example.ui.components.ConnectionStatusBadge
import com.example.ui.components.DropzonePanel
import com.example.ui.components.PermissionAndRadioGuardCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.DropzoneError
import com.example.ui.theme.DropzoneLime
import com.example.ui.theme.DropzoneOnLime
import com.example.ui.theme.DropzoneSuccess
import com.example.ui.theme.DropzoneWarning

@Composable
fun ReceiveScreen(
  deviceName: String,
  radioState: NearbyRadioState,
  connectionState: ConnectionUiState,
  incomingBatchOffer: IncomingBatchOffer?,
  permissionStatus: PermissionStatus,
  radioEnvironment: RadioEnvironmentStatus,
  onStartAdvertising: () -> Unit,
  onStopAdvertising: () -> Unit,
  onAcceptConnection: (String) -> Unit,
  onRejectConnection: (String) -> Unit,
  onAcceptBatch: () -> Unit,
  onRejectBatch: () -> Unit,
  onDisconnectEndpoint: (String) -> Unit,
  onClearConnectionError: () -> Unit,
  onRequestPermissions: () -> Unit,
  onOpenAppSettings: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isAdvertising =
    radioState == NearbyRadioState.Advertising ||
      radioState == NearbyRadioState.AdvertisingAndDiscovering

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
        Text(
          text = stringResource(R.string.receive_advertising_title),
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        ConnectionStatusBadge(
          connectionState = connectionState,
          radioState = radioState,
        )
      }
    }

    if (!permissionStatus.allGranted ||
      !radioEnvironment.playServicesAvailable ||
      !radioEnvironment.bluetoothEnabled ||
      !radioEnvironment.wifiEnabled
    ) {
      item {
        PermissionAndRadioGuardCard(
          permissionStatus = permissionStatus,
          radioEnvironment = radioEnvironment,
          onRequestPermissions = onRequestPermissions,
          onOpenAppSettings = onOpenAppSettings,
        )
      }
    }

    item {
      DropzonePanel(
        borderColor = if (isAdvertising) DropzoneLime.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant,
      ) {
        SectionHeader(title = "THIS DEVICE IDENTITY")
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = deviceName,
          style = MaterialTheme.typography.headlineSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text =
            if (isAdvertising) {
              stringResource(R.string.receive_waiting_for_sender)
            } else {
              "Advertising is paused. Start advertising so nearby DROPZONE senders can find this device."
            },
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(14.dp))
        if (isAdvertising) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = DropzoneLime,
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "BROADCASTING P2P_POINT_TO_POINT",
                style = MaterialTheme.typography.labelMedium,
                color = DropzoneLime,
              )
            }
            OutlinedButton(
              onClick = onStopAdvertising,
              modifier = Modifier.testTag("receive_toggle_advertising_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Stop,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text("Stop")
            }
          }
        } else {
          Button(
            onClick = onStartAdvertising,
            enabled = permissionStatus.allGranted && radioEnvironment.playServicesAvailable,
            modifier =
              Modifier.fillMaxWidth()
                .height(48.dp)
                .testTag("receive_toggle_advertising_button"),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = DropzoneLime,
                contentColor = DropzoneOnLime,
              ),
          ) {
            Icon(
              imageVector = Icons.Filled.BroadcastOnPersonal,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Start Advertising")
          }
        }
      }
    }

    if (connectionState is ConnectionUiState.PendingUserApproval && connectionState.isIncoming) {
      item {
        DropzonePanel(
          borderColor = DropzoneWarning,
          containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Filled.Lock,
              contentDescription = null,
              tint = DropzoneWarning,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "INCOMING CONNECTION REQUEST",
              style = MaterialTheme.typography.labelMedium,
              color = DropzoneWarning,
            )
          }
          Spacer(modifier = Modifier.height(10.dp))
          Text(
            text = connectionState.peerName,
            style = MaterialTheme.typography.headlineSmall,
          )
          Spacer(modifier = Modifier.height(6.dp))
          Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "AUTH CODE",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                text = connectionState.authDigits,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = DropzoneLime,
              )
            }
          }
          Spacer(modifier = Modifier.height(12.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
              onClick = { onRejectConnection(connectionState.endpointId) },
              modifier = Modifier.weight(1f).height(48.dp).testTag("receive_reject_connection_button"),
            ) {
              Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(stringResource(R.string.action_reject), color = DropzoneError)
            }
            Button(
              onClick = { onAcceptConnection(connectionState.endpointId) },
              modifier = Modifier.weight(1f).height(48.dp).testTag("receive_accept_connection_button"),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = DropzoneLime,
                  contentColor = DropzoneOnLime,
                ),
            ) {
              Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(stringResource(R.string.action_accept))
            }
          }
        }
      }
    }

    if (connectionState is ConnectionUiState.Connected) {
      item {
        DropzonePanel(borderColor = DropzoneSuccess.copy(alpha = 0.7f)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "CONNECTED TO SENDER",
                style = MaterialTheme.typography.labelSmall,
                color = DropzoneSuccess,
              )
              Text(
                text = connectionState.peerName,
                style = MaterialTheme.typography.titleMedium,
              )
            }
            OutlinedButton(
              onClick = { onDisconnectEndpoint(connectionState.endpointId) },
              modifier = Modifier.testTag("receive_disconnect_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.LinkOff,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(stringResource(R.string.action_disconnect))
            }
          }
        }
      }
    }

    if (incomingBatchOffer != null) {
      item {
        DropzonePanel(
          borderColor = DropzoneLime,
          containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
          Text(
            text = "INCOMING FILE TRANSFER OFFER",
            style = MaterialTheme.typography.labelMedium,
            color = DropzoneLime,
          )
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = "${incomingBatchOffer.senderName} wants to send ${incomingBatchOffer.files.size} file(s)",
            style = MaterialTheme.typography.titleMedium,
          )
          Text(
            text = "Total size: ${FileMetadataResolver.formatBytes(incomingBatchOffer.totalBytes)}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.height(10.dp))
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          Spacer(modifier = Modifier.height(8.dp))
          incomingBatchOffer.files.forEach { file ->
            Row(
              modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = file.fileName,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
              )
              Text(
                text = FileMetadataResolver.formatBytes(file.sizeBytes),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          Spacer(modifier = Modifier.height(12.dp))
          if (!incomingBatchOffer.hasSufficientStorage) {
            Text(
              text =
                "Insufficient storage: ${
                  FileMetadataResolver.formatBytes(incomingBatchOffer.availableStorageBytes)
                } available.",
              style = MaterialTheme.typography.bodySmall,
              color = DropzoneError,
            )
            Spacer(modifier = Modifier.height(8.dp))
          }
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
              onClick = onRejectBatch,
              modifier = Modifier.weight(1f).height(48.dp).testTag("receive_reject_batch_button"),
            ) {
              Text(stringResource(R.string.action_reject), color = DropzoneError)
            }
            Button(
              onClick = onAcceptBatch,
              enabled = incomingBatchOffer.hasSufficientStorage,
              modifier = Modifier.weight(1f).height(48.dp).testTag("receive_accept_batch_button"),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = DropzoneLime,
                  contentColor = DropzoneOnLime,
                ),
            ) {
              Text("Accept Files")
            }
          }
        }
      }
    }

    if (connectionState is ConnectionUiState.Error) {
      item {
        DropzonePanel(borderColor = DropzoneError.copy(alpha = 0.7f)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = connectionState.message,
              style = MaterialTheme.typography.bodyMedium,
              color = DropzoneError,
              modifier = Modifier.weight(1f).padding(end = 8.dp),
            )
            TextButton(onClick = onClearConnectionError) { Text("Dismiss") }
          }
        }
      }
    }
  }
}
