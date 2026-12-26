package com.example.data.local

import com.example.data.BiomeType
import com.example.data.CameraMode
import com.example.data.GameMode
import com.example.data.GameSettings
import com.example.data.GraphicsQuality
import com.example.data.MultiplayerTransportType
import com.example.data.SteeringMode
import com.example.data.VehicleCustomization
import com.example.data.VehicleType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class GameRepository(private val dao: GameDao) {
    val customizations: Flow<Map<VehicleType, VehicleCustomization>> = dao.observeVehicles().map { rows ->
        val mapped = rows.mapNotNull { row ->
            val type = enumValues<VehicleType>().firstOrNull { it.name == row.vehicleId } ?: return@mapNotNull null
            type to VehicleCustomization(
                vehicleType = type,
                paintHex = row.paintHex,
                spoilerEnabled = row.spoilerEnabled,
                engineLevel = row.engineLevel.coerceIn(1, 3),
                tireLevel = row.tireLevel.coerceIn(1, 3),
                fuel = row.fuel.coerceIn(0f, type.fuelCapacity),
                condition = row.condition.coerceIn(10f, 100f)
            )
        }.toMap()
        VehicleType.entries.associateWith { type -> mapped[type] ?: VehicleCustomization(type) }
    }

    val bestTimes: Flow<Map<String, Float>> = dao.observeRecords().map { list ->
        list.associate { it.key to it.bestTimeSeconds }
    }

    val discoveredLandmarkIds: Flow<Set<String>> = dao.observeLandmarks().map { list ->
        list.map { it.landmarkId }.toSet()
    }

    val favoriteLocations: Flow<List<FavoriteLocationEntity>> = dao.observeFavorites()

    val settings: Flow<GameSettings> = dao.observeSettings().map { entity ->
        if (entity == null) {
            GameSettings()
        } else {
            GameSettings(
                graphicsQuality = enumValues<GraphicsQuality>().firstOrNull { it.name == entity.graphicsQualityId }
                    ?: GraphicsQuality.MEDIUM,
                steeringMode = enumValues<SteeringMode>().firstOrNull { it.name == entity.steeringModeId }
                    ?: SteeringMode.BUTTONS,
                useMph = entity.useMph,
                audioEnabled = entity.audioEnabled,
                autoDayNightCycle = entity.autoDayNightCycle,
                fixedTimeHours = entity.fixedTimeHours.coerceIn(0f, 23.9f),
                preferredCamera = enumValues<CameraMode>().firstOrNull { it.name == entity.preferredCameraId }
                    ?: CameraMode.CHASE,
                transportType = enumValues<MultiplayerTransportType>().firstOrNull { it.name == entity.transportTypeId }
                    ?: MultiplayerTransportType.FIRESTORE,
                webSocketUrl = entity.webSocketUrl,
                genieRelayUrl = entity.genieRelayUrl,
                driverName = entity.driverName.ifBlank { "Horizon Driver" }
            )
        }
    }

    val selectedVehicle: Flow<VehicleType> = dao.observeSettings().map { entity ->
        enumValues<VehicleType>().firstOrNull { it.name == entity?.selectedVehicleId } ?: VehicleType.SPORTS_CAR
    }

    suspend fun saveVehicle(custom: VehicleCustomization) {
        dao.upsertVehicle(
            VehicleCustomizationEntity(
                vehicleId = custom.vehicleType.name,
                paintHex = custom.paintHex,
                spoilerEnabled = custom.spoilerEnabled,
                engineLevel = custom.engineLevel,
                tireLevel = custom.tireLevel,
                fuel = custom.fuel,
                condition = custom.condition
            )
        )
    }

    suspend fun saveBestTime(biome: BiomeType, mode: GameMode, vehicle: VehicleType, seconds: Float) {
        val key = "${biome.name}_${mode.name}"
        dao.upsertRecord(
            TimeTrialRecordEntity(
                key = key,
                biomeId = biome.name,
                modeId = mode.name,
                bestTimeSeconds = seconds,
                vehicleId = vehicle.name,
                updatedAtMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun saveLandmark(id: String, name: String, biome: BiomeType) {
        dao.upsertLandmark(
            DiscoveredLandmarkEntity(
                landmarkId = id,
                name = name,
                biomeId = biome.name,
                discoveredAtMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun saveSettings(settings: GameSettings, selectedVehicle: VehicleType) {
        dao.upsertSettings(
            GameSettingsEntity(
                id = 1,
                selectedVehicleId = selectedVehicle.name,
                graphicsQualityId = settings.graphicsQuality.name,
                steeringModeId = settings.steeringMode.name,
                useMph = settings.useMph,
                audioEnabled = settings.audioEnabled,
                autoDayNightCycle = settings.autoDayNightCycle,
                fixedTimeHours = settings.fixedTimeHours,
                preferredCameraId = settings.preferredCamera.name,
                transportTypeId = settings.transportType.name,
                webSocketUrl = settings.webSocketUrl,
                genieRelayUrl = settings.genieRelayUrl,
                driverName = settings.driverName.trim().take(32).ifBlank { "Horizon Driver" }
            )
        )
    }

    suspend fun addFavoriteLocation(id: String, name: String, lat: Double, lng: Double, biome: BiomeType) {
        dao.upsertFavorite(
            FavoriteLocationEntity(id = id, name = name, lat = lat, lng = lng, visualBiomeId = biome.name)
        )
    }
}
