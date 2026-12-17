package com.example.navigation

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.domain.ConnectionUiState
import com.example.permissions.NearbyPermissions
import com.example.ui.components.IncomingBatchOfferDialog
import com.example.ui.components.IncomingConnectionDialog
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ReceiveScreen
import com.example.ui.screens.SendScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TransfersScreen
import com.example.ui.theme.DropzoneLime
import com.example.ui.theme.DropzoneOnLime
import com.example.ui.viewmodel.DropzoneViewModel

private data class NavItem(
  val route: DropzoneRoute,
  val label: String,
  val icon: ImageVector,
  val testTag: String,
)

@Composable
fun DropzoneApp(viewModel: DropzoneViewModel = viewModel()) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val navController = rememberNavController()
  val snackbarHostState = remember { SnackbarHostState() }

  val settings by viewModel.settings.collectAsStateWithLifecycle()
  val radioState by viewModel.radioState.collectAsStateWithLifecycle()
  val discoveredPeers by viewModel.discoveredPeers.collectAsStateWithLifecycle()
  val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()
  val selectedFiles by viewModel.selectedFiles.collectAsStateWithLifecycle()
  val isResolvingFiles by viewModel.isResolvingFiles.collectAsStateWithLifecycle()
  val incomingBatchOffer by viewModel.incomingBatchOffer.collectAsStateWithLifecycle()
  val activeTransfers by viewModel.activeTransfers.collectAsStateWithLifecycle()
  val activeTransferCount by viewModel.activeTransferCount.collectAsStateWithLifecycle()
  val recentHistory by viewModel.recentHistory.collectAsStateWithLifecycle()
  val allHistory by viewModel.allHistory.collectAsStateWithLifecycle()
  val permissionStatus by viewModel.permissionStatus.collectAsStateWithLifecycle()
  val radioEnvironment by viewModel.radioEnvironment.collectAsStateWithLifecycle()
  val storageInfo by viewModel.storageInfo.collectAsStateWithLifecycle()
  val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

  val permissionLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { _ ->
      viewModel.refreshEnvironmentChecks()
    }

  val requestAllPermissions: () -> Unit = {
    permissionLauncher.launch(NearbyPermissions.requiredPermissions())
  }

  val openAppSystemSettings: () -> Unit = {
    val intent =
      Intent(
          Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
          Uri.fromParts("package", context.packageName, null),
        )
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
  }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> viewModel.refreshEnvironmentChecks()
        Lifecycle.Event.ON_STOP -> viewModel.stopRadiosOnPause()
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  // Keep screen awake during active transfers when enabled in settings
  val keepAwake = settings.keepScreenAwakeDuringTransfer && activeTransferCount > 0
  DisposableEffect(keepAwake) {
    val window = (context as? Activity)?.window
    if (keepAwake) {
      window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
    onDispose {
      window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
  }

  LaunchedEffect(statusMessage) {
    val msg = statusMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg)
    viewModel.clearStatusMessage()
  }

  val navItems =
    remember(activeTransferCount) {
      listOf(
        NavItem(DropzoneRoute.Home, "Home", Icons.Filled.Home, "nav_home"),
        NavItem(DropzoneRoute.Send, "Send", Icons.AutoMirrored.Filled.CallMade, "nav_send"),
        NavItem(DropzoneRoute.Receive, "Receive", Icons.AutoMirrored.Filled.CallReceived, "nav_receive"),
        NavItem(DropzoneRoute.Transfers, "Transfers", Icons.Filled.SwapVert, "nav_transfers"),
        NavItem(DropzoneRoute.History, "History", Icons.Filled.History, "nav_history"),
        NavItem(DropzoneRoute.Settings, "Settings", Icons.Filled.Settings, "nav_settings"),
      )
    }

  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentDestination = navBackStackEntry?.destination

  val navigateToTab: (DropzoneRoute) -> Unit = { route ->
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  // Global dialogs ensure incoming approval requests are never missed on any tab
  val pendingConn = connectionState as? ConnectionUiState.PendingUserApproval
  if (pendingConn != null && pendingConn.isIncoming) {
    IncomingConnectionDialog(
      pending = pendingConn,
      onAccept = { viewModel.acceptPendingConnection(pendingConn.endpointId) },
      onReject = { viewModel.rejectPendingConnection(pendingConn.endpointId) },
    )
  }

  val pendingOffer = incomingBatchOffer
  if (pendingOffer != null) {
    IncomingBatchOfferDialog(
      offer = pendingOffer,
      onAccept = {
        viewModel.acceptIncomingBatch()
        navigateToTab(DropzoneRoute.Transfers)
      },
      onReject = { viewModel.rejectIncomingBatch() },
    )
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 600.dp

    Scaffold(
      modifier = Modifier.fillMaxSize(),
      containerColor = MaterialTheme.colorScheme.background,
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      bottomBar = {
        if (!useRail) {
          NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            windowInsets = WindowInsets.navigationBars,
          ) {
            navItems.forEach { item ->
              val selected =
                currentDestination?.hasRoute(item.route::class) == true
              NavigationBarItem(
                selected = selected,
                onClick = { navigateToTab(item.route) },
                modifier = Modifier.testTag(item.testTag),
                icon = {
                  if (item.route == DropzoneRoute.Transfers && activeTransferCount > 0) {
                    BadgedBox(
                      badge = {
                        Badge(containerColor = DropzoneLime, contentColor = DropzoneOnLime) {
                          Text("$activeTransferCount")
                        }
                      },
                    ) {
                      Icon(item.icon, contentDescription = item.label)
                    }
                  } else {
                    Icon(item.icon, contentDescription = item.label)
                  }
                },
                label = {
                  Text(
                    text = item.label,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                  )
                },
                colors =
                  NavigationBarItemDefaults.colors(
                    selectedIconColor = DropzoneOnLime,
                    selectedTextColor = DropzoneLime,
                    indicatorColor = DropzoneLime,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                  ),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        if (useRail) {
          NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
            navItems.forEach { item ->
              val selected =
                currentDestination?.hasRoute(item.route::class) == true
              NavigationRailItem(
                selected = selected,
                onClick = { navigateToTab(item.route) },
                modifier = Modifier.testTag(item.testTag),
                icon = {
                  if (item.route == DropzoneRoute.Transfers && activeTransferCount > 0) {
                    BadgedBox(
                      badge = {
                        Badge(containerColor = DropzoneLime, contentColor = DropzoneOnLime) {
                          Text("$activeTransferCount")
                        }
                      },
                    ) {
                      Icon(item.icon, contentDescription = item.label)
                    }
                  } else {
                    Icon(item.icon, contentDescription = item.label)
                  }
                },
                label = { Text(item.label, style = MaterialTheme.typography.labelSmall) },
                colors =
                  NavigationRailItemDefaults.colors(
                    selectedIconColor = DropzoneOnLime,
                    selectedTextColor = DropzoneLime,
                    indicatorColor = DropzoneLime,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                  ),
              )
            }
          }
        }

        Box(
          modifier = Modifier.fillMaxSize(),
          contentAlignment = Alignment.TopCenter,
        ) {
          NavHost(
            navController = navController,
            startDestination = DropzoneRoute.Home,
            modifier = Modifier.widthIn(max = 720.dp).fillMaxSize(),
          ) {
            composable<DropzoneRoute.Home> {
              HomeScreen(
                deviceName = settings.deviceName,
                connectionState = connectionState,
                radioState = radioState,
                activeTransferCount = activeTransferCount,
                recentHistory = recentHistory,
                permissionStatus = permissionStatus,
                radioEnvironment = radioEnvironment,
                onNavigateSend = { navigateToTab(DropzoneRoute.Send) },
                onNavigateReceive = { navigateToTab(DropzoneRoute.Receive) },
                onNavigateTransfers = { navigateToTab(DropzoneRoute.Transfers) },
                onNavigateHistory = { navigateToTab(DropzoneRoute.History) },
                onNavigateSettings = { navigateToTab(DropzoneRoute.Settings) },
                onRequestPermissions = requestAllPermissions,
                onOpenAppSettings = openAppSystemSettings,
                onOpenHistoryFile = { viewModel.openHistoryFile(it) },
              )
            }

            composable<DropzoneRoute.Send> {
              SendScreen(
                selectedFiles = selectedFiles,
                isResolvingFiles = isResolvingFiles,
                discoveredPeers = discoveredPeers,
                radioState = radioState,
                connectionState = connectionState,
                permissionStatus = permissionStatus,
                radioEnvironment = radioEnvironment,
                onFilesPicked = { viewModel.addSelectedUris(it) },
                onRemoveFile = { viewModel.removeSelectedFile(it) },
                onClearFiles = { viewModel.clearSelectedFiles() },
                onStartDiscovery = { viewModel.startDiscoveryIfPermitted() },
                onStopDiscovery = { viewModel.stopDiscovery() },
                onConnectPeer = { viewModel.connectToPeer(it) },
                onDisconnectEndpoint = { viewModel.disconnectEndpoint(it) },
                onSendToConnectedPeer = {
                  viewModel.sendSelectedFiles()
                  navigateToTab(DropzoneRoute.Transfers)
                },
                onClearConnectionError = { viewModel.clearConnectionError() },
                onRequestPermissions = requestAllPermissions,
                onOpenAppSettings = openAppSystemSettings,
              )
            }

            composable<DropzoneRoute.Receive> {
              ReceiveScreen(
                deviceName = settings.deviceName,
                radioState = radioState,
                connectionState = connectionState,
                incomingBatchOffer = incomingBatchOffer,
                permissionStatus = permissionStatus,
                radioEnvironment = radioEnvironment,
                onStartAdvertising = { viewModel.startAdvertisingIfPermitted() },
                onStopAdvertising = { viewModel.stopAdvertising() },
                onAcceptConnection = { viewModel.acceptPendingConnection(it) },
                onRejectConnection = { viewModel.rejectPendingConnection(it) },
                onAcceptBatch = {
                  viewModel.acceptIncomingBatch()
                  navigateToTab(DropzoneRoute.Transfers)
                },
                onRejectBatch = { viewModel.rejectIncomingBatch() },
                onDisconnectEndpoint = { viewModel.disconnectEndpoint(it) },
                onClearConnectionError = { viewModel.clearConnectionError() },
                onRequestPermissions = requestAllPermissions,
                onOpenAppSettings = openAppSystemSettings,
              )
            }

            composable<DropzoneRoute.Transfers> {
              TransfersScreen(
                transfers = activeTransfers,
                onCancelTransfer = { viewModel.cancelTransfer(it) },
                onOpenCompletedFile = { viewModel.openActiveTransferFile(it) },
                onClearFinished = { viewModel.clearFinishedSessionTransfers() },
              )
            }

            composable<DropzoneRoute.History> {
              HistoryScreen(
                historyItems = allHistory,
                onOpenFile = { viewModel.openHistoryFile(it) },
                onDeleteEntry = { viewModel.deleteHistoryEntry(it) },
                onClearAll = { viewModel.clearAllHistory() },
              )
            }

            composable<DropzoneRoute.Settings> {
              SettingsScreen(
                settings = settings,
                storageInfo = storageInfo,
                radioEnvironment = radioEnvironment,
                onSaveDeviceName = { viewModel.updateDeviceName(it) },
                onToggleRequireApproval = { viewModel.setRequireTransferApproval(it) },
                onToggleKeepScreenAwake = { viewModel.setKeepScreenAwake(it) },
                onToggleAutoVerifySize = { viewModel.setAutoVerifyFileSize(it) },
              )
            }
          }
        }
      }
    }
  }
}
