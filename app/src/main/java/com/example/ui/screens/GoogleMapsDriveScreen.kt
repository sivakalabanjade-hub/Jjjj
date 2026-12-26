package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Map
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.ChatMessage
import com.example.data.GameHudSnapshot
import com.example.data.GameSettings
import com.example.data.InputState
import com.example.data.MessageType
import com.example.data.PlayerPresence
import com.example.ui.components.ChatOverlay
import com.example.ui.components.HudToastBanner
import com.example.ui.components.MiniMapCanvas
import com.example.ui.components.SpeedometerCluster
import com.example.ui.components.TelemetryTopBar
import com.example.ui.components.TouchControlsOverlay
import com.example.ui.theme.AlabasterInk
import com.example.ui.theme.CoastalTeal
import com.example.ui.theme.HorizonSky
import com.example.ui.theme.MistInk
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianGlass
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SolarAmber
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberMarkerState
import kotlin.math.cos
import kotlin.math.sin

private const val GOLDEN_OBSIDIAN_MAP_STYLE = """
[
  {"elementType":"geometry","stylers":[{"color":"#161c24"}]},
  {"elementType":"labels.text.fill","stylers":[{"color":"#9aa6b2"}]},
  {"elementType":"labels.text.stroke","stylers":[{"color":"#0e1217"}]},
  {"featureType":"road","elementType":"geometry","stylers":[{"color":"#2b3544"}]},
  {"featureType":"road.highway","elementType":"geometry","stylers":[{"color":"#4a3f28"}]},
  {"featureType":"water","elementType":"geometry","stylers":[{"color":"#0d2638"}]}
]
"""

@Composable
fun GoogleMapsDriveScreen(
    hud: GameHudSnapshot,
    cityName: String,
    settings: GameSettings,
    remotePlayers: List<PlayerPresence>,
    convoyCode: String?,
    chatMessages: List<ChatMessage>,
    chatOpen: Boolean,
    unreadChat: Int,
    onInputChange: ((InputState) -> InputState) -> Unit,
    onCycleCamera: () -> Unit,
    onToggleWalk: () -> Unit,
    onReset: () -> Unit,
    onToggle3DHorizon: () -> Unit,
    onPause: () -> Unit,
    onToggleChat: () -> Unit,
    onCycleWeather: () -> Unit,
    onSendChat: (String, MessageType) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onPause)

    val mapsKeyValid = remember {
        val k = BuildConfig.MAPS_API_KEY.trim()
        k.isNotEmpty() && !k.equals("MY_GOOGLE_MAPS_API_KEY", ignoreCase = true)
    }

    Box(modifier = modifier.fillMaxSize().background(ObsidianBg)) {
        if (mapsKeyValid) {
            val playerLatLng = LatLng(hud.playerLat, hud.playerLng)
            val bearingDeg = ((Math.toDegrees(hud.playerYaw.toDouble()).toFloat() % 360f) + 360f) % 360f
            val cameraPositionState = rememberCameraPositionState {
                position = CameraPosition.Builder()
                    .target(playerLatLng)
                    .zoom(17.2f)
                    .tilt(58f)
                    .bearing(bearingDeg)
                    .build()
            }
            val playerMarkerState = rememberMarkerState(position = playerLatLng)

            LaunchedEffect(hud.playerLat, hud.playerLng, bearingDeg) {
                playerMarkerState.position = playerLatLng
                cameraPositionState.move(
                    CameraUpdateFactory.newCameraPosition(
                        CameraPosition.Builder()
                            .target(playerLatLng)
                            .zoom(17.2f)
                            .tilt(58f)
                            .bearing(bearingDeg)
                            .build()
                    )
                )
            }

            GoogleMap(
                modifier = Modifier.fillMaxSize().testTag("google_maps_canvas"),
                cameraPositionState = cameraPositionState,
                properties = MapProperties(
                    isBuildingEnabled = true,
                    mapStyleOptions = remember { MapStyleOptions(GOLDEN_OBSIDIAN_MAP_STYLE) }
                ),
                uiSettings = MapUiSettings(
                    compassEnabled = false,
                    zoomControlsEnabled = false,
                    mapToolbarEnabled = false,
                    myLocationButtonEnabled = false
                )
            ) {
                Marker(
                    state = playerMarkerState,
                    title = settings.driverName,
                    rotation = bearingDeg,
                    flat = true,
                    icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_ORANGE)
                )
                remotePlayers.forEach { rp ->
                    val rpState = rememberMarkerState(
                        key = rp.userId,
                        position = LatLng(rp.lat, rp.lng)
                    )
                    LaunchedEffect(rp.lat, rp.lng) {
                        rpState.position = LatLng(rp.lat, rp.lng)
                    }
                    Marker(
                        state = rpState,
                        title = rp.displayName,
                        snippet = "${rp.speedKmh.toInt()} km/h",
                        flat = true,
                        icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_CYAN)
                    )
                }
            }
        } else {
            // Clean tactical city grid Canvas when Google Maps API key is not configured
            TacticalMapsFallbackCanvas(
                hud = hud,
                cityName = cityName,
                remotePlayers = remotePlayers,
                modifier = Modifier.fillMaxSize()
            )
        }

        // HUD Overlay
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TelemetryTopBar(
                    hud = hud,
                    convoyCode = convoyCode,
                    unreadChat = unreadChat,
                    onPause = onPause,
                    onToggleChat = onToggleChat,
                    onCycleWeather = onCycleWeather
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ObsidianGlass,
                        border = BorderStroke(1.dp, CoastalTeal.copy(alpha = 0.7f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Map, contentDescription = null, tint = CoastalTeal, modifier = Modifier.size(14.dp))
                            Text(
                                text = if (mapsKeyValid) "LIVE MAPS • $cityName" else "TACTICAL MAP • $cityName (Add MAPS_API_KEY for live tiles)",
                                style = MaterialTheme.typography.labelSmall,
                                color = AlabasterInk
                            )
                        }
                    }

                    ChatOverlay(
                        visible = chatOpen,
                        convoyCode = convoyCode,
                        messages = chatMessages,
                        onSend = onSendChat,
                        onClose = onToggleChat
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
                        isMapsMode = true,
                        onToggleMaps = onToggle3DHorizon
                    )
                    SpeedometerCluster(hud = hud, useMph = settings.useMph)
                }
                TouchControlsOverlay(
                    steeringMode = settings.steeringMode,
                    onFoot = hud.onFoot,
                    isMapsMode = true,
                    onInputChange = onInputChange,
                    onCycleCamera = onCycleCamera,
                    onToggleWalk = onToggleWalk,
                    onReset = onReset,
                    onToggleMaps = onToggle3DHorizon
                )
            }
        }
    }
}

@Composable
private fun TacticalMapsFallbackCanvas(
    hud: GameHudSnapshot,
    cityName: String,
    remotePlayers: List<PlayerPresence>,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.background(Color(0xFF0E141C))) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height * 0.54f)
            val scale = 2.6f
            val gridStep = 64f
            val offsetX = (-hud.playerX * scale) % gridStep
            val offsetZ = (-hud.playerZ * scale) % gridStep

            // Scrolling city block grid
            var x = offsetX
            while (x < size.width) {
                drawLine(
                    color = Color(0xFF1C2735),
                    start = Offset(x, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = 2f
                )
                x += gridStep
            }
            var y = offsetZ
            while (y < size.height) {
                drawLine(
                    color = Color(0xFF1C2735),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 2f
                )
                y += gridStep
            }

            // Road spline from simulation
            if (hud.roadTrail.size >= 2) {
                val path = Path()
                hud.roadTrail.forEachIndexed { i, pt ->
                    val px = center.x + (pt.x - hud.playerX) * scale
                    val py = center.y + (pt.z - hud.playerZ) * scale
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                drawPath(
                    path = path,
                    color = Color(0xFF2E3B4E),
                    style = Stroke(width = 36f, cap = StrokeCap.Round)
                )
                drawPath(
                    path = path,
                    color = SolarAmber.copy(alpha = 0.35f),
                    style = Stroke(width = 4f, cap = StrokeCap.Round)
                )
            }

            // Remote players
            remotePlayers.forEach { rp ->
                val rx = center.x + (rp.posX.toFloat() - hud.playerX) * scale
                val ry = center.y + (rp.posZ.toFloat() - hud.playerZ) * scale
                drawCircle(HorizonSky.copy(alpha = 0.3f), radius = 18f, center = Offset(rx, ry))
                drawCircle(HorizonSky, radius = 8f, center = Offset(rx, ry))
            }

            // Player vehicle chevron
            val yawDeg = Math.toDegrees(hud.playerYaw.toDouble()).toFloat()
            rotate(degrees = -yawDeg, pivot = center) {
                val arrow = Path().apply {
                    moveTo(center.x, center.y - 18f)
                    lineTo(center.x - 11f, center.y + 13f)
                    lineTo(center.x, center.y + 6f)
                    lineTo(center.x + 11f, center.y + 13f)
                    close()
                }
                drawPath(arrow, color = SolarAmber)
                drawPath(arrow, color = ObsidianBg, style = Stroke(width = 2.5f))
            }

            // Subtle compass ring
            val ringRadius = 118f
            val northRad = (-hud.playerYaw - Math.PI / 2.0)
            drawCircle(
                color = SlateBorder.copy(alpha = 0.4f),
                radius = ringRadius,
                center = center,
                style = Stroke(width = 1.5f)
            )
            drawCircle(
                color = CoastalTeal,
                radius = 4f,
                center = Offset(
                    center.x + (cos(northRad) * ringRadius).toFloat(),
                    center.y + (sin(northRad) * ringRadius).toFloat()
                )
            )
        }

        Text(
            text = String.format("%s • %.4f, %.4f", cityName.uppercase(), hud.playerLat, hud.playerLng),
            style = MaterialTheme.typography.labelSmall,
            color = MistInk.copy(alpha = 0.65f),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(top = 128.dp)
        )
    }
}
