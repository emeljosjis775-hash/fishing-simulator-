package com.example.engine

import android.graphics.Bitmap
import android.opengl.GLES20
import android.opengl.GLUtils
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class PbrTextureSet(
    val detailAlbedoTex: Int,
    val surfaceNormalTex: Int,
    val waterNormalTex: Int
) {
    fun release() {
        GLES20.glDeleteTextures(3, intArrayOf(detailAlbedoTex, surfaceNormalTex, waterNormalTex), 0)
    }
}

/**
 * Generates crisp 512x512 seamless tileable procedural PBR maps (micro-albedo grain/roughness
 * + tangent-style normal map + multi-octave water normal/caustics map) with full mipmaps.
 */
object ProceduralTextures {
    private const val SIZE = 256 // Crisp 256x256 seamless mipmapped textures — sharp close-up & fast startup

    fun generateAll(): PbrTextureSet {
        return PbrTextureSet(
            detailAlbedoTex = uploadBitmap(makeDetailAlbedoBitmap(SIZE)),
            surfaceNormalTex = uploadBitmap(makeSurfaceNormalBitmap(SIZE)),
            waterNormalTex = uploadBitmap(makeWaterNormalBitmap(SIZE))
        )
    }

    /** Tileable micro-noise + soft weave/grain albedo modulation map for PBR realism */
    private fun makeDetailAlbedoBitmap(n: Int): Bitmap {
        val pixels = IntArray(n * n)
        for (y in 0 until n) {
            for (x in 0 until n) {
                val u = x.toFloat() / n
                val v = y.toFloat() / n
                val f1 = tileNoise(u, v, 4, 0.3f)
                val f2 = tileNoise(u, v, 9, 1.7f)
                val f3 = tileNoise(u, v, 18, 3.1f)
                val f4 = tileNoise(u, v, 32, 0.8f)
                val valF = (0.76f + 0.14f * f1 + 0.08f * f2 + 0.06f * f3 + 0.04f * f4).coerceIn(0.62f, 1.12f)
                // Pack subtle warm/cool micro variation into RGB, roughness estimate into A (optional)
                val r = (valF * 228f).toInt().coerceIn(0, 255)
                val g = (valF * 230f).toInt().coerceIn(0, 255)
                val b = (valF * 224f).toInt().coerceIn(0, 255)
                val rough = (145 + (f2 * 70f).toInt()).coerceIn(60, 245)
                pixels[y * n + x] = (rough shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        return Bitmap.createBitmap(pixels, n, n, Bitmap.Config.ARGB_8888)
    }

    /** Tileable multi-octave tangent normal map giving grass/stone/wood/asphalt crisp physical relief */
    private fun makeSurfaceNormalBitmap(n: Int): Bitmap {
        val h = FloatArray(n * n)
        for (y in 0 until n) {
            for (x in 0 until n) {
                val u = x.toFloat() / n
                val v = y.toFloat() / n
                h[y * n + x] =
                    0.50f * tileNoise(u, v, 5, 0.1f) +
                    0.28f * tileNoise(u, v, 11, 2.2f) +
                    0.14f * tileNoise(u, v, 21, 0.9f) +
                    0.08f * tileNoise(u, v, 37, 4.4f)
            }
        }
        return heightToNormalBitmap(h, n, strength = 2.6f)
    }

    /** Seamless water capillary wave + ripple normal map + crisp caustic glow packed in alpha */
    private fun makeWaterNormalBitmap(n: Int): Bitmap {
        val h = FloatArray(n * n)
        for (y in 0 until n) {
            for (x in 0 until n) {
                val u = x.toFloat() / n
                val v = y.toFloat() / n
                val w1 = sin(2f * PI.toFloat() * (u * 3f + v * 2f)) * 0.35f
                val w2 = cos(2f * PI.toFloat() * (u * 2f - v * 4f + 0.3f)) * 0.25f
                val w3 = sin(2f * PI.toFloat() * (u * 7f + v * 5f + 0.6f)) * 0.18f
                val w4 = tileNoise(u, v, 10, 1.3f) * 0.32f
                val w5 = tileNoise(u, v, 22, 2.8f) * 0.16f
                h[y * n + x] = w1 + w2 + w3 + w4 + w5
            }
        }
        val pixels = IntArray(n * n)
        val strength = 3.2f
        for (y in 0 until n) {
            val ym = (y - 1 + n) % n
            val yp = (y + 1) % n
            for (x in 0 until n) {
                val xm = (x - 1 + n) % n
                val xp = (x + 1) % n
                val dx = (h[y * n + xp] - h[y * n + xm]) * strength
                val dz = (h[yp * n + x] - h[ym * n + x]) * strength
                val len = sqrt(dx * dx + dz * dz + 1f)
                val nx = (-dx / len * 0.5f + 0.5f)
                val nz = (-dz / len * 0.5f + 0.5f)
                val ny = (1f / len * 0.5f + 0.5f)
                // Caustic sparkle packed into alpha channel from wave ridge curvature
                val lap = abs((h[y * n + xp] + h[y * n + xm] + h[yp * n + x] + h[ym * n + x]) * 0.25f - h[y * n + x])
                val caustic = (lap * 4.8f).coerceIn(0f, 1f)
                val r = (nx * 255f).toInt().coerceIn(0, 255)
                val g = (nz * 255f).toInt().coerceIn(0, 255)
                val b = (ny * 255f).toInt().coerceIn(0, 255)
                val a = (caustic * 255f).toInt().coerceIn(0, 255)
                pixels[y * n + x] = (a shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        return Bitmap.createBitmap(pixels, n, n, Bitmap.Config.ARGB_8888)
    }

    private fun heightToNormalBitmap(h: FloatArray, n: Int, strength: Float): Bitmap {
        val pixels = IntArray(n * n)
        for (y in 0 until n) {
            val ym = (y - 1 + n) % n
            val yp = (y + 1) % n
            for (x in 0 until n) {
                val xm = (x - 1 + n) % n
                val xp = (x + 1) % n
                val dx = (h[y * n + xp] - h[y * n + xm]) * strength
                val dz = (h[yp * n + x] - h[ym * n + x]) * strength
                val len = sqrt(dx * dx + dz * dz + 1f)
                val r = ((-dx / len * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255)
                val g = ((-dz / len * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255)
                val b = ((1f / len * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255)
                pixels[y * n + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        return Bitmap.createBitmap(pixels, n, n, Bitmap.Config.ARGB_8888)
    }

    /** Perfectly tileable trigonometric harmonic noise (periodic on [0..1]) */
    private fun tileNoise(u: Float, v: Float, freq: Int, phase: Float): Float {
        val tau = 2f * PI.toFloat() * freq
        val a = sin(u * tau + phase) * cos(v * tau - phase * 0.7f)
        val b = sin((u + v) * tau * 0.5f + phase * 1.3f) * cos((u - v) * tau * 0.5f - phase)
        val c = sin(u * tau * 2f - v * tau + phase * 2.1f) * 0.35f
        return ((a + b * 0.6f + c) * 0.38f + 0.5f).coerceIn(0f, 1f)
    }

    private fun uploadBitmap(bmp: Bitmap): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        val id = ids[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        bmp.recycle()
        return id
    }
}
