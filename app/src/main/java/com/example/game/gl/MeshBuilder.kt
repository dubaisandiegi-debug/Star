package com.example.game.gl

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Clean indexed geometry builder for hard-surface firearms, tactical props, and bunker architecture.
 * Supports boxes, angled wedges, smooth cylinders along any axis, cones, curved magazine extrusions,
 * curved blades, spheres, and flat textured quads.
 */
class MeshBuilder {
    private val verts = ArrayList<Float>(1024)
    private val indices = ArrayList<Int>(1536)

    private fun pushVert(px: Float, py: Float, pz: Float, nx: Float, ny: Float, nz: Float, u: Float, v: Float): Int {
        val idx = verts.size / 8
        verts.add(px); verts.add(py); verts.add(pz)
        verts.add(nx); verts.add(ny); verts.add(nz)
        verts.add(u); verts.add(v)
        return idx
    }

    private fun pushTri(a: Int, b: Int, c: Int) {
        indices.add(a); indices.add(b); indices.add(c)
    }

    fun addQuad(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        nx: Float, ny: Float, nz: Float,
        uScale: Float = 1f, vScale: Float = 1f
    ) {
        val i0 = pushVert(x0, y0, z0, nx, ny, nz, 0f, vScale)
        val i1 = pushVert(x1, y1, z1, nx, ny, nz, uScale, vScale)
        val i2 = pushVert(x2, y2, z2, nx, ny, nz, uScale, 0f)
        val i3 = pushVert(x3, y3, z3, nx, ny, nz, 0f, 0f)
        pushTri(i0, i1, i2)
        pushTri(i0, i2, i3)
    }

    /** Add axis-aligned box centered at (cx, cy, cz) with full size (sx, sy, sz). */
    fun addBox(cx: Float, cy: Float, cz: Float, sx: Float, sy: Float, sz: Float, uvScaleX: Float = 1f, uvScaleY: Float = 1f) {
        val hx = sx * 0.5f
        val hy = sy * 0.5f
        val hz = sz * 0.5f
        val x0 = cx - hx; val x1 = cx + hx
        val y0 = cy - hy; val y1 = cy + hy
        val z0 = cz - hz; val z1 = cz + hz
        // +Z front
        addQuad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0f, 0f, 1f, uvScaleX, uvScaleY)
        // -Z back
        addQuad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0f, 0f, -1f, uvScaleX, uvScaleY)
        // +X right
        addQuad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1f, 0f, 0f, uvScaleX, uvScaleY)
        // -X left
        addQuad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1f, 0f, 0f, uvScaleX, uvScaleY)
        // +Y top
        addQuad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0f, 1f, 0f, uvScaleX, uvScaleY)
        // -Y bottom
        addQuad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0f, -1f, 0f, uvScaleX, uvScaleY)
    }

    /** Add box tilted around X-axis (ideal for angled pistol grip, SOPMOD stock, angled carry handle). */
    fun addBoxRotatedX(cx: Float, cy: Float, cz: Float, sx: Float, sy: Float, sz: Float, angleRad: Float) {
        val ca = cos(angleRad)
        val sa = sin(angleRad)
        val hx = sx * 0.5f; val hy = sy * 0.5f; val hz = sz * 0.5f
        fun tx(x: Float, y: Float, z: Float) = floatArrayOf(cx + x, cy + y * ca - z * sa, cz + y * sa + z * ca)
        fun tn(nx: Float, ny: Float, nz: Float) = floatArrayOf(nx, ny * ca - nz * sa, ny * sa + nz * ca)
        fun face(
            a: FloatArray, b: FloatArray, c: FloatArray, d: FloatArray,
            n: FloatArray
        ) {
            val ta = tx(a[0], a[1], a[2]); val tb = tx(b[0], b[1], b[2])
            val tc = tx(c[0], c[1], c[2]); val td = tx(d[0], d[1], d[2])
            val tnr = tn(n[0], n[1], n[2])
            addQuad(
                ta[0], ta[1], ta[2], tb[0], tb[1], tb[2],
                tc[0], tc[1], tc[2], td[0], td[1], td[2],
                tnr[0], tnr[1], tnr[2]
            )
        }
        face(floatArrayOf(-hx, -hy, hz), floatArrayOf(hx, -hy, hz), floatArrayOf(hx, hy, hz), floatArrayOf(-hx, hy, hz), floatArrayOf(0f, 0f, 1f))
        face(floatArrayOf(hx, -hy, -hz), floatArrayOf(-hx, -hy, -hz), floatArrayOf(-hx, hy, -hz), floatArrayOf(hx, hy, -hz), floatArrayOf(0f, 0f, -1f))
        face(floatArrayOf(hx, -hy, hz), floatArrayOf(hx, -hy, -hz), floatArrayOf(hx, hy, -hz), floatArrayOf(hx, hy, hz), floatArrayOf(1f, 0f, 0f))
        face(floatArrayOf(-hx, -hy, -hz), floatArrayOf(-hx, -hy, hz), floatArrayOf(-hx, hy, hz), floatArrayOf(-hx, hy, -hz), floatArrayOf(-1f, 0f, 0f))
        face(floatArrayOf(-hx, hy, hz), floatArrayOf(hx, hy, hz), floatArrayOf(hx, hy, -hz), floatArrayOf(-hx, hy, -hz), floatArrayOf(0f, 1f, 0f))
        face(floatArrayOf(-hx, -hy, -hz), floatArrayOf(hx, -hy, -hz), floatArrayOf(hx, -hy, hz), floatArrayOf(-hx, -hy, hz), floatArrayOf(0f, -1f, 0f))
    }

    /** Add smooth cylinder along Z axis from z0 to z1 with end caps. */
    fun addCylinderZ(cx: Float, cy: Float, z0: Float, z1: Float, r0: Float, r1: Float = r0, segments: Int = 18, capEnds: Boolean = true) {
        val base = verts.size / 8
        val dz = z1 - z0
        val dr = r0 - r1
        val slopeLen = sqrt(dz * dz + dr * dr).coerceAtLeast(1e-5f)
        val nZ = dr / slopeLen
        val nR = dz / slopeLen

        for (i in 0..segments) {
            val u = i.toFloat() / segments
            val theta = u * (2f * PI.toFloat())
            val ct = cos(theta)
            val st = sin(theta)
            pushVert(cx + ct * r0, cy + st * r0, z0, ct * nR, st * nR, nZ, u, 0f)
            pushVert(cx + ct * r1, cy + st * r1, z1, ct * nR, st * nR, nZ, u, 1f)
        }
        for (i in 0 until segments) {
            val a = base + i * 2
            val b = a + 1
            val c = a + 2
            val d = a + 3
            pushTri(a, c, d)
            pushTri(a, d, b)
        }
        if (capEnds) {
            if (r0 > 1e-4f) {
                val center = pushVert(cx, cy, z0, 0f, 0f, -1f, 0.5f, 0.5f)
                for (i in 0 until segments) {
                    val t0 = i * (2f * PI.toFloat()) / segments
                    val t1 = (i + 1) * (2f * PI.toFloat()) / segments
                    val v0 = pushVert(cx + cos(t0) * r0, cy + sin(t0) * r0, z0, 0f, 0f, -1f, 0.5f, 0.5f)
                    val v1 = pushVert(cx + cos(t1) * r0, cy + sin(t1) * r0, z0, 0f, 0f, -1f, 0.5f, 0.5f)
                    pushTri(center, v1, v0)
                }
            }
            if (r1 > 1e-4f) {
                val center = pushVert(cx, cy, z1, 0f, 0f, 1f, 0.5f, 0.5f)
                for (i in 0 until segments) {
                    val t0 = i * (2f * PI.toFloat()) / segments
                    val t1 = (i + 1) * (2f * PI.toFloat()) / segments
                    val v0 = pushVert(cx + cos(t0) * r1, cy + sin(t0) * r1, z1, 0f, 0f, 1f, 0.5f, 0.5f)
                    val v1 = pushVert(cx + cos(t1) * r1, cy + sin(t1) * r1, z1, 0f, 0f, 1f, 0.5f, 0.5f)
                    pushTri(center, v0, v1)
                }
            }
        }
    }

    /** Add smooth cylinder along Y axis from y0 to y1. */
    fun addCylinderY(cx: Float, y0: Float, y1: Float, cz: Float, r0: Float, r1: Float = r0, segments: Int = 18, capEnds: Boolean = true) {
        val base = verts.size / 8
        for (i in 0..segments) {
            val u = i.toFloat() / segments
            val theta = u * (2f * PI.toFloat())
            val ct = cos(theta)
            val st = sin(theta)
            pushVert(cx + ct * r0, y0, cz + st * r0, ct, 0f, st, u, 0f)
            pushVert(cx + ct * r1, y1, cz + st * r1, ct, 0f, st, u, 1f)
        }
        for (i in 0 until segments) {
            val a = base + i * 2
            val b = a + 1
            val c = a + 2
            val d = a + 3
            pushTri(a, b, d)
            pushTri(a, d, c)
        }
        if (capEnds) {
            if (r0 > 1e-4f) {
                val center = pushVert(cx, y0, cz, 0f, -1f, 0f, 0.5f, 0.5f)
                for (i in 0 until segments) {
                    val t0 = i * (2f * PI.toFloat()) / segments
                    val t1 = (i + 1) * (2f * PI.toFloat()) / segments
                    val v0 = pushVert(cx + cos(t0) * r0, y0, cz + sin(t0) * r0, 0f, -1f, 0f, 0.5f, 0.5f)
                    val v1 = pushVert(cx + cos(t1) * r0, y0, cz + sin(t1) * r0, 0f, -1f, 0f, 0.5f, 0.5f)
                    pushTri(center, v0, v1)
                }
            }
            if (r1 > 1e-4f) {
                val center = pushVert(cx, y1, cz, 0f, 1f, 0f, 0.5f, 0.5f)
                for (i in 0 until segments) {
                    val t0 = i * (2f * PI.toFloat()) / segments
                    val t1 = (i + 1) * (2f * PI.toFloat()) / segments
                    val v0 = pushVert(cx + cos(t0) * r1, y1, cz + sin(t0) * r1, 0f, 1f, 0f, 0.5f, 0.5f)
                    val v1 = pushVert(cx + cos(t1) * r1, y1, cz + sin(t1) * r1, 0f, 1f, 0f, 0.5f, 0.5f)
                    pushTri(center, v1, v0)
                }
            }
        }
    }

    /** Add UV sphere centered at (cx, cy, cz) with radius r. */
    fun addSphere(cx: Float, cy: Float, cz: Float, rx: Float, ry: Float = rx, rz: Float = rx, rings: Int = 10, sectors: Int = 14) {
        val base = verts.size / 8
        for (i in 0..rings) {
            val v = i.toFloat() / rings
            val phi = v * PI.toFloat()
            val sp = sin(phi)
            val cp = cos(phi)
            for (j in 0..sectors) {
                val u = j.toFloat() / sectors
                val theta = u * 2f * PI.toFloat()
                val nx = sp * cos(theta)
                val ny = cp
                val nz = sp * sin(theta)
                pushVert(cx + nx * rx, cy + ny * ry, cz + nz * rz, nx, ny, nz, u, v)
            }
        }
        val stride = sectors + 1
        for (i in 0 until rings) {
            for (j in 0 until sectors) {
                val a = base + i * stride + j
                val b = a + stride
                pushTri(a, a + 1, b)
                pushTri(a + 1, b + 1, b)
            }
        }
    }

    /**
     * Extrude a 2D polygon profile (pairs of [y, z] points) symmetrically along X from -halfW to +halfW.
     * Ideal for authentic curved STANAG magazines, Karambit blades, and weapon frames!
     */
    fun addExtrudedYZ(profile: List<FloatArray>, cx: Float, halfW: Float) {
        val n = profile.size
        if (n < 3) return
        // Right (+X) and Left (-X) caps via triangle fan
        val rCenter = pushVert(cx + halfW, profile.map { it[0] }.average().toFloat(), profile.map { it[1] }.average().toFloat(), 1f, 0f, 0f, 0.5f, 0.5f)
        val lCenter = pushVert(cx - halfW, profile.map { it[0] }.average().toFloat(), profile.map { it[1] }.average().toFloat(), -1f, 0f, 0f, 0.5f, 0.5f)
        for (i in 0 until n) {
            val a = profile[i]
            val b = profile[(i + 1) % n]
            val r0 = pushVert(cx + halfW, a[0], a[1], 1f, 0f, 0f, a[1] * 2f, a[0] * 2f)
            val r1 = pushVert(cx + halfW, b[0], b[1], 1f, 0f, 0f, b[1] * 2f, b[0] * 2f)
            pushTri(rCenter, r0, r1)

            val l0 = pushVert(cx - halfW, a[0], a[1], -1f, 0f, 0f, a[1] * 2f, a[0] * 2f)
            val l1 = pushVert(cx - halfW, b[0], b[1], -1f, 0f, 0f, b[1] * 2f, b[0] * 2f)
            pushTri(lCenter, l1, l0)

            // Side face normal in YZ plane
            val dy = b[0] - a[0]
            val dz = b[1] - a[1]
            val len = sqrt(dy * dy + dz * dz).coerceAtLeast(1e-5f)
            val ny = dz / len
            val nz = -dy / len
            addQuad(
                cx + halfW, a[0], a[1],
                cx - halfW, a[0], a[1],
                cx - halfW, b[0], b[1],
                cx + halfW, b[0], b[1],
                0f, ny, nz
            )
        }
    }

    /** Billboard / centered flat quad in XY plane at z=0 facing +Z (used for muzzle flash, reticles, decals). */
    fun addCenteredQuadXY(w: Float, h: Float, z: Float = 0f) {
        val hw = w * 0.5f
        val hh = h * 0.5f
        addQuad(-hw, -hh, z, hw, -hh, z, hw, hh, z, -hw, hh, z, 0f, 0f, 1f)
    }

    fun appendFrom(other: MeshBuilder) {
        val base = verts.size / 8
        verts.addAll(other.verts)
        for (i in 0 until other.indices.size) {
            indices.add(other.indices[i] + base)
        }
    }

    fun build(): Mesh = Mesh(verts.toFloatArray(), indices.toIntArray())
}
