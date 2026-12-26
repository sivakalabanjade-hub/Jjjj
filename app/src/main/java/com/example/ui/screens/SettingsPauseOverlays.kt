package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.GameSettings
import com.example.data.GraphicsQuality
import com.example.data.SteeringMode
import com.example.data.WeatherType
import com.example.data.network.signOutFromGoogle
import com.example.ui.theme.AlabasterInk
import com.example.ui.theme.CaliperRed
import com.example.ui.theme.CoastalTeal
import com.example.ui.theme.MistInk
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianGlass
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SolarAmber
import com.google.firebase.auth.FirebaseUser

@Composable
fun PauseMenuOverlay(
    weather: WeatherType,
    timeOfDayHours: Float,
    inConvoy: Boolean,
    onResume: () -> Unit,
    onSetWeather: (WeatherType) -> Unit,
    onSetTimeOfDay: (Float) -> Unit,
    onCycleCamera: () -> Unit,
    onOpenGarage: () -> Unit,
    onLeaveConvoy: () -> Unit,
    onMainMenu: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onResume)
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg.copy(alpha = 0.78f))
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = ObsidianGlass,
            border = BorderStroke(1.dp, SlateBorder),
            modifier = Modifier
                .padding(20.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("PAUSED", style = MaterialTheme.typography.headlineLarge, color = SolarAmber)

                Text("WEATHER", style = MaterialTheme.typography.labelMedium, color = MistInk)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    items(WeatherType.entries) { w ->
                        FilterChip(
                            selected = w == weather,
                            onClick = { onSetWeather(w) },
                            label = { Text(w.title) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CoastalTeal.copy(alpha = 0.25f),
                                selectedLabelColor = CoastalTeal
                            ),
                            modifier = Modifier.testTag("pause_weather_${w.name.lowercase()}")
                        )
                    }
                }

                Column {
                    val h = timeOfDayHours.toInt()
                    val m = ((timeOfDayHours - h) * 60f).toInt().coerceIn(0, 59)
                    Text(
                        text = String.format("TIME OF DAY • %02d:%02d", h, m),
                        style = MaterialTheme.typography.labelMedium,
                        color = MistInk
                    )
                    Slider(
                        value = timeOfDayHours,
                        onValueChange = onSetTimeOfDay,
                        valueRange = 0f..23.9f,
                        colors = SliderDefaults.colors(
                            thumbColor = SolarAmber,
                            activeTrackColor = SolarAmber,
                            inactiveTrackColor = SlateElevated
                        )
                    )
                }

                Button(
                    onClick = onResume,
                    colors = ButtonDefaults.buttonColors(containerColor = SolarAmber, contentColor = ObsidianBg),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("pause_resume_button")
                ) {
                    Text("RESUME DRIVE", style = MaterialTheme.typography.labelLarge)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onCycleCamera,
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("CAMERA", color = AlabasterInk)
                    }
                    OutlinedButton(
                        onClick = onOpenGarage,
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("GARAGE", color = AlabasterInk)
                    }
                }

                if (inConvoy) {
                    OutlinedButton(
                        onClick = onLeaveConvoy,
                        border = BorderStroke(1.dp, CaliperRed),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("LEAVE CONVOY", color = CaliperRed)
                    }
                }

                OutlinedButton(
                    onClick = onMainMenu,
                    border = BorderStroke(1.dp, SlateBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pause_menu_button")
                ) {
                    Text("MAIN MENU", color = MistInk)
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    settings: GameSettings,
    currentUser: FirebaseUser?,
    onUpdateSettings: ((GameSettings) -> GameSettings) -> Unit,
    onCleanupBeforeSignOut: suspend () -> Unit,
    onAuthUpdated: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = CredentialManager.create(context)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg.copy(alpha = 0.92f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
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
                        modifier = Modifier.testTag("settings_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = AlabasterInk)
                    }
                }
                Text("SETTINGS", style = MaterialTheme.typography.headlineMedium, color = AlabasterInk)
            }

            SettingsCard("GRAPHICS QUALITY") {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    GraphicsQuality.entries.forEachIndexed { idx, q ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(idx, GraphicsQuality.entries.size),
                            selected = settings.graphicsQuality == q,
                            onClick = { onUpdateSettings { it.copy(graphicsQuality = q) } },
                            label = { Text(q.title, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("settings_quality_${q.name.lowercase()}")
                        )
                    }
                }
            }

            SettingsCard("CONTROLS & UNITS") {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SteeringMode.entries.forEachIndexed { idx, sm ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(idx, SteeringMode.entries.size),
                            selected = settings.steeringMode == sm,
                            onClick = { onUpdateSettings { it.copy(steeringMode = sm) } },
                            label = { Text("Steering: ${sm.title}", style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }
                ToggleRow("Use MPH (Imperial Speed)", settings.useMph) { v -> onUpdateSettings { it.copy(useMph = v) } }
                ToggleRow("Engine & Weather Audio", settings.audioEnabled) { v -> onUpdateSettings { it.copy(audioEnabled = v) } }
                ToggleRow("Dynamic Day / Night Cycle", settings.autoDayNightCycle) { v -> onUpdateSettings { it.copy(autoDayNightCycle = v) } }
            }

            SettingsCard("DRIVER & NETWORK") {
                OutlinedTextField(
                    value = settings.driverName,
                    onValueChange = { txt -> onUpdateSettings { it.copy(driverName = txt.take(24)) } },
                    label = { Text("Driver Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("settings_driver_name_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SolarAmber,
                        unfocusedBorderColor = SlateBorder,
                        focusedTextColor = AlabasterInk,
                        unfocusedTextColor = AlabasterInk
                    )
                )
                OutlinedTextField(
                    value = settings.webSocketUrl,
                    onValueChange = { txt -> onUpdateSettings { it.copy(webSocketUrl = txt) } },
                    label = { Text("Multiplayer WebSocket Relay URL") },
                    placeholder = { Text("wss://relay.example.com/ws") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CoastalTeal,
                        unfocusedBorderColor = SlateBorder,
                        focusedTextColor = AlabasterInk,
                        unfocusedTextColor = AlabasterInk
                    )
                )
                OutlinedTextField(
                    value = settings.genieRelayUrl,
                    onValueChange = { txt -> onUpdateSettings { it.copy(genieRelayUrl = txt) } },
                    label = { Text("Genie 4 Live Stream Relay URL") },
                    placeholder = { Text("wss://genie4-relay.example.com/stream") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CoastalTeal,
                        unfocusedBorderColor = SlateBorder,
                        focusedTextColor = AlabasterInk,
                        unfocusedTextColor = AlabasterInk
                    )
                )
            }

            if (currentUser != null) {
                OutlinedButton(
                    onClick = {
                        signOutFromGoogle(
                            credentialManager = credentialManager,
                            scope = scope,
                            beforeSignOut = onCleanupBeforeSignOut,
                            onSignOutComplete = onAuthUpdated
                        )
                    },
                    border = BorderStroke(1.dp, CaliperRed),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_signout_button")
                ) {
                    Text("SIGN OUT (${currentUser.displayName ?: currentUser.email ?: "Google"})", color = CaliperRed)
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SlateElevated.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, SlateBorder)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = SolarAmber)
            content()
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = AlabasterInk)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
