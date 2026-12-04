package org.openmelody.app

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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import org.openmelody.app.ui.OpenMelodyViewModel
import org.openmelody.app.ui.screens.ControlScreen
import org.openmelody.app.ui.screens.DevicePickerSheet
import org.openmelody.app.ui.screens.DisconnectedHomeView
import org.openmelody.app.ui.screens.DualConnectionScreen
import org.openmelody.app.ui.screens.FirmwareScreen
import org.openmelody.app.ui.screens.SettingsScreen
import org.openmelody.app.ui.screens.SoundScreen
import org.openmelody.app.ui.screens.TouchControlsScreen
import org.openmelody.app.ui.theme.OpenMelodyTheme

private data class NavDestination(val label: String, val icon: ImageVector)

private enum class SettingsSubScreen(val title: String) {
    TOUCH_CONTROLS("Controles táctiles"),
    DUAL_CONNECTION("Conexión dual"),
    FIRMWARE("Actualización de firmware")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            OpenMelodyTheme {
                OpenMelodyApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OpenMelodyApp(vm: OpenMelodyViewModel = viewModel()) {
    val state by vm.uiState.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showDeviceSheet by remember { mutableStateOf(false) }
    var activeSubScreen by remember { mutableStateOf<SettingsSubScreen?>(null) }

    LaunchedEffect(state.isConnected) {
        if (!state.isConnected) activeSubScreen = null
    }

    BackHandler(enabled = activeSubScreen != null) {
        activeSubScreen = null
    }

    val requiredPermissions = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
        } else {
            arrayOf(Manifest.permission.BLUETOOTH)
        }
    }

    var hasBtPerm by remember {
        mutableStateOf(
            requiredPermissions.all {
                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
            }
        )
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasBtPerm = grants.values.all { it }
        if (hasBtPerm) vm.refreshBondedDevices()
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) vm.loadFirmwareUri(uri)
    }

    LaunchedEffect(state.statusBanner) {
        val msg = state.statusBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            vm.clearStatusBanner()
        }
    }

    if (showDeviceSheet) {
        DevicePickerSheet(
            state = state,
            onDismiss = { showDeviceSheet = false },
            onRefresh = vm::refreshBondedDevices,
            onConnect = vm::connectTo,
            onDisconnect = vm::disconnect
        )
    }

    val tabs = listOf(
        NavDestination("Inicio", Icons.Rounded.Headphones),
        NavDestination("Sonido", Icons.Rounded.Equalizer),
        NavDestination("Ajustes", Icons.Rounded.Settings)
    )

    val topTitle = when {
        !state.isConnected -> "Melodia"
        activeSubScreen != null -> activeSubScreen!!.title
        selectedTab == 0 -> state.connectedModel?.displayName ?: state.connectedName ?: "Melodia"
        selectedTab == 1 -> "Sonido"
        else -> "Ajustes"
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            LargeTopAppBar(
                title = {
                    Text(
                        text = topTitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    if (state.isConnected && activeSubScreen != null) {
                        IconButton(onClick = { activeSubScreen = null }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Volver a Ajustes"
                            )
                        }
                    }
                },
                actions = {
                    if (state.isConnected && activeSubScreen == null) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier
                                .padding(end = 12.dp)
                                .clickable { showDeviceSheet = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BluetoothConnected,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (state.isDemoDevice) "Demo" else "Cambiar",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                },
                scrollBehavior = scrollBehavior
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (state.isConnected && activeSubScreen == null) {
                NavigationBar {
                    tabs.forEachIndexed { idx, dest ->
                        NavigationBarItem(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            icon = { Icon(dest.icon, contentDescription = dest.label) },
                            label = { Text(dest.label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            if (!state.isConnected) {
                DisconnectedHomeView(
                    state = state,
                    hasBluetoothPermission = hasBtPerm,
                    onRequestPermissions = { permLauncher.launch(requiredPermissions) },
                    onRefresh = vm::refreshBondedDevices,
                    onConnect = { dev ->
                        vm.connectTo(dev)
                        selectedTab = 0
                        activeSubScreen = null
                    }
                )
            } else if (activeSubScreen != null) {
                when (activeSubScreen!!) {
                    SettingsSubScreen.TOUCH_CONTROLS -> TouchControlsScreen(
                        state = state,
                        onUpdateTouchAction = vm::updateTouchAction,
                        onUpdateSlideAction = vm::updateSlideAction
                    )
                    SettingsSubScreen.DUAL_CONNECTION -> DualConnectionScreen(
                        state = state,
                        onToggleDualConnection = { vm.setFeature(org.openmelody.app.protocol.FeatureSwitch.DUAL_CONNECTION, it) },
                        onRefreshDevices = vm::refreshMultiConnectDevices
                    )
                    SettingsSubScreen.FIRMWARE -> FirmwareScreen(
                        state = state,
                        onPickFirmwareFile = { filePickerLauncher.launch(arrayOf("*/*")) },
                        onStartOta = { vm.startManualOta(otaMode = 0) },
                        onAbortOta = vm::abortManualOta
                    )
                }
            } else {
                when (selectedTab) {
                    0 -> ControlScreen(
                        state = state,
                        onRefresh = vm::syncDeviceState,
                        onSelectNoiseGroup = vm::setNoiseControlGroup,
                        onSelectAncStrength = vm::setAncStrength,
                        onToggleFeature = vm::setFeature,
                        onFindEarbuds = vm::triggerFindEarbuds
                    )
                    1 -> SoundScreen(
                        state = state,
                        onSelectEqPreset = vm::setEqPreset,
                        onSelectCustomEq = vm::selectCustomEq,
                        onSaveCustomEq = vm::saveAndApplyCustomEq,
                        onDeleteCustomEq = vm::deleteCustomEq,
                        onBassChange = vm::setBassLevel,
                        onToggleFeature = vm::setFeature,
                        onStartGoldenSoundEarScan = vm::startGoldenSoundEarScan,
                        onStartGoldenSoundHearingTest = vm::startGoldenSoundHearingTest,
                        onStopGoldenSoundTest = vm::stopGoldenSoundTest
                    )
                    else -> SettingsScreen(
                        state = state,
                        onToggleFeature = vm::setFeature,
                        onPromptVolumeChange = vm::setPromptVolume,
                        onStartFitTest = vm::startFitTest,
                        onStopFitTest = vm::stopFitTest,
                        onClearFitTest = vm::clearFitTestResult,
                        onOpenTouchControls = { activeSubScreen = SettingsSubScreen.TOUCH_CONTROLS },
                        onOpenDualConnection = { activeSubScreen = SettingsSubScreen.DUAL_CONNECTION },
                        onOpenDeviceSwitcher = { showDeviceSheet = true },
                        onOpenFirmware = { activeSubScreen = SettingsSubScreen.FIRMWARE }
                    )
                }
            }
        }
    }
}
