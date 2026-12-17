package com.example.settings

import android.content.Context
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "dropzone_prefs")

data class UserSettings(
  val deviceName: String,
  val requireTransferApproval: Boolean = true,
  val keepScreenAwakeDuringTransfer: Boolean = true,
  val autoVerifyFileSize: Boolean = true,
)

class SettingsRepository(private val context: Context) {
  private object Keys {
    val DEVICE_NAME = stringPreferencesKey("device_name")
    val REQUIRE_TRANSFER_APPROVAL = booleanPreferencesKey("require_transfer_approval")
    val KEEP_SCREEN_AWAKE = booleanPreferencesKey("keep_screen_awake")
    val AUTO_VERIFY_FILE_SIZE = booleanPreferencesKey("auto_verify_file_size")
  }

  val defaultDeviceName: String = buildDefaultDeviceName()

  val settings: Flow<UserSettings> =
    context.dataStore.data.map { prefs ->
      val rawName = prefs[Keys.DEVICE_NAME]?.trim().orEmpty()
      UserSettings(
        deviceName = if (rawName.isNotEmpty()) rawName else defaultDeviceName,
        requireTransferApproval = prefs[Keys.REQUIRE_TRANSFER_APPROVAL] ?: true,
        keepScreenAwakeDuringTransfer = prefs[Keys.KEEP_SCREEN_AWAKE] ?: true,
        autoVerifyFileSize = prefs[Keys.AUTO_VERIFY_FILE_SIZE] ?: true,
      )
    }

  suspend fun updateDeviceName(name: String) {
    val sanitized = name.trim().take(32)
    context.dataStore.edit { prefs ->
      if (sanitized.isEmpty()) {
        prefs.remove(Keys.DEVICE_NAME)
      } else {
        prefs[Keys.DEVICE_NAME] = sanitized
      }
    }
  }

  suspend fun setRequireTransferApproval(enabled: Boolean) {
    context.dataStore.edit { it[Keys.REQUIRE_TRANSFER_APPROVAL] = enabled }
  }

  suspend fun setKeepScreenAwake(enabled: Boolean) {
    context.dataStore.edit { it[Keys.KEEP_SCREEN_AWAKE] = enabled }
  }

  suspend fun setAutoVerifyFileSize(enabled: Boolean) {
    context.dataStore.edit { it[Keys.AUTO_VERIFY_FILE_SIZE] = enabled }
  }

  private fun buildDefaultDeviceName(): String {
    val manufacturer = Build.MANUFACTURER?.trim().orEmpty()
    val model = Build.MODEL?.trim().orEmpty()
    val combined =
      when {
        model.startsWith(manufacturer, ignoreCase = true) -> model
        manufacturer.isNotEmpty() && model.isNotEmpty() -> "$manufacturer $model"
        model.isNotEmpty() -> model
        else -> "Android Device"
      }
    return combined.take(32)
  }
}
