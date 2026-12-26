package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AppScreen {
    MENU,
    GARAGE,
    WORLD_SELECT,
    MULTIPLAYER_LOBBY,
    SETTINGS,
    DRIVING,
    MAPS_DRIVE,
    AI_WORLD_STUDIO
}

enum class BiomeType(
    val title: String,
    val subtitle: String,
    val hasOcean: Boolean,
    val defaultLat: Double,
    val defaultLng: Double,
    val baseGrip: Float,
    val treeDensity: Float,
    val buildingDensity: Float,
    val terrainScale: Float
) {
    COASTAL(
        title = "Coastal Highway",
        subtitle = "Cliffside sea bends & golden ocean mist",
        hasOcean = true,
        defaultLat = 36.2704,
        defaultLng = -121.8081,
        baseGrip = 1.0f,
        treeDensity = 0.6f,
        buildingDensity = 0.25f,
        terrainScale = 1.0f
    ),
    CITY(
        title = "Modern City",
        subtitle = "Living skyline boulevards & traffic",
        hasOcean = true,
        defaultLat = 25.7617,
        defaultLng = -80.1918,
        baseGrip = 1.05f,
        treeDensity = 0.35f,
        buildingDensity = 1.0f,
        terrainScale = 0.25f
    ),
    TROPICAL(
        title = "Tropical Island",
        subtitle = "Palm lagoons, bridges & coastal villages",
        hasOcean = true,
        defaultLat = 21.3069,
        defaultLng = -157.8583,
        baseGrip = 0.96f,
        treeDensity = 0.85f,
        buildingDensity = 0.22f,
        terrainScale = 0.7f
    ),
    MOUNTAIN(
        title = "Alpine Mountains",
        subtitle = "High-altitude switchbacks & tunnels",
        hasOcean = false,
        defaultLat = 46.5197,
        defaultLng = 11.3568,
        baseGrip = 0.92f,
        treeDensity = 0.8f,
        buildingDensity = 0.12f,
        terrainScale = 2.0f
    ),
    FOREST(
        title = "Forest Countryside",
        subtitle = "Quiet woodland roads & stone villages",
        hasOcean = false,
        defaultLat = 44.0582,
        defaultLng = -121.3153,
        baseGrip = 0.95f,
        treeDensity = 1.0f,
        buildingDensity = 0.2f,
        terrainScale = 0.85f
    ),
    DESERT(
        title = "Desert Dunes",
        subtitle = "Red rock canyons & open off-road trails",
        hasOcean = false,
        defaultLat = 36.9980,
        defaultLng = -110.0985,
        baseGrip = 0.82f,
        treeDensity = 0.12f,
        buildingDensity = 0.08f,
        terrainScale = 1.15f
    ),
    REAL_WORLD_MAPS(
        title = "Google Maps World",
        subtitle = "Live real-world streets & 3D city driving",
        hasOcean = false,
        defaultLat = 37.7749,
        defaultLng = -122.4194,
        baseGrip = 1.0f,
        treeDensity = 0.3f,
        buildingDensity = 0.85f,
        terrainScale = 0.2f
    )
}

enum class GameMode(
    val title: String,
    val description: String,
    val preferredBiome: BiomeType,
    val usesCheckpoints: Boolean,
    val timed: Boolean
) {
    FREE_ROAM("Free Roam", "Open driving, walk mode, traffic & discovery", BiomeType.COASTAL, false, false),
    ENDLESS_DRIVE("Endless Drive", "Peaceful procedural highway past the horizon", BiomeType.COASTAL, false, false),
    CITY_DRIVING("City Driving", "Dense skyline grid, traffic & street life", BiomeType.CITY, false, false),
    MOUNTAIN_DRIVING("Mountain Driving", "Steep winding passes, tunnels & bridges", BiomeType.MOUNTAIN, true, false),
    OFF_ROAD("Off-Road Explore", "Sand dunes, gravel grip & suspension trails", BiomeType.DESERT, false, false),
    ROAD_TRIP("Road Trip", "Follow golden beacons & fuel stations", BiomeType.FOREST, true, false),
    TIME_TRIAL("Time Trial", "Beat the clock across checkpoint gates", BiomeType.COASTAL, true, true)
}

enum class WeatherType(
    val title: String,
    val gripMultiplier: Float,
    val fogDensity: Float,
    val visibilityFactor: Float,
    val precipitationIntensity: Float
) {
    SUNNY("Sunny", 1.0f, 0.0022f, 1.0f, 0.0f),
    CLOUDY("Cloudy", 0.96f, 0.0034f, 0.88f, 0.0f),
    FOG("Fog", 0.90f, 0.0095f, 0.45f, 0.0f),
    RAIN("Rain", 0.78f, 0.0052f, 0.72f, 0.75f),
    THUNDERSTORM("Storm", 0.68f, 0.0068f, 0.55f, 1.0f),
    SNOW("Snow", 0.62f, 0.0060f, 0.62f, 0.85f)
}

enum class CameraMode(val title: String) {
    CHASE("Chase"),
    COCKPIT("Cockpit"),
    HOOD("Hood")
}

enum class GraphicsQuality(
    val title: String,
    val drawDistance: Float,
    val propCount: Int,
    val particleCount: Int,
    val terrainSegments: Int
) {
    LOW("Low", 160f, 48, 80, 26),
    MEDIUM("Medium", 220f, 80, 140, 34),
    HIGH("High", 280f, 115, 220, 42),
    ULTRA("Ultra", 340f, 150, 320, 50)
}

enum class SteeringMode(val title: String) {
    BUTTONS("Buttons"),
    SLIDER("Wheel")
}

enum class MultiplayerTransportType(val title: String, val subtitle: String) {
    FIRESTORE("Cloud Live Sync", "Instant global convoys via Firebase"),
    WEBSOCKET("WebSocket Relay", "Connect to LAN or custom ws:// server")
}

enum class MessageType {
    CHAT,
    PING_REGROUP,
    PING_FUEL,
    PING_RACE,
    SYSTEM
}

enum class VehicleType(
    val title: String,
    val category: String,
    val topSpeedKmh: Float,
    val accelForce: Float,
    val brakeForce: Float,
    val handling: Float,
    val suspensionStiffness: Float,
    val fuelCapacity: Float,
    val fuelBurnRate: Float,
    val length: Float,
    val width: Float,
    val bodyHeight: Float,
    val cabinHeight: Float,
    val clearance: Float,
    val wheelRadius: Float,
    val defaultPaintHex: Long,
    val hasSpoiler: Boolean = false,
    val isTruckBed: Boolean = false,
    val hasRoofRack: Boolean = false
) {
    SPORTS_CAR(
        title = "Apex GT-R",
        category = "Sports Car",
        topSpeedKmh = 278f,
        accelForce = 18.5f,
        brakeForce = 26f,
        handling = 1.05f,
        suspensionStiffness = 1.15f,
        fuelCapacity = 65f,
        fuelBurnRate = 0.0085f,
        length = 4.45f,
        width = 1.92f,
        bodyHeight = 0.62f,
        cabinHeight = 0.48f,
        clearance = 0.20f,
        wheelRadius = 0.34f,
        defaultPaintHex = 0xFFF5A623L,
        hasSpoiler = true
    ),
    SUPERCAR(
        title = "Solstice V12",
        category = "Supercar",
        topSpeedKmh = 342f,
        accelForce = 23.8f,
        brakeForce = 31f,
        handling = 1.22f,
        suspensionStiffness = 1.35f,
        fuelCapacity = 72f,
        fuelBurnRate = 0.0115f,
        length = 4.58f,
        width = 2.06f,
        bodyHeight = 0.52f,
        cabinHeight = 0.40f,
        clearance = 0.16f,
        wheelRadius = 0.35f,
        defaultPaintHex = 0xFFE63946L,
        hasSpoiler = true
    ),
    SUV(
        title = "Meridian LX",
        category = "SUV",
        topSpeedKmh = 212f,
        accelForce = 13.8f,
        brakeForce = 21f,
        handling = 0.86f,
        suspensionStiffness = 0.78f,
        fuelCapacity = 90f,
        fuelBurnRate = 0.0095f,
        length = 4.92f,
        width = 2.08f,
        bodyHeight = 0.96f,
        cabinHeight = 0.74f,
        clearance = 0.34f,
        wheelRadius = 0.42f,
        defaultPaintHex = 0xFF2EC4B6L,
        hasRoofRack = true
    ),
    PICKUP(
        title = "Ridge Hauler",
        category = "Pickup Truck",
        topSpeedKmh = 198f,
        accelForce = 12.9f,
        brakeForce = 20f,
        handling = 0.80f,
        suspensionStiffness = 0.72f,
        fuelCapacity = 105f,
        fuelBurnRate = 0.0108f,
        length = 5.35f,
        width = 2.12f,
        bodyHeight = 0.92f,
        cabinHeight = 0.72f,
        clearance = 0.38f,
        wheelRadius = 0.45f,
        defaultPaintHex = 0xFF3A86FFL,
        isTruckBed = true
    ),
    OFF_ROAD_4X4(
        title = "Dune Nomad",
        category = "Off-Road 4x4",
        topSpeedKmh = 186f,
        accelForce = 15.2f,
        brakeForce = 22f,
        handling = 0.94f,
        suspensionStiffness = 0.62f,
        fuelCapacity = 95f,
        fuelBurnRate = 0.0102f,
        length = 4.65f,
        width = 2.10f,
        bodyHeight = 0.98f,
        cabinHeight = 0.76f,
        clearance = 0.44f,
        wheelRadius = 0.48f,
        defaultPaintHex = 0xFF4F772DL,
        hasRoofRack = true
    ),
    LUXURY_SEDAN(
        title = "Aurelia S8",
        category = "Luxury Sedan",
        topSpeedKmh = 258f,
        accelForce = 16.4f,
        brakeForce = 25f,
        handling = 0.96f,
        suspensionStiffness = 0.92f,
        fuelCapacity = 82f,
        fuelBurnRate = 0.0082f,
        length = 5.08f,
        width = 1.98f,
        bodyHeight = 0.72f,
        cabinHeight = 0.56f,
        clearance = 0.22f,
        wheelRadius = 0.36f,
        defaultPaintHex = 0xFFE5E7EBL
    )
}

data class PaintSwatch(val name: String, val argb: Long)

val GARAGE_PAINTS = listOf(
    PaintSwatch("Solar Amber", 0xFFF5A623L),
    PaintSwatch("Sunset Rosso", 0xFFE63946L),
    PaintSwatch("Coastal Teal", 0xFF2EC4B6L),
    PaintSwatch("Pacific Blue", 0xFF3A86FFL),
    PaintSwatch("Alpine Silver", 0xFFE5E7EBL),
    PaintSwatch("Obsidian Matte", 0xFF1F2937L),
    PaintSwatch("Sahara Gold", 0xFFD4A373L),
    PaintSwatch("Forest Pine", 0xFF4F772DL)
)

data class CityPreset(
    val id: String,
    val name: String,
    val country: String,
    val lat: Double,
    val lng: Double,
    val visualBiome: BiomeType
)

val CITY_PRESETS = listOf(
    CityPreset("sf", "San Francisco", "USA", 37.7749, -122.4194, BiomeType.COASTAL),
    CityPreset("miami", "Miami Beach", "USA", 25.7907, -80.1300, BiomeType.CITY),
    CityPreset("tokyo", "Tokyo Shibuya", "Japan", 35.6595, 139.7005, BiomeType.CITY),
    CityPreset("monaco", "Monte Carlo", "Monaco", 43.7384, 7.4246, BiomeType.COASTAL),
    CityPreset("alps", "Stelvio Pass", "Italy", 46.5286, 10.4530, BiomeType.MOUNTAIN),
    CityPreset("honolulu", "Honolulu Coast", "USA", 21.2766, -157.8278, BiomeType.TROPICAL)
)

data class InputState(
    val throttle: Float = 0f,
    val brake: Float = 0f,
    val steer: Float = 0f,
    val handbrake: Boolean = false,
    val horn: Boolean = false
)

data class RoadSample(
    val s: Float,
    val x: Float,
    val z: Float,
    val y: Float,
    val tangentX: Float,
    val tangentZ: Float,
    val halfWidth: Float,
    val isBridge: Boolean = false,
    val isTunnel: Boolean = false
)

data class WorldPoint(val x: Float, val z: Float)

data class Landmark(
    val id: String,
    val name: String,
    val biome: BiomeType,
    val x: Float,
    val y: Float,
    val z: Float
)

data class ServiceStation(
    val id: String,
    val isGarage: Boolean,
    val label: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val radius: Float = 11f
)

data class Checkpoint(
    val index: Int,
    val x: Float,
    val y: Float,
    val z: Float,
    val radius: Float = 14f
)

data class VehicleState(
    val x: Float = 0f,
    val y: Float = 0.25f,
    val z: Float = 0f,
    val yaw: Float = 0f,
    val pitch: Float = 0f,
    val roll: Float = 0f,
    val vx: Float = 0f,
    val vz: Float = 0f,
    val speedMs: Float = 0f,
    val speedKmh: Float = 0f,
    val steerAngle: Float = 0f,
    val wheelSpin: Float = 0f,
    val rpm: Float = 900f,
    val gear: Int = 1,
    val fuel: Float = 65f,
    val maxFuel: Float = 65f,
    val condition: Float = 100f,
    val drifting: Boolean = false,
    val grounded: Boolean = true,
    val suspensionOffset: Float = 0f,
    val odometerKm: Float = 0f,
    val lat: Double = 36.2704,
    val lng: Double = -121.8081
)

data class WalkerState(
    val active: Boolean = false,
    val x: Float = 0f,
    val y: Float = 0f,
    val z: Float = 0f,
    val yaw: Float = 0f,
    val walkPhase: Float = 0f,
    val canEnterCar: Boolean = true
)

data class TrafficCar(
    val id: Int,
    val s: Float,
    val laneOffset: Float,
    val speedMs: Float,
    val x: Float,
    val y: Float,
    val z: Float,
    val yaw: Float,
    val paintHex: Long,
    val length: Float,
    val width: Float,
    val height: Float
)

data class PedestrianEntity(
    val id: Int,
    val s: Float,
    val sideOffset: Float,
    val walkSpeed: Float,
    val x: Float,
    val y: Float,
    val z: Float,
    val colorHex: Long
)

data class RemotePlayerRenderState(
    val userId: String,
    val displayName: String,
    val vehicleType: VehicleType,
    val paintHex: Long,
    val x: Float,
    val y: Float,
    val z: Float,
    val lat: Double,
    val lng: Double,
    val yaw: Float,
    val pitch: Float,
    val roll: Float,
    val speedKmh: Float,
    val headlightsOn: Boolean,
    val onFoot: Boolean,
    val hornPulseActive: Boolean,
    val distanceMeters: Float
)

data class MiniMapMarker(
    val x: Float,
    val z: Float,
    val label: String,
    val kind: MarkerKind
)

enum class MarkerKind {
    TRAFFIC, REMOTE_PLAYER, GAS, GARAGE, LANDMARK, CHECKPOINT, WAYPOINT, PLAYER_CAR
}

data class GameHudSnapshot(
    val speedKmh: Float = 0f,
    val rpm: Float = 900f,
    val maxRpm: Float = 7500f,
    val gear: Int = 1,
    val fuel: Float = 65f,
    val maxFuel: Float = 65f,
    val condition: Float = 100f,
    val drifting: Boolean = false,
    val onFoot: Boolean = false,
    val canEnterCar: Boolean = false,
    val nearServiceLabel: String? = null,
    val activeCheckpointIndex: Int = 0,
    val totalCheckpoints: Int = 0,
    val timerSeconds: Float = 0f,
    val bestTimeSeconds: Float? = null,
    val distanceKm: Float = 0f,
    val discoveredCount: Int = 0,
    val timeOfDayHours: Float = 17.5f,
    val weather: WeatherType = WeatherType.SUNNY,
    val headlightsOn: Boolean = false,
    val playerX: Float = 0f,
    val playerZ: Float = 0f,
    val playerYaw: Float = 0f,
    val playerLat: Double = 36.2704,
    val playerLng: Double = -121.8081,
    val roadTrail: List<WorldPoint> = emptyList(),
    val markers: List<MiniMapMarker> = emptyList(),
    val convoyLeaderDistanceM: Float? = null,
    val convoyLeaderBearingDeg: Float? = null,
    val toastMessage: String? = null,
    val toastId: Long = 0L
)

// --- Firestore & Multiplayer Models ---

@Keep
@IgnoreExtraProperties
data class ConvoyRoom(
    @DocumentId val id: String = "",
    val roomCode: String = "",
    val name: String = "",
    val hostUid: String = "",
    val biomeId: String = BiomeType.COASTAL.name,
    val modeId: String = GameMode.FREE_ROAM.name,
    val cityName: String = "",
    val targetLat: Double = 36.2704,
    val targetLng: Double = -121.8081,
    val waypointX: Double = 0.0,
    val waypointZ: Double = 0.0,
    val memberUids: List<String> = emptyList(),
    val maxPlayers: Int = 8,
    val publicRoom: Boolean = true,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlayerPresence(
    @DocumentId val id: String = "",
    val userId: String = "",
    val roomId: String = "",
    val displayName: String = "Driver",
    val vehicleId: String = VehicleType.SPORTS_CAR.name,
    val paintHex: Long = 0xFFF5A623L,
    val posX: Double = 0.0,
    val posY: Double = 0.0,
    val posZ: Double = 0.0,
    val lat: Double = 36.2704,
    val lng: Double = -121.8081,
    val yaw: Double = 0.0,
    val pitch: Double = 0.0,
    val roll: Double = 0.0,
    val speedKmh: Double = 0.0,
    val headlightsOn: Boolean = false,
    val onFoot: Boolean = false,
    val hornPulseAt: Long = 0L,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val userId: String = "",
    val senderName: String = "Driver",
    val text: String = "",
    val messageType: String = MessageType.CHAT.name,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class VehicleCustomization(
    val vehicleType: VehicleType,
    val paintHex: Long = vehicleType.defaultPaintHex,
    val spoilerEnabled: Boolean = vehicleType.hasSpoiler,
    val engineLevel: Int = 1,
    val tireLevel: Int = 1,
    val fuel: Float = vehicleType.fuelCapacity,
    val condition: Float = 100f
)

data class GameSettings(
    val graphicsQuality: GraphicsQuality = GraphicsQuality.MEDIUM,
    val steeringMode: SteeringMode = SteeringMode.BUTTONS,
    val useMph: Boolean = false,
    val audioEnabled: Boolean = true,
    val autoDayNightCycle: Boolean = true,
    val fixedTimeHours: Float = 17.5f,
    val preferredCamera: CameraMode = CameraMode.CHASE,
    val transportType: MultiplayerTransportType = MultiplayerTransportType.FIRESTORE,
    val webSocketUrl: String = "",
    val genieRelayUrl: String = "",
    val driverName: String = "Horizon Driver"
)
