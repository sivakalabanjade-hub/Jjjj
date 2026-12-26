package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.ConvoyRoom
import com.example.data.GameSettings
import com.example.data.MultiplayerTransportType
import com.example.data.network.onGoogleSignInClicked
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
fun MultiplayerLobbyScreen(
    currentUser: FirebaseUser?,
    settings: GameSettings,
    publicConvoys: List<ConvoyRoom>,
    activeConvoy: ConvoyRoom?,
    multiplayerStatus: String?,
    onAuthUpdated: () -> Unit,
    onCleanupBeforeSignOut: suspend () -> Unit,
    onSelectTransport: (MultiplayerTransportType) -> Unit,
    onWebSocketUrlChange: (String) -> Unit,
    onCreateConvoy: (String, Boolean) -> Unit,
    onJoinConvoy: (String) -> Unit,
    onLeaveConvoy: () -> Unit,
    onResumeActiveConvoy: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var authError by remember { mutableStateOf<String?>(null) }
    var convoyName by remember { mutableStateOf("Sunset Coast Cruise") }
    var isPublicRoom by remember { mutableStateOf(true) }
    var joinCode by remember { mutableStateOf("") }
    var wsUrlDraft by remember(settings.webSocketUrl) { mutableStateOf(settings.webSocketUrl) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg.copy(alpha = 0.90f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                                modifier = Modifier.testTag("multiplayer_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = AlabasterInk
                                )
                            }
                        }
                        Column {
                            Text("MULTIPLAYER & CONVOYS", style = MaterialTheme.typography.headlineMedium, color = AlabasterInk)
                            Text("Drive live with friends, chat & cruise in formation", style = MaterialTheme.typography.bodyMedium, color = MistInk)
                        }
                    }
                }
            }

            // Active convoy banner
            if (activeConvoy != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = CoastalTeal.copy(alpha = 0.16f),
                        border = BorderStroke(1.5.dp, CoastalTeal)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("ACTIVE CONVOY • ${activeConvoy.roomCode}", style = MaterialTheme.typography.labelLarge, color = CoastalTeal)
                                Text(activeConvoy.name, style = MaterialTheme.typography.titleMedium, color = AlabasterInk)
                                Text("${activeConvoy.memberUids.size} driver(s) connected", style = MaterialTheme.typography.bodyMedium, color = MistInk)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = onResumeActiveConvoy,
                                    colors = ButtonDefaults.buttonColors(containerColor = CoastalTeal, contentColor = ObsidianBg),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("ENTER")
                                }
                                OutlinedButton(
                                    onClick = onLeaveConvoy,
                                    border = BorderStroke(1.dp, CaliperRed),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("LEAVE", color = CaliperRed)
                                }
                            }
                        }
                    }
                }
            }

            // Transport selector
            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    MultiplayerTransportType.entries.forEachIndexed { idx, type ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(idx, MultiplayerTransportType.entries.size),
                            selected = settings.transportType == type,
                            onClick = { onSelectTransport(type) },
                            icon = {
                                Icon(
                                    imageVector = if (type == MultiplayerTransportType.FIRESTORE) Icons.Default.Cloud else Icons.Default.Lan,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(type.title, style = MaterialTheme.typography.labelMedium) },
                            modifier = Modifier.testTag("transport_${type.name.lowercase()}")
                        )
                    }
                }
            }

            // Auth gate for Firestore OR URL field for WebSocket
            item {
                if (settings.transportType == MultiplayerTransportType.FIRESTORE) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = SlateElevated.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, SlateBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (currentUser == null) {
                                Text("GOOGLE SIGN-IN REQUIRED", style = MaterialTheme.typography.labelLarge, color = SolarAmber)
                                Text(
                                    "Sign in with your Google account to create cloud convoys, see live teammates in 3D, and chat.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MistInk
                                )
                                Button(
                                    onClick = {
                                        authError = null
                                        onGoogleSignInClicked(
                                            context = context,
                                            credentialManager = credentialManager,
                                            onAuthSuccess = onAuthUpdated,
                                            onAuthError = { authError = it },
                                            scope = scope
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = SolarAmber, contentColor = ObsidianBg),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("multiplayer_google_signin_button")
                                ) {
                                    Text("SIGN IN WITH GOOGLE", style = MaterialTheme.typography.labelLarge)
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text("SIGNED IN", style = MaterialTheme.typography.labelSmall, color = CoastalTeal)
                                        Text(currentUser.displayName ?: currentUser.email ?: "Horizon Driver", style = MaterialTheme.typography.titleMedium, color = AlabasterInk)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            signOutFromGoogle(
                                                credentialManager = credentialManager,
                                                scope = scope,
                                                beforeSignOut = onCleanupBeforeSignOut,
                                                onSignOutComplete = onAuthUpdated
                                            )
                                        },
                                        border = BorderStroke(1.dp, SlateBorder),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("multiplayer_signout_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp), tint = MistInk)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("SIGN OUT", color = MistInk)
                                    }
                                }
                            }
                            if (authError != null) {
                                Text(authError.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = CaliperRed)
                            }
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = SlateElevated.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, SlateBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("CUSTOM WEBSOCKET RELAY", style = MaterialTheme.typography.labelLarge, color = CoastalTeal)
                            OutlinedTextField(
                                value = wsUrlDraft,
                                onValueChange = {
                                    wsUrlDraft = it
                                    onWebSocketUrlChange(it)
                                },
                                label = { Text("ws:// or wss:// Server URL") },
                                placeholder = { Text("wss://your-relay.example.com/ws") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("multiplayer_ws_url_input"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CoastalTeal,
                                    unfocusedBorderColor = SlateBorder,
                                    focusedTextColor = AlabasterInk,
                                    unfocusedTextColor = AlabasterInk
                                )
                            )
                            Text(
                                "Broadcasts live JSON vehicle poses and convoy chat directly over OkHttp WebSockets.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MistInk
                            )
                        }
                    }
                }
            }

            if (multiplayerStatus != null) {
                item {
                    Text(multiplayerStatus, style = MaterialTheme.typography.labelMedium, color = SolarAmber)
                }
            }

            // Create & Join forms
            item {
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
                        Text("START A CONVOY", style = MaterialTheme.typography.labelLarge, color = SolarAmber)
                        OutlinedTextField(
                            value = convoyName,
                            onValueChange = { if (it.length <= 40) convoyName = it },
                            label = { Text("Convoy Name") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("convoy_name_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = SolarAmber,
                                unfocusedBorderColor = SlateBorder,
                                focusedTextColor = AlabasterInk,
                                unfocusedTextColor = AlabasterInk
                            )
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Public Lobby Listing", style = MaterialTheme.typography.bodyMedium, color = AlabasterInk)
                            Switch(checked = isPublicRoom, onCheckedChange = { isPublicRoom = it })
                        }
                        Button(
                            onClick = { onCreateConvoy(convoyName.ifBlank { "Horizon Convoy" }, isPublicRoom) },
                            colors = ButtonDefaults.buttonColors(containerColor = SolarAmber, contentColor = ObsidianBg),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("create_convoy_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("CREATE & HOST CONVOY", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SlateElevated.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, SlateBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = joinCode,
                            onValueChange = { if (it.length <= 8) joinCode = it.uppercase() },
                            label = { Text("Room Code") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("join_code_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CoastalTeal,
                                unfocusedBorderColor = SlateBorder,
                                focusedTextColor = AlabasterInk,
                                unfocusedTextColor = AlabasterInk
                            )
                        )
                        Button(
                            onClick = { onJoinConvoy(joinCode) },
                            colors = ButtonDefaults.buttonColors(containerColor = CoastalTeal, contentColor = ObsidianBg),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("join_convoy_button")
                        ) {
                            Text("JOIN", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            if (settings.transportType == MultiplayerTransportType.FIRESTORE) {
                item {
                    Text("LIVE PUBLIC CONVOYS", style = MaterialTheme.typography.labelLarge, color = CoastalTeal)
                }
                if (publicConvoys.isEmpty()) {
                    item {
                        Text(
                            text = if (currentUser == null) "Sign in to browse active cloud convoys." else "No active public convoys right now — start one above!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MistInk
                        )
                    }
                } else {
                    items(publicConvoys, key = { it.roomCode.ifBlank { it.id } }) { room ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SlateElevated.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("public_convoy_${room.roomCode}")
                                .clickable { onJoinConvoy(room.roomCode) }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Default.Groups, contentDescription = null, tint = CoastalTeal)
                                    Column {
                                        Text(room.name, style = MaterialTheme.typography.titleMedium, color = AlabasterInk)
                                        Text("${room.biomeId} • Code ${room.roomCode}", style = MaterialTheme.typography.labelSmall, color = MistInk)
                                    }
                                }
                                Text("${room.memberUids.size}/${room.maxPlayers}", style = MaterialTheme.typography.labelLarge, color = SolarAmber)
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(18.dp)) }
        }
    }
}
