package com.example.game.math

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class AABB(
    val minX: Float, val minY: Float, val minZ: Float,
    val maxX: Float, val maxY: Float, val maxZ: Float
)

object Math3D {
    const val DEG_TO_RAD = (Math.PI / 180.0).toFloat()

    fun clamp(v: Float, lo: Float, hi: Float): Float = if (v < lo) lo else if (v > hi) hi else v

    fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    fun smoothstep(t: Float): Float {
        val x = clamp(t, 0f, 1f)
        return x * x * (3f - 2f * x)
    }

    fun easeOutCubic(t: Float): Float {
        val x = 1f - clamp(t, 0f, 1f)
        return 1f - x * x * x
    }

    fun easeInOutCubic(t: Float): Float {
        val x = clamp(t, 0f, 1f)
        return if (x < 0.5f) 4f * x * x * x else 1f - (-2f * x + 2f).let { it * it * it } / 2f
    }

    fun bellCurve(t: Float): Float {
        val x = clamp(t, 0f, 1f)
        return sin(x * Math.PI.toFloat())
    }

    fun expDecay(current: Float, target: Float, lambda: Float, dt: Float): Float {
        val factor = kotlin.math.exp(-lambda * dt)
        return target + (current - target) * factor
    }

    /**
     * Allocation-free ray-AABB slab intersection.
     * Returns hit distance t >= 0, or -1f if no intersection.
     * Out normal written into outNormal (length >= 3).
     */
    fun intersectRayAABB(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        box: AABB,
        maxDist: Float,
        outNormal: FloatArray
    ): Float {
        var tmin = 0f
        var tmax = maxDist
        var nx = 0f
        var ny = 0f
        var nz = 0f

        // X slab
        if (abs(dx) < 1e-6f) {
            if (ox < box.minX || ox > box.maxX) return -1f
        } else {
            val invD = 1f / dx
            var t1 = (box.minX - ox) * invD
            var t2 = (box.maxX - ox) * invD
            var sign = -1f
            if (t1 > t2) { val tmp = t1; t1 = t2; t2 = tmp; sign = 1f }
            if (t1 > tmin) { tmin = t1; nx = sign; ny = 0f; nz = 0f }
            if (t2 < tmax) tmax = t2
            if (tmin > tmax) return -1f
        }

        // Y slab
        if (abs(dy) < 1e-6f) {
            if (oy < box.minY || oy > box.maxY) return -1f
        } else {
            val invD = 1f / dy
            var t1 = (box.minY - oy) * invD
            var t2 = (box.maxY - oy) * invD
            var sign = -1f
            if (t1 > t2) { val tmp = t1; t1 = t2; t2 = tmp; sign = 1f }
            if (t1 > tmin) { tmin = t1; nx = 0f; ny = sign; nz = 0f }
            if (t2 < tmax) tmax = t2
            if (tmin > tmax) return -1f
        }

        // Z slab
        if (abs(dz) < 1e-6f) {
            if (oz < box.minZ || oz > box.maxZ) return -1f
        } else {
            val invD = 1f / dz
            var t1 = (box.minZ - oz) * invD
            var t2 = (box.maxZ - oz) * invD
            var sign = -1f
            if (t1 > t2) { val tmp = t1; t1 = t2; t2 = tmp; sign = 1f }
            if (t1 > tmin) { tmin = t1; nx = 0f; ny = 0f; nz = sign }
            if (t2 < tmax) tmax = t2
            if (tmin > tmax) return -1f
        }

        if (tmin < 0f || tmin > maxDist) return -1f
        outNormal[0] = nx
        outNormal[1] = ny
        outNormal[2] = nz
        return tmin
    }

    fun intersectRaySphere(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        cx: Float, cy: Float, cz: Float,
        radius: Float,
        maxDist: Float
    ): Float {
        val lx = ox - cx
        val ly = oy - cy
        val lz = oz - cz
        val b = lx * dx + ly * dy + lz * dz
        val c = lx * lx + ly * ly + lz * lz - radius * radius
        val disc = b * b - c
        if (disc < 0f) return -1f
        val sq = sqrt(disc)
        var t = -b - sq
        if (t < 0f) t = -b + sq
        return if (t in 0f..maxDist) t else -1f
    }

    fun normalize(v: FloatArray) {
        val len = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2])
        if (len > 1e-6f) {
            val inv = 1f / len
            v[0] *= inv
            v[1] *= inv
            v[2] *= inv
        }
    }

    fun forwardFromYawPitch(yawDeg: Float, pitchDeg: Float, out: FloatArray) {
        val y = yawDeg * DEG_TO_RAD
        val p = pitchDeg * DEG_TO_RAD
        val cp = cos(p)
        out[0] = sin(y) * cp
        out[1] = sin(p)
        out[2] = -cos(y) * cp
    }

    fun rightFromYaw(yawDeg: Float, out: FloatArray) {
        val y = yawDeg * DEG_TO_RAD
        out[0] = cos(y)
        out[1] = 0f
        out[2] = sin(y)
    }

    /** Compute normal matrix upper 3x3 inverse-transpose or simple normalized basis */
    fun min4(a: Float, b: Float) = min(a, b)
    fun max4(a: Float, b: Float) = max(a, b)
}
