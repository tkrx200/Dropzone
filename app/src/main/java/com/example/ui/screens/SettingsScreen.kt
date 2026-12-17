package com.example.ui.screens

import android.os.Build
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DeviceStorageInfo
import com.example.data.FileMetadataResolver
import com.example.permissions.RadioEnvironmentStatus
import com.example.settings.UserSettings
import com.example.ui.components.DropzonePanel
import com.example.ui.components.SectionHeader
import com.example.ui.theme.DropzoneLime
import com.example.ui.theme.DropzoneOnLime

@Composable
fun SettingsScreen(
  settings: UserSettings,
  storageInfo: DeviceStorageInfo,
  radioEnvironment: RadioEnvironmentStatus,
  onSaveDeviceName: (String) -> Unit,
  onToggleRequireApproval: (Boolean) -> Unit,
  onToggleKeepScreenAwake: (Boolean) -> Unit,
  onToggleAutoVerifySize: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  var nameDraft by remember(settings.deviceName) { mutableStateOf(settings.deviceName) }

  LaunchedEffect(settings.deviceName) {
    nameDraft = settings.deviceName
  }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Text(
        text = stringResource(R.string.settings_title),
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
      )
    }

    item {
      DropzonePanel {
        SectionHeader(title = "DEVICE IDENTITY")
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
          value = nameDraft,
          onValueChange = { if (it.length <= 32) nameDraft = it },
          label = { Text("Device Name (Visible Nearby)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("settings_device_name_input"),
        )
        Spacer(modifier = Modifier.height(10.dp))
        Button(
          onClick = { onSaveDeviceName(nameDraft) },
          enabled = nameDraft.isNotBlank() && nameDraft.trim() != settings.deviceName,
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_save_name_button"),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = DropzoneLime,
              contentColor = DropzoneOnLime,
            ),
        ) {
          Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Save Device Name")
        }
      }
    }

    item {
      DropzonePanel {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Filled.Storage,
            contentDescription = null,
            tint = DropzoneLime,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          SectionHeader(title = "STORAGE")
        }
        Spacer(modifier = Modifier.height(10.dp))
        LinearProgressIndicator(
          progress = { storageInfo.usedFraction },
          modifier = Modifier.fillMaxWidth().height(6.dp),
          color = DropzoneLime,
          trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = "${FileMetadataResolver.formatBytes(storageInfo.availableBytes)} free",
            style = MaterialTheme.typography.labelMedium,
            color = DropzoneLime,
          )
          Text(
            text = "${FileMetadataResolver.formatBytes(storageInfo.totalBytes)} total",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
              "Received files save to: Downloads/DROPZONE/"
            } else {
              "Received files save to: App Downloads/DROPZONE/ (accessible via History > Open)"
            },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    item {
      DropzonePanel {
        SectionHeader(title = "TRANSFER PREFERENCES")
        Spacer(modifier = Modifier.height(8.dp))
        PreferenceSwitchRow(
          title = "Require transfer approval",
          subtitle = "Prompt to accept or reject incoming file batches before download starts.",
          checked = settings.requireTransferApproval,
          onCheckedChange = onToggleRequireApproval,
          testTag = "settings_switch_require_approval",
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        PreferenceSwitchRow(
          title = "Verify received byte size",
          subtitle = "Ensure saved files exist and match expected byte count before marking complete.",
          checked = settings.autoVerifyFileSize,
          onCheckedChange = onToggleAutoVerifySize,
          testTag = "settings_switch_verify_size",
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        PreferenceSwitchRow(
          title = "Keep screen awake during transfer",
          subtitle = "Prevent device sleep while files are actively sending or receiving.",
          checked = settings.keepScreenAwakeDuringTransfer,
          onCheckedChange = onToggleKeepScreenAwake,
          testTag = "settings_switch_keep_awake",
        )
      }
    }

    item {
      DropzonePanel {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Filled.Lock,
            contentDescription = null,
            tint = DropzoneLime,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          SectionHeader(title = "PRIVACY")
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text =
            "DROPZONE transfers files strictly device-to-device using Google Nearby Connections (Bluetooth & Wi-Fi Direct). " +
              "No files, filenames, contacts, or telemetry leave your local radio link. " +
              "No user accounts or cloud servers are used. Bluetooth & Wi-Fi permissions are declared with neverForLocation.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    item {
      DropzonePanel {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Filled.Info,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          SectionHeader(title = "APPLICATION")
        }
        Spacer(modifier = Modifier.height(8.dp))
        InfoRow("Version", "1.0.0")
        InfoRow("Transport Strategy", "P2P_POINT_TO_POINT")
        InfoRow(
          "Google Play Services",
          if (radioEnvironment.playServicesAvailable) "Available" else "Unavailable",
        )
        InfoRow("Android API Level", "${Build.VERSION.SDK_INT}")
      }
    }
  }
}

@Composable
private fun PreferenceSwitchRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth().height(72.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
      Text(text = title, style = MaterialTheme.typography.titleMedium)
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(testTag),
      colors =
        SwitchDefaults.colors(
          checkedThumbColor = DropzoneOnLime,
          checkedTrackColor = DropzoneLime,
        ),
    )
  }
}

@Composable
private fun InfoRow(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth().height(28.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}
