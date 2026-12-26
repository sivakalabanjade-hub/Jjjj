package com.example.engine.gl

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.data.AppScreen
import com.example.data.BiomeType
import com.example.data.CameraMode
import com.example.data.GraphicsQuality
import com.example.data.VehicleType
import com.example.data.WeatherType
import com.example.engine.SimulationEngine
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

private const val WORLD_VS = """
uniform mat4 uMVP;
uniform mat4 uModel;
uniform vec3 uSunDir;
uniform vec3 uSunColor;
uniform vec3 uAmbientColor;
uniform vec3 uFogColor;
uniform float uFogDensity;
uniform float uUseTint;
uniform vec4 uTintColor;
uniform float uUnlit;
attribute vec3 aPos;
attribute vec3 aNorm;
attribute vec4 aCol;
varying vec4 vColor;
varying float vFog;
void main() {
    vec4 worldPos = uModel * vec4(aPos, 1.0);
    gl_Position = uMVP * vec4(aPos, 1.0);
    vec3 n = normalize(mat3(uModel) * aNorm);
    float diff = max(dot(n, normalize(uSunDir)), 0.0);
    float hemi = 0.5 + 0.5 * n.y;
    vec3 baseCol = mix(aCol.rgb, uTintColor.rgb, uUseTint);
    vec3 lit = mix(baseCol * (uAmbientColor * (0.62 + 0.38 * hemi) + uSunColor * diff * 0.92), baseCol, uUnlit);
    vColor = vec4(lit, mix(aCol.a, uTintColor.a, uUseTint));
    float dist = length(gl_Position.xyz);
    vFog = clamp(1.0 - exp(-uFogDensity * dist * dist * 0.0085 - uFogDensity * dist * 0.14), 0.0, 1.0);
}
"""

private const val WORLD_FS = """
precision mediump float;
uniform vec3 uFogColor;
varying vec4 vColor;
varying float vFog;
void main() {
    vec3 finalRgb = mix(vColor.rgb, uFogColor, vFog);
    gl_FragColor = vec4(finalRgb, vColor.a);
}
"""

private const val SKY_VS = """
attribute vec2 aPos;
varying vec2 vUv;
void main() {
    vUv = aPos * 0.5 + 0.5;
    gl_Position = vec4(aPos, 0.9999, 1.0);
}
"""

private const val SKY_FS = """
precision mediump float;
uniform vec3 uZenithColor;
uniform vec3 uHorizonColor;
uniform vec3 uGroundHaze;
uniform vec2 uSunScreen;
uniform float uSunIntensity;
uniform float uTime;
uniform float uFlash;
varying vec2 vUv;
void main() {
    float y = clamp(vUv.y, 0.0, 1.0);
    vec3 col = y > 0.44 ? mix(uHorizonColor, uZenithColor, smoothstep(0.44, 1.0, y))
                        : mix(uGroundHaze, uHorizonColor, smoothstep(0.0, 0.44, y));
    // Soft procedural cloud bands
    if (y > 0.48) {
        float cy = (y - 0.48) * 14.0;
        float cx = vUv.x * 7.5 + uTime * 0.025;
        float c1 = sin(cx + sin(cy * 1.4)) * cos(cx * 0.6 - cy * 0.9);
        float c2 = sin(cx * 1.9 - uTime * 0.018 + cy * 0.8);
        float cloud = smoothstep(0.32, 0.82, c1 * 0.65 + c2 * 0.35) * smoothstep(0.48, 0.64, y) * 0.34;
        col = mix(col, mix(uHorizonColor, vec3(1.0, 0.96, 0.9), 0.55), cloud);
    }
    // Solar / lunar glow disc
    float d = length((vUv - uSunScreen) * vec2(1.6, 1.0));
    float halo = exp(-d * 5.2) * 0.55 * uSunIntensity;
    float disc = smoothstep(0.055, 0.032, d) * uSunIntensity;
    col += vec3(1.0, 0.80, 0.45) * halo + vec3(1.0, 0.95, 0.82) * disc;
    col += vec3(0.75, 0.82, 1.0) * uFlash * 0.65;
    gl_FragColor = vec4(col, 1.0);
}
"""

/**
 * Native OpenGL ES 3D renderer for Infinite Horizons.
 * Renders dynamic golden-hour sky dome, streaming terrain, road ribbons, bridges,
 * tunnels, animated ocean, 6 detailed vehicles, AI traffic, remote multiplayer cars,
 * buildings, trees, streetlamps, service stations, landmarks, checkpoints, and weatherFX.
 */
class HorizonGlRenderer(
    private val sim: SimulationEngine
) : GLSurfaceView.Renderer {

    @Volatile var activeScreen: AppScreen = AppScreen.MENU
    @Volatile var cameraMode: CameraMode = CameraMode.CHASE
    @Volatile var quality: GraphicsQuality = GraphicsQuality.MEDIUM
    @Volatile var paused: Boolean = false
    @Volatile var garageYawOffset: Float = 0f
    @Volatile var customZenithHex: Long? = null
    @Volatile var customHorizonHex: Long? = null
    @Volatile var customFogHex: Long? = null
    @Volatile var customWorldVersion: Int = 0
    private var lastWorldVersion: Int = 0

    private var worldProgram = 0
    private var skyProgram = 0
    private var uMVP = 0; private var uModel = 0; private var uSunDir = 0
    private var uSunColor = 0; private var uAmbient = 0; private var uFogColor = 0
    private var uFogDensity = 0; private var uUseTint = 0; private var uTintColor = 0; private var uUnlit = 0
    private var aPos = 0; private var aNorm = 0; private var aCol = 0

    private var sPos = 0; private var sZenith = 0; private var sHorizon = 0
    private var sGround = 0; private var sSunScreen = 0; private var sSunInt = 0
    private var sTime = 0; private var sFlash = 0

    private lateinit var skyQuad: java.nio.FloatBuffer
    private lateinit var unitBox: GlMesh
    private lateinit var wheelMesh: GlMesh

    private var terrainMesh: GlMesh? = null
    private var roadMesh: GlMesh? = null
    private var propsMesh: GlMesh? = null
    private var lastChunkCenterS = Float.NaN
    private var lastBiome: BiomeType? = null
    private var lastQuality: GraphicsQuality? = null

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var aspect = 1.6f
    private var lastFrameNs = 0L
    private var elapsedSec = 0f
    private var camX = 0f; private var camY = 5f; private var camZ = 12f
    private var lookX = 0f; private var lookY = 1f; private var lookZ = -10f
    private var orbitAngle = 0.55f

    private val weatherOffsets = FloatArray(320 * 3) { i ->
        when (i % 3) {
            0 -> (Random.nextFloat() - 0.5f) * 34f
            1 -> Random.nextFloat() * 18f
            else -> (Random.nextFloat() - 0.5f) * 38f
        }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glClearColor(0.06f, 0.08f, 0.11f, 1f)

        worldProgram = createProgram(WORLD_VS, WORLD_FS)
        uMVP = GLES20.glGetUniformLocation(worldProgram, "uMVP")
        uModel = GLES20.glGetUniformLocation(worldProgram, "uModel")
        uSunDir = GLES20.glGetUniformLocation(worldProgram, "uSunDir")
        uSunColor = GLES20.glGetUniformLocation(worldProgram, "uSunColor")
        uAmbient = GLES20.glGetUniformLocation(worldProgram, "uAmbientColor")
        uFogColor = GLES20.glGetUniformLocation(worldProgram, "uFogColor")
        uFogDensity = GLES20.glGetUniformLocation(worldProgram, "uFogDensity")
        uUseTint = GLES20.glGetUniformLocation(worldProgram, "uUseTint")
        uTintColor = GLES20.glGetUniformLocation(worldProgram, "uTintColor")
        uUnlit = GLES20.glGetUniformLocation(worldProgram, "uUnlit")
        aPos = GLES20.glGetAttribLocation(worldProgram, "aPos")
        aNorm = GLES20.glGetAttribLocation(worldProgram, "aNorm")
        aCol = GLES20.glGetAttribLocation(worldProgram, "aCol")

        skyProgram = createProgram(SKY_VS, SKY_FS)
        sPos = GLES20.glGetAttribLocation(skyProgram, "aPos")
        sZenith = GLES20.glGetUniformLocation(skyProgram, "uZenithColor")
        sHorizon = GLES20.glGetUniformLocation(skyProgram, "uHorizonColor")
        sGround = GLES20.glGetUniformLocation(skyProgram, "uGroundHaze")
        sSunScreen = GLES20.glGetUniformLocation(skyProgram, "uSunScreen")
        sSunInt = GLES20.glGetUniformLocation(skyProgram, "uSunIntensity")
        sTime = GLES20.glGetUniformLocation(skyProgram, "uTime")
        sFlash = GLES20.glGetUniformLocation(skyProgram, "uFlash")

        val quad = floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)
        skyQuad = ByteBuffer.allocateDirect(quad.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
                put(quad); position(0)
            }

        unitBox = createUnitBoxMesh()
        wheelMesh = createWheelMesh()
        lastChunkCenterS = Float.NaN
        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        aspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNs) / 1_000_000_000.0f).coerceIn(0.001f, 0.05f)
        lastFrameNs = now
        elapsedSec += dt

        val shouldStep = activeScreen == AppScreen.DRIVING && !paused
        if (shouldStep) {
            sim.step(dt, paused = false)
        }

        // Rebuild chunk mesh if moved significantly or biome/quality changed
        val focusZ = if (sim.walker.active) sim.walker.z else sim.vehicle.z
        val centerS = -focusZ
        if (lastChunkCenterS.isNaN() || abs(centerS - lastChunkCenterS) > 36f ||
            lastBiome != sim.biome || lastQuality != quality || lastWorldVersion != customWorldVersion
        ) {
            rebuildWorldChunks(centerS)
            lastChunkCenterS = centerS
            lastBiome = sim.biome
            lastQuality = quality
            lastWorldVersion = customWorldVersion
        }

        val atmo = computeAtmosphere(sim.timeOfDayHours, sim.weather, sim.lightningFlash)
        updateCamera(dt)

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        // 1. Sky Dome
        GLES20.glDepthMask(false)
        GLES20.glUseProgram(skyProgram)
        skyQuad.position(0)
        GLES20.glVertexAttribPointer(sPos, 2, GLES20.GL_FLOAT, false, 0, skyQuad)
        GLES20.glEnableVertexAttribArray(sPos)
        GLES20.glUniform3f(sZenith, atmo.zenith[0], atmo.zenith[1], atmo.zenith[2])
        GLES20.glUniform3f(sHorizon, atmo.horizon[0], atmo.horizon[1], atmo.horizon[2])
        GLES20.glUniform3f(sGround, atmo.fog[0], atmo.fog[1], atmo.fog[2])
        GLES20.glUniform2f(sSunScreen, 0.62f, 0.56f + atmo.sunElevation * 0.24f)
        GLES20.glUniform1f(sSunInt, atmo.sunDiscIntensity)
        GLES20.glUniform1f(sTime, elapsedSec)
        GLES20.glUniform1f(sFlash, sim.lightningFlash)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDepthMask(true)

        // 2. World Pass
        GLES20.glUseProgram(worldProgram)
        GLES20.glUniform3f(uSunDir, atmo.sunDir[0], atmo.sunDir[1], atmo.sunDir[2])
        GLES20.glUniform3f(uSunColor, atmo.sunColor[0], atmo.sunColor[1], atmo.sunColor[2])
        GLES20.glUniform3f(uAmbient, atmo.ambient[0], atmo.ambient[1], atmo.ambient[2])
        GLES20.glUniform3f(uFogColor, atmo.fog[0], atmo.fog[1], atmo.fog[2])
        GLES20.glUniform1f(uFogDensity, atmo.fogDensity)
        GLES20.glUniform1f(uUseTint, 0f)
        GLES20.glUniform1f(uUnlit, 0f)

        Matrix.setIdentityM(modelMatrix, 0)
        drawMesh(terrainMesh, modelMatrix)
        drawMesh(roadMesh, modelMatrix)
        drawMesh(propsMesh, modelMatrix)

        // Animated Ocean plane
        if (sim.world.hasOcean()) {
            drawOcean(focusZ, atmo)
        }

        // Service stations, landmarks, checkpoints, convoy beacon
        drawStations()
        drawLandmarks()
        drawCheckpoints()
        sim.convoyWaypoint?.let { wp ->
            val wy = sim.world.terrainHeight(wp.x, wp.z)
            drawBeacon(wp.x, wy, wp.z, 0.18f, 0.77f, 0.71f, 32f)
        }

        // AI Traffic & Pedestrians
        for (car in sim.traffic) {
            drawSimpleBoxCar(car.x, car.y, car.z, car.yaw, car.length, car.width, car.height, car.paintHex, sim.isHeadlightsOn())
        }
        for (ped in sim.pedestrians) {
            drawPerson(ped.x, ped.y, ped.z, 0f, ped.colorHex, elapsedSec * 4f + ped.id)
        }

        // Remote Multiplayer Drivers
        for (rp in sim.remotePlayers) {
            if (rp.onFoot) {
                drawPerson(rp.x, rp.y, rp.z, rp.yaw, rp.paintHex, elapsedSec * 5f)
            } else {
                drawDetailedVehicle(
                    type = rp.vehicleType,
                    paintHex = rp.paintHex,
                    spoiler = rp.vehicleType.hasSpoiler,
                    x = rp.x, y = rp.y, z = rp.z,
                    yaw = rp.yaw, pitch = rp.pitch, roll = rp.roll,
                    steerAngle = 0f, wheelSpin = elapsedSec * rp.speedKmh * 0.14f,
                    headlightsOn = rp.headlightsOn, braking = false
                )
            }
            if (rp.hornPulseActive) {
                val pulse = 2.4f + (sin(elapsedSec * 14f) * 0.5f + 0.5f) * 3.8f
                drawBox(rp.x, rp.y + 0.18f, rp.z, 0f, 0f, 0f, pulse, 0.08f, pulse, 0.22f, 0.74f, 0.97f, 0.45f, unlit = true)
            }
            // Floating teammate marker diamond
            drawBox(rp.x, rp.y + 2.85f + sin(elapsedSec * 3f) * 0.18f, rp.z, elapsedSec * 1.4f, 0f, 0f, 0.6f, 0.6f, 0.6f, 0.22f, 0.74f, 0.97f, 0.92f, unlit = true)
        }

        // Local Vehicle (hide chassis body only when inside cockpit/hood looking out, show hood!)
        val v = sim.vehicle
        val showLocalCar = activeScreen != AppScreen.DRIVING || cameraMode != CameraMode.COCKPIT
        if (showLocalCar) {
            drawDetailedVehicle(
                type = sim.vehicleType,
                paintHex = sim.customization.paintHex,
                spoiler = sim.customization.spoilerEnabled,
                x = v.x, y = v.y, z = v.z,
                yaw = v.yaw, pitch = v.pitch, roll = v.roll,
                steerAngle = v.steerAngle, wheelSpin = v.wheelSpin,
                headlightsOn = sim.isHeadlightsOn(),
                braking = sim.input.brake > 0.1f || sim.input.handbrake
            )
        }

        // Walk mode avatar
        if (sim.walker.active && activeScreen == AppScreen.DRIVING) {
            drawPerson(sim.walker.x, sim.walker.y, sim.walker.z, sim.walker.yaw, 0xFFF5A623L, sim.walker.walkPhase)
        }

        // Weather particles (Rain / Snow) & drift smoke
        if (activeScreen == AppScreen.DRIVING) {
            if (sim.weather.precipitationIntensity > 0.05f) {
                drawWeatherParticles(sim.weather)
            }
            if (v.drifting && !sim.walker.active) {
                drawDriftSmoke(v.x, v.y, v.z, v.yaw)
            }
        }
    }

    private fun updateCamera(dt: Float) {
        val v = sim.vehicle
        val fov = when {
            activeScreen == AppScreen.GARAGE -> 42f
            activeScreen == AppScreen.DRIVING && !sim.walker.active -> (58f + (v.speedKmh / 240f) * 14f).coerceAtMost(74f)
            else -> 54f
        }
        Matrix.perspectiveM(projMatrix, 0, fov, aspect, 0.35f, quality.drawDistance)

        if (activeScreen == AppScreen.MENU || activeScreen == AppScreen.WORLD_SELECT ||
            activeScreen == AppScreen.MULTIPLAYER_LOBBY || activeScreen == AppScreen.SETTINGS
        ) {
            orbitAngle += dt * 0.18f
            val dist = 9.5f
            camX = v.x + sin(orbitAngle) * dist
            camZ = v.z + cos(orbitAngle) * dist
            camY = v.y + 2.8f + sin(orbitAngle * 0.7f) * 0.5f
            lookX = v.x; lookY = v.y + 0.9f; lookZ = v.z
        } else if (activeScreen == AppScreen.GARAGE) {
            val angle = garageYawOffset + elapsedSec * 0.22f
            val dist = 7.4f
            camX = v.x + sin(angle) * dist
            camZ = v.z + cos(angle) * dist
            camY = v.y + 2.0f
            lookX = v.x; lookY = v.y + 0.65f; lookZ = v.z
        } else if (sim.walker.active) {
            val w = sim.walker
            val dist = 5.4f
            val tX = w.x + sin(w.yaw) * dist
            val tZ = w.z + cos(w.yaw) * dist
            val tY = w.y + 2.5f
            val s = (dt * 7f).coerceAtMost(1f)
            camX = lerp(camX, tX, s); camY = lerp(camY, tY, s); camZ = lerp(camZ, tZ, s)
            lookX = w.x - sin(w.yaw) * 4f; lookY = w.y + 1.3f; lookZ = w.z - cos(w.yaw) * 4f
        } else {
            val fwdX = -sin(v.yaw)
            val fwdZ = -cos(v.yaw)
            val s = (dt * 8.5f).coerceAtMost(1f)
            val shake = if (v.speedKmh > 120f) (sin(elapsedSec * 29f) * 0.025f) else 0f
            when (cameraMode) {
                CameraMode.CHASE -> {
                    val dist = 7.6f + (v.speedKmh / 300f) * 1.8f
                    val tX = v.x - fwdX * dist
                    val tZ = v.z - fwdZ * dist
                    val tY = v.y + 2.75f + sim.vehicleType.cabinHeight * 0.55f + shake
                    camX = lerp(camX, tX, s); camY = lerp(camY, tY, s); camZ = lerp(camZ, tZ, s)
                    lookX = v.x + fwdX * 10f; lookY = v.y + 1.0f; lookZ = v.z + fwdZ * 10f
                }
                CameraMode.HOOD -> {
                    camX = v.x + fwdX * (sim.vehicleType.length * 0.24f)
                    camZ = v.z + fwdZ * (sim.vehicleType.length * 0.24f)
                    camY = v.y + sim.vehicleType.bodyHeight + 0.58f + shake
                    lookX = v.x + fwdX * 24f; lookY = v.y + sim.vehicleType.bodyHeight + 0.1f; lookZ = v.z + fwdZ * 24f
                }
                CameraMode.COCKPIT -> {
                    camX = v.x + fwdX * 0.15f
                    camZ = v.z + fwdZ * 0.15f
                    camY = v.y + sim.vehicleType.bodyHeight + sim.vehicleType.cabinHeight * 0.65f + shake
                    lookX = v.x + fwdX * 30f; lookY = camY - 0.12f; lookZ = v.z + fwdZ * 30f
                }
            }
        }

        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, lookX, lookY, lookZ, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
    }

    private fun rebuildWorldChunks(centerS: Float) {
        val world = sim.world
        val biome = sim.biome
        val halfSpan = 210f
        val zSteps = quality.terrainSegments
        val xCols = 14
        val stepS = (halfSpan * 2f) / zSteps

        // 1. Terrain mesh
        val tmb = MeshBuilder(zSteps * xCols * 60)
        val xSpread = 98f
        for (i in 0 until zSteps) {
            val s0 = centerS - 75f + i * stepS
            val s1 = s0 + stepS
            val rx0 = world.roadCenterX(s0)
            val rx1 = world.roadCenterX(s1)
            val z0 = -s0; val z1 = -s1

            for (j in 0 until xCols) {
                val u0 = (j.toFloat() / xCols) * 2f - 1f
                val u1 = ((j + 1).toFloat() / xCols) * 2f - 1f
                val x00 = rx0 + u0 * xSpread; val x01 = rx0 + u1 * xSpread
                val x10 = rx1 + u0 * xSpread; val x11 = rx1 + u1 * xSpread
                val y00 = world.terrainHeight(x00, z0)
                val y01 = world.terrainHeight(x01, z0)
                val y10 = world.terrainHeight(x10, z1)
                val y11 = world.terrainHeight(x11, z1)

                val avgY = (y00 + y01 + y10 + y11) * 0.25f
                val col = terrainColor(biome, avgY, abs((u0 + u1) * 0.5f))
                // Approximate normal from cross slope
                val nx = (y00 - y01) * 0.08f
                val nz = (y00 - y10) * 0.08f
                val nLen = sqrt(nx * nx + 1f + nz * nz)
                tmb.quad(
                    x00, y00, z0, x01, y01, z0, x11, y11, z1, x10, y10, z1,
                    nx / nLen, 1f / nLen, nz / nLen,
                    col[0], col[1], col[2]
                )
            }
        }
        terrainMesh = tmb.build()

        // 2. Road ribbon + dashed center markings + bridge piers + tunnel arches
        val rmb = MeshBuilder(zSteps * 180)
        val hw = world.roadHalfWidth()
        for (i in 0 until zSteps) {
            val s0 = centerS - 75f + i * stepS
            val s1 = s0 + stepS
            val r0 = world.sampleRoad(s0)
            val r1 = world.sampleRoad(s1)
            val yOff = 0.06f
            // Asphalt
            rmb.quad(
                r0.x - hw, r0.y + yOff, r0.z,
                r0.x + hw, r0.y + yOff, r0.z,
                r1.x + hw, r1.y + yOff, r1.z,
                r1.x - hw, r1.y + yOff, r1.z,
                0f, 1f, 0f,
                0.16f, 0.17f, 0.20f
            )
            // Sidewalk / shoulder curbs
            val curb = 0.9f
            rmb.quad(r0.x - hw - curb, r0.y + 0.14f, r0.z, r0.x - hw, r0.y + 0.14f, r0.z, r1.x - hw, r1.y + 0.14f, r1.z, r1.x - hw - curb, r1.y + 0.14f, r1.z, 0f, 1f, 0f, 0.56f, 0.55f, 0.52f)
            rmb.quad(r0.x + hw, r0.y + 0.14f, r0.z, r0.x + hw + curb, r0.y + 0.14f, r0.z, r1.x + hw + curb, r1.y + 0.14f, r1.z, r1.x + hw, r1.y + 0.14f, r1.z, 0f, 1f, 0f, 0.56f, 0.55f, 0.52f)
            // Center dashed amber/white stripe
            if (i % 2 == 0) {
                val sw = 0.18f
                val isYellow = biome != BiomeType.CITY
                rmb.quad(
                    r0.x - sw, r0.y + 0.09f, r0.z,
                    r0.x + sw, r0.y + 0.09f, r0.z,
                    r1.x + sw, r1.y + 0.09f, r1.z,
                    r1.x - sw, r1.y + 0.09f, r1.z,
                    0f, 1f, 0f,
                    if (isYellow) 0.96f else 0.92f, if (isYellow) 0.72f else 0.92f, if (isYellow) 0.22f else 0.92f
                )
            }
            // Bridge rails & piers
            if (r0.isBridge) {
                rmb.box(r0.x - hw - 0.3f, r0.y + 0.9f, r0.z, 0.45f, 1.4f, stepS, 0.78f, 0.76f, 0.72f)
                rmb.box(r0.x + hw + 0.3f, r0.y + 0.9f, r0.z, 0.45f, 1.4f, stepS, 0.78f, 0.76f, 0.72f)
                if (i % 3 == 0) {
                    rmb.box(r0.x - hw + 1.5f, r0.y - 4f, r0.z, 1.4f, 8f, 1.4f, 0.52f, 0.53f, 0.55f)
                    rmb.box(r0.x + hw - 1.5f, r0.y - 4f, r0.z, 1.4f, 8f, 1.4f, 0.52f, 0.53f, 0.55f)
                }
            }
            // Tunnel arches
            if (r0.isTunnel) {
                rmb.box(r0.x - hw - 0.9f, r0.y + 3.6f, r0.z, 1.8f, 7.2f, stepS * 1.04f, 0.24f, 0.25f, 0.28f)
                rmb.box(r0.x + hw + 0.9f, r0.y + 3.6f, r0.z, 1.8f, 7.2f, stepS * 1.04f, 0.24f, 0.25f, 0.28f)
                rmb.box(r0.x, r0.y + 7.2f, r0.z, hw * 2f + 3.6f, 1.4f, stepS * 1.04f, 0.20f, 0.21f, 0.24f)
                if (i % 2 == 0) {
                    rmb.box(r0.x, r0.y + 6.3f, r0.z, 2.2f, 0.18f, 0.9f, 1.0f, 0.85f, 0.45f)
                }
            }
        }
        roadMesh = rmb.build()

        // 3. Static chunk scenery: buildings, trees, rocks, streetlamps
        val pmb = MeshBuilder(quality.propCount * 160)
        val nightGlow = sim.isHeadlightsOn()
        val spacing = 14f
        val startIdx = kotlin.math.floor((centerS - 65f) / spacing).toInt()
        val endIdx = startIdx + (quality.propCount / 2)
        for (idx in startIdx..endIdx) {
            val s = idx * spacing
            val road = world.sampleRoad(s)
            if (road.isBridge || road.isTunnel) continue
            val hash = ((idx * 1103515245 + 12345) and 0x7fffffff)
            val leftRand = (hash % 100) / 100f
            val rightRand = ((hash / 100) % 100) / 100f

            // Streetlights periodically
            if (idx % 3 == 0) {
                val side = if (idx % 6 == 0) -1f else 1f
                val lx = road.x + side * (hw + 1.5f)
                val ly = world.terrainHeight(lx, road.z)
                pmb.box(lx, ly + 3.4f, road.z, 0.22f, 6.8f, 0.22f, 0.30f, 0.33f, 0.38f)
                pmb.box(lx - side * 1.1f, ly + 6.7f, road.z, 2.4f, 0.18f, 0.28f, 0.35f, 0.38f, 0.42f)
                val bulb = if (nightGlow) floatArrayOf(1.0f, 0.84f, 0.42f) else floatArrayOf(0.75f, 0.78f, 0.82f)
                pmb.box(lx - side * 1.9f, ly + 6.5f, road.z, 0.6f, 0.18f, 0.38f, bulb[0], bulb[1], bulb[2])
            }

            // Left side prop
            val lOff = hw + 9f + leftRand * 22f
            val lx = road.x - lOff
            val ly = world.terrainHeight(lx, road.z)
            addBiomeProp(pmb, biome, lx, ly, road.z, leftRand, hash, nightGlow)

            // Right side prop (avoid putting skyscrapers in ocean!)
            val rOff = hw + 9f + rightRand * 22f
            val rx = road.x + rOff
            val ry = world.terrainHeight(rx, road.z)
            if (!world.hasOcean() || ry > world.oceanY() + 0.6f) {
                addBiomeProp(pmb, biome, rx, ry, road.z, rightRand, hash + 7, nightGlow)
            }
        }
        propsMesh = pmb.build()
    }

    private fun addBiomeProp(
        mb: MeshBuilder,
        biome: BiomeType,
        x: Float, y: Float, z: Float,
        seed: Float, hash: Int, nightGlow: Boolean
    ) {
        val bDens = sim.world.effectiveBuildingDensity()
        val tDens = sim.world.effectiveTreeDensity()
        if (seed < bDens * 0.55f) {
            val w = 7f + (hash % 8)
            val d = 7f + ((hash / 5) % 8)
            val h = if (biome == BiomeType.CITY || biome == BiomeType.REAL_WORLD_MAPS) 18f + (hash % 36) else 5f + (hash % 7)
            val tone = 0.24f + ((hash % 18) / 100f)
            mb.box(x, y + h * 0.5f, z, w, h, d, tone, tone + 0.02f, tone + 0.05f)
            // Warm architectural window bands
            val winR = if (nightGlow) 0.98f else 0.52f
            val winG = if (nightGlow) 0.78f else 0.65f
            val winB = if (nightGlow) 0.42f else 0.78f
            val floors = (h / 5.5f).toInt().coerceIn(1, 5)
            for (f in 1..floors) {
                val fy = y + f * (h / (floors + 1))
                mb.box(x, fy, z, w + 0.14f, 0.85f, d + 0.14f, winR, winG, winB)
            }
        } else if (seed < bDens * 0.55f + tDens * 0.65f) {
            if (biome == BiomeType.DESERT) {
                // Red rock boulder / cactus
                if (hash % 2 == 0) {
                    mb.box(x, y + 1.4f, z, 3.8f, 2.8f, 3.2f, 0.68f, 0.36f, 0.22f)
                } else {
                    mb.cylinderY(x, y, z, 0.35f, 0.28f, 4.2f, 6, 0.25f, 0.48f, 0.22f)
                }
            } else {
                val trunkH = 2.6f + (hash % 3) * 0.7f
                mb.cylinderY(x, y, z, 0.32f, 0.22f, trunkH, 5, 0.36f, 0.24f, 0.14f)
                val green = if (biome == BiomeType.TROPICAL) floatArrayOf(0.18f, 0.54f, 0.24f) else floatArrayOf(0.14f, 0.36f, 0.19f)
                mb.cylinderY(x, y + trunkH * 0.8f, z, 2.3f, 0.18f, 4.4f, 6, green[0], green[1], green[2])
            }
        }
    }

    private fun terrainColor(biome: BiomeType, y: Float, edge: Float): FloatArray = when (biome) {
        BiomeType.COASTAL -> when {
            y < -0.6f -> floatArrayOf(0.68f, 0.58f, 0.42f)
            y < 6f -> floatArrayOf(0.28f, 0.38f, 0.22f)
            else -> floatArrayOf(0.38f, 0.35f, 0.30f)
        }
        BiomeType.CITY, BiomeType.REAL_WORLD_MAPS -> floatArrayOf(0.18f + edge * 0.04f, 0.20f + edge * 0.03f, 0.23f)
        BiomeType.TROPICAL -> if (y < 0.8f) floatArrayOf(0.76f, 0.68f, 0.48f) else floatArrayOf(0.19f, 0.48f, 0.22f)
        BiomeType.MOUNTAIN -> when {
            y > 26f -> floatArrayOf(0.86f, 0.88f, 0.92f)
            y > 14f -> floatArrayOf(0.42f, 0.43f, 0.46f)
            else -> floatArrayOf(0.20f, 0.34f, 0.21f)
        }
        BiomeType.FOREST -> floatArrayOf(0.17f + edge * 0.05f, 0.32f, 0.17f)
        BiomeType.DESERT -> floatArrayOf(0.76f - edge * 0.08f, 0.52f - edge * 0.06f, 0.30f)
    }

    private fun drawOcean(focusZ: Float, atmo: AtmosphereParams) {
        val y = sim.world.oceanY() + sin(elapsedSec * 1.4f) * 0.12f
        val r = lerp(0.05f, 0.14f, atmo.sunElevation.coerceAtLeast(0f))
        val g = lerp(0.16f, 0.42f, atmo.sunElevation.coerceAtLeast(0f))
        val b = lerp(0.26f, 0.48f, atmo.sunElevation.coerceAtLeast(0f))
        drawBox(sim.vehicle.x + 115f, y, focusZ - 60f, 0f, 0f, 0f, 260f, 0.1f, 520f, r, g, b, 0.84f)
    }

    private fun drawStations() {
        for (st in sim.stations) {
            val accentR = if (st.isGarage) 0.96f else 0.18f
            val accentG = if (st.isGarage) 0.65f else 0.77f
            val accentB = if (st.isGarage) 0.14f else 0.71f
            // Pillars
            drawBox(st.x - 4f, st.y + 2.5f, st.z - 4f, 0f, 0f, 0f, 0.6f, 5f, 0.6f, 0.82f, 0.84f, 0.88f)
            drawBox(st.x + 4f, st.y + 2.5f, st.z - 4f, 0f, 0f, 0f, 0.6f, 5f, 0.6f, 0.82f, 0.84f, 0.88f)
            drawBox(st.x - 4f, st.y + 2.5f, st.z + 4f, 0f, 0f, 0f, 0.6f, 5f, 0.6f, 0.82f, 0.84f, 0.88f)
            drawBox(st.x + 4f, st.y + 2.5f, st.z + 4f, 0f, 0f, 0f, 0.6f, 5f, 0.6f, 0.82f, 0.84f, 0.88f)
            // Canopy roof
            drawBox(st.x, st.y + 5.2f, st.z, 0f, 0f, 0f, 10.5f, 0.7f, 10.5f, accentR, accentG, accentB, unlit = false)
            // Ground bay pad
            drawBox(st.x, st.y + 0.08f, st.z, 0f, 0f, 0f, 9.6f, 0.08f, 9.6f, accentR, accentG, accentB, 0.28f, unlit = true)
        }
    }

    private fun drawLandmarks() {
        for (lm in sim.landmarks) {
            if (lm.id !in sim.discoveredIds) {
                drawBeacon(lm.x, lm.y, lm.z, 0.96f, 0.65f, 0.14f, 22f)
            }
        }
    }

    private fun drawCheckpoints() {
        val cp = sim.checkpoints.getOrNull(sim.activeCheckpointIdx) ?: return
        val hw = cp.radius * 0.65f
        drawBox(cp.x - hw, cp.y + 4.5f, cp.z, 0f, 0f, 0f, 0.9f, 9f, 0.9f, 0.96f, 0.65f, 0.14f, 0.9f, unlit = true)
        drawBox(cp.x + hw, cp.y + 4.5f, cp.z, 0f, 0f, 0f, 0.9f, 9f, 0.9f, 0.96f, 0.65f, 0.14f, 0.9f, unlit = true)
        drawBox(cp.x, cp.y + 8.8f, cp.z, 0f, 0f, 0f, hw * 2f + 1f, 0.9f, 1.1f, 0.18f, 0.77f, 0.71f, 0.95f, unlit = true)
    }

    private fun drawBeacon(x: Float, y: Float, z: Float, r: Float, g: Float, b: Float, h: Float) {
        drawBox(x, y + h * 0.5f, z, 0f, 0f, 0f, 0.65f, h, 0.65f, r, g, b, 0.36f, unlit = true)
        drawBox(x, y + 3.2f + sin(elapsedSec * 2.5f) * 0.4f, z, elapsedSec, 0.4f, 0f, 1.4f, 1.4f, 1.4f, r, g, b, 0.9f, unlit = true)
    }

    private fun drawDetailedVehicle(
        type: VehicleType,
        paintHex: Long,
        spoiler: Boolean,
        x: Float, y: Float, z: Float,
        yaw: Float, pitch: Float, roll: Float,
        steerAngle: Float, wheelSpin: Float,
        headlightsOn: Boolean, braking: Boolean
    ) {
        val r = argbR(paintHex); val g = argbG(paintHex); val b = argbB(paintHex)
        val base = FloatArray(16)
        Matrix.setIdentityM(base, 0)
        Matrix.translateM(base, 0, x, y, z)
        Matrix.rotateM(base, 0, Math.toDegrees(yaw.toDouble()).toFloat(), 0f, 1f, 0f)
        Matrix.rotateM(base, 0, Math.toDegrees(pitch.toDouble()).toFloat(), 1f, 0f, 0f)
        Matrix.rotateM(base, 0, Math.toDegrees(roll.toDouble()).toFloat(), 0f, 0f, 1f)

        val l = type.length; val w = type.width; val bh = type.bodyHeight; val ch = type.cabinHeight
        // Ground contact shadow
        drawPart(base, 0f, -type.clearance + 0.04f, 0f, w * 1.12f, 0.04f, l * 1.06f, 0.03f, 0.04f, 0.06f, 0.58f, unlit = true)
        // Lower chassis body
        drawPart(base, 0f, bh * 0.5f, 0f, w, bh, l, r, g, b)
        // Side trim / diffuser
        drawPart(base, 0f, 0.10f, 0f, w + 0.04f, 0.18f, l * 0.98f, 0.10f, 0.11f, 0.14f)

        // Cabin (positioned depending on truck bed vs sedan vs supercar)
        val cabLen = if (type.isTruckBed) l * 0.42f else if (type == VehicleType.SUV || type == VehicleType.OFF_ROAD_4X4) l * 0.62f else l * 0.50f
        val cabZ = if (type.isTruckBed) -l * 0.08f else l * 0.06f
        drawPart(base, 0f, bh + ch * 0.46f, cabZ, w * 0.86f, ch, cabLen, 0.11f, 0.15f, 0.22f, 0.92f)
        // Roof cap in body paint
        drawPart(base, 0f, bh + ch * 0.96f, cabZ, w * 0.80f, 0.09f, cabLen * 0.82f, r, g, b)

        if (spoiler) {
            drawPart(base, 0f, bh + 0.34f, l * 0.44f, w * 0.94f, 0.08f, 0.34f, 0.12f, 0.13f, 0.16f)
            drawPart(base, -w * 0.32f, bh + 0.17f, l * 0.44f, 0.08f, 0.34f, 0.22f, 0.12f, 0.13f, 0.16f)
            drawPart(base, w * 0.32f, bh + 0.17f, l * 0.44f, 0.08f, 0.34f, 0.22f, 0.12f, 0.13f, 0.16f)
        }
        if (type.hasRoofRack) {
            drawPart(base, -w * 0.33f, bh + ch + 0.1f, cabZ, 0.08f, 0.10f, cabLen * 0.72f, 0.18f, 0.20f, 0.24f)
            drawPart(base, w * 0.33f, bh + ch + 0.1f, cabZ, 0.08f, 0.10f, cabLen * 0.72f, 0.18f, 0.20f, 0.24f)
        }

        // Headlights (-Z forward)
        val hl = if (headlightsOn) 1.0f else 0.72f
        drawPart(base, -w * 0.34f, bh * 0.62f, -l * 0.505f, 0.38f, 0.16f, 0.08f, 1.0f, 0.95f * hl, 0.76f * hl, unlit = headlightsOn)
        drawPart(base, w * 0.34f, bh * 0.62f, -l * 0.505f, 0.38f, 0.16f, 0.08f, 1.0f, 0.95f * hl, 0.76f * hl, unlit = headlightsOn)
        if (headlightsOn) {
            // Subtle headlight beams on the road ahead
            drawPart(base, -w * 0.36f, -type.clearance + 0.14f, -l * 0.5f - 6.5f, 1.6f, 0.04f, 12.5f, 1.0f, 0.92f, 0.68f, 0.16f, unlit = true)
            drawPart(base, w * 0.36f, -type.clearance + 0.14f, -l * 0.5f - 6.5f, 1.6f, 0.04f, 12.5f, 1.0f, 0.92f, 0.68f, 0.16f, unlit = true)
        }

        // Taillights (+Z rear)
        val tlAlpha = if (braking) 1.0f else 0.85f
        drawPart(base, -w * 0.34f, bh * 0.64f, l * 0.505f, 0.42f, 0.15f, 0.08f, 0.96f, if (braking) 0.12f else 0.2f, 0.12f, tlAlpha, unlit = true)
        drawPart(base, w * 0.34f, bh * 0.64f, l * 0.505f, 0.42f, 0.15f, 0.08f, 0.96f, if (braking) 0.12f else 0.2f, 0.12f, tlAlpha, unlit = true)

        // 4 Rotating Wheels (front steer pivot)
        val wx = w * 0.48f
        val wf = -l * 0.31f
        val wr = l * 0.32f
        val wy = type.wheelRadius - type.clearance
        val steerDeg = Math.toDegrees(steerAngle.toDouble()).toFloat()
        val spinDeg = Math.toDegrees((-wheelSpin).toDouble()).toFloat()
        drawWheel(base, -wx, wy, wf, type.wheelRadius, steerDeg, spinDeg)
        drawWheel(base, wx, wy, wf, type.wheelRadius, steerDeg, spinDeg)
        drawWheel(base, -wx, wy, wr, type.wheelRadius, 0f, spinDeg)
        drawWheel(base, wx, wy, wr, type.wheelRadius, 0f, spinDeg)
    }

    private fun drawWheel(parent: FloatArray, x: Float, y: Float, z: Float, radius: Float, steerDeg: Float, spinDeg: Float) {
        val m = parent.copyOf()
        Matrix.translateM(m, 0, x, y, z)
        if (steerDeg != 0f) Matrix.rotateM(m, 0, steerDeg, 0f, 1f, 0f)
        Matrix.rotateM(m, 0, spinDeg, 1f, 0f, 0f)
        Matrix.scaleM(m, 0, radius, radius, radius)
        GLES20.glUniform1f(uUseTint, 0f)
        GLES20.glUniform1f(uUnlit, 0f)
        drawMesh(wheelMesh, m)
    }

    private fun drawSimpleBoxCar(x: Float, y: Float, z: Float, yaw: Float, l: Float, w: Float, h: Float, paintHex: Long, headlights: Boolean) {
        val base = FloatArray(16)
        Matrix.setIdentityM(base, 0)
        Matrix.translateM(base, 0, x, y + 0.3f, z)
        Matrix.rotateM(base, 0, Math.toDegrees(yaw.toDouble()).toFloat(), 0f, 1f, 0f)
        drawPart(base, 0f, h * 0.34f, 0f, w, h * 0.56f, l, argbR(paintHex), argbG(paintHex), argbB(paintHex))
        drawPart(base, 0f, h * 0.78f, 0.1f, w * 0.84f, h * 0.42f, l * 0.52f, 0.12f, 0.16f, 0.22f)
        if (headlights) {
            drawPart(base, -w * 0.34f, h * 0.38f, -l * 0.51f, 0.3f, 0.14f, 0.08f, 1f, 0.94f, 0.72f, unlit = true)
            drawPart(base, w * 0.34f, h * 0.38f, -l * 0.51f, 0.3f, 0.14f, 0.08f, 1f, 0.94f, 0.72f, unlit = true)
        }
        drawPart(base, -w * 0.34f, h * 0.38f, l * 0.51f, 0.3f, 0.12f, 0.08f, 0.92f, 0.16f, 0.16f, unlit = true)
        drawPart(base, w * 0.34f, h * 0.38f, l * 0.51f, 0.3f, 0.12f, 0.08f, 0.92f, 0.16f, 0.16f, unlit = true)
    }

    private fun drawPerson(x: Float, y: Float, z: Float, yaw: Float, colorHex: Long, phase: Float) {
        val base = FloatArray(16)
        Matrix.setIdentityM(base, 0)
        Matrix.translateM(base, 0, x, y, z)
        Matrix.rotateM(base, 0, Math.toDegrees(yaw.toDouble()).toFloat(), 0f, 1f, 0f)
        val swing = sin(phase) * 0.20f
        // Legs
        drawPart(base, -0.14f, 0.42f, swing, 0.18f, 0.84f, 0.2f, 0.16f, 0.20f, 0.28f)
        drawPart(base, 0.14f, 0.42f, -swing, 0.18f, 0.84f, 0.2f, 0.16f, 0.20f, 0.28f)
        // Torso
        drawPart(base, 0f, 1.15f, 0f, 0.46f, 0.66f, 0.26f, argbR(colorHex), argbG(colorHex), argbB(colorHex))
        // Head
        drawPart(base, 0f, 1.66f, 0f, 0.30f, 0.30f, 0.30f, 0.88f, 0.72f, 0.58f)
    }

    private fun drawWeatherParticles(weather: WeatherType) {
        val isSnow = weather == WeatherType.SNOW
        val count = quality.particleCount.coerceAtMost(320)
        val fallSpeed = if (isSnow) 3.4f else 19.0f
        val sizeY = if (isSnow) 0.14f else 0.75f
        val sizeXZ = if (isSnow) 0.14f else 0.03f
        val colR = if (isSnow) 0.96f else 0.76f
        val colG = if (isSnow) 0.97f else 0.84f
        val colB = if (isSnow) 1.0f else 0.95f
        val alpha = if (isSnow) 0.78f else 0.42f
        val cx = sim.vehicle.x; val cy = sim.vehicle.y; val cz = sim.vehicle.z

        for (i in 0 until count) {
            val ox = weatherOffsets[i * 3]
            val oy = ((weatherOffsets[i * 3 + 1] - elapsedSec * fallSpeed) % 18f + 18f) % 18f
            val oz = weatherOffsets[i * 3 + 2]
            drawBox(cx + ox, cy + oy, cz + oz, 0f, 0f, 0f, sizeXZ, sizeY, sizeXZ, colR, colG, colB, alpha, unlit = true)
        }
    }

    private fun drawDriftSmoke(x: Float, y: Float, z: Float, yaw: Float) {
        val rearX = x + sin(yaw) * 2.2f
        val rearZ = z + cos(yaw) * 2.2f
        val sideX = cos(yaw) * 0.85f
        val sideZ = -sin(yaw) * 0.85f
        val s = 0.55f + (sin(elapsedSec * 16f) * 0.2f + 0.2f)
        drawBox(rearX - sideX, y + 0.25f, rearZ - sideZ, elapsedSec, 0f, 0f, s, s, s, 0.85f, 0.84f, 0.82f, 0.35f, unlit = true)
        drawBox(rearX + sideX, y + 0.25f, rearZ + sideZ, -elapsedSec, 0f, 0f, s, s, s, 0.85f, 0.84f, 0.82f, 0.35f, unlit = true)
    }

    private fun drawPart(
        parent: FloatArray,
        tx: Float, ty: Float, tz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float, a: Float = 1f,
        unlit: Boolean = false
    ) {
        val m = parent.copyOf()
        Matrix.translateM(m, 0, tx, ty, tz)
        Matrix.scaleM(m, 0, sx, sy, sz)
        GLES20.glUniform1f(uUseTint, 1f)
        GLES20.glUniform4f(uTintColor, r, g, b, a)
        GLES20.glUniform1f(uUnlit, if (unlit) 1f else 0f)
        drawMesh(unitBox, m)
        GLES20.glUniform1f(uUseTint, 0f)
        GLES20.glUniform1f(uUnlit, 0f)
    }

    private fun drawBox(
        x: Float, y: Float, z: Float,
        yawRad: Float, pitchRad: Float, rollRad: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float, a: Float = 1f,
        unlit: Boolean = false
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (yawRad != 0f) Matrix.rotateM(modelMatrix, 0, Math.toDegrees(yawRad.toDouble()).toFloat(), 0f, 1f, 0f)
        if (pitchRad != 0f) Matrix.rotateM(modelMatrix, 0, Math.toDegrees(pitchRad.toDouble()).toFloat(), 1f, 0f, 0f)
        if (rollRad != 0f) Matrix.rotateM(modelMatrix, 0, Math.toDegrees(rollRad.toDouble()).toFloat(), 0f, 0f, 1f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        GLES20.glUniform1f(uUseTint, 1f)
        GLES20.glUniform4f(uTintColor, r, g, b, a)
        GLES20.glUniform1f(uUnlit, if (unlit) 1f else 0f)
        drawMesh(unitBox, modelMatrix)
        GLES20.glUniform1f(uUseTint, 0f)
        GLES20.glUniform1f(uUnlit, 0f)
    }

    private fun drawMesh(mesh: GlMesh?, model: FloatArray) {
        if (mesh == null) return
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, model, 0)
        GLES20.glUniformMatrix4fv(uMVP, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, model, 0)
        mesh.draw(aPos, aNorm, aCol)
    }

    private data class AtmosphereParams(
        val zenith: FloatArray,
        val horizon: FloatArray,
        val fog: FloatArray,
        val sunColor: FloatArray,
        val ambient: FloatArray,
        val sunDir: FloatArray,
        val sunElevation: Float,
        val sunDiscIntensity: Float,
        val fogDensity: Float
    )

    private fun computeAtmosphere(hours: Float, weather: WeatherType, flash: Float): AtmosphereParams {
        val sunAngle = ((hours - 6f) / 12f) * PI.toFloat()
        val elev = sin(sunAngle)
        val golden = (1f - abs(elev - 0.14f) / 0.34f).coerceIn(0f, 1f)
        val day = elev.coerceIn(0f, 1f)
        val night = (-elev).coerceIn(0f, 1f)

        val zR = lerp(lerp(0.03f, 0.16f, day), 0.18f, golden)
        val zG = lerp(lerp(0.05f, 0.38f, day), 0.24f, golden)
        val zB = lerp(lerp(0.11f, 0.72f, day), 0.44f, golden)

        val hR = lerp(lerp(0.07f, 0.68f, day), 0.96f, golden)
        val hG = lerp(lerp(0.10f, 0.78f, day), 0.58f, golden)
        val hB = lerp(lerp(0.18f, 0.92f, day), 0.34f, golden)

        val cloudDim = when (weather) {
            WeatherType.SUNNY -> 1.0f
            WeatherType.CLOUDY -> 0.76f
            WeatherType.FOG -> 0.72f
            WeatherType.RAIN -> 0.58f
            WeatherType.THUNDERSTORM -> 0.42f
            WeatherType.SNOW -> 0.80f
        }

        val sR = lerp(0.28f, 1.0f, day) * lerp(1f, 1.0f, golden) * cloudDim + flash * 0.6f
        val sG = lerp(0.36f, 0.94f, day) * lerp(1f, 0.72f, golden) * cloudDim + flash * 0.6f
        val sB = lerp(0.55f, 0.82f, day) * lerp(1f, 0.46f, golden) * cloudDim + flash * 0.7f

        val ambR = (lerp(0.20f, 0.56f, day) + golden * 0.14f) * cloudDim
        val ambG = (lerp(0.24f, 0.58f, day) + golden * 0.08f) * cloudDim
        val ambB = (lerp(0.34f, 0.66f, day)) * cloudDim

        val fogR = hR * cloudDim * (1f - night * 0.15f)
        val fogG = hG * cloudDim * (1f - night * 0.15f)
        val fogB = hB * cloudDim * (1f - night * 0.10f)

        val zCustom = customZenithHex
        val hCustom = customHorizonHex
        val fCustom = customFogHex
        return AtmosphereParams(
            zenith = if (zCustom != null) floatArrayOf(argbR(zCustom) * cloudDim, argbG(zCustom) * cloudDim, argbB(zCustom) * cloudDim)
                else floatArrayOf(zR * cloudDim, zG * cloudDim, zB * cloudDim),
            horizon = if (hCustom != null) floatArrayOf(argbR(hCustom) * cloudDim, argbG(hCustom) * cloudDim, argbB(hCustom) * cloudDim)
                else floatArrayOf(fogR, fogG, fogB),
            fog = if (fCustom != null) floatArrayOf(argbR(fCustom) * cloudDim, argbG(fCustom) * cloudDim, argbB(fCustom) * cloudDim)
                else floatArrayOf(fogR, fogG, fogB),
            sunColor = floatArrayOf(sR, sG, sB),
            ambient = floatArrayOf(ambR, ambG, ambB),
            sunDir = floatArrayOf(cos(sunAngle) * 0.7f, maxOf(elev, 0.18f), -0.55f),
            sunElevation = elev,
            sunDiscIntensity = if (elev > -0.1f && weather == WeatherType.SUNNY) 1.0f else if (elev > -0.1f) 0.4f else 0.15f,
            fogDensity = weather.fogDensity
        )
    }
}
