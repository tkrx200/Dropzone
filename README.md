# DROPZONE v1.0 — Peer-to-Peer Android File Transfer

DROPZONE is a native Android peer-to-peer file transfer application built with Kotlin, Jetpack Compose, Material 3, Room, DataStore, Storage Access Framework (SAF), and Google Play Services Nearby Connections (`Strategy.P2P_POINT_TO_POINT`).

Files move directly between Android phones over local Bluetooth and Wi-Fi Direct radios without cloud uploads, user accounts, or internet servers.

## Requirements

- Android Studio (Meerkat / Narwhal or newer)
- JDK 11+
- Android SDK 36 (`minSdk = 26` / Android 8.0+)
- Two physical Android devices with Google Play Services, Bluetooth, and Wi-Fi enabled for live peer-to-peer testing

## Build & Installation

1. Open the project root in Android Studio and let Gradle sync.
2. Or build from the command line:
   ```bash
   ./gradlew :app:assembleDebug
   ```
3. Run local JVM & Robolectric tests:
   ```bash
   ./gradlew :app:testDebugUnitTest
   ```
4. Install onto connected physical Android devices:
   ```bash
   ./gradlew :app:installDebug
   ```

## Architecture

- `com.example.domain` — Transfer models, connection states, and `@Serializable` wire protocol messages (`BatchOffer`, `BatchAccept`, `BatchReject`, `FileHeader`, `CancelTransfer`, `TransferResultAck`).
- `com.example.networking` — `NearbyConnectionsManager` encapsulating Google Nearby Connections (`P2P_POINT_TO_POINT` advertising, discovery, connection lifecycle, and payload callbacks).
- `com.example.transfer` — `FileStorageManager` (streaming 64 KB chunked copy into `MediaStore.Downloads/DROPZONE` on API 29+ or `FileProvider`-backed app Downloads on API 26–28 with collision-safe filenames and exact byte verification) and `TransferCoordinator` (speed/ETA telemetry, duplicate prevention, cancellation, and history persistence).
- `com.example.database` & `com.example.data` — Room database (`DropzoneDatabase`) for transfer history and `FileMetadataResolver` for SAF URI resolution and `Intent.ACTION_VIEW` file launching.
- `com.example.settings` — DataStore Preferences for editable device name and transfer safety toggles.
- `com.example.permissions` — Version-split runtime permissions (`NEARBY_WIFI_DEVICES`, `BLUETOOTH_SCAN`/`ADVERTISE`/`CONNECT` with `neverForLocation` on Android 12/13+, `ACCESS_FINE_LOCATION` on Android 8–12) and Play Services / radio readiness checks.
- `com.example.ui` & `com.example.navigation` — MVVM `DropzoneViewModel`, `DropzoneTheme`, type-safe Navigation Compose routes, and adaptive `NavigationBar`/`NavigationRail` layout across `HOME`, `SEND`, `RECEIVE`, `TRANSFERS`, `HISTORY`, and `SETTINGS`.

## Physical Device Testing Plan

1. **App Launch**: Install and launch DROPZONE on Device A and Device B. Verify dark industrial UI renders cleanly, device name displays on Home, and no crashes occur.
2. **SEND & RECEIVE Navigation**: Tap `SEND` and `RECEIVE` on Home and switch across `Transfers`, `History`, and `Settings` tabs. Verify smooth navigation and back handling.
3. **File Picker (SAF)**: On Device A (`SEND`), tap `Select Files`, select multiple files (e.g., an image, PDF, and APK), and verify filenames, categories, and byte sizes appear.
4. **Device Discovery**: Grant Nearby permissions on both devices. On Device B (`RECEIVE`), tap `Start Advertising`. On Device A (`SEND`), tap `Scan Nearby`. Verify Device B appears in Device A's `NEARBY DEVICES` list.
5. **Connection Approval**: Tap `Connect` on Device A. Verify Device B displays the incoming connection request with the matching 4-digit verification code and `Accept` / `Reject` buttons. Test rejecting once (verify error state on Device A), then reconnect and tap `Accept`.
6. **Small Image Transfer**: On Device A, tap `SEND` with a small image selected. Approve the incoming file batch on Device B. Verify progress reaches 100%, `VERIFIED` status appears, and the file exists in `Downloads/DROPZONE/`.
7. **Large Video Transfer**: Queue a large video (>200 MB) and send. Verify smooth progress updates, live transfer speed (MB/s), reliable ETA, low memory usage, and exact byte-size verification upon completion.
8. **Open Received File**: On Device B (`Transfers` or `History`), tap `Open`. Verify the system viewer opens the received image/video via `content://` URI / `FileProvider`.
9. **Transfer Cancellation**: Start sending a large file and tap `Cancel` mid-transfer on either device. Verify both devices mark the transfer `CANCELLED`, record it in History, and clean up partial temporary files.
10. **Disconnection Resilience**: Turn off Wi-Fi/Bluetooth or tap `Disconnect` mid-transfer. Verify incomplete transfers transition cleanly to `FAILED` with a clear peer-disconnected message and no crash.
