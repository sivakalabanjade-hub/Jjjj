package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.R
import com.example.data.BiomeType
import com.example.data.CITY_PRESETS
import com.example.data.CityPreset
import com.example.data.GameMode
import com.example.ui.theme.AlabasterInk
import com.example.ui.theme.CoastalTeal
import com.example.ui.theme.MistInk
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianGlass
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SolarAmber
import com.google.android.gms.location.LocationServices

@Composable
fun WorldSelectScreen(
    selectedBiome: BiomeType,
    selectedMode: GameMode,
    selectedCity: CityPreset,
    bestTimes: Map<String, Float>,
    onSelectBiome: (BiomeType) -> Unit,
    onSelectMode: (GameMode) -> Unit,
    onSelectCity: (CityPreset) -> Unit,
    onJumpToCoords: (String, Double, Double) -> Unit,
    onLaunchDrive: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var gpsStatus by remember { mutableStateOf<String?>(null) }

    @SuppressLint("MissingPermission")
    fun fetchCoarseLocation() {
        gpsStatus = "Finding your city..."
        LocationServices.getFusedLocationProviderClient(context).lastLocation
            .addOnSuccessListener { loc ->
                if (loc != null) {
                    gpsStatus = "Located ${String.format("%.2f, %.2f", loc.latitude, loc.longitude)}"
                    onJumpToCoords("My City", loc.latitude, loc.longitude)
                } else {
                    gpsStatus = "No recent location cached — pick a city below."
                }
            }
            .addOnFailureListener {
                gpsStatus = "Location unavailable — pick a city below."
            }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            fetchCoarseLocation()
        } else {
            gpsStatus = "Location permission declined — choose a city preset."
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg.copy(alpha = 0.86f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = ObsidianGlass,
                        border = BorderStroke(1.dp, SlateBorder)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("worlds_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = AlabasterInk
                            )
                        }
                    }
                    Column {
                        Text("WORLD SELECTION", style = MaterialTheme.typography.headlineMedium, color = AlabasterInk)
                        Text("Choose a mode, biome, or real-world city", style = MaterialTheme.typography.bodyMedium, color = MistInk)
                    }
                }

                Button(
                    onClick = onLaunchDrive,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SolarAmber, contentColor = ObsidianBg),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("worlds_launch_button")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("LAUNCH", style = MaterialTheme.typography.labelLarge)
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Game Modes
                SectionLabel("GAME MODES (7)")
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    items(GameMode.entries) { mode ->
                        val active = mode == selectedMode
                        val best = bestTimes["${selectedBiome.name}_${mode.name}"]
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) SolarAmber.copy(alpha = 0.2f) else SlateElevated.copy(alpha = 0.72f),
                            border = BorderStroke(if (active) 1.5.dp else 1.dp, if (active) SolarAmber else SlateBorder),
                            modifier = Modifier
                                .width(184.dp)
                                .testTag("mode_card_${mode.name.lowercase()}")
                                .clickable { onSelectMode(mode) }
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = mode.title.uppercase(),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (active) SolarAmber else AlabasterInk
                                )
                                Text(
                                    text = mode.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MistInk,
                                    maxLines = 2
                                )
                                if (best != null) {
                                    Text(
                                        text = String.format("Best: %.1fs", best),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CoastalTeal
                                    )
                                }
                            }
                        }
                    }
                }

                // Biomes
                SectionLabel("OPEN-WORLD BIOMES & GOOGLE MAPS")
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    items(BiomeType.entries) { biome ->
                        val active = biome == selectedBiome
                        val imageRes = when (biome) {
                            BiomeType.CITY, BiomeType.REAL_WORLD_MAPS -> R.drawable.img_biome_city
                            BiomeType.MOUNTAIN, BiomeType.FOREST -> R.drawable.img_biome_mountain
                            BiomeType.DESERT -> R.drawable.img_biome_desert
                            else -> R.drawable.img_hero_coastal
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = SlateElevated,
                            border = BorderStroke(if (active) 2.dp else 1.dp, if (active) CoastalTeal else SlateBorder),
                            modifier = Modifier
                                .width(204.dp)
                                .height(118.dp)
                                .testTag("biome_card_${biome.name.lowercase()}")
                                .clickable { onSelectBiome(biome) }
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                if (!LocalInspectionMode.current) {
                                    AsyncImage(
                                        model = imageRes,
                                        contentDescription = biome.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .alpha(if (active) 0.78f else 0.50f)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color.Transparent, ObsidianBg.copy(alpha = 0.92f))
                                            )
                                        )
                                )
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(12.dp)
                                ) {
                                    Text(
                                        text = biome.title,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = if (active) CoastalTeal else AlabasterInk
                                    )
                                    Text(
                                        text = biome.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MistInk,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // Real-World Cities + GPS Jump
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionLabel("REAL-WORLD GOOGLE MAPS CITIES")
                    OutlinedButton(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) fetchCoarseLocation() else permLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, CoastalTeal),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("worlds_my_city_button")
                    ) {
                        Icon(Icons.Default.MyLocation, contentDescription = null, tint = CoastalTeal, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("MY CITY", style = MaterialTheme.typography.labelMedium, color = CoastalTeal)
                    }
                }

                if (gpsStatus != null) {
                    Text(gpsStatus.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = CoastalTeal)
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    items(CITY_PRESETS) { city ->
                        val active = city.id == selectedCity.id && selectedBiome == BiomeType.REAL_WORLD_MAPS
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) CoastalTeal.copy(alpha = 0.22f) else SlateElevated.copy(alpha = 0.7f),
                            border = BorderStroke(1.dp, if (active) CoastalTeal else SlateBorder),
                            modifier = Modifier
                                .testTag("city_chip_${city.id}")
                                .clickable { onSelectCity(city) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.LocationOn, contentDescription = null, tint = if (active) CoastalTeal else SolarAmber, modifier = Modifier.size(16.dp))
                                Column {
                                    Text(city.name, style = MaterialTheme.typography.titleMedium, color = AlabasterInk)
                                    Text(city.country, style = MaterialTheme.typography.labelSmall, color = MistInk)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = SolarAmber
    )
}
