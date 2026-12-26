package com.example.engine

import com.example.data.BiomeType
import com.example.data.Checkpoint
import com.example.data.Landmark
import com.example.data.RoadSample
import com.example.data.ServiceStation
import com.example.data.WorldPoint
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Deterministic procedural terrain & continuous road spline generator supporting
 * all 6 biomes, bridges, tunnels, gas stations, garages, landmarks, and optional
 * real-world OpenStreetMap street polylines.
 */
class WorldGenerator(
    var biome: BiomeType = BiomeType.COASTAL,
    private var customRoadLoop: List<WorldPoint> = emptyList()
) {
    private val oceanLevel = -1.6f
    @Volatile var customCurvature: Float = 1.0f
    @Volatile var customTerrainScale: Float? = null
    @Volatile var customHasOcean: Boolean? = null
    @Volatile var customBuildingDensity: Float? = null
    @Volatile var customTreeDensity: Float? = null
    @Volatile var customLandmarkNames: List<String>? = null

    fun configure(biome: BiomeType, customRoad: List<WorldPoint> = emptyList()) {
        this.biome = biome
        this.customRoadLoop = customRoad
        this.customCurvature = 1.0f
        this.customTerrainScale = null
        this.customHasOcean = null
        this.customBuildingDensity = null
        this.customTreeDensity = null
        this.customLandmarkNames = null
    }

    fun hasOcean(): Boolean = customHasOcean ?: biome.hasOcean
    fun effectiveBuildingDensity(): Float = customBuildingDensity ?: biome.buildingDensity
    fun effectiveTreeDensity(): Float = customTreeDensity ?: biome.treeDensity

    /** Returns road centerline X at longitudinal distance s (negative Z = forward). */
    fun roadCenterX(s: Float): Float {
        if (customRoadLoop.size >= 4) {
            val idx = ((s / 18f) % customRoadLoop.size + customRoadLoop.size) % customRoadLoop.size
            val i0 = idx.toInt()
            val i1 = (i0 + 1) % customRoadLoop.size
            val frac = idx - i0
            return customRoadLoop[i0].x * (1f - frac) + customRoadLoop[i1].x * frac
        }
        val c = customCurvature
        return c * when (biome) {
            BiomeType.COASTAL -> sin(s * 0.0085f) * 38f + sin(s * 0.0031f) * 64f
            BiomeType.CITY -> sin(s * 0.0040f) * 14f
            BiomeType.TROPICAL -> sin(s * 0.0095f) * 32f + cos(s * 0.0042f) * 28f
            BiomeType.MOUNTAIN -> sin(s * 0.0135f) * 58f + cos(s * 0.0055f) * 42f
            BiomeType.FOREST -> sin(s * 0.0078f) * 44f + sin(s * 0.0028f) * 30f
            BiomeType.DESERT -> sin(s * 0.0052f) * 52f + cos(s * 0.0022f) * 48f
            BiomeType.REAL_WORLD_MAPS -> sin(s * 0.0055f) * 22f
        }
    }

    fun roadHalfWidth(): Float = when (biome) {
        BiomeType.CITY, BiomeType.REAL_WORLD_MAPS -> 9.2f
        BiomeType.COASTAL, BiomeType.DESERT -> 7.6f
        BiomeType.MOUNTAIN -> 6.2f
        else -> 7.0f
    }

    /** Returns road elevation Y at distance s. */
    fun roadHeightAt(s: Float): Float {
        return when (biome) {
            BiomeType.CITY, BiomeType.REAL_WORLD_MAPS -> 0.0f
            BiomeType.COASTAL -> 1.8f + sin(s * 0.006f) * 2.4f + cos(s * 0.0025f) * 1.4f
            BiomeType.TROPICAL -> 0.8f + sin(s * 0.008f) * 1.3f
            BiomeType.MOUNTAIN -> 8.0f + sin(s * 0.007f) * 14.0f + cos(s * 0.0032f) * 8.0f
            BiomeType.FOREST -> 2.0f + sin(s * 0.0065f) * 3.8f + sin(s * 0.0023f) * 2.6f
            BiomeType.DESERT -> 1.4f + sin(s * 0.005f) * 4.2f + cos(s * 0.0019f) * 2.8f
        }
    }

    fun isBridgeAt(s: Float): Boolean {
        val m = ((s % 520f) + 520f) % 520f
        return hasOcean() && m in 210f..295f
    }

    fun isTunnelAt(s: Float): Boolean {
        val m = ((s % 680f) + 680f) % 680f
        return (biome == BiomeType.MOUNTAIN || biome == BiomeType.COASTAL) && m in 410f..475f
    }

    fun sampleRoad(s: Float): RoadSample {
        val x0 = roadCenterX(s)
        val z0 = -s
        val y0 = roadHeightAt(s)
        val ds = 2.0f
        val x1 = roadCenterX(s + ds)
        val z1 = -(s + ds)
        val dx = x1 - x0
        val dz = z1 - z0
        val len = sqrt(dx * dx + dz * dz).coerceAtLeast(0.001f)
        return RoadSample(
            s = s,
            x = x0,
            z = z0,
            y = y0,
            tangentX = dx / len,
            tangentZ = dz / len,
            halfWidth = roadHalfWidth(),
            isBridge = isBridgeAt(s),
            isTunnel = isTunnelAt(s)
        )
    }

    /** Exact terrain surface height blended seamlessly under the road ribbon. */
    fun terrainHeight(x: Float, z: Float): Float {
        val s = -z
        val roadX = roadCenterX(s)
        val roadY = roadHeightAt(s)
        val hw = roadHalfWidth()
        val dist = kotlin.math.abs(x - roadX)

        if (dist <= hw + 1.8f) {
            return roadY
        }

        val scale = customTerrainScale ?: biome.terrainScale
        val n1 = sin(x * 0.022f + z * 0.017f) * cos(x * 0.011f - z * 0.019f)
        val n2 = sin(x * 0.055f - z * 0.043f) * 0.45f
        val n3 = cos(x * 0.009f + z * 0.008f) * 1.4f
        var raw = roadY + (n1 * 5.2f + n2 * 2.5f + n3 * 3.8f) * scale

        if (biome == BiomeType.COASTAL || biome == BiomeType.TROPICAL) {
            // Slopes down toward ocean on the right (+X) and rises into cliffs on the left (-X)
            val dx = x - roadX
            if (dx > hw + 4f) {
                raw = roadY - ((dx - (hw + 4f)) * 0.24f) + n1 * 0.8f
                raw = raw.coerceAtLeast(oceanLevel - 1.5f)
            } else if (dx < -(hw + 4f)) {
                raw = roadY + (kotlin.math.abs(dx + hw + 4f) * 0.34f * scale) + n1 * 3.2f * scale
            }
        } else if (biome == BiomeType.MOUNTAIN) {
            raw += ((dist - hw) * 0.30f).coerceAtMost(42f)
        } else if (biome == BiomeType.CITY || biome == BiomeType.REAL_WORLD_MAPS) {
            raw = 0.0f
        } else if (biome == BiomeType.DESERT) {
            raw = roadY + (sin(x * 0.019f) * cos(z * 0.016f) * 8.5f + (dist - hw) * 0.08f)
        }

        if (isBridgeAt(s) && dist > hw) {
            raw = oceanLevel - 1.2f
        }

        // Smooth shoulder blend
        val blend = ((dist - (hw + 1.8f)) / 14f).coerceIn(0f, 1f)
        val smooth = blend * blend * (3f - 2f * blend)
        return roadY * (1f - smooth) + raw * smooth
    }

    fun oceanY(): Float = oceanLevel

    /** Nearest road lateral offset & road sample for collision, GPS, and reset logic. */
    fun lateralOffsetFromRoad(x: Float, z: Float): Pair<Float, RoadSample> {
        val sample = sampleRoad(-z)
        return (x - sample.x) to sample
    }

    fun generateStationsAround(playerS: Float): List<ServiceStation> {
        val result = ArrayList<ServiceStation>(6)
        val block = 420f
        val base = kotlin.math.floor(playerS / block).toInt()
        for (i in base - 1..base + 2) {
            val s = i * block + 160f
            val isGarage = (i and 1) == 0
            val side = if (isGarage) -1f else 1f
            val road = sampleRoad(s)
            if (road.isBridge || road.isTunnel) continue
            val offset = road.halfWidth + 8.5f
            result.add(
                ServiceStation(
                    id = "${biome.name}_${if (isGarage) "garage" else "gas"}_$i",
                    isGarage = isGarage,
                    label = if (isGarage) "Horizon Garage" else "Fuel Station",
                    x = road.x + side * offset,
                    y = terrainHeight(road.x + side * offset, road.z),
                    z = road.z
                )
            )
        }
        return result
    }

    fun generateLandmarks(biome: BiomeType): List<Landmark> {
        val names = when (biome) {
            BiomeType.COASTAL -> listOf("Big Sur Overlook", "Golden Sea Arch", "Pacific Lighthouse", "Solstice Cliffs")
            BiomeType.CITY -> listOf("Bayfront Plaza", "Amber Tower", "Skyline Bridge", "Harbor Marina")
            BiomeType.TROPICAL -> listOf("Lagoon Point", "Coral Causeway", "Palm Summit", "Tidewatch Cove")
            BiomeType.MOUNTAIN -> listOf("Eagle Pass", "Glacier Tunnel", "Cloudline Ridge", "Summit Chapel")
            BiomeType.FOREST -> listOf("Cedar Mill", "Silver Creek", "Pine Valley", "Watchtower Hill")
            BiomeType.DESERT -> listOf("Red Mesa", "Mirage Canyon", "Solar Dunes", "Oasis Crossing")
            BiomeType.REAL_WORLD_MAPS -> listOf("City Center", "Grand Avenue", "Riverfront", "Skyline Overlook")
        }
        return names.mapIndexed { idx, name ->
            val s = 260f + idx * 390f
            val side = if (idx % 2 == 0) 1f else -1f
            val road = sampleRoad(s)
            val x = road.x + side * (road.halfWidth + 13f)
            val y = terrainHeight(x, road.z)
            Landmark(
                id = "${biome.name}_lm_$idx",
                name = name,
                biome = biome,
                x = x,
                y = y,
                z = road.z
            )
        }
    }

    fun generateCheckpoints(count: Int = 8, spacing: Float = 210f): List<Checkpoint> {
        return (1..count).map { idx ->
            val s = idx * spacing
            val road = sampleRoad(s)
            Checkpoint(index = idx, x = road.x, y = road.y, z = road.z, radius = road.halfWidth + 7f)
        }
    }

    fun nearestRoadReset(x: Float, z: Float): RoadSample = sampleRoad(-z)

    fun distanceBetween(ax: Float, az: Float, bx: Float, bz: Float): Float = hypot(ax - bx, az - bz)

    fun sampleRoadTrail(centerS: Float, points: Int = 40, step: Float = 14f): List<WorldPoint> {
        val out = ArrayList<WorldPoint>(points)
        val start = centerS - points * 0.35f * step
        for (i in 0 until points) {
            val s = start + i * step
            out.add(WorldPoint(roadCenterX(s), -s))
        }
        return out
    }
}
