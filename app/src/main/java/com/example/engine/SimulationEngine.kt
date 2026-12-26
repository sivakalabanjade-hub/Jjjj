package com.example.engine

import com.example.data.BiomeType
import com.example.data.Checkpoint
import com.example.data.GameHudSnapshot
import com.example.data.GameMode
import com.example.data.InputState
import com.example.data.Landmark
import com.example.data.MarkerKind
import com.example.data.MiniMapMarker
import com.example.data.PedestrianEntity
import com.example.data.PlayerPresence
import com.example.data.RemotePlayerRenderState
import com.example.data.ServiceStation
import com.example.data.TrafficCar
import com.example.data.VehicleCustomization
import com.example.data.VehicleState
import com.example.data.VehicleType
import com.example.data.WalkerState
import com.example.data.WeatherType
import com.example.data.WorldPoint
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * Fixed-timestep physics & living-world simulation engine.
 * Handles vehicle weight/suspension/drift/gears/fuel/damage, walk mode, AI traffic,
 * pedestrians, checkpoints, landmarks, dynamic weather, day/night cycle, and smooth
 * dead-reckoning interpolation for remote multiplayer players.
 */
class SimulationEngine(val world: WorldGenerator = WorldGenerator()) {
    @Volatile var biome: BiomeType = BiomeType.COASTAL
    @Volatile var mode: GameMode = GameMode.FREE_ROAM
    @Volatile var weather: WeatherType = WeatherType.SUNNY
    @Volatile var timeOfDayHours: Float = 17.4f // Golden hour default
    @Volatile var autoDayNight: Boolean = true
    @Volatile var lightningFlash: Float = 0f

    @Volatile var vehicleType: VehicleType = VehicleType.SPORTS_CAR
    @Volatile var customization: VehicleCustomization = VehicleCustomization(VehicleType.SPORTS_CAR)

    @Volatile var vehicle: VehicleState = VehicleState()
    @Volatile var walker: WalkerState = WalkerState()
    @Volatile var input: InputState = InputState()

    @Volatile var traffic: List<TrafficCar> = emptyList()
    @Volatile var pedestrians: List<PedestrianEntity> = emptyList()
    @Volatile var stations: List<ServiceStation> = emptyList()
    @Volatile var landmarks: List<Landmark> = emptyList()
    @Volatile var checkpoints: List<Checkpoint> = emptyList()
    @Volatile var discoveredIds: Set<String> = emptySet()
    @Volatile var remotePlayers: List<RemotePlayerRenderState> = emptyList()
    @Volatile var convoyWaypoint: WorldPoint? = null
    @Volatile var localHornPulseAt: Long = 0L

    private var remoteTargets: Map<String, PlayerPresence> = emptyMap()
    private val smoothedRemotes = HashMap<String, RemotePlayerRenderState>()

    var activeCheckpointIdx = 0
    var timerSeconds = 0f
    var bestTimeSeconds: Float? = null
    var lastToast: String? = null
    var toastId = 0L
    var toastTimer = 0f
    private var thunderCooldown = 8f
    private var lastStationBucket = Int.MIN_VALUE
    private var originLat = biome.defaultLat
    private var originLng = biome.defaultLng

    var onLandmarkDiscovered: ((Landmark) -> Unit)? = null
    var onTimeTrialFinished: ((Float) -> Unit)? = null
    var onVehicleStateSave: ((VehicleCustomization) -> Unit)? = null
    private var saveTimer = 0f
    private var hudTimer = 0f

    private val trafficPalette = listOf(
        0xFFE2E8F0L, 0xFF334155L, 0xFF2563EBL, 0xFFDC2626L, 0xFF0F766EL, 0xFFD97706L, 0xFF64748BL
    )
    private val pedPalette = listOf(0xFFF59E0BL, 0xFF38BDF8L, 0xFFEF4444L, 0xFF10B981L, 0xFFF4F1EAL)

    fun configureSession(
        biome: BiomeType,
        mode: GameMode,
        vehicleType: VehicleType,
        customization: VehicleCustomization,
        discovered: Set<String>,
        bestTime: Float?,
        originLat: Double = biome.defaultLat,
        originLng: Double = biome.defaultLng,
        customRoad: List<WorldPoint> = emptyList()
    ) {
        this.biome = biome
        this.mode = mode
        this.vehicleType = vehicleType
        this.customization = customization
        this.discoveredIds = discovered
        this.bestTimeSeconds = bestTime
        this.originLat = originLat
        this.originLng = originLng

        world.configure(biome, customRoad)
        val spawn = world.sampleRoad(0f)
        val initialYaw = atan2(-spawn.tangentX, -spawn.tangentZ)
        vehicle = VehicleState(
            x = spawn.x,
            y = spawn.y + vehicleType.clearance,
            z = spawn.z,
            yaw = initialYaw,
            fuel = customization.fuel.coerceIn(10f, vehicleType.fuelCapacity),
            maxFuel = vehicleType.fuelCapacity,
            condition = customization.condition.coerceIn(20f, 100f),
            lat = originLat,
            lng = originLng
        )
        walker = WalkerState(active = false, x = spawn.x + 2.6f, y = spawn.y, z = spawn.z)
        activeCheckpointIdx = 0
        timerSeconds = 0f
        lastStationBucket = Int.MIN_VALUE

        landmarks = world.generateLandmarks(biome)
        checkpoints = if (mode.usesCheckpoints) world.generateCheckpoints(8, if (mode == GameMode.TIME_TRIAL) 185f else 240f) else emptyList()
        stations = world.generateStationsAround(0f)
        spawnTraffic()
        spawnPedestrians()
        if (mode.usesCheckpoints) {
            pushToast("${mode.title}: ${checkpoints.size} gates ahead")
        }
    }

    fun updateRemoteTargets(players: List<PlayerPresence>, localUid: String?) {
        remoteTargets = players.filter { it.userId != localUid && it.userId.isNotBlank() }.associateBy { it.userId }
        // Remove disconnected
        smoothedRemotes.keys.retainAll(remoteTargets.keys)
    }

    private fun spawnTraffic() {
        val count = when (biome) {
            BiomeType.CITY, BiomeType.REAL_WORLD_MAPS -> 14
            BiomeType.DESERT -> 5
            else -> 9
        }
        val list = ArrayList<TrafficCar>(count)
        for (i in 0 until count) {
            val s = 35f + i * 38f
            val lane = if (i % 2 == 0) 3.1f else -3.1f
            val speed = if (lane > 0) 11f + (i % 4) * 2.5f else -(10f + (i % 3) * 2.8f)
            val road = world.sampleRoad(s)
            val yaw = atan2(-road.tangentX, -road.tangentZ) + if (speed < 0) PI.toFloat() else 0f
            list.add(
                TrafficCar(
                    id = i,
                    s = s,
                    laneOffset = lane,
                    speedMs = speed,
                    x = road.x + lane,
                    y = road.y,
                    z = road.z,
                    yaw = yaw,
                    paintHex = trafficPalette[i % trafficPalette.size],
                    length = 4.2f + (i % 3) * 0.55f,
                    width = 1.85f + (i % 2) * 0.15f,
                    height = 1.35f + (i % 3) * 0.22f
                )
            )
        }
        traffic = list
    }

    private fun spawnPedestrians() {
        val count = when (biome) {
            BiomeType.CITY, BiomeType.REAL_WORLD_MAPS -> 14
            BiomeType.COASTAL, BiomeType.TROPICAL -> 6
            else -> 3
        }
        val list = ArrayList<PedestrianEntity>(count)
        for (i in 0 until count) {
            val s = 20f + i * 24f
            val side = (if (i % 2 == 0) 1f else -1f) * (world.roadHalfWidth() + 2.2f)
            val road = world.sampleRoad(s)
            list.add(
                PedestrianEntity(
                    id = i,
                    s = s,
                    sideOffset = side,
                    walkSpeed = if (i % 3 == 0) -1.3f else 1.25f,
                    x = road.x + side,
                    y = world.terrainHeight(road.x + side, road.z),
                    z = road.z,
                    colorHex = pedPalette[i % pedPalette.size]
                )
            )
        }
        pedestrians = list
    }

    fun toggleExitEnterVehicle(): Boolean {
        if (walker.active) {
            val d = hypot(walker.x - vehicle.x, walker.z - vehicle.z)
            if (d <= 6.2f) {
                walker = walker.copy(active = false)
                pushToast("Entered ${vehicleType.title}")
                return true
            } else {
                pushToast("Move closer to your car")
                return false
            }
        } else {
            val leftX = vehicle.x - cos(vehicle.yaw) * (vehicleType.width * 0.95f + 1.1f)
            val leftZ = vehicle.z + sin(vehicle.yaw) * (vehicleType.width * 0.95f + 1.1f)
            walker = WalkerState(
                active = true,
                x = leftX,
                y = world.terrainHeight(leftX, leftZ),
                z = leftZ,
                yaw = vehicle.yaw,
                canEnterCar = true
            )
            vehicle = vehicle.copy(vx = vehicle.vx * 0.1f, vz = vehicle.vz * 0.1f, speedMs = 0f, speedKmh = 0f)
            pushToast("On foot — tap E near car to enter")
            return true
        }
    }

    fun resetVehicleToRoad() {
        val sample = world.nearestRoadReset(vehicle.x, vehicle.z)
        val yaw = atan2(-sample.tangentX, -sample.tangentZ)
        vehicle = vehicle.copy(
            x = sample.x,
            y = sample.y + vehicleType.clearance + 0.15f,
            z = sample.z,
            yaw = yaw,
            pitch = 0f,
            roll = 0f,
            vx = 0f,
            vz = 0f,
            speedMs = 0f,
            speedKmh = 0f,
            drifting = false
        )
        walker = walker.copy(active = false)
        pushToast("Vehicle reset to road")
    }

    fun refuelAndRepair() {
        vehicle = vehicle.copy(fuel = vehicleType.fuelCapacity, condition = 100f)
        customization = customization.copy(fuel = vehicleType.fuelCapacity, condition = 100f)
        onVehicleStateSave?.invoke(customization)
        pushToast("Full tank & 100% repaired")
    }

    fun pushToast(msg: String) {
        lastToast = msg
        toastId++
        toastTimer = 3.2f
    }

    fun isHeadlightsOn(): Boolean =
        timeOfDayHours >= 18.2f || timeOfDayHours <= 6.2f ||
            weather == WeatherType.RAIN || weather == WeatherType.THUNDERSTORM || weather == WeatherType.FOG

    fun step(rawDt: Float, paused: Boolean) {
        val dt = rawDt.coerceIn(0f, 0.05f)
        if (paused) return

        // Toast decay
        if (toastTimer > 0f) {
            toastTimer = (toastTimer - dt).coerceAtLeast(0f)
            if (toastTimer == 0f) lastToast = null
        }

        // Day/night cycle
        if (autoDayNight) {
            timeOfDayHours = (timeOfDayHours + dt * 0.045f) % 24f
        }

        // Thunderstorm lightning flash
        if (weather == WeatherType.THUNDERSTORM) {
            thunderCooldown -= dt
            if (thunderCooldown <= 0f) {
                lightningFlash = 1.0f
                thunderCooldown = 5.5f + Random.nextFloat() * 7.5f
            }
        }
        lightningFlash = (lightningFlash - dt * 2.8f).coerceAtLeast(0f)

        // Horn pulse
        if (input.horn) {
            localHornPulseAt = System.currentTimeMillis()
        }

        if (walker.active) {
            stepWalker(dt)
        } else {
            stepVehicle(dt)
        }

        stepTraffic(dt)
        stepPedestrians(dt)
        stepStationsAndLandmarks()
        stepCheckpoints(dt)
        stepRemoteInterpolation(dt)

        // Periodic persistence of fuel & damage
        saveTimer += dt
        if (saveTimer > 6f) {
            saveTimer = 0f
            customization = customization.copy(fuel = vehicle.fuel, condition = vehicle.condition)
            onVehicleStateSave?.invoke(customization)
        }
        hudTimer += dt
    }

    private fun stepWalker(dt: Float) {
        val turnSpeed = 2.4f
        var yaw = walker.yaw - input.steer * turnSpeed * dt
        val forward = input.throttle - input.brake
        val walkSpeed = if (input.handbrake) 7.6f else 4.2f
        val dirX = -sin(yaw)
        val dirZ = -cos(yaw)
        val nx = walker.x + dirX * forward * walkSpeed * dt
        val nz = walker.z + dirZ * forward * walkSpeed * dt
        val ny = world.terrainHeight(nx, nz)
        val distToCar = hypot(nx - vehicle.x, nz - vehicle.z)
        walker = walker.copy(
            x = nx,
            y = ny,
            z = nz,
            yaw = yaw,
            walkPhase = if (abs(forward) > 0.05f) walker.walkPhase + dt * walkSpeed * 1.9f else walker.walkPhase,
            canEnterCar = distToCar <= 6.2f
        )
    }

    private fun stepVehicle(dt: Float) {
        val spec = vehicleType
        val engineMult = 1f + (customization.engineLevel - 1) * 0.12f
        val tireMult = 1f + (customization.tireLevel - 1) * 0.10f

        val (latOffset, road) = world.lateralOffsetFromRoad(vehicle.x, vehicle.z)
        val onRoad = abs(latOffset) <= road.halfWidth + 0.8f
        val surfaceGrip = if (onRoad) 1.0f else if (spec == VehicleType.OFF_ROAD_4X4 || spec == VehicleType.PICKUP) 0.90f else 0.72f
        val grip = (biome.baseGrip * weather.gripMultiplier * surfaceGrip * tireMult).coerceIn(0.45f, 1.35f)

        val fwdX = -sin(vehicle.yaw)
        val fwdZ = -cos(vehicle.yaw)
        val rightX = cos(vehicle.yaw)
        val rightZ = -sin(vehicle.yaw)

        var forwardVel = vehicle.vx * fwdX + vehicle.vz * fwdZ
        var lateralVel = vehicle.vx * rightX + vehicle.vz * rightZ

        // Fuel gating (limp speed when empty)
        val hasFuel = vehicle.fuel > 0.05f
        val powerScale = if (hasFuel) engineMult else 0.28f

        val maxSpeedMs = (spec.topSpeedKmh / 3.6f) * (if (onRoad) 1f else 0.80f) * powerScale
        val accel = spec.accelForce * powerScale * (0.55f + 0.45f * grip)

        if (input.throttle > 0f) {
            forwardVel += input.throttle * accel * dt
        }
        if (input.brake > 0f) {
            if (forwardVel > 1.2f) {
                forwardVel -= input.brake * spec.brakeForce * grip * dt
            } else {
                // Reverse gear
                forwardVel -= input.brake * (accel * 0.55f) * dt
            }
        }
        if (input.handbrake) {
            forwardVel *= (1f - 1.4f * dt).coerceAtLeast(0f)
        }

        // Aerodynamic & rolling drag
        val drag = if (onRoad) 0.14f else 0.36f
        forwardVel -= forwardVel * drag * dt
        forwardVel -= forwardVel * abs(forwardVel) * 0.0021f * dt
        forwardVel = forwardVel.coerceIn(-22f, maxSpeedMs)

        // Steering response scaled by speed
        val steerTarget = input.steer * 0.62f
        val steerAngle = vehicle.steerAngle + (steerTarget - vehicle.steerAngle) * (dt * 10f).coerceAtMost(1f)
        val speedFactor = (abs(forwardVel) / 6.5f).coerceIn(0f, 1f)
        val highSpeedDamp = 1f / (1f + abs(forwardVel) * 0.024f)
        val reverseSign = if (forwardVel >= -0.2f) 1f else -1f
        val driftBoost = if (input.handbrake && abs(forwardVel) > 6f) 1.38f else 1f
        val yaw = vehicle.yaw - steerAngle * spec.handling * 2.55f * speedFactor * highSpeedDamp * reverseSign * driftBoost * dt

        // Lateral tire grip / drift slip
        val latFriction = if (input.handbrake) 2.2f else (6.5f * grip)
        lateralVel *= (1f - (latFriction * dt).coerceAtMost(0.92f))

        val nFwdX = -sin(yaw)
        val nFwdZ = -cos(yaw)
        val nRightX = cos(yaw)
        val nRightZ = -sin(yaw)

        val vx = nFwdX * forwardVel + nRightX * lateralVel
        val vz = nFwdZ * forwardVel + nRightZ * lateralVel
        val speedMs = hypot(vx, vz)
        val speedKmh = speedMs * 3.6f

        var nx = vehicle.x + vx * dt
        var nz = vehicle.z + vz * dt

        // Soft world boundary so players stay near playable highway corridor
        val maxLateral = 95f
        val roadAtNext = world.sampleRoad(-nz)
        val nextLat = nx - roadAtNext.x
        var cond = vehicle.condition
        if (abs(nextLat) > maxLateral) {
            nx = roadAtNext.x + (if (nextLat > 0) maxLateral else -maxLateral)
        } else if (roadAtNext.isBridge && abs(nextLat) > roadAtNext.halfWidth - 0.5f) {
            nx = roadAtNext.x + (if (nextLat > 0) roadAtNext.halfWidth - 0.5f else -(roadAtNext.halfWidth - 0.5f))
            cond = (cond - abs(lateralVel) * 0.2f).coerceAtLeast(10f)
        }

        val groundY = world.terrainHeight(nx, nz)
        val aheadY = world.terrainHeight(nx + nFwdX * 2.2f, nz + nFwdZ * 2.2f)
        val sideY = world.terrainHeight(nx + nRightX * 1.1f, nz + nRightZ * 1.1f)
        val terrainPitch = atan2(aheadY - groundY, 2.2f)
        val terrainRoll = atan2(groundY - sideY, 1.1f)

        // Suspension bounce & dynamic weight transfer
        val bump = if (!onRoad && speedKmh > 12f) sin(nz * 1.3f + nx * 0.9f) * 0.04f / spec.suspensionStiffness else 0f
        val accelPitch = -input.throttle * 0.028f + input.brake * 0.038f
        val cornerRoll = (lateralVel * 0.015f).coerceIn(-0.08f, 0.08f)
        val pitch = vehicle.pitch + ((terrainPitch + accelPitch) - vehicle.pitch) * (dt * 8f).coerceAtMost(1f)
        val roll = vehicle.roll + ((terrainRoll + cornerRoll) - vehicle.roll) * (dt * 8f).coerceAtMost(1f)

        // Gear & RPM calculation
        val ratios = floatArrayOf(3.8f, 2.5f, 1.8f, 1.35f, 1.05f, 0.85f)
        val speedNorm = (abs(forwardVel) / (spec.topSpeedKmh / 3.6f)).coerceIn(0f, 1f)
        val gear = if (forwardVel < -0.5f) 0 else (1 + (speedNorm * 5.2f).toInt()).coerceIn(1, 6)
        val gearBase = if (gear == 0) 0f else (gear - 1) / 6f
        val gearSpan = 1f / 6f
        val withinGear = ((speedNorm - gearBase) / gearSpan).coerceIn(0.08f, 1.0f)
        val targetRpm = 900f + withinGear * 6100f + input.throttle * 450f
        val rpm = vehicle.rpm + (targetRpm - vehicle.rpm) * (dt * 9f).coerceAtMost(1f)

        // Fuel consumption
        val burn = if (hasFuel) (0.04f + input.throttle * 0.95f) * spec.fuelBurnRate * speedMs * dt + 0.008f * dt else 0f
        val fuel = (vehicle.fuel - burn).coerceAtLeast(0f)

        // Drifting detection
        val isDrifting = (abs(lateralVel) > 3.2f && speedKmh > 25f) || (input.handbrake && speedKmh > 20f)

        // Real-world GPS approximation anchored to originLat/originLng
        val metersPerLat = 111320.0
        val metersPerLng = 111320.0 * cos(Math.toRadians(originLat)).coerceAtLeast(0.1)
        val curLat = originLat + (-nz) / metersPerLat
        val curLng = originLng + nx / metersPerLng

        // Subtle off-road/traffic collision bump check
        var fVx = vx
        var fVz = vz
        for (car in traffic) {
            val d = hypot(nx - car.x, nz - car.z)
            if (d < 3.1f) {
                val pushX = (nx - car.x) / d.coerceAtLeast(0.1f)
                val pushZ = (nz - car.z) / d.coerceAtLeast(0.1f)
                nx += pushX * (3.1f - d)
                nz += pushZ * (3.1f - d)
                fVx *= 0.65f
                fVz *= 0.65f
                cond = (cond - 3.5f).coerceAtLeast(10f)
                pushToast("Traffic impact — condition ${cond.toInt()}%")
                break
            }
        }

        val movedKm = (speedMs * dt) / 1000f
        vehicle = VehicleState(
            x = nx,
            y = groundY + spec.clearance + bump,
            z = nz,
            yaw = yaw,
            pitch = pitch,
            roll = roll,
            vx = fVx,
            vz = fVz,
            speedMs = hypot(fVx, fVz),
            speedKmh = hypot(fVx, fVz) * 3.6f,
            steerAngle = steerAngle,
            wheelSpin = vehicle.wheelSpin + forwardVel * dt / spec.wheelRadius,
            rpm = rpm.coerceIn(850f, 7500f),
            gear = gear,
            fuel = fuel,
            maxFuel = spec.fuelCapacity,
            condition = cond,
            drifting = isDrifting,
            grounded = true,
            suspensionOffset = bump,
            odometerKm = vehicle.odometerKm + movedKm,
            lat = curLat,
            lng = curLng
        )
    }

    private fun stepTraffic(dt: Float) {
        val playerS = -vehicle.z
        traffic = traffic.map { car ->
            var s = car.s + car.speedMs * dt
            if (s < playerS - 95f) s = playerS + 230f + Random.nextFloat() * 45f
            if (s > playerS + 275f) s = playerS - 85f
            val road = world.sampleRoad(s)
            val yaw = atan2(-road.tangentX, -road.tangentZ) + if (car.speedMs < 0) PI.toFloat() else 0f
            car.copy(
                s = s,
                x = road.x + car.laneOffset,
                y = road.y,
                z = road.z,
                yaw = yaw
            )
        }
    }

    private fun stepPedestrians(dt: Float) {
        val playerS = -vehicle.z
        pedestrians = pedestrians.map { ped ->
            var s = ped.s + ped.walkSpeed * dt
            if (s < playerS - 60f) s = playerS + 160f
            if (s > playerS + 185f) s = playerS - 50f
            val road = world.sampleRoad(s)
            val px = road.x + ped.sideOffset
            ped.copy(s = s, x = px, y = world.terrainHeight(px, road.z), z = road.z)
        }
    }

    private fun stepStationsAndLandmarks() {
        val playerS = -vehicle.z
        val bucket = (playerS / 420f).toInt()
        if (bucket != lastStationBucket) {
            lastStationBucket = bucket
            stations = world.generateStationsAround(playerS)
        }

        val px = if (walker.active) walker.x else vehicle.x
        val pz = if (walker.active) walker.z else vehicle.z
        for (lm in landmarks) {
            if (lm.id !in discoveredIds && hypot(px - lm.x, pz - lm.z) < 26f) {
                discoveredIds = discoveredIds + lm.id
                pushToast("Discovered: ${lm.name}")
                onLandmarkDiscovered?.invoke(lm)
            }
        }
    }

    private fun stepCheckpoints(dt: Float) {
        if (!mode.usesCheckpoints || checkpoints.isEmpty()) return
        if (mode.timed && activeCheckpointIdx < checkpoints.size) {
            timerSeconds += dt
        }
        val cp = checkpoints.getOrNull(activeCheckpointIdx) ?: return
        val d = hypot(vehicle.x - cp.x, vehicle.z - cp.z)
        if (d <= cp.radius) {
            activeCheckpointIdx++
            if (activeCheckpointIdx >= checkpoints.size) {
                if (mode.timed) {
                    val finished = timerSeconds
                    if (bestTimeSeconds == null || finished < bestTimeSeconds!!) {
                        bestTimeSeconds = finished
                        pushToast("NEW BEST! ${"%.1f".format(finished)}s")
                    } else {
                        pushToast("Finish! ${"%.1f".format(finished)}s")
                    }
                    onTimeTrialFinished?.invoke(finished)
                } else {
                    pushToast("Route complete! Looping ahead")
                }
                activeCheckpointIdx = 0
                timerSeconds = 0f
                val baseS = -vehicle.z
                checkpoints = (1..8).map { i ->
                    val road = world.sampleRoad(baseS + i * 200f)
                    Checkpoint(i, road.x, road.y, road.z, road.halfWidth + 7f)
                }
            } else {
                pushToast("Gate ${activeCheckpointIdx}/${checkpoints.size}")
            }
        }
    }

    private fun stepRemoteInterpolation(dt: Float) {
        val now = System.currentTimeMillis()
        val smooth = (dt * 7.5f).coerceIn(0f, 1f)
        val out = ArrayList<RemotePlayerRenderState>(remoteTargets.size)
        for ((uid, p) in remoteTargets) {
            val prev = smoothedRemotes[uid]
            val targetType = enumValues<VehicleType>().firstOrNull { it.name == p.vehicleId } ?: VehicleType.SPORTS_CAR
            val tx = p.posX.toFloat()
            val ty = p.posY.toFloat()
            val tz = p.posZ.toFloat()
            val tYaw = p.yaw.toFloat()
            val next = if (prev == null) {
                RemotePlayerRenderState(
                    userId = uid,
                    displayName = p.displayName,
                    vehicleType = targetType,
                    paintHex = p.paintHex,
                    x = tx,
                    y = ty,
                    z = tz,
                    lat = p.lat,
                    lng = p.lng,
                    yaw = tYaw,
                    pitch = p.pitch.toFloat(),
                    roll = p.roll.toFloat(),
                    speedKmh = p.speedKmh.toFloat(),
                    headlightsOn = p.headlightsOn,
                    onFoot = p.onFoot,
                    hornPulseActive = (now - p.hornPulseAt) < 1200L,
                    distanceMeters = hypot(tx - vehicle.x, tz - vehicle.z)
                )
            } else {
                val dyaw = atan2(sin(tYaw - prev.yaw), cos(tYaw - prev.yaw))
                val nx = prev.x + (tx - prev.x) * smooth
                val ny = prev.y + (ty - prev.y) * smooth
                val nz = prev.z + (tz - prev.z) * smooth
                prev.copy(
                    displayName = p.displayName,
                    vehicleType = targetType,
                    paintHex = p.paintHex,
                    x = nx,
                    y = ny,
                    z = nz,
                    lat = p.lat,
                    lng = p.lng,
                    yaw = prev.yaw + dyaw * smooth,
                    pitch = prev.pitch + (p.pitch.toFloat() - prev.pitch) * smooth,
                    roll = prev.roll + (p.roll.toFloat() - prev.roll) * smooth,
                    speedKmh = p.speedKmh.toFloat(),
                    headlightsOn = p.headlightsOn,
                    onFoot = p.onFoot,
                    hornPulseActive = (now - p.hornPulseAt) < 1200L,
                    distanceMeters = hypot(nx - vehicle.x, nz - vehicle.z)
                )
            }
            smoothedRemotes[uid] = next
            out.add(next)
        }
        remotePlayers = out
    }

    fun buildHudSnapshot(leaderUid: String?): GameHudSnapshot {
        val px = if (walker.active) walker.x else vehicle.x
        val pz = if (walker.active) walker.z else vehicle.z
        val nearStation = stations.firstOrNull { hypot(px - it.x, pz - it.z) <= it.radius }?.label

        val markers = ArrayList<MiniMapMarker>(24)
        for (car in traffic) {
            if (hypot(car.x - px, car.z - pz) < 170f) {
                markers.add(MiniMapMarker(car.x, car.z, "", MarkerKind.TRAFFIC))
            }
        }
        for (rp in remotePlayers) {
            markers.add(MiniMapMarker(rp.x, rp.z, rp.displayName, MarkerKind.REMOTE_PLAYER))
        }
        for (st in stations) {
            markers.add(MiniMapMarker(st.x, st.z, st.label, if (st.isGarage) MarkerKind.GARAGE else MarkerKind.GAS))
        }
        for (lm in landmarks) {
            if (lm.id !in discoveredIds) {
                markers.add(MiniMapMarker(lm.x, lm.z, lm.name, MarkerKind.LANDMARK))
            }
        }
        checkpoints.getOrNull(activeCheckpointIdx)?.let { cp ->
            markers.add(MiniMapMarker(cp.x, cp.z, "Gate ${cp.index}", MarkerKind.CHECKPOINT))
        }
        convoyWaypoint?.let { wp ->
            markers.add(MiniMapMarker(wp.x, wp.z, "Convoy", MarkerKind.WAYPOINT))
        }
        if (walker.active) {
            markers.add(MiniMapMarker(vehicle.x, vehicle.z, vehicleType.title, MarkerKind.PLAYER_CAR))
        }

        val leader = leaderUid?.let { id -> remotePlayers.firstOrNull { it.userId == id } }
        val leaderDist = leader?.distanceMeters
        val leaderBearing = leader?.let {
            Math.toDegrees(atan2((it.x - px).toDouble(), (pz - it.z).toDouble())).toFloat()
        }

        return GameHudSnapshot(
            speedKmh = vehicle.speedKmh,
            rpm = vehicle.rpm,
            maxRpm = 7500f,
            gear = vehicle.gear,
            fuel = vehicle.fuel,
            maxFuel = vehicle.maxFuel,
            condition = vehicle.condition,
            drifting = vehicle.drifting,
            onFoot = walker.active,
            canEnterCar = walker.canEnterCar,
            nearServiceLabel = nearStation,
            activeCheckpointIndex = activeCheckpointIdx,
            totalCheckpoints = checkpoints.size,
            timerSeconds = timerSeconds,
            bestTimeSeconds = bestTimeSeconds,
            distanceKm = vehicle.odometerKm,
            discoveredCount = discoveredIds.size,
            timeOfDayHours = timeOfDayHours,
            weather = weather,
            headlightsOn = isHeadlightsOn(),
            playerX = px,
            playerZ = pz,
            playerYaw = if (walker.active) walker.yaw else vehicle.yaw,
            playerLat = vehicle.lat,
            playerLng = vehicle.lng,
            roadTrail = world.sampleRoadTrail(-pz, 36, 12f),
            markers = markers,
            convoyLeaderDistanceM = leaderDist,
            convoyLeaderBearingDeg = leaderBearing,
            toastMessage = lastToast,
            toastId = toastId
        )
    }
}
