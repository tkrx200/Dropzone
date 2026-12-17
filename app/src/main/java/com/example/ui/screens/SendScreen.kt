package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import com.example.domain.DiscoveredPeer
import com.example.domain.NearbyRadioState
import com.example.domain.SelectedFile
import com.example.permissions.PermissionStatus
import com.example.permissions.RadioEnvironmentStatus
import com.example.ui.components.ConnectionStatusBadge
import com.example.ui.components.DropzonePanel
import com.example.ui.components.PermissionAndRadioGuardCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.categoryIcon
import com.example.ui.theme.DropzoneError
import com.example.ui.theme.DropzoneLime
import com.example.ui.theme.DropzoneOnLime
import com.example.ui.theme.DropzoneSuccess

@Composable
fun SendScreen(
  selectedFiles: List<SelectedFile>,
  isResolvingFiles: Boolean,
  discoveredPeers: List<DiscoveredPeer>,
  radioState: NearbyRadioState,
  connectionState: ConnectionUiState,
  permissionStatus: PermissionStatus,
  radioEnvironment: RadioEnvironmentStatus,
  onFilesPicked: (List<Uri>) -> Unit,
  onRemoveFile: (String) -> Unit,
  onClearFiles: () -> Unit,
  onStartDiscovery: () -> Unit,
  onStopDiscovery: () -> Unit,
  onConnectPeer: (DiscoveredPeer) -> Unit,
  onDisconnectEndpoint: (String) -> Unit,
  onSendToConnectedPeer: () -> Unit,
  onClearConnectionError: () -> Unit,
  onRequestPermissions: () -> Unit,
  onOpenAppSettings: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val filePickerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
      if (uris.isNotEmpty()) {
        onFilesPicked(uris)
      }
    }

  val isDiscovering =
    radioState == NearbyRadioState.Discovering ||
      radioState == NearbyRadioState.AdvertisingAndDiscovering

  DisposableEffect(Unit) {
    onDispose {
      onStopDiscovery()
    }
  }

  val totalSelectedBytes = selectedFiles.sumOf { it.sizeBytes }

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
          text = "SEND FILES",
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
      SectionHeader(
        title = stringResource(R.string.send_selected_files),
        trailing = {
          if (selectedFiles.isNotEmpty()) {
            TextButton(
              onClick = onClearFiles,
              modifier = Modifier.testTag("send_clear_files_button"),
            ) {
              Text("Clear (${selectedFiles.size})", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
        },
      )
      Spacer(modifier = Modifier.height(6.dp))
      Button(
        onClick = { filePickerLauncher.launch(arrayOf("*/*")) },
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("send_pick_files_button"),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = DropzoneLime,
          ),
        border = BorderStroke(1.dp, DropzoneLime.copy(alpha = 0.6f)),
      ) {
        Icon(
          imageVector = Icons.Filled.Add,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(stringResource(R.string.action_browse_files))
      }
    }

    if (isResolvingFiles) {
      item {
        DropzonePanel {
          Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(
              modifier = Modifier.size(18.dp),
              strokeWidth = 2.dp,
              color = DropzoneLime,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
              text = "Reading file metadata…",
              style = MaterialTheme.typography.bodyMedium,
            )
          }
        }
      }
    }

    if (selectedFiles.isEmpty() && !isResolvingFiles) {
      item {
        DropzonePanel {
          Text(
            text = stringResource(R.string.send_no_files_selected),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    } else if (selectedFiles.isNotEmpty()) {
      items(selectedFiles, key = { it.uriString }) { file ->
        DropzonePanel {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Surface(
              shape = MaterialTheme.shapes.small,
              color = MaterialTheme.colorScheme.surfaceContainer,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
              Icon(
                imageVector = categoryIcon(file.category),
                contentDescription = file.category.label,
                tint = DropzoneLime,
                modifier = Modifier.padding(10.dp).size(20.dp),
              )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = file.fileName,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Spacer(modifier = Modifier.height(2.dp))
              Text(
                text =
                  "${file.category.label} • ${FileMetadataResolver.formatBytes(file.sizeBytes)} • ${file.mimeType}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            IconButton(
              onClick = { onRemoveFile(file.uriString) },
              modifier = Modifier.testTag("remove_selected_file_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "Remove ${file.fileName}",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = "TOTAL QUEUED",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = "${selectedFiles.size} file(s) • ${FileMetadataResolver.formatBytes(totalSelectedBytes)}",
            style = MaterialTheme.typography.labelMedium,
            color = DropzoneLime,
          )
        }
      }
    }

    item {
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
      Spacer(modifier = Modifier.height(10.dp))
      SectionHeader(
        title = stringResource(R.string.send_nearby_devices),
        trailing = {
          OutlinedButton(
            onClick = { if (isDiscovering) onStopDiscovery() else onStartDiscovery() },
            enabled = permissionStatus.allGranted && radioEnvironment.playServicesAvailable,
            modifier = Modifier.testTag("send_toggle_discovery_button"),
          ) {
            Icon(
              imageVector = if (isDiscovering) Icons.Filled.Stop else Icons.Filled.Radar,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(if (isDiscovering) "Stop Scan" else "Scan Nearby")
          }
        },
      )
    }

    if (connectionState is ConnectionUiState.Connected) {
      item {
        DropzonePanel(
          borderColor = DropzoneSuccess.copy(alpha = 0.7f),
          containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "CONNECTED RECEIVER",
                style = MaterialTheme.typography.labelSmall,
                color = DropzoneSuccess,
              )
              Text(
                text = connectionState.peerName,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
            OutlinedButton(
              onClick = { onDisconnectEndpoint(connectionState.endpointId) },
              modifier = Modifier.testTag("disconnect_peer_button"),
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
          Spacer(modifier = Modifier.height(12.dp))
          Button(
            onClick = onSendToConnectedPeer,
            enabled = selectedFiles.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("send_dispatch_button"),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = DropzoneLime,
                contentColor = DropzoneOnLime,
              ),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.Send,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text =
                if (selectedFiles.isEmpty()) {
                  "SELECT FILES ABOVE TO SEND"
                } else {
                  "SEND ${selectedFiles.size} FILE(S) (${FileMetadataResolver.formatBytes(totalSelectedBytes)})"
                },
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            )
          }
        }
      }
    } else if (connectionState is ConnectionUiState.RequestingConnection ||
      connectionState is ConnectionUiState.PendingUserApproval
    ) {
      val peerName =
        when (connectionState) {
          is ConnectionUiState.RequestingConnection -> connectionState.peerName
          is ConnectionUiState.PendingUserApproval -> connectionState.peerName
          else -> ""
        }
      val authCode = (connectionState as? ConnectionUiState.PendingUserApproval)?.authDigits
      item {
        DropzonePanel(borderColor = DropzoneLime.copy(alpha = 0.7f)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(
              modifier = Modifier.size(18.dp),
              strokeWidth = 2.dp,
              color = DropzoneLime,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
              Text(
                text = "Awaiting approval from $peerName…",
                style = MaterialTheme.typography.titleMedium,
              )
              if (!authCode.isNullOrBlank()) {
                Text(
                  text = "Verification code: $authCode",
                  style = MaterialTheme.typography.labelMedium,
                  color = DropzoneLime,
                )
              }
            }
          }
        }
      }
    } else if (connectionState is ConnectionUiState.Error) {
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
            TextButton(onClick = onClearConnectionError) {
              Text("Dismiss")
            }
          }
        }
      }
    }

    if (isDiscovering) {
      item {
        Row(verticalAlignment = Alignment.CenterVertically) {
          CircularProgressIndicator(
            modifier = Modifier.size(14.dp),
            strokeWidth = 2.dp,
            color = DropzoneLime,
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = stringResource(R.string.send_scanning),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    if (discoveredPeers.isEmpty()) {
      item {
        DropzonePanel {
          Text(
            text =
              if (isDiscovering) {
                "No nearby DROPZONE devices found yet. Ensure the receiving phone has opened RECEIVE mode."
              } else {
                "Tap \"Scan Nearby\" to discover DROPZONE devices in range."
              },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    } else {
      items(discoveredPeers, key = { it.endpointId }) { peer ->
        val isThisConnected =
          connectionState is ConnectionUiState.Connected &&
            connectionState.endpointId == peer.endpointId
        DropzonePanel(
          borderColor =
            if (isThisConnected) DropzoneSuccess.copy(alpha = 0.7f)
            else MaterialTheme.colorScheme.outlineVariant,
        ) {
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
                imageVector = Icons.Filled.PhoneAndroid,
                contentDescription = null,
                tint = if (isThisConnected) DropzoneSuccess else DropzoneLime,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(10.dp))
              Column {
                Text(
                  text = peer.deviceName,
                  style = MaterialTheme.typography.titleMedium,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = "ID: ${peer.endpointId}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            if (isThisConnected) {
              Text(
                text = "LINKED",
                style = MaterialTheme.typography.labelMedium,
                color = DropzoneSuccess,
              )
            } else {
              Button(
                onClick = { onConnectPeer(peer) },
                enabled = connectionState !is ConnectionUiState.RequestingConnection,
                modifier = Modifier.testTag("connect_peer_button"),
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = DropzoneLime,
                    contentColor = DropzoneOnLime,
                  ),
              ) {
                Text("Connect")
              }
            }
          }
        }
      }
    }
  }
}
