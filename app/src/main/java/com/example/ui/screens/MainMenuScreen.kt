package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.BiomeType
import com.example.data.GameMode
import com.example.data.VehicleType
import com.example.ui.theme.AlabasterInk
import com.example.ui.theme.CoastalTeal
import com.example.ui.theme.MistInk
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianGlass
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.SolarAmberGlow

@Composable
fun MainMenuScreen(
    selectedVehicle: VehicleType,
    selectedBiome: BiomeType,
    selectedMode: GameMode,
    activeConvoyCode: String?,
    discoveredCount: Int,
    onPlay: () -> Unit,
    onOpenAiWorlds: () -> Unit,
    onOpenMapsDrive: () -> Unit,
    onOpenMultiplayer: () -> Unit,
    onOpenGarage: () -> Unit,
    onOpenWorldSelect: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    0.0f to ObsidianBg.copy(alpha = 0.88f),
                    0.48f to ObsidianBg.copy(alpha = 0.45f),
                    1.0f to Color.Transparent
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // Subtle editorial vignette at top/bottom for crisp readability over live 3D sky
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to ObsidianBg.copy(alpha = 0.45f),
                        0.3f to Color.Transparent,
                        0.82f to Color.Transparent,
                        1.0f to ObsidianBg.copy(alpha = 0.65f)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar: status pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = ObsidianGlass,
                    border = BorderStroke(1.dp, SlateBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(SolarAmber, CircleShape)
                        )
                        Text(
                            text = "${selectedBiome.title.uppercase()} • ${selectedMode.title.uppercase()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AlabasterInk
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (activeConvoyCode != null) {
                        Surface(
                            shape = CircleShape,
                            color = CoastalTeal.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, CoastalTeal)
                        ) {
                            Text(
                                text = "CONVOY $activeConvoyCode",
                                style = MaterialTheme.typography.labelSmall,
                                color = CoastalTeal,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = ObsidianGlass,
                        border = BorderStroke(1.dp, SlateBorder)
                    ) {
                        Text(
                            text = "$discoveredCount FOUND",
                            style = MaterialTheme.typography.labelSmall,
                            color = SolarAmberGlow,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Main Hero Title & Action Column
            Column(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "OPEN-WORLD DRIVING",
                    style = MaterialTheme.typography.labelLarge,
                    color = SolarAmber
                )
                Text(
                    text = "INFINITE\nHORIZONS",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 52.sp,
                        lineHeight = 50.sp
                    ),
                    color = AlabasterInk
                )
                Text(
                    text = "Active Ride: ${selectedVehicle.title} (${selectedVehicle.category})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MistInk
                )

                // Hero preview card strip with bundled coastal image
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianGlass,
                    border = BorderStroke(1.dp, SlateBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (!LocalInspectionMode.current) {
                            AsyncImage(
                                model = R.drawable.img_hero_coastal,
                                contentDescription = "Golden hour coastal highway preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .alpha(0.55f)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(ObsidianBg.copy(alpha = 0.85f), Color.Transparent)
                                    )
                                )
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "GOLDEN HOUR SESSION",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SolarAmberGlow
                                )
                                Text(
                                    text = "${selectedBiome.title} • Live Weather & Traffic",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = AlabasterInk
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Primary CTA
                Button(
                    onClick = onPlay,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("menu_play_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SolarAmber,
                        contentColor = ObsidianBg
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "PLAY NOW",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                // AI Worlds (Genie 4) highlight button
                Button(
                    onClick = onOpenAiWorlds,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("menu_ai_worlds_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CoastalTeal.copy(alpha = 0.22f),
                        contentColor = CoastalTeal
                    ),
                    border = BorderStroke(1.5.dp, CoastalTeal)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "AI WORLDS • GENIE 4 STUDIO",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                // Secondary navigation grid
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MenuTileButton(
                        icon = Icons.Default.Map,
                        label = "MAPS DRIVE",
                        tag = "menu_maps_button",
                        modifier = Modifier.weight(1f),
                        onClick = onOpenMapsDrive
                    )
                    MenuTileButton(
                        icon = Icons.Default.Groups,
                        label = "CONVOYS",
                        tag = "menu_multiplayer_button",
                        modifier = Modifier.weight(1f),
                        onClick = onOpenMultiplayer
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MenuTileButton(
                        icon = Icons.Default.DirectionsCar,
                        label = "GARAGE",
                        tag = "menu_garage_button",
                        modifier = Modifier.weight(1f),
                        onClick = onOpenGarage
                    )
                    MenuTileButton(
                        icon = Icons.Default.Public,
                        label = "WORLDS",
                        tag = "menu_worlds_button",
                        modifier = Modifier.weight(1f),
                        onClick = onOpenWorldSelect
                    )
                    MenuTileButton(
                        icon = Icons.Default.Settings,
                        label = "SETTINGS",
                        tag = "menu_settings_button",
                        modifier = Modifier.weight(1f),
                        onClick = onOpenSettings
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun MenuTileButton(
    icon: ImageVector,
    label: String,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, SlateBorder),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = ObsidianGlass,
            contentColor = AlabasterInk
        ),
        modifier = modifier
            .height(50.dp)
            .testTag(tag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = SolarAmberGlow,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
            maxLines = 1
        )
    }
}
