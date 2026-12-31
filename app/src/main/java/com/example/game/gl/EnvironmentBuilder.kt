package com.example.game.gl

import com.example.game.math.AABB
import com.example.game.math.WalkSurface

/**
 * Builds an expansive 44m x 64m two-story tactical compound & walled courtyard with exterior
 * flanking alleys, shipping crates, interior hallways & rooms, dual staircases (interior atrium +
 * east exterior steel stair), walkable 2nd-floor galleries & front overlook balcony,
 * plus articulated 3D human tactical combatants (separate thigh/shin joints for realistic crouching & leaning).
 *
 * Compound footprint: X in [-22.0, +22.0], Z in [-46.0, +18.0].
 * Building footprint: X in [-15.0, +15.0], Z in [-32.0, +2.0].
 * Ground Floor: Y = 0.0m..3.60m | 2nd Floor: Y = 3.80m..7.45m | Pitched Roof Ridge: Y = 9.85m.
 */
class EnvironmentScene(tex: ProceduralTextures) {
    val staticParts = ArrayList<MeshPart>()
    val shadowParts = ArrayList<MeshPart>()
    val shadowStaticMesh: Mesh
    private val shadowBuilder = MeshBuilder()
    val lightFixtures = ArrayList<FloatArray>() // [x, y, z, w, d] ceiling lights
    val colliders = ArrayList<AABB>()
    val walkSurfaces = ArrayList<WalkSurface>()

    // Articulated human combatant meshes (separate hip/thigh & knee/shin joints for true human crouch & stride)
    val enemyTorsoMesh: MeshPart
    val enemyVestMesh: MeshPart
    val remoteVestMesh: MeshPart
    val enemyHeadMesh: MeshPart
    val enemyCapMesh: MeshPart
    val remoteCapMesh: MeshPart
    val enemyThighMesh: MeshPart
    val enemyShinMesh: MeshPart
    val enemyArmLMesh: MeshPart
    val enemyArmRMesh: MeshPart
    val enemyRifleMesh: MeshPart

    val drumMesh: MeshPart
    val casingMesh: MeshPart
    val sparkMesh: MeshPart
    val quadMesh: Mesh

    init {
        val matYard = MaterialDef(0.95f, 0.95f, 0.94f, metallic = 0.04f, roughness = 0.78f, textureId = tex.courtyardStone, bumpStrength = 0.28f)
        val matWoodFloor = MaterialDef(0.98f, 0.96f, 0.94f, metallic = 0.05f, roughness = 0.46f, textureId = tex.woodFloor, bumpStrength = 0.24f)
        val matBrick = MaterialDef(0.96f, 0.94f, 0.92f, metallic = 0.04f, roughness = 0.74f, textureId = tex.brickExterior, bumpStrength = 0.36f)
        val matWallInt = MaterialDef(0.96f, 0.95f, 0.92f, metallic = 0.02f, roughness = 0.68f, textureId = tex.houseWall, bumpStrength = 0.18f)
        val matRoof = MaterialDef(0.92f, 0.94f, 0.98f, metallic = 0.16f, roughness = 0.62f, textureId = tex.roofTile, bumpStrength = 0.34f)
        val matCeiling = MaterialDef(0.86f, 0.85f, 0.82f, metallic = 0.02f, roughness = 0.76f)
        val matOak = MaterialDef(0.96f, 0.94f, 0.90f, metallic = 0.06f, roughness = 0.48f, textureId = tex.woodOak, bumpStrength = 0.28f)
        val matSofa = MaterialDef(0.90f, 0.92f, 0.96f, metallic = 0.02f, roughness = 0.84f, textureId = tex.fabricSlate, bumpStrength = 0.32f)
        val matWhite = MaterialDef(0.88f, 0.87f, 0.85f, metallic = 0.04f, roughness = 0.62f)
        val matMetal = MaterialDef(0.32f, 0.35f, 0.39f, metallic = 0.82f, roughness = 0.32f, textureId = tex.gunmetal, bumpStrength = 0.24f)
        val matDarkGlass = MaterialDef(0.06f, 0.07f, 0.09f, metallic = 0.88f, roughness = 0.14f)
        val matRug = MaterialDef(0.46f, 0.24f, 0.20f, metallic = 0.02f, roughness = 0.88f, textureId = tex.fabricSlate, bumpStrength = 0.22f)
        val matPlanter = MaterialDef(0.24f, 0.44f, 0.22f, metallic = 0.02f, roughness = 0.82f)

        fun addStatic(mesh: Mesh, mat: MaterialDef, castsShadow: Boolean = true) {
            val part = MeshPart(mesh, mat)
            staticParts.add(part)
            if (castsShadow) shadowParts.add(part)
        }

        fun addStaticBuilder(builder: MeshBuilder, mat: MaterialDef, castsShadow: Boolean = true) {
            addStatic(builder.build(), mat, castsShadow)
            if (castsShadow) shadowBuilder.appendFrom(builder)
        }

        fun addWallSeg(cx: Float, y0: Float, y1: Float, cz: Float, sx: Float, sz: Float, builder: MeshBuilder, addCol: Boolean = true) {
            val sy = y1 - y0
            val uvX = maxOf(sx, sz) * 0.35f
            val uvY = sy * 0.35f
            builder.addBox(cx, (y0 + y1) * 0.5f, cz, sx, sy, sz, uvScaleX = uvX.coerceAtLeast(0.4f), uvScaleY = uvY.coerceAtLeast(0.4f))
            if (addCol) {
                colliders.add(AABB(cx - sx * 0.5f, y0, cz - sz * 0.5f, cx + sx * 0.5f, y1, cz + sz * 0.5f))
            }
        }

        fun addFloorSlab(x0: Float, x1: Float, z0: Float, z1: Float, yBot: Float, yTop: Float, builder: MeshBuilder) {
            val cx = (x0 + x1) * 0.5f
            val cz = (z0 + z1) * 0.5f
            val sx = x1 - x0
            val sz = z1 - z0
            val sy = yTop - yBot
            builder.addBox(cx, (yBot + yTop) * 0.5f, cz, sx, sy, sz, uvScaleX = sx * 0.35f, uvScaleY = sz * 0.35f)
            colliders.add(AABB(x0, yBot, z0, x1, yTop, z1))
            walkSurfaces.add(WalkSurface(x0, x1, z0, z1, yTop, yTop))
        }

        // 1. Expansive 44m x 64m Courtyard Ground (X: -22..22, Z: -46..18) & Building Hardwood Floor (30m x 34m)
        addStatic(MeshBuilder().apply {
            addQuad(-22f, 0f, 18f, 22f, 0f, 18f, 22f, 0f, -46f, -22f, 0f, -46f, 0f, 1f, 0f, 14f, 20f)
        }.build(), matYard, castsShadow = false)

        addStatic(MeshBuilder().apply {
            addBox(0f, 0.009f, -15.0f, 30.0f, 0.018f, 34.0f, uvScaleX = 9f, uvScaleY = 10f)
        }.build(), matWoodFloor, castsShadow = false)

        // Front veranda & rear patio slabs
        addStatic(MeshBuilder().apply {
            addBox(0f, 0.007f, 3.4f, 9.6f, 0.014f, 2.8f, uvScaleX = 3.5f, uvScaleY = 1.2f)
            addBox(0f, 0.007f, -33.4f, 9.2f, 0.014f, 2.8f, uvScaleX = 3.5f, uvScaleY = 1.2f)
        }.build(), matYard, castsShadow = false)

        // 2. Compound Perimeter Walls & Exterior Tactical Cover Walls
        val extBrick = MeshBuilder()
        addWallSeg(0f, 0f, 2.85f, 18.0f, 44.4f, 0.45f, extBrick)
        addWallSeg(0f, 0f, 2.85f, -46.0f, 44.4f, 0.45f, extBrick)
        addWallSeg(-22.0f, 0f, 2.85f, -14.0f, 0.45f, 64.4f, extBrick)
        addWallSeg(22.0f, 0f, 2.85f, -14.0f, 0.45f, 64.4f, extBrick)

        // Front yard courtyard low brick cover walls + back yard flank cover walls
        addWallSeg(-6.2f, 0f, 1.15f, 7.6f, 3.2f, 0.48f, extBrick)
        addWallSeg(6.2f, 0f, 1.15f, 7.6f, 3.2f, 0.48f, extBrick)
        addWallSeg(-6.5f, 0f, 1.18f, -36.5f, 3.4f, 0.48f, extBrick)
        addWallSeg(6.5f, 0f, 1.18f, -36.5f, 3.4f, 0.48f, extBrick)

        // Main Building Ground-Floor Exterior Masonry Walls (X in [-15, 15], Z in [-32, 2], Y = 0..3.60m)
        val hWall = 3.60f
        val hFloor2Y = 3.80f
        val hRoofBase = 7.45f
        val extT = 0.32f
        // Ground Front Facade (Z = 2.0): Main Door [-1.6, 1.6], Windows [-11.5, -6.5] & [6.5, 11.5]
        addWallSeg(-13.25f, 0f, hWall, 2.0f, 3.5f, extT, extBrick)
        addWallSeg(-9.0f, 0f, 0.92f, 2.0f, 5.0f, extT, extBrick)
        addWallSeg(-9.0f, 2.42f, hWall, 2.0f, 5.0f, extT, extBrick)
        addWallSeg(-4.05f, 0f, hWall, 2.0f, 4.9f, extT, extBrick)
        addWallSeg(0f, 2.65f, hWall, 2.0f, 3.2f, extT, extBrick)
        addWallSeg(4.05f, 0f, hWall, 2.0f, 4.9f, extT, extBrick)
        addWallSeg(9.0f, 0f, 0.92f, 2.0f, 5.0f, extT, extBrick)
        addWallSeg(9.0f, 2.42f, hWall, 2.0f, 5.0f, extT, extBrick)
        addWallSeg(13.25f, 0f, hWall, 2.0f, 3.5f, extT, extBrick)

        // Ground Rear Facade (Z = -32.0): Rear Door [-1.6, 1.6], Windows [-11.5, -6.5] & [6.5, 11.5]
        addWallSeg(-13.25f, 0f, hWall, -32.0f, 3.5f, extT, extBrick)
        addWallSeg(-9.0f, 0f, 0.92f, -32.0f, 5.0f, extT, extBrick)
        addWallSeg(-9.0f, 2.42f, hWall, -32.0f, 5.0f, extT, extBrick)
        addWallSeg(-4.05f, 0f, hWall, -32.0f, 4.9f, extT, extBrick)
        addWallSeg(0f, 2.65f, hWall, -32.0f, 3.2f, extT, extBrick)
        addWallSeg(4.05f, 0f, hWall, -32.0f, 4.9f, extT, extBrick)
        addWallSeg(9.0f, 0f, 0.92f, -32.0f, 5.0f, extT, extBrick)
        addWallSeg(9.0f, 2.42f, hWall, -32.0f, 5.0f, extT, extBrick)
        addWallSeg(13.25f, 0f, hWall, -32.0f, 3.5f, extT, extBrick)

        // Ground Left Exterior Wall (X = -15.0): Side Breach Door Z in [-10.0, -6.8], Rear Window Z in [-24.0, -19.0]
        addWallSeg(-15.0f, 0f, hWall, -2.4f, extT, 8.8f, extBrick)
        addWallSeg(-15.0f, 2.60f, hWall, -8.4f, extT, 3.2f, extBrick)
        addWallSeg(-15.0f, 0f, hWall, -14.5f, extT, 9.0f, extBrick)
        addWallSeg(-15.0f, 0f, 0.92f, -21.5f, extT, 5.0f, extBrick)
        addWallSeg(-15.0f, 2.42f, hWall, -21.5f, extT, 5.0f, extBrick)
        addWallSeg(-15.0f, 0f, hWall, -28.0f, extT, 8.0f, extBrick)

        // Ground Right Exterior Wall (X = +15.0): Side Breach Door Z in [-10.0, -6.8], Rear Window Z in [-24.0, -19.0]
        addWallSeg(15.0f, 0f, hWall, -2.4f, extT, 8.8f, extBrick)
        addWallSeg(15.0f, 2.60f, hWall, -8.4f, extT, 3.2f, extBrick)
        addWallSeg(15.0f, 0f, hWall, -14.5f, extT, 9.0f, extBrick)
        addWallSeg(15.0f, 0f, 0.92f, -21.5f, extT, 5.0f, extBrick)
        addWallSeg(15.0f, 2.42f, hWall, -21.5f, extT, 5.0f, extBrick)
        addWallSeg(15.0f, 0f, hWall, -28.0f, extT, 8.0f, extBrick)

        // --- 2ND FLOOR EXTERIOR MASONRY WALLS (Y = 3.80m .. 7.45m) ---
        // 2nd Floor Front Facade (Z = 2.0): Balcony Door [-1.7, 1.7], Upper Windows [-11.5, -6.5] & [6.5, 11.5]
        addWallSeg(-13.25f, hFloor2Y, hRoofBase, 2.0f, 3.5f, extT, extBrick)
        addWallSeg(-9.0f, hFloor2Y, hFloor2Y + 0.95f, 2.0f, 5.0f, extT, extBrick)
        addWallSeg(-9.0f, hFloor2Y + 2.55f, hRoofBase, 2.0f, 5.0f, extT, extBrick)
        addWallSeg(-4.10f, hFloor2Y, hRoofBase, 2.0f, 4.8f, extT, extBrick)
        addWallSeg(0f, hFloor2Y + 2.65f, hRoofBase, 2.0f, 3.4f, extT, extBrick)
        addWallSeg(4.10f, hFloor2Y, hRoofBase, 2.0f, 4.8f, extT, extBrick)
        addWallSeg(9.0f, hFloor2Y, hFloor2Y + 0.95f, 2.0f, 5.0f, extT, extBrick)
        addWallSeg(9.0f, hFloor2Y + 2.55f, hRoofBase, 2.0f, 5.0f, extT, extBrick)
        addWallSeg(13.25f, hFloor2Y, hRoofBase, 2.0f, 3.5f, extT, extBrick)

        // 2nd Floor Rear Facade (Z = -32.0): Upper Center Overlook Window [-2.2, 2.2] + Wing Windows [-11.5,-6.5] & [6.5,11.5]
        addWallSeg(-13.25f, hFloor2Y, hRoofBase, -32.0f, 3.5f, extT, extBrick)
        addWallSeg(-9.0f, hFloor2Y, hFloor2Y + 0.95f, -32.0f, 5.0f, extT, extBrick)
        addWallSeg(-9.0f, hFloor2Y + 2.55f, hRoofBase, -32.0f, 5.0f, extT, extBrick)
        addWallSeg(-4.35f, hFloor2Y, hRoofBase, -32.0f, 4.3f, extT, extBrick)
        addWallSeg(0f, hFloor2Y, hFloor2Y + 0.95f, -32.0f, 4.4f, extT, extBrick)
        addWallSeg(0f, hFloor2Y + 2.55f, hRoofBase, -32.0f, 4.4f, extT, extBrick)
        addWallSeg(4.35f, hFloor2Y, hRoofBase, -32.0f, 4.3f, extT, extBrick)
        addWallSeg(9.0f, hFloor2Y, hFloor2Y + 0.95f, -32.0f, 5.0f, extT, extBrick)
        addWallSeg(9.0f, hFloor2Y + 2.55f, hRoofBase, -32.0f, 5.0f, extT, extBrick)
        addWallSeg(13.25f, hFloor2Y, hRoofBase, -32.0f, 3.5f, extT, extBrick)

        // 2nd Floor Left Wall (X = -15.0): Upper Alley Windows [-10.5, -6.0] & [-24.5, -19.5]
        addWallSeg(-15.0f, hFloor2Y, hRoofBase, -2.0f, extT, 8.0f, extBrick)
        addWallSeg(-15.0f, hFloor2Y, hFloor2Y + 0.95f, -8.25f, extT, 4.5f, extBrick)
        addWallSeg(-15.0f, hFloor2Y + 2.55f, hRoofBase, -8.25f, extT, 4.5f, extBrick)
        addWallSeg(-15.0f, hFloor2Y, hRoofBase, -15.0f, extT, 9.0f, extBrick)
        addWallSeg(-15.0f, hFloor2Y, hFloor2Y + 0.95f, -22.0f, extT, 5.0f, extBrick)
        addWallSeg(-15.0f, hFloor2Y + 2.55f, hRoofBase, -22.0f, extT, 5.0f, extBrick)
        addWallSeg(-15.0f, hFloor2Y, hRoofBase, -28.25f, extT, 7.5f, extBrick)

        // 2nd Floor Right Wall (X = +15.0): Exterior Stair Landing Door [-11.2, -8.0] + Rear Window [-24.5, -19.5]
        addWallSeg(15.0f, hFloor2Y, hRoofBase, -3.0f, extT, 10.0f, extBrick)
        addWallSeg(15.0f, hFloor2Y + 2.65f, hRoofBase, -9.6f, extT, 3.2f, extBrick)
        addWallSeg(15.0f, hFloor2Y, hRoofBase, -15.35f, extT, 8.3f, extBrick)
        addWallSeg(15.0f, hFloor2Y, hFloor2Y + 0.95f, -22.0f, extT, 5.0f, extBrick)
        addWallSeg(15.0f, hFloor2Y + 2.55f, hRoofBase, -22.0f, extT, 5.0f, extBrick)
        addWallSeg(15.0f, hFloor2Y, hRoofBase, -28.25f, extT, 7.5f, extBrick)

        // Raised Brick Chimney (Y = 7.45..10.35m)
        addWallSeg(-10.5f, hRoofBase, 10.35f, -14.5f, 1.35f, 1.35f, extBrick, addCol = false)
        addStaticBuilder(extBrick, matBrick)

        // 3. Interior Architectural Partitions (Ground Floor + 2nd Floor Galleries)
        val intWalls = MeshBuilder()
        val intT = 0.26f
        // Ground Floor corridor walls (X = ±3.4) with wide archways Z in [-8.5, -5.0] and [-23.5, -20.0]
        addWallSeg(-3.4f, 0f, hWall, -1.5f, intT, 7.0f, intWalls)
        addWallSeg(-3.4f, 2.62f, hWall, -6.75f, intT, 3.5f, intWalls)
        addWallSeg(-3.4f, 0f, hWall, -14.25f, intT, 11.5f, intWalls)
        addWallSeg(-3.4f, 2.62f, hWall, -21.75f, intT, 3.5f, intWalls)
        addWallSeg(-3.4f, 0f, hWall, -27.75f, intT, 8.5f, intWalls)

        addWallSeg(3.4f, 0f, hWall, -1.5f, intT, 7.0f, intWalls)
        addWallSeg(3.4f, 2.62f, hWall, -6.75f, intT, 3.5f, intWalls)
        addWallSeg(3.4f, 0f, hWall, -14.25f, intT, 11.5f, intWalls)
        addWallSeg(3.4f, 2.62f, hWall, -21.75f, intT, 3.5f, intWalls)
        addWallSeg(3.4f, 0f, hWall, -27.75f, intT, 8.5f, intWalls)

        // Ground Cross walls at Z = -14.5 with 3.3m doorways at [-10.5, -7.2] and [7.2, 10.5]
        addWallSeg(-12.75f, 0f, hWall, -14.5f, 4.5f, intT, intWalls)
        addWallSeg(-8.85f, 2.62f, hWall, -14.5f, 3.3f, intT, intWalls)
        addWallSeg(-5.3f, 0f, hWall, -14.5f, 3.8f, intT, intWalls)

        addWallSeg(5.3f, 0f, hWall, -14.5f, 3.8f, intT, intWalls)
        addWallSeg(8.85f, 2.62f, hWall, -14.5f, 3.3f, intT, intWalls)
        addWallSeg(12.75f, 0f, hWall, -14.5f, 4.5f, intT, intWalls)

        // 2nd Floor Interior Gallery Partitions (X = -4.8 and X = +4.2 with wide archways)
        addWallSeg(-4.8f, hFloor2Y, hRoofBase, -1.6f, intT, 7.2f, intWalls)
        addWallSeg(-4.8f, hFloor2Y + 2.62f, hRoofBase, -7.1f, intT, 3.8f, intWalls)
        addWallSeg(-4.8f, hFloor2Y, hRoofBase, -15.7f, intT, 13.4f, intWalls)
        addWallSeg(-4.8f, hFloor2Y + 2.62f, hRoofBase, -24.3f, intT, 3.8f, intWalls)
        addWallSeg(-4.8f, hFloor2Y, hRoofBase, -29.1f, intT, 5.8f, intWalls)

        addWallSeg(4.2f, hFloor2Y, hRoofBase, -1.6f, intT, 7.2f, intWalls)
        addWallSeg(4.2f, hFloor2Y + 2.62f, hRoofBase, -7.1f, intT, 3.8f, intWalls)
        addWallSeg(4.2f, hFloor2Y, hRoofBase, -15.7f, intT, 13.4f, intWalls)
        addWallSeg(4.2f, hFloor2Y + 2.62f, hRoofBase, -24.3f, intT, 3.8f, intWalls)
        addWallSeg(4.2f, hFloor2Y, hRoofBase, -29.1f, intT, 5.8f, intWalls)
        addStaticBuilder(intWalls, matWallInt)

        // 2nd Floor Structural Deck Slabs (with West Stairwell Cutout X in [-3.30, -1.10], Z in [-19.8, -11.8])
        val deckMesh = MeshBuilder()
        addFloorSlab(-15.0f, 15.0f, -11.8f, 2.0f, hWall, hFloor2Y, deckMesh)      // South Upper Deck
        addFloorSlab(-15.0f, 15.0f, -32.0f, -19.8f, hWall, hFloor2Y, deckMesh)    // North Upper Deck
        addFloorSlab(-15.0f, -3.30f, -19.8f, -11.8f, hWall, hFloor2Y, deckMesh)   // West Gallery Beside Stairwell
        addFloorSlab(-1.10f, 15.0f, -19.8f, -11.8f, hWall, hFloor2Y, deckMesh)    // East Gallery Beside Stairwell
        addFloorSlab(-4.8f, 4.8f, 2.0f, 4.65f, hWall, hFloor2Y, deckMesh)         // Front South Overlook Balcony
        addFloorSlab(15.0f, 17.55f, -11.2f, -7.8f, hWall, hFloor2Y, deckMesh)     // East Exterior Stair Landing
        addStaticBuilder(deckMesh, matWoodFloor)

        // 2nd Floor Flat Ceiling (Y = 7.45m) + Raised Gables
        addStatic(MeshBuilder().apply {
            addQuad(-15.0f, hRoofBase, -32.0f, 15.0f, hRoofBase, -32.0f, 15.0f, hRoofBase, 2.0f, -15.0f, hRoofBase, 2.0f, 0f, -1f, 0f, 6f, 7f)
            addBox(0f, hRoofBase + 0.58f, 2.0f, 21.0f, 1.15f, 0.30f)
            addBox(0f, hRoofBase + 1.55f, 2.0f, 11.0f, 0.90f, 0.30f)
            addBox(0f, hRoofBase + 0.58f, -32.0f, 21.0f, 1.15f, 0.30f)
            addBox(0f, hRoofBase + 1.55f, -32.0f, 11.0f, 0.90f, 0.30f)
        }.build(), matCeiling, castsShadow = false)

        // 4. Raised Pitched Slate Roof & Rear Canopy (Y = 7.32m .. 9.85m)
        addStatic(MeshBuilder().apply {
            addQuad(-15.8f, 7.32f, 2.8f, 0f, 9.85f, 2.8f, 0f, 9.85f, -32.8f, -15.8f, 7.32f, -32.8f, -0.17f, 0.985f, 0f, 7f, 11f)
            addQuad(0f, 9.85f, 2.8f, 15.8f, 7.32f, 2.8f, 15.8f, 7.32f, -32.8f, 0f, 9.85f, -32.8f, 0.17f, 0.985f, 0f, 7f, 11f)
            addQuad(-4.4f, 3.85f, -32.0f, 4.4f, 3.85f, -32.0f, 4.4f, 3.20f, -34.7f, -4.4f, 3.20f, -34.7f, 0f, 0.96f, -0.25f, 3.5f, 1.5f)
        }.build(), matRoof, castsShadow = false)

        // 5. Oak Doors, Balcony Columns, Staircases & Furnished Rooms
        val oak = MeshBuilder()
        addWallSeg(-4.3f, 0f, hWall, 4.45f, 0.26f, 0.26f, oak)
        addWallSeg(4.3f, 0f, hWall, 4.45f, 0.26f, 0.26f, oak)
        addWallSeg(-3.6f, 0f, 3.22f, -34.45f, 0.22f, 0.22f, oak)
        addWallSeg(3.6f, 0f, 3.22f, -34.45f, 0.22f, 0.22f, oak)
        addWallSeg(-1.58f, 0f, 2.55f, 1.25f, 0.09f, 1.30f, oak)
        addWallSeg(1.58f, 0f, 2.55f, 1.25f, 0.09f, 1.30f, oak)

        // Interior Grand Staircase Treads (Z: -11.8 -> -19.8, Y: 0.0 -> 3.80, X in [-3.30, -1.10])
        val stairSteps = 16
        for (i in 0 until stairSteps) {
            val z0 = -11.8f - (i.toFloat() / stairSteps) * 8.0f
            val z1 = -11.8f - ((i + 1).toFloat() / stairSteps) * 8.0f
            val topY = ((i + 1).toFloat() / stairSteps) * hFloor2Y
            oak.addBox(-2.20f, topY - 0.11f, (z0 + z1) * 0.5f, 2.16f, 0.22f, 0.52f)
        }
        walkSurfaces.add(WalkSurface(-3.30f, -1.10f, -19.8f, -11.8f, yAtMinZ = hFloor2Y, yAtMaxZ = 0f))

        // Window Sills & Mullions (Ground + 2nd Floor)
        oak.addBox(-9.0f, 0.94f, 2.0f, 5.04f, 0.07f, 0.38f)
        oak.addBox(-9.0f, 1.67f, 2.0f, 0.08f, 1.48f, 0.09f)
        oak.addBox(9.0f, 0.94f, 2.0f, 5.04f, 0.07f, 0.38f)
        oak.addBox(9.0f, 1.67f, 2.0f, 0.08f, 1.48f, 0.09f)
        oak.addBox(-9.0f, 0.94f, -32.0f, 5.04f, 0.07f, 0.38f)
        oak.addBox(-9.0f, 1.67f, -32.0f, 0.08f, 1.48f, 0.09f)
        oak.addBox(9.0f, 0.94f, -32.0f, 5.04f, 0.07f, 0.38f)
        oak.addBox(9.0f, 1.67f, -32.0f, 0.08f, 1.48f, 0.09f)
        oak.addBox(-9.0f, hFloor2Y + 0.96f, 2.0f, 5.04f, 0.07f, 0.38f)
        oak.addBox(9.0f, hFloor2Y + 0.96f, 2.0f, 5.04f, 0.07f, 0.38f)
        oak.addBox(-9.0f, hFloor2Y + 0.96f, -32.0f, 5.04f, 0.07f, 0.38f)
        oak.addBox(9.0f, hFloor2Y + 0.96f, -32.0f, 5.04f, 0.07f, 0.38f)

        // Living Room (Left Front)
        addWallSeg(-9.2f, 0.40f, 0.48f, -6.2f, 1.75f, 0.96f, oak)
        oak.addBox(-9.98f, 0.20f, -6.60f, 0.08f, 0.40f, 0.08f)
        oak.addBox(-8.42f, 0.20f, -6.60f, 0.08f, 0.40f, 0.08f)
        oak.addBox(-9.98f, 0.20f, -5.80f, 0.08f, 0.40f, 0.08f)
        oak.addBox(-8.42f, 0.20f, -5.80f, 0.08f, 0.40f, 0.08f)
        addWallSeg(-5.3f, 0f, 0.58f, -13.9f, 2.6f, 0.56f, oak)
        addWallSeg(-14.25f, 0f, 2.25f, -0.5f, 0.58f, 2.0f, oak)

        // Kitchen & Dining (Right Front)
        addWallSeg(9.2f, 0.74f, 0.80f, -2.5f, 2.4f, 1.25f, oak)
        oak.addBox(8.1f, 0.37f, -3.04f, 0.09f, 0.74f, 0.09f)
        oak.addBox(10.3f, 0.37f, -3.04f, 0.09f, 0.74f, 0.09f)
        oak.addBox(8.1f, 0.37f, -1.96f, 0.09f, 0.74f, 0.09f)
        oak.addBox(10.3f, 0.37f, -1.96f, 0.09f, 0.74f, 0.09f)
        addWallSeg(14.25f, 0f, 0.94f, -12.3f, 0.95f, 3.6f, oak)
        addWallSeg(8.8f, 0f, 0.94f, -10.8f, 2.3f, 1.0f, oak)

        // Master Bedroom (Left Rear) & Rear Den (Right Rear)
        addWallSeg(-14.25f, 0f, 1.24f, -25.8f, 0.20f, 2.45f, oak)
        addWallSeg(-14.25f, 0f, 2.25f, -17.2f, 0.72f, 2.0f, oak)
        addWallSeg(9.2f, 0.42f, 0.48f, -24.8f, 1.65f, 0.92f, oak)
        oak.addBox(8.46f, 0.21f, -24.42f, 0.08f, 0.42f, 0.08f)
        oak.addBox(9.94f, 0.21f, -24.42f, 0.08f, 0.42f, 0.08f)
        oak.addBox(8.46f, 0.21f, -25.18f, 0.08f, 0.42f, 0.08f)
        oak.addBox(9.94f, 0.21f, -25.18f, 0.08f, 0.42f, 0.08f)
        addStaticBuilder(oak, matOak)

        // 6. Sofas, Mattresses & Rugs
        val soft = MeshBuilder()
        addWallSeg(-11.4f, 0f, 0.48f, -8.5f, 1.15f, 3.2f, soft)
        addWallSeg(-11.86f, 0.48f, 0.96f, -8.5f, 0.26f, 3.2f, soft)
        addWallSeg(-9.2f, 0f, 0.48f, -10.8f, 2.8f, 1.05f, soft)
        addWallSeg(-9.2f, 0.48f, 0.96f, -11.2f, 2.8f, 0.26f, soft)
        addWallSeg(-12.9f, 0.16f, 0.58f, -25.8f, 2.4f, 2.25f, soft)
        addWallSeg(11.8f, 0f, 0.48f, -24.8f, 1.12f, 2.85f, soft)
        addWallSeg(12.24f, 0.48f, 0.96f, -24.8f, 0.26f, 2.85f, soft)
        addStaticBuilder(soft, matSofa)

        addStatic(MeshBuilder().apply {
            addBox(-9.0f, 0.022f, -6.5f, 4.4f, 0.008f, 3.8f)
            addBox(0f, 0.022f, -15.0f, 2.8f, 0.008f, 22.0f)
            addBox(9.2f, 0.022f, -24.8f, 3.6f, 0.008f, 3.6f)
        }.build(), matRug, castsShadow = false)

        val whiteParts = MeshBuilder()
        whiteParts.addBox(14.25f, 0.96f, -12.3f, 1.0f, 0.06f, 3.68f)
        whiteParts.addBox(8.8f, 0.96f, -10.8f, 2.38f, 0.06f, 1.08f)
        whiteParts.addBox(-13.7f, 0.66f, -25.2f, 0.48f, 0.15f, 0.78f)
        whiteParts.addBox(-13.7f, 0.66f, -26.4f, 0.48f, 0.15f, 0.78f)
        addStaticBuilder(whiteParts, matWhite)

        // 7. Tactical Crates, Exterior Steel Staircase, Balcony Railings & 2nd Floor Cover
        val metalAppliances = MeshBuilder()
        addWallSeg(14.2f, 0f, 2.15f, -13.6f, 0.95f, 1.05f, metalAppliances) // Fridge
        addWallSeg(14.2f, 0f, 1.75f, -16.8f, 0.85f, 1.10f, metalAppliances) // Safe

        // Front courtyard tactical steel cover crates (climbable tops!)
        addWallSeg(-2.8f, 0f, 1.12f, 9.2f, 1.65f, 0.92f, metalAppliances)
        walkSurfaces.add(WalkSurface(-3.625f, -1.975f, 8.74f, 9.66f, 1.12f, 1.12f))
        addWallSeg(10.5f, 0f, 1.25f, 7.2f, 1.85f, 1.05f, metalAppliances)
        walkSurfaces.add(WalkSurface(9.575f, 11.425f, 6.675f, 7.725f, 1.25f, 1.25f))
        addWallSeg(-10.5f, 0f, 1.25f, 7.2f, 1.85f, 1.05f, metalAppliances)
        walkSurfaces.add(WalkSurface(-11.425f, -9.575f, 6.675f, 7.725f, 1.25f, 1.25f))

        // Left & Right Outdoor Flanking Alley Cover Crates (East mid crate shifted clear of exterior stairs)
        addWallSeg(-18.5f, 0f, 1.48f, -1.8f, 2.2f, 1.45f, metalAppliances)
        addWallSeg(-18.5f, 0f, 1.55f, -15.8f, 2.3f, 1.55f, metalAppliances)
        addWallSeg(-18.2f, 0f, 1.45f, -29.5f, 2.1f, 1.45f, metalAppliances)
        addWallSeg(18.5f, 0f, 1.48f, -1.8f, 2.2f, 1.45f, metalAppliances)
        addWallSeg(19.6f, 0f, 1.55f, -16.8f, 2.0f, 1.55f, metalAppliances)
        addWallSeg(18.2f, 0f, 1.45f, -29.5f, 2.1f, 1.45f, metalAppliances)

        // East Exterior Tactical Steel Staircase (X in [15.20, 17.45], Z: -19.0 -> -11.2, Y: 0.0 -> 3.80)
        for (i in 0 until stairSteps) {
            val z0 = -19.0f + (i.toFloat() / stairSteps) * 7.8f
            val z1 = -19.0f + ((i + 1).toFloat() / stairSteps) * 7.8f
            val topY = ((i + 1).toFloat() / stairSteps) * hFloor2Y
            metalAppliances.addBox(16.325f, topY - 0.09f, (z0 + z1) * 0.5f, 2.20f, 0.18f, 0.50f)
        }
        walkSurfaces.add(WalkSurface(15.20f, 17.45f, -19.0f, -11.2f, yAtMinZ = 0f, yAtMaxZ = hFloor2Y))
        // Exterior landing rail + stairwell guardrails + front balcony parapet
        addWallSeg(17.50f, hFloor2Y, hFloor2Y + 0.98f, -9.5f, 0.14f, 3.4f, metalAppliances)
        addWallSeg(16.325f, hFloor2Y, hFloor2Y + 0.98f, -7.85f, 2.4f, 0.14f, metalAppliances)
        addWallSeg(-2.20f, hFloor2Y, hFloor2Y + 0.98f, -11.8f, 2.24f, 0.14f, metalAppliances) // South stairwell edge
        addWallSeg(-3.32f, hFloor2Y, hFloor2Y + 0.98f, -15.8f, 0.12f, 8.0f, metalAppliances)  // West stairwell edge
        addWallSeg(-1.08f, hFloor2Y, hFloor2Y + 0.98f, -15.8f, 0.12f, 8.0f, metalAppliances)  // East stairwell edge
        addWallSeg(0f, hFloor2Y, hFloor2Y + 0.98f, 4.56f, 9.6f, 0.18f, metalAppliances)       // Front balcony parapet
        addWallSeg(-4.72f, hFloor2Y, hFloor2Y + 0.98f, 3.3f, 0.18f, 2.65f, metalAppliances)
        addWallSeg(4.72f, hFloor2Y, hFloor2Y + 0.98f, 3.3f, 0.18f, 2.65f, metalAppliances)

        // Rear Courtyard Cargo Crates & Interior Hallway Barriers (shifted clear of stairs)
        addWallSeg(-11.5f, 0f, 1.55f, -40.5f, 2.4f, 1.45f, metalAppliances)
        addWallSeg(11.5f, 0f, 1.55f, -40.5f, 2.4f, 1.45f, metalAppliances)
        addWallSeg(1.55f, 0f, 1.12f, -12.8f, 1.25f, 0.72f, metalAppliances)
        addWallSeg(1.45f, 0f, 1.12f, -24.5f, 1.25f, 0.72f, metalAppliances)

        // 2nd Floor Interior Tactical Steel Crates
        addWallSeg(-8.5f, hFloor2Y, hFloor2Y + 1.12f, -10.5f, 1.75f, 0.95f, metalAppliances)
        addWallSeg(8.5f, hFloor2Y, hFloor2Y + 1.12f, -10.5f, 1.75f, 0.95f, metalAppliances)
        addWallSeg(0.4f, hFloor2Y, hFloor2Y + 1.12f, -23.5f, 1.65f, 0.85f, metalAppliances)
        addWallSeg(-8.5f, hFloor2Y, hFloor2Y + 1.12f, -24.5f, 1.75f, 0.95f, metalAppliances)
        addWallSeg(8.5f, hFloor2Y, hFloor2Y + 1.12f, -24.5f, 1.75f, 0.95f, metalAppliances)
        addStaticBuilder(metalAppliances, matMetal)

        addStatic(MeshBuilder().apply {
            addBox(-5.3f, 1.55f, -14.28f, 2.1f, 1.15f, 0.06f)
        }.build(), matDarkGlass, castsShadow = false)

        addStatic(MeshBuilder().apply {
            addBox(-6.2f, 1.28f, 7.6f, 2.6f, 0.28f, 0.36f)
            addBox(6.2f, 1.28f, 7.6f, 2.6f, 0.28f, 0.36f)
        }.build(), matPlanter, castsShadow = false)

        // Ground-floor + 2nd-floor overhead ceiling lights
        lightFixtures.add(floatArrayOf(0f, hWall - 0.02f, -5.5f, 1.6f, 0.65f))
        lightFixtures.add(floatArrayOf(0f, hWall - 0.02f, -18.5f, 1.6f, 0.65f))
        lightFixtures.add(floatArrayOf(0f, hWall - 0.02f, -28.0f, 1.6f, 0.65f))
        lightFixtures.add(floatArrayOf(-9.2f, hWall - 0.02f, -6.5f, 1.8f, 1.0f))
        lightFixtures.add(floatArrayOf(9.2f, hWall - 0.02f, -6.5f, 1.8f, 1.0f))
        lightFixtures.add(floatArrayOf(-9.2f, hWall - 0.02f, -23.5f, 1.8f, 1.0f))
        lightFixtures.add(floatArrayOf(9.2f, hWall - 0.02f, -23.5f, 1.8f, 1.0f))

        lightFixtures.add(floatArrayOf(0f, hRoofBase - 0.02f, -5.5f, 1.6f, 0.65f))
        lightFixtures.add(floatArrayOf(0f, hRoofBase - 0.02f, -21.5f, 1.6f, 0.65f))
        lightFixtures.add(floatArrayOf(-9.2f, hRoofBase - 0.02f, -6.5f, 1.8f, 1.0f))
        lightFixtures.add(floatArrayOf(9.2f, hRoofBase - 0.02f, -6.5f, 1.8f, 1.0f))
        lightFixtures.add(floatArrayOf(-9.2f, hRoofBase - 0.02f, -23.5f, 1.8f, 1.0f))
        lightFixtures.add(floatArrayOf(9.2f, hRoofBase - 0.02f, -23.5f, 1.8f, 1.0f))

        // --- Articulated 3D Human Tactical Combatant Meshes (Separate Thigh + Knee/Shin + Boot) ---
        val matEnemyJacket = MaterialDef(0.92f, 0.90f, 0.86f, metallic = 0.04f, roughness = 0.82f, textureId = tex.camoSleeve, bumpStrength = 0.30f)
        val matEnemyVest = MaterialDef(0.24f, 0.27f, 0.30f, metallic = 0.14f, roughness = 0.68f, textureId = tex.fabricSlate, bumpStrength = 0.34f)
        val matEnemySkin = MaterialDef(0.76f, 0.58f, 0.46f, metallic = 0.0f, roughness = 0.65f)
        val matEnemyPants = MaterialDef(0.18f, 0.20f, 0.22f, metallic = 0.02f, roughness = 0.86f, textureId = tex.fabricSlate, bumpStrength = 0.24f)
        val matEnemyGun = MaterialDef(0.14f, 0.15f, 0.18f, metallic = 0.88f, roughness = 0.30f, textureId = tex.gunmetal, bumpStrength = 0.24f)

        enemyTorsoMesh = MeshPart(MeshBuilder().apply {
            addBox(0f, 1.16f, 0f, 0.42f, 0.56f, 0.24f)
            addBox(0f, 1.44f, 0f, 0.14f, 0.12f, 0.12f)
        }.build(), matEnemyJacket)

        val matRemoteVest = MaterialDef(0.18f, 0.48f, 0.88f, metallic = 0.18f, roughness = 0.56f, textureId = tex.fabricSlate, bumpStrength = 0.34f)

        enemyVestMesh = MeshPart(MeshBuilder().apply {
            addBox(0f, 1.19f, 0f, 0.44f, 0.42f, 0.26f)
            addBox(0f, 0.92f, 0f, 0.43f, 0.09f, 0.26f)
        }.build(), matEnemyVest)
        remoteVestMesh = MeshPart(enemyVestMesh.mesh, matRemoteVest)

        enemyHeadMesh = MeshPart(MeshBuilder().apply {
            addSphere(0f, 1.60f, 0f, 0.122f, 0.142f, 0.128f, rings = 12, sectors = 16)
        }.build(), matEnemySkin)

        enemyCapMesh = MeshPart(MeshBuilder().apply {
            addSphere(0f, 1.655f, -0.01f, 0.128f, 0.088f, 0.132f, rings = 8, sectors = 14)
            addBox(0f, 1.64f, 0.12f, 0.20f, 0.022f, 0.10f)
            addBox(0f, 1.605f, 0.118f, 0.19f, 0.036f, 0.03f)
        }.build(), matEnemyVest)
        remoteCapMesh = MeshPart(enemyCapMesh.mesh, matRemoteVest)

        // Articulated Thigh (origin at hip joint Y=0, knee pivot at Y=-0.44m)
        enemyThighMesh = MeshPart(MeshBuilder().apply {
            addBox(0f, -0.22f, 0f, 0.162f, 0.44f, 0.182f)
            addBox(0f, -0.41f, 0.085f, 0.128f, 0.105f, 0.040f) // tactical knee pad
        }.build(), matEnemyPants)

        // Articulated Shin & Boot (origin at knee joint Y=0, boot sole at Y=-0.44m)
        enemyShinMesh = MeshPart(MeshBuilder().apply {
            addBox(0f, -0.19f, 0f, 0.132f, 0.38f, 0.148f)
            addBox(0f, -0.39f, 0.048f, 0.142f, 0.10f, 0.24f)
        }.build(), matEnemyPants)

        // Arms built around shoulder pivot at Y = 1.38m
        enemyArmLMesh = MeshPart(MeshBuilder().apply {
            addBox(0f, -0.14f, 0.04f, 0.11f, 0.28f, 0.12f)
            addBoxRotatedX(0.06f, -0.26f, 0.18f, 0.095f, 0.10f, 0.28f, -0.35f)
        }.build(), matEnemyJacket)

        enemyArmRMesh = MeshPart(MeshBuilder().apply {
            addBox(0f, -0.14f, 0.04f, 0.11f, 0.28f, 0.12f)
            addBoxRotatedX(-0.04f, -0.25f, 0.18f, 0.095f, 0.10f, 0.28f, -0.30f)
        }.build(), matEnemyJacket)

        enemyRifleMesh = MeshPart(MeshBuilder().apply {
            addBox(0f, 0f, 0.26f, 0.045f, 0.068f, 0.42f)
            addBox(0f, -0.09f, 0.28f, 0.028f, 0.14f, 0.052f)
            addCylinderZ(0f, 0.012f, 0.46f, 0.72f, 0.012f, 0.012f, segments = 8)
            addBox(0f, -0.01f, -0.02f, 0.036f, 0.09f, 0.20f)
        }.build(), matEnemyGun)

        drumMesh = MeshPart(
            MeshBuilder().apply {
                addCylinderY(0f, 0f, 1.04f, 0f, 0.34f, 0.34f, segments = 20)
            }.build(),
            MaterialDef(0.96f, 0.94f, 0.94f, metallic = 0.48f, roughness = 0.46f, textureId = tex.hazardDrum, bumpStrength = 0.38f)
        )

        casingMesh = MeshPart(
            MeshBuilder().apply {
                addCylinderZ(0f, 0f, -0.018f, 0.018f, 0.0046f, 0.0052f, segments = 8)
            }.build(),
            MaterialDef(0.92f, 0.72f, 0.24f, metallic = 0.96f, roughness = 0.18f)
        )

        sparkMesh = MeshPart(
            MeshBuilder().apply {
                addBox(0f, 0f, 0f, 0.022f, 0.022f, 0.095f)
            }.build(),
            MaterialDef(1f, 0.78f, 0.25f, emissive = 3.0f, emissiveR = 1.0f, emissiveG = 0.72f, emissiveB = 0.18f)
        )

        quadMesh = MeshBuilder().apply {
            addCenteredQuadXY(1f, 1f, 0f)
        }.build()

        shadowStaticMesh = shadowBuilder.build()
    }

    fun release() {
        staticParts.forEach { it.release() }
        shadowStaticMesh.release()
        enemyTorsoMesh.release()
        enemyVestMesh.release()
        enemyHeadMesh.release()
        enemyCapMesh.release()
        enemyThighMesh.release()
        enemyShinMesh.release()
        enemyArmLMesh.release()
        enemyArmRMesh.release()
        enemyRifleMesh.release()
        drumMesh.release()
        casingMesh.release()
        sparkMesh.release()
        quadMesh.release()
    }
}
