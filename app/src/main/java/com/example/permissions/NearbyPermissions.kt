package com.example.permissions

import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability

data class PermissionStatus(
  val allGranted: Boolean,
  val missingPermissions: List<String>,
  val missingDescriptions: List<String>,
)

data class RadioEnvironmentStatus(
  val playServicesAvailable: Boolean,
  val playServicesMessage: String?,
  val bluetoothEnabled: Boolean,
  val wifiEnabled: Boolean,
  val locationEnabledOrNotRequired: Boolean,
)

object NearbyPermissions {
  fun requiredPermissions(): Array<String> =
    when {
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
        arrayOf(
          Manifest.permission.NEARBY_WIFI_DEVICES,
          Manifest.permission.BLUETOOTH_SCAN,
          Manifest.permission.BLUETOOTH_ADVERTISE,
          Manifest.permission.BLUETOOTH_CONNECT,
        )
      }
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
        arrayOf(
          Manifest.permission.BLUETOOTH_SCAN,
          Manifest.permission.BLUETOOTH_ADVERTISE,
          Manifest.permission.BLUETOOTH_CONNECT,
          Manifest.permission.ACCESS_FINE_LOCATION,
        )
      }
      else -> {
        arrayOf(
          Manifest.permission.ACCESS_FINE_LOCATION,
        )
      }
    }

  fun checkStatus(context: Context): PermissionStatus {
    val missing =
      requiredPermissions().filter { permission ->
        ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED
      }
    return PermissionStatus(
      allGranted = missing.isEmpty(),
      missingPermissions = missing,
      missingDescriptions = missing.map { describePermission(it) },
    )
  }

  fun describePermission(permission: String): String =
    when (permission) {
      Manifest.permission.NEARBY_WIFI_DEVICES ->
        "Nearby Wi-Fi Devices: required on Android 13+ for Wi-Fi Direct peer discovery and high-speed file payloads."
      Manifest.permission.BLUETOOTH_SCAN ->
        "Bluetooth Scan: required to discover nearby phones running DROPZONE."
      Manifest.permission.BLUETOOTH_ADVERTISE ->
        "Bluetooth Advertise: required so senders can discover this device in Receive mode."
      Manifest.permission.BLUETOOTH_CONNECT ->
        "Bluetooth Connect: required to negotiate peer-to-peer connection handshakes."
      Manifest.permission.ACCESS_FINE_LOCATION ->
        "Location Access (Android 8–12): required by Android OS for Bluetooth and Wi-Fi Direct peer scanning. DROPZONE never collects or stores GPS coordinates."
      else -> permission.substringAfterLast('.')
    }

  fun checkRadioEnvironment(context: Context): RadioEnvironmentStatus {
    val availability = GoogleApiAvailability.getInstance()
    val gmsResult = availability.isGooglePlayServicesAvailable(context)
    val playServicesOk = gmsResult == ConnectionResult.SUCCESS
    val gmsMessage =
      if (playServicesOk) {
        null
      } else {
        "Google Play Services is unavailable (${availability.getErrorString(gmsResult)}). Nearby Connections requires Google Play Services."
      }

    val btEnabled =
      runCatching {
          val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
          btManager?.adapter?.isEnabled == true
        }
        .getOrDefault(false)

    val wifiEnabled =
      runCatching {
          val wifiManager =
            context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
          wifiManager?.isWifiEnabled == true
        }
        .getOrDefault(false)

    val locationOk =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        true
      } else {
        runCatching {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            lm?.isLocationEnabled == true
          }
          .getOrDefault(true)
      }

    return RadioEnvironmentStatus(
      playServicesAvailable = playServicesOk,
      playServicesMessage = gmsMessage,
      bluetoothEnabled = btEnabled,
      wifiEnabled = wifiEnabled,
      locationEnabledOrNotRequired = locationOk,
    )
  }
}
