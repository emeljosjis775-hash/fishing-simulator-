package com.example.engine

import android.graphics.Color
import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Interleaved mesh vertex builder: [px, py, pz, nx, ny, nz, r, g, b, a] (10 floats / 40 bytes per vertex).
 */
class MeshBuilder(initialCapacityFloats: Int = 24000) {
    private var data = FloatArray(initialCapacityFloats)
    private var count = 0

    val vertexCount: Int get() = count / 10

    private fun ensure(extra: Int) {
        if (count + extra > data.size) {
            data = data.copyOf(maxOf(data.size * 2, count + extra + 1024))
        }
    }

    fun v(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float, a: Float = 1f
    ) {
        ensure(10)
        data[count++] = x; data[count++] = y; data[count++] = z
        data[count++] = nx; data[count++] = ny; data[count++] = nz
        data[count++] = r; data[count++] = g; data[count++] = b; data[count++] = a
    }

    fun tri(
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        r: Float, g: Float, b: Float, a: Float = 1f,
        customNx: Float? = null, customNy: Float? = null, customNz: Float? = null
    ) {
        val nx: Float; val ny: Float; val nz: Float
        if (customNx != null && customNy != null && customNz != null) {
            nx = customNx; ny = customNy; nz = customNz
        } else {
            val ux = x2 - x1; val uy = y2 - y1; val uz = z2 - z1
            val vx = x3 - x1; val vy = y3 - y1; val vz = z3 - z1
            val cx = uy * vz - uz * vy
            val cy = uz * vx - ux * vz
            val cz = ux * vy - uy * vx
            val len = sqrt(cx * cx + cy * cy + cz * cz).coerceAtLeast(1e-5f)
            nx = cx / len; ny = cy / len; nz = cz / len
        }
        v(x1, y1, z1, nx, ny, nz, r, g, b, a)
        v(x2, y2, z2, nx, ny, nz, r, g, b, a)
        v(x3, y3, z3, nx, ny, nz, r, g, b, a)
    }

    fun quad(
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        x4: Float, y4: Float, z4: Float,
        colorRgb: Int, alpha: Float = 1f
    ) {
        val r = Color.red(colorRgb) / 255f
        val g = Color.green(colorRgb) / 255f
        val b = Color.blue(colorRgb) / 255f
        tri(x1, y1, z1, x2, y2, z2, x3, y3, z3, r, g, b, alpha)
        tri(x1, y1, z1, x3, y3, z3, x4, y4, z4, r, g, b, alpha)
    }

    fun box(cx: Float, cy: Float, cz: Float, sx: Float, sy: Float, sz: Float, colorRgb: Int, alpha: Float = 1f, yaw: Float = 0f) {
        val hx = sx * 0.5f
        val hy = sy * 0.5f
        val hz = sz * 0.5f
        val r = Color.red(colorRgb) / 255f
        val g = Color.green(colorRgb) / 255f
        val b = Color.blue(colorRgb) / 255f
        val co = cos(yaw); val si = sin(yaw)
        fun tx(lx: Float, lz: Float) = cx + lx * co + lz * si
        fun tz(lx: Float, lz: Float) = cz - lx * si + lz * co

        val x0 = -hx; val x1 = hx; val y0 = cy - hy; val y1 = cy + hy; val z0 = -hz; val z1 = hz
        // Front (+Z)
        tri(tx(x0, z1), y0, tz(x0, z1), tx(x1, z1), y0, tz(x1, z1), tx(x1, z1), y1, tz(x1, z1), r, g, b, alpha)
        tri(tx(x0, z1), y0, tz(x0, z1), tx(x1, z1), y1, tz(x1, z1), tx(x0, z1), y1, tz(x0, z1), r, g, b, alpha)
        // Back (-Z)
        tri(tx(x1, z0), y0, tz(x1, z0), tx(x0, z0), y0, tz(x0, z0), tx(x0, z0), y1, tz(x0, z0), r, g, b, alpha)
        tri(tx(x1, z0), y0, tz(x1, z0), tx(x0, z0), y1, tz(x0, z0), tx(x1, z0), y1, tz(x1, z0), r, g, b, alpha)
        // Left (-X)
        tri(tx(x0, z0), y0, tz(x0, z0), tx(x0, z1), y0, tz(x0, z1), tx(x0, z1), y1, tz(x0, z1), r, g, b, alpha)
        tri(tx(x0, z0), y0, tz(x0, z0), tx(x0, z1), y1, tz(x0, z1), tx(x0, z0), y1, tz(x0, z0), r, g, b, alpha)
        // Right (+X)
        tri(tx(x1, z1), y0, tz(x1, z1), tx(x1, z0), y0, tz(x1, z0), tx(x1, z0), y1, tz(x1, z0), r, g, b, alpha)
        tri(tx(x1, z1), y0, tz(x1, z1), tx(x1, z0), y1, tz(x1, z0), tx(x1, z1), y1, tz(x1, z1), r, g, b, alpha)
        // Top (+Y)
        tri(tx(x0, z1), y1, tz(x0, z1), tx(x1, z1), y1, tz(x1, z1), tx(x1, z0), y1, tz(x1, z0), r, g, b, alpha)
        tri(tx(x0, z1), y1, tz(x0, z1), tx(x1, z0), y1, tz(x1, z0), tx(x0, z0), y1, tz(x0, z0), r, g, b, alpha)
        // Bottom (-Y)
        tri(tx(x0, z0), y0, tz(x0, z0), tx(x1, z0), y0, tz(x1, z0), tx(x1, z1), y0, tz(x1, z1), r, g, b, alpha)
        tri(tx(x0, z0), y0, tz(x0, z0), tx(x1, z1), y0, tz(x1, z1), tx(x0, z1), y0, tz(x0, z1), r, g, b, alpha)
    }

    fun pitchedRoof(cx: Float, baseY: Float, cz: Float, sx: Float, sz: Float, height: Float, colorRgb: Int, yaw: Float = 0f) {
        val hx = sx * 0.5f + 0.35f
        val hz = sz * 0.5f + 0.35f
        val r = Color.red(colorRgb) / 255f
        val g = Color.green(colorRgb) / 255f
        val b = Color.blue(colorRgb) / 255f
        val co = cos(yaw); val si = sin(yaw)
        fun tx(lx: Float, lz: Float) = cx + lx * co + lz * si
        fun tz(lx: Float, lz: Float) = cz - lx * si + lz * co
        val y0 = baseY; val y1 = baseY + height
        // Front slope
        tri(tx(-hx, hz), y0, tz(-hx, hz), tx(hx, hz), y0, tz(hx, hz), tx(hx, 0f), y1, tz(hx, 0f), r, g, b)
        tri(tx(-hx, hz), y0, tz(-hx, hz), tx(hx, 0f), y1, tz(hx, 0f), tx(-hx, 0f), y1, tz(-hx, 0f), r, g, b)
        // Back slope
        tri(tx(hx, -hz), y0, tz(hx, -hz), tx(-hx, -hz), y0, tz(-hx, -hz), tx(-hx, 0f), y1, tz(-hx, 0f), r, g, b)
        tri(tx(hx, -hz), y0, tz(hx, -hz), tx(-hx, 0f), y1, tz(-hx, 0f), tx(hx, 0f), y1, tz(hx, 0f), r, g, b)
        // Gables
        tri(tx(-hx, -hz), y0, tz(-hx, -hz), tx(-hx, hz), y0, tz(-hx, hz), tx(-hx, 0f), y1, tz(-hx, 0f), r * 0.92f, g * 0.92f, b * 0.92f)
        tri(tx(hx, hz), y0, tz(hx, hz), tx(hx, -hz), y0, tz(hx, -hz), tx(hx, 0f), y1, tz(hx, 0f), r * 0.92f, g * 0.92f, b * 0.92f)
    }

    fun cylinder(cx: Float, baseY: Float, cz: Float, rBottom: Float, rTop: Float, height: Float, segs: Int, colorRgb: Int, capTop: Boolean = true) {
        val r = Color.red(colorRgb) / 255f
        val g = Color.green(colorRgb) / 255f
        val b = Color.blue(colorRgb) / 255f
        val topY = baseY + height
        val step = (2.0 * Math.PI / segs).toFloat()
        for (i in 0 until segs) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val x0b = cx + c0 * rBottom; val z0b = cz + s0 * rBottom
            val x1b = cx + c1 * rBottom; val z1b = cz + s1 * rBottom
            val x0t = cx + c0 * rTop; val z0t = cz + s0 * rTop
            val x1t = cx + c1 * rTop; val z1t = cz + s1 * rTop
            tri(x0b, baseY, z0b, x1b, baseY, z1b, x1t, topY, z1t, r, g, b, 1f, c0, 0.15f, s0)
            tri(x0b, baseY, z0b, x1t, topY, z1t, x0t, topY, z0t, r, g, b, 1f, c0, 0.15f, s0)
            if (capTop && rTop > 0.01f) {
                tri(cx, topY, cz, x1t, topY, z1t, x0t, topY, z0t, r, g, b, 1f, 0f, 1f, 0f)
            }
        }
    }

    fun cone(cx: Float, baseY: Float, cz: Float, radius: Float, height: Float, segs: Int, colorRgb: Int) {
        cylinder(cx, baseY, cz, radius, 0.02f, height, segs, colorRgb, capTop = false)
    }

    fun sphere(cx: Float, cy: Float, cz: Float, rx: Float, ry: Float, rz: Float, latSegs: Int, lonSegs: Int, colorRgb: Int) {
        val r = Color.red(colorRgb) / 255f
        val g = Color.green(colorRgb) / 255f
        val b = Color.blue(colorRgb) / 255f
        for (i in 0 until latSegs) {
            val t0 = Math.PI.toFloat() * (-0.5f + i.toFloat() / latSegs)
            val t1 = Math.PI.toFloat() * (-0.5f + (i + 1).toFloat() / latSegs)
            val y0 = sin(t0); val ct0 = cos(t0)
            val y1 = sin(t1); val ct1 = cos(t1)
            for (j in 0 until lonSegs) {
                val p0 = 2f * Math.PI.toFloat() * j / lonSegs
                val p1 = 2f * Math.PI.toFloat() * (j + 1) / lonSegs
                val x00 = ct0 * cos(p0); val z00 = ct0 * sin(p0)
                val x01 = ct0 * cos(p1); val z01 = ct0 * sin(p1)
                val x10 = ct1 * cos(p0); val z10 = ct1 * sin(p0)
                val x11 = ct1 * cos(p1); val z11 = ct1 * sin(p1)
                tri(
                    cx + x00 * rx, cy + y0 * ry, cz + z00 * rz,
                    cx + x01 * rx, cy + y0 * ry, cz + z01 * rz,
                    cx + x11 * rx, cy + y1 * ry, cz + z11 * rz,
                    r, g, b, 1f, x00, y0, z00
                )
                tri(
                    cx + x00 * rx, cy + y0 * ry, cz + z00 * rz,
                    cx + x11 * rx, cy + y1 * ry, cz + z11 * rz,
                    cx + x10 * rx, cy + y1 * ry, cz + z10 * rz,
                    r, g, b, 1f, x00, y0, z00
                )
            }
        }
    }

    fun toGlBuffer(): GlMesh {
        val fb = ByteBuffer.allocateDirect(count * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
        fb.put(data, 0, count)
        fb.position(0)
        return GlMesh(fb, count / 10)
    }
}

class GlMesh(val buffer: FloatBuffer, val vertexCount: Int) {
    private var vboId: Int = 0

    fun uploadToGpu() {
        if (vboId != 0 || vertexCount == 0) return
        val ids = IntArray(1)
        GLES20.glGenBuffers(1, ids, 0)
        vboId = ids[0]
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
        buffer.position(0)
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, vertexCount * 10 * 4, buffer, GLES20.GL_STATIC_DRAW)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    }

    fun draw(aPos: Int, aNormal: Int, aColor: Int) {
        if (vertexCount == 0) return
        val stride = 40
        if (vboId != 0) {
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
            GLES20.glEnableVertexAttribArray(aPos)
            GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, stride, 0)
            if (aNormal >= 0) {
                GLES20.glEnableVertexAttribArray(aNormal)
                GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, stride, 12)
            }
            if (aColor >= 0) {
                GLES20.glEnableVertexAttribArray(aColor)
                GLES20.glVertexAttribPointer(aColor, 4, GLES20.GL_FLOAT, false, stride, 24)
            }
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        } else {
            buffer.position(0)
            GLES20.glEnableVertexAttribArray(aPos)
            GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, stride, buffer)
            if (aNormal >= 0) {
                buffer.position(3)
                GLES20.glEnableVertexAttribArray(aNormal)
                GLES20.glVertexAttribPointer(aNormal, 3, GLES20.GL_FLOAT, false, stride, buffer)
            }
            if (aColor >= 0) {
                buffer.position(6)
                GLES20.glEnableVertexAttribArray(aColor)
                GLES20.glVertexAttribPointer(aColor, 4, GLES20.GL_FLOAT, false, stride, buffer)
            }
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
        }
    }

    fun release() {
        if (vboId != 0) {
            GLES20.glDeleteBuffers(1, intArrayOf(vboId), 0)
            vboId = 0
        }
    }
}
