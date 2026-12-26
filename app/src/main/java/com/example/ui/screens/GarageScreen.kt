package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.data.GARAGE_PAINTS
import com.example.data.VehicleCustomization
import com.example.data.VehicleType
import com.example.ui.theme.AlabasterInk
import com.example.ui.theme.CoastalTeal
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.MistInk
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianGlass
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SolarAmber
import kotlin.math.roundToInt

@Composable
fun GarageScreen(
    selectedVehicle: VehicleType,
    customizations: Map<VehicleType, VehicleCustomization>,
    onSelectVehicle: (VehicleType) -> Unit,
    onRotateTurntable: (Float) -> Unit,
    onSelectPaint: (Long) -> Unit,
    onToggleSpoiler: () -> Unit,
    onUpgradeEngine: () -> Unit,
    onUpgradeTires: () -> Unit,
    onRepairRefuel: () -> Unit,
    onDriveNow: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val custom = customizations[selectedVehicle] ?: VehicleCustomization(selectedVehicle)

    Box(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // Upper interactive drag-to-orbit turntable zone over the live 3D car
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { _, dragAmount ->
                        onRotateTurntable(dragAmount)
                    }
                }
        )

        // Top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = ObsidianGlass,
                border = BorderStroke(1.dp, SlateBorder)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("garage_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to menu",
                        tint = AlabasterInk
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = ObsidianGlass,
                border = BorderStroke(1.dp, SlateBorder)
            ) {
                Text(
                    text = "GARAGE • DRAG TO ORBIT",
                    style = MaterialTheme.typography.labelLarge,
                    color = SolarAmber,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }

            Button(
                onClick = onDriveNow,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SolarAmber, contentColor = ObsidianBg),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("garage_drive_button")
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("DRIVE", style = MaterialTheme.typography.labelLarge)
            }
        }

        // Bottom customization panel
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = ObsidianBg.copy(alpha = 0.90f),
            border = BorderStroke(1.dp, SlateBorder)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Vehicle selector cards
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    items(VehicleType.entries) { type ->
                        val active = type == selectedVehicle
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) SolarAmber.copy(alpha = 0.18f) else SlateElevated.copy(alpha = 0.65f),
                            border = BorderStroke(if (active) 1.5.dp else 1.dp, if (active) SolarAmber else SlateBorder),
                            modifier = Modifier
                                .width(138.dp)
                                .testTag("garage_vehicle_${type.name.lowercase()}")
                                .clickable { onSelectVehicle(type) }
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = type.category.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) SolarAmber else MistInk
                                )
                                Text(
                                    text = type.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = AlabasterInk,
                                    maxLines = 1
                                )
                                Text(
                                    text = "${type.topSpeedKmh.roundToInt()} km/h",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CoastalTeal
                                )
                            }
                        }
                    }
                }

                // Spec stat bars
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val speedNorm = ((selectedVehicle.topSpeedKmh + (custom.engineLevel - 1) * 14f) / 370f).coerceIn(0f, 1f)
                    val accelNorm = ((selectedVehicle.accelForce + (custom.engineLevel - 1) * 2.2f) / 29f).coerceIn(0f, 1f)
                    val gripNorm = ((selectedVehicle.handling + (custom.tireLevel - 1) * 0.1f) / 1.45f).coerceIn(0f, 1f)
                    StatBar("TOP SPEED", speedNorm, SolarAmber, Modifier.weight(1f))
                    StatBar("ACCEL", accelNorm, CoastalTeal, Modifier.weight(1f))
                    StatBar("HANDLING", gripNorm, EmeraldOk, Modifier.weight(1f))
                }

                // Paint swatches
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("PAINT", style = MaterialTheme.typography.labelMedium, color = MistInk)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        GARAGE_PAINTS.forEach { swatch ->
                            val picked = swatch.argb == custom.paintHex
                            Surface(
                                shape = CircleShape,
                                color = Color(swatch.argb),
                                border = BorderStroke(if (picked) 2.5.dp else 1.dp, if (picked) AlabasterInk else SlateBorder),
                                modifier = Modifier
                                    .size(32.dp)
                                    .semantics { contentDescription = "Paint ${swatch.name}" }
                                    .testTag("garage_paint_${swatch.name.lowercase().replace(" ", "_")}")
                                    .clickable { onSelectPaint(swatch.argb) }
                            ) {
                                if (picked) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = if (swatch.argb == 0xFFE5E7EBL) ObsidianBg else AlabasterInk,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Upgrades & Service row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = custom.spoilerEnabled,
                        onClick = onToggleSpoiler,
                        label = { Text(if (custom.spoilerEnabled) "Spoiler ON" else "Spoiler OFF") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SolarAmber.copy(alpha = 0.22f),
                            selectedLabelColor = SolarAmber
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("garage_spoiler_chip")
                    )
                    OutlinedButton(
                        onClick = onUpgradeEngine,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("garage_engine_button")
                    ) {
                        Icon(Icons.Default.Speed, contentDescription = null, tint = SolarAmber, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("ENG L${custom.engineLevel}", style = MaterialTheme.typography.labelMedium, color = AlabasterInk)
                    }
                    OutlinedButton(
                        onClick = onUpgradeTires,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("garage_tires_button")
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = null, tint = CoastalTeal, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("TIRE L${custom.tireLevel}", style = MaterialTheme.typography.labelMedium, color = AlabasterInk)
                    }
                }

                // Repair & Refuel
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Fuel ${custom.fuel.roundToInt()}/${selectedVehicle.fuelCapacity.roundToInt()}L • Condition ${custom.condition.roundToInt()}%",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MistInk
                    )
                    OutlinedButton(
                        onClick = onRepairRefuel,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, EmeraldOk),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("garage_service_button")
                    ) {
                        Icon(Icons.Default.Build, contentDescription = null, tint = EmeraldOk, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("SERVICE", style = MaterialTheme.typography.labelMedium, color = EmeraldOk)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatBar(label: String, fraction: Float, color: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MistInk)
        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = color,
            trackColor = SlateElevated
        )
    }
}
