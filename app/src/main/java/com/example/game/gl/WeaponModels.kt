package com.example.game.gl

import kotlin.math.cos
import kotlin.math.sin

/**
 * High-detail articulated 3D weapon rigs built with real-world proportions (1 unit = 1m).
 * Weapon faces forward along -Z, right is +X, up is +Y.
 * Each moving sub-assembly (magazine, bolt carrier, charging handle, dust cover, suppressor,
 * trigger, slide, left/right hands) is stored separately so reloads, recoil, inspection,
 * suppressor swaps, and weapon switches animate authentically!
 */
class M4A1Rig(tex: ProceduralTextures) {
    val receiverBody: List<MeshPart>
    val magazine: List<MeshPart>
    val boltCarrier: MeshPart
    val chargingHandle: MeshPart
    val dustCover: MeshPart
    val trigger: MeshPart
    val suppressor: MeshPart
    val glassPanel: MeshPart
    val holoReticleQuad: Mesh
    val peqLaserOrigin = floatArrayOf(0.028f, 0.036f, -0.39f)
    val muzzleTipUnsuppressed = floatArrayOf(0f, 0.014f, -0.585f)
    val muzzleTipSuppressed = floatArrayOf(0f, 0.014f, -0.735f)
    val ejectionPortPos = floatArrayOf(0.032f, 0.014f, -0.05f)
    val holoReticleCenter = floatArrayOf(0f, 0.082f, -0.095f)

    // Tactical gloved operator hands & dark spy suit cuffs
    val rightHand: List<MeshPart>
    val leftHand: List<MeshPart>

    init {
        val matAnodized = MaterialDef(0.24f, 0.26f, 0.29f, metallic = 0.85f, roughness = 0.34f, textureId = tex.gunmetal, uvScaleX = 2f, uvScaleY = 2f)
        val matDarkRail = MaterialDef(0.16f, 0.17f, 0.19f, metallic = 0.78f, roughness = 0.42f, textureId = tex.gunmetal, uvScaleX = 3f, uvScaleY = 1f)
        val matBarrel = MaterialDef(0.20f, 0.21f, 0.23f, metallic = 0.92f, roughness = 0.26f, textureId = tex.gunmetal)
        val matPolymer = MaterialDef(0.14f, 0.15f, 0.16f, metallic = 0.08f, roughness = 0.72f, textureId = tex.polymer, uvScaleX = 2f, uvScaleY = 2f)
        val matTanPeq = MaterialDef(0.46f, 0.40f, 0.30f, metallic = 0.12f, roughness = 0.62f, textureId = tex.polymer)
        val matChrome = MaterialDef(0.84f, 0.86f, 0.90f, metallic = 0.98f, roughness = 0.16f, textureId = tex.gunmetal)
        val matBrass = MaterialDef(0.88f, 0.68f, 0.26f, metallic = 0.94f, roughness = 0.22f)
        val matGlove = MaterialDef(0.14f, 0.14f, 0.15f, metallic = 0.05f, roughness = 0.78f, textureId = tex.polymer, uvScaleX = 2f, uvScaleY = 2f)
        val matSuit = MaterialDef(0.10f, 0.12f, 0.16f, metallic = 0.04f, roughness = 0.82f)
        val matSkin = MaterialDef(0.72f, 0.54f, 0.44f, metallic = 0.0f, roughness = 0.68f)
        val matSilver = MaterialDef(0.82f, 0.85f, 0.88f, metallic = 0.95f, roughness = 0.18f)
        val matLaserGreen = MaterialDef(0.1f, 0.95f, 0.4f, metallic = 0.2f, roughness = 0.2f, emissive = 2.6f, emissiveR = 0.2f, emissiveG = 1f, emissiveB = 0.45f)

        // 1. Upper & lower receiver + Picatinny top rail + brass deflector + forward assist
        val upper = MeshBuilder().apply {
            // Upper receiver main housing
            addBox(0f, 0.022f, -0.055f, 0.044f, 0.044f, 0.21f)
            // Rounded top hump
            addCylinderZ(0f, 0.042f, -0.155f, 0.045f, 0.021f, 0.021f, segments = 14)
            // Lower receiver magwell & rear
            addBox(0f, -0.016f, -0.045f, 0.042f, 0.036f, 0.185f)
            // Flared magwell collar
            addBox(0f, -0.041f, -0.102f, 0.046f, 0.034f, 0.072f)
            // Trigger guard
            addBox(0f, -0.058f, -0.015f, 0.014f, 0.006f, 0.056f)
            addBox(0f, -0.044f, 0.012f, 0.014f, 0.028f, 0.006f)
            // Brass deflector wedge behind ejection port (+X side)
            addBox(0.027f, 0.018f, -0.005f, 0.014f, 0.018f, 0.022f)
            // Forward assist angled plunger
            addCylinderZ(0.029f, 0.017f, 0.015f, 0.052f, 0.009f, 0.011f, segments = 10)
            // Rear buffer castle nut & ring
            addCylinderZ(0f, 0.016f, 0.048f, 0.068f, 0.022f, 0.022f, segments = 14)
            // EOTech EXPS3 outer protective hood & mount base
            addBox(0f, 0.059f, -0.095f, 0.052f, 0.014f, 0.088f)
            addBox(-0.025f, 0.085f, -0.095f, 0.006f, 0.044f, 0.074f)
            addBox(0.025f, 0.085f, -0.095f, 0.006f, 0.044f, 0.074f)
            addBox(0f, 0.107f, -0.095f, 0.056f, 0.007f, 0.074f)
            // EOTech front battery housing
            addBox(0f, 0.072f, -0.146f, 0.046f, 0.032f, 0.028f)
            // Side rear backup iron sight (folded low)
            addBox(0f, 0.054f, 0.012f, 0.032f, 0.012f, 0.028f)
            // Mag release button & bolt catch paddle
            addBox(0.024f, -0.016f, -0.072f, 0.007f, 0.012f, 0.018f)
            addBox(-0.024f, -0.008f, -0.062f, 0.007f, 0.020f, 0.014f)
        }.build()

        // 2. RIS II Quad-Rail Handguard with machined Picatinny teeth
        val handguard = MeshBuilder().apply {
            // Core ventilated octagonal shroud
            addCylinderZ(0f, 0.016f, -0.415f, -0.155f, 0.029f, 0.031f, segments = 8)
            // Top/bottom/left/right Picatinny rails
            addBox(0f, 0.045f, -0.285f, 0.024f, 0.011f, 0.26f)
            addBox(0f, -0.016f, -0.285f, 0.024f, 0.010f, 0.26f)
            addBox(0.031f, 0.016f, -0.285f, 0.010f, 0.022f, 0.26f)
            addBox(-0.031f, 0.016f, -0.285f, 0.010f, 0.022f, 0.26f)
            // Individual machined Picatinny rail teeth (top receiver + handguard!)
            var rz = 0.035f
            while (rz > -0.405f) {
                if (rz > -0.045f || rz < -0.145f) {
                    addBox(0f, 0.052f, rz, 0.025f, 0.005f, 0.008f)
                }
                if (rz < -0.165f) {
                    addBox(0f, -0.022f, rz, 0.025f, 0.004f, 0.008f)
                }
                rz -= 0.022f
            }
            // Delta ring barrel nut collar
            addCylinderZ(0f, 0.016f, -0.168f, -0.145f, 0.033f, 0.033f, segments = 16)
            // Front A2 flip-up sight base / low-pro gas block
            addBox(0f, 0.038f, -0.432f, 0.022f, 0.048f, 0.026f)
            addBox(0f, 0.068f, -0.432f, 0.005f, 0.024f, 0.008f)
            addBox(-0.012f, 0.064f, -0.432f, 0.004f, 0.022f, 0.016f)
            addBox(0.012f, 0.064f, -0.432f, 0.004f, 0.022f, 0.016f)
        }.build()

        // 3. Fluted steel barrel + gas tube + A2 birdcage flash hider
        val barrel = MeshBuilder().apply {
            // Buffer tube
            addCylinderZ(0f, 0.016f, 0.065f, 0.275f, 0.017f, 0.017f, segments = 14)
            // Heavy M4 profile outer barrel
            addCylinderZ(0f, 0.014f, -0.538f, -0.155f, 0.0105f, 0.0125f, segments = 16)
            // Stepped M203 cut groove
            addCylinderZ(0f, 0.014f, -0.505f, -0.482f, 0.0088f, 0.0088f, segments = 14)
            // Silver-dark gas tube above barrel
            addCylinderZ(0f, 0.032f, -0.435f, -0.155f, 0.0032f, 0.0032f, segments = 8)
            // A2 birdcage flash hider with machined rings
            addCylinderZ(0f, 0.014f, -0.592f, -0.535f, 0.0145f, 0.0135f, segments = 14)
            addCylinderZ(0f, 0.014f, -0.595f, -0.588f, 0.011f, 0.011f, segments = 14)
        }.build()

        // 4. Polymer furniture: SOPMOD crane stock, A2 pistol grip, vertical foregrip, rail covers
        val polymer = MeshBuilder().apply {
            // A2 angled ergonomic pistol grip
            addBoxRotatedX(0f, -0.088f, 0.032f, 0.030f, 0.105f, 0.044f, 0.34f)
            // Finger groove nub
            addBox(0f, -0.068f, 0.004f, 0.031f, 0.012f, 0.014f)
            // Tactical vertical foregrip (slightly ribbed)
            addCylinderY(0f, -0.118f, -0.020f, -0.315f, 0.014f, 0.016f, segments = 12)
            addCylinderY(0f, -0.078f, -0.066f, -0.315f, 0.0165f, 0.0165f, segments = 12)
            addCylinderY(0f, -0.102f, -0.090f, -0.315f, 0.016f, 0.016f, segments = 12)
            // SOPMOD Crane Stock
            addBox(0f, 0.008f, 0.258f, 0.038f, 0.042f, 0.145f)
            // Angled cheek weld tubes left & right
            addCylinderZ(-0.022f, 0.016f, 0.185f, 0.332f, 0.014f, 0.016f, segments = 10)
            addCylinderZ(0.022f, 0.016f, 0.185f, 0.332f, 0.014f, 0.016f, segments = 10)
            // Angled lower stock truss
            addBoxRotatedX(0f, -0.048f, 0.268f, 0.032f, 0.075f, 0.118f, -0.22f)
            // Rubber buttpad
            addBox(0f, -0.034f, 0.338f, 0.048f, 0.128f, 0.018f)
            // Side rail grip panels
            addBox(-0.038f, 0.016f, -0.27f, 0.007f, 0.018f, 0.125f)
            addBox(0.038f, 0.016f, -0.27f, 0.007f, 0.018f, 0.125f)
        }.build()

        // 5. Tan PEQ-15 tactical laser illuminator box
        val peq = MeshBuilder().apply {
            addBox(0.026f, 0.038f, -0.345f, 0.038f, 0.024f, 0.088f)
            addCylinderZ(0.038f, 0.040f, -0.394f, -0.365f, 0.007f, 0.007f, segments = 10)
        }.build()

        val peqLens = MeshBuilder().apply {
            addCylinderZ(0.038f, 0.040f, -0.396f, -0.393f, 0.0055f, 0.0055f, segments = 10)
        }.build()

        receiverBody = listOf(
            MeshPart(upper, matAnodized),
            MeshPart(handguard, matDarkRail),
            MeshPart(barrel, matBarrel),
            MeshPart(polymer, matPolymer),
            MeshPart(peq, matTanPeq),
            MeshPart(peqLens, matLaserGreen)
        )

        // 6. Curved STANAG 30-round Magazine (removable during reload!) + visible brass top round!
        val magProfile = listOf(
            floatArrayOf(-0.026f, -0.072f),
            floatArrayOf(-0.026f, -0.132f),
            floatArrayOf(-0.095f, -0.136f),
            floatArrayOf(-0.155f, -0.152f),
            floatArrayOf(-0.205f, -0.175f),
            floatArrayOf(-0.194f, -0.114f),
            floatArrayOf(-0.140f, -0.092f),
            floatArrayOf(-0.088f, -0.076f)
        )
        val magMesh = MeshBuilder().apply {
            addExtrudedYZ(magProfile, 0f, 0.0135f)
            // Floorplate lip
            addBoxRotatedX(0f, -0.202f, -0.145f, 0.030f, 0.008f, 0.068f, 0.34f)
            // Side reinforcing ribs
            addBox(0.0145f, -0.105f, -0.105f, 0.003f, 0.08f, 0.012f)
            addBox(-0.0145f, -0.105f, -0.105f, 0.003f, 0.08f, 0.012f)
        }.build()

        val brassRound = MeshBuilder().apply {
            // Two visible top 5.56 brass rounds when mag is out/inspected!
            addCylinderZ(-0.005f, -0.021f, -0.128f, -0.074f, 0.0048f, 0.0022f, segments = 10)
            addCylinderZ(0.005f, -0.021f, -0.128f, -0.074f, 0.0048f, 0.0022f, segments = 10)
        }.build()

        magazine = listOf(
            MeshPart(magMesh, matDarkRail),
            MeshPart(brassRound, matBrass)
        )

        // 7. Reciprocating Chrome Bolt Carrier Group (inside right ejection port)
        boltCarrier = MeshPart(
            MeshBuilder().apply {
                addBox(0.016f, 0.018f, -0.056f, 0.016f, 0.021f, 0.068f)
                addCylinderZ(0.022f, 0.018f, -0.070f, -0.042f, 0.005f, 0.005f, segments = 8)
            }.build(),
            matChrome
        )

        // 8. Animated T-Charging Handle (slides back during empty reload!)
        chargingHandle = MeshPart(
            MeshBuilder().apply {
                addBox(0f, 0.043f, 0.028f, 0.012f, 0.007f, 0.064f)
                addBox(0f, 0.043f, 0.058f, 0.054f, 0.010f, 0.012f)
            }.build(),
            matAnodized
        )

        // 9. Hinged Ejection Port Dust Cover
        dustCover = MeshPart(
            MeshBuilder().apply {
                addBox(0.023f, 0.018f, -0.058f, 0.003f, 0.018f, 0.064f)
            }.build(),
            matDarkRail
        )

        // 10. Animated Trigger
        trigger = MeshPart(
            MeshBuilder().apply {
                addBoxRotatedX(0f, -0.042f, -0.004f, 0.007f, 0.026f, 0.008f, -0.22f)
            }.build(),
            matAnodized
        )

        // 11. Detachable Matte-Black SOCOM Suppressor
        suppressor = MeshPart(
            MeshBuilder().apply {
                // Knurled QD locking collar
                addCylinderZ(0f, 0.014f, -0.585f, -0.545f, 0.023f, 0.023f, segments = 18)
                // Main baffle tube
                addCylinderZ(0f, 0.014f, -0.735f, -0.585f, 0.0205f, 0.021f, segments = 20)
                // Recessed muzzle crown
                addCylinderZ(0f, 0.014f, -0.742f, -0.735f, 0.017f, 0.019f, segments = 16)
            }.build(),
            matDarkRail
        )

        // 12. EOTech Tinted Glass + Holographic Reticle Quad
        val glassMesh = MeshBuilder().apply {
            addQuad(-0.022f, 0.066f, -0.096f, 0.022f, 0.066f, -0.096f, 0.022f, 0.104f, -0.096f, -0.022f, 0.104f, -0.096f, 0f, 0f, 1f)
        }.build()
        glassPanel = MeshPart(glassMesh, MaterialDef(0.16f, 0.38f, 0.42f, a = 0.20f, metallic = 0.2f, roughness = 0.08f))
        holoReticleQuad = MeshBuilder().apply {
            addQuad(-0.016f, 0.068f, -0.093f, 0.016f, 0.068f, -0.093f, 0.016f, 0.100f, -0.093f, -0.016f, 0.100f, -0.093f, 0f, 0f, 1f)
        }.build()

        // 13. Tactical Gloved Right Hand (on pistol grip) + Dark Spy Suit Cuff
        val rGlove = MeshBuilder().apply {
            addBoxRotatedX(0.008f, -0.082f, 0.036f, 0.046f, 0.062f, 0.072f, 0.34f)
            // Curled fingers around grip front
            addBox(-0.010f, -0.086f, 0.006f, 0.038f, 0.048f, 0.022f)
            // Thumb wrapping side
            addBox(-0.024f, -0.046f, 0.024f, 0.016f, 0.018f, 0.042f)
        }.build()
        val rWrist = MeshBuilder().apply {
            addCylinderZ(0.032f, -0.105f, 0.062f, 0.135f, 0.030f, 0.033f, segments = 12)
        }.build()
        val rSleeve = MeshBuilder().apply {
            addCylinderZ(0.056f, -0.132f, 0.125f, 0.38f, 0.039f, 0.048f, segments = 12)
        }.build()
        rightHand = listOf(
            MeshPart(rGlove, matGlove),
            MeshPart(rWrist, matSkin),
            MeshPart(rSleeve, matSuit)
        )

        // 14. Tactical Gloved Left Support Hand (on vertical foregrip -> moves to mag/charging handle/suppressor!)
        val lGlove = MeshBuilder().apply {
            addBox(-0.012f, -0.068f, -0.312f, 0.048f, 0.056f, 0.066f)
            addBox(0.018f, -0.068f, -0.318f, 0.026f, 0.044f, 0.038f)
            // Thumb high along rail
            addBox(-0.036f, -0.018f, -0.326f, 0.020f, 0.020f, 0.054f)
        }.build()
        val lWrist = MeshBuilder().apply {
            addCylinderZ(-0.058f, -0.108f, -0.295f, -0.215f, 0.029f, 0.032f, segments = 12)
        }.build()
        val lWatch = MeshBuilder().apply {
            // Iconic spy silver tactical wristwatch on left wrist!
            addCylinderZ(-0.062f, -0.112f, -0.268f, -0.246f, 0.034f, 0.034f, segments = 14)
        }.build()
        val lSleeve = MeshBuilder().apply {
            addCylinderZ(-0.112f, -0.172f, -0.228f, 0.08f, 0.039f, 0.050f, segments = 12)
        }.build()
        leftHand = listOf(
            MeshPart(lGlove, matGlove),
            MeshPart(lWrist, matSkin),
            MeshPart(lWatch, matSilver),
            MeshPart(lSleeve, matSuit)
        )
    }

    fun release() {
        receiverBody.forEach { it.release() }
        magazine.forEach { it.release() }
        boltCarrier.release()
        chargingHandle.release()
        dustCover.release()
        trigger.release()
        suppressor.release()
        glassPanel.release()
        holoReticleQuad.release()
        rightHand.forEach { it.release() }
        leftHand.forEach { it.release() }
    }
}

/**
 * Suppressed Spy Sidearm (USP-S Tactical) with reciprocating slide, integrated suppressor,
 * tritium night sights, removable magazine, and tactical hands.
 */
class UspsRig(tex: ProceduralTextures) {
    val frame: List<MeshPart>
    val slide: List<MeshPart>
    val magazine: List<MeshPart>
    val rightHand: List<MeshPart>
    val leftHand: List<MeshPart>
    val muzzleTip = floatArrayOf(0f, 0.026f, -0.405f)
    val ejectionPortPos = floatArrayOf(0.018f, 0.028f, -0.05f)

    init {
        val matPolymer = MaterialDef(0.14f, 0.15f, 0.17f, metallic = 0.08f, roughness = 0.72f, textureId = tex.polymer)
        val matSlide = MaterialDef(0.32f, 0.35f, 0.39f, metallic = 0.90f, roughness = 0.28f, textureId = tex.gunmetal)
        val matSupp = MaterialDef(0.13f, 0.14f, 0.15f, metallic = 0.76f, roughness = 0.44f, textureId = tex.gunmetal)
        val matTritium = MaterialDef(0.2f, 1.0f, 0.55f, emissive = 2.4f, emissiveR = 0.15f, emissiveG = 1.0f, emissiveB = 0.48f)
        val matBrass = MaterialDef(0.88f, 0.68f, 0.26f, metallic = 0.94f, roughness = 0.22f)
        val matGlove = MaterialDef(0.14f, 0.14f, 0.15f, metallic = 0.05f, roughness = 0.78f, textureId = tex.polymer)
        val matSuit = MaterialDef(0.10f, 0.12f, 0.16f, metallic = 0.04f, roughness = 0.82f)
        val matSilver = MaterialDef(0.82f, 0.85f, 0.88f, metallic = 0.95f, roughness = 0.18f)

        val frameMesh = MeshBuilder().apply {
            addBox(0f, 0.002f, -0.095f, 0.030f, 0.024f, 0.195f)
            // Angled ergonomic pistol grip
            addBoxRotatedX(0f, -0.068f, -0.015f, 0.030f, 0.118f, 0.044f, 0.28f)
            // Trigger guard
            addBox(0f, -0.036f, -0.078f, 0.012f, 0.006f, 0.056f)
            addBox(0f, -0.020f, -0.104f, 0.012f, 0.030f, 0.006f)
            // Under-barrel tactical light rail box
            addBox(0f, -0.018f, -0.148f, 0.026f, 0.018f, 0.056f)
        }.build()

        val suppMesh = MeshBuilder().apply {
            addCylinderZ(0f, 0.024f, -0.405f, -0.192f, 0.0165f, 0.0165f, segments = 18)
            addCylinderZ(0f, 0.024f, -0.215f, -0.192f, 0.0185f, 0.0185f, segments = 16)
        }.build()

        frame = listOf(MeshPart(frameMesh, matPolymer), MeshPart(suppMesh, matSupp))

        val slideMesh = MeshBuilder().apply {
            addBox(0f, 0.026f, -0.090f, 0.029f, 0.028f, 0.205f)
            // Serration ridges
            var sz = 0.002f
            while (sz > -0.045f) {
                addBox(0.0155f, 0.026f, sz, 0.002f, 0.022f, 0.005f)
                addBox(-0.0155f, 0.026f, sz, 0.002f, 0.022f, 0.005f)
                sz -= 0.011f
            }
            // Rear & front raised suppressor-height sights
            addBox(-0.009f, 0.045f, 0.002f, 0.006f, 0.010f, 0.010f)
            addBox(0.009f, 0.045f, 0.002f, 0.006f, 0.010f, 0.010f)
            addBox(0f, 0.045f, -0.184f, 0.005f, 0.010f, 0.009f)
        }.build()
        val dots = MeshBuilder().apply {
            addBox(-0.009f, 0.046f, 0.0075f, 0.003f, 0.003f, 0.002f)
            addBox(0.009f, 0.046f, 0.0075f, 0.003f, 0.003f, 0.002f)
            addBox(0f, 0.046f, -0.179f, 0.003f, 0.003f, 0.002f)
        }.build()
        slide = listOf(MeshPart(slideMesh, matSlide), MeshPart(dots, matTritium))

        val magMesh = MeshBuilder().apply {
            addBoxRotatedX(0f, -0.078f, -0.016f, 0.022f, 0.115f, 0.036f, 0.28f)
            addBoxRotatedX(0f, -0.132f, 0.002f, 0.027f, 0.010f, 0.042f, 0.28f)
        }.build()
        val round = MeshBuilder().apply {
            addCylinderZ(0f, -0.018f, -0.036f, -0.002f, 0.005f, 0.003f, segments = 10)
        }.build()
        magazine = listOf(MeshPart(magMesh, matSlide), MeshPart(round, matBrass))

        val rG = MeshBuilder().apply {
            addBoxRotatedX(0.010f, -0.068f, -0.008f, 0.046f, 0.068f, 0.066f, 0.28f)
            addCylinderZ(0.034f, -0.112f, 0.038f, 0.28f, 0.032f, 0.044f, segments = 12)
        }.build()
        val lG = MeshBuilder().apply {
            addBoxRotatedX(-0.022f, -0.072f, -0.018f, 0.034f, 0.062f, 0.068f, 0.26f)
            addCylinderZ(-0.068f, -0.118f, 0.020f, 0.26f, 0.032f, 0.044f, segments = 12)
        }.build()
        val lWatch = MeshBuilder().apply {
            addCylinderZ(-0.048f, -0.100f, 0.024f, 0.044f, 0.034f, 0.034f, segments = 12)
        }.build()
        rightHand = listOf(MeshPart(rG, matGlove), MeshPart(MeshBuilder().apply {
            addCylinderZ(0.042f, -0.125f, 0.095f, 0.30f, 0.038f, 0.046f, segments = 10)
        }.build(), matSuit))
        leftHand = listOf(MeshPart(lG, matGlove), MeshPart(lWatch, matSilver))
    }

    fun release() {
        frame.forEach { it.release() }
        slide.forEach { it.release() }
        magazine.forEach { it.release() }
        rightHand.forEach { it.release() }
        leftHand.forEach { it.release() }
    }
}

/**
 * Curved Tactical Karambit Blade for stealth melee & stylish spy spin-draw animations.
 */
class KarambitRig(tex: ProceduralTextures) {
    val knifeParts: List<MeshPart>
    val hand: List<MeshPart>

    init {
        val matBlade = MaterialDef(0.76f, 0.80f, 0.85f, metallic = 0.96f, roughness = 0.16f, textureId = tex.gunmetal)
        val matHandle = MaterialDef(0.16f, 0.17f, 0.18f, metallic = 0.15f, roughness = 0.65f, textureId = tex.polymer)
        val matAccent = MaterialDef(0.85f, 0.60f, 0.14f, metallic = 0.90f, roughness = 0.25f)
        val matGlove = MaterialDef(0.14f, 0.14f, 0.15f, metallic = 0.05f, roughness = 0.78f, textureId = tex.polymer)
        val matSuit = MaterialDef(0.10f, 0.12f, 0.16f, metallic = 0.04f, roughness = 0.82f)

        // Swept curved hawk-bill blade profile
        val bladeProfile = listOf(
            floatArrayOf(0.02f, -0.02f),
            floatArrayOf(0.07f, -0.08f),
            floatArrayOf(0.11f, -0.15f),
            floatArrayOf(0.11f, -0.22f),
            floatArrayOf(0.06f, -0.27f),
            floatArrayOf(0.08f, -0.19f),
            floatArrayOf(0.07f, -0.13f),
            floatArrayOf(0.02f, -0.06f)
        )
        val blade = MeshBuilder().apply {
            addExtrudedYZ(bladeProfile, 0f, 0.0045f)
        }.build()

        // Contoured handle & finger ring
        val handleProfile = listOf(
            floatArrayOf(-0.02f, 0.08f),
            floatArrayOf(0.01f, 0.03f),
            floatArrayOf(0.03f, -0.02f),
            floatArrayOf(0.00f, -0.04f),
            floatArrayOf(-0.03f, 0.02f),
            floatArrayOf(-0.05f, 0.07f)
        )
        val handle = MeshBuilder().apply {
            addExtrudedYZ(handleProfile, 0f, 0.011f)
        }.build()

        // Finger ring constructed from radial boxes
        val ring = MeshBuilder().apply {
            val segs = 14
            for (i in 0 until segs) {
                val a = i * (2f * Math.PI.toFloat() / segs)
                addBox(0f, -0.048f + sin(a) * 0.022f, 0.095f + cos(a) * 0.022f, 0.010f, 0.009f, 0.009f)
            }
        }.build()

        knifeParts = listOf(
            MeshPart(blade, matBlade),
            MeshPart(handle, matHandle),
            MeshPart(ring, matAccent)
        )

        hand = listOf(
            MeshPart(MeshBuilder().apply {
                addBox(0f, -0.015f, 0.048f, 0.048f, 0.058f, 0.078f)
            }.build(), matGlove),
            MeshPart(MeshBuilder().apply {
                addCylinderZ(0.042f, -0.078f, 0.08f, 0.34f, 0.036f, 0.048f, segments = 12)
            }.build(), matSuit)
        )
    }

    fun release() {
        knifeParts.forEach { it.release() }
        hand.forEach { it.release() }
    }
}
