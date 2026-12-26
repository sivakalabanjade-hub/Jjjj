package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Map
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.GameHudSnapshot
import com.example.data.MarkerKind
import com.example.ui.theme.AlabasterInk
import com.example.ui.theme.CaliperRed
import com.example.ui.theme.CoastalTeal
import com.example.ui.theme.HorizonSky
import com.example.ui.theme.ObsidianGlass
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.SolarAmberGlow
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun MiniMapCanvas(
    hud: GameHudSnapshot,
    isMapsMode: Boolean,
    onToggleMaps: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 112.dp
) {
    Surface(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .testTag("minimap_toggle_button")
            .semantics {
                contentDescription = if (isMapsMode) {
                    "Mini-map radar. Tap to switch to 3D Horizon view."
                } else {
                    "Mini-map radar. Tap to open live Google Maps view."
                }
            }
            .clickable(onClick = onToggleMaps),
        shape = CircleShape,
        color = ObsidianGlass,
        border = BorderStroke(1.5.dp, SlateBorder)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(this.size.width / 2f, this.size.height / 2f)
                val radius = this.size.minDimension / 2f - 4f
                val worldRange = 165f
                val scale = radius / worldRange

                // Subtle radar rings
                drawCircle(
                    color = SlateBorder.copy(alpha = 0.45f),
                    radius = radius * 0.35f,
                    center = center,
                    style = Stroke(width = 1f)
                )
                drawCircle(
                    color = SlateBorder.copy(alpha = 0.45f),
                    radius = radius * 0.7f,
                    center = center,
                    style = Stroke(width = 1f)
                )

                val yawDeg = Math.toDegrees(hud.playerYaw.toDouble()).toFloat()
                rotate(degrees = yawDeg, pivot = center) {
                    // Road trail
                    if (hud.roadTrail.size >= 2) {
                        val path = Path()
                        hud.roadTrail.forEachIndexed { idx, pt ->
                            val rx = center.x + (pt.x - hud.playerX) * scale
                            val ry = center.y + (pt.z - hud.playerZ) * scale
                            if (idx == 0) path.moveTo(rx, ry) else path.lineTo(rx, ry)
                        }
                        drawPath(
                            path = path,
                            color = AlabasterInk.copy(alpha = 0.38f),
                            style = Stroke(
                                width = 6f,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }

                    // Markers
                    hud.markers.forEach { marker ->
                        val dx = (marker.x - hud.playerX) * scale
                        val dz = (marker.z - hud.playerZ) * scale
                        val distSq = dx * dx + dz * dz
                        val clampedPos = if (distSq > (radius - 6f) * (radius - 6f)) {
                            val d = kotlin.math.sqrt(distSq).coerceAtLeast(1f)
                            val f = (radius - 7f) / d
                            Offset(center.x + dx * f, center.y + dz * f)
                        } else {
                            Offset(center.x + dx, center.y + dz)
                        }

                        when (marker.kind) {
                            MarkerKind.TRAFFIC -> drawCircle(
                                color = AlabasterInk.copy(alpha = 0.42f),
                                radius = 2.6f,
                                center = clampedPos
                            )
                            MarkerKind.REMOTE_PLAYER -> {
                                drawCircle(
                                    color = HorizonSky.copy(alpha = 0.35f),
                                    radius = 8f,
                                    center = clampedPos
                                )
                                drawCircle(
                                    color = HorizonSky,
                                    radius = 4.6f,
                                    center = clampedPos
                                )
                            }
                            MarkerKind.GAS -> drawCircle(
                                color = SolarAmber,
                                radius = 4.8f,
                                center = clampedPos
                            )
                            MarkerKind.GARAGE -> drawCircle(
                                color = CoastalTeal,
                                radius = 5.0f,
                                center = clampedPos
                            )
                            MarkerKind.LANDMARK -> drawCircle(
                                color = SolarAmberGlow,
                                radius = 3.8f,
                                center = clampedPos
                            )
                            MarkerKind.CHECKPOINT -> drawCircle(
                                color = CaliperRed,
                                radius = 5.6f,
                                center = clampedPos
                            )
                            MarkerKind.WAYPOINT -> drawCircle(
                                color = Color(0xFFA855F7),
                                radius = 5.2f,
                                center = clampedPos
                            )
                            MarkerKind.PLAYER_CAR -> drawCircle(
                                color = SolarAmber,
                                radius = 5.0f,
                                center = clampedPos,
                                style = Stroke(width = 2.2f)
                            )
                        }
                    }
                }

                // North indicator on rim
                val northRad = (-hud.playerYaw - PI / 2.0)
                val nx = center.x + (cos(northRad) * (radius - 6f)).toFloat()
                val ny = center.y + (sin(northRad) * (radius - 6f)).toFloat()
                drawCircle(color = CaliperRed, radius = 3.2f, center = Offset(nx, ny))

                // Player directional arrow at center
                val arrow = Path().apply {
                    moveTo(center.x, center.y - 8f)
                    lineTo(center.x - 5.5f, center.y + 6f)
                    lineTo(center.x, center.y + 3f)
                    lineTo(center.x + 5.5f, center.y + 6f)
                    close()
                }
                drawPath(path = arrow, color = SolarAmber)
            }

            // Corner pill hint
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 5.dp),
                shape = CircleShape,
                color = SlateBorder.copy(alpha = 0.85f)
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isMapsMode) "3D VIEW" else "MAPS",
                        style = MaterialTheme.typography.labelSmall,
                        color = AlabasterInk
                    )
                }
            }
            if (isMapsMode) {
                Icon(
                    imageVector = Icons.Default.Map,
                    contentDescription = null,
                    tint = CoastalTeal.copy(alpha = 0.65f),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 4.dp)
                        .size(12.dp)
                )
            }
        }
    }
}
