package com.example.game.gl

import com.example.game.math.AABB

/**
 * Builds a realistic furnished two-wing residential house & walled courtyard,
 * plus articulated 3D human tactical combatants, interactive doors/windows,
 * hazard canisters, shell casings, and VFX meshes.
 *
 * House footprint: X in [-9.6, 9.6], Z in [-21.0, 1.0], ceiling Y = 3.45m, pitched roof ridge Y = 5.45m.
 * Player spawns on the front courtyard approach at (0, 1.65, 6.2) facing the front doorway (-Z).
 */
class EnvironmentScene(tex: ProceduralTextures) {
    val staticParts = ArrayList<MeshPart>()
    val shadowParts = ArrayList<MeshPart>() // Walls, pillars & furniture (excludes flat roof cap so rooms get sunlit rays + shadows!)
    val shadowStaticMesh: Mesh
    private val shadowBuilder = MeshBuilder()
    val lightFixtures = ArrayList<FloatArray>() // [x, y, z, w, d] ceiling lights
    val colliders = ArrayList<AABB>()

    // Articulated human combatant meshes (pivoted per limb in renderer for natural stride & 1-shot ragdoll collapse)
    val enemyTorsoMesh: MeshPart
    val enemyVestMesh: MeshPart
    val enemyHeadMesh: MeshPart
    val enemyCapMesh: MeshPart
    val enemyLegLMesh: MeshPart
    val enemyLegRMesh: MeshPart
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

        // 1. Courtyard stone ground (X: -12..12, Z: -27..9) & house hardwood floor
        addStatic(MeshBuilder().apply {
            addQuad(-12f, 0f, 9f, 12f, 0f, 9f, 12f, 0f, -27f, -12f, 0f, -27f, 0f, 1f, 0f, 8f, 12f)
        }.build(), matYard, castsShadow = false)

        // House oak hardwood floor + raised front veranda & back patio concrete slabs
        addStatic(MeshBuilder().apply {
            addBox(0f, 0.009f, -10f, 19.2f, 0.018f, 22.0f, uvScaleX = 6f, uvScaleY = 7f)
        }.build(), matWoodFloor, castsShadow = false)

        addStatic(MeshBuilder().apply {
            addBox(0f, 0.007f, 2.1f, 7.6f, 0.014f, 2.2f, uvScaleX = 3f, uvScaleY = 1f)
            addBox(0f, 0.007f, -22.1f, 6.4f, 0.014f, 2.2f, uvScaleX = 2.5f, uvScaleY = 1f)
        }.build(), matYard, castsShadow = false)

        // 2. Compound perimeter brick garden walls & porch cover pillars
        val extBrick = MeshBuilder()
        // Outer compound boundary walls (height 2.55m)
        addWallSeg(0f, 0f, 2.55f, 9.0f, 24.4f, 0.40f, extBrick)
        addWallSeg(0f, 0f, 2.55f, -27.0f, 24.4f, 0.40f, extBrick)
        addWallSeg(-12.0f, 0f, 2.55f, -9.0f, 0.40f, 36.4f, extBrick)
        addWallSeg(12.0f, 0f, 2.55f, -9.0f, 0.40f, 36.4f, extBrick)
        // Front yard low brick courtyard cover walls
        addWallSeg(-4.2f, 0f, 1.12f, 4.4f, 2.4f, 0.44f, extBrick)
        addWallSeg(4.2f, 0f, 1.12f, 4.4f, 2.4f, 0.44f, extBrick)

        // House Exterior Masonry Walls (with wide doorways & open glassless tactical windows!)
        val hWall = 3.45f
        val extT = 0.30f
        // Front Facade (Z = 1.0): Main front door X in [-1.35, 1.35], Left window [-7.2, -3.6], Right window [3.6, 7.2]
        addWallSeg(-8.4f, 0f, hWall, 1.0f, 2.4f, extT, extBrick)
        addWallSeg(-5.4f, 0f, 0.92f, 1.0f, 3.6f, extT, extBrick)
        addWallSeg(-5.4f, 2.38f, hWall, 1.0f, 3.6f, extT, extBrick)
        addWallSeg(-2.475f, 0f, hWall, 1.0f, 2.25f, extT, extBrick)
        addWallSeg(0f, 2.52f, hWall, 1.0f, 2.70f, extT, extBrick) // Front door header
        addWallSeg(2.475f, 0f, hWall, 1.0f, 2.25f, extT, extBrick)
        addWallSeg(5.4f, 0f, 0.92f, 1.0f, 3.6f, extT, extBrick)
        addWallSeg(5.4f, 2.38f, hWall, 1.0f, 3.6f, extT, extBrick)
        addWallSeg(8.4f, 0f, hWall, 1.0f, 2.4f, extT, extBrick)

        // Rear Facade (Z = -21.0): Back patio door X in [-1.35, 1.35], Back windows [-7.2, -4.0] & [4.0, 7.2]
        addWallSeg(-8.4f, 0f, hWall, -21.0f, 2.4f, extT, extBrick)
        addWallSeg(-5.6f, 0f, 0.92f, -21.0f, 3.2f, extT, extBrick)
        addWallSeg(-5.6f, 2.38f, hWall, -21.0f, 3.2f, extT, extBrick)
        addWallSeg(-2.675f, 0f, hWall, -21.0f, 2.65f, extT, extBrick)
        addWallSeg(0f, 2.52f, hWall, -21.0f, 2.70f, extT, extBrick) // Back door header
        addWallSeg(2.675f, 0f, hWall, -21.0f, 2.65f, extT, extBrick)
        addWallSeg(5.6f, 0f, 0.92f, -21.0f, 3.2f, extT, extBrick)
        addWallSeg(5.6f, 2.38f, hWall, -21.0f, 3.2f, extT, extBrick)
        addWallSeg(8.4f, 0f, hWall, -21.0f, 2.4f, extT, extBrick)

        // Left Exterior Wall (X = -9.6): Windows at Z in [-6.8, -3.0] and [-17.2, -13.0]
        addWallSeg(-9.6f, 0f, hWall, -1.0f, extT, 4.0f, extBrick)
        addWallSeg(-9.6f, 0f, 0.92f, -4.9f, extT, 3.8f, extBrick)
        addWallSeg(-9.6f, 2.38f, hWall, -4.9f, extT, 3.8f, extBrick)
        addWallSeg(-9.6f, 0f, hWall, -9.9f, extT, 6.2f, extBrick)
        addWallSeg(-9.6f, 0f, 0.92f, -15.1f, extT, 4.2f, extBrick)
        addWallSeg(-9.6f, 2.38f, hWall, -15.1f, extT, 4.2f, extBrick)
        addWallSeg(-9.6f, 0f, hWall, -19.1f, extT, 3.8f, extBrick)

        // Right Exterior Wall (X = +9.6): Windows at Z in [-6.8, -3.0] and [-17.2, -13.0]
        addWallSeg(9.6f, 0f, hWall, -1.0f, extT, 4.0f, extBrick)
        addWallSeg(9.6f, 0f, 0.92f, -4.9f, extT, 3.8f, extBrick)
        addWallSeg(9.6f, 2.38f, hWall, -4.9f, extT, 3.8f, extBrick)
        addWallSeg(9.6f, 0f, hWall, -9.9f, extT, 6.2f, extBrick)
        addWallSeg(9.6f, 0f, 0.92f, -15.1f, extT, 4.2f, extBrick)
        addWallSeg(9.6f, 2.38f, hWall, -15.1f, extT, 4.2f, extBrick)
        addWallSeg(9.6f, 0f, hWall, -19.1f, extT, 3.8f, extBrick)

        // Brick chimney rising above living room roof
        addWallSeg(-6.8f, 3.45f, 6.0f, -9.5f, 1.15f, 1.15f, extBrick, addCol = false)
        addStaticBuilder(extBrick, matBrick)

        // 3. Interior Architectural Drywall Partitions (Foyer, Living Room, Kitchen, Bedroom, Rear Den)
        val intWalls = MeshBuilder()
        val intT = 0.24f
        // Left hallway wall (X = -2.4) with wide archways at Z in [-5.6, -2.6] and [-15.2, -12.2]
        addWallSeg(-2.4f, 0f, hWall, -0.8f, intT, 3.6f, intWalls)
        addWallSeg(-2.4f, 2.48f, hWall, -4.1f, intT, 3.0f, intWalls)
        addWallSeg(-2.4f, 0f, hWall, -8.9f, intT, 6.6f, intWalls)
        addWallSeg(-2.4f, 2.48f, hWall, -13.7f, intT, 3.0f, intWalls)
        addWallSeg(-2.4f, 0f, hWall, -18.1f, intT, 5.8f, intWalls)

        // Right hallway wall (X = +2.4) with wide archways at Z in [-5.6, -2.6] and [-15.2, -12.2]
        addWallSeg(2.4f, 0f, hWall, -0.8f, intT, 3.6f, intWalls)
        addWallSeg(2.4f, 2.48f, hWall, -4.1f, intT, 3.0f, intWalls)
        addWallSeg(2.4f, 0f, hWall, -8.9f, intT, 6.6f, intWalls)
        addWallSeg(2.4f, 2.48f, hWall, -13.7f, intT, 3.0f, intWalls)
        addWallSeg(2.4f, 0f, hWall, -18.1f, intT, 5.8f, intWalls)

        // Cross walls at Z = -9.5 separating Front Rooms from Back Rooms (2.6m wide doors!)
        addWallSeg(-8.4f, 0f, hWall, -9.5f, 2.4f, intT, intWalls)
        addWallSeg(-5.9f, 2.48f, hWall, -9.5f, 2.6f, intT, intWalls)
        addWallSeg(-3.5f, 0f, hWall, -9.5f, 2.2f, intT, intWalls)

        addWallSeg(3.5f, 0f, hWall, -9.5f, 2.2f, intT, intWalls)
        addWallSeg(5.9f, 2.48f, hWall, -9.5f, 2.6f, intT, intWalls)
        addWallSeg(8.4f, 0f, hWall, -9.5f, 2.4f, intT, intWalls)

        // Front/Rear gable wall infills under the pitched roof (non-shadow so interior gets natural daylight!)
        addStaticBuilder(intWalls, matWallInt)

        // Interior flat ceiling + Gables (rendered visually, excluded from directional sun shadow pass so interior rooms stay well-lit!)
        addStatic(MeshBuilder().apply {
            addQuad(-9.6f, hWall, -21.0f, 9.6f, hWall, -21.0f, 9.6f, hWall, 1.0f, -9.6f, hWall, 1.0f, 0f, -1f, 0f, 4f, 5f)
            // Front gable wall band + portico ceiling
            addBox(0f, 3.92f, 1.0f, 14.0f, 0.94f, 0.28f)
            addBox(0f, 4.78f, 1.0f, 7.6f, 0.80f, 0.28f)
            addBox(0f, 3.92f, -21.0f, 14.0f, 0.94f, 0.28f)
            addBox(0f, 4.78f, -21.0f, 7.6f, 0.80f, 0.28f)
        }.build(), matCeiling, castsShadow = false)

        // 4. Pitched Tiled Slate Roof + Portico Overhang + Window & Door Frames
        addStatic(MeshBuilder().apply {
            // Main sloped roof left & right wings (eaves at X=±10.3, Y=3.32 to ridge X=0, Y=5.55)
            addQuad(-10.3f, 3.32f, 1.7f, 0f, 5.55f, 1.7f, 0f, 5.55f, -21.7f, -10.3f, 3.32f, -21.7f, -0.21f, 0.97f, 0f, 5f, 8f)
            addQuad(0f, 5.55f, 1.7f, 10.3f, 3.32f, 1.7f, 10.3f, 3.32f, -21.7f, 0f, 5.55f, -21.7f, 0.21f, 0.97f, 0f, 5f, 8f)
            // Front entrance porch canopy roof
            addQuad(-3.8f, 3.05f, 3.25f, 3.8f, 3.05f, 3.25f, 3.8f, 3.65f, 1.0f, -3.8f, 3.65f, 1.0f, 0f, 0.96f, 0.26f, 3f, 1.5f)
            // Back patio canopy roof
            addQuad(-3.4f, 3.65f, -21.0f, 3.4f, 3.65f, -21.0f, 3.4f, 3.05f, -23.1f, -3.4f, 3.05f, -23.1f, 0f, 0.96f, -0.26f, 3f, 1.5f)
        }.build(), matRoof, castsShadow = false)

        // 5. Realistic Oak Wood Doors, Window Mullions, Porch Columns & Interior Furniture
        val oak = MeshBuilder()
        // Porch columns + back patio columns
        addWallSeg(-3.2f, 0f, 3.08f, 2.95f, 0.22f, 0.22f, oak)
        addWallSeg(3.2f, 0f, 3.08f, 2.95f, 0.22f, 0.22f, oak)
        addWallSeg(-2.9f, 0f, 3.08f, -22.85f, 0.20f, 0.20f, oak)
        addWallSeg(2.9f, 0f, 3.08f, -22.85f, 0.20f, 0.20f, oak)

        // Open hardwood front doors angled cleanly inside foyer edges (clear 2.4m entry path!)
        addWallSeg(-1.32f, 0f, 2.42f, 0.35f, 0.08f, 1.15f, oak)
        addWallSeg(1.32f, 0f, 2.42f, 0.35f, 0.08f, 1.15f, oak)

        // Front & Back Window Sills + Center Mullion Bars (sills visual only, walls already hold colliders)
        oak.addBox(-5.4f, 0.94f, 1.0f, 3.64f, 0.07f, 0.36f)
        oak.addBox(-5.4f, 1.65f, 1.0f, 0.07f, 1.44f, 0.08f)
        oak.addBox(5.4f, 0.94f, 1.0f, 3.64f, 0.07f, 0.36f)
        oak.addBox(5.4f, 1.65f, 1.0f, 0.07f, 1.44f, 0.08f)
        oak.addBox(-5.6f, 0.94f, -21.0f, 3.24f, 0.07f, 0.36f)
        oak.addBox(-5.6f, 1.65f, -21.0f, 0.07f, 1.44f, 0.08f)
        oak.addBox(5.6f, 0.94f, -21.0f, 3.24f, 0.07f, 0.36f)
        oak.addBox(5.6f, 1.65f, -21.0f, 0.07f, 1.44f, 0.08f)

        // --- Living Room Furniture (Left Front: X -9.6..-2.4, Z -9.5..1.0) ---
        // Coffee Table
        addWallSeg(-6.0f, 0.38f, 0.45f, -4.4f, 1.35f, 0.80f, oak)
        oak.addBox(-6.60f, 0.19f, -4.74f, 0.07f, 0.38f, 0.07f)
        oak.addBox(-5.40f, 0.19f, -4.74f, 0.07f, 0.38f, 0.07f)
        oak.addBox(-6.60f, 0.19f, -4.06f, 0.07f, 0.38f, 0.07f)
        oak.addBox(-5.40f, 0.19f, -4.06f, 0.07f, 0.38f, 0.07f)
        // TV Credenza against cross wall (Z = -8.95)
        addWallSeg(-6.0f, 0f, 0.54f, -8.95f, 2.2f, 0.52f, oak)
        // Tall Wooden Bookshelf near front-left corner
        addWallSeg(-8.95f, 0f, 2.15f, -0.7f, 0.52f, 1.55f, oak)

        // --- Kitchen & Dining Furniture (Right Front: X 2.4..9.6, Z -9.5..1.0) ---
        // Dining Table + 4 chairs (X=5.8, Z=-1.4)
        addWallSeg(5.8f, 0.72f, 0.78f, -1.4f, 1.85f, 1.05f, oak)
        oak.addBox(4.96f, 0.36f, -1.86f, 0.08f, 0.72f, 0.08f)
        oak.addBox(6.64f, 0.36f, -1.86f, 0.08f, 0.72f, 0.08f)
        oak.addBox(4.96f, 0.36f, -0.94f, 0.08f, 0.72f, 0.08f)
        oak.addBox(6.64f, 0.36f, -0.94f, 0.08f, 0.72f, 0.08f)
        addWallSeg(5.8f, 0f, 0.90f, -2.30f, 1.25f, 0.42f, oak) // dining bench/chairs
        // Kitchen Counter Cabinets along right wall (X=8.95, Z=-4.8) & Kitchen Island (X=5.6, Z=-5.4)
        addWallSeg(8.95f, 0f, 0.92f, -4.8f, 0.85f, 4.4f, oak)
        addWallSeg(8.95f, 2.05f, 2.95f, -4.8f, 0.48f, 3.6f, oak, addCol = false) // upper cabinets
        addWallSeg(5.6f, 0f, 0.92f, -5.4f, 1.95f, 0.90f, oak)

        // --- Master Bedroom Furniture (Left Back: X -9.6..-2.4, Z -21.0..-9.5) ---
        // Bed frame & oak headboard
        addWallSeg(-8.95f, 0f, 1.18f, -16.2f, 0.16f, 2.10f, oak)
        // Wardrobe closet + Study desk
        addWallSeg(-8.95f, 0f, 2.20f, -11.4f, 0.65f, 1.65f, oak)
        addWallSeg(-3.9f, 0f, 0.76f, -19.2f, 1.45f, 0.72f, oak)

        // --- Rear Den Furniture (Right Back: X 2.4..9.6, Z -21.0..-9.5) ---
        addWallSeg(5.8f, 0.40f, 0.46f, -15.6f, 1.25f, 0.76f, oak)
        oak.addBox(5.25f, 0.20f, -15.26f, 0.07f, 0.40f, 0.07f)
        oak.addBox(6.35f, 0.20f, -15.26f, 0.07f, 0.40f, 0.07f)
        oak.addBox(5.25f, 0.20f, -15.94f, 0.07f, 0.40f, 0.07f)
        oak.addBox(6.35f, 0.20f, -15.94f, 0.07f, 0.40f, 0.07f)

        // Foyer console table
        addWallSeg(-1.95f, 0f, 0.82f, -1.1f, 0.44f, 1.25f, oak)
        addStaticBuilder(oak, matOak)

        // 6. Upholstered Sofas, Bed Mattress, Blankets, Pillows & Rugs
        val soft = MeshBuilder()
        // Living Room L-Sofa (seat + backrests + arms)
        addWallSeg(-7.4f, 0f, 0.46f, -6.2f, 1.05f, 2.45f, soft)
        addWallSeg(-7.82f, 0.46f, 0.92f, -6.2f, 0.24f, 2.45f, soft)
        addWallSeg(-6.0f, 0f, 0.46f, -7.25f, 2.0f, 0.95f, soft)
        addWallSeg(-6.0f, 0.46f, 0.92f, -7.62f, 2.0f, 0.24f, soft)
        // Bedroom Bed Mattress + Blanket
        addWallSeg(-7.75f, 0.16f, 0.56f, -16.2f, 2.15f, 1.92f, soft)
        // Rear Den Lounge Sofa
        addWallSeg(7.85f, 0f, 0.48f, -15.6f, 1.02f, 2.35f, soft)
        addWallSeg(8.26f, 0.48f, 0.94f, -15.6f, 0.24f, 2.35f, soft)
        addStaticBuilder(soft, matSofa)

        // Area Rugs (warm accent under Living Room & Rear Den)
        addStatic(MeshBuilder().apply {
            addBox(-5.8f, 0.022f, -4.8f, 3.2f, 0.008f, 2.8f)
            addBox(0f, 0.022f, -8.5f, 1.9f, 0.008f, 14.0f) // Hallway runner carpet!
            addBox(5.8f, 0.022f, -15.6f, 2.6f, 0.008f, 2.8f)
        }.build(), matRug, castsShadow = false)

        // White Quartz Kitchen Countertops, Fridge Door, & Bed Pillows
        val whiteParts = MeshBuilder()
        whiteParts.addBox(8.95f, 0.94f, -4.8f, 0.90f, 0.06f, 4.46f)
        whiteParts.addBox(5.6f, 0.94f, -5.4f, 2.02f, 0.06f, 0.96f)
        whiteParts.addBox(-8.45f, 0.64f, -15.72f, 0.42f, 0.14f, 0.68f) // Pillow 1
        whiteParts.addBox(-8.45f, 0.64f, -16.68f, 0.42f, 0.14f, 0.68f) // Pillow 2
        addStaticBuilder(whiteParts, matWhite)

        // Dark Electronics & Appliances (Wall TV, Fridge, Tactical Safe in Den)
        val metalAppliances = MeshBuilder()
        addWallSeg(8.95f, 0f, 2.05f, -8.2f, 0.85f, 0.95f, metalAppliances) // Refrigerator
        addWallSeg(8.95f, 0f, 1.65f, -11.4f, 0.72f, 0.95f, metalAppliances) // Steel Safe
        // Front yard tactical steel cover crate for initial approach
        addWallSeg(-1.8f, 0f, 1.05f, 3.8f, 1.15f, 0.75f, metalAppliances)
        addStaticBuilder(metalAppliances, matMetal)

        // Flatscreen TV screen on living room wall
        addStatic(MeshBuilder().apply {
            addBox(-6.0f, 1.48f, -9.28f, 1.85f, 1.02f, 0.06f)
        }.build(), matDarkGlass, castsShadow = false)

        // Front yard potted greenery planters flanking porch steps
        addStatic(MeshBuilder().apply {
            addBox(-3.9f, 1.24f, 4.4f, 1.9f, 0.28f, 0.34f)
            addBox(3.9f, 1.24f, 4.4f, 1.9f, 0.28f, 0.34f)
        }.build(), matPlanter, castsShadow = false)

        // Overhead room ceiling light panels
        lightFixtures.add(floatArrayOf(0f, hWall - 0.02f, -3.5f, 1.4f, 0.55f))
        lightFixtures.add(floatArrayOf(0f, hWall - 0.02f, -14.5f, 1.4f, 0.55f))
        lightFixtures.add(floatArrayOf(-6.0f, hWall - 0.02f, -4.5f, 1.6f, 0.9f))
        lightFixtures.add(floatArrayOf(6.0f, hWall - 0.02f, -4.5f, 1.6f, 0.9f))
        lightFixtures.add(floatArrayOf(-6.0f, hWall - 0.02f, -15.5f, 1.5f, 0.9f))
        lightFixtures.add(floatArrayOf(6.0f, hWall - 0.02f, -15.5f, 1.5f, 0.9f))

        // --- Articulated 3D Human Tactical Combatant Meshes ---
        val matEnemyJacket = MaterialDef(0.92f, 0.90f, 0.86f, metallic = 0.04f, roughness = 0.82f, textureId = tex.camoSleeve, bumpStrength = 0.30f)
        val matEnemyVest = MaterialDef(0.24f, 0.27f, 0.30f, metallic = 0.14f, roughness = 0.68f, textureId = tex.fabricSlate, bumpStrength = 0.34f)
        val matEnemySkin = MaterialDef(0.76f, 0.58f, 0.46f, metallic = 0.0f, roughness = 0.65f)
        val matEnemyPants = MaterialDef(0.18f, 0.20f, 0.22f, metallic = 0.02f, roughness = 0.86f, textureId = tex.fabricSlate, bumpStrength = 0.24f)
        val matEnemyGun = MaterialDef(0.14f, 0.15f, 0.18f, metallic = 0.88f, roughness = 0.30f, textureId = tex.gunmetal, bumpStrength = 0.24f)

        enemyTorsoMesh = MeshPart(MeshBuilder().apply {
            // Waist/pelvis + chest + shoulders (center height 0.88..1.46)
            addBox(0f, 1.16f, 0f, 0.42f, 0.56f, 0.24f)
            addBox(0f, 1.44f, 0f, 0.14f, 0.12f, 0.12f) // neck
        }.build(), matEnemyJacket)

        enemyVestMesh = MeshPart(MeshBuilder().apply {
            addBox(0f, 1.19f, 0f, 0.44f, 0.42f, 0.26f)
            addBox(0f, 0.92f, 0f, 0.43f, 0.09f, 0.26f) // tactical belt
        }.build(), matEnemyVest)

        enemyHeadMesh = MeshPart(MeshBuilder().apply {
            addSphere(0f, 1.60f, 0f, 0.122f, 0.142f, 0.128f, rings = 12, sectors = 16)
        }.build(), matEnemySkin)

        enemyCapMesh = MeshPart(MeshBuilder().apply {
            addSphere(0f, 1.655f, -0.01f, 0.128f, 0.088f, 0.132f, rings = 8, sectors = 14)
            addBox(0f, 1.64f, 0.12f, 0.20f, 0.022f, 0.10f) // tactical cap brim
            // Dark tactical sunglasses/goggles across eyes
            addBox(0f, 1.605f, 0.118f, 0.19f, 0.036f, 0.03f)
        }.build(), matEnemyVest)

        // Legs built around hip pivot at Y = 0.88m (vertices from Y=0 down to Y=-0.88)
        enemyLegLMesh = MeshPart(MeshBuilder().apply {
            addBox(-0.11f, -0.22f, 0f, 0.16f, 0.44f, 0.18f) // thigh
            addBox(-0.11f, -0.62f, 0f, 0.13f, 0.40f, 0.15f) // shin
            addBox(-0.11f, -0.83f, 0.05f, 0.14f, 0.10f, 0.24f) // boot
        }.build(), matEnemyPants)

        enemyLegRMesh = MeshPart(MeshBuilder().apply {
            addBox(0.11f, -0.22f, 0f, 0.16f, 0.44f, 0.18f)
            addBox(0.11f, -0.62f, 0f, 0.13f, 0.40f, 0.15f)
            addBox(0.11f, -0.83f, 0.05f, 0.14f, 0.10f, 0.24f)
        }.build(), matEnemyPants)

        // Arms built around shoulder pivot at Y = 1.38m (local origin at shoulder)
        enemyArmLMesh = MeshPart(MeshBuilder().apply {
            addBox(0f, -0.14f, 0.04f, 0.11f, 0.28f, 0.12f)
            addBoxRotatedX(0.06f, -0.26f, 0.18f, 0.095f, 0.10f, 0.28f, -0.35f)
        }.build(), matEnemyJacket)

        enemyArmRMesh = MeshPart(MeshBuilder().apply {
            addBox(0f, -0.14f, 0.04f, 0.11f, 0.28f, 0.12f)
            addBoxRotatedX(-0.04f, -0.25f, 0.18f, 0.095f, 0.10f, 0.28f, -0.30f)
        }.build(), matEnemyJacket)

        enemyRifleMesh = MeshPart(MeshBuilder().apply {
            // Compact enemy assault rifle held at shoulder/chest height (+Z forward in enemy space)
            addBox(0f, 0f, 0.26f, 0.045f, 0.068f, 0.42f)
            addBox(0f, -0.09f, 0.28f, 0.028f, 0.14f, 0.052f) // curved mag
            addCylinderZ(0f, 0.012f, 0.46f, 0.72f, 0.012f, 0.012f, segments = 8) // barrel
            addBox(0f, -0.01f, -0.02f, 0.036f, 0.09f, 0.20f) // stock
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
        enemyLegLMesh.release()
        enemyLegRMesh.release()
        enemyArmLMesh.release()
        enemyArmRMesh.release()
        enemyRifleMesh.release()
        drumMesh.release()
        casingMesh.release()
        sparkMesh.release()
        quadMesh.release()
    }
}
