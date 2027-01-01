package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.EqualizerService
import com.example.ui.AppTab
import com.example.ui.MainViewModel
import com.example.ui.screens.DynamicsScreen
import com.example.ui.screens.EngineScreen
import com.example.ui.screens.EqScreen
import com.example.ui.screens.PresetsScreen
import com.example.ui.theme.MyEqTheme
import com.example.ui.theme.StudioCyan

class MainActivity : ComponentActivity() {

  private val viewModel: MainViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    // Start foreground audio processing service safely if notification permission allows (or < API 33)
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
      ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    ) {
      runCatching { EqualizerService.start(this) }
    }

    setContent {
      MyEqTheme {
        MyEqApp(viewModel = viewModel)
      }
    }
  }

  override fun onResume() {
    super.onResume()
    viewModel.refreshEngineStatus()
  }
}

private data class NavDestination(
  val tab: AppTab,
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector
)

private val navDestinations = listOf(
  NavDestination(AppTab.EQ, R.string.nav_eq, Icons.Rounded.Equalizer, Icons.Outlined.Equalizer),
  NavDestination(AppTab.DYNAMICS, R.string.nav_dynamics, Icons.Rounded.Tune, Icons.Outlined.Tune),
  NavDestination(AppTab.PRESETS, R.string.nav_presets, Icons.Rounded.Bookmarks, Icons.Outlined.Bookmarks),
  NavDestination(AppTab.ENGINE, R.string.nav_engine, Icons.Rounded.Memory, Icons.Outlined.Memory)
)

@Composable
fun MyEqApp(viewModel: MainViewModel) {
  val context = LocalContext.current
  val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
  val eqState by viewModel.eqState.collectAsStateWithLifecycle()
  val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
  val engineStatus by viewModel.engineStatus.collectAsStateWithLifecycle()
  val customPresets by viewModel.customPresets.collectAsStateWithLifecycle()
  val outputAssignments by viewModel.outputAssignments.collectAsStateWithLifecycle()
  val selectedBandId by viewModel.selectedBandId.collectAsStateWithLifecycle()

  val snackbarHostState = remember { SnackbarHostState() }

  // Return to EQ tab on back press from secondary tabs.
  BackHandler(enabled = currentTab != AppTab.EQ) {
    viewModel.selectTab(AppTab.EQ)
  }

  LaunchedEffect(Unit) {
    viewModel.events.collect { msg ->
      snackbarHostState.showSnackbar(msg)
    }
  }

  // Runtime notification permission for Android 13+ foreground service status.
  val notificationPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission()
  ) { granted ->
    if (granted) {
      viewModel.toggleForegroundService(context, true)
    } else {
      viewModel.toggleForegroundService(context, true) // Service still runs; OS hides notification if denied
    }
  }

  // Zero-permission SAF launchers for preset file export & import.
  val exportLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/json")
  ) { uri ->
    uri?.let { viewModel.writeExportToUri(context, it) }
  }

  val importLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri ->
    uri?.let { viewModel.importFromUri(context, it) }
  }

  BoxWithConstraints(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
  ) {
    val useRail = maxWidth >= 600.dp

    Scaffold(
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(snackbarHostState) },
      containerColor = MaterialTheme.colorScheme.background,
      bottomBar = {
        if (!useRail) {
          NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp
          ) {
            navDestinations.forEach { dest ->
              val selected = currentTab == dest.tab
              NavigationBarItem(
                selected = selected,
                onClick = { viewModel.selectTab(dest.tab) },
                icon = {
                  Icon(
                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                    contentDescription = stringResource(dest.labelRes)
                  )
                },
                label = { Text(stringResource(dest.labelRes)) },
                colors = NavigationBarItemDefaults.colors(
                  selectedIconColor = StudioCyan,
                  selectedTextColor = StudioCyan,
                  indicatorColor = StudioCyan.copy(alpha = 0.16f),
                  unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                  unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                modifier = Modifier.testTag("nav_${dest.tab.name.lowercase()}")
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
            containerColor = MaterialTheme.colorScheme.surface
          ) {
            Spacer(Modifier.weight(0.5f))
            navDestinations.forEach { dest ->
              val selected = currentTab == dest.tab
              NavigationRailItem(
                selected = selected,
                onClick = { viewModel.selectTab(dest.tab) },
                icon = {
                  Icon(
                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                    contentDescription = stringResource(dest.labelRes)
                  )
                },
                label = { Text(stringResource(dest.labelRes)) },
                colors = NavigationRailItemDefaults.colors(
                  selectedIconColor = StudioCyan,
                  selectedTextColor = StudioCyan,
                  indicatorColor = StudioCyan.copy(alpha = 0.16f)
                )
              )
            }
            Spacer(Modifier.weight(1f))
          }
        }

        when (currentTab) {
          AppTab.EQ -> EqScreen(
            state = eqState,
            telemetry = telemetry,
            status = engineStatus,
            selectedBandId = selectedBandId,
            onTogglePower = viewModel::toggleMasterPower,
            onAbBypassChanged = viewModel::setAbBypass,
            onModeChanged = viewModel::setEqMode,
            onGraphicBandCountChanged = viewModel::setGraphicBandCount,
            onChannelModeChanged = viewModel::setChannelMode,
            onGraphicBandChange = viewModel::updateGraphicBand,
            onResetGraphic = viewModel::resetGraphicFlat,
            onSelectBand = viewModel::selectParametricBand,
            onDragBand = viewModel::dragParametricBand,
            onUpdateBand = viewModel::updateParametricBand,
            onAddBand = viewModel::addParametricBand,
            onRemoveBand = viewModel::removeSelectedParametricBand,
            onResetParametric = viewModel::resetParametricFlat,
            onOpenPresetsTab = { viewModel.selectTab(AppTab.PRESETS) },
            onOpenEngineTab = { viewModel.selectTab(AppTab.ENGINE) }
          )

          AppTab.DYNAMICS -> DynamicsScreen(
            state = eqState,
            telemetry = telemetry,
            onUpdateLimiter = viewModel::updateLimiter,
            onUpdateCompressor = viewModel::updateCompressor,
            onUpdateHighPass = viewModel::updateHighPass,
            onUpdateLoudness = viewModel::updateLoudness
          )

          AppTab.PRESETS -> PresetsScreen(
            activePresetId = eqState.activePresetId,
            customPresets = customPresets,
            outputAssignments = outputAssignments,
            status = engineStatus,
            onApplyPreset = {
              viewModel.applyPreset(it)
              viewModel.selectTab(AppTab.EQ)
            },
            onSavePreset = viewModel::saveCurrentAsPreset,
            onDeletePreset = viewModel::deletePreset,
            onAssignToOutput = viewModel::assignPresetToOutput,
            onAutoSwitchChanged = viewModel::setAutoSwitchByOutput,
            onApplyAutoEq = { raw, name -> viewModel.applyAutoEqText(raw, name) },
            onExportPreset = { preset ->
              val fileName = viewModel.prepareExport(preset)
              exportLauncher.launch(fileName)
            },
            onImportFile = {
              importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            }
          )

          AppTab.ENGINE -> EngineScreen(
            status = engineStatus,
            onToggleForegroundService = { enable ->
              if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
              ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
              } else {
                viewModel.toggleForegroundService(context, enable)
              }
            },
            onToggleLegacySession0 = viewModel::setLegacySession0Enabled,
            onToggleTestTone = viewModel::toggleTestTone,
            onRefresh = viewModel::refreshEngineStatus
          )
        }
      }
    }
  }
}
