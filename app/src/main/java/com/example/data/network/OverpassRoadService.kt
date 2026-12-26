package com.example.data.network

import com.example.data.WorldPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.math.cos

/**
 * Fetches lightweight real-world road polyline vectors from the public OpenStreetMap Overpass API
 * for generating 3D Horizon roads near the selected city without caching or scraping Google Maps.
 */
class OverpassRoadService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()
) {
    suspend fun fetchPrimaryRoadLoop(centerLat: Double, centerLng: Double): List<WorldPoint> =
        withContext(Dispatchers.IO) {
            val delta = 0.012
            val south = centerLat - delta
            val west = centerLng - delta
            val north = centerLat + delta
            val east = centerLng + delta
            val query = "[out:json][timeout:5];way[\"highway\"~\"primary|secondary|trunk|motorway\"]($south,$west,$north,$east);out geom 60;"
            val url = "https://overpass-api.de/api/interpreter?data=" +
                java.net.URLEncoder.encode(query, "UTF-8")

            try {
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "InfiniteHorizonsAndroid/1.0")
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext emptyList()
                    val body = response.body?.string() ?: return@withContext emptyList()
                    val json = JSONObject(body)
                    val elements = json.optJSONArray("elements") ?: return@withContext emptyList()
                    val cosLat = cos(Math.toRadians(centerLat))
                    val metersPerLat = 111320.0
                    val metersPerLng = 111320.0 * cosLat

                    var best = emptyList<WorldPoint>()
                    for (i in 0 until elements.length()) {
                        val el = elements.optJSONObject(i) ?: continue
                        val geom = el.optJSONArray("geometry") ?: continue
                        if (geom.length() < 6) continue
                        val pts = ArrayList<WorldPoint>(geom.length())
                        for (j in 0 until geom.length()) {
                            val g = geom.optJSONObject(j) ?: continue
                            val lat = g.optDouble("lat", centerLat)
                            val lon = g.optDouble("lon", centerLng)
                            val x = ((lon - centerLng) * metersPerLng).toFloat()
                            val z = (-(lat - centerLat) * metersPerLat).toFloat()
                            pts.add(WorldPoint(x, z))
                        }
                        if (pts.size > best.size) {
                            best = pts
                        }
                    }
                    best
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
}
