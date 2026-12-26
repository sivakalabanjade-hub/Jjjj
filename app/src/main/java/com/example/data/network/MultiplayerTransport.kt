package com.example.data.network

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.BiomeType
import com.example.data.ChatMessage
import com.example.data.ConvoyRoom
import com.example.data.GameMode
import com.example.data.MessageType
import com.example.data.PlayerPresence
import com.example.data.VehicleType
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.random.Random

interface MultiplayerTransport {
    fun observePublicConvoys(): Flow<List<ConvoyRoom>>
    fun observeMyConvoys(): Flow<List<ConvoyRoom>>
    fun observeConvoy(roomId: String): Flow<ConvoyRoom?>
    fun observePlayers(roomId: String): Flow<List<PlayerPresence>>
    fun observeMessages(roomId: String): Flow<List<ChatMessage>>
    suspend fun createConvoy(
        name: String,
        biome: BiomeType,
        mode: GameMode,
        cityName: String,
        targetLat: Double,
        targetLng: Double,
        publicRoom: Boolean,
        maxPlayers: Int = 8
    ): Result<ConvoyRoom>
    suspend fun joinConvoy(roomCode: String): Result<ConvoyRoom>
    suspend fun leaveConvoy(room: ConvoyRoom): Result<Unit>
    suspend fun updateWaypoint(room: ConvoyRoom, x: Double, z: Double, lat: Double, lng: Double): Result<Unit>
    suspend fun publishPresence(
        room: ConvoyRoom,
        displayName: String,
        vehicleType: VehicleType,
        paintHex: Long,
        posX: Float,
        posY: Float,
        posZ: Float,
        lat: Double,
        lng: Double,
        yaw: Float,
        pitch: Float,
        roll: Float,
        speedKmh: Float,
        headlightsOn: Boolean,
        onFoot: Boolean,
        hornPulseAt: Long,
        firstWrite: Boolean
    ): Result<Unit>
    suspend fun sendMessage(
        room: ConvoyRoom,
        senderName: String,
        text: String,
        messageType: MessageType
    ): Result<Unit>
}

fun generateRoomCode(): String {
    val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    return buildString(6) {
        repeat(6) { append(chars[Random.nextInt(chars.length)]) }
    }
}

class FirestoreMultiplayerTransport(
    private val db: FirebaseFirestore
) : MultiplayerTransport {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Sign in with Google to use cloud multiplayer convoys.")
    }

    override fun observePublicConvoys(): Flow<List<ConvoyRoom>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("convoys")
                .whereEqualTo("publicRoom", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ConvoyRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.active }
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, "convoys")
                    }
                    throw error
                }
        )
    }

    override fun observeMyConvoys(): Flow<List<ConvoyRoom>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("convoys")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ConvoyRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.active }
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, "convoys")
                    }
                    throw error
                }
        )
    }

    override fun observeConvoy(roomId: String): Flow<ConvoyRoom?> = flow {
        val uid = requireUserId()
        val path = "convoys/$roomId"
        emitAll(
            db.collection("convoys").document(roomId)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(ConvoyRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    override fun observePlayers(roomId: String): Flow<List<PlayerPresence>> = flow {
        val uid = requireUserId()
        val path = "convoys/$roomId/players"
        emitAll(
            db.collection("convoys").document(roomId).collection("players")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PlayerPresence::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override fun observeMessages(roomId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        val path = "convoys/$roomId/messages"
        emitAll(
            db.collection("convoys").document(roomId).collection("messages")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
                        .takeLast(60)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun createConvoy(
        name: String,
        biome: BiomeType,
        mode: GameMode,
        cityName: String,
        targetLat: Double,
        targetLng: Double,
        publicRoom: Boolean,
        maxPlayers: Int
    ): Result<ConvoyRoom> {
        val code = generateRoomCode()
        val docPath = "convoys/$code"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(60).ifBlank { "${biome.title} Convoy" }
            val cleanCity = cityName.trim().take(64)
            val boundedMax = maxPlayers.coerceIn(2, 16)
            val payload = mapOf(
                "roomCode" to code,
                "name" to cleanName,
                "hostUid" to uid,
                "biomeId" to biome.name,
                "modeId" to mode.name,
                "cityName" to cleanCity,
                "targetLat" to targetLat.coerceIn(-90.0, 90.0),
                "targetLng" to targetLng.coerceIn(-180.0, 180.0),
                "waypointX" to 0.0,
                "waypointZ" to -320.0,
                "memberUids" to listOf(uid),
                "maxPlayers" to boundedMax,
                "publicRoom" to publicRoom,
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("convoys").document(code).set(payload).await()
            val room = ConvoyRoom(
                id = code,
                roomCode = code,
                name = cleanName,
                hostUid = uid,
                biomeId = biome.name,
                modeId = mode.name,
                cityName = cleanCity,
                targetLat = targetLat.coerceIn(-90.0, 90.0),
                targetLng = targetLng.coerceIn(-180.0, 180.0),
                waypointX = 0.0,
                waypointZ = -320.0,
                memberUids = listOf(uid),
                maxPlayers = boundedMax,
                publicRoom = publicRoom,
                active = true
            )
            Result.success(room)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun joinConvoy(roomCode: String): Result<ConvoyRoom> {
        val code = roomCode.trim().uppercase().filter { it.isLetterOrDigit() }.take(12)
        val docPath = "convoys/$code"
        return try {
            val uid = requireUserId()
            require(code.length >= 4) { "Enter a valid convoy room code." }
            val docRef = db.collection("convoys").document(code)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalArgumentException("Convoy $code not found."))
            }
            val room = snap.toObject(ConvoyRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Unable to read convoy data."))
            if (!room.active) {
                return Result.failure(IllegalStateException("This convoy has ended."))
            }
            val updatedMembers = if (uid in room.memberUids) {
                room.memberUids
            } else {
                if (room.memberUids.size >= room.maxPlayers) {
                    return Result.failure(IllegalStateException("Convoy is full (${room.maxPlayers} drivers)."))
                }
                val next = (room.memberUids + uid).distinct()
                docRef.update(
                    mapOf(
                        "memberUids" to next,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                next
            }
            Result.success(room.copy(id = code, memberUids = updatedMembers))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun leaveConvoy(room: ConvoyRoom): Result<Unit> {
        val docPath = "convoys/${room.roomCode}"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("convoys").document(room.roomCode)
            runCatching {
                roomRef.collection("players").document(uid).delete().await()
            }
            if (uid == room.hostUid) {
                roomRef.update(
                    mapOf(
                        "active" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else if (uid in room.memberUids) {
                val remaining = room.memberUids.filterNot { it == uid }
                roomRef.update(
                    mapOf(
                        "memberUids" to remaining,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updateWaypoint(
        room: ConvoyRoom,
        x: Double,
        z: Double,
        lat: Double,
        lng: Double
    ): Result<Unit> {
        val docPath = "convoys/${room.roomCode}"
        return try {
            val uid = requireUserId()
            if (uid != room.hostUid) return Result.success(Unit)
            db.collection("convoys").document(room.roomCode).update(
                mapOf(
                    "waypointX" to x,
                    "waypointZ" to z,
                    "targetLat" to lat.coerceIn(-90.0, 90.0),
                    "targetLng" to lng.coerceIn(-180.0, 180.0),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun publishPresence(
        room: ConvoyRoom,
        displayName: String,
        vehicleType: VehicleType,
        paintHex: Long,
        posX: Float,
        posY: Float,
        posZ: Float,
        lat: Double,
        lng: Double,
        yaw: Float,
        pitch: Float,
        roll: Float,
        speedKmh: Float,
        headlightsOn: Boolean,
        onFoot: Boolean,
        hornPulseAt: Long,
        firstWrite: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val path = "convoys/${room.roomCode}/players/$uid"
        return try {
            val members = (room.memberUids + uid).distinct().take(16)
            val safeName = displayName.trim().take(32).ifBlank { "Driver" }
            val common = mapOf(
                "displayName" to safeName,
                "vehicleId" to vehicleType.name,
                "paintHex" to paintHex.toInt().toLong(),
                "posX" to posX.toDouble().coerceIn(-999999.0, 999999.0),
                "posY" to posY.toDouble().coerceIn(-1999.0, 19999.0),
                "posZ" to posZ.toDouble().coerceIn(-999999.0, 999999.0),
                "lat" to lat.coerceIn(-90.0, 90.0),
                "lng" to lng.coerceIn(-180.0, 180.0),
                "yaw" to yaw.toDouble(),
                "pitch" to pitch.toDouble(),
                "roll" to roll.toDouble(),
                "speedKmh" to speedKmh.toDouble().coerceIn(-120.0, 600.0),
                "headlightsOn" to headlightsOn,
                "onFoot" to onFoot,
                "hornPulseAt" to hornPulseAt.coerceAtLeast(0L),
                "memberUids" to members,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val docRef = db.collection("convoys").document(room.roomCode).collection("players").document(uid)
            if (firstWrite) {
                val createPayload = common + mapOf(
                    "userId" to uid,
                    "roomId" to room.roomCode
                )
                docRef.set(createPayload).await()
            } else {
                docRef.update(common).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun sendMessage(
        room: ConvoyRoom,
        senderName: String,
        text: String,
        messageType: MessageType
    ): Result<Unit> {
        val messageId = "m_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "convoys/${room.roomCode}/messages/$messageId"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(240)
            if (cleanText.isEmpty()) {
                return Result.failure(IllegalArgumentException("Message cannot be empty."))
            }
            val members = (room.memberUids + uid).distinct().take(16)
            val payload = mapOf(
                "roomId" to room.roomCode,
                "userId" to uid,
                "senderName" to senderName.trim().take(32).ifBlank { "Driver" },
                "text" to cleanText,
                "messageType" to messageType.name,
                "memberUids" to members,
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("convoys").document(room.roomCode).collection("messages")
                .document(messageId)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}

/**
 * Real OkHttp WebSocket client for LAN or self-hosted relay servers using JSON frames:
 * {"type":"pose"|"chat"|"join"|"leave","roomId":"...","userId":"...",...}
 */
class WebSocketRelayClient {
    private val client = OkHttpClient.Builder()
        .pingInterval(15, TimeUnit.SECONDS)
        .connectTimeout(6, TimeUnit.SECONDS)
        .build()

    private var socket: WebSocket? = null
    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    private val _remotePlayers = MutableStateFlow<Map<String, PlayerPresence>>(emptyMap())
    val remotePlayers: StateFlow<Map<String, PlayerPresence>> = _remotePlayers.asStateFlow()

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _statusText = MutableStateFlow("Disconnected")
    val statusText: StateFlow<String> = _statusText.asStateFlow()

    fun connect(url: String, roomId: String, localUid: String, displayName: String) {
        disconnect()
        val trimmed = url.trim()
        if (!trimmed.startsWith("ws://") && !trimmed.startsWith("wss://")) {
            _statusText.value = "Use ws:// or wss:// server URL"
            return
        }
        _statusText.value = "Connecting..."
        val req = Request.Builder().url(trimmed).build()
        socket = client.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                _connected.value = true
                _statusText.value = "Connected"
                val join = JSONObject()
                    .put("type", "join")
                    .put("roomId", roomId)
                    .put("userId", localUid)
                    .put("displayName", displayName)
                webSocket.send(join.toString())
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val obj = JSONObject(text)
                    when (obj.optString("type")) {
                        "pose" -> {
                            val uid = obj.optString("userId")
                            if (uid.isNotBlank() && uid != localUid) {
                                val presence = PlayerPresence(
                                    id = uid,
                                    userId = uid,
                                    roomId = obj.optString("roomId", roomId),
                                    displayName = obj.optString("displayName", "Driver"),
                                    vehicleId = obj.optString("vehicleId", VehicleType.SPORTS_CAR.name),
                                    paintHex = obj.optLong("paintHex", 0xFFF5A623L),
                                    posX = obj.optDouble("posX", 0.0),
                                    posY = obj.optDouble("posY", 0.0),
                                    posZ = obj.optDouble("posZ", 0.0),
                                    lat = obj.optDouble("lat", 0.0),
                                    lng = obj.optDouble("lng", 0.0),
                                    yaw = obj.optDouble("yaw", 0.0),
                                    pitch = obj.optDouble("pitch", 0.0),
                                    roll = obj.optDouble("roll", 0.0),
                                    speedKmh = obj.optDouble("speedKmh", 0.0),
                                    headlightsOn = obj.optBoolean("headlightsOn", false),
                                    onFoot = obj.optBoolean("onFoot", false),
                                    hornPulseAt = obj.optLong("hornPulseAt", 0L)
                                )
                                _remotePlayers.value = _remotePlayers.value + (uid to presence)
                            }
                        }
                        "chat" -> {
                            val msg = ChatMessage(
                                id = obj.optString("id", UUID.randomUUID().toString()),
                                roomId = obj.optString("roomId", roomId),
                                userId = obj.optString("userId"),
                                senderName = obj.optString("senderName", "Driver"),
                                text = obj.optString("text"),
                                messageType = obj.optString("messageType", MessageType.CHAT.name)
                            )
                            _messages.value = (_messages.value + msg).takeLast(60)
                        }
                        "leave" -> {
                            val uid = obj.optString("userId")
                            _remotePlayers.value = _remotePlayers.value - uid
                        }
                    }
                } catch (e: Exception) {
                    Log.w("WsRelay", "Invalid frame: ${e.message}")
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                _connected.value = false
                _statusText.value = t.localizedMessage ?: "Connection failed"
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                _connected.value = false
                _statusText.value = "Disconnected"
            }
        })
    }

    fun sendPose(
        roomId: String,
        uid: String,
        displayName: String,
        vehicleType: VehicleType,
        paintHex: Long,
        posX: Float,
        posY: Float,
        posZ: Float,
        lat: Double,
        lng: Double,
        yaw: Float,
        pitch: Float,
        roll: Float,
        speedKmh: Float,
        headlightsOn: Boolean,
        onFoot: Boolean,
        hornPulseAt: Long
    ) {
        val frame = JSONObject()
            .put("type", "pose")
            .put("roomId", roomId)
            .put("userId", uid)
            .put("displayName", displayName)
            .put("vehicleId", vehicleType.name)
            .put("paintHex", paintHex)
            .put("posX", posX.toDouble())
            .put("posY", posY.toDouble())
            .put("posZ", posZ.toDouble())
            .put("lat", lat)
            .put("lng", lng)
            .put("yaw", yaw.toDouble())
            .put("pitch", pitch.toDouble())
            .put("roll", roll.toDouble())
            .put("speedKmh", speedKmh.toDouble())
            .put("headlightsOn", headlightsOn)
            .put("onFoot", onFoot)
            .put("hornPulseAt", hornPulseAt)
        socket?.send(frame.toString())
    }

    fun sendChat(roomId: String, uid: String, senderName: String, text: String, type: MessageType) {
        val frame = JSONObject()
            .put("type", "chat")
            .put("id", UUID.randomUUID().toString())
            .put("roomId", roomId)
            .put("userId", uid)
            .put("senderName", senderName)
            .put("text", text.trim().take(240))
            .put("messageType", type.name)
        socket?.send(frame.toString())
    }

    fun disconnect() {
        socket?.close(1000, "Leaving convoy")
        socket = null
        _connected.value = false
        _remotePlayers.value = emptyMap()
        _messages.value = emptyList()
        _statusText.value = "Disconnected"
    }
}
