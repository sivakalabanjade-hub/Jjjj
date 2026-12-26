package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "vehicle_customizations")
data class VehicleCustomizationEntity(
    @PrimaryKey val vehicleId: String,
    val paintHex: Long,
    val spoilerEnabled: Boolean,
    val engineLevel: Int,
    val tireLevel: Int,
    val fuel: Float,
    val condition: Float
)

@Entity(tableName = "time_trial_records")
data class TimeTrialRecordEntity(
    @PrimaryKey val key: String,
    val biomeId: String,
    val modeId: String,
    val bestTimeSeconds: Float,
    val vehicleId: String,
    val updatedAtMs: Long
)

@Entity(tableName = "discovered_landmarks")
data class DiscoveredLandmarkEntity(
    @PrimaryKey val landmarkId: String,
    val name: String,
    val biomeId: String,
    val discoveredAtMs: Long
)

@Entity(tableName = "favorite_locations")
data class FavoriteLocationEntity(
    @PrimaryKey val id: String,
    val name: String,
    val lat: Double,
    val lng: Double,
    val visualBiomeId: String
)

@Entity(tableName = "game_settings")
data class GameSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val selectedVehicleId: String,
    val graphicsQualityId: String,
    val steeringModeId: String,
    val useMph: Boolean,
    val audioEnabled: Boolean,
    val autoDayNightCycle: Boolean,
    val fixedTimeHours: Float,
    val preferredCameraId: String,
    val transportTypeId: String,
    val webSocketUrl: String,
    val genieRelayUrl: String = "",
    val driverName: String
)
