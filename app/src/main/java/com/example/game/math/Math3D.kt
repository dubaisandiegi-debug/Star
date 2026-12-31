package com.example.game.math

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class AABB(
    var minX: Float, var minY: Float, var minZ: Float,
    var maxX: Float, var maxY: Float, var maxZ: Float
)

data class WalkSurface(
    val minX: Float, val maxX: Float,
    val minZ: Float, val maxZ: Float,
    val yAtMinZ: Float,
    val yAtMaxZ: Float
) {
    fun heightAt(z: Float): Float {
        if (yAtMinZ == yAtMaxZ) return yAtMinZ
        val span = (maxZ - minZ).coerceAtLeast(0.001f)
        val t = ((z - minZ) / span).coerceIn(0f, 1f)
        return yAtMinZ + (yAtMaxZ - yAtMinZ) * t
    }
}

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
     * Smooth critically/under-damped spring integration (zero-allocation).
     * Writes updated position to state[0] and velocity to state[1].
     */
    fun springStep(state: FloatArray, target: Float, stiffness: Float, damping: Float, dt: Float) {
        val force = (target - state[0]) * stiffness - state[1] * damping
        state[1] += force * dt
        state[0] += state[1] * dt
    }

    /**
     * Smooth Catmull-Rom spline sampler over flat 7-float keyframes: [t, x, y, z, rx, ry, rz].
     * Eliminates robotic hard stops and teleports between animation stages.
     */
    fun samplePose7(keys: FloatArray, t: Float, out: FloatArray) {
        val count = keys.size / 7
        if (count == 0) return
        if (t <= keys[0]) {
            for (i in 0 until 6) out[i] = keys[1 + i]
            return
        }
        val lastBase = (count - 1) * 7
        if (t >= keys[lastBase]) {
            for (i in 0 until 6) out[i] = keys[lastBase + 1 + i]
            return
        }
        var seg = 0
        for (i in 0 until count - 1) {
            if (t >= keys[i * 7] && t <= keys[(i + 1) * 7]) {
                seg = i
                break
            }
        }
        val i0 = max(0, seg - 1) * 7
        val i1 = seg * 7
        val i2 = (seg + 1) * 7
        val i3 = min(count - 1, seg + 2) * 7
        val t1 = keys[i1]
        val t2 = keys[i2]
        val u = if (t2 - t1 > 1e-5f) clamp((t - t1) / (t2 - t1), 0f, 1f) else 0f
        val u2 = u * u
        val u3 = u2 * u

        for (c in 0 until 6) {
            val p0 = keys[i0 + 1 + c]
            val p1 = keys[i1 + 1 + c]
            val p2 = keys[i2 + 1 + c]
            val p3 = keys[i3 + 1 + c]
            out[c] = 0.5f * (
                (2f * p1) +
                    (-p0 + p2) * u +
                    (2f * p0 - 5f * p1 + 4f * p2 - p3) * u2 +
                    (-p0 + 3f * p1 - 3f * p2 + p3) * u3
                )
        }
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
