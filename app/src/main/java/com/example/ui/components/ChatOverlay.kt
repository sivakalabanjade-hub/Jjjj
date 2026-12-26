package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.ChatMessage
import com.example.data.MessageType
import com.example.ui.theme.AlabasterInk
import com.example.ui.theme.CoastalTeal
import com.example.ui.theme.HorizonSky
import com.example.ui.theme.MistInk
import com.example.ui.theme.ObsidianGlass
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SolarAmber

private val QUICK_PINGS = listOf(
    "Regroup!" to MessageType.PING_REGROUP,
    "Fuel Stop" to MessageType.PING_FUEL,
    "Let's Race!" to MessageType.PING_RACE,
    "Nice Drift!" to MessageType.CHAT
)

@Composable
fun ChatOverlay(
    visible: Boolean,
    convoyCode: String?,
    messages: List<ChatMessage>,
    onSend: (String, MessageType) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible && convoyCode != null,
        enter = fadeIn() + slideInVertically { -it / 3 },
        exit = fadeOut() + slideOutVertically { -it / 3 },
        modifier = modifier
    ) {
        var draft by remember { mutableStateOf("") }
        val listState = rememberLazyListState()

        LaunchedEffect(messages.size) {
            if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = ObsidianGlass,
            border = BorderStroke(1.dp, SlateBorder),
            modifier = Modifier
                .widthIn(max = 320.dp)
                .fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CONVOY CHAT • ${convoyCode.orEmpty()}",
                        style = MaterialTheme.typography.labelLarge,
                        color = CoastalTeal
                    )
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("chat_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close chat",
                            tint = MistInk
                        )
                    }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (messages.isEmpty()) {
                        item {
                            Text(
                                text = "Send a quick ping or message to your convoy.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MistInk,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    } else {
                        items(messages, key = { it.id.ifBlank { "${it.userId}_${it.text}_${it.createdAt}" } }) { msg ->
                            val senderColor = when (msg.messageType) {
                                MessageType.SYSTEM.name -> MistInk
                                MessageType.PING_REGROUP.name, MessageType.PING_RACE.name -> SolarAmber
                                MessageType.PING_FUEL.name -> CoastalTeal
                                else -> HorizonSky
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "${msg.senderName}:",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = senderColor
                                )
                                Text(
                                    text = msg.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AlabasterInk
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    items(QUICK_PINGS) { (label, type) ->
                        AssistChip(
                            onClick = { onSend(label, type) },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            colors = AssistChipDefaults.assistChipColors(
                                labelColor = AlabasterInk,
                                containerColor = SlateBorder.copy(alpha = 0.45f)
                            ),
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier.testTag("chat_ping_${label.lowercase().replace(Regex("[^a-z]"), "")}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { if (it.length <= 240) draft = it },
                        placeholder = { Text("Message convoy...", color = MistInk) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CoastalTeal,
                            unfocusedBorderColor = SlateBorder,
                            focusedTextColor = AlabasterInk,
                            unfocusedTextColor = AlabasterInk
                        )
                    )
                    IconButton(
                        onClick = {
                            if (draft.isNotBlank()) {
                                onSend(draft, MessageType.CHAT)
                                draft = ""
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("chat_send_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send chat message",
                            tint = SolarAmber
                        )
                    }
                }
            }
        }
    }
}
