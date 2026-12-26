package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AlabasterInk
import com.example.ui.theme.CoastalTeal
import com.example.ui.theme.MistInk
import com.example.ui.theme.ObsidianGlass
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SolarAmber

private val PC_KEYBINDS = listOf(
    "W / A / S / D  or  Arrows" to "Drive / Walk",
    "Space" to "Handbrake / Drift",
    "H" to "Horn (pulses on convoy radar)",
    "C" to "Cycle Camera (Chase / Cockpit / Hood)",
    "E" to "Exit / Enter Vehicle (Walk Mode)",
    "R" to "Reset Vehicle to Road",
    "M" to "Toggle 3D Horizon / Google Maps",
    "T" to "Cycle Weather",
    "L" to "Cycle Time of Day",
    "1 – 6" to "Quick-Swap Vehicle Class",
    "Enter" to "Toggle Convoy Chat",
    "Tab / F1" to "Show / Hide Controls Guide",
    "Esc" to "Pause Menu"
)

@Composable
fun PcControlsHintPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = ObsidianGlass,
        border = BorderStroke(1.dp, SlateBorder),
        modifier = modifier
            .testTag("pc_controls_hint_pill")
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Keyboard,
                contentDescription = "PC keyboard controls",
                tint = CoastalTeal,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = "WASD • SPACE • C • E • R • M • T • TAB",
                style = MaterialTheme.typography.labelSmall,
                color = MistInk
            )
        }
    }
}

@Composable
fun PcKeybindGuideOverlay(
    visible: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = ObsidianGlass,
            border = BorderStroke(1.5.dp, CoastalTeal.copy(alpha = 0.8f)),
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("pc_keybind_guide")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Keyboard,
                            contentDescription = null,
                            tint = CoastalTeal,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "PC KEYBOARD CONTROLS",
                            style = MaterialTheme.typography.titleLarge,
                            color = SolarAmber
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("pc_keybind_close")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close controls guide",
                            tint = AlabasterInk
                        )
                    }
                }

                PC_KEYBINDS.forEach { (key, action) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = SlateElevated,
                            border = BorderStroke(1.dp, SlateBorder)
                        ) {
                            Text(
                                text = key,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = CoastalTeal,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Text(
                            text = action,
                            style = MaterialTheme.typography.bodyMedium,
                            color = AlabasterInk
                        )
                    }
                }
            }
        }
    }
}
