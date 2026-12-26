package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.GameAudioEngine
import com.example.data.AppScreen
import com.example.data.BiomeType
import com.example.data.CameraMode
import com.example.data.CITY_PRESETS
import com.example.data.ChatMessage
import com.example.data.CityPreset
import com.example.data.ConvoyRoom
import com.example.data.GameHudSnapshot
import com.example.data.GameMode
import com.example.data.GameSettings
import com.example.data.GraphicsQuality
import com.example.data.InputState
import com.example.data.MessageType
import com.example.data.MultiplayerTransportType
import com.example.data.PlayerPresence
import com.example.data.SteeringMode
import com.example.data.VehicleCustomization
import com.example.data.VehicleType
import com.example.data.WeatherType
import com.example.data.WorldPoint
import com.example.data.local.FavoriteLocationEntity
import com.example.data.local.GameDatabase
import com.example.data.local.GameRepository
import com.example.data.network.AmbientAudioMood
import com.example.data.network.FirestoreMultiplayerTransport
import com.example.data.network.GeneratedWorldSpec
import com.example.data.network.Genie4SessionClient
import com.example.data.network.OverpassRoadService
import com.example.data.network.WebSocketRelayClient
import com.example.data.network.WorldDirectorAi
import com.example.engine.SimulationEngine
import com.example.engine.gl.HorizonGlRenderer
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val db = GameDatabase.getInstance(application)
    private val repository = GameRepository(db.gameDao())
    private val overpass = OverpassRoadService()
    private val audio = GameAudioEngine()

    val sim = SimulationEngine()
    val renderer = HorizonGlRenderer(sim)

    private val firestoreTransport: FirestoreMultiplayerTransport by lazy {
        FirestoreMultiplayerTransport(application)
    }
    val wsClient = WebSocketRelayClient()
    val worldDirectorAi = WorldDirectorAi()
    val genieClient = Genie4SessionClient()

    private val _generatedWorld = MutableStateFlow<GeneratedWorldSpec?>(null)
    val generatedWorld: StateFlow<GeneratedWorldSpec?> = _generatedWorld.asStateFlow()

    private val _worldGenLoading = MutableStateFlow(false)
    val worldGenLoading: StateFlow<Boolean> = _worldGenLoading.asStateFlow()

    private val _worldGenError = MutableStateFlow<String?>(null)
    val worldGenError: StateFlow<String?> = _worldGenError.asStateFlow()

    private var currentAudioMood: AmbientAudioMood = AmbientAudioMood.OCEAN_BREEZE

    private val _screen = MutableStateFlow(AppScreen.MENU)
    val screen: StateFlow<AppScreen> = _screen.asStateFlow()

    private val _paused = MutableStateFlow(false)
    val paused: StateFlow<Boolean> = _paused.asStateFlow()

    private val _selectedBiome = MutableStateFlow(BiomeType.COASTAL)
    val selectedBiome: StateFlow<BiomeType> = _selectedBiome.asStateFlow()

    private val _selectedMode = MutableStateFlow(GameMode.FREE_ROAM)
    val selectedMode: StateFlow<GameMode> = _selectedMode.asStateFlow()

    private val _selectedCity = MutableStateFlow(CITY_PRESETS.first())
    val selectedCity: StateFlow<CityPreset> = _selectedCity.asStateFlow()

    private val _selectedVehicle = MutableStateFlow(VehicleType.SPORTS_CAR)
    val selectedVehicle: StateFlow<VehicleType> = _selectedVehicle.asStateFlow()

    private val _weather = MutableStateFlow(WeatherType.SUNNY)
    val weather: StateFlow<WeatherType> = _weather.asStateFlow()

    private val _cameraMode = MutableStateFlow(CameraMode.CHASE)
    val cameraMode: StateFlow<CameraMode> = _cameraMode.asStateFlow()

    private val _settings = MutableStateFlow(GameSettings())
    val settings: StateFlow<GameSettings> = _settings.asStateFlow()

    private val _customizations = MutableStateFlow(
        VehicleType.entries.associateWith { VehicleCustomization(it) }
    )
    val customizations: StateFlow<Map<VehicleType, VehicleCustomization>> = _customizations.asStateFlow()

    private val _hud = MutableStateFlow(GameHudSnapshot())
    val hud: StateFlow<GameHudSnapshot> = _hud.asStateFlow()

    // Auth & Multiplayer state
    private val _currentUser = MutableStateFlow<FirebaseUser?>(Firebase.auth.currentUser)
    val currentUser: StateFlow<FirebaseUser?> = _currentUser.asStateFlow()

    private val _publicConvoys = MutableStateFlow<List<ConvoyRoom>>(emptyList())
    val publicConvoys: StateFlow<List<ConvoyRoom>> = _publicConvoys.asStateFlow()

    private val _activeConvoy = MutableStateFlow<ConvoyRoom?>(null)
    val activeConvoy: StateFlow<ConvoyRoom?> = _activeConvoy.asStateFlow()

    private val _remotePlayers = MutableStateFlow<List<PlayerPresence>>(emptyList())
    val remotePlayers: StateFlow<List<PlayerPresence>> = _remotePlayers.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    private val _chatOpen = MutableStateFlow(false)
    val chatOpen: StateFlow<Boolean> = _chatOpen.asStateFlow()

    private val _unreadChat = MutableStateFlow(0)
    val unreadChat: StateFlow<Int> = _unreadChat.asStateFlow()

    private val _multiplayerStatus = MutableStateFlow<String?>(null)
    val multiplayerStatus: StateFlow<String?> = _multiplayerStatus.asStateFlow()

    val favoriteLocations: StateFlow<List<FavoriteLocationEntity>> = repository.favoriteLocations
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val bestTimes: StateFlow<Map<String, Float>> = repository.bestTimes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val discoveredIds: StateFlow<Set<String>> = repository.discoveredLandmarkIds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    private var lobbyJob: Job? = null
    private var convoyRoomJob: Job? = null
    private var convoyPlayersJob: Job? = null
    private var convoyChatJob: Job? = null
    private var presenceSyncJob: Job? = null
    private var mapsStepJob: Job? = null
    private var firstPresenceWrite = true
    private var lastRoadFetchKey = ""
    private var currentInput = InputState()

    private val authListener = FirebaseAuth.AuthStateListener { auth ->
        val user = auth.currentUser
        _currentUser.value = user
        if (user != null) {
            if (_settings.value.driverName == "Horizon Driver" && !user.displayName.isNullOrBlank()) {
                val updated = _settings.value.copy(driverName = user.displayName!!.take(24))
                _settings.value = updated
                persistSettings()
            }
            startObservingPublicConvoys()
        } else {
            stopMultiplayerListeners()
        }
    }

    init {
        Firebase.auth.addAuthStateListener(authListener)
        audio.start()

        sim.onLandmarkDiscovered = { lm ->
            viewModelScope.launch { repository.saveLandmark(lm.id, lm.name, lm.biome) }
        }
        sim.onTimeTrialFinished = { sec ->
            viewModelScope.launch {
                val currentBest = bestTimes.value["${_selectedBiome.value.name}_${_selectedMode.value.name}"]
                if (currentBest == null || sec < currentBest) {
                    repository.saveBestTime(_selectedBiome.value, _selectedMode.value, _selectedVehicle.value, sec)
                }
            }
        }
        sim.onVehicleStateSave = { custom ->
            viewModelScope.launch { repository.saveVehicle(custom) }
        }

        // Load Room state
        viewModelScope.launch {
            repository.customizations.collect { map ->
                _customizations.value = map
                map[_selectedVehicle.value]?.let { sim.customization = it }
            }
        }
        viewModelScope.launch {
            repository.settings.collect { s ->
                _settings.value = s
                renderer.quality = s.graphicsQuality
                audio.enabled = s.audioEnabled
                sim.autoDayNight = s.autoDayNightCycle
                if (!s.autoDayNightCycle) sim.timeOfDayHours = s.fixedTimeHours
            }
        }
        viewModelScope.launch {
            repository.selectedVehicle.collect { v ->
                _selectedVehicle.value = v
                syncSimVehicle()
            }
        }

        // Observe WebSocket relay feeds
        viewModelScope.launch {
            wsClient.remotePlayers.collect { map ->
                if (_settings.value.transportType == MultiplayerTransportType.WEBSOCKET) {
                    val list = map.values.toList()
                    _remotePlayers.value = list
                    sim.updateRemoteTargets(list, localUid())
                }
            }
        }
        viewModelScope.launch {
            wsClient.messages.collect { msgs ->
                if (_settings.value.transportType == MultiplayerTransportType.WEBSOCKET) {
                    val prev = _chatMessages.value.size
                    _chatMessages.value = msgs
                    if (!_chatOpen.value && msgs.size > prev) {
                        _unreadChat.value += (msgs.size - prev)
                    }
                }
            }
        }

        // Seed initial 3D preview scene
        configureSimForSelection(customRoad = emptyList())

        // Throttled HUD & Audio update loop (~20 Hz)
        viewModelScope.launch {
            while (isActive) {
                val activeScreen = _screen.value
                val inDrive = activeScreen == AppScreen.DRIVING || activeScreen == AppScreen.MAPS_DRIVE
                val snap = sim.buildHudSnapshot(_activeConvoy.value?.hostUid)
                _hud.value = snap
                audio.updateTelemetry(
                    rpm = snap.rpm,
                    speedKmh = snap.speedKmh,
                    drifting = snap.drifting,
                    hornActive = currentInput.horn,
                    weather = _weather.value,
                    throttle = currentInput.throttle,
                    inMenu = !inDrive || _paused.value || snap.onFoot,
                    mood = currentAudioMood
                )
                delay(50)
            }
        }
    }

    private fun localUid(): String = _currentUser.value?.uid ?: "local_driver"

    fun navigateTo(target: AppScreen) {
        _screen.value = target
        renderer.activeScreen = target
        _paused.value = false
        renderer.paused = false
        if (target == AppScreen.MAPS_DRIVE) {
            startMapsDriveStepLoop()
        } else {
            mapsStepJob?.cancel()
        }
    }

    fun startDriving(
        biome: BiomeType = _selectedBiome.value,
        mode: GameMode = _selectedMode.value,
        openMapsLayer: Boolean = (biome == BiomeType.REAL_WORLD_MAPS)
    ) {
        renderer.customZenithHex = null
        renderer.customHorizonHex = null
        renderer.customFogHex = null
        renderer.customWorldVersion++
        currentAudioMood = when (biome) {
            BiomeType.CITY, BiomeType.REAL_WORLD_MAPS -> AmbientAudioMood.CITY_HUM
            BiomeType.MOUNTAIN -> AmbientAudioMood.ALPINE_WIND
            BiomeType.DESERT -> AmbientAudioMood.DESERT_DRIFT
            else -> AmbientAudioMood.OCEAN_BREEZE
        }
        _selectedBiome.value = biome
        _selectedMode.value = mode
        configureSimForSelection(emptyList())
        if (openMapsLayer || biome == BiomeType.REAL_WORLD_MAPS) {
            navigateTo(AppScreen.MAPS_DRIVE)
            maybeFetchRealWorldRoads(_selectedCity.value)
        } else {
            navigateTo(AppScreen.DRIVING)
        }
    }

    fun generateAiWorldFromPrompt(prompt: String) {
        viewModelScope.launch {
            _worldGenLoading.value = true
            _worldGenError.value = null
            worldDirectorAi.generatePlayableWorld(prompt)
                .onSuccess { spec ->
                    _generatedWorld.value = spec
                    _worldGenLoading.value = false
                    launchGeneratedWorld(spec)
                }
                .onFailure { err ->
                    _worldGenLoading.value = false
                    _worldGenError.value = err.localizedMessage ?: "Failed to generate playable world."
                }
        }
    }

    fun launchGeneratedWorld(spec: GeneratedWorldSpec) {
        _selectedBiome.value = spec.baseBiome
        _selectedMode.value = GameMode.FREE_ROAM
        _weather.value = spec.weather
        sim.weather = spec.weather
        sim.timeOfDayHours = spec.timeOfDayHours
        sim.autoDayNight = false
        currentAudioMood = spec.audioMood

        configureSimForSelection(emptyList())
        sim.world.customCurvature = spec.roadCurvature
        sim.world.customTerrainScale = spec.terrainHeightScale
        sim.world.customHasOcean = spec.hasOcean
        sim.world.customBuildingDensity = spec.buildingDensity
        sim.world.customTreeDensity = spec.treeDensity
        sim.world.customLandmarkNames = spec.landmarks
        sim.landmarks = spec.landmarks.mapIndexed { idx, lmName ->
            val s = 260f + idx * 360f
            val side = if (idx % 2 == 0) 1f else -1f
            val road = sim.world.sampleRoad(s)
            val x = road.x + side * (road.halfWidth + 12f)
            com.example.data.Landmark("ai_${spec.title.hashCode()}_$idx", lmName, spec.baseBiome, x, sim.world.terrainHeight(x, road.z), road.z)
        }
        renderer.customZenithHex = spec.zenithColorHex
        renderer.customHorizonHex = spec.horizonColorHex
        renderer.customFogHex = spec.fogColorHex
        renderer.customWorldVersion++
        sim.pushToast("Entered ${spec.title} • ${spec.audioMood.label}")
        navigateTo(AppScreen.DRIVING)
    }

    fun clearWorldGenError() {
        _worldGenError.value = null
    }

    fun toggleMapsVs3DHorizon() {
        if (_screen.value == AppScreen.MAPS_DRIVE) {
            maybeFetchRealWorldRoads(_selectedCity.value)
            navigateTo(AppScreen.DRIVING)
        } else {
            navigateTo(AppScreen.MAPS_DRIVE)
        }
    }

    fun selectBiome(biome: BiomeType) {
        _selectedBiome.value = biome
        if (biome == BiomeType.REAL_WORLD_MAPS) {
            maybeFetchRealWorldRoads(_selectedCity.value)
        }
        configureSimForSelection(emptyList())
    }

    fun selectMode(mode: GameMode) {
        _selectedMode.value = mode
        if (_selectedBiome.value != BiomeType.REAL_WORLD_MAPS) {
            _selectedBiome.value = mode.preferredBiome
        }
        configureSimForSelection(emptyList())
    }

    fun selectCity(city: CityPreset) {
        _selectedCity.value = city
        _selectedBiome.value = BiomeType.REAL_WORLD_MAPS
        configureSimForSelection(emptyList())
        maybeFetchRealWorldRoads(city)
        viewModelScope.launch {
            repository.addFavoriteLocation(city.id, city.name, city.lat, city.lng, city.visualBiome)
        }
    }

    fun jumpToCoordinates(name: String, lat: Double, lng: Double) {
        val custom = CityPreset("custom_${lat.toInt()}_${lng.toInt()}", name, "GPS", lat, lng, BiomeType.CITY)
        selectCity(custom)
    }

    private fun maybeFetchRealWorldRoads(city: CityPreset) {
        val key = "${city.lat}_${city.lng}"
        if (key == lastRoadFetchKey) return
        lastRoadFetchKey = key
        viewModelScope.launch {
            val pts: List<WorldPoint> = overpass.fetchPrimaryRoadLoop(city.lat, city.lng)
            if (pts.size >= 6) {
                sim.world.configure(city.visualBiome, pts)
                sim.pushToast("Loaded real road curves for ${city.name}")
            }
        }
    }

    private fun configureSimForSelection(customRoad: List<WorldPoint>) {
        val v = _selectedVehicle.value
        val c = _customizations.value[v] ?: VehicleCustomization(v)
        val visualBiome = if (_selectedBiome.value == BiomeType.REAL_WORLD_MAPS) _selectedCity.value.visualBiome else _selectedBiome.value
        val key = "${visualBiome.name}_${_selectedMode.value.name}"
        sim.configureSession(
            biome = visualBiome,
            mode = _selectedMode.value,
            vehicleType = v,
            customization = c,
            discovered = discoveredIds.value,
            bestTime = bestTimes.value[key],
            originLat = if (_selectedBiome.value == BiomeType.REAL_WORLD_MAPS) _selectedCity.value.lat else _selectedBiome.value.defaultLat,
            originLng = if (_selectedBiome.value == BiomeType.REAL_WORLD_MAPS) _selectedCity.value.lng else _selectedBiome.value.defaultLng,
            customRoad = customRoad
        )
        renderer.cameraMode = _cameraMode.value
    }

    private fun startMapsDriveStepLoop() {
        mapsStepJob?.cancel()
        mapsStepJob = viewModelScope.launch {
            while (isActive && _screen.value == AppScreen.MAPS_DRIVE) {
                if (!_paused.value) {
                    sim.step(0.033f, paused = false)
                }
                delay(33L)
            }
        }
    }

    // --- Vehicle & Garage ---

    fun selectVehicle(type: VehicleType) {
        _selectedVehicle.value = type
        syncSimVehicle()
        persistSettings()
    }

    private fun syncSimVehicle() {
        val type = _selectedVehicle.value
        val c = _customizations.value[type] ?: VehicleCustomization(type)
        sim.vehicleType = type
        sim.customization = c
        sim.vehicle = sim.vehicle.copy(
            maxFuel = type.fuelCapacity,
            fuel = c.fuel.coerceIn(0f, type.fuelCapacity),
            condition = c.condition
        )
    }

    fun updatePaint(paintHex: Long) {
        val type = _selectedVehicle.value
        val next = (_customizations.value[type] ?: VehicleCustomization(type)).copy(paintHex = paintHex)
        saveCustomization(next)
    }

    fun toggleSpoiler() {
        val type = _selectedVehicle.value
        val cur = _customizations.value[type] ?: VehicleCustomization(type)
        saveCustomization(cur.copy(spoilerEnabled = !cur.spoilerEnabled))
    }

    fun upgradeEngine() {
        val type = _selectedVehicle.value
        val cur = _customizations.value[type] ?: VehicleCustomization(type)
        val nextLvl = if (cur.engineLevel >= 3) 1 else cur.engineLevel + 1
        saveCustomization(cur.copy(engineLevel = nextLvl))
    }

    fun upgradeTires() {
        val type = _selectedVehicle.value
        val cur = _customizations.value[type] ?: VehicleCustomization(type)
        val nextLvl = if (cur.tireLevel >= 3) 1 else cur.tireLevel + 1
        saveCustomization(cur.copy(tireLevel = nextLvl))
    }

    fun repairAndRefuel() {
        sim.refuelAndRepair()
        val type = _selectedVehicle.value
        val cur = _customizations.value[type] ?: VehicleCustomization(type)
        saveCustomization(cur.copy(fuel = type.fuelCapacity, condition = 100f))
    }

    private fun saveCustomization(next: VehicleCustomization) {
        _customizations.value = _customizations.value + (next.vehicleType to next)
        sim.customization = next
        viewModelScope.launch { repository.saveVehicle(next) }
    }

    // --- Controls & Actions ---

    fun updateInput(update: (InputState) -> InputState) {
        currentInput = update(currentInput)
        sim.input = currentInput
    }

    fun cycleCamera() {
        val modes = CameraMode.entries
        val next = modes[(modes.indexOf(_cameraMode.value) + 1) % modes.size]
        _cameraMode.value = next
        renderer.cameraMode = next
        sim.pushToast("Camera: ${next.title}")
    }

    fun toggleExitEnterVehicle() {
        sim.toggleExitEnterVehicle()
    }

    fun resetVehicle() {
        sim.resetVehicleToRoad()
    }

    fun togglePause() {
        val next = !_paused.value
        _paused.value = next
        renderer.paused = next
    }

    fun setWeather(weather: WeatherType) {
        _weather.value = weather
        sim.weather = weather
        sim.pushToast("Weather: ${weather.title}")
    }

    fun setTimeOfDay(hours: Float) {
        val clamped = hours.coerceIn(0f, 23.9f)
        sim.timeOfDayHours = clamped
        _settings.value = _settings.value.copy(fixedTimeHours = clamped, autoDayNightCycle = false)
        sim.autoDayNight = false
        persistSettings()
    }

    fun updateSettings(transform: (GameSettings) -> GameSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        renderer.quality = next.graphicsQuality
        audio.enabled = next.audioEnabled
        sim.autoDayNight = next.autoDayNightCycle
        persistSettings()
    }

    private fun persistSettings() {
        viewModelScope.launch { repository.saveSettings(_settings.value, _selectedVehicle.value) }
    }

    fun toggleChat() {
        val next = !_chatOpen.value
        _chatOpen.value = next
        if (next) _unreadChat.value = 0
    }

    fun rotateGarage(deltaX: Float) {
        renderer.garageYawOffset += deltaX * 0.008f
    }

    // --- Multiplayer & Convoy ---

    fun onAuthUpdated() {
        _currentUser.value = Firebase.auth.currentUser
        if (_currentUser.value != null) {
            startObservingPublicConvoys()
        }
    }

    private fun startObservingPublicConvoys() {
        lobbyJob?.cancel()
        if (_currentUser.value == null) return
        lobbyJob = viewModelScope.launch {
            firestoreTransport.observePublicConvoys()
                .catch { _multiplayerStatus.value = "Unable to refresh convoy list." }
                .collect { rooms -> _publicConvoys.value = rooms }
        }
    }

    fun createConvoy(name: String, publicRoom: Boolean) {
        if (_settings.value.transportType == MultiplayerTransportType.WEBSOCKET) {
            connectWebSocketRoom("WS${(1000..9999).random()}", name)
            return
        }
        if (_currentUser.value == null) {
            _multiplayerStatus.value = "Sign in with Google to host a cloud convoy."
            return
        }
        viewModelScope.launch {
            _multiplayerStatus.value = "Creating convoy..."
            val city = _selectedCity.value
            val result = firestoreTransport.createConvoy(
                name = name,
                biome = _selectedBiome.value,
                mode = _selectedMode.value,
                cityName = if (_selectedBiome.value == BiomeType.REAL_WORLD_MAPS) city.name else "",
                targetLat = city.lat,
                targetLng = city.lng,
                publicRoom = publicRoom
            )
            result.onSuccess { room ->
                _multiplayerStatus.value = "Convoy ${room.roomCode} ready"
                attachToConvoy(room)
                startDriving(
                    biome = enumValues<BiomeType>().firstOrNull { it.name == room.biomeId } ?: BiomeType.COASTAL,
                    mode = enumValues<GameMode>().firstOrNull { it.name == room.modeId } ?: GameMode.FREE_ROAM
                )
            }.onFailure { err ->
                _multiplayerStatus.value = err.localizedMessage ?: "Failed to create convoy"
            }
        }
    }

    fun joinConvoy(code: String) {
        if (_settings.value.transportType == MultiplayerTransportType.WEBSOCKET) {
            connectWebSocketRoom(code.ifBlank { "LAN1" }, "WebSocket Convoy")
            return
        }
        if (_currentUser.value == null) {
            _multiplayerStatus.value = "Sign in with Google to join a cloud convoy."
            return
        }
        viewModelScope.launch {
            _multiplayerStatus.value = "Joining convoy..."
            firestoreTransport.joinConvoy(code)
                .onSuccess { room ->
                    _multiplayerStatus.value = "Joined ${room.roomCode}"
                    attachToConvoy(room)
                    val biome = enumValues<BiomeType>().firstOrNull { it.name == room.biomeId } ?: BiomeType.COASTAL
                    val mode = enumValues<GameMode>().firstOrNull { it.name == room.modeId } ?: GameMode.FREE_ROAM
                    startDriving(biome, mode)
                }
                .onFailure { err ->
                    _multiplayerStatus.value = err.localizedMessage ?: "Could not join convoy"
                }
        }
    }

    private fun connectWebSocketRoom(roomCode: String, roomName: String) {
        val url = _settings.value.webSocketUrl.trim()
        if (url.isBlank()) {
            _multiplayerStatus.value = "Enter a ws:// or wss:// server URL in Settings or below."
            return
        }
        val uid = localUid()
        val room = ConvoyRoom(
            id = roomCode,
            roomCode = roomCode,
            name = roomName,
            hostUid = uid,
            biomeId = _selectedBiome.value.name,
            modeId = _selectedMode.value.name,
            memberUids = listOf(uid)
        )
        _activeConvoy.value = room
        wsClient.connect(url, roomCode, uid, _settings.value.driverName)
        startPresenceSyncLoop(room)
        startDriving(_selectedBiome.value, _selectedMode.value)
    }

    private fun attachToConvoy(room: ConvoyRoom) {
        _activeConvoy.value = room
        firstPresenceWrite = true
        sim.convoyWaypoint = WorldPoint(room.waypointX.toFloat(), room.waypointZ.toFloat())

        convoyRoomJob?.cancel()
        convoyPlayersJob?.cancel()
        convoyChatJob?.cancel()

        convoyRoomJob = viewModelScope.launch {
            firestoreTransport.observeConvoy(room.roomCode)
                .catch { e -> if (e is CancellationException) throw e }
                .collect { updated ->
                    if (updated != null) {
                        _activeConvoy.value = updated
                        sim.convoyWaypoint = WorldPoint(updated.waypointX.toFloat(), updated.waypointZ.toFloat())
                    }
                }
        }
        convoyPlayersJob = viewModelScope.launch {
            firestoreTransport.observePlayers(room.roomCode)
                .catch { e -> if (e is CancellationException) throw e }
                .collect { list ->
                    _remotePlayers.value = list
                    sim.updateRemoteTargets(list, _currentUser.value?.uid)
                }
        }
        convoyChatJob = viewModelScope.launch {
            firestoreTransport.observeMessages(room.roomCode)
                .catch { e -> if (e is CancellationException) throw e }
                .collect { list ->
                    val prev = _chatMessages.value.size
                    _chatMessages.value = list
                    if (!_chatOpen.value && list.size > prev) {
                        _unreadChat.value += (list.size - prev)
                    }
                }
        }

        startPresenceSyncLoop(room)
        viewModelScope.launch {
            firestoreTransport.sendMessage(
                room = room,
                senderName = _settings.value.driverName,
                text = "${_settings.value.driverName} joined the convoy.",
                messageType = MessageType.SYSTEM
            )
        }
    }

    private fun startPresenceSyncLoop(initialRoom: ConvoyRoom) {
        presenceSyncJob?.cancel()
        presenceSyncJob = viewModelScope.launch {
            while (isActive && _activeConvoy.value != null) {
                val room = _activeConvoy.value ?: initialRoom
                val v = sim.vehicle
                val isWalker = sim.walker.active
                val px = if (isWalker) sim.walker.x else v.x
                val py = if (isWalker) sim.walker.y else v.y
                val pz = if (isWalker) sim.walker.z else v.z
                val yaw = if (isWalker) sim.walker.yaw else v.yaw

                if (_settings.value.transportType == MultiplayerTransportType.WEBSOCKET) {
                    wsClient.sendPose(
                        roomId = room.roomCode,
                        uid = localUid(),
                        displayName = _settings.value.driverName,
                        vehicleType = _selectedVehicle.value,
                        paintHex = sim.customization.paintHex,
                        posX = px, posY = py, posZ = pz,
                        lat = v.lat, lng = v.lng,
                        yaw = yaw, pitch = v.pitch, roll = v.roll,
                        speedKmh = v.speedKmh,
                        headlightsOn = sim.isHeadlightsOn(),
                        onFoot = isWalker,
                        hornPulseAt = sim.localHornPulseAt
                    )
                    delay(120)
                } else if (_currentUser.value != null) {
                    val res = firestoreTransport.publishPresence(
                        room = room,
                        displayName = _settings.value.driverName,
                        vehicleType = _selectedVehicle.value,
                        paintHex = sim.customization.paintHex,
                        posX = px, posY = py, posZ = pz,
                        lat = v.lat, lng = v.lng,
                        yaw = yaw, pitch = v.pitch, roll = v.roll,
                        speedKmh = v.speedKmh,
                        headlightsOn = sim.isHeadlightsOn(),
                        onFoot = isWalker,
                        hornPulseAt = sim.localHornPulseAt,
                        firstWrite = firstPresenceWrite
                    )
                    if (res.isSuccess) firstPresenceWrite = false
                    delay(280)
                } else {
                    delay(500)
                }
            }
        }
    }

    fun sendChat(text: String, type: MessageType = MessageType.CHAT) {
        val room = _activeConvoy.value ?: return
        val clean = text.trim().take(240)
        if (clean.isEmpty()) return
        if (_settings.value.transportType == MultiplayerTransportType.WEBSOCKET) {
            wsClient.sendChat(room.roomCode, localUid(), _settings.value.driverName, clean, type)
            return
        }
        viewModelScope.launch {
            firestoreTransport.sendMessage(room, _settings.value.driverName, clean, type)
                .onFailure { sim.pushToast("Chat failed to send") }
        }
    }

    fun leaveConvoy() {
        val room = _activeConvoy.value ?: return
        stopMultiplayerListeners()
        if (_settings.value.transportType == MultiplayerTransportType.WEBSOCKET) {
            wsClient.disconnect()
        } else if (_currentUser.value != null) {
            viewModelScope.launch { firestoreTransport.leaveConvoy(room) }
        }
        _activeConvoy.value = null
        _remotePlayers.value = emptyList()
        _chatMessages.value = emptyList()
        sim.updateRemoteTargets(emptyList(), null)
        sim.convoyWaypoint = null
        sim.pushToast("Left convoy")
    }

    suspend fun cleanupBeforeSignOut() {
        val room = _activeConvoy.value
        stopMultiplayerListeners()
        wsClient.disconnect()
        if (room != null && _currentUser.value != null) {
            runCatching { firestoreTransport.leaveConvoy(room) }
        }
        _activeConvoy.value = null
        _publicConvoys.value = emptyList()
        _remotePlayers.value = emptyList()
        _chatMessages.value = emptyList()
    }

    private fun stopMultiplayerListeners() {
        lobbyJob?.cancel()
        convoyRoomJob?.cancel()
        convoyPlayersJob?.cancel()
        convoyChatJob?.cancel()
        presenceSyncJob?.cancel()
    }

    override fun onCleared() {
        super.onCleared()
        Firebase.auth.removeAuthStateListener(authListener)
        stopMultiplayerListeners()
        mapsStepJob?.cancel()
        wsClient.disconnect()
        genieClient.stopSession()
        audio.release()
    }
}
