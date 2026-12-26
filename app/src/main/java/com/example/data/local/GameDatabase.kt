package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface GameDao {
    @Query("SELECT * FROM vehicle_customizations")
    fun observeVehicles(): Flow<List<VehicleCustomizationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVehicle(entity: VehicleCustomizationEntity)

    @Query("SELECT * FROM time_trial_records")
    fun observeRecords(): Flow<List<TimeTrialRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecord(entity: TimeTrialRecordEntity)

    @Query("SELECT * FROM discovered_landmarks")
    fun observeLandmarks(): Flow<List<DiscoveredLandmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLandmark(entity: DiscoveredLandmarkEntity)

    @Query("SELECT * FROM favorite_locations")
    fun observeFavorites(): Flow<List<FavoriteLocationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFavorite(entity: FavoriteLocationEntity)

    @Query("DELETE FROM favorite_locations WHERE id = :id")
    suspend fun deleteFavorite(id: String)

    @Query("SELECT * FROM game_settings WHERE id = 1 LIMIT 1")
    fun observeSettings(): Flow<GameSettingsEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(entity: GameSettingsEntity)
}

@Database(
    entities = [
        VehicleCustomizationEntity::class,
        TimeTrialRecordEntity::class,
        DiscoveredLandmarkEntity::class,
        FavoriteLocationEntity::class,
        GameSettingsEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class GameDatabase : RoomDatabase() {
    abstract fun gameDao(): GameDao

    companion object {
        @Volatile
        private var instance: GameDatabase? = null

        fun getInstance(context: Context): GameDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    GameDatabase::class.java,
                    "infinite_horizons.db"
                ).fallbackToDestructiveMigration(true).build().also { instance = it }
            }
        }
    }
}
