package com.example.engine.gl

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Lightweight interleaved mesh buffer (pos x,y,z + normal x,y,z + color r,g,b,a = 10 floats/vertex).
 * Designed for minimal GC pressure and zero-dependency OpenGL ES 2.0/3.0 compatibility.
 */
class GlMesh(
    val buffer: FloatBuffer,
    val vertexCount: Int,
    val mode: Int = GLES20.GL_TRIANGLES
) {
    fun draw(posLoc: Int, normLoc: Int, colLoc: Int) {
        if (vertexCount <= 0) return
        val stride = 10 * 4
        buffer.position(0)
        GLES20.glVertexAttribPointer(posLoc, 3, GLES20.GL_FLOAT, false, stride, buffer)
        GLES20.glEnableVertexAttribArray(posLoc)

        buffer.position(3)
        GLES20.glVertexAttribPointer(normLoc, 3, GLES20.GL_FLOAT, false, stride, buffer)
        GLES20.glEnableVertexAttribArray(normLoc)

        buffer.position(6)
        GLES20.glVertexAttribPointer(colLoc, 4, GLES20.GL_FLOAT, false, stride, buffer)
        GLES20.glEnableVertexAttribArray(colLoc)

        GLES20.glDrawArrays(mode, 0, vertexCount)
    }
}

class MeshBuilder(initialFloats: Int = 6000) {
    private var data = FloatArray(initialFloats)
    var count = 0
        private set

    private fun ensure(extra: Int) {
        if (count + extra > data.size) {
            data = data.copyOf(maxOf(data.size * 2, count + extra))
        }
    }

    fun vertex(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float, a: Float = 1f
    ) {
        ensure(10)
        data[count++] = x
        data[count++] = y
        data[count++] = z
        data[count++] = nx
        data[count++] = ny
        data[count++] = nz
        data[count++] = r
        data[count++] = g
        data[count++] = b
        data[count++] = a
    }

    fun quad(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float, a: Float = 1f
    ) {
        vertex(x0, y0, z0, nx, ny, nz, r, g, b, a)
        vertex(x1, y1, z1, nx, ny, nz, r, g, b, a)
        vertex(x2, y2, z2, nx, ny, nz, r, g, b, a)

        vertex(x0, y0, z0, nx, ny, nz, r, g, b, a)
        vertex(x2, y2, z2, nx, ny, nz, r, g, b, a)
        vertex(x3, y3, z3, nx, ny, nz, r, g, b, a)
    }

    fun box(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float, a: Float = 1f
    ) {
        val hx = sx * 0.5f
        val hy = sy * 0.5f
        val hz = sz * 0.5f
        val x0 = cx - hx; val x1 = cx + hx
        val y0 = cy - hy; val y1 = cy + hy
        val z0 = cz - hz; val z1 = cz + hz
        // Front (+Z)
        quad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0f, 0f, 1f, r, g, b, a)
        // Back (-Z)
        quad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0f, 0f, -1f, r, g, b, a)
        // Left (-X)
        quad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1f, 0f, 0f, r, g, b, a)
        // Right (+X)
        quad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1f, 0f, 0f, r, g, b, a)
        // Top (+Y)
        quad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0f, 1f, 0f, r, g, b, a)
        // Bottom (-Y)
        quad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0f, -1f, 0f, r, g, b, a)
    }

    fun cylinderY(
        cx: Float, baseY: Float, cz: Float,
        radiusBottom: Float, radiusTop: Float, height: Float,
        segments: Int,
        r: Float, g: Float, b: Float, a: Float = 1f
    ) {
        val topY = baseY + height
        for (i in 0 until segments) {
            val a0 = (i.toDouble() / segments) * 2.0 * Math.PI
            val a1 = ((i + 1).toDouble() / segments) * 2.0 * Math.PI
            val c0 = kotlin.math.cos(a0).toFloat()
            val s0 = kotlin.math.sin(a0).toFloat()
            val c1 = kotlin.math.cos(a1).toFloat()
            val s1 = kotlin.math.sin(a1).toFloat()
            val nx = (c0 + c1) * 0.5f
            val nz = (s0 + s1) * 0.5f
            quad(
                cx + c0 * radiusBottom, baseY, cz + s0 * radiusBottom,
                cx + c1 * radiusBottom, baseY, cz + s1 * radiusBottom,
                cx + c1 * radiusTop, topY, cz + s1 * radiusTop,
                cx + c0 * radiusTop, topY, cz + s0 * radiusTop,
                nx, 0.2f, nz, r, g, b, a
            )
            if (radiusTop > 0.01f) {
                vertex(cx, topY, cz, 0f, 1f, 0f, r, g, b, a)
                vertex(cx + c0 * radiusTop, topY, cz + s0 * radiusTop, 0f, 1f, 0f, r, g, b, a)
                vertex(cx + c1 * radiusTop, topY, cz + s1 * radiusTop, 0f, 1f, 0f, r, g, b, a)
            }
        }
    }

    fun build(mode: Int = GLES20.GL_TRIANGLES): GlMesh {
        val fb = ByteBuffer.allocateDirect(count * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
        fb.put(data, 0, count)
        fb.position(0)
        return GlMesh(fb, count / 10, mode)
    }

    fun reset() {
        count = 0
    }
}

fun argbR(hex: Long): Float = ((hex shr 16) and 0xFF) / 255f
fun argbG(hex: Long): Float = ((hex shr 8) and 0xFF) / 255f
fun argbB(hex: Long): Float = (hex and 0xFF) / 255f

fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t.coerceIn(0f, 1f)

fun createUnitBoxMesh(r: Float = 1f, g: Float = 1f, b: Float = 1f, a: Float = 1f): GlMesh {
    val mb = MeshBuilder(360)
    mb.box(0f, 0f, 0f, 1f, 1f, 1f, r, g, b, a)
    return mb.build()
}

fun createWheelMesh(): GlMesh {
    val mb = MeshBuilder(1200)
    val seg = 12
    val r = 1f
    val hw = 0.34f
    for (i in 0 until seg) {
        val a0 = (i.toDouble() / seg) * 2.0 * Math.PI
        val a1 = ((i + 1).toDouble() / seg) * 2.0 * Math.PI
        val y0 = kotlin.math.sin(a0).toFloat() * r
        val z0 = kotlin.math.cos(a0).toFloat() * r
        val y1 = kotlin.math.sin(a1).toFloat() * r
        val z1 = kotlin.math.cos(a1).toFloat() * r
        // Tire tread
        mb.quad(-hw, y0, z0, hw, y0, z0, hw, y1, z1, -hw, y1, z1, 0f, (y0 + y1) * 0.5f, (z0 + z1) * 0.5f, 0.08f, 0.09f, 0.11f)
        // Outer rim face
        val shade = if (i % 2 == 0) 0.78f else 0.62f
        mb.vertex(hw, 0f, 0f, 1f, 0f, 0f, shade, shade, shade + 0.04f)
        mb.vertex(hw, y0 * 0.65f, z0 * 0.65f, 1f, 0f, 0f, shade, shade, shade + 0.04f)
        mb.vertex(hw, y1 * 0.65f, z1 * 0.65f, 1f, 0f, 0f, shade, shade, shade + 0.04f)
        mb.vertex(-hw, 0f, 0f, -1f, 0f, 0f, shade, shade, shade + 0.04f)
        mb.vertex(-hw, y1 * 0.65f, z1 * 0.65f, -1f, 0f, 0f, shade, shade, shade + 0.04f)
        mb.vertex(-hw, y0 * 0.65f, z0 * 0.65f, -1f, 0f, 0f, shade, shade, shade + 0.04f)
    }
    return mb.build()
}

fun compileShader(type: Int, src: String): Int {
    val shader = GLES20.glCreateShader(type)
    GLES20.glShaderSource(shader, src)
    GLES20.glCompileShader(shader)
    val status = IntArray(1)
    GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
    if (status[0] == 0) {
        val log = GLES20.glGetShaderInfoLog(shader)
        GLES20.glDeleteShader(shader)
        throw RuntimeException("Shader compile error: $log")
    }
    return shader
}

fun createProgram(vs: String, fs: String): Int {
    val v = compileShader(GLES20.GL_VERTEX_SHADER, vs)
    val f = compileShader(GLES20.GL_FRAGMENT_SHADER, fs)
    val p = GLES20.glCreateProgram()
    GLES20.glAttachShader(p, v)
    GLES20.glAttachShader(p, f)
    GLES20.glLinkProgram(p)
    val status = IntArray(1)
    GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, status, 0)
    if (status[0] == 0) {
        val log = GLES20.glGetProgramInfoLog(p)
        GLES20.glDeleteProgram(p)
        throw RuntimeException("Program link error: $log")
    }
    return p
}
