package com.example.game.gl

import com.example.game.math.AABB

/**
 * Builds an expansive 44m x 64m furnished two-wing tactical compound & walled courtyard with exterior
 * flanking alleys, shipping crates, Jersey cover blocks, interior hallways & rooms,
 * plus articulated 3D human tactical combatants (separate thigh/shin joints for realistic crouching & leaning).
 *
 * Compound footprint: X in [-22.0, +22.0], Z in [-46.0, +18.0].
 * Building footprint: X in [-15.0, +15.0], Z in [-32.0, +2.0], ceiling Y = 3.65m, pitched roof ridge Y = 6.05m.
 * Player spawns on the south courtyard approach at (0, 1.65, 13.5) facing -Z.
 */
class EnvironmentScene(tex: ProceduralTextures) {
    val staticParts = ArrayList<MeshPart>()
    val shadowParts = ArrayList<MeshPart>()
    val shadowStaticMesh: Mesh
    private val shadowBuilder = MeshBuilder()
    val lightFixtures = ArrayList<FloatArray>() // [x, y, z, w, d] ceiling lights
    val colliders = ArrayList<AABB>()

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

        // Main Building Exterior Masonry Walls (X in [-15, 15], Z in [-32, 2], height 3.65m)
        val hWall = 3.65f
        val extT = 0.32f
        // Front Facade (Z = 2.0): Main Door [-1.6, 1.6], Windows [-11.5, -6.5] & [6.5, 11.5]
        addWallSeg(-13.25f, 0f, hWall, 2.0f, 3.5f, extT, extBrick)
        addWallSeg(-9.0f, 0f, 0.92f, 2.0f, 5.0f, extT, extBrick)
        addWallSeg(-9.0f, 2.42f, hWall, 2.0f, 5.0f, extT, extBrick)
        addWallSeg(-4.05f, 0f, hWall, 2.0f, 4.9f, extT, extBrick)
        addWallSeg(0f, 2.65f, hWall, 2.0f, 3.2f, extT, extBrick)
        addWallSeg(4.05f, 0f, hWall, 2.0f, 4.9f, extT, extBrick)
        addWallSeg(9.0f, 0f, 0.92f, 2.0f, 5.0f, extT, extBrick)
        addWallSeg(9.0f, 2.42f, hWall, 2.0f, 5.0f, extT, extBrick)
        addWallSeg(13.25f, 0f, hWall, 2.0f, 3.5f, extT, extBrick)

        // Rear Facade (Z = -32.0): Rear Door [-1.6, 1.6], Windows [-11.5, -6.5] & [6.5, 11.5]
        addWallSeg(-13.25f, 0f, hWall, -32.0f, 3.5f, extT, extBrick)
        addWallSeg(-9.0f, 0f, 0.92f, -32.0f, 5.0f, extT, extBrick)
        addWallSeg(-9.0f, 2.42f, hWall, -32.0f, 5.0f, extT, extBrick)
        addWallSeg(-4.05f, 0f, hWall, -32.0f, 4.9f, extT, extBrick)
        addWallSeg(0f, 2.65f, hWall, -32.0f, 3.2f, extT, extBrick)
        addWallSeg(4.05f, 0f, hWall, -32.0f, 4.9f, extT, extBrick)
        addWallSeg(9.0f, 0f, 0.92f, -32.0f, 5.0f, extT, extBrick)
        addWallSeg(9.0f, 2.42f, hWall, -32.0f, 5.0f, extT, extBrick)
        addWallSeg(13.25f, 0f, hWall, -32.0f, 3.5f, extT, extBrick)

        // Left Exterior Wall (X = -15.0): Side Breach Door Z in [-10.0, -6.8], Rear Side Window Z in [-24.0, -19.0]
        addWallSeg(-15.0f, 0f, hWall, -2.4f, extT, 8.8f, extBrick)
        addWallSeg(-15.0f, 2.60f, hWall, -8.4f, extT, 3.2f, extBrick) // Side door header
        addWallSeg(-15.0f, 0f, hWall, -14.5f, extT, 9.0f, extBrick)
        addWallSeg(-15.0f, 0f, 0.92f, -21.5f, extT, 5.0f, extBrick)
        addWallSeg(-15.0f, 2.42f, hWall, -21.5f, extT, 5.0f, extBrick)
        addWallSeg(-15.0f, 0f, hWall, -28.0f, extT, 8.0f, extBrick)

        // Right Exterior Wall (X = +15.0): Side Breach Door Z in [-10.0, -6.8], Rear Side Window Z in [-24.0, -19.0]
        addWallSeg(15.0f, 0f, hWall, -2.4f, extT, 8.8f, extBrick)
        addWallSeg(15.0f, 2.60f, hWall, -8.4f, extT, 3.2f, extBrick)
        addWallSeg(15.0f, 0f, hWall, -14.5f, extT, 9.0f, extBrick)
        addWallSeg(15.0f, 0f, 0.92f, -21.5f, extT, 5.0f, extBrick)
        addWallSeg(15.0f, 2.42f, hWall, -21.5f, extT, 5.0f, extBrick)
        addWallSeg(15.0f, 0f, hWall, -28.0f, extT, 8.0f, extBrick)

        // Brick chimney
        addWallSeg(-10.5f, 3.65f, 6.6f, -14.5f, 1.35f, 1.35f, extBrick, addCol = false)
        addStaticBuilder(extBrick, matBrick)

        // 3. Interior Architectural Partitions (Wide 6.8m Grand Corridor & 4 Large Wing Rooms)
        val intWalls = MeshBuilder()
        val intT = 0.26f
        // Left & Right corridor walls (X = ±3.4) with wide archways Z in [-8.5, -5.0] and [-23.5, -20.0]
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

        // Cross walls at Z = -14.5 with 3.3m doorways at [-10.5, -7.2] and [7.2, 10.5]
        addWallSeg(-12.75f, 0f, hWall, -14.5f, 4.5f, intT, intWalls)
        addWallSeg(-8.85f, 2.62f, hWall, -14.5f, 3.3f, intT, intWalls)
        addWallSeg(-5.3f, 0f, hWall, -14.5f, 3.8f, intT, intWalls)

        addWallSeg(5.3f, 0f, hWall, -14.5f, 3.8f, intT, intWalls)
        addWallSeg(8.85f, 2.62f, hWall, -14.5f, 3.3f, intT, intWalls)
        addWallSeg(12.75f, 0f, hWall, -14.5f, 4.5f, intT, intWalls)
        addStaticBuilder(intWalls, matWallInt)

        // Interior flat ceiling + Gables (visual only so sunlit shafts stream through windows & doors)
        addStatic(MeshBuilder().apply {
            addQuad(-15.0f, hWall, -32.0f, 15.0f, hWall, -32.0f, 15.0f, hWall, 2.0f, -15.0f, hWall, 2.0f, 0f, -1f, 0f, 6f, 7f)
            addBox(0f, 4.22f, 2.0f, 21.0f, 1.15f, 0.30f)
            addBox(0f, 5.20f, 2.0f, 11.0f, 0.90f, 0.30f)
            addBox(0f, 4.22f, -32.0f, 21.0f, 1.15f, 0.30f)
            addBox(0f, 5.20f, -32.0f, 11.0f, 0.90f, 0.30f)
        }.build(), matCeiling, castsShadow = false)

        // 4. Pitched Slate Roof & Portico Canopies
        addStatic(MeshBuilder().apply {
            addQuad(-15.8f, 3.52f, 2.8f, 0f, 6.05f, 2.8f, 0f, 6.05f, -32.8f, -15.8f, 3.52f, -32.8f, -0.17f, 0.985f, 0f, 7f, 11f)
            addQuad(0f, 6.05f, 2.8f, 15.8f, 3.52f, 2.8f, 15.8f, 3.52f, -32.8f, 0f, 6.05f, -32.8f, 0.17f, 0.985f, 0f, 7f, 11f)
            addQuad(-4.6f, 3.20f, 4.75f, 4.6f, 3.20f, 4.75f, 4.6f, 3.85f, 2.0f, -4.6f, 3.85f, 2.0f, 0f, 0.96f, 0.25f, 3.5f, 1.5f)
            addQuad(-4.4f, 3.85f, -32.0f, 4.4f, 3.85f, -32.0f, 4.4f, 3.20f, -34.7f, -4.4f, 3.20f, -34.7f, 0f, 0.96f, -0.25f, 3.5f, 1.5f)
        }.build(), matRoof, castsShadow = false)

        // 5. Oak Doors, Window Mullions, Porch Columns & Furnished Rooms
        val oak = MeshBuilder()
        addWallSeg(-3.8f, 0f, 3.22f, 4.45f, 0.24f, 0.24f, oak)
        addWallSeg(3.8f, 0f, 3.22f, 4.45f, 0.24f, 0.24f, oak)
        addWallSeg(-3.6f, 0f, 3.22f, -34.45f, 0.22f, 0.22f, oak)
        addWallSeg(3.6f, 0f, 3.22f, -34.45f, 0.22f, 0.22f, oak)
        addWallSeg(-1.58f, 0f, 2.55f, 1.25f, 0.09f, 1.30f, oak)
        addWallSeg(1.58f, 0f, 2.55f, 1.25f, 0.09f, 1.30f, oak)

        // Window Sills & Mullions
        oak.addBox(-9.0f, 0.94f, 2.0f, 5.04f, 0.07f, 0.38f)
        oak.addBox(-9.0f, 1.67f, 2.0f, 0.08f, 1.48f, 0.09f)
        oak.addBox(9.0f, 0.94f, 2.0f, 5.04f, 0.07f, 0.38f)
        oak.addBox(9.0f, 1.67f, 2.0f, 0.08f, 1.48f, 0.09f)
        oak.addBox(-9.0f, 0.94f, -32.0f, 5.04f, 0.07f, 0.38f)
        oak.addBox(-9.0f, 1.67f, -32.0f, 0.08f, 1.48f, 0.09f)
        oak.addBox(9.0f, 0.94f, -32.0f, 5.04f, 0.07f, 0.38f)
        oak.addBox(9.0f, 1.67f, -32.0f, 0.08f, 1.48f, 0.09f)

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

        // 7. Tactical Outdoor Shipping Crates, Corridor Concrete Cover & Appliances
        val metalAppliances = MeshBuilder()
        addWallSeg(14.2f, 0f, 2.15f, -13.6f, 0.95f, 1.05f, metalAppliances) // Fridge
        addWallSeg(14.2f, 0f, 1.75f, -16.8f, 0.85f, 1.10f, metalAppliances) // Safe
        // Front courtyard tactical steel cover crates (cover for player & outdoor skirmishes)
        addWallSeg(-2.8f, 0f, 1.12f, 9.2f, 1.65f, 0.92f, metalAppliances)
        addWallSeg(10.5f, 0f, 1.25f, 7.2f, 1.85f, 1.05f, metalAppliances)
        addWallSeg(-10.5f, 0f, 1.25f, 7.2f, 1.85f, 1.05f, metalAppliances)
        // Left & Right Outdoor Flanking Alley Cover Crates
        addWallSeg(-18.5f, 0f, 1.48f, -1.8f, 2.2f, 1.45f, metalAppliances)
        addWallSeg(-18.5f, 0f, 1.55f, -15.8f, 2.3f, 1.55f, metalAppliances)
        addWallSeg(-18.2f, 0f, 1.45f, -29.5f, 2.1f, 1.45f, metalAppliances)
        addWallSeg(18.5f, 0f, 1.48f, -1.8f, 2.2f, 1.45f, metalAppliances)
        addWallSeg(18.5f, 0f, 1.55f, -15.8f, 2.3f, 1.55f, metalAppliances)
        addWallSeg(18.2f, 0f, 1.45f, -29.5f, 2.1f, 1.45f, metalAppliances)
        // Rear Courtyard Cargo Crates & Interior Hallway Tactical Barriers
        addWallSeg(-11.5f, 0f, 1.55f, -40.5f, 2.4f, 1.45f, metalAppliances)
        addWallSeg(11.5f, 0f, 1.55f, -40.5f, 2.4f, 1.45f, metalAppliances)
        addWallSeg(-1.45f, 0f, 1.12f, -13.5f, 1.25f, 0.72f, metalAppliances)
        addWallSeg(1.45f, 0f, 1.12f, -24.5f, 1.25f, 0.72f, metalAppliances)
        addStaticBuilder(metalAppliances, matMetal)

        addStatic(MeshBuilder().apply {
            addBox(-5.3f, 1.55f, -14.28f, 2.1f, 1.15f, 0.06f)
        }.build(), matDarkGlass, castsShadow = false)

        addStatic(MeshBuilder().apply {
            addBox(-6.2f, 1.28f, 7.6f, 2.6f, 0.28f, 0.36f)
            addBox(6.2f, 1.28f, 7.6f, 2.6f, 0.28f, 0.36f)
        }.build(), matPlanter, castsShadow = false)

        lightFixtures.add(floatArrayOf(0f, hWall - 0.02f, -5.5f, 1.6f, 0.65f))
        lightFixtures.add(floatArrayOf(0f, hWall - 0.02f, -18.5f, 1.6f, 0.65f))
        lightFixtures.add(floatArrayOf(0f, hWall - 0.02f, -28.0f, 1.6f, 0.65f))
        lightFixtures.add(floatArrayOf(-9.2f, hWall - 0.02f, -6.5f, 1.8f, 1.0f))
        lightFixtures.add(floatArrayOf(9.2f, hWall - 0.02f, -6.5f, 1.8f, 1.0f))
        lightFixtures.add(floatArrayOf(-9.2f, hWall - 0.02f, -23.5f, 1.8f, 1.0f))
        lightFixtures.add(floatArrayOf(9.2f, hWall - 0.02f, -23.5f, 1.8f, 1.0f))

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
