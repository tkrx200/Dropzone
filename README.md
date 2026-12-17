# DROPZONE

**Move files directly between nearby Android phones.**

DROPZONE is a native Android peer-to-peer file-sharing app. It uses Google Play services' Nearby Connections API to discover nearby DROPZONE devices and transfer files directly between them.

No DROPZONE account or cloud upload is required. Both devices need DROPZONE installed and compatible Google Play services.

> **Project status:** Working v1.0 APK has been installed and tested by the maintainer on two Android phones. This is an early release; device compatibility and large-file reliability still need broader testing.

## What it does

- Discovers nearby DROPZONE devices.
- Lets the receiver approve or reject a connection.
- Sends files directly between Android devices.
- Supports selecting files through Android's system file picker.
- Shows transfer progress and keeps local transfer history.
- Does not require a DROPZONE account or cloud file hosting.

## Requirements

- Android 8.0 (API 26) or later.
- Google Play services on both devices.
- Nearby radio permissions granted when requested.
- Both devices must have DROPZONE installed.

Nearby Connections chooses suitable local transports. Depending on the devices and conditions, Android may use Bluetooth, BLE, Wi-Fi, or Wi-Fi Direct. Users do not need to manually select a transport in DROPZONE.

## Install

### Install a ready-made APK

1. Open the repository's **Actions** tab.
2. Select a successful **Build DROPZONE APK** run.
3. Find the **Artifacts** section and download `DROPZONE-debug-apk`.
4. Extract the downloaded ZIP and install `app-debug.apk` on both Android devices.
5. Android may ask you to allow installation from the app you used to open the APK. Only install APKs from a source you trust.

The Actions artifact is a debug build intended for testing. It is not a signed Google Play release.

### Build it yourself

1. Clone or download this repository.
2. Open the project root in Android Studio.
3. Allow Gradle to sync.
4. Build the debug APK:

   ```bash
   ./gradlew :app:assembleDebug
   ```

5. Find the APK at `app/build/outputs/apk/debug/app-debug.apk`.

To install on a connected device:

```bash
./gradlew :app:installDebug
```

## First transfer

1. Install DROPZONE on both phones.
2. Open **Receive** on the receiving phone and start receiving.
3. Open **Send** on the sending phone and scan for nearby devices.
4. Select the receiving phone and follow the connection verification prompts on both devices.
5. Choose files, send them, and approve the incoming transfer on the receiving phone.

Keep both devices nearby and DROPZONE open while testing.

## Privacy and permissions

DROPZONE uses Android's file picker so the user chooses which files the app can access. Nearby permissions are used for device discovery and local peer-to-peer communication. The app does not need a DROPZONE account or a DROPZONE-operated cloud upload service.

The app relies on Google Play services for Nearby Connections. Review the Android permission prompts before granting access. Do not send files to devices you do not recognise.

## Development

- **Language:** Kotlin
- **UI:** Jetpack Compose / Material 3
- **Nearby transport:** Google Play services Nearby Connections
- **Connection strategy:** `P2P_POINT_TO_POINT`
- **Persistence:** Room and DataStore
- **File selection:** Android Storage Access Framework

Main source packages are under `app/src/main/java/com/example/`.

## Testing

The maintainer has confirmed that the APK installs and that a transfer works between two Android phones. Broader testing is still needed for:

- Different Android versions and device manufacturers.
- Large video and multi-file transfers.
- Interrupted transfers and recovery.
- Low-storage conditions.
- Backgrounding the app during a transfer.

Please include device model, Android version, steps to reproduce, and relevant logs when reporting a bug. Do not attach private files or personal data.

## Screenshots

These screenshots show DROPZONE v1.0 running on an Android device.

### Home

![DROPZONE home screen](screenshots/home.jpg)

### Send files

![DROPZONE send screen](screenshots/send.jpg)

### Receive files

![DROPZONE receive screen](screenshots/receive.jpg)

## License

No open-source license has been selected yet. Until a license is added, the source code is not granted an open-source reuse license. Please contact the repository owner before redistributing or reusing it.
