package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.InputState
import com.example.data.SteeringMode
import com.example.ui.theme.AlabasterInk
import com.example.ui.theme.CaliperRed
import com.example.ui.theme.CoastalTeal
import com.example.ui.theme.ObsidianGlass
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SolarAmber

@Composable
fun TouchControlsOverlay(
    steeringMode: SteeringMode,
    onFoot: Boolean,
    isMapsMode: Boolean,
    onInputChange: ((InputState) -> InputState) -> Unit,
    onCycleCamera: () -> Unit,
    onToggleWalk: () -> Unit,
    onReset: () -> Unit,
    onToggleMaps: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Quick action bar centered above pedals
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionIconPill(
                    icon = Icons.Default.Videocam,
                    label = "Camera",
                    tag = "ctrl_camera_button",
                    onClick = onCycleCamera
                )
                ActionIconPill(
                    icon = if (onFoot) Icons.Default.DirectionsCar else Icons.AutoMirrored.Filled.DirectionsWalk,
                    label = if (onFoot) "Enter vehicle" else "Exit vehicle",
                    tag = "ctrl_walk_button",
                    tint = if (onFoot) CoastalTeal else AlabasterInk,
                    onClick = onToggleWalk
                )
                ActionIconPill(
                    icon = Icons.Default.Refresh,
                    label = "Reset vehicle to road",
                    tag = "ctrl_reset_button",
                    onClick = onReset
                )
                ActionIconPill(
                    icon = Icons.Default.Map,
                    label = if (isMapsMode) "Switch to 3D Horizon" else "Switch to Google Maps",
                    tag = "ctrl_map_toggle_button",
                    tint = if (isMapsMode) SolarAmber else AlabasterInk,
                    onClick = onToggleMaps
                )
                HoldIconPill(
                    icon = Icons.Default.Campaign,
                    label = "Horn",
                    tag = "ctrl_horn_button",
                    onPressChanged = { pressed -> onInputChange { it.copy(horn = pressed) } }
                )
            }
        }

        // Steering (left) and Pedals (right)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            if (steeringMode == SteeringMode.BUTTONS) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HoldControlPad(
                        label = "LEFT",
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        tag = "ctrl_steer_left",
                        accent = CoastalTeal,
                        modifier = Modifier.size(64.dp),
                        onPressChanged = { pressed ->
                            onInputChange { it.copy(steer = if (pressed) -1f else if (it.steer < 0f) 0f else it.steer) }
                        }
                    )
                    HoldControlPad(
                        label = "RIGHT",
                        icon = Icons.AutoMirrored.Filled.ArrowForward,
                        tag = "ctrl_steer_right",
                        accent = CoastalTeal,
                        modifier = Modifier.size(64.dp),
                        onPressChanged = { pressed ->
                            onInputChange { it.copy(steer = if (pressed) 1f else if (it.steer > 0f) 0f else it.steer) }
                        }
                    )
                }
            } else {
                var wheelPos by remember { mutableFloatStateOf(0f) }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ObsidianGlass,
                    border = BorderStroke(1.dp, SlateBorder),
                    modifier = Modifier
                        .width(172.dp)
                        .height(64.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "STEER",
                            style = MaterialTheme.typography.labelSmall,
                            color = CoastalTeal
                        )
                        Slider(
                            value = wheelPos,
                            onValueChange = {
                                wheelPos = it
                                onInputChange { s -> s.copy(steer = it) }
                            },
                            onValueChangeFinished = {
                                wheelPos = 0f
                                onInputChange { s -> s.copy(steer = 0f) }
                            },
                            valueRange = -1f..1f,
                            colors = SliderDefaults.colors(
                                thumbColor = SolarAmber,
                                activeTrackColor = CoastalTeal,
                                inactiveTrackColor = SlateElevated
                            ),
                            modifier = Modifier.testTag("ctrl_steer_slider")
                        )
                    }
                }
            }

            // Right pedals: Handbrake, Brake/Rev, Gas
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                HoldTextPedal(
                    text = "DRIFT",
                    desc = "Handbrake and drift",
                    tag = "ctrl_handbrake",
                    accent = SolarAmber,
                    modifier = Modifier.size(width = 58.dp, height = 54.dp),
                    onPressChanged = { pressed -> onInputChange { it.copy(handbrake = pressed) } }
                )
                HoldTextPedal(
                    text = "BRK",
                    desc = "Brake and reverse",
                    tag = "ctrl_brake",
                    accent = CaliperRed,
                    modifier = Modifier.size(width = 62.dp, height = 66.dp),
                    onPressChanged = { pressed -> onInputChange { it.copy(brake = if (pressed) 1f else 0f) } }
                )
                HoldTextPedal(
                    text = if (onFoot) "WALK" else "GAS",
                    desc = if (onFoot) "Move forward" else "Accelerate",
                    tag = "ctrl_throttle",
                    accent = SolarAmber,
                    filledWhenPressed = true,
                    modifier = Modifier.size(width = 72.dp, height = 84.dp),
                    onPressChanged = { pressed -> onInputChange { it.copy(throttle = if (pressed) 1f else 0f) } }
                )
            }
        }
    }
}

@Composable
private fun ActionIconPill(
    icon: ImageVector,
    label: String,
    tag: String,
    tint: Color = AlabasterInk,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = ObsidianGlass,
        border = BorderStroke(1.dp, SlateBorder)
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.testTag(tag)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun HoldIconPill(
    icon: ImageVector,
    label: String,
    tag: String,
    onPressChanged: (Boolean) -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    Surface(
        shape = CircleShape,
        color = if (pressed) SolarAmber else ObsidianGlass,
        border = BorderStroke(1.dp, if (pressed) SolarAmber else SlateBorder),
        modifier = Modifier
            .size(48.dp)
            .testTag(tag)
            .semantics { contentDescription = label }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onPressChanged(true)
                    waitForUpOrCancellation()
                    pressed = false
                    onPressChanged(false)
                }
            }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (pressed) ObsidianGlass else AlabasterInk,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun HoldControlPad(
    label: String,
    icon: ImageVector,
    tag: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onPressChanged: (Boolean) -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (pressed) accent.copy(alpha = 0.85f) else ObsidianGlass,
        border = BorderStroke(1.5.dp, if (pressed) accent else SlateBorder),
        modifier = modifier
            .testTag(tag)
            .semantics { contentDescription = "Steer $label" }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onPressChanged(true)
                    waitForUpOrCancellation()
                    pressed = false
                    onPressChanged(false)
                }
            }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (pressed) ObsidianGlass else AlabasterInk,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
private fun HoldTextPedal(
    text: String,
    desc: String,
    tag: String,
    accent: Color,
    filledWhenPressed: Boolean = false,
    modifier: Modifier = Modifier,
    onPressChanged: (Boolean) -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = when {
            pressed && filledWhenPressed -> accent
            pressed -> accent.copy(alpha = 0.35f)
            else -> ObsidianGlass
        },
        border = BorderStroke(1.5.dp, if (pressed) accent else SlateBorder),
        modifier = modifier
            .testTag(tag)
            .semantics { contentDescription = desc }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onPressChanged(true)
                    waitForUpOrCancellation()
                    pressed = false
                    onPressChanged(false)
                }
            }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                ),
                color = if (pressed && filledWhenPressed) ObsidianGlass else accent
            )
        }
    }
}
