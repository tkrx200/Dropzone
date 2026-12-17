package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FileMetadataResolver
import com.example.domain.ConnectionUiState
import com.example.domain.FileCategory
import com.example.domain.IncomingBatchOffer
import com.example.domain.NearbyRadioState
import com.example.domain.TransferDirection
import com.example.domain.TransferStatus
import com.example.permissions.PermissionStatus
import com.example.permissions.RadioEnvironmentStatus
import com.example.ui.theme.DropzoneError
import com.example.ui.theme.DropzoneLime
import com.example.ui.theme.DropzoneOnLime
import com.example.ui.theme.DropzoneSuccess
import com.example.ui.theme.DropzoneTextMuted
import com.example.ui.theme.DropzoneTextSecondary
import com.example.ui.theme.DropzoneWarning

@Composable
fun DropzonePanel(
  modifier: Modifier = Modifier,
  borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
  containerColor: Color = MaterialTheme.colorScheme.surface,
  content: @Composable ColumnScope.() -> Unit,
) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.medium,
    color = containerColor,
    border = BorderStroke(1.dp, borderColor),
  ) {
    Column(modifier = Modifier.padding(16.dp), content = content)
  }
}

@Composable
fun SectionHeader(
  title: String,
  modifier: Modifier = Modifier,
  trailing: (@Composable () -> Unit)? = null,
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (trailing != null) {
      trailing()
    }
  }
}

@Composable
fun ConnectionStatusBadge(
  connectionState: ConnectionUiState,
  radioState: NearbyRadioState,
  modifier: Modifier = Modifier,
) {
  val (dotColor, label) =
    when (connectionState) {
      is ConnectionUiState.Connected ->
        DropzoneSuccess to "CONNECTED // ${connectionState.peerName.uppercase()}"
      is ConnectionUiState.PendingUserApproval ->
        DropzoneWarning to "APPROVAL REQUIRED // ${connectionState.peerName.uppercase()}"
      is ConnectionUiState.RequestingConnection ->
        DropzoneWarning to "HANDSHAKE // ${connectionState.peerName.uppercase()}"
      is ConnectionUiState.Error -> DropzoneError to "ERROR"
      ConnectionUiState.Disconnected ->
        when (radioState) {
          NearbyRadioState.Advertising -> DropzoneLime to "ADVERTISING"
          NearbyRadioState.Discovering -> DropzoneLime to "SCANNING"
          NearbyRadioState.AdvertisingAndDiscovering -> DropzoneLime to "RADIO ACTIVE"
          NearbyRadioState.Idle -> DropzoneTextMuted to "STANDBY"
        }
    }

  Surface(
    modifier = modifier,
    shape = MaterialTheme.shapes.small,
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier.size(8.dp).clip(CircleShape).background(dotColor),
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
fun TransferStatusBadge(status: TransferStatus, modifier: Modifier = Modifier) {
  val (color, label) =
    when (status) {
      TransferStatus.PENDING -> DropzoneTextSecondary to "QUEUED"
      TransferStatus.AWAITING_APPROVAL -> DropzoneWarning to "AWAITING"
      TransferStatus.TRANSFERRING -> DropzoneLime to "ACTIVE"
      TransferStatus.COMPLETED -> DropzoneSuccess to "VERIFIED"
      TransferStatus.FAILED -> DropzoneError to "FAILED"
      TransferStatus.CANCELLED -> DropzoneTextMuted to "CANCELLED"
    }

  Box(
    modifier =
      modifier
        .border(1.dp, color.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
        .padding(horizontal = 7.dp, vertical = 3.dp),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = color,
    )
  }
}

@Composable
fun DirectionTag(direction: TransferDirection, modifier: Modifier = Modifier) {
  val isSend = direction == TransferDirection.SEND
  val icon =
    if (isSend) Icons.AutoMirrored.Filled.CallMade else Icons.AutoMirrored.Filled.CallReceived
  val tint = if (isSend) DropzoneLime else MaterialTheme.colorScheme.onSurface
  Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
    Icon(
      imageVector = icon,
      contentDescription = if (isSend) "Sent" else "Received",
      tint = tint,
      modifier = Modifier.size(14.dp),
    )
    Spacer(modifier = Modifier.width(4.dp))
    Text(
      text = if (isSend) "OUT" else "IN",
      style = MaterialTheme.typography.labelSmall,
      color = tint,
    )
  }
}

fun categoryIcon(category: FileCategory): ImageVector =
  when (category) {
    FileCategory.IMAGE -> Icons.Filled.Image
    FileCategory.VIDEO -> Icons.Filled.Movie
    FileCategory.AUDIO -> Icons.Filled.AudioFile
    FileCategory.DOCUMENT -> Icons.Filled.Description
    FileCategory.APK -> Icons.Filled.InstallMobile
    FileCategory.ARCHIVE -> Icons.Filled.FolderZip
    FileCategory.OTHER -> Icons.AutoMirrored.Filled.InsertDriveFile
  }

@Composable
fun PermissionAndRadioGuardCard(
  permissionStatus: PermissionStatus,
  radioEnvironment: RadioEnvironmentStatus,
  onRequestPermissions: () -> Unit,
  onOpenAppSettings: () -> Unit,
  modifier: Modifier = Modifier,
) {
  if (!permissionStatus.allGranted) {
    DropzonePanel(
      modifier = modifier,
      borderColor = DropzoneWarning.copy(alpha = 0.7f),
      containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Filled.Security,
          contentDescription = null,
          tint = DropzoneWarning,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = stringResource(R.string.permission_rationale_title),
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = stringResource(R.string.permission_rationale_body),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = "Missing: ${permissionStatus.missingPermissions.joinToString(", ") { it.substringAfterLast('.') }}",
        style = MaterialTheme.typography.labelSmall,
        color = DropzoneWarning,
      )
      Spacer(modifier = Modifier.height(10.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
          onClick = onRequestPermissions,
          modifier = Modifier.weight(1f).testTag("grant_permissions_button"),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = DropzoneLime,
              contentColor = DropzoneOnLime,
            ),
        ) {
          Text(stringResource(R.string.action_grant_permissions))
        }
        OutlinedButton(
          onClick = onOpenAppSettings,
          modifier = Modifier.testTag("open_app_settings_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Settings,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(stringResource(R.string.action_open_settings))
        }
      }
    }
    Spacer(modifier = Modifier.height(8.dp))
  }

  val warnings = buildList {
    if (!radioEnvironment.playServicesAvailable) {
      add(radioEnvironment.playServicesMessage ?: "Google Play Services is required.")
    }
    if (!radioEnvironment.bluetoothEnabled) {
      add("Bluetooth is off.")
    }
    if (!radioEnvironment.wifiEnabled) {
      add("Wi-Fi is off.")
    }
    if (!radioEnvironment.locationEnabledOrNotRequired) {
      add("Location toggle is off (required on Android 8–12).")
    }
  }

  if (warnings.isNotEmpty()) {
    DropzonePanel(
      modifier = modifier,
      borderColor = DropzoneError.copy(alpha = 0.7f),
      containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Filled.Warning,
          contentDescription = null,
          tint = DropzoneError,
          modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = warnings.joinToString(" "),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
    }
    Spacer(modifier = Modifier.height(8.dp))
  }
}

@Composable
fun IncomingConnectionDialog(
  pending: ConnectionUiState.PendingUserApproval,
  onAccept: () -> Unit,
  onReject: () -> Unit,
) {
  if (!pending.isIncoming) return
  AlertDialog(
    onDismissRequest = onReject,
    containerColor = MaterialTheme.colorScheme.surfaceContainer,
    title = {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Filled.Lock,
          contentDescription = null,
          tint = DropzoneLime,
          modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = "Incoming Connection",
          style = MaterialTheme.typography.headlineSmall,
        )
      }
    },
    text = {
      Column {
        Text(
          text = "${pending.peerName} wants to connect via Nearby Connections.",
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(12.dp))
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
              text = "VERIFICATION CODE",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = pending.authDigits,
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = DropzoneLime,
            )
          }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text = "Confirm this 4-digit code matches the sender device before accepting.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    },
    confirmButton = {
      Button(
        onClick = onAccept,
        modifier = Modifier.testTag("accept_connection_button"),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = DropzoneLime,
            contentColor = DropzoneOnLime,
          ),
      ) {
        Text(stringResource(R.string.action_accept))
      }
    },
    dismissButton = {
      TextButton(
        onClick = onReject,
        modifier = Modifier.testTag("reject_connection_button"),
      ) {
        Text(stringResource(R.string.action_reject), color = DropzoneError)
      }
    },
  )
}

@Composable
fun IncomingBatchOfferDialog(
  offer: IncomingBatchOffer,
  onAccept: () -> Unit,
  onReject: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onReject,
    containerColor = MaterialTheme.colorScheme.surfaceContainer,
    title = {
      Text(
        text = "Incoming Files (${offer.files.size})",
        style = MaterialTheme.typography.headlineSmall,
      )
    },
    text = {
      Column {
        Text(
          text = "From ${offer.senderName} • Total ${FileMetadataResolver.formatBytes(offer.totalBytes)}",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(8.dp))
        offer.files.take(6).forEach { file ->
          Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = file.fileName,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurface,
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
        if (offer.files.size > 6) {
          Text(
            text = "+ ${offer.files.size - 6} more file(s)",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Spacer(modifier = Modifier.height(10.dp))
        if (!offer.hasSufficientStorage) {
          Text(
            text =
              "Insufficient storage: ${FileMetadataResolver.formatBytes(offer.availableStorageBytes)} free.",
            style = MaterialTheme.typography.bodySmall,
            color = DropzoneError,
          )
        } else {
          Text(
            text =
              "Available storage: ${FileMetadataResolver.formatBytes(offer.availableStorageBytes)}",
            style = MaterialTheme.typography.labelMedium,
            color = DropzoneSuccess,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onAccept,
        enabled = offer.hasSufficientStorage,
        modifier = Modifier.testTag("accept_batch_button"),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = DropzoneLime,
            contentColor = DropzoneOnLime,
          ),
      ) {
        Text("Accept Files")
      }
    },
    dismissButton = {
      TextButton(
        onClick = onReject,
        modifier = Modifier.testTag("reject_batch_button"),
      ) {
        Text(stringResource(R.string.action_reject), color = DropzoneError)
      }
    },
  )
}
