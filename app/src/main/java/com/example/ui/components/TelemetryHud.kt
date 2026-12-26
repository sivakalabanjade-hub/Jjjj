package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CameraMode
import com.example.data.GameHudSnapshot
import com.example.data.WeatherType
import com.example.ui.theme.AlabasterInk
import com.example.ui.theme.CaliperRed
import com.example.ui.theme.CoastalTeal
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.MistInk
import com.example.ui.theme.ObsidianGlass
import com.example.ui.theme.ObsidianSoft
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.SolarAmberGlow
import kotlin.math.roundToInt

@Composable
fun TelemetryTopBar(
    hud: GameHudSnapshot,
    convoyCode: String?,
    unreadChat: Int,
    onPause: () -> Unit,
    onToggleChat: () -> Unit,
    onCycleWeather: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        // Left cluster: Time, Weather, Distance, Convoy
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Time & Weather pill
                Surface(
                    onClick = onCycleWeather,
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianGlass,
                    border = BorderStroke(1.dp, SlateBorder),
                    modifier = Modifier.testTag("hud_weather_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val timeIcon = when {
                            hud.timeOfDayHours in 6f..16.5f -> Icons.Default.WbSunny
                            hud.timeOfDayHours in 16.5f..19.8f -> Icons.Default.WbTwilight
                            else -> Icons.Default.Cloud
                        }
                        Icon(
                            imageVector = timeIcon,
                            contentDescription = "Time and weather",
                            tint = if (hud.weather == WeatherType.RAIN || hud.weather == WeatherType.THUNDERSTORM) CoastalTeal else SolarAmber,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = formatClock(hud.timeOfDayHours),
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                            color = AlabasterInk
                        )
                        Text(
                            text = "• ${hud.weather.title}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MistInk
                        )
                    }
                }

                // Fuel & Condition pill
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianGlass,
                    border = BorderStroke(1.dp, SlateBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val fuelFrac = (hud.fuel / hud.maxFuel.coerceAtLeast(1f)).coerceIn(0f, 1f)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocalGasStation,
                                contentDescription = "Fuel level",
                                tint = if (fuelFrac < 0.2f) CaliperRed else SolarAmber,
                                modifier = Modifier.size(14.dp)
                            )
                            LinearProgressIndicator(
                                progress = { fuelFrac },
                                modifier = Modifier
                                    .width(42.dp)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = if (fuelFrac < 0.2f) CaliperRed else SolarAmber,
                                trackColor = SlateElevated
                            )
                        }
                        val condPct = hud.condition.roundToInt().coerceIn(0, 100)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Build,
                                contentDescription = "Vehicle condition",
                                tint = when {
                                    condPct < 35 -> CaliperRed
                                    condPct < 70 -> SolarAmber
                                    else -> EmeraldOk
                                },
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "$condPct%",
                                style = MaterialTheme.typography.labelMedium,
                                color = AlabasterInk
                            )
                        }
                    }
                }
            }

            // Secondary telemetry row: Distance, Checkpoints, Convoy
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = ObsidianSoft,
                    border = BorderStroke(1.dp, SlateBorder.copy(alpha = 0.7f))
                ) {
                    Text(
                        text = String.format("%.1f km", hud.distanceKm),
                        style = MaterialTheme.typography.labelMedium,
                        color = AlabasterInk,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                if (hud.totalCheckpoints > 0) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = ObsidianSoft,
                        border = BorderStroke(1.dp, SolarAmber.copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Flag,
                                contentDescription = "Checkpoint progress",
                                tint = SolarAmber,
                                modifier = Modifier.size(12.dp)
                            )
                            val timerTxt = if (hud.timerSeconds > 0f) " • ${formatTimer(hud.timerSeconds)}" else ""
                            Text(
                                text = "${hud.activeCheckpointIndex}/${hud.totalCheckpoints}$timerTxt",
                                style = MaterialTheme.typography.labelMedium,
                                color = AlabasterInk
                            )
                        }
                    }
                }

                if (convoyCode != null) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = CoastalTeal.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, CoastalTeal)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (hud.convoyLeaderBearingDeg != null) {
                                Icon(
                                    imageVector = Icons.Default.Navigation,
                                    contentDescription = "Convoy leader direction",
                                    tint = CoastalTeal,
                                    modifier = Modifier
                                        .size(12.dp)
                                        .rotate(hud.convoyLeaderBearingDeg - Math.toDegrees(hud.playerYaw.toDouble()).toFloat())
                                )
                            }
                            val distTxt = hud.convoyLeaderDistanceM?.let { " • ${it.roundToInt()}m" } ?: ""
                            Text(
                                text = "CONVOY $convoyCode$distTxt",
                                style = MaterialTheme.typography.labelSmall,
                                color = CoastalTeal
                            )
                        }
                    }
                }
            }
        }

        // Right cluster: Chat & Pause buttons (48dp touch targets)
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (convoyCode != null) {
                Surface(
                    shape = CircleShape,
                    color = ObsidianGlass,
                    border = BorderStroke(1.dp, SlateBorder)
                ) {
                    IconButton(
                        onClick = onToggleChat,
                        modifier = Modifier.testTag("hud_chat_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadChat > 0) {
                                    Badge(containerColor = SolarAmber, contentColor = ObsidianGlass) {
                                        Text("$unreadChat")
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Chat,
                                contentDescription = "Open convoy chat",
                                tint = AlabasterInk
                            )
                        }
                    }
                }
            }
            Surface(
                shape = CircleShape,
                color = ObsidianGlass,
                border = BorderStroke(1.dp, SlateBorder)
            ) {
                IconButton(
                    onClick = onPause,
                    modifier = Modifier.testTag("hud_pause_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Pause,
                        contentDescription = "Pause game",
                        tint = AlabasterInk
                    )
                }
            }
        }
    }
}

@Composable
fun SpeedometerCluster(
    hud: GameHudSnapshot,
    useMph: Boolean,
    modifier: Modifier = Modifier
) {
    val speedValue = if (useMph) (hud.speedKmh * 0.621371f).roundToInt() else hud.speedKmh.roundToInt()
    val unitLabel = if (useMph) "MPH" else "KM/H"
    val rpmFrac = ((hud.rpm - 800f) / (hud.maxRpm - 800f).coerceAtLeast(1000f)).coerceIn(0f, 1f)
    val gearLabel = when {
        hud.onFoot -> "W"
        hud.gear < 0 -> "R"
        else -> hud.gear.toString()
    }

    Surface(
        modifier = modifier.size(116.dp),
        shape = CircleShape,
        color = ObsidianGlass,
        border = BorderStroke(1.5.dp, if (hud.drifting) SolarAmber else SlateBorder)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize().padding(7.dp)) {
                val stroke = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                val arcSize = Size(size.width, size.height)
                drawArc(
                    color = SlateElevated,
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    topLeft = Offset.Zero,
                    size = arcSize,
                    style = stroke
                )
                drawArc(
                    brush = Brush.sweepGradient(
                        0.0f to CoastalTeal,
                        0.5f to SolarAmber,
                        0.85f to CaliperRed,
                        1.0f to CaliperRed
                    ),
                    startAngle = 135f,
                    sweepAngle = 270f * rpmFrac,
                    useCenter = false,
                    topLeft = Offset.Zero,
                    size = arcSize,
                    style = stroke
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "$speedValue",
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 34.sp,
                    lineHeight = 34.sp,
                    color = AlabasterInk
                )
                Text(
                    text = unitLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MistInk
                )
                Spacer(modifier = Modifier.height(2.dp))
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = if (hud.drifting) SolarAmber else SlateElevated
                ) {
                    Text(
                        text = if (hud.drifting) "DRIFT • $gearLabel" else "G$gearLabel",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (hud.drifting) ObsidianGlass else SolarAmberGlow,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun HudToastBanner(
    message: String?,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = !message.isNullOrBlank(),
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = ObsidianGlass,
            border = BorderStroke(1.dp, SolarAmber.copy(alpha = 0.75f))
        ) {
            Text(
                text = message.orEmpty(),
                style = MaterialTheme.typography.labelMedium,
                color = AlabasterInk,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
fun CockpitOverlay(
    cameraMode: CameraMode,
    onFoot: Boolean,
    steerAngle: Float,
    modifier: Modifier = Modifier
) {
    if (cameraMode != CameraMode.COCKPIT || onFoot) return
    Box(modifier = modifier.fillMaxSize()) {
        // Subtle dashboard bar at bottom
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(84.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color(0xCC0A0E14), Color(0xFF0A0E14))
                    )
                )
        )
        // Minimal steering wheel rim
        Canvas(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 0.dp)
                .size(210.dp, 115.dp)
        ) {
            val wheelCenter = Offset(size.width / 2f, size.height + 28f)
            val wheelRadius = size.width * 0.42f
            drawCircle(
                color = Color(0xCC1E242D),
                radius = wheelRadius,
                center = wheelCenter,
                style = Stroke(width = 24f)
            )
            drawCircle(
                color = SolarAmber.copy(alpha = 0.85f),
                radius = wheelRadius,
                center = Offset(
                    wheelCenter.x + (kotlin.math.sin(steerAngle) * 28f),
                    wheelCenter.y
                ),
                style = Stroke(width = 2f)
            )
            // Center top marker
            val markX = wheelCenter.x + kotlin.math.sin(-steerAngle * 1.4f) * wheelRadius
            val markY = wheelCenter.y - kotlin.math.cos(-steerAngle * 1.4f) * wheelRadius
            drawCircle(color = SolarAmber, radius = 6f, center = Offset(markX, markY))
        }
    }
}

private fun formatClock(hours: Float): String {
    val wrapped = ((hours % 24f) + 24f) % 24f
    val h = wrapped.toInt()
    val m = ((wrapped - h) * 60f).toInt().coerceIn(0, 59)
    return String.format("%02d:%02d", h, m)
}

private fun formatTimer(seconds: Float): String {
    val total = seconds.coerceAtLeast(0f)
    val mins = (total / 60f).toInt()
    val secs = total - mins * 60f
    return String.format("%d:%04.1f", mins, secs)
}
