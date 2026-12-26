package com.example.game.gl

import com.example.game.math.AABB

/**
 * Builds the daylight-lit industrial warehouse tactical firing range.
 * Dimensions: X in [-11, 11], Z in [-40, 8], Y in [0, 7.2].
 * Player spawns around (0, 1.65, 3.2) facing downrange (-Z).
 */
class EnvironmentScene(tex: ProceduralTextures) {
    val staticParts = ArrayList<MeshPart>()
    val lightFixtures = ArrayList<FloatArray>() // [x, y, z, w, d] overhead skylight panels
    val colliders = ArrayList<AABB>()

    // Reusable dynamic target & prop meshes
    val targetTorsoMesh: MeshPart
    val targetHeadMesh: MeshPart
    val targetVisorSlitMesh: MeshPart
    val targetStandMesh: MeshPart
    val gongMesh: MeshPart
    val gongFrameMesh: MeshPart
    val drumMesh: MeshPart
    val casingMesh: MeshPart
    val sparkMesh: MeshPart
    val quadMesh: Mesh

    init {
        val matFloor = MaterialDef(0.96f, 0.96f, 0.97f, metallic = 0.04f, roughness = 0.68f, textureId = tex.wetConcrete, bumpStrength = 0.28f)
        val matWall = MaterialDef(0.95f, 0.96f, 0.98f, metallic = 0.22f, roughness = 0.60f, textureId = tex.bunkerWall, bumpStrength = 0.36f)
        val matCeiling = MaterialDef(0.88f, 0.90f, 0.94f, metallic = 0.35f, roughness = 0.58f, textureId = tex.ceilingMetal, bumpStrength = 0.26f)
        val matPillar = MaterialDef(0.82f, 0.84f, 0.86f, metallic = 0.14f, roughness = 0.68f, textureId = tex.bunkerWall, bumpStrength = 0.32f)
        val matBeam = MaterialDef(0.28f, 0.31f, 0.35f, metallic = 0.72f, roughness = 0.44f, textureId = tex.gunmetal, bumpStrength = 0.26f)
        val matCrate = MaterialDef(0.96f, 0.97f, 0.98f, metallic = 0.46f, roughness = 0.50f, textureId = tex.steelCrate, bumpStrength = 0.40f)
        val matPallet = MaterialDef(0.95f, 0.96f, 0.98f, metallic = 0.42f, roughness = 0.48f, textureId = tex.palletPlate, bumpStrength = 0.34f)
        val matHelmet = MaterialDef(0.96f, 0.94f, 0.90f, metallic = 0.12f, roughness = 0.58f, textureId = tex.helmetTan, bumpStrength = 0.32f)
        val matExit = MaterialDef(0.04f, 0.35f, 0.18f, emissive = 0.65f, emissiveR = 0.08f, emissiveG = 0.78f, emissiveB = 0.34f)
        val matLaneYellow = MaterialDef(0.86f, 0.68f, 0.14f, metallic = 0.02f, roughness = 0.72f)

        // Floor (poured daylight concrete with expansion joints)
        staticParts.add(MeshPart(MeshBuilder().apply {
            addQuad(-11f, 0f, 8f, 11f, 0f, 8f, 11f, 0f, -40f, -11f, 0f, -40f, 0f, 1f, 0f, 6f, 12f)
        }.build(), matFloor))

        // Ceiling (corrugated steel roof deck)
        staticParts.add(MeshPart(MeshBuilder().apply {
            addQuad(-11f, 7.2f, -40f, 11f, 7.2f, -40f, 11f, 7.2f, 8f, -11f, 7.2f, 8f, 0f, -1f, 0f, 6f, 12f)
        }.build(), matCeiling))

        // Outer warehouse walls (corrugated upper, concrete block lower, hazard stripe band)
        val wallBuilder = MeshBuilder().apply {
            addQuad(-11f, 0f, -40f, 11f, 0f, -40f, 11f, 7.2f, -40f, -11f, 7.2f, -40f, 0f, 0f, 1f, 4f, 1f)
            addQuad(11f, 0f, 8f, -11f, 0f, 8f, -11f, 7.2f, 8f, 11f, 7.2f, 8f, 0f, 0f, -1f, 4f, 1f)
            addQuad(-11f, 0f, 8f, -11f, 0f, -40f, -11f, 7.2f, -40f, -11f, 7.2f, 8f, 1f, 0f, 0f, 8f, 1f)
            addQuad(11f, 0f, -40f, 11f, 0f, 8f, 11f, 7.2f, 8f, 11f, 7.2f, -40f, -1f, 0f, 0f, 8f, 1f)
        }
        staticParts.add(MeshPart(wallBuilder.build(), matWall))

        // World boundary colliders
        colliders.add(AABB(-11.5f, 0f, -40.5f, 11.5f, 7.2f, -39.9f))
        colliders.add(AABB(-11.5f, 0f, 7.9f, 11.5f, 7.2f, 8.5f))
        colliders.add(AABB(-11.5f, 0f, -40f, -10.9f, 7.2f, 8f))
        colliders.add(AABB(10.9f, 0f, -40f, 11.5f, 7.2f, 8f))

        // Steel structural roof trusses, longitudinal purlins, side columns, and skylight bays
        val beamBuilder = MeshBuilder()
        val pillarBuilder = MeshBuilder()
        val zs = floatArrayOf(2f, -6f, -14f, -22f, -30f, -37f)
        for (z in zs) {
            beamBuilder.addBox(0f, 6.82f, z, 22f, 0.56f, 0.42f)
            beamBuilder.addBox(0f, 6.50f, z, 22f, 0.14f, 0.62f)
            beamBuilder.addBox(-10.68f, 3.6f, z, 0.64f, 7.2f, 0.58f)
            beamBuilder.addBox(10.68f, 3.6f, z, 0.64f, 7.2f, 0.58f)
            lightFixtures.add(floatArrayOf(-4.4f, 7.06f, z - 4f, 3.8f, 2.2f))
            lightFixtures.add(floatArrayOf(4.4f, 7.06f, z - 4f, 3.8f, 2.2f))
        }
        for (px in floatArrayOf(-7.5f, -1.8f, 1.8f, 7.5f)) {
            beamBuilder.addBox(px, 6.96f, -16f, 0.24f, 0.30f, 48f)
        }

        // Warehouse structural columns (with concrete hazard band & steel base plinths)
        val coverPillars = listOf(
            floatArrayOf(-5.6f, -12.5f, 1.25f, 7.2f, 1.25f),
            floatArrayOf(5.6f, -12.5f, 1.25f, 7.2f, 1.25f),
            floatArrayOf(-6.8f, -25.0f, 1.35f, 7.2f, 1.35f),
            floatArrayOf(6.8f, -25.0f, 1.35f, 7.2f, 1.35f),
            floatArrayOf(0f, -22.5f, 1.5f, 2.2f, 0.85f)
        )
        for (p in coverPillars) {
            val px = p[0]; val pz = p[1]; val sx = p[2]; val sy = p[3]; val sz = p[4]
            pillarBuilder.addBox(px, sy * 0.5f, pz, sx, sy, sz)
            beamBuilder.addBox(px, 0.16f, pz, sx + 0.14f, 0.32f, sz + 0.14f)
            colliders.add(AABB(px - sx * 0.5f, 0f, pz - sz * 0.5f, px + sx * 0.5f, sy, pz + sz * 0.5f))
        }
        staticParts.add(MeshPart(beamBuilder.build(), matBeam))
        staticParts.add(MeshPart(pillarBuilder.build(), matPillar))

        // Ballistic ribbed steel crates (including tall left foreground cover crate!)
        val crateBuilder = MeshBuilder()
        val crates = listOf(
            floatArrayOf(-3.4f, -4.8f, 1.65f, 1.55f, 1.45f, 0f),
            floatArrayOf(-4.2f, -19.2f, 1.4f, 1.18f, 1.4f, 0f),
            floatArrayOf(4.2f, -18.5f, 1.4f, 1.18f, 1.3f, 0f),
            floatArrayOf(-1.8f, -31.5f, 1.6f, 1.12f, 1.1f, 0f),
            floatArrayOf(2.4f, -32.0f, 1.6f, 1.12f, 1.1f, 0f)
        )
        for (c in crates) {
            val cx = c[0]; val cz = c[1]; val sx = c[2]; val sy = c[3]; val sz = c[4]; val yBase = c[5]
            crateBuilder.addBox(cx, yBase + sy * 0.5f, cz, sx, sy, sz)
            colliders.add(AABB(cx - sx * 0.5f, yBase, cz - sz * 0.5f, cx + sx * 0.5f, yBase + sy, cz + sz * 0.5f))
        }
        staticParts.add(MeshPart(crateBuilder.build(), matCrate))

        // Stacked dark steel pallet plates with yellow concentric target rings (right foreground)
        val palletBuilder = MeshBuilder()
        for (layer in 0 until 4) {
            val h = 0.24f
            val y = h * 0.5f + layer * (h + 0.015f)
            val ox = if (layer % 2 == 0) 0f else 0.06f
            palletBuilder.addBox(3.65f + ox, y, -4.2f, 1.85f, h, 1.35f)
        }
        colliders.add(AABB(2.67f, 0f, -4.92f, 4.63f, 1.02f, -3.48f))
        staticParts.add(MeshPart(palletBuilder.build(), matPallet))

        // Showcase true-scale tan Altyn ballistic visor helmet prop resting flush on the right pallet stack (top y ~ 1.005)
        staticParts.add(MeshPart(MeshBuilder().apply {
            addSphere(3.45f, 1.195f, -4.20f, 0.195f, 0.205f, 0.205f, rings = 14, sectors = 18)
            // Front ballistic visor shield facing left (-X)
            addBox(3.265f, 1.185f, -4.20f, 0.075f, 0.115f, 0.28f)
        }.build(), matHelmet))

        // Subtle recessed dark eye-slit inside the right pallet Altyn helmet visor
        staticParts.add(MeshPart(MeshBuilder().apply {
            addBox(3.224f, 1.185f, -4.20f, 0.016f, 0.046f, 0.22f)
        }.build(), MaterialDef(0.06f, 0.07f, 0.08f, metallic = 0.72f, roughness = 0.28f)))

        // Exit sign on far downrange wall
        staticParts.add(MeshPart(MeshBuilder().apply {
            addBox(0f, 5.4f, -39.88f, 2.2f, 0.52f, 0.14f)
        }.build(), matExit))

        // Matte yellow painted warehouse safety & firing-lane floor lines
        staticParts.add(MeshPart(MeshBuilder().apply {
            addBox(0f, 0.008f, -8f, 18.5f, 0.012f, 0.10f)
            addBox(0f, 0.008f, -18f, 18.5f, 0.012f, 0.10f)
            addBox(0f, 0.008f, -28f, 18.5f, 0.012f, 0.10f)
            addBox(-2.2f, 0.008f, -14f, 0.10f, 0.012f, 36f)
            addBox(2.2f, 0.008f, -14f, 0.10f, 0.012f, 36f)
            addBox(-7.8f, 0.008f, -14f, 0.10f, 0.012f, 36f)
            addBox(7.8f, 0.008f, -14f, 0.10f, 0.012f, 36f)
        }.build(), matLaneYellow))

        // Shared dynamic target meshes (kevlar torso + tan Altyn visor helmet + dark recessed slit)
        targetTorsoMesh = MeshPart(
            MeshBuilder().apply {
                addBox(0f, 1.12f, 0f, 0.56f, 0.72f, 0.22f)
                addBox(-0.34f, 1.32f, 0f, 0.16f, 0.24f, 0.20f)
                addBox(0.34f, 1.32f, 0f, 0.16f, 0.24f, 0.20f)
                addBox(0f, 0.66f, 0f, 0.42f, 0.22f, 0.18f)
            }.build(),
            MaterialDef(0.95f, 0.96f, 0.98f, metallic = 0.28f, roughness = 0.56f, textureId = tex.targetKevlar, bumpStrength = 0.36f)
        )

        targetHeadMesh = MeshPart(
            MeshBuilder().apply {
                addSphere(0f, 1.67f, 0f, 0.195f, 0.205f, 0.205f, rings = 12, sectors = 16)
                addBox(0f, 1.66f, 0.185f, 0.29f, 0.115f, 0.075f)
            }.build(),
            matHelmet
        )

        targetVisorSlitMesh = MeshPart(
            MeshBuilder().apply {
                addBox(0f, 1.66f, 0.220f, 0.23f, 0.048f, 0.016f)
            }.build(),
            MaterialDef(0.10f, 0.11f, 0.13f, metallic = 0.78f, roughness = 0.22f, emissive = 0.22f, emissiveR = 1.0f, emissiveG = 0.45f, emissiveB = 0.12f)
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
    }

    fun release() {
        staticParts.forEach { it.release() }
        targetTorsoMesh.release()
        targetHeadMesh.release()
        targetVisorSlitMesh.release()
        targetStandMesh.release()
        gongMesh.release()
        gongFrameMesh.release()
        drumMesh.release()
        casingMesh.release()
        sparkMesh.release()
        quadMesh.release()
    }
}
