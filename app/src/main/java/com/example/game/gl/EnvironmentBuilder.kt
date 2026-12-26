package com.example.game.gl

import com.example.game.math.AABB

/**
 * Builds the atmospheric BLACK SITE 04 underground wet-concrete spy firing facility.
 * Dimensions: X in [-11, 11], Z in [-40, 8], Y in [0, 7.2].
 * Player spawns around (0, 1.65, 3.2) facing downrange (-Z).
 */
class EnvironmentScene(tex: ProceduralTextures) {
    val staticParts = ArrayList<MeshPart>()
    val lightFixtures = ArrayList<FloatArray>() // [x, y, z, w, d]
    val colliders = ArrayList<AABB>()

    // Reusable dynamic target & prop meshes
    val targetTorsoMesh: MeshPart
    val targetHeadMesh: MeshPart
    val targetStandMesh: MeshPart
    val gongMesh: MeshPart
    val gongFrameMesh: MeshPart
    val drumMesh: MeshPart
    val casingMesh: MeshPart
    val sparkMesh: MeshPart
    val quadMesh: Mesh

    init {
        val matFloor = MaterialDef(0.95f, 0.96f, 1.0f, metallic = 0.28f, roughness = 0.26f, textureId = tex.wetConcrete, bumpStrength = 0.35f)
        val matWall = MaterialDef(0.92f, 0.94f, 0.96f, metallic = 0.08f, roughness = 0.72f, textureId = tex.bunkerWall, bumpStrength = 0.32f)
        val matCeiling = MaterialDef(0.85f, 0.88f, 0.92f, metallic = 0.45f, roughness = 0.56f, textureId = tex.ceilingMetal, bumpStrength = 0.25f)
        val matPillar = MaterialDef(0.32f, 0.35f, 0.39f, metallic = 0.22f, roughness = 0.62f, textureId = tex.bunkerWall, bumpStrength = 0.30f)
        val matBeam = MaterialDef(0.18f, 0.20f, 0.24f, metallic = 0.85f, roughness = 0.38f, textureId = tex.gunmetal, bumpStrength = 0.28f)
        val matCrate = MaterialDef(0.95f, 0.95f, 0.92f, metallic = 0.44f, roughness = 0.54f, textureId = tex.steelCrate, bumpStrength = 0.38f)
        val matExit = MaterialDef(0.15f, 0.95f, 0.45f, emissive = 2.0f, emissiveR = 0.1f, emissiveG = 1.0f, emissiveB = 0.4f)
        val matAmberStrip = MaterialDef(1.0f, 0.70f, 0.10f, emissive = 1.6f, emissiveR = 1.0f, emissiveG = 0.65f, emissiveB = 0.08f)

        // Floor (wet concrete with expansion joints & subtle puddle sheen)
        staticParts.add(MeshPart(MeshBuilder().apply {
            addQuad(-11f, 0f, 8f, 11f, 0f, 8f, 11f, 0f, -40f, -11f, 0f, -40f, 0f, 1f, 0f, 6f, 12f)
        }.build(), matFloor))

        // Ceiling
        staticParts.add(MeshPart(MeshBuilder().apply {
            addQuad(-11f, 7.2f, -40f, 11f, 7.2f, -40f, 11f, 7.2f, 8f, -11f, 7.2f, 8f, 0f, -1f, 0f, 6f, 12f)
        }.build(), matCeiling))

        // Outer bunker walls
        val wallBuilder = MeshBuilder().apply {
            // Far downrange backstop wall
            addQuad(-11f, 0f, -40f, 11f, 0f, -40f, 11f, 7.2f, -40f, -11f, 7.2f, -40f, 0f, 0f, 1f, 5f, 1f)
            // Rear wall behind player
            addQuad(11f, 0f, 8f, -11f, 0f, 8f, -11f, 7.2f, 8f, 11f, 7.2f, 8f, 0f, 0f, -1f, 5f, 1f)
            // Left wall
            addQuad(-11f, 0f, 8f, -11f, 0f, -40f, -11f, 7.2f, -40f, -11f, 7.2f, 8f, 1f, 0f, 0f, 10f, 1f)
            // Right wall
            addQuad(11f, 0f, -40f, 11f, 0f, 8f, 11f, 7.2f, 8f, 11f, 7.2f, -40f, -1f, 0f, 0f, 10f, 1f)
        }
        staticParts.add(MeshPart(wallBuilder.build(), matWall))

        // World boundary colliders
        colliders.add(AABB(-11.5f, 0f, -40.5f, 11.5f, 7.2f, -39.9f))
        colliders.add(AABB(-11.5f, 0f, 7.9f, 11.5f, 7.2f, 8.5f))
        colliders.add(AABB(-11.5f, 0f, -40f, -10.9f, 7.2f, 8f))
        colliders.add(AABB(10.9f, 0f, -40f, 11.5f, 7.2f, 8f))

        // Steel structural I-beams along ceiling & side columns
        val beamBuilder = MeshBuilder()
        val pillarBuilder = MeshBuilder()
        val zs = floatArrayOf(2f, -6f, -14f, -22f, -30f, -37f)
        for (z in zs) {
            beamBuilder.addBox(0f, 6.9f, z, 22f, 0.55f, 0.45f)
            beamBuilder.addBox(-10.7f, 3.6f, z, 0.6f, 7.2f, 0.55f)
            beamBuilder.addBox(10.7f, 3.6f, z, 0.6f, 7.2f, 0.55f)
            lightFixtures.add(floatArrayOf(-4.2f, 6.6f, z - 2.0f, 3.2f, 0.34f))
            lightFixtures.add(floatArrayOf(4.2f, 6.6f, z - 2.0f, 3.2f, 0.34f))
        }
        // Tactical cover concrete pillars inside range for spy peek-shooting
        val coverPillars = listOf(
            floatArrayOf(-5.6f, -12.5f, 1.3f, 7.2f, 1.3f),
            floatArrayOf(5.6f, -12.5f, 1.3f, 7.2f, 1.3f),
            floatArrayOf(-6.8f, -25.0f, 1.4f, 7.2f, 1.4f),
            floatArrayOf(6.8f, -25.0f, 1.4f, 7.2f, 1.4f),
            floatArrayOf(0f, -22.5f, 1.5f, 2.2f, 0.9f) // low center bunker jersey barrier
        )
        for (p in coverPillars) {
            val px = p[0]; val pz = p[1]; val sx = p[2]; val sy = p[3]; val sz = p[4]
            pillarBuilder.addBox(px, sy * 0.5f, pz, sx, sy, sz)
            colliders.add(AABB(px - sx * 0.5f, 0f, pz - sz * 0.5f, px + sx * 0.5f, sy, pz + sz * 0.5f))
        }
        staticParts.add(MeshPart(beamBuilder.build(), matBeam))
        staticParts.add(MeshPart(pillarBuilder.build(), matPillar))

        // Corrugated steel ballistic crates (tactical cover props!)
        val crateBuilder = MeshBuilder()
        val crates = listOf(
            floatArrayOf(-3.2f, -6.5f, 1.2f, 1.05f, 1.2f),
            floatArrayOf(3.8f, -8.5f, 1.5f, 1.15f, 1.1f),
            floatArrayOf(3.4f, -8.5f, 0.85f, 0.85f, 0.85f, 1.15f), // stacked top crate
            floatArrayOf(-4.2f, -19.2f, 1.4f, 1.15f, 1.4f),
            floatArrayOf(4.2f, -18.5f, 1.4f, 1.15f, 1.3f),
            floatArrayOf(-1.8f, -31.5f, 1.6f, 1.1f, 1.1f),
            floatArrayOf(2.4f, -32.0f, 1.6f, 1.1f, 1.1f)
        )
        for (c in crates) {
            val cx = c[0]; val cz = c[1]; val sx = c[2]; val sy = c[3]; val sz = c[4]
            val yBase = if (c.size > 5) c[5] else 0f
            crateBuilder.addBox(cx, yBase + sy * 0.5f, cz, sx, sy, sz)
            colliders.add(AABB(cx - sx * 0.5f, yBase, cz - sz * 0.5f, cx + sx * 0.5f, yBase + sy, cz + sz * 0.5f))
        }
        staticParts.add(MeshPart(crateBuilder.build(), matCrate))

        // Glowing tactical range distance strips & green exit sign at far wall
        staticParts.add(MeshPart(MeshBuilder().apply {
            addBox(0f, 5.4f, -39.88f, 2.2f, 0.52f, 0.14f)
        }.build(), matExit))

        staticParts.add(MeshPart(MeshBuilder().apply {
            // Subtle amber distance lines on wet concrete floor (10M / 20M / 30M)
            addBox(0f, 0.01f, -8f, 18f, 0.015f, 0.08f)
            addBox(0f, 0.01f, -18f, 18f, 0.015f, 0.08f)
            addBox(0f, 0.01f, -28f, 18f, 0.015f, 0.08f)
            // Shooting booth edge rails behind spawn
            addBox(-8.5f, 0.02f, -3f, 0.12f, 0.02f, 10f)
            addBox(8.5f, 0.02f, -3f, 0.12f, 0.02f, 10f)
        }.build(), matAmberStrip))

        // Shared dynamic target meshes
        targetTorsoMesh = MeshPart(
            MeshBuilder().apply {
                // Armored torso plate
                addBox(0f, 1.12f, 0f, 0.56f, 0.72f, 0.22f)
                // Tactical shoulder pads
                addBox(-0.34f, 1.32f, 0f, 0.16f, 0.24f, 0.20f)
                addBox(0.34f, 1.32f, 0f, 0.16f, 0.24f, 0.20f)
                // Tactical lower pelvis
                addBox(0f, 0.66f, 0f, 0.42f, 0.22f, 0.18f)
            }.build(),
            MaterialDef(0.95f, 0.95f, 0.98f, metallic = 0.28f, roughness = 0.54f, textureId = tex.targetKevlar, bumpStrength = 0.35f)
        )

        targetHeadMesh = MeshPart(
            MeshBuilder().apply {
                addSphere(0f, 1.66f, 0f, 0.165f, 0.19f, 0.17f, rings = 10, sectors = 12)
                // Glowing amber-red spy tactical visor!
                addBox(0f, 1.67f, 0.14f, 0.24f, 0.085f, 0.06f)
            }.build(),
            MaterialDef(0.24f, 0.26f, 0.30f, metallic = 0.65f, roughness = 0.35f, emissive = 1.25f, emissiveR = 1.0f, emissiveG = 0.42f, emissiveB = 0.10f)
        )

        targetStandMesh = MeshPart(
            MeshBuilder().apply {
                addBox(0f, 0.30f, 0f, 0.08f, 0.60f, 0.08f)
                addBox(0f, 0.04f, 0f, 0.62f, 0.08f, 0.46f)
            }.build(),
            matBeam
        )

        gongMesh = MeshPart(
            MeshBuilder().apply {
                addCylinderZ(0f, -0.45f, -0.025f, 0.025f, 0.34f, 0.34f, segments = 20)
            }.build(),
            MaterialDef(0.86f, 0.88f, 0.90f, metallic = 0.92f, roughness = 0.24f, textureId = tex.gunmetal, bumpStrength = 0.30f)
        )

        gongFrameMesh = MeshPart(
            MeshBuilder().apply {
                addBox(-0.48f, 0.95f, 0f, 0.07f, 1.9f, 0.07f)
                addBox(0.48f, 0.95f, 0f, 0.07f, 1.9f, 0.07f)
                addBox(0f, 1.88f, 0f, 1.05f, 0.07f, 0.07f)
            }.build(),
            matBeam
        )

        drumMesh = MeshPart(
            MeshBuilder().apply {
                addCylinderY(0f, 0f, 1.12f, 0f, 0.36f, 0.36f, segments = 20)
            }.build(),
            MaterialDef(0.95f, 0.92f, 0.92f, metallic = 0.55f, roughness = 0.42f, textureId = tex.hazardDrum, bumpStrength = 0.35f)
        )

        // Brass 5.56/9mm spinning shell casing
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
    }

    fun release() {
        staticParts.forEach { it.release() }
        targetTorsoMesh.release()
        targetHeadMesh.release()
        targetStandMesh.release()
        gongMesh.release()
        gongFrameMesh.release()
        drumMesh.release()
        casingMesh.release()
        sparkMesh.release()
        quadMesh.release()
    }
}
