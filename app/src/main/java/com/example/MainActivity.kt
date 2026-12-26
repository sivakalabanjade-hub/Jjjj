package com.example

import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.AppScreen
import com.example.data.VehicleType
import com.example.data.WeatherType
import com.example.data.network.attemptAutoSignIn
import com.example.data.network.configureAppCheck
import com.example.ui.GameViewModel
import com.example.ui.components.ChatOverlay
import com.example.ui.components.CockpitOverlay
import com.example.ui.components.HudToastBanner
import com.example.ui.components.MiniMapCanvas
import com.example.ui.components.PcControlsHintPill
import com.example.ui.components.PcKeybindGuideOverlay
import com.example.ui.components.SpeedometerCluster
import com.example.ui.components.TelemetryTopBar
import com.example.ui.components.TouchControlsOverlay
import com.example.ui.screens.AiWorldStudioScreen
import com.example.ui.screens.GarageScreen
import com.example.ui.screens.GoogleMapsDriveScreen
import com.example.ui.screens.MainMenuScreen
import com.example.ui.screens.MultiplayerLobbyScreen
import com.example.ui.screens.PauseMenuOverlay
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WorldSelectScreen
import com.example.ui.theme.InfiniteHorizonsTheme

class MainActivity : ComponentActivity() {
    private val gameViewModel: GameViewModel by viewModels()
    private val showKeybindGuide = mutableStateOf(false)
    private val timePresets = listOf(17.5f, 12.0f, 19.6f, 22.5f, 6.2f)
    private var timePresetIdx = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        setContent {
            InfiniteHorizonsTheme {
                InfiniteHorizonsApp(
                    viewModel = gameViewModel,
                    showKeybindGuide = showKeybindGuide.value,
                    onToggleKeybindGuide = { showKeybindGuide.value = !showKeybindGuide.value },
                    onDismissKeybindGuide = { showKeybindGuide.value = false }
                )
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val active = gameViewModel.screen.value
        val inDrive = active == AppScreen.DRIVING || active == AppScreen.MAPS_DRIVE
        if (!inDrive) return super.onKeyDown(keyCode, event)

        return when (keyCode) {
            KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_SHIFT_LEFT -> {
                gameViewModel.updateInput { it.copy(throttle = 1f) }
                true
            }
            KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_DPAD_DOWN -> {
                gameViewModel.updateInput { it.copy(brake = 1f) }
                true
            }
            KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_DPAD_LEFT -> {
                gameViewModel.updateInput { it.copy(steer = -1f) }
                true
            }
            KeyEvent.KEYCODE_D, KeyEvent.KEYCODE_DPAD_RIGHT -> {
                gameViewModel.updateInput { it.copy(steer = 1f) }
                true
            }
            KeyEvent.KEYCODE_SPACE -> {
                gameViewModel.updateInput { it.copy(handbrake = true) }
                true
            }
            KeyEvent.KEYCODE_H -> {
                gameViewModel.updateInput { it.copy(horn = true) }
                true
            }
            KeyEvent.KEYCODE_C -> {
                if (event?.repeatCount == 0) gameViewModel.cycleCamera()
                true
            }
            KeyEvent.KEYCODE_E -> {
                if (event?.repeatCount == 0) gameViewModel.toggleExitEnterVehicle()
                true
            }
            KeyEvent.KEYCODE_R -> {
                if (event?.repeatCount == 0) gameViewModel.resetVehicle()
                true
            }
            KeyEvent.KEYCODE_M -> {
                if (event?.repeatCount == 0) gameViewModel.toggleMapsVs3DHorizon()
                true
            }
            KeyEvent.KEYCODE_T -> {
                if (event?.repeatCount == 0) {
                    val all = WeatherType.entries
                    val next = all[(all.indexOf(gameViewModel.weather.value) + 1) % all.size]
                    gameViewModel.setWeather(next)
                }
                true
            }
            KeyEvent.KEYCODE_L -> {
                if (event?.repeatCount == 0) {
                    timePresetIdx = (timePresetIdx + 1) % timePresets.size
                    val hr = timePresets[timePresetIdx]
                    gameViewModel.setTimeOfDay(hr)
                    gameViewModel.sim.pushToast(String.format("Time: %02d:%02d", hr.toInt(), ((hr % 1f) * 60f).toInt()))
                }
                true
            }
            KeyEvent.KEYCODE_ENTER -> {
                if (event?.repeatCount == 0 && gameViewModel.activeConvoy.value != null) {
                    gameViewModel.toggleChat()
                }
                true
            }
            KeyEvent.KEYCODE_TAB, KeyEvent.KEYCODE_F1 -> {
                if (event?.repeatCount == 0) showKeybindGuide.value = !showKeybindGuide.value
                true
            }
            KeyEvent.KEYCODE_1 -> quickSelectVehicle(0, event)
            KeyEvent.KEYCODE_2 -> quickSelectVehicle(1, event)
            KeyEvent.KEYCODE_3 -> quickSelectVehicle(2, event)
            KeyEvent.KEYCODE_4 -> quickSelectVehicle(3, event)
            KeyEvent.KEYCODE_5 -> quickSelectVehicle(4, event)
            KeyEvent.KEYCODE_6 -> quickSelectVehicle(5, event)
            KeyEvent.KEYCODE_ESCAPE -> {
                if (event?.repeatCount == 0) {
                    if (showKeybindGuide.value) showKeybindGuide.value = false else gameViewModel.togglePause()
                }
                true
            }
            else -> super.onKeyDown(keyCode, event)
        }
    }

    private fun quickSelectVehicle(index: Int, event: KeyEvent?): Boolean {
        if (event?.repeatCount == 0) {
            val type = VehicleType.entries.getOrNull(index) ?: return false
            gameViewModel.selectVehicle(type)
            gameViewModel.sim.pushToast("Switched to ${type.title}")
        }
        return true
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        val active = gameViewModel.screen.value
        val inDrive = active == AppScreen.DRIVING || active == AppScreen.MAPS_DRIVE
        if (!inDrive) return super.onKeyUp(keyCode, event)

        return when (keyCode) {
            KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_SHIFT_LEFT -> {
                gameViewModel.updateInput { it.copy(throttle = 0f) }
                true
            }
            KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_DPAD_DOWN -> {
                gameViewModel.updateInput { it.copy(brake = 0f) }
                true
            }
            KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_DPAD_LEFT -> {
                gameViewModel.updateInput { it.copy(steer = if (it.steer < 0f) 0f else it.steer) }
                true
            }
            KeyEvent.KEYCODE_D, KeyEvent.KEYCODE_DPAD_RIGHT -> {
                gameViewModel.updateInput { it.copy(steer = if (it.steer > 0f) 0f else it.steer) }
                true
            }
            KeyEvent.KEYCODE_SPACE -> {
                gameViewModel.updateInput { it.copy(handbrake = false) }
                true
            }
            KeyEvent.KEYCODE_H -> {
                gameViewModel.updateInput { it.copy(horn = false) }
                true
            }
            else -> super.onKeyUp(keyCode, event)
        }
    }
}

@Composable
private fun InfiniteHorizonsApp(
    viewModel: GameViewModel,
    showKeybindGuide: Boolean,
    onToggleKeybindGuide: () -> Unit,
    onDismissKeybindGuide: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val screen by viewModel.screen.collectAsState()
    val paused by viewModel.paused.collectAsState()
    val selectedBiome by viewModel.selectedBiome.collectAsState()
    val selectedMode by viewModel.selectedMode.collectAsState()
    val selectedCity by viewModel.selectedCity.collectAsState()
    val selectedVehicle by viewModel.selectedVehicle.collectAsState()
    val weather by viewModel.weather.collectAsState()
    val cameraMode by viewModel.cameraMode.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val customizations by viewModel.customizations.collectAsState()
    val hud by viewModel.hud.collectAsState()
    val bestTimes by viewModel.bestTimes.collectAsState()
    val discoveredIds by viewModel.discoveredIds.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val publicConvoys by viewModel.publicConvoys.collectAsState()
    val activeConvoy by viewModel.activeConvoy.collectAsState()
    val remotePlayers by viewModel.remotePlayers.collectAsState()
    val chatMessages by viewModel.chatMessages.collectAsState()
    val chatOpen by viewModel.chatOpen.collectAsState()
    val unreadChat by viewModel.unreadChat.collectAsState()
    val multiplayerStatus by viewModel.multiplayerStatus.collectAsState()
    val generatedWorld by viewModel.generatedWorld.collectAsState()
    val worldGenLoading by viewModel.worldGenLoading.collectAsState()
    val worldGenError by viewModel.worldGenError.collectAsState()

    // Silent Credential Manager auto sign-in once on launch
    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { viewModel.onAuthUpdated() },
            onUnauthenticated = {},
            scope = scope
        )
    }

    val glSurfaceView = remember(context) {
        GLSurfaceView(context).apply {
            setEGLContextClientVersion(2)
            preserveEGLContextOnPause = true
            setRenderer(viewModel.renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
    }

    DisposableEffect(lifecycleOwner, glSurfaceView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glSurfaceView.onResume()
                Lifecycle.Event.ON_PAUSE -> glSurfaceView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    fun cycleWeather() {
        val all = WeatherType.entries
        val next = all[(all.indexOf(weather) + 1) % all.size]
        viewModel.setWeather(next)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Persistent full-bleed OpenGL ES 3D world canvas
        if (screen != AppScreen.MAPS_DRIVE) {
            AndroidView(
                factory = { glSurfaceView },
                modifier = Modifier.fillMaxSize()
            )
        }

        when (screen) {
            AppScreen.MENU -> {
                MainMenuScreen(
                    selectedVehicle = selectedVehicle,
                    selectedBiome = selectedBiome,
                    selectedMode = selectedMode,
                    activeConvoyCode = activeConvoy?.roomCode,
                    discoveredCount = discoveredIds.size,
                    onPlay = { viewModel.startDriving() },
                    onOpenAiWorlds = { viewModel.navigateTo(AppScreen.AI_WORLD_STUDIO) },
                    onOpenMapsDrive = { viewModel.startDriving(openMapsLayer = true) },
                    onOpenMultiplayer = { viewModel.navigateTo(AppScreen.MULTIPLAYER_LOBBY) },
                    onOpenGarage = { viewModel.navigateTo(AppScreen.GARAGE) },
                    onOpenWorldSelect = { viewModel.navigateTo(AppScreen.WORLD_SELECT) },
                    onOpenSettings = { viewModel.navigateTo(AppScreen.SETTINGS) }
                )
            }

            AppScreen.GARAGE -> {
                GarageScreen(
                    selectedVehicle = selectedVehicle,
                    customizations = customizations,
                    onSelectVehicle = { viewModel.selectVehicle(it) },
                    onRotateTurntable = { viewModel.rotateGarage(it) },
                    onSelectPaint = { viewModel.updatePaint(it) },
                    onToggleSpoiler = { viewModel.toggleSpoiler() },
                    onUpgradeEngine = { viewModel.upgradeEngine() },
                    onUpgradeTires = { viewModel.upgradeTires() },
                    onRepairRefuel = { viewModel.repairAndRefuel() },
                    onDriveNow = { viewModel.startDriving() },
                    onBack = { viewModel.navigateTo(AppScreen.MENU) }
                )
            }

            AppScreen.WORLD_SELECT -> {
                WorldSelectScreen(
                    selectedBiome = selectedBiome,
                    selectedMode = selectedMode,
                    selectedCity = selectedCity,
                    bestTimes = bestTimes,
                    onSelectBiome = { viewModel.selectBiome(it) },
                    onSelectMode = { viewModel.selectMode(it) },
                    onSelectCity = { viewModel.selectCity(it) },
                    onJumpToCoords = { name, lat, lng -> viewModel.jumpToCoordinates(name, lat, lng) },
                    onLaunchDrive = { viewModel.startDriving() },
                    onBack = { viewModel.navigateTo(AppScreen.MENU) }
                )
            }

            AppScreen.MULTIPLAYER_LOBBY -> {
                MultiplayerLobbyScreen(
                    currentUser = currentUser,
                    settings = settings,
                    publicConvoys = publicConvoys,
                    activeConvoy = activeConvoy,
                    multiplayerStatus = multiplayerStatus,
                    onAuthUpdated = { viewModel.onAuthUpdated() },
                    onCleanupBeforeSignOut = { viewModel.cleanupBeforeSignOut() },
                    onSelectTransport = { t -> viewModel.updateSettings { it.copy(transportType = t) } },
                    onWebSocketUrlChange = { url -> viewModel.updateSettings { it.copy(webSocketUrl = url) } },
                    onCreateConvoy = { name, pub -> viewModel.createConvoy(name, pub) },
                    onJoinConvoy = { code -> viewModel.joinConvoy(code) },
                    onLeaveConvoy = { viewModel.leaveConvoy() },
                    onResumeActiveConvoy = { viewModel.navigateTo(AppScreen.DRIVING) },
                    onBack = { viewModel.navigateTo(AppScreen.MENU) }
                )
            }

            AppScreen.AI_WORLD_STUDIO -> {
                AiWorldStudioScreen(
                    generatedWorld = generatedWorld,
                    isGenerating = worldGenLoading,
                    errorText = worldGenError,
                    genieRelayUrl = settings.genieRelayUrl,
                    genieClient = viewModel.genieClient,
                    onGenerateInstantWorld = { prompt -> viewModel.generateAiWorldFromPrompt(prompt) },
                    onLaunchExistingWorld = { spec -> viewModel.launchGeneratedWorld(spec) },
                    onClearError = { viewModel.clearWorldGenError() },
                    onSaveGenieRelayUrl = { url -> viewModel.updateSettings { it.copy(genieRelayUrl = url) } },
                    onBack = { viewModel.navigateTo(AppScreen.MENU) }
                )
            }

            AppScreen.SETTINGS -> {
                SettingsScreen(
                    settings = settings,
                    currentUser = currentUser,
                    onUpdateSettings = { transform -> viewModel.updateSettings(transform) },
                    onCleanupBeforeSignOut = { viewModel.cleanupBeforeSignOut() },
                    onAuthUpdated = { viewModel.onAuthUpdated() },
                    onBack = { viewModel.navigateTo(AppScreen.MENU) }
                )
            }

            AppScreen.DRIVING -> {
                BackHandler(onBack = { viewModel.togglePause() })
                CockpitOverlay(
                    cameraMode = cameraMode,
                    onFoot = hud.onFoot,
                    steerAngle = viewModel.sim.vehicle.steerAngle
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        TelemetryTopBar(
                            hud = hud,
                            convoyCode = activeConvoy?.roomCode,
                            unreadChat = unreadChat,
                            onPause = { viewModel.togglePause() },
                            onToggleChat = { viewModel.toggleChat() },
                            onCycleWeather = { cycleWeather() }
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            BoxWithConstraints {
                                if (maxWidth >= 420.dp) {
                                    PcControlsHintPill(onClick = onToggleKeybindGuide)
                                }
                            }
                            ChatOverlay(
                                visible = chatOpen,
                                convoyCode = activeConvoy?.roomCode,
                                messages = chatMessages,
                                onSend = { text, type -> viewModel.sendChat(text, type) },
                                onClose = { viewModel.toggleChat() }
                            )
                        }
                        HudToastBanner(
                            message = hud.toastMessage,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            MiniMapCanvas(
                                hud = hud,
                                isMapsMode = false,
                                onToggleMaps = { viewModel.toggleMapsVs3DHorizon() }
                            )
                            SpeedometerCluster(hud = hud, useMph = settings.useMph)
                        }
                        TouchControlsOverlay(
                            steeringMode = settings.steeringMode,
                            onFoot = hud.onFoot,
                            isMapsMode = false,
                            onInputChange = { fn -> viewModel.updateInput(fn) },
                            onCycleCamera = { viewModel.cycleCamera() },
                            onToggleWalk = { viewModel.toggleExitEnterVehicle() },
                            onReset = { viewModel.resetVehicle() },
                            onToggleMaps = { viewModel.toggleMapsVs3DHorizon() }
                        )
                    }
                }
            }

            AppScreen.MAPS_DRIVE -> {
                GoogleMapsDriveScreen(
                    hud = hud,
                    cityName = selectedCity.name,
                    settings = settings,
                    remotePlayers = remotePlayers,
                    convoyCode = activeConvoy?.roomCode,
                    chatMessages = chatMessages,
                    chatOpen = chatOpen,
                    unreadChat = unreadChat,
                    onInputChange = { fn -> viewModel.updateInput(fn) },
                    onCycleCamera = { viewModel.cycleCamera() },
                    onToggleWalk = { viewModel.toggleExitEnterVehicle() },
                    onReset = { viewModel.resetVehicle() },
                    onToggle3DHorizon = { viewModel.toggleMapsVs3DHorizon() },
                    onPause = { viewModel.togglePause() },
                    onToggleChat = { viewModel.toggleChat() },
                    onCycleWeather = { cycleWeather() },
                    onSendChat = { text, type -> viewModel.sendChat(text, type) }
                )
            }
        }

        if (showKeybindGuide && (screen == AppScreen.DRIVING || screen == AppScreen.MAPS_DRIVE)) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                PcKeybindGuideOverlay(
                    visible = true,
                    onDismiss = onDismissKeybindGuide
                )
            }
        }

        if (paused && (screen == AppScreen.DRIVING || screen == AppScreen.MAPS_DRIVE)) {
            PauseMenuOverlay(
                weather = weather,
                timeOfDayHours = hud.timeOfDayHours,
                inConvoy = activeConvoy != null,
                onResume = { viewModel.togglePause() },
                onSetWeather = { viewModel.setWeather(it) },
                onSetTimeOfDay = { viewModel.setTimeOfDay(it) },
                onCycleCamera = { viewModel.cycleCamera() },
                onOpenGarage = { viewModel.navigateTo(AppScreen.GARAGE) },
                onLeaveConvoy = { viewModel.leaveConvoy() },
                onMainMenu = { viewModel.navigateTo(AppScreen.MENU) }
            )
        }
    }
}
