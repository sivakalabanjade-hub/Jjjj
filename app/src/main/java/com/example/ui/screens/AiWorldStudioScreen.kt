package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.data.network.GeneratedWorldSpec
import com.example.data.network.Genie4ConnectionState
import com.example.data.network.Genie4SessionClient
import com.example.ui.theme.AlabasterInk
import com.example.ui.theme.CaliperRed
import com.example.ui.theme.CoastalTeal
import com.example.ui.theme.MistInk
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianGlass
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SolarAmber

private val WORLD_PROMPTS = listOf(
    "Rainy neon Tokyo bay at midnight with towering bridges",
    "Golden red-rock canyon dunes at sunset with desert dust",
    "Snowy alpine switchbacks through pine fog and stone tunnels",
    "Turquoise tropical island causeway under dramatic storm clouds"
)

@Composable
fun AiWorldStudioScreen(
    generatedWorld: GeneratedWorldSpec?,
    isGenerating: Boolean,
    errorText: String?,
    genieRelayUrl: String,
    genieClient: Genie4SessionClient,
    onGenerateInstantWorld: (String) -> Unit,
    onLaunchExistingWorld: (GeneratedWorldSpec) -> Unit,
    onClearError: () -> Unit,
    onSaveGenieRelayUrl: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    var activeTab by remember { mutableIntStateOf(0) }
    var promptDraft by remember { mutableStateOf(WORLD_PROMPTS.first()) }
    var relayDraft by remember(genieRelayUrl) { mutableStateOf(genieRelayUrl) }
    var steerPrompt by remember { mutableStateOf("") }
    var audioOn by remember { mutableStateOf(genieClient.audioEnabled) }

    val genieState by genieClient.state.collectAsState()
    val genieStatus by genieClient.statusMessage.collectAsState()
    val genieFrame by genieClient.frameBitmap.collectAsState()
    val genieFps by genieClient.fps.collectAsState()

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
            // Header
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
                        onClick = {
                            if (genieState == Genie4ConnectionState.STREAMING) genieClient.stopSession()
                            onBack()
                        },
                        modifier = Modifier.testTag("ai_studio_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = AlabasterInk
                        )
                    }
                }
                Column {
                    Text("AI WORLD STUDIO", style = MaterialTheme.typography.headlineMedium, color = AlabasterInk)
                    Text("Generate live, steerable worlds with synchronized audio", style = MaterialTheme.typography.bodyMedium, color = MistInk)
                }
            }

            // Tabs: Instant 3D AI World vs Genie 4 Live Stream
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    icon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Instant 3D World") },
                    modifier = Modifier.testTag("tab_instant_ai_world")
                )
                SegmentedButton(
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    icon = { Icon(Icons.Default.Videocam, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Genie 4 Live") },
                    modifier = Modifier.testTag("tab_genie4_live")
                )
            }

            // Shared prompt presets
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(WORLD_PROMPTS) { preset ->
                    AssistChip(
                        onClick = { promptDraft = preset },
                        label = { Text(preset.take(28) + "…", style = MaterialTheme.typography.labelSmall) },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = SlateElevated,
                            labelColor = AlabasterInk
                        ),
                        border = BorderStroke(1.dp, SlateBorder)
                    )
                }
            }

            OutlinedTextField(
                value = promptDraft,
                onValueChange = {
                    promptDraft = it
                    if (errorText != null) onClearError()
                },
                label = { Text("Describe your playable world") },
                placeholder = { Text("e.g. Misty emerald cliffside highway at sunrise with ocean waves") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_world_prompt_input"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CoastalTeal,
                    unfocusedBorderColor = SlateBorder,
                    focusedTextColor = AlabasterInk,
                    unfocusedTextColor = AlabasterInk
                )
            )

            if (activeTab == 0) {
                // Instant 3D AI World powered by Firebase AI Logic (gemini-4-hydrogen)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SlateElevated.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, SlateBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("PLAYABLE 3D + SYNTH AUDIO", style = MaterialTheme.typography.labelLarge, color = SolarAmber)
                        Text(
                            "Builds a custom real-time OpenGL ES world from your prompt — sky palette, fog, road twist, terrain height, weather, landmarks, and synchronized ambient sound — ready to drive immediately with no API key required.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MistInk
                        )

                        if (errorText != null) {
                            Text(errorText, style = MaterialTheme.typography.bodyMedium, color = CaliperRed)
                        }

                        Button(
                            onClick = { onGenerateInstantWorld(promptDraft) },
                            enabled = !isGenerating && promptDraft.trim().length >= 3,
                            colors = ButtonDefaults.buttonColors(containerColor = SolarAmber, contentColor = ObsidianBg),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("ai_generate_drive_button")
                        ) {
                            if (isGenerating) {
                                CircularProgressIndicator(
                                    color = ObsidianBg,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("BUILDING WORLD…", style = MaterialTheme.typography.labelLarge)
                            } else {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("GENERATE & DRIVE NOW", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }

                if (generatedWorld != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = CoastalTeal.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, CoastalTeal)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("LAST GENERATED WORLD", style = MaterialTheme.typography.labelSmall, color = CoastalTeal)
                                    Text(generatedWorld.title, style = MaterialTheme.typography.titleLarge, color = AlabasterInk)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    ColorDot(Color(generatedWorld.zenithColorHex))
                                    ColorDot(Color(generatedWorld.horizonColorHex))
                                    ColorDot(Color(generatedWorld.fogColorHex))
                                }
                            }
                            Text(generatedWorld.summary, style = MaterialTheme.typography.bodyMedium, color = AlabasterInk)
                            Text(
                                "${generatedWorld.baseBiome.title} • ${generatedWorld.weather.title} • ${generatedWorld.audioMood.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SolarAmber
                            )
                            Text(
                                "Landmarks: ${generatedWorld.landmarks.joinToString(" • ")}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MistInk
                            )
                            OutlinedButton(
                                onClick = { onLaunchExistingWorld(generatedWorld) },
                                border = BorderStroke(1.dp, CoastalTeal),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("ai_reenter_world_button")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = CoastalTeal)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("DRIVE ${generatedWorld.title.uppercase()}", color = CoastalTeal)
                            }
                        }
                    }
                }
            } else {
                // Real Genie 4 WebSocket Interactions API client
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SlateElevated.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, SlateBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("GENIE 4 LIVE STREAM (models/genie-4)", style = MaterialTheme.typography.labelLarge, color = CoastalTeal)
                            IconButton(
                                onClick = {
                                    audioOn = !audioOn
                                    genieClient.audioEnabled = audioOn
                                }
                            ) {
                                Icon(
                                    imageVector = if (audioOn) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                                    contentDescription = "Toggle Genie 4 audio",
                                    tint = if (audioOn) CoastalTeal else MistInk
                                )
                            }
                        }

                        Text(
                            "Streams 720p interactive video and 48kHz stereo audio via a server relay that creates the paid-tier Gemini v1beta models/genie-4 interaction and mints an ephemeral session token.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MistInk
                        )

                        OutlinedTextField(
                            value = relayDraft,
                            onValueChange = {
                                relayDraft = it
                                onSaveGenieRelayUrl(it)
                            },
                            label = { Text("Genie 4 Relay WebSocket URL") },
                            placeholder = { Text("wss://your-genie4-relay.example.com/stream") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("genie4_relay_url_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CoastalTeal,
                                unfocusedBorderColor = SlateBorder,
                                focusedTextColor = AlabasterInk,
                                unfocusedTextColor = AlabasterInk
                            )
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { genieClient.startSession(relayDraft, promptDraft) },
                                enabled = genieState != Genie4ConnectionState.CONNECTING,
                                colors = ButtonDefaults.buttonColors(containerColor = CoastalTeal, contentColor = ObsidianBg),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("genie4_connect_button")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (genieState == Genie4ConnectionState.CONNECTING) "CONNECTING…" else "CONNECT GENIE 4")
                            }
                            if (genieState == Genie4ConnectionState.STREAMING || genieState == Genie4ConnectionState.CONNECTING) {
                                OutlinedButton(
                                    onClick = { genieClient.stopSession() },
                                    border = BorderStroke(1.dp, CaliperRed),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("genie4_stop_button")
                                ) {
                                    Icon(Icons.Default.Stop, contentDescription = null, tint = CaliperRed)
                                    Text("STOP", color = CaliperRed)
                                }
                            }
                        }

                        Text(
                            text = genieStatus,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (genieState == Genie4ConnectionState.ERROR) CaliperRed else SolarAmber
                        )

                        // Live video canvas
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(ObsidianBg),
                            contentAlignment = Alignment.Center
                        ) {
                            val bmp = genieFrame
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Live Genie 4 generated world stream",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = ObsidianGlass,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(8.dp)
                                ) {
                                    Text(
                                        text = "$genieFps FPS",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CoastalTeal,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            } else {
                                Text(
                                    text = "No active Genie 4 frame stream.\nConnect a wss:// relay or switch to Instant 3D World.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MistInk
                                )
                            }
                        }

                        // Steering pad (sends user_action events)
                        if (genieState == Genie4ConnectionState.STREAMING) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                GenieActionKey("W", "Forward", listOf("W"), 0f, 1f, genieClient)
                                GenieActionKey("A", "Left", listOf("A"), -1f, 0f, genieClient)
                                GenieActionKey("S", "Back", listOf("S"), 0f, -1f, genieClient)
                                GenieActionKey("D", "Right", listOf("D"), 1f, 0f, genieClient)
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedTextField(
                                    value = steerPrompt,
                                    onValueChange = { steerPrompt = it },
                                    placeholder = { Text("Mid-stream text steering...") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = SolarAmber,
                                        unfocusedBorderColor = SlateBorder,
                                        focusedTextColor = AlabasterInk,
                                        unfocusedTextColor = AlabasterInk
                                    )
                                )
                                IconButton(
                                    onClick = {
                                        if (steerPrompt.isNotBlank()) {
                                            genieClient.sendUserAction(emptyList(), 0f, 0f, textSteering = steerPrompt)
                                            steerPrompt = ""
                                        }
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send text steering", tint = SolarAmber)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@Composable
private fun ColorDot(color: Color) {
    Surface(
        shape = CircleShape,
        color = color,
        border = BorderStroke(1.dp, AlabasterInk.copy(alpha = 0.5f)),
        modifier = Modifier.size(20.dp)
    ) {}
}

@Composable
private fun GenieActionKey(
    label: String,
    desc: String,
    keys: List<String>,
    x: Float,
    y: Float,
    genieClient: Genie4SessionClient
) {
    var pressed by remember { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (pressed) CoastalTeal else ObsidianGlass,
        border = BorderStroke(1.dp, CoastalTeal),
        modifier = Modifier
            .size(52.dp)
            .semantics { contentDescription = "Steer $desc" }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    genieClient.sendUserAction(keys, x, y)
                    waitForUpOrCancellation()
                    pressed = false
                    genieClient.sendUserAction(emptyList(), 0f, 0f)
                }
            }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (pressed) ObsidianBg else CoastalTeal
            )
        }
    }
}
