package com.example.game.gl

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.opengl.GLES30
import android.opengl.GLUtils
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class ProceduralTextures {
    val wetConcrete: Int
    val bunkerWall: Int
    val ceilingMetal: Int
    val gunmetal: Int
    val polymer: Int
    val steelCrate: Int
    val hazardDrum: Int
    val targetKevlar: Int
    val holoReticle: Int
    val flashStar: Int
    val smokePuff: Int
    val impactDecal: Int

    init {
        wetConcrete = uploadTexture(genWetConcrete(), repeat = true)
        bunkerWall = uploadTexture(genBunkerWall(), repeat = true)
        ceilingMetal = uploadTexture(genCeilingMetal(), repeat = true)
        gunmetal = uploadTexture(genGunmetal(), repeat = true)
        polymer = uploadTexture(genPolymer(), repeat = true)
        steelCrate = uploadTexture(genSteelCrate(), repeat = true)
        hazardDrum = uploadTexture(genHazardDrum(), repeat = true)
        targetKevlar = uploadTexture(genTargetKevlar(), repeat = false)
        holoReticle = uploadTexture(genHoloReticle(), repeat = false)
        flashStar = uploadTexture(genFlashStar(), repeat = false)
        smokePuff = uploadTexture(genSmokePuff(), repeat = false)
        impactDecal = uploadTexture(genImpactDecal(), repeat = false)
    }

    private fun uploadTexture(bmp: Bitmap, repeat: Boolean): Int {
        val ids = IntArray(1)
        GLES30.glGenTextures(1, ids, 0)
        val id = ids[0]
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, id)
        val wrap = if (repeat) GLES30.GL_REPEAT else GLES30.GL_CLAMP_TO_EDGE
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, wrap)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, wrap)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bmp, 0)
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
        bmp.recycle()
        return id
    }

    private fun genWetConcrete(): Bitmap {
        val s = 512
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(54, 60, 66))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(101)

        // Aggregate mottled grain
        for (i in 0 until 2400) {
            val v = rng.nextInt(38, 86)
            p.color = Color.argb(rng.nextInt(25, 70), v, v + 4, v + 8)
            val x = rng.nextFloat() * s
            val y = rng.nextFloat() * s
            c.drawCircle(x, y, rng.nextFloat() * 16f + 2f, p)
        }
        // Subtle wet puddle patches (brighter specular look through shader lum-roughness link!)
        for (i in 0 until 14) {
            val x = rng.nextFloat() * s
            val y = rng.nextFloat() * s
            val r = rng.nextFloat() * 78f + 32f
            p.shader = RadialGradient(
                x, y, r,
                Color.argb(72, 118, 132, 146),
                Color.argb(0, 60, 66, 72),
                Shader.TileMode.CLAMP
            )
            c.drawCircle(x, y, r, p)
        }
        p.shader = null
        // Expansion joints (clean concrete tile grid)
        p.color = Color.argb(185, 24, 28, 32)
        p.strokeWidth = 4f
        c.drawLine(0f, 0f, s.toFloat(), 0f, p)
        c.drawLine(0f, s / 2f, s.toFloat(), s / 2f, p)
        c.drawLine(0f, 0f, 0f, s.toFloat(), p)
        c.drawLine(s / 2f, 0f, s / 2f, s.toFloat(), p)
        p.color = Color.argb(55, 110, 120, 130)
        p.strokeWidth = 2f
        c.drawLine(0f, 4f, s.toFloat(), 4f, p)
        c.drawLine(0f, s / 2f + 4f, s.toFloat(), s / 2f + 4f, p)
        return bmp
    }

    private fun genBunkerWall(): Bitmap {
        val s = 512
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        p.shader = LinearGradient(
            0f, 0f, 0f, s.toFloat(),
            intArrayOf(Color.rgb(66, 72, 80), Color.rgb(86, 92, 100), Color.rgb(52, 58, 65)),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, s.toFloat(), s.toFloat(), p)
        p.shader = null
        val rng = Random(202)
        // Brushed vertical streaks & poured concrete grain
        for (i in 0 until 700) {
            val v = rng.nextInt(45, 110)
            p.color = Color.argb(rng.nextInt(14, 42), v, v + 3, v + 6)
            val x = rng.nextFloat() * s
            val y = rng.nextFloat() * s
            c.drawRect(x, y, x + rng.nextFloat() * 24f + 2f, y + rng.nextFloat() * 55f + 4f, p)
        }
        // Horizontal architectural seams
        p.color = Color.argb(170, 26, 30, 36)
        p.strokeWidth = 4f
        c.drawLine(0f, 170f, s.toFloat(), 170f, p)
        c.drawLine(0f, 340f, s.toFloat(), 340f, p)
        c.drawLine(256f, 0f, 256f, s.toFloat(), p)
        // Tie-rod holes
        p.color = Color.argb(190, 22, 24, 28)
        val xs = floatArrayOf(64f, 192f, 320f, 448f)
        val ys = floatArrayOf(85f, 255f, 425f)
        for (xx in xs) for (yy in ys) c.drawCircle(xx, yy, 5f, p)
        // Tactical amber hazard band near lower section
        c.save()
        c.clipRect(0f, 396f, s.toFloat(), 438f)
        c.drawColor(Color.rgb(200, 146, 20))
        p.color = Color.rgb(28, 30, 34)
        for (k in -6..18) {
            val x0 = k * 48f
            c.drawLine(x0, 448f, x0 + 38f, 386f, p)
            p.strokeWidth = 20f
        }
        c.restore()
        return bmp
    }

    private fun genCeilingMetal(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(42, 47, 54))
        val p = Paint()
        for (i in 0 until s step 32) {
            p.color = Color.rgb(32, 36, 42)
            c.drawRect(0f, i.toFloat(), s.toFloat(), i + 6f, p)
            p.color = Color.rgb(58, 65, 74)
            c.drawRect(0f, i + 6f, s.toFloat(), i + 10f, p)
        }
        return bmp
    }

    private fun genGunmetal(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(176, 182, 190))
        val p = Paint()
        val rng = Random(303)
        // Fine CNC brushed anodized aluminum/steel grain
        for (i in 0 until 900) {
            val v = rng.nextInt(142, 224)
            p.color = Color.argb(rng.nextInt(25, 70), v, v, v + 4)
            val y = rng.nextFloat() * s
            val x = rng.nextFloat() * s
            c.drawLine(x, y, x + rng.nextFloat() * 72f + 12f, y, p)
        }
        return bmp
    }

    private fun genPolymer(): Bitmap {
        val s = 128
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(122, 126, 130))
        val p = Paint()
        // Tactical stipple pattern
        for (y in 0 until s step 6) {
            for (x in 0 until s step 6) {
                val ox = if ((y / 6) % 2 == 0) 0 else 3
                p.color = Color.rgb(92, 95, 100)
                c.drawRect((x + ox).toFloat(), y.toFloat(), (x + ox + 3).toFloat(), (y + 3).toFloat(), p)
            }
        }
        return bmp
    }

    private fun genSteelCrate(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(80, 88, 76))
        val p = Paint()
        // Corrugated steel ribs
        for (x in 16 until s - 16 step 24) {
            p.color = Color.rgb(58, 64, 56)
            c.drawRect(x.toFloat(), 16f, (x + 10).toFloat(), (s - 16).toFloat(), p)
            p.color = Color.rgb(104, 114, 98)
            c.drawRect((x + 10).toFloat(), 16f, (x + 14).toFloat(), (s - 16).toFloat(), p)
        }
        // Heavy frame border
        p.style = Paint.Style.STROKE
        p.strokeWidth = 18f
        p.color = Color.rgb(48, 54, 48)
        c.drawRect(9f, 9f, s - 9f, s - 9f, p)
        // Corner rivets
        p.style = Paint.Style.FILL
        p.color = Color.rgb(138, 146, 134)
        for (rx in floatArrayOf(12f, 244f)) for (ry in floatArrayOf(12f, 244f)) c.drawCircle(rx, ry, 4f, p)
        return bmp
    }

    private fun genHazardDrum(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(190, 42, 42))
        val p = Paint()
        // Metal drum ridges
        for (y in floatArrayOf(68f, 188f)) {
            p.color = Color.rgb(120, 24, 24)
            c.drawRect(0f, y - 6f, s.toFloat(), y + 6f, p)
            p.color = Color.rgb(235, 84, 78)
            c.drawRect(0f, y + 6f, s.toFloat(), y + 10f, p)
        }
        // Center amber warning stripe
        p.color = Color.rgb(245, 190, 30)
        c.drawRect(0f, 108f, s.toFloat(), 148f, p)
        p.color = Color.rgb(25, 25, 28)
        p.strokeWidth = 14f
        for (k in -2..10) c.drawLine(k * 36f, 152f, k * 36f + 28f, 104f, p)
        return bmp
    }

    private fun genTargetKevlar(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(38, 44, 52))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // Tactical vest panel weave
        p.color = Color.rgb(54, 62, 74)
        for (y in 0 until s step 16) c.drawLine(0f, y.toFloat(), s.toFloat(), y.toFloat(), p)
        // Center mass bullseye reticle
        p.style = Paint.Style.STROKE
        p.strokeWidth = 6f
        p.color = Color.rgb(255, 179, 0)
        c.drawCircle(s / 2f, s / 2f, 64f, p)
        c.drawCircle(s / 2f, s / 2f, 30f, p)
        p.style = Paint.Style.FILL
        p.color = Color.rgb(255, 90, 60)
        c.drawCircle(s / 2f, s / 2f, 10f, p)
        return bmp
    }

    private fun genHoloReticle(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.TRANSPARENT)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val cx = s / 2f
        val cy = s / 2f
        // Soft outer glow ring
        p.style = Paint.Style.STROKE
        p.strokeWidth = 14f
        p.color = Color.argb(95, 255, 65, 45)
        c.drawCircle(cx, cy, 78f, p)
        // Crisp EOTech 68 MOA inner ring
        p.strokeWidth = 5f
        p.color = Color.argb(245, 255, 95, 70)
        c.drawCircle(cx, cy, 78f, p)
        // Cardinal ticks
        p.strokeWidth = 6f
        c.drawLine(cx, cy - 96f, cx, cy - 60f, p)
        c.drawLine(cx, cy + 60f, cx, cy + 96f, p)
        c.drawLine(cx - 96f, cy, cx - 60f, cy, p)
        c.drawLine(cx + 60f, cy, cx + 96f, cy, p)
        // Bright center 1 MOA dot
        p.style = Paint.Style.FILL
        p.color = Color.argb(130, 255, 80, 50)
        c.drawCircle(cx, cy, 14f, p)
        p.color = Color.argb(255, 255, 235, 210)
        c.drawCircle(cx, cy, 5f, p)
        return bmp
    }

    private fun genFlashStar(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.TRANSPARENT)
        val cx = s / 2f
        val cy = s / 2f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // Outer amber bloom
        p.shader = RadialGradient(
            cx, cy, 122f,
            intArrayOf(Color.argb(255, 255, 250, 220), Color.argb(210, 255, 165, 35), Color.argb(0, 255, 80, 10)),
            floatArrayOf(0f, 0.35f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy, 122f, p)
        p.shader = null
        // Sharp radial spikes (classic rifle flash hider star!)
        val spikes = 6
        for (i in 0 until spikes) {
            val angle = i * (Math.PI.toFloat() * 2f / spikes) + 0.18f
            val len = if (i % 2 == 0) 124f else 88f
            val x2 = cx + cos(angle) * len
            val y2 = cy + sin(angle) * len
            p.shader = LinearGradient(
                cx, cy, x2, y2,
                Color.argb(255, 255, 250, 210),
                Color.argb(0, 255, 140, 20),
                Shader.TileMode.CLAMP
            )
            p.strokeWidth = if (i % 2 == 0) 18f else 12f
            p.strokeCap = Paint.Cap.ROUND
            c.drawLine(cx, cy, x2, y2, p)
        }
        return bmp
    }

    private fun genSmokePuff(): Bitmap {
        val s = 128
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.TRANSPARENT)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = RadialGradient(
            64f, 64f, 60f,
            intArrayOf(Color.argb(200, 210, 216, 224), Color.argb(90, 160, 168, 178), Color.argb(0, 120, 128, 136)),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawCircle(64f, 64f, 60f, p)
        return bmp
    }

    private fun genImpactDecal(): Bitmap {
        val s = 64
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.TRANSPARENT)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = RadialGradient(
            32f, 32f, 28f,
            intArrayOf(Color.argb(245, 10, 10, 12), Color.argb(180, 48, 48, 52), Color.argb(0, 90, 90, 96)),
            floatArrayOf(0f, 0.42f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawCircle(32f, 32f, 28f, p)
        return bmp
    }

    fun release() {
        val arr = intArrayOf(
            wetConcrete, bunkerWall, ceilingMetal, gunmetal, polymer, steelCrate,
            hazardDrum, targetKevlar, holoReticle, flashStar, smokePuff, impactDecal
        )
        GLES30.glDeleteTextures(arr.size, arr, 0)
    }
}
