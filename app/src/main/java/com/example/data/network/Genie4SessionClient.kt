package com.example.data.network

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Base64
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

enum class Genie4ConnectionState {
    IDLE,
    CONNECTING,
    STREAMING,
    ERROR
}

/**
 * Real WebSocket client speaking the Gemini v1beta Interactions API `models/genie-4` event protocol:
 * - Connects to a user-provided server relay URL that creates the `models/genie-4` interaction
 *   and mints a single-session ephemeral auth token (never embedding a paid GEMINI_API_KEY in the APK).
 * - Sends `world_setup` with the text prompt on open.
 * - Streams real-time `user_action` steering frames (`keys`, analog `vector`, `text_steering`).
 * - Decodes incoming base64 720p video frames & 48kHz stereo PCM audio when streamed by the relay.
 */
class Genie4SessionClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .pingInterval(15, TimeUnit.SECONDS)
        .build()

    private var socket: WebSocket? = null
    private var audioTrack: AudioTrack? = null

    private val _state = MutableStateFlow(Genie4ConnectionState.IDLE)
    val state: StateFlow<Genie4ConnectionState> = _state.asStateFlow()

    private val _statusMessage = MutableStateFlow("Ready — connect a Genie 4 relay endpoint or launch instantly in 3D World Studio.")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    private val _frameBitmap = MutableStateFlow<Bitmap?>(null)
    val frameBitmap: StateFlow<Bitmap?> = _frameBitmap.asStateFlow()

    private val _fps = MutableStateFlow(0)
    val fps: StateFlow<Int> = _fps.asStateFlow()

    @Volatile var audioEnabled = true
    private var frameCounter = 0
    private var lastFpsTimestamp = System.currentTimeMillis()

    fun startSession(relayWsUrl: String, prompt: String) {
        stopSession()
        val url = relayWsUrl.trim()
        if (!url.startsWith("wss://") && !url.startsWith("ws://")) {
            _state.value = Genie4ConnectionState.ERROR
            _statusMessage.value = "Genie 4 live streaming requires a paid-tier Gemini API server relay (wss:// URL) using models/genie-4."
            return
        }

        _state.value = Genie4ConnectionState.CONNECTING
        _statusMessage.value = "Connecting to Genie 4 Interactions API relay..."
        initAudioTrack()

        val req = Request.Builder().url(url).build()
        socket = client.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                _state.value = Genie4ConnectionState.STREAMING
                _statusMessage.value = "Genie 4 session active — initializing world_setup..."
                val setup = JSONObject()
                    .put("event", "world_setup")
                    .put("model", "models/genie-4")
                    .put(
                        "data",
                        JSONObject().put("prompt", prompt.trim())
                    )
                webSocket.send(setup.toString())
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val obj = JSONObject(text)
                    val event = obj.optString("event", obj.optString("type"))
                    val data = obj.optJSONObject("data") ?: obj
                    when (event) {
                        "video_frame", "frame" -> {
                            val b64 = data.optString("data", data.optString("frame"))
                            if (b64.isNotBlank()) {
                                val bytes = Base64.decode(b64, Base64.DEFAULT)
                                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                if (bmp != null) {
                                    _frameBitmap.value = bmp
                                    frameCounter++
                                    val now = System.currentTimeMillis()
                                    if (now - lastFpsTimestamp >= 1000L) {
                                        _fps.value = frameCounter
                                        frameCounter = 0
                                        lastFpsTimestamp = now
                                    }
                                    _statusMessage.value = "Streaming live Genie 4 world (${_fps.value} FPS)"
                                }
                            }
                        }
                        "audio_chunk", "audio" -> {
                            if (audioEnabled) {
                                val b64 = data.optString("data", data.optString("pcm"))
                                if (b64.isNotBlank()) {
                                    val pcm = Base64.decode(b64, Base64.DEFAULT)
                                    audioTrack?.write(pcm, 0, pcm.size)
                                }
                            }
                        }
                        "status" -> {
                            val msg = data.optString("message")
                            if (msg.isNotBlank()) _statusMessage.value = msg
                        }
                        "error" -> {
                            val msg = data.optString("message", "Relay returned an error")
                            _state.value = Genie4ConnectionState.ERROR
                            _statusMessage.value = msg
                        }
                    }
                } catch (e: Exception) {
                    Log.w("Genie4", "Frame parse warning: ${e.message}")
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                _state.value = Genie4ConnectionState.ERROR
                _statusMessage.value = t.localizedMessage ?: "Genie 4 relay connection failed."
                releaseAudioTrack()
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (_state.value != Genie4ConnectionState.ERROR) {
                    _state.value = Genie4ConnectionState.IDLE
                    _statusMessage.value = "Genie 4 session ended."
                }
                releaseAudioTrack()
            }
        })
    }

    fun sendUserAction(keys: List<String>, steerX: Float, steerY: Float, textSteering: String? = null) {
        if (_state.value != Genie4ConnectionState.STREAMING) return
        val data = JSONObject()
            .put("keys", JSONArray(keys))
            .put("vector", JSONObject().put("x", steerX.toDouble().coerceIn(-1.0, 1.0)).put("y", steerY.toDouble().coerceIn(-1.0, 1.0)))
        if (!textSteering.isNullOrBlank()) {
            data.put("text_steering", textSteering.trim())
        }
        val payload = JSONObject()
            .put("event", "user_action")
            .put("data", data)
        socket?.send(payload.toString())
    }

    fun stopSession() {
        runCatching {
            socket?.send(JSONObject().put("event", "complete").toString())
            socket?.close(1000, "Session complete")
        }
        socket = null
        releaseAudioTrack()
        _frameBitmap.value = null
        _fps.value = 0
        if (_state.value != Genie4ConnectionState.ERROR) {
            _state.value = Genie4ConnectionState.IDLE
        }
    }

    private fun initAudioTrack() {
        releaseAudioTrack()
        try {
            val sampleRate = 48000
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(8192)
            audioTrack = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .build()
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build().also { it.play() }
        } catch (e: Exception) {
            Log.w("Genie4", "AudioTrack init failed: ${e.message}")
        }
    }

    private fun releaseAudioTrack() {
        runCatching {
            audioTrack?.stop()
            audioTrack?.release()
        }
        audioTrack = null
    }
}
