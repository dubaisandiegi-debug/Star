package com.example.game.gl

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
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
    val palletPlate: Int
    val hazardDrum: Int
    val targetKevlar: Int
    val helmetTan: Int
    val gloveOlive: Int
    val camoSleeve: Int
    val eotechHood: Int
    val holoReticle: Int
    val flashStar: Int
    val smokePuff: Int
    val impactDecal: Int
    val woodFloor: Int
    val houseWall: Int
    val brickExterior: Int
    val roofTile: Int
    val woodOak: Int
    val fabricSlate: Int
    val courtyardStone: Int

    init {
        wetConcrete = uploadTexture(genConcreteFloor(), repeat = true)
        bunkerWall = uploadTexture(genWarehouseWall(), repeat = true)
        ceilingMetal = uploadTexture(genCeilingMetal(), repeat = true)
        gunmetal = uploadTexture(genGunmetal(), repeat = true)
        polymer = uploadTexture(genPolymer(), repeat = true)
        steelCrate = uploadTexture(genSteelCrate(), repeat = true)
        palletPlate = uploadTexture(genPalletPlate(), repeat = false)
        hazardDrum = uploadTexture(genHazardDrum(), repeat = true)
        targetKevlar = uploadTexture(genTargetKevlar(), repeat = false)
        helmetTan = uploadTexture(genHelmetTan(), repeat = true)
        gloveOlive = uploadTexture(genGloveOlive(), repeat = true)
        camoSleeve = uploadTexture(genCamoSleeve(), repeat = true)
        eotechHood = uploadTexture(genEotechHood(), repeat = false)
        holoReticle = uploadTexture(genHoloReticle(), repeat = false)
        flashStar = uploadTexture(genFlashStar(), repeat = false)
        smokePuff = uploadTexture(genSmokePuff(), repeat = false)
        impactDecal = uploadTexture(genImpactDecal(), repeat = false)
        woodFloor = uploadTexture(genWoodFloor(), repeat = true)
        houseWall = uploadTexture(genHouseWall(), repeat = true)
        brickExterior = uploadTexture(genBrickExterior(), repeat = true)
        roofTile = uploadTexture(genRoofTile(), repeat = true)
        woodOak = uploadTexture(genWoodOak(), repeat = true)
        fabricSlate = uploadTexture(genFabricSlate(), repeat = true)
        courtyardStone = uploadTexture(genCourtyardStone(), repeat = true)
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

    private fun genConcreteFloor(): Bitmap {
        val s = 512
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(138, 141, 144))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(101)

        // Mottled daylight warehouse concrete aggregate
        for (i in 0 until 1200) {
            val v = rng.nextInt(108, 168)
            p.color = Color.argb(rng.nextInt(18, 42), v, v + 1, v + 2)
            c.drawCircle(rng.nextFloat() * s, rng.nextFloat() * s, rng.nextFloat() * 18f + 3f, p)
        }
        // Subtle weathered oil/scuff patches
        for (i in 0 until 12) {
            val x = rng.nextFloat() * s
            val y = rng.nextFloat() * s
            val r = rng.nextFloat() * 68f + 30f
            p.shader = RadialGradient(
                x, y, r,
                Color.argb(52, 86, 90, 94),
                Color.argb(0, 138, 141, 144),
                Shader.TileMode.CLAMP
            )
            c.drawCircle(x, y, r, p)
        }
        p.shader = null
        // Fine hairline expansion cracks
        p.color = Color.argb(96, 70, 74, 78)
        p.strokeWidth = 1.6f
        for (k in 0 until 8) {
            var cx = rng.nextFloat() * s
            var cy = rng.nextFloat() * s
            for (seg in 0 until 5) {
                val nx = cx + (rng.nextFloat() - 0.5f) * 56f
                val ny = cy + (rng.nextFloat() - 0.5f) * 56f
                c.drawLine(cx, cy, nx, ny, p)
                cx = nx; cy = ny
            }
        }
        // Deep poured-concrete expansion joints + bright bevel highlight
        p.style = Paint.Style.STROKE
        p.color = Color.argb(210, 56, 59, 63)
        p.strokeWidth = 4.5f
        c.drawRect(0f, 0f, s.toFloat(), s.toFloat(), p)
        c.drawLine(0f, s / 2f, s.toFloat(), s / 2f, p)
        c.drawLine(s / 2f, 0f, s / 2f, s.toFloat(), p)
        p.color = Color.argb(82, 190, 194, 198)
        p.strokeWidth = 2f
        c.drawLine(0f, 4.5f, s.toFloat(), 4.5f, p)
        c.drawLine(0f, s / 2f + 4.5f, s.toFloat(), s / 2f + 4.5f, p)
        return bmp
    }

    private fun genWarehouseWall(): Bitmap {
        val s = 512
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint()
        val rng = Random(202)
        val splitY = 296f

        // Upper half: vertical corrugated galvanized steel cladding
        p.color = Color.rgb(112, 118, 126)
        c.drawRect(0f, 0f, s.toFloat(), splitY, p)
        for (x in 0 until s step 16) {
            p.color = Color.rgb(80, 86, 94)
            c.drawRect(x.toFloat(), 0f, x + 6f, splitY, p)
            p.color = Color.rgb(138, 144, 152)
            c.drawRect(x + 6f, 0f, x + 12f, splitY, p)
            p.color = Color.rgb(98, 104, 112)
            c.drawRect(x + 12f, 0f, x + 16f, splitY, p)
        }
        // Horizontal steel girt seam
        p.color = Color.argb(150, 52, 56, 62)
        c.drawRect(0f, 144f, s.toFloat(), 150f, p)
        // Subtle vertical weathering streaks
        for (i in 0 until 160) {
            val v = rng.nextInt(68, 128)
            p.color = Color.argb(rng.nextInt(18, 36), v, v + 2, v + 4)
            val rx = rng.nextFloat() * s
            val ry = rng.nextFloat() * splitY
            c.drawRect(rx, ry, rx + rng.nextFloat() * 8f + 2f, ry + rng.nextFloat() * 68f + 12f, p)
        }

        // Lower half: weathered cinder-block concrete wainscot
        p.color = Color.rgb(122, 124, 126)
        c.drawRect(0f, splitY, s.toFloat(), s.toFloat(), p)
        val bh = 36
        val bw = 72
        var by = splitY.toInt()
        var row = 0
        while (by < s) {
            val ox = if (row % 2 == 0) 0 else -bw / 2
            var bx = ox
            while (bx < s) {
                val sh = rng.nextInt(100, 144)
                p.color = Color.rgb(sh, sh + rng.nextInt(-2, 3), sh + rng.nextInt(-2, 4))
                c.drawRect((bx + 3).toFloat(), (by + 3).toFloat(), (bx + bw - 3).toFloat(), (by + bh - 3).toFloat(), p)
                bx += bw
            }
            p.color = Color.rgb(66, 68, 72)
            c.drawRect(0f, by.toFloat(), s.toFloat(), (by + 3).toFloat(), p)
            by += bh
            row++
        }
        // Lower baseboard dampness gradient
        p.shader = LinearGradient(
            0f, s - 84f, 0f, s.toFloat(),
            Color.argb(0, 42, 44, 46),
            Color.argb(122, 42, 44, 46),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, s - 84f, s.toFloat(), s.toFloat(), p)
        p.shader = null

        // Crisp yellow-and-black diagonal hazard band
        c.save()
        c.clipRect(0f, 376f, s.toFloat(), 424f)
        c.drawColor(Color.rgb(218, 174, 34))
        p.color = Color.rgb(26, 28, 32)
        p.strokeWidth = 22f
        for (k in -6..18) {
            val x0 = k * 44f
            c.drawLine(x0, 436f, x0 + 36f, 364f, p)
        }
        for (i in 0 until 40) {
            p.color = Color.argb(72, 58, 56, 52)
            c.drawCircle(rng.nextFloat() * s, 376f + rng.nextFloat() * 48f, rng.nextFloat() * 8f + 2f, p)
        }
        c.restore()

        // Trim rails separating sections
        p.color = Color.rgb(44, 48, 54)
        c.drawRect(0f, 372f, s.toFloat(), 378f, p)
        c.drawRect(0f, 422f, s.toFloat(), 428f, p)
        c.drawRect(0f, splitY - 6f, s.toFloat(), splitY + 6f, p)
        return bmp
    }

    private fun genCeilingMetal(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(74, 80, 88))
        val p = Paint()
        for (i in 0 until s step 32) {
            p.color = Color.rgb(52, 57, 64)
            c.drawRect(0f, i.toFloat(), s.toFloat(), i + 8f, p)
            p.color = Color.rgb(96, 104, 114)
            c.drawRect(0f, i + 8f, s.toFloat(), i + 14f, p)
        }
        return bmp
    }

    private fun genGunmetal(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(142, 148, 156))
        val p = Paint()
        val rng = Random(303)
        // Brushed parkerized aluminum/steel grain + subtle machined tool marks
        for (i in 0 until 950) {
            val v = rng.nextInt(104, 232)
            p.color = Color.argb(rng.nextInt(28, 72), v, v, v + 4)
            val y = rng.nextFloat() * s
            val x = rng.nextFloat() * s
            c.drawLine(x, y, x + rng.nextFloat() * 88f + 10f, y, p)
        }
        // Fine milled edge highlight lines & micro-pitting for realistic metallic relief
        p.color = Color.argb(44, 224, 230, 238)
        c.drawRect(0f, 0f, s.toFloat(), 3f, p)
        c.drawRect(0f, s * 0.5f, s.toFloat(), s * 0.5f + 2f, p)
        p.color = Color.argb(56, 62, 66, 72)
        c.drawRect(0f, s * 0.5f - 2f, s.toFloat(), s * 0.5f, p)
        for (i in 0 until 160) {
            p.color = Color.argb(48, 228, 234, 240)
            c.drawCircle(rng.nextFloat() * s, rng.nextFloat() * s, rng.nextFloat() * 2.6f + 0.8f, p)
        }
        return bmp
    }

    private fun genPolymer(): Bitmap {
        val s = 128
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(122, 126, 130))
        val p = Paint()
        p.color = Color.rgb(88, 92, 96)
        for (y in 0 until s step 6) {
            val ox = if ((y / 6) % 2 == 0) 0 else 3
            for (x in 0 until s step 6) {
                c.drawRect((x + ox).toFloat(), y.toFloat(), (x + ox + 3).toFloat(), (y + 3).toFloat(), p)
            }
        }
        return bmp
    }

    private fun genSteelCrate(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(46, 56, 66))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(404)
        // Weathered dark steel ballistic crate flecks
        for (i in 0 until 320) {
            val v = rng.nextInt(32, 92)
            p.color = Color.argb(rng.nextInt(24, 48), v, v + 6, v + 12)
            c.drawCircle(rng.nextFloat() * s, rng.nextFloat() * s, rng.nextFloat() * 10f + 2f, p)
        }
        // Horizontal reinforcing steel ribs
        for (y in floatArrayOf(68f, 128f, 188f)) {
            p.color = Color.rgb(28, 34, 40)
            c.drawRect(0f, y - 4f, s.toFloat(), y + 6f, p)
            p.color = Color.rgb(88, 98, 110)
            c.drawRect(0f, y + 6f, s.toFloat(), y + 10f, p)
        }
        // Bottom diagonal yellow-black hazard stripe
        c.save()
        c.clipRect(0f, 204f, s.toFloat(), 236f)
        c.drawColor(Color.rgb(208, 162, 26))
        p.color = Color.rgb(24, 26, 30)
        p.strokeWidth = 14f
        for (k in -2..12) {
            val x0 = k * 32f
            c.drawLine(x0, 244f, x0 + 26f, 196f, p)
        }
        c.restore()
        // Outer welded angle-iron border
        p.style = Paint.Style.STROKE
        p.strokeWidth = 10f
        p.color = Color.rgb(74, 86, 98)
        c.drawRect(5f, 5f, s - 5f, s - 5f, p)
        return bmp
    }

    private fun genPalletPlate(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(58, 70, 82))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(505)
        for (i in 0 until 220) {
            val v = rng.nextInt(44, 98)
            p.color = Color.argb(42, v, v + 6, v + 12)
            c.drawCircle(rng.nextFloat() * s, rng.nextFloat() * s, rng.nextFloat() * 12f + 2f, p)
        }
        // Painted yellow concentric armor-plate target rings
        p.style = Paint.Style.STROKE
        p.color = Color.argb(200, 224, 178, 38)
        p.strokeWidth = 9f
        c.drawCircle(s / 2f, s / 2f, 80f, p)
        c.drawCircle(s / 2f, s / 2f, 44f, p)
        return bmp
    }

    private fun genHazardDrum(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(154, 42, 38))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(606)
        // Weathered scuffs on painted steel drum
        for (i in 0 until 150) {
            p.color = Color.argb(42, 72, 24, 22)
            c.drawCircle(rng.nextFloat() * s, rng.nextFloat() * s, rng.nextFloat() * 12f + 2f, p)
        }
        // Rolling hoop ribs
        for (y in floatArrayOf(68f, 188f)) {
            p.color = Color.rgb(92, 24, 22)
            c.drawRect(0f, y - 6f, s.toFloat(), y + 6f, p)
            p.color = Color.rgb(198, 72, 66)
            c.drawRect(0f, y + 6f, s.toFloat(), y + 10f, p)
        }
        // Center hazard stripe band
        p.color = Color.rgb(218, 172, 32)
        c.drawRect(0f, 108f, s.toFloat(), 148f, p)
        p.color = Color.rgb(24, 26, 28)
        p.strokeWidth = 14f
        for (k in -2..10) {
            val x0 = k * 36f
            c.drawLine(x0, 152f, x0 + 28f, 104f, p)
        }
        return bmp
    }

    private fun genTargetKevlar(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(66, 76, 88))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(707)
        for (i in 0 until 120) {
            val v = rng.nextInt(48, 100)
            p.color = Color.argb(42, v, v + 6, v + 12)
            c.drawCircle(rng.nextFloat() * s, rng.nextFloat() * s, rng.nextFloat() * 8f + 2f, p)
        }
        p.style = Paint.Style.STROKE
        p.color = Color.rgb(38, 44, 52)
        p.strokeWidth = 5f
        c.drawRect(28f, 32f, s - 28f, s - 32f, p)
        p.color = Color.rgb(232, 186, 48)
        p.strokeWidth = 6f
        c.drawCircle(s / 2f, s / 2f, 64f, p)
        c.drawCircle(s / 2f, s / 2f, 30f, p)
        p.style = Paint.Style.FILL
        p.color = Color.rgb(228, 102, 52)
        c.drawCircle(s / 2f, s / 2f, 11f, p)
        return bmp
    }

    private fun genHelmetTan(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(198, 174, 126))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(808)
        for (i in 0 until 320) {
            val d = rng.nextInt(-22, 24)
            p.color = Color.argb(42, (198 + d).coerceIn(0, 255), (174 + d).coerceIn(0, 255), (126 + d).coerceIn(0, 255))
            c.drawCircle(rng.nextFloat() * s, rng.nextFloat() * s, rng.nextFloat() * 16f + 3f, p)
        }
        // Horizontal Altyn helmet rim seam
        p.color = Color.argb(128, 118, 98, 66)
        c.drawRect(0f, s * 0.56f, s.toFloat(), s * 0.56f + 4f, p)
        return bmp
    }

    private fun genGloveOlive(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(108, 104, 80))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(909)
        for (y in 0 until s step 8) {
            p.color = Color.argb(42, 62, 58, 42)
            c.drawRect(0f, y.toFloat(), s.toFloat(), y + 2f, p)
        }
        for (x in 0 until s step 12) {
            p.color = Color.argb(32, 138, 132, 102)
            c.drawRect(x.toFloat(), 0f, x + 2f, s.toFloat(), p)
        }
        for (i in 0 until 140) {
            val d = rng.nextInt(-18, 20)
            p.color = Color.argb(38, (108 + d).coerceIn(0, 255), (104 + d).coerceIn(0, 255), (80 + d).coerceIn(0, 255))
            c.drawCircle(rng.nextFloat() * s, rng.nextFloat() * s, rng.nextFloat() * 9f + 2f, p)
        }
        return bmp
    }

    private fun genCamoSleeve(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(92, 92, 68))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(1010)
        val cols = intArrayOf(
            Color.rgb(66, 68, 48),
            Color.rgb(122, 114, 82),
            Color.rgb(78, 72, 52),
            Color.rgb(142, 132, 98),
            Color.rgb(52, 54, 42)
        )
        for (i in 0 until 85) {
            p.color = cols[rng.nextInt(cols.size)]
            val cx = rng.nextFloat() * s
            val cy = rng.nextFloat() * s
            val rx = rng.nextFloat() * 28f + 18f
            val ry = rng.nextFloat() * 16f + 10f
            c.save()
            c.rotate(rng.nextFloat() * 180f, cx, cy)
            c.drawOval(RectF(cx - rx, cy - ry, cx + rx, cy + ry), p)
            c.restore()
        }
        // Ripstop fabric cross-hatch
        p.color = Color.argb(36, 30, 30, 24)
        p.strokeWidth = 1f
        for (k in 0 until s step 16) {
            c.drawLine(0f, k.toFloat(), s.toFloat(), k.toFloat(), p)
            c.drawLine(k.toFloat(), 0f, k.toFloat(), s.toFloat(), p)
        }
        return bmp
    }

    private fun genEotechHood(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(34, 37, 42))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(1111)
        for (i in 0 until 240) {
            val v = rng.nextInt(24, 62)
            p.color = Color.argb(46, v, v + 2, v + 4)
            c.drawLine(rng.nextFloat() * s, rng.nextFloat() * s, rng.nextFloat() * s, rng.nextFloat() * s, p)
        }
        // Anodized bezel trim & Torx screw heads
        p.style = Paint.Style.STROKE
        p.strokeWidth = 4f
        p.color = Color.argb(90, 140, 148, 158)
        c.drawRect(14f, 14f, s - 14f, s - 14f, p)
        p.style = Paint.Style.FILL
        p.color = Color.rgb(168, 174, 184)
        for (pt in arrayOf(34f to 42f, 222f to 42f, 34f to 214f, 222f to 214f)) {
            c.drawCircle(pt.first, pt.second, 7f, p)
        }
        // Signature yellow laser warning decal sticker on EOTech EXPS3 hood
        p.color = Color.rgb(232, 200, 34)
        c.drawRect(72f, 96f, 136f, 152f, p)
        p.color = Color.rgb(20, 22, 24)
        c.drawRect(80f, 110f, 128f, 115f, p)
        c.drawRect(80f, 122f, 120f, 127f, p)
        c.drawRect(80f, 134f, 124f, 139f, p)
        return bmp
    }

    private fun genHoloReticle(): Bitmap {
        val s = 128
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.TRANSPARENT)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val cx = s / 2f
        val cy = s / 2f
        p.style = Paint.Style.STROKE
        p.strokeWidth = 7f
        p.color = Color.argb(95, 255, 65, 45)
        c.drawCircle(cx, cy, 39f, p)
        p.strokeWidth = 2.5f
        p.color = Color.argb(245, 255, 95, 70)
        c.drawCircle(cx, cy, 39f, p)
        p.strokeWidth = 3f
        c.drawLine(cx, cy - 48f, cx, cy - 30f, p)
        c.drawLine(cx, cy + 30f, cx, cy + 48f, p)
        c.drawLine(cx - 48f, cy, cx - 30f, cy, p)
        c.drawLine(cx + 30f, cy, cx + 48f, cy, p)
        p.style = Paint.Style.FILL
        p.color = Color.argb(130, 255, 80, 50)
        c.drawCircle(cx, cy, 7f, p)
        p.color = Color.argb(255, 255, 235, 210)
        c.drawCircle(cx, cy, 2.5f, p)
        return bmp
    }

    private fun genFlashStar(): Bitmap {
        val s = 128
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.TRANSPARENT)
        val cx = s / 2f
        val cy = s / 2f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = RadialGradient(
            cx, cy, 61f,
            intArrayOf(Color.argb(255, 255, 250, 220), Color.argb(210, 255, 165, 35), Color.argb(0, 255, 80, 10)),
            floatArrayOf(0f, 0.35f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy, 61f, p)
        p.shader = null
        val spikes = 6
        for (i in 0 until spikes) {
            val angle = i * (Math.PI.toFloat() * 2f / spikes) + 0.18f
            val len = if (i % 2 == 0) 62f else 44f
            val x2 = cx + cos(angle) * len
            val y2 = cy + sin(angle) * len
            p.shader = LinearGradient(
                cx, cy, x2, y2,
                Color.argb(255, 255, 250, 210),
                Color.argb(0, 255, 140, 20),
                Shader.TileMode.CLAMP
            )
            p.strokeWidth = if (i % 2 == 0) 9f else 6f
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

    private fun genWoodFloor(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(132, 94, 60))
        val p = Paint()
        val rng = Random(1201)
        val plankH = 32
        var row = 0
        for (y in 0 until s step plankH) {
            val ox = if (row % 2 == 0) 0 else -64
            var x = ox
            while (x < s) {
                val baseR = rng.nextInt(114, 152)
                val baseG = (baseR * 0.72f).toInt()
                val baseB = (baseR * 0.45f).toInt()
                p.color = Color.rgb(baseR, baseG, baseB)
                c.drawRect(x.toFloat(), y.toFloat(), (x + 126).toFloat(), (y + plankH - 2).toFloat(), p)
                for (g in 0 until 10) {
                    p.color = Color.argb(38, baseR - 28, baseG - 22, baseB - 14)
                    val gy = y + rng.nextFloat() * (plankH - 4)
                    c.drawLine(x.toFloat(), gy, (x + 124).toFloat(), gy, p)
                }
                p.color = Color.rgb(68, 46, 28)
                c.drawRect((x + 126).toFloat(), y.toFloat(), (x + 128).toFloat(), (y + plankH).toFloat(), p)
                x += 128
            }
            p.color = Color.rgb(62, 42, 26)
            c.drawRect(0f, (y + plankH - 2).toFloat(), s.toFloat(), (y + plankH).toFloat(), p)
            row++
        }
        return bmp
    }

    private fun genHouseWall(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(212, 206, 194))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(1302)
        for (i in 0 until 450) {
            val v = rng.nextInt(192, 224)
            p.color = Color.argb(36, v, v - 4, v - 10)
            c.drawCircle(rng.nextFloat() * s, rng.nextFloat() * s, rng.nextFloat() * 14f + 3f, p)
        }
        p.shader = LinearGradient(0f, 0f, 0f, 44f, Color.argb(54, 90, 84, 76), Color.argb(0, 212, 206, 194), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, s.toFloat(), 44f, p)
        p.shader = null
        // Lower painted wainscot trim + wood skirting baseboard
        p.color = Color.rgb(184, 178, 168)
        c.drawRect(0f, 186f, s.toFloat(), 234f, p)
        p.color = Color.rgb(142, 136, 126)
        c.drawRect(0f, 182f, s.toFloat(), 188f, p)
        p.color = Color.rgb(74, 54, 38)
        c.drawRect(0f, 232f, s.toFloat(), s.toFloat(), p)
        return bmp
    }

    private fun genBrickExterior(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(162, 154, 144)) // mortar
        val p = Paint()
        val rng = Random(1403)
        val bh = 22
        val bw = 52
        var row = 0
        for (y in 0 until s step bh) {
            val ox = if (row % 2 == 0) 0 else -bw / 2
            var x = ox
            while (x < s) {
                val r = rng.nextInt(124, 164)
                val g = rng.nextInt(64, 86)
                val b = rng.nextInt(50, 68)
                p.color = Color.rgb(r, g, b)
                c.drawRect((x + 2).toFloat(), (y + 2).toFloat(), (x + bw - 2).toFloat(), (y + bh - 2).toFloat(), p)
                p.color = Color.argb(36, 48, 28, 22)
                c.drawRect((x + 2).toFloat(), (y + bh - 5).toFloat(), (x + bw - 2).toFloat(), (y + bh - 2).toFloat(), p)
                x += bw
            }
            row++
        }
        return bmp
    }

    private fun genRoofTile(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(58, 62, 70))
        val p = Paint()
        val rng = Random(1504)
        for (y in 0 until s step 32) {
            val ox = if ((y / 32) % 2 == 0) 0 else -24
            var x = ox
            while (x < s) {
                val v = rng.nextInt(48, 74)
                p.color = Color.rgb(v, v + 3, v + 8)
                c.drawRect((x + 2).toFloat(), (y + 2).toFloat(), (x + 46).toFloat(), (y + 28).toFloat(), p)
                x += 48
            }
            p.color = Color.rgb(34, 37, 42)
            c.drawRect(0f, (y + 28).toFloat(), s.toFloat(), (y + 32).toFloat(), p)
        }
        return bmp
    }

    private fun genWoodOak(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(104, 72, 46))
        val p = Paint()
        val rng = Random(1605)
        for (i in 0 until 260) {
            val d = rng.nextInt(-22, 22)
            p.color = Color.argb(48, (104 + d).coerceIn(0, 255), (72 + d).coerceIn(0, 255), (46 + d).coerceIn(0, 255))
            val y = rng.nextFloat() * s
            c.drawRect(0f, y, s.toFloat(), y + rng.nextFloat() * 4f + 1f, p)
        }
        return bmp
    }

    private fun genFabricSlate(): Bitmap {
        val s = 128
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(72, 78, 86))
        val p = Paint()
        for (y in 0 until s step 4) {
            p.color = Color.argb(38, 46, 50, 56)
            c.drawRect(0f, y.toFloat(), s.toFloat(), y + 2f, p)
        }
        for (x in 0 until s step 4) {
            p.color = Color.argb(32, 102, 110, 120)
            c.drawRect(x.toFloat(), 0f, x + 2f, s.toFloat(), p)
        }
        return bmp
    }

    private fun genCourtyardStone(): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(122, 122, 118))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(1707)
        for (y in 0 until s step 64) {
            for (x in 0 until s step 64) {
                val v = rng.nextInt(126, 154)
                p.color = Color.rgb(v, v - 2, v - 5)
                c.drawRect((x + 3).toFloat(), (y + 3).toFloat(), (x + 61).toFloat(), (y + 61).toFloat(), p)
            }
        }
        for (i in 0 until 240) {
            val v = rng.nextInt(88, 168)
            p.color = Color.argb(32, v, v, v - 2)
            c.drawCircle(rng.nextFloat() * s, rng.nextFloat() * s, rng.nextFloat() * 6f + 1.5f, p)
        }
        return bmp
    }

    fun release() {
        val arr = intArrayOf(
            wetConcrete, bunkerWall, ceilingMetal, gunmetal, polymer, steelCrate,
            palletPlate, hazardDrum, targetKevlar, helmetTan, gloveOlive, camoSleeve,
            eotechHood, holoReticle, flashStar, smokePuff, impactDecal,
            woodFloor, houseWall, brickExterior, roofTile, woodOak, fabricSlate, courtyardStone
        )
        GLES30.glDeleteTextures(arr.size, arr, 0)
    }
}
