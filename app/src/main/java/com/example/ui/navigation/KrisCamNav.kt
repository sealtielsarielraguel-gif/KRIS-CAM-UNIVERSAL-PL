package com.example.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.components.GoldSilverDivider
import com.example.ui.components.MetatronBackgroundCanvas
import com.example.ui.components.MetatronSealBadge
import com.example.ui.screens.AddCameraScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DeviceDiscoveryScreen
import com.example.ui.screens.DiagnosticsScreen
import com.example.ui.screens.EventHistoryScreen
import com.example.ui.screens.LiveViewScreen
import com.example.ui.screens.MultiCameraScreen
import com.example.ui.screens.MyCamerasScreen
import com.example.ui.screens.RecordingsScreen
import com.example.ui.screens.SecurityLockOverlay
import com.example.ui.screens.SecurityScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.BasaltSurface
import com.example.ui.theme.EmeraldForest
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.EmeraldLuxury
import com.example.ui.theme.MetatronGoldBright
import com.example.ui.theme.MetatronSilver
import com.example.ui.theme.MetatronSilverBright
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.viewmodel.KrisCamViewModel
import kotlinx.coroutines.launch

object KrisCamRoutes {
  const val ROUTE_DASHBOARD = "dashboard"
  const val ROUTE_MY_CAMERAS = "my_cameras"
  const val ROUTE_ADD_CAMERA = "add_camera"
  const val ROUTE_DISCOVERY = "discovery"
  const val ROUTE_LIVE_VIEW = "live_view"
  const val ROUTE_MULTI_CAM = "multi_cam"
  const val ROUTE_RECORDINGS = "recordings"
  const val ROUTE_HISTORY = "history"
  const val ROUTE_DIAGNOSTICS = "diagnostics"
  const val ROUTE_SETTINGS = "settings"
  const val ROUTE_SECURITY = "security"
}

data class NavSection(
  val route: String,
  val title: String,
  val shortTitle: String,
  val icon: ImageVector
)

val ALL_SECTIONS = listOf(
  NavSection(KrisCamRoutes.ROUTE_DASHBOARD, "1. Pulpit główny", "Pulpit", Icons.Rounded.Dashboard),
  NavSection(KrisCamRoutes.ROUTE_MY_CAMERAS, "2. Moje kamery", "Kamery", Icons.Rounded.Videocam),
  NavSection(KrisCamRoutes.ROUTE_ADD_CAMERA, "3. Dodaj kamerę", "Dodaj", Icons.Rounded.AddCircle),
  NavSection(KrisCamRoutes.ROUTE_DISCOVERY, "4. Wyszukiwanie urządzeń", "Skaner", Icons.Rounded.Radar),
  NavSection(KrisCamRoutes.ROUTE_LIVE_VIEW, "5. Podgląd na żywo", "Podgląd", Icons.Rounded.LiveTv),
  NavSection(KrisCamRoutes.ROUTE_MULTI_CAM, "6. Monitoring wielokamerowy", "Siatka", Icons.Rounded.GridView),
  NavSection(KrisCamRoutes.ROUTE_RECORDINGS, "7. Nagrania", "Nagrania", Icons.Rounded.VideoLibrary),
  NavSection(KrisCamRoutes.ROUTE_HISTORY, "8. Historia zdarzeń", "Historia", Icons.Rounded.History),
  NavSection(KrisCamRoutes.ROUTE_DIAGNOSTICS, "9. Diagnostyka połączeń", "Diagnostyka", Icons.Rounded.MonitorHeart),
  NavSection(KrisCamRoutes.ROUTE_SETTINGS, "10. Ustawienia", "Ustawienia", Icons.Rounded.Settings),
  NavSection(KrisCamRoutes.ROUTE_SECURITY, "11. Bezpieczeństwo", "Bezp.", Icons.Rounded.Security)
)

private val PRIMARY_BAR_SECTIONS = listOf(
  ALL_SECTIONS[0], // Pulpit
  ALL_SECTIONS[1], // Kamery
  ALL_SECTIONS[4], // Podgląd
  ALL_SECTIONS[5], // Siatka
  ALL_SECTIONS[3]  // Skaner
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KrisCamAppRoot(
  viewModel: KrisCamViewModel,
  onRequestBiometricPrompt: () -> Unit
) {
  val cameras by viewModel.cameras.collectAsStateWithLifecycle()
  val events by viewModel.eventLogs.collectAsStateWithLifecycle()
  val recordings by viewModel.recordings.collectAsStateWithLifecycle()
  val settings by viewModel.settings.collectAsStateWithLifecycle()
  val discoveryState by viewModel.discoveryState.collectAsStateWithLifecycle()
  val draft by viewModel.cameraDraft.collectAsStateWithLifecycle()
  val diagnosticsReport by viewModel.diagnosticsReport.collectAsStateWithLifecycle()
  val isRunningDiag by viewModel.isRunningDiagnostics.collectAsStateWithLifecycle()
  val selectedLiveId by viewModel.selectedLiveCameraId.collectAsStateWithLifecycle()
  val gridSlots by viewModel.gridCameraIds.collectAsStateWithLifecycle()
  val isUnlocked by viewModel.isSessionUnlocked.collectAsStateWithLifecycle()
  val uiMessage by viewModel.uiMessage.collectAsStateWithLifecycle()

  // Jeśli użytkownik nie włączył blokady PIN/biometrycznej, sesja jest odblokowana automatycznie
  val showLockGate = settings.isLockEnabled && !isUnlocked

  LaunchedEffect(settings.isLockEnabled, showLockGate) {
    if (!settings.isLockEnabled) {
      viewModel.unlockSession()
    } else if (showLockGate && settings.biometricEnabled) {
      onRequestBiometricPrompt()
    }
  }

  if (showLockGate) {
    SecurityLockOverlay(
      biometricEnabled = settings.biometricEnabled,
      hasPinConfigured = settings.hasPinConfigured,
      metatronIntensity = settings.metatronGeometryIntensity,
      onRequestBiometric = onRequestBiometricPrompt,
      onVerifyPin = { pin -> viewModel.verifyPinAndUnlock(pin) }
    )
    return
  }

  val navController = rememberNavController()
  val navBackStack by navController.currentBackStackEntryAsState()
  val currentRoute = navBackStack?.destination?.route ?: KrisCamRoutes.ROUTE_DASHBOARD
  val drawerState = rememberDrawerState(DrawerValue.Closed)
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(uiMessage) {
    val msg = uiMessage
    if (msg != null) {
      snackbarHostState.showSnackbar(msg)
      viewModel.clearMessage()
    }
  }

  fun navigateTo(route: String) {
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  ModalNavigationDrawer(
    drawerState = drawerState,
    drawerContent = {
      ModalDrawerSheet(
        drawerContainerColor = ObsidianSurface,
        drawerContentColor = MetatronSilverBright
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          MetatronSealBadge(size = 44.dp)
          Spacer(modifier = Modifier.width(12.dp))
          androidx.compose.foundation.layout.Column {
            Text("KRIS CAM PL", style = MaterialTheme.typography.headlineMedium, color = MetatronGoldBright)
            Text("11 modułów systemu", style = MaterialTheme.typography.labelSmall, color = EmeraldGlow)
          }
        }
        GoldSilverDivider()
        LazyColumn(modifier = Modifier.weight(1f)) {
          items(ALL_SECTIONS) { section ->
            val selected = currentRoute == section.route
            NavigationDrawerItem(
              selected = selected,
              onClick = {
                scope.launch { drawerState.close() }
                if (section.route == KrisCamRoutes.ROUTE_ADD_CAMERA) {
                  viewModel.prepareNewCameraDraft()
                }
                navigateTo(section.route)
              },
              icon = {
                Icon(
                  section.icon,
                  contentDescription = section.title,
                  tint = if (selected) MetatronGoldBright else MetatronSilver
                )
              },
              label = { Text(section.title) },
              colors = NavigationDrawerItemDefaults.colors(
                selectedContainerColor = EmeraldForest.copy(alpha = 0.65f),
                selectedTextColor = MetatronGoldBright,
                unselectedTextColor = MetatronSilverBright
              ),
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
            )
          }
        }
      }
    }
  ) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
      val useRail = maxWidth >= 600.dp

      Box(modifier = Modifier.fillMaxSize()) {
        MetatronBackgroundCanvas(intensity = settings.metatronGeometryIntensity)

        Scaffold(
          containerColor = Color.Transparent,
          contentWindowInsets = WindowInsets.safeDrawing,
          snackbarHost = { SnackbarHost(snackbarHostState) },
          topBar = {
            TopAppBar(
              title = {
                val activeTitle = ALL_SECTIONS.firstOrNull { it.route == currentRoute }?.title ?: "KRIS CAM UNIVERSAL PL"
                Text(
                  text = activeTitle,
                  style = MaterialTheme.typography.titleLarge,
                  color = MetatronSilverBright
                )
              },
              navigationIcon = {
                IconButton(
                  onClick = { scope.launch { drawerState.open() } },
                  modifier = Modifier.testTag("open_drawer_btn")
                ) {
                  Icon(Icons.Rounded.Menu, contentDescription = "Otwórz menu wszystkich sekcji", tint = MetatronGoldBright)
                }
              },
              actions = {
                IconButton(
                  onClick = {
                    viewModel.prepareNewCameraDraft()
                    navigateTo(KrisCamRoutes.ROUTE_ADD_CAMERA)
                  },
                  modifier = Modifier.testTag("topbar_add_camera_btn")
                ) {
                  Icon(Icons.Rounded.AddCircle, contentDescription = "Dodaj kamerę", tint = EmeraldGlow)
                }
                IconButton(
                  onClick = { navigateTo(KrisCamRoutes.ROUTE_SECURITY) },
                  modifier = Modifier.testTag("topbar_security_btn")
                ) {
                  Icon(Icons.Rounded.Security, contentDescription = "Bezpieczeństwo", tint = MetatronGoldBright)
                }
              },
              colors = TopAppBarDefaults.topAppBarColors(
                containerColor = ObsidianVoid.copy(alpha = 0.90f)
              )
            )
          },
          bottomBar = {
            if (!useRail) {
              NavigationBar(
                containerColor = BasaltSurface.copy(alpha = 0.96f),
                contentColor = MetatronSilverBright
              ) {
                PRIMARY_BAR_SECTIONS.forEach { sec ->
                  val selected = currentRoute == sec.route
                  NavigationBarItem(
                    selected = selected,
                    onClick = { navigateTo(sec.route) },
                    icon = { Icon(sec.icon, contentDescription = sec.shortTitle) },
                    label = { Text(sec.shortTitle, maxLines = 1) },
                    colors = NavigationBarItemDefaults.colors(
                      selectedIconColor = MetatronGoldBright,
                      selectedTextColor = MetatronGoldBright,
                      indicatorColor = EmeraldForest,
                      unselectedIconColor = MetatronSilver,
                      unselectedTextColor = MetatronSilver
                    )
                  )
                }
              }
            }
          }
        ) { innerPadding ->
          Row(
            modifier = Modifier
              .fillMaxSize()
              .padding(innerPadding)
          ) {
            if (useRail) {
              NavigationRail(
                containerColor = BasaltSurface.copy(alpha = 0.92f),
                modifier = Modifier.fillMaxHeight()
              ) {
                PRIMARY_BAR_SECTIONS.forEach { sec ->
                  val selected = currentRoute == sec.route
                  NavigationRailItem(
                    selected = selected,
                    onClick = { navigateTo(sec.route) },
                    icon = { Icon(sec.icon, contentDescription = sec.shortTitle) },
                    label = { Text(sec.shortTitle) },
                    colors = NavigationRailItemDefaults.colors(
                      selectedIconColor = MetatronGoldBright,
                      selectedTextColor = MetatronGoldBright,
                      indicatorColor = EmeraldForest,
                      unselectedIconColor = MetatronSilver,
                      unselectedTextColor = MetatronSilver
                    )
                  )
                }
              }
            }

            NavHost(
              navController = navController,
              startDestination = KrisCamRoutes.ROUTE_DASHBOARD,
              modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(Color.Transparent)
            ) {
              composable(KrisCamRoutes.ROUTE_DASHBOARD) {
                DashboardScreen(
                  cameras = cameras,
                  recentEvents = events,
                  settings = settings,
                  networkSummary = discoveryState.networkSummary,
                  onOpenDiscovery = { navigateTo(KrisCamRoutes.ROUTE_DISCOVERY) },
                  onOpenAddCamera = {
                    viewModel.prepareNewCameraDraft()
                    navigateTo(KrisCamRoutes.ROUTE_ADD_CAMERA)
                  },
                  onOpenMultiCam = { navigateTo(KrisCamRoutes.ROUTE_MULTI_CAM) },
                  onOpenDiagnostics = { navigateTo(KrisCamRoutes.ROUTE_DIAGNOSTICS) },
                  onOpenLiveCamera = { id ->
                    viewModel.selectLiveCamera(id)
                    navigateTo(KrisCamRoutes.ROUTE_LIVE_VIEW)
                  },
                  onOpenSecurity = { navigateTo(KrisCamRoutes.ROUTE_SECURITY) }
                )
              }

              composable(KrisCamRoutes.ROUTE_MY_CAMERAS) {
                MyCamerasScreen(
                  cameras = cameras,
                  onAddCamera = {
                    viewModel.prepareNewCameraDraft()
                    navigateTo(KrisCamRoutes.ROUTE_ADD_CAMERA)
                  },
                  onOpenDiscovery = { navigateTo(KrisCamRoutes.ROUTE_DISCOVERY) },
                  onOpenLive = { id ->
                    viewModel.selectLiveCamera(id)
                    navigateTo(KrisCamRoutes.ROUTE_LIVE_VIEW)
                  },
                  onEditCamera = { cam ->
                    viewModel.prepareEditCameraDraft(cam)
                    navigateTo(KrisCamRoutes.ROUTE_ADD_CAMERA)
                  },
                  onDeleteCamera = { cam -> viewModel.deleteCamera(cam) },
                  onToggleFavorite = { cam -> viewModel.toggleFavorite(cam) },
                  onRunDiagnostics = { cam ->
                    viewModel.runCameraDiagnostics(cam)
                    navigateTo(KrisCamRoutes.ROUTE_DIAGNOSTICS)
                  }
                )
              }

              composable(KrisCamRoutes.ROUTE_ADD_CAMERA) {
                AddCameraScreen(
                  draft = draft,
                  onUpdateDraft = viewModel::updateDraft,
                  onTestConnection = viewModel::testDraftConnection,
                  onSaveCamera = {
                    viewModel.saveDraftCamera {
                      navigateTo(KrisCamRoutes.ROUTE_MY_CAMERAS)
                    }
                  },
                  onOpenDiscovery = { navigateTo(KrisCamRoutes.ROUTE_DISCOVERY) }
                )
              }

              composable(KrisCamRoutes.ROUTE_DISCOVERY) {
                DeviceDiscoveryScreen(
                  state = discoveryState,
                  onStartScan = viewModel::startFullDiscovery,
                  onImportDevice = { dev ->
                    viewModel.prefillDraftFromDiscovered(dev)
                    navigateTo(KrisCamRoutes.ROUTE_ADD_CAMERA)
                  }
                )
              }

              composable(KrisCamRoutes.ROUTE_LIVE_VIEW) {
                LiveViewScreen(
                  cameras = cameras,
                  selectedCameraId = selectedLiveId,
                  settings = settings,
                  onSelectCamera = viewModel::selectLiveCamera,
                  onUpdatePlaybackPrefs = viewModel::updateCameraPlaybackPrefs,
                  onReportConnection = viewModel::reportCameraConnectionState,
                  onSnapshotCaptured = viewModel::saveSnapshotBitmap,
                  onVideoRecorded = viewModel::registerLocalVideoFile,
                  onShowMessage = viewModel::showMessage,
                  onOpenAddCamera = {
                    viewModel.prepareNewCameraDraft()
                    navigateTo(KrisCamRoutes.ROUTE_ADD_CAMERA)
                  }
                )
              }

              composable(KrisCamRoutes.ROUTE_MULTI_CAM) {
                MultiCameraScreen(
                  cameras = cameras,
                  slotCameraIds = gridSlots,
                  settings = settings,
                  onAssignSlot = viewModel::assignGridSlot,
                  onAutofillSlots = viewModel::autofillGridSlots,
                  onOpenSingleLive = { id ->
                    viewModel.selectLiveCamera(id)
                    navigateTo(KrisCamRoutes.ROUTE_LIVE_VIEW)
                  },
                  onReportConnection = viewModel::reportCameraConnectionState,
                  onSnapshotCaptured = viewModel::saveSnapshotBitmap
                )
              }

              composable(KrisCamRoutes.ROUTE_RECORDINGS) {
                RecordingsScreen(
                  recordings = recordings,
                  onDeleteRecording = viewModel::deleteRecording
                )
              }

              composable(KrisCamRoutes.ROUTE_HISTORY) {
                EventHistoryScreen(
                  events = events,
                  onClearLogs = viewModel::clearEventLogs
                )
              }

              composable(KrisCamRoutes.ROUTE_DIAGNOSTICS) {
                DiagnosticsScreen(
                  cameras = cameras,
                  report = diagnosticsReport,
                  isRunning = isRunningDiag,
                  onRunCameraDiagnostics = viewModel::runCameraDiagnostics
                )
              }

              composable(KrisCamRoutes.ROUTE_SETTINGS) {
                SettingsScreen(
                  settings = settings,
                  onSetDisconnectNotifications = viewModel::setDisconnectNotifications,
                  onSetAutoReconnect = viewModel::setAutoReconnect,
                  onSetPreferSubGrid = viewModel::setPreferSubStreamInGrid,
                  onSetMetatronIntensity = viewModel::setMetatronIntensity,
                  onUpdateSchedule = viewModel::updateSchedule,
                  onExportJson = viewModel::exportConfigurationJson,
                  onImportJson = viewModel::importConfigurationJson,
                  onShowMessage = viewModel::showMessage
                )
              }

              composable(KrisCamRoutes.ROUTE_SECURITY) {
                SecurityScreen(
                  settings = settings,
                  isHardwareKeystoreActive = viewModel.isHardwareKeystoreActive(),
                  onSetBiometric = viewModel::setBiometricEnabled,
                  onSetPin = viewModel::setAppPin,
                  onRemovePin = viewModel::removeAppPin,
                  onSetLockTimeout = viewModel::setLockTimeout,
                  onSetStrictTls = viewModel::setStrictTls,
                  onLockNow = viewModel::lockSession,
                  onWipeAllCredentials = viewModel::wipeAllCredentials,
                  onShowMessage = viewModel::showMessage
                )
              }
            }
          }
        }
      }
    }
  }
}
