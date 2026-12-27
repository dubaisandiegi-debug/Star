package com.example.game.gl

import kotlin.math.cos
import kotlin.math.sin

/**
 * Realistic, true-scale articulated 3D weapon rigs (M4A1 SOPMOD II, USP-S Tactical, Karambit).
 * Deep parkerized charcoal gunmetal, brushed steel edges, slotted birdcage flash hider,
 * machined Picatinny teeth, tactical weapon light, sculpted EOTech EXPS3, and segmented gloved fingers.
 */
class M4A1Rig(tex: ProceduralTextures) {
    val receiverBody: List<MeshPart>
    val boltCatch: List<MeshPart>
    val magazine: List<MeshPart>
    val boltCarrier: MeshPart
    val chargingHandle: MeshPart
    val dustCover: MeshPart
    val trigger: MeshPart
    val suppressor: MeshPart
    val glassPanel: MeshPart
    val holoReticleQuad: Mesh
    val muzzleTipUnsuppressed = floatArrayOf(0f, 0.014f, -0.595f)
    val muzzleTipSuppressed = floatArrayOf(0f, 0.014f, -0.745f)

    val rightHand: List<MeshPart>
    val leftHand: List<MeshPart>

    init {
        val matParkerized = MaterialDef(0.145f, 0.155f, 0.172f, metallic = 0.86f, roughness = 0.36f, textureId = tex.gunmetal, uvScaleX = 2.5f, uvScaleY = 2.5f, bumpStrength = 0.44f)
        val matRecessed = MaterialDef(0.075f, 0.080f, 0.090f, metallic = 0.72f, roughness = 0.48f, textureId = tex.gunmetal, uvScaleX = 2f, uvScaleY = 2f, bumpStrength = 0.32f)
        val matMachinedSteel = MaterialDef(0.35f, 0.37f, 0.42f, metallic = 0.92f, roughness = 0.24f, textureId = tex.gunmetal, uvScaleX = 3f, uvScaleY = 1.5f, bumpStrength = 0.30f)
        val matBrightSteel = MaterialDef(0.62f, 0.66f, 0.72f, metallic = 0.96f, roughness = 0.18f, textureId = tex.gunmetal, uvScaleX = 2f, uvScaleY = 2f, bumpStrength = 0.22f)
        val matBarrelDark = MaterialDef(0.13f, 0.14f, 0.16f, metallic = 0.90f, roughness = 0.28f, textureId = tex.gunmetal, bumpStrength = 0.28f)
        val matPolymer = MaterialDef(0.12f, 0.125f, 0.135f, metallic = 0.06f, roughness = 0.74f, textureId = tex.polymer, uvScaleX = 2.8f, uvScaleY = 2.8f, bumpStrength = 0.48f)
        val matRubberButton = MaterialDef(0.055f, 0.060f, 0.068f, metallic = 0.02f, roughness = 0.88f, textureId = tex.polymer, uvScaleX = 3f, uvScaleY = 3f, bumpStrength = 0.38f)
        val matNvButton = MaterialDef(0.14f, 0.56f, 0.28f, metallic = 0.14f, roughness = 0.45f, emissive = 0.24f, emissiveR = 0.12f, emissiveG = 0.65f, emissiveB = 0.25f)
        val matMarkings = MaterialDef(0.84f, 0.86f, 0.88f, metallic = 0.10f, roughness = 0.48f)
        val matRedAccent = MaterialDef(0.78f, 0.14f, 0.12f, metallic = 0.25f, roughness = 0.38f)
        val matCoyoteTan = MaterialDef(0.45f, 0.38f, 0.27f, metallic = 0.10f, roughness = 0.60f, textureId = tex.polymer, bumpStrength = 0.34f)
        val matEotechHood = MaterialDef(0.92f, 0.92f, 0.94f, metallic = 0.60f, roughness = 0.38f, textureId = tex.eotechHood, bumpStrength = 0.30f)
        val matChrome = MaterialDef(0.78f, 0.81f, 0.86f, metallic = 0.96f, roughness = 0.15f, textureId = tex.gunmetal, bumpStrength = 0.18f)
        val matBrass = MaterialDef(0.88f, 0.68f, 0.22f, metallic = 0.96f, roughness = 0.18f)
        val matGlove = MaterialDef(0.92f, 0.90f, 0.86f, metallic = 0.02f, roughness = 0.82f, textureId = tex.gloveOlive, uvScaleX = 1.5f, uvScaleY = 1.5f, bumpStrength = 0.46f)
        val matKnuckle = MaterialDef(0.28f, 0.27f, 0.22f, metallic = 0.12f, roughness = 0.58f, textureId = tex.polymer)
        val matSuit = MaterialDef(0.92f, 0.92f, 0.88f, metallic = 0.02f, roughness = 0.86f, textureId = tex.camoSleeve, uvScaleX = 2f, uvScaleY = 2f, bumpStrength = 0.28f)
        val matSkin = MaterialDef(0.68f, 0.52f, 0.42f, metallic = 0.0f, roughness = 0.68f)
        val matWatchSteel = MaterialDef(0.70f, 0.74f, 0.78f, metallic = 0.94f, roughness = 0.20f)
        val matLaserGreen = MaterialDef(0.1f, 0.95f, 0.4f, metallic = 0.2f, roughness = 0.2f, emissive = 2.6f, emissiveR = 0.18f, emissiveG = 1f, emissiveB = 0.42f)
        val matTorchLens = MaterialDef(0.88f, 0.94f, 1.0f, metallic = 0.1f, roughness = 0.1f, emissive = 1.6f, emissiveR = 0.85f, emissiveG = 0.92f, emissiveB = 1.0f)

        // 1. Forged Upper & Lower Receiver + Sculpted EOTech EXPS3 + KAC Sight Base
        val receiver = MeshBuilder().apply {
            // Main forged upper receiver + chamfered top shoulders
            addBox(0f, 0.018f, -0.055f, 0.036f, 0.034f, 0.210f)
            addBox(0f, 0.038f, -0.055f, 0.026f, 0.008f, 0.208f) // Picatinny top spine
            addCylinderZ(0f, 0.036f, -0.158f, 0.048f, 0.0170f, 0.0170f, segments = 16)
            // Lower receiver + flared beveled magwell & fence ribs
            addBox(0f, -0.015f, -0.042f, 0.034f, 0.030f, 0.182f)
            addBox(0f, -0.038f, -0.102f, 0.038f, 0.030f, 0.070f)
            addBox(0f, -0.051f, -0.102f, 0.042f, 0.006f, 0.074f) // Magwell flare lip
            addBox(-0.0185f, -0.033f, -0.102f, 0.003f, 0.004f, 0.062f) // Left magwell grip rib 1
            addBox(-0.0185f, -0.042f, -0.102f, 0.003f, 0.004f, 0.062f) // Left magwell grip rib 2
            // Trigger guard & bow
            addBox(0f, -0.055f, -0.015f, 0.011f, 0.005f, 0.056f)
            addBoxRotatedX(0f, -0.043f, 0.013f, 0.011f, 0.026f, 0.006f, -0.25f)
            // Shell deflector & forward assist housing
            addBoxRotatedX(0.022f, 0.018f, -0.004f, 0.011f, 0.016f, 0.020f, 0.3f)
            addCylinderZ(0.024f, 0.016f, 0.016f, 0.050f, 0.0075f, 0.0095f, segments = 10)
            // Buffer tube castle nut & receiver endplate
            addBox(0f, 0.010f, 0.046f, 0.036f, 0.036f, 0.007f)
            addCylinderZ(0f, 0.015f, 0.048f, 0.068f, 0.0205f, 0.0205f, segments = 16)
            // EOTech EXPS3 raised QD riser base & rear sculpted button bezel facing shooter
            addBox(0f, 0.055f, -0.095f, 0.044f, 0.011f, 0.086f)
            addBoxRotatedX(0f, 0.063f, -0.056f, 0.034f, 0.013f, 0.016f, -0.35f)
            // Folded rear KAC 300m iron sight base
            addBox(0f, 0.051f, 0.016f, 0.028f, 0.009f, 0.026f)
        }.build()

        // Dark recessed panel lines, bolt-catch pocket well, and optical lens shroud
        val recessedDetails = MeshBuilder().apply {
            // Upper/lower receiver parting seam groove on both sides
            addBox(0f, 0.0005f, -0.050f, 0.0365f, 0.0024f, 0.175f)
            // Recessed bolt catch pocket on left receiver (-X)
            addBox(-0.0185f, -0.002f, -0.062f, 0.003f, 0.026f, 0.024f)
            // Ejection port recess & handguard side vent slots
            addBox(0.0175f, 0.017f, -0.058f, 0.002f, 0.016f, 0.064f)
            // EOTech inner sight window bezel + rear button pocket frame
            addBox(0f, 0.079f, -0.106f, 0.038f, 0.034f, 0.006f)
            addBoxRotatedX(0f, 0.0645f, -0.0545f, 0.027f, 0.009f, 0.011f, -0.35f)
            // Daniel Defense RIS II cooling holes along left & right handguard flats
            var hz = -0.190f
            while (hz > -0.400f) {
                addBox(-0.0245f, 0.027f, hz, 0.002f, 0.006f, 0.014f)
                addBox(0.0245f, 0.027f, hz, 0.002f, 0.006f, 0.014f)
                hz -= 0.026f
            }
        }.build()

        // Separate EOTech EXPS3 protective hood with beveled shoulder rails & Torx bolts
        val eotechHoodMesh = MeshBuilder().apply {
            addBox(-0.021f, 0.079f, -0.095f, 0.0045f, 0.038f, 0.072f)
            addBox(0.021f, 0.079f, -0.095f, 0.0045f, 0.038f, 0.072f)
            addBox(-0.0175f, 0.097f, -0.095f, 0.009f, 0.006f, 0.072f) // Left chamfer
            addBox(0.0175f, 0.097f, -0.095f, 0.009f, 0.006f, 0.072f)  // Right chamfer
            addBox(0f, 0.100f, -0.095f, 0.036f, 0.0050f, 0.072f)
            addBox(0f, 0.068f, -0.144f, 0.040f, 0.028f, 0.026f)
            addCylinderZ(0.023f, 0.064f, -0.106f, -0.090f, 0.005f, 0.005f, segments = 10)
        }.build()

        // 2. Machined Steel Detail Hardware (Picatinny teeth, selectors, turrets, QD lever, KAC drum, flashlight)
        val steelDetails = MeshBuilder().apply {
            var rz = 0.036f
            while (rz > -0.415f) {
                if (rz > -0.045f || rz < -0.145f) {
                    addBox(0f, 0.047f, rz, 0.021f, 0.0045f, 0.0075f)
                }
                if (rz < -0.165f) {
                    addBox(0f, -0.019f, rz, 0.021f, 0.004f, 0.0075f)
                }
                rz -= 0.020f
            }
            // Front & rear takedown/pivot pins
            addBox(0f, -0.018f, 0.032f, 0.041f, 0.0075f, 0.0075f)
            addBox(0f, -0.022f, -0.062f, 0.041f, 0.0075f, 0.0075f)
            // Forward assist serrated plunger cap
            addCylinderZ(0.024f, 0.016f, 0.049f, 0.056f, 0.0068f, 0.0068f, segments = 10)
            // Ambidextrous fire selector hubs & levers (SAFE / SEMI / AUTO)
            addCylinderZ(-0.018f, -0.012f, 0.010f, 0.022f, 0.0058f, 0.0058f, segments = 12)
            addBoxRotatedX(-0.0225f, -0.012f, 0.021f, 0.0060f, 0.0060f, 0.021f, -0.18f)
            addBoxRotatedX(0.0215f, -0.012f, 0.020f, 0.0052f, 0.0052f, 0.017f, -0.18f)
            // Serrated mag release button + left catch bar
            addBox(0.020f, -0.014f, -0.072f, 0.0065f, 0.011f, 0.017f)
            addBox(-0.019f, -0.014f, -0.072f, 0.0045f, 0.0075f, 0.018f)
            // EOTech EXPS3 left QD throw lever + battery cap + right windage/elevation turrets
            addBox(-0.025f, 0.056f, -0.095f, 0.0055f, 0.009f, 0.034f)
            addBox(-0.027f, 0.056f, -0.080f, 0.007f, 0.009f, 0.010f)
            addBox(0.024f, 0.073f, -0.082f, 0.0045f, 0.009f, 0.009f) // elevation turret
            addBox(0.024f, 0.073f, -0.104f, 0.0045f, 0.009f, 0.009f) // windage turret
            addCylinderZ(0.022f, 0.068f, -0.156f, -0.132f, 0.0075f, 0.0075f, segments = 12) // battery cap
            // Folded KAC rear sight knurled elevation drum & peep aperture
            addCylinderY(0f, 0.055f, 0.062f, 0.012f, 0.0080f, 0.0080f, segments = 14)
            addBox(0f, 0.058f, 0.024f, 0.013f, 0.0075f, 0.0085f)
            // Daniel Defense RIS II 6-bolt barrel nut clamp collar screws
            addBox(-0.014f, 0.029f, -0.156f, 0.005f, 0.005f, 0.008f)
            addBox(0.014f, 0.029f, -0.156f, 0.005f, 0.005f, 0.008f)
            addBox(-0.014f, 0.003f, -0.156f, 0.005f, 0.005f, 0.008f)
            addBox(0.014f, 0.003f, -0.156f, 0.005f, 0.005f, 0.008f)
            // Bolt catch pivot boss housing on left receiver
            addBox(-0.0205f, -0.003f, -0.062f, 0.0055f, 0.021f, 0.015f)
            // SureFire Scout tactical flashlight on left rail (-X) + M-LOK clamp mounts
            addBox(-0.030f, 0.016f, -0.320f, 0.008f, 0.012f, 0.045f)
            addCylinderZ(-0.036f, 0.016f, -0.415f, -0.285f, 0.011f, 0.010f, segments = 14)
            addCylinderZ(-0.036f, 0.016f, -0.432f, -0.415f, 0.014f, 0.012f, segments = 14)
            addCylinderZ(-0.036f, 0.016f, -0.286f, -0.270f, 0.0125f, 0.0115f, segments = 12)
        }.build()

        // Bright brushed steel accents (turret faces, anti-walk pins, selector pins, PEQ-15 dial ticks, hood bolts)
        val brightDetails = MeshBuilder().apply {
            // Anti-walk hammer & trigger pins + hex caps on left receiver
            addBox(0f, -0.022f, -0.028f, 0.0375f, 0.0050f, 0.0050f)
            addBox(0f, -0.022f, -0.048f, 0.0375f, 0.0050f, 0.0050f)
            addBox(-0.0185f, -0.022f, -0.028f, 0.002f, 0.0075f, 0.0075f)
            addBox(-0.0185f, -0.022f, -0.048f, 0.002f, 0.0075f, 0.0075f)
            // Receiver selector stop pins & hub screw
            addBox(-0.020f, -0.004f, 0.008f, 0.004f, 0.0032f, 0.0032f)
            addBox(-0.020f, -0.003f, 0.016f, 0.004f, 0.0032f, 0.0032f)
            addBox(-0.020f, -0.004f, 0.024f, 0.004f, 0.0032f, 0.0032f)
            addBox(-0.0215f, -0.012f, 0.016f, 0.0025f, 0.0042f, 0.0042f)
            // EOTech side Torx hood screws + turret dial caps + QD lock tab
            addBox(-0.0235f, 0.068f, -0.072f, 0.002f, 0.005f, 0.005f)
            addBox(-0.0235f, 0.068f, -0.118f, 0.002f, 0.005f, 0.005f)
            addBox(0.0255f, 0.073f, -0.082f, 0.002f, 0.006f, 0.006f)
            addBox(0.0255f, 0.073f, -0.104f, 0.002f, 0.006f, 0.006f)
            addBox(-0.0285f, 0.056f, -0.095f, 0.003f, 0.005f, 0.008f)
            // PEQ-15 top zero turret caps & mode dial pointer + mode detents
            addCylinderY(0.014f, 0.046f, 0.050f, -0.378f, 0.0042f, 0.0042f, segments = 10)
            addCylinderY(0.034f, 0.046f, 0.050f, -0.378f, 0.0042f, 0.0042f, segments = 10)
            addBox(0.024f, 0.0518f, -0.359f, 0.0030f, 0.0028f, 0.014f)
            // Pressure pad rail-clamp cross-bolts
            addBox(-0.010f, 0.0500f, -0.256f, 0.0045f, 0.0028f, 0.0045f)
            addBox(0.010f, 0.0500f, -0.256f, 0.0045f, 0.0028f, 0.0045f)
            addBox(-0.010f, 0.0500f, -0.304f, 0.0045f, 0.0028f, 0.0045f)
            addBox(0.010f, 0.0500f, -0.304f, 0.0045f, 0.0028f, 0.0045f)
            // KAC sight range index collar
            addBox(0f, 0.0625f, 0.012f, 0.0025f, 0.002f, 0.009f)
        }.build()

        // Crisp white etched markings & button arrow icons (EOTech ▲/▼ caps, PEQ-15 mode ticks, selector ticks)
        val markingsMesh = MeshBuilder().apply {
            // EOTech ▲ (Up) and ▼ (Down) white tactile arrow chevrons on top of rear rubber buttons
            addBoxRotatedX(-0.009f, 0.0695f, -0.0545f, 0.0038f, 0.0014f, 0.0042f, -0.35f)
            addBoxRotatedX(0.009f, 0.0695f, -0.0545f, 0.0038f, 0.0014f, 0.0042f, -0.35f)
            // PEQ-15 mode index markers around rotary dial
            addBox(0.015f, 0.0472f, -0.354f, 0.0022f, 0.0016f, 0.0022f)
            addBox(0.018f, 0.0472f, -0.365f, 0.0022f, 0.0016f, 0.0022f)
            addBox(0.030f, 0.0472f, -0.365f, 0.0022f, 0.0016f, 0.0022f)
            addBox(0.033f, 0.0472f, -0.354f, 0.0022f, 0.0016f, 0.0022f)
            // Top Picatinny T-slot white index marks (every 4th rail slot)
            addBox(0.009f, 0.0494f, -0.024f, 0.0022f, 0.0008f, 0.0032f)
            addBox(0.009f, 0.0494f, -0.184f, 0.0022f, 0.0008f, 0.0032f)
            addBox(0.009f, 0.0494f, -0.244f, 0.0022f, 0.0008f, 0.0032f)
            // Left receiver SAFE / SEMI / AUTO engraved selector lines
            addBox(-0.0176f, -0.002f, 0.016f, 0.0012f, 0.0055f, 0.0018f)
            addBox(-0.0176f, -0.012f, 0.002f, 0.0012f, 0.0018f, 0.0055f)
        }.build()

        // High-contrast tactile rubber buttons (EOTech Up/Down, PEQ-15 top Fire button, ModButton/TAPS Dual Rail Pad + cable)
        val rubberButtons = MeshBuilder().apply {
            // EOTech EXPS3 rear Up (▲) & Down (▼) raised rubberized buttons facing shooter
            addBoxRotatedX(-0.009f, 0.0668f, -0.055f, 0.0074f, 0.0058f, 0.0090f, -0.35f)
            addBoxRotatedX(0.009f, 0.0668f, -0.055f, 0.0074f, 0.0058f, 0.0090f, -0.35f)
            // PEQ-15 large top FIRE activation button (surrounded by guard wings)
            addCylinderY(0.024f, 0.046f, 0.0525f, -0.334f, 0.0082f, 0.0082f, segments = 14)
            // PEQ-15 top rotary mode selector dial base
            addCylinderY(0.024f, 0.046f, 0.0510f, -0.358f, 0.0076f, 0.0076f, segments = 12)
            // Top-rail Unity TAPS / ModButton Dual Pressure Switch Pad (3 tactile ribs + domed button)
            addBox(0f, 0.0495f, -0.280f, 0.024f, 0.0058f, 0.064f)
            addBox(0f, 0.0538f, -0.262f, 0.016f, 0.0038f, 0.0050f) // rib 1
            addBox(0f, 0.0538f, -0.269f, 0.016f, 0.0038f, 0.0050f) // rib 2
            addBox(0f, 0.0538f, -0.276f, 0.016f, 0.0038f, 0.0050f) // rib 3
            addCylinderY(0f, 0.0515f, 0.0562f, -0.295f, 0.0080f, 0.0080f, segments = 12) // front domed constant button
            // Pressure switch lead cable routing into PEQ-15 & left Scout light
            addBox(0.014f, 0.047f, -0.313f, 0.0045f, 0.0045f, 0.024f)
            addBox(-0.022f, 0.033f, -0.278f, 0.018f, 0.0045f, 0.0045f)
        }.build()

        // Distinctive green-anodized/rubber NV (Night Vision) button in center of EOTech rear pad
        val nvButtonMesh = MeshBuilder().apply {
            addBoxRotatedX(0f, 0.0676f, -0.055f, 0.0068f, 0.0062f, 0.0080f, -0.35f)
        }.build()

        // Red safety/fire witness accents (PEQ-15 safety screw / EOTech & selector red index)
        val redAccentMesh = MeshBuilder().apply {
            addBox(-0.0176f, -0.005f, 0.026f, 0.0014f, 0.0032f, 0.0032f) // AUTO red selector dot
            addBox(0.024f, 0.0528f, -0.334f, 0.0042f, 0.0014f, 0.0042f) // PEQ-15 FIRE tactile dot
        }.build()

        // Dedicated articulated MARITIME / PING-PONG BOLT CATCH PADDLE (animated & unmistakably visible during reload!)
        val boltCatchBase = MeshBuilder().apply {
            // Extended tactical Maritime bolt catch upper & lower paddles on left receiver
            addBox(-0.0235f, 0.007f, -0.062f, 0.0075f, 0.018f, 0.020f)
            addBox(-0.0225f, -0.011f, -0.062f, 0.0065f, 0.014f, 0.014f)
            addBox(-0.0245f, 0.014f, -0.062f, 0.0070f, 0.0045f, 0.018f) // Top beveled thumb shelf
        }.build()
        val boltCatchRibs = MeshBuilder().apply {
            // Bright brushed steel machined serrations & catch roll-pin so the paddle stands out unmistakably!
            addBox(-0.0276f, 0.012f, -0.062f, 0.0026f, 0.0034f, 0.017f)
            addBox(-0.0276f, 0.007f, -0.062f, 0.0026f, 0.0034f, 0.017f)
            addBox(-0.0276f, 0.002f, -0.062f, 0.0026f, 0.0034f, 0.017f)
            addBox(-0.0276f, -0.003f, -0.062f, 0.0026f, 0.0034f, 0.015f)
            addBox(-0.0262f, -0.011f, -0.062f, 0.0026f, 0.007f, 0.010f)
        }.build()
        boltCatch = listOf(
            MeshPart(boltCatchBase, matMachinedSteel),
            MeshPart(boltCatchRibs, matBrightSteel)
        )

        // 3. Daniel Defense RIS II Quad-Rail Handguard
        val handguard = MeshBuilder().apply {
            addCylinderZ(0f, 0.016f, -0.422f, -0.155f, 0.0255f, 0.0275f, segments = 8)
            addBox(0f, 0.041f, -0.288f, 0.020f, 0.009f, 0.268f)
            addBox(0f, -0.014f, -0.288f, 0.020f, 0.009f, 0.268f)
            addBox(0.027f, 0.016f, -0.288f, 0.009f, 0.019f, 0.268f)
            addBox(-0.027f, 0.016f, -0.288f, 0.009f, 0.019f, 0.268f)
            addCylinderZ(0f, 0.016f, -0.168f, -0.145f, 0.0305f, 0.0305f, segments = 16)
            // Classic A2 triangle front sight tower + sling loop
            addBox(0f, 0.039f, -0.440f, 0.016f, 0.036f, 0.036f)
            addBoxRotatedX(0f, 0.056f, -0.456f, 0.012f, 0.040f, 0.010f, -0.34f)
            addBox(-0.009f, 0.068f, -0.440f, 0.003f, 0.018f, 0.012f)
            addBox(0.009f, 0.068f, -0.440f, 0.003f, 0.018f, 0.012f)
            addBox(0f, 0.066f, -0.440f, 0.003f, 0.012f, 0.003f)
        }.build()

        // 4. Stepped Heavy Barrel + Slotted A2 Birdcage Flash Hider + Stainless Gas Tube
        val barrel = MeshBuilder().apply {
            addCylinderZ(0f, 0.015f, 0.066f, 0.275f, 0.0155f, 0.0155f, segments = 16)
            addCylinderZ(0f, 0.014f, -0.545f, -0.155f, 0.0095f, 0.0115f, segments = 16)
            addCylinderZ(0f, 0.014f, -0.508f, -0.484f, 0.0080f, 0.0080f, segments = 14)
            addBox(0f, 0.020f, -0.365f, 0.018f, 0.026f, 0.026f)
            addCylinderZ(0f, 0.014f, -0.558f, -0.542f, 0.0125f, 0.0120f, segments = 14)
            addCylinderZ(0f, 0.014f, -0.598f, -0.586f, 0.0125f, 0.0125f, segments = 14)
            for (i in 0 until 5) {
                val a = i * (2f * Math.PI.toFloat() / 5f)
                addBox(cos(a) * 0.0105f, 0.014f + sin(a) * 0.0105f, -0.572f, 0.0042f, 0.0042f, 0.030f)
            }
        }.build()

        val gasTube = MeshBuilder().apply {
            addCylinderZ(0f, 0.031f, -0.365f, -0.155f, 0.0028f, 0.0028f, segments = 8)
        }.build()

        // 5. Matte Stippled Polymer Furniture (LMT SOPMOD Stock, Ergonomic Grip, Stubby Foregrip)
        val polymer = MeshBuilder().apply {
            addBoxRotatedX(0f, -0.086f, 0.032f, 0.026f, 0.102f, 0.040f, 0.36f)
            addBox(0f, -0.036f, 0.042f, 0.026f, 0.018f, 0.024f)
            addBoxRotatedX(0f, -0.062f, -0.312f, 0.026f, 0.086f, 0.034f, -0.14f)
            addBox(0f, 0.008f, 0.258f, 0.034f, 0.038f, 0.145f)
            addCylinderZ(-0.020f, 0.015f, 0.185f, 0.334f, 0.013f, 0.015f, segments = 12)
            addCylinderZ(0.020f, 0.015f, 0.185f, 0.334f, 0.013f, 0.015f, segments = 12)
            addBoxRotatedX(0f, -0.046f, 0.268f, 0.028f, 0.072f, 0.118f, -0.22f)
            addBox(0f, -0.034f, 0.338f, 0.044f, 0.124f, 0.016f)
        }.build()

        // 6. Coyote Tan PEQ-15 (with button guard ribs & dual front emitter housings) & Rail Covers
        val coyote = MeshBuilder().apply {
            addBox(0.024f, 0.036f, -0.352f, 0.036f, 0.021f, 0.084f)
            addBox(0.011f, 0.0485f, -0.334f, 0.005f, 0.005f, 0.024f)
            addBox(0.037f, 0.0485f, -0.334f, 0.005f, 0.005f, 0.024f)
            addCylinderZ(0.034f, 0.038f, -0.398f, -0.370f, 0.0068f, 0.0068f, segments = 10)
            addCylinderZ(0.015f, 0.038f, -0.398f, -0.370f, 0.0062f, 0.0062f, segments = 10)
            addBox(-0.034f, 0.016f, -0.235f, 0.006f, 0.016f, 0.095f)
            addBox(0.034f, 0.016f, -0.255f, 0.006f, 0.016f, 0.115f)
        }.build()

        val peqLens = MeshBuilder().apply {
            addCylinderZ(0.034f, 0.038f, -0.400f, -0.397f, 0.0048f, 0.0048f, segments = 10)
            addBox(0.024f, 0.0475f, -0.312f, 0.0052f, 0.0036f, 0.0028f)
        }.build()
        val torchLens = MeshBuilder().apply {
            addCylinderZ(-0.036f, 0.016f, -0.434f, -0.431f, 0.011f, 0.011f, segments = 12)
        }.build()

        receiverBody = listOf(
            MeshPart(receiver, matParkerized),
            MeshPart(recessedDetails, matRecessed),
            MeshPart(eotechHoodMesh, matEotechHood),
            MeshPart(steelDetails, matMachinedSteel),
            MeshPart(brightDetails, matBrightSteel),
            MeshPart(markingsMesh, matMarkings),
            MeshPart(rubberButtons, matRubberButton),
            MeshPart(nvButtonMesh, matNvButton),
            MeshPart(redAccentMesh, matRedAccent),
            MeshPart(handguard, matParkerized),
            MeshPart(barrel, matBarrelDark),
            MeshPart(gasTube, matChrome),
            MeshPart(polymer, matPolymer),
            MeshPart(coyote, matCoyoteTan),
            MeshPart(peqLens, matLaserGreen),
            MeshPart(torchLens, matTorchLens)
        ).sortedBy { it.material.textureId }

        // 7. Curved PMAG / STANAG 30-rd Magazine with visible 5.56 brass rounds
        val magProfile = listOf(
            floatArrayOf(-0.024f, -0.072f),
            floatArrayOf(-0.024f, -0.130f),
            floatArrayOf(-0.095f, -0.135f),
            floatArrayOf(-0.156f, -0.151f),
            floatArrayOf(-0.204f, -0.174f),
            floatArrayOf(-0.193f, -0.114f),
            floatArrayOf(-0.140f, -0.092f),
            floatArrayOf(-0.088f, -0.076f)
        )
        val magMesh = MeshBuilder().apply {
            addExtrudedYZ(magProfile, 0f, 0.0125f)
            addBoxRotatedX(0f, -0.201f, -0.144f, 0.029f, 0.009f, 0.068f, 0.34f)
            addBox(0.0135f, -0.105f, -0.105f, 0.0025f, 0.08f, 0.011f)
            addBox(-0.0135f, -0.105f, -0.105f, 0.0025f, 0.08f, 0.011f)
        }.build()
        val brassRounds = MeshBuilder().apply {
            addCylinderZ(-0.0045f, -0.020f, -0.126f, -0.074f, 0.0046f, 0.0020f, segments = 10)
            addCylinderZ(0.0045f, -0.020f, -0.126f, -0.074f, 0.0046f, 0.0020f, segments = 10)
        }.build()
        magazine = listOf(MeshPart(magMesh, matPolymer), MeshPart(brassRounds, matBrass))

        // 8. Reciprocating Chrome Bolt Carrier Group
        boltCarrier = MeshPart(
            MeshBuilder().apply {
                addBox(0.014f, 0.017f, -0.056f, 0.014f, 0.019f, 0.066f)
                addCylinderZ(0.019f, 0.017f, -0.070f, -0.042f, 0.0045f, 0.0045f, segments = 10)
            }.build(),
            matChrome
        )

        // 9. Animated T-Charging Handle with Raptor-style serrated left latch
        chargingHandle = MeshPart(
            MeshBuilder().apply {
                addBox(0f, 0.040f, 0.028f, 0.011f, 0.006f, 0.062f)
                addBox(0f, 0.040f, 0.058f, 0.054f, 0.009f, 0.012f)
                addBox(-0.024f, 0.040f, 0.050f, 0.010f, 0.0085f, 0.020f)
                addBox(-0.0295f, 0.040f, 0.050f, 0.002f, 0.0065f, 0.016f)
            }.build(),
            matBrightSteel
        )

        // 10. Hinged Dust Cover
        dustCover = MeshPart(
            MeshBuilder().apply {
                addBox(0.0195f, 0.017f, -0.058f, 0.0025f, 0.017f, 0.062f)
            }.build(),
            matMachinedSteel
        )

        // 11. Curved Match Trigger
        trigger = MeshPart(
            MeshBuilder().apply {
                addBoxRotatedX(0f, -0.040f, -0.004f, 0.006f, 0.024f, 0.007f, -0.22f)
            }.build(),
            matMachinedSteel
        )

        // 12. SureFire SOCOM556 Suppressor with machined baffle rings
        suppressor = MeshPart(
            MeshBuilder().apply {
                addCylinderZ(0f, 0.014f, -0.590f, -0.548f, 0.021f, 0.021f, segments = 20)
                addCylinderZ(0f, 0.014f, -0.742f, -0.590f, 0.0185f, 0.019f, segments = 22)
                addCylinderZ(0f, 0.014f, -0.748f, -0.742f, 0.015f, 0.0175f, segments = 18)
            }.build(),
            matCoyoteTan
        )

        val glassMesh = MeshBuilder().apply {
            addQuad(-0.019f, 0.062f, -0.096f, 0.019f, 0.062f, -0.096f, 0.019f, 0.096f, -0.096f, -0.019f, 0.096f, -0.096f, 0f, 0f, 1f)
        }.build()
        glassPanel = MeshPart(glassMesh, MaterialDef(0.14f, 0.36f, 0.42f, a = 0.22f, metallic = 0.25f, roughness = 0.06f))
        holoReticleQuad = MeshBuilder().apply {
            addQuad(-0.015f, 0.064f, -0.093f, 0.015f, 0.064f, -0.093f, 0.015f, 0.094f, -0.093f, -0.015f, 0.094f, -0.093f, 0f, 0f, 1f)
        }.build()

        // 13. Sculpted Gloved Right Hand + Segmented Fingers
        val rPalm = MeshBuilder().apply {
            addBoxRotatedX(0.008f, -0.078f, 0.036f, 0.040f, 0.056f, 0.064f, 0.36f)
            for (fi in 0..2) {
                addCylinderZ(0f, -0.072f - fi * 0.014f, -0.004f, 0.022f, 0.0068f, 0.0068f, segments = 8)
            }
            addCylinderZ(-0.016f, -0.042f, -0.014f, 0.026f, 0.0062f, 0.0065f, segments = 8)
        }.build()
        val rKnuck = MeshBuilder().apply {
            addBoxRotatedX(0.022f, -0.068f, 0.018f, 0.012f, 0.042f, 0.024f, 0.36f)
        }.build()
        val rWrist = MeshBuilder().apply {
            addCylinderZ(0.030f, -0.102f, 0.060f, 0.132f, 0.028f, 0.031f, segments = 14)
        }.build()
        val rSleeve = MeshBuilder().apply {
            addCylinderZ(0.054f, -0.130f, 0.122f, 0.38f, 0.038f, 0.047f, segments = 14)
        }.build()
        rightHand = listOf(
            MeshPart(rPalm, matGlove),
            MeshPart(rKnuck, matKnuckle),
            MeshPart(rWrist, matSkin),
            MeshPart(rSleeve, matSuit)
        )

        // 14. Sculpted Gloved Left Hand (C-clamp thumb over bore + segmented fingers + chronograph watch)
        val lPalm = MeshBuilder().apply {
            addBox(-0.010f, -0.060f, -0.308f, 0.040f, 0.048f, 0.058f)
            for (fi in 0..2) {
                addBox(0.012f, -0.044f - fi * 0.014f, -0.312f, 0.024f, 0.011f, 0.036f)
            }
            addCylinderZ(-0.030f, -0.006f, -0.345f, -0.295f, 0.0085f, 0.0095f, segments = 10)
        }.build()
        val lKnuck = MeshBuilder().apply {
            addBox(-0.028f, -0.048f, -0.310f, 0.010f, 0.036f, 0.038f)
        }.build()
        val lWrist = MeshBuilder().apply {
            addCylinderZ(-0.054f, -0.104f, -0.290f, -0.212f, 0.027f, 0.030f, segments = 14)
        }.build()
        val lWatch = MeshBuilder().apply {
            addCylinderZ(-0.058f, -0.106f, -0.264f, -0.242f, 0.032f, 0.032f, segments = 16)
        }.build()
        val lSleeve = MeshBuilder().apply {
            addCylinderZ(-0.108f, -0.168f, -0.225f, 0.08f, 0.037f, 0.048f, segments = 14)
        }.build()
        leftHand = listOf(
            MeshPart(lPalm, matGlove),
            MeshPart(lKnuck, matKnuckle),
            MeshPart(lWrist, matSkin),
            MeshPart(lWatch, matWatchSteel),
            MeshPart(lSleeve, matSuit)
        )
    }

    fun release() {
        receiverBody.forEach { it.release() }
        boltCatch.forEach { it.release() }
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

class UspsRig(tex: ProceduralTextures) {
    val frame: List<MeshPart>
    val slide: List<MeshPart>
    val magazine: List<MeshPart>
    val rightHand: List<MeshPart>
    val leftHand: List<MeshPart>
    val muzzleTip = floatArrayOf(0f, 0.026f, -0.405f)

    init {
        val matPolymer = MaterialDef(0.11f, 0.115f, 0.13f, metallic = 0.08f, roughness = 0.72f, textureId = tex.polymer, bumpStrength = 0.44f)
        val matSlide = MaterialDef(0.22f, 0.24f, 0.28f, metallic = 0.92f, roughness = 0.25f, textureId = tex.gunmetal, bumpStrength = 0.34f)
        val matSteelCtrl = MaterialDef(0.48f, 0.52f, 0.58f, metallic = 0.95f, roughness = 0.20f, textureId = tex.gunmetal, bumpStrength = 0.22f)
        val matRedDot = MaterialDef(0.82f, 0.16f, 0.14f, metallic = 0.20f, roughness = 0.38f)
        val matSupp = MaterialDef(0.10f, 0.11f, 0.12f, metallic = 0.80f, roughness = 0.38f, textureId = tex.gunmetal, bumpStrength = 0.28f)
        val matTritium = MaterialDef(0.2f, 1.0f, 0.55f, emissive = 2.4f, emissiveR = 0.15f, emissiveG = 1.0f, emissiveB = 0.48f)
        val matBrass = MaterialDef(0.86f, 0.66f, 0.22f, metallic = 0.96f, roughness = 0.20f)
        val matGlove = MaterialDef(0.92f, 0.90f, 0.86f, metallic = 0.02f, roughness = 0.82f, textureId = tex.gloveOlive, uvScaleX = 1.5f, uvScaleY = 1.5f, bumpStrength = 0.45f)
        val matSuit = MaterialDef(0.92f, 0.92f, 0.88f, metallic = 0.02f, roughness = 0.86f, textureId = tex.camoSleeve, uvScaleX = 2f, uvScaleY = 2f, bumpStrength = 0.28f)
        val matSilver = MaterialDef(0.72f, 0.76f, 0.80f, metallic = 0.95f, roughness = 0.18f)

        val frameMesh = MeshBuilder().apply {
            addBox(0f, 0.002f, -0.095f, 0.028f, 0.022f, 0.195f)
            addBoxRotatedX(0f, -0.068f, -0.015f, 0.028f, 0.118f, 0.042f, 0.28f)
            addBox(0f, -0.036f, -0.078f, 0.011f, 0.005f, 0.056f)
            addBox(0f, -0.020f, -0.104f, 0.011f, 0.030f, 0.006f)
            addBox(0f, -0.018f, -0.148f, 0.024f, 0.016f, 0.056f)
        }.build()

        // Tactical pistol frame controls (safety/decocker, extended slide release, takedown pin, mag paddle, trigger)
        val frameControls = MeshBuilder().apply {
            addBox(-0.0165f, 0.006f, 0.000f, 0.006f, 0.015f, 0.023f) // thumb safety / decocker lever
            addBox(-0.0165f, 0.009f, -0.060f, 0.005f, 0.0085f, 0.029f) // extended slide stop lever
            addBox(0f, 0.005f, -0.064f, 0.034f, 0.005f, 0.005f) // takedown pin
            addBox(-0.0155f, -0.022f, -0.042f, 0.0055f, 0.0075f, 0.015f) // paddle mag release
            addBoxRotatedX(0f, -0.022f, -0.062f, 0.005f, 0.020f, 0.006f, -0.25f) // curved trigger
        }.build()

        val redSafety = MeshBuilder().apply {
            addBox(-0.0155f, 0.011f, -0.006f, 0.002f, 0.003f, 0.003f)
        }.build()

        val suppMesh = MeshBuilder().apply {
            addCylinderZ(0f, 0.024f, -0.405f, -0.192f, 0.0155f, 0.0155f, segments = 18)
            addCylinderZ(0f, 0.024f, -0.215f, -0.192f, 0.0180f, 0.0180f, segments = 16)
        }.build()

        frame = listOf(
            MeshPart(frameMesh, matPolymer),
            MeshPart(frameControls, matSteelCtrl),
            MeshPart(redSafety, matRedDot),
            MeshPart(suppMesh, matSupp)
        )

        val slideMesh = MeshBuilder().apply {
            addBox(0f, 0.026f, -0.090f, 0.027f, 0.027f, 0.205f)
            var sz = 0.002f
            while (sz > -0.045f) {
                addBox(0.0145f, 0.026f, sz, 0.002f, 0.021f, 0.005f)
                addBox(-0.0145f, 0.026f, sz, 0.002f, 0.021f, 0.005f)
                sz -= 0.011f
            }
            var fz = -0.140f
            while (fz > -0.174f) {
                addBox(0.0145f, 0.026f, fz, 0.002f, 0.019f, 0.0045f)
                addBox(-0.0145f, 0.026f, fz, 0.002f, 0.019f, 0.0045f)
                fz -= 0.011f
            }
            // Rear hammer + extractor bar + suppressor-height iron sights
            addBox(0f, 0.018f, 0.014f, 0.006f, 0.014f, 0.010f)
            addBox(0.014f, 0.030f, -0.088f, 0.003f, 0.006f, 0.032f)
            addBox(-0.009f, 0.045f, 0.002f, 0.005f, 0.010f, 0.010f)
            addBox(0.009f, 0.045f, 0.002f, 0.005f, 0.010f, 0.010f)
            addBox(0f, 0.045f, -0.184f, 0.0045f, 0.010f, 0.009f)
        }.build()
        val dots = MeshBuilder().apply {
            addBox(-0.009f, 0.046f, 0.0075f, 0.003f, 0.003f, 0.002f)
            addBox(0.009f, 0.046f, 0.0075f, 0.003f, 0.003f, 0.002f)
            addBox(0f, 0.046f, -0.179f, 0.003f, 0.003f, 0.002f)
        }.build()
        slide = listOf(MeshPart(slideMesh, matSlide), MeshPart(dots, matTritium))

        val magMesh = MeshBuilder().apply {
            addBoxRotatedX(0f, -0.078f, -0.016f, 0.021f, 0.115f, 0.035f, 0.28f)
            addBoxRotatedX(0f, -0.132f, 0.002f, 0.026f, 0.010f, 0.041f, 0.28f)
        }.build()
        val round = MeshBuilder().apply {
            addCylinderZ(0f, -0.018f, -0.036f, -0.002f, 0.0048f, 0.0025f, segments = 10)
        }.build()
        magazine = listOf(MeshPart(magMesh, matSlide), MeshPart(round, matBrass))

        val rG = MeshBuilder().apply {
            addBoxRotatedX(0.010f, -0.068f, -0.008f, 0.042f, 0.064f, 0.062f, 0.28f)
            addCylinderZ(0.032f, -0.112f, 0.038f, 0.28f, 0.030f, 0.042f, segments = 12)
        }.build()
        val lG = MeshBuilder().apply {
            addBoxRotatedX(-0.020f, -0.072f, -0.018f, 0.032f, 0.058f, 0.064f, 0.26f)
            addCylinderZ(-0.064f, -0.118f, 0.020f, 0.26f, 0.030f, 0.042f, segments = 12)
        }.build()
        val lWatch = MeshBuilder().apply {
            addCylinderZ(-0.046f, -0.100f, 0.024f, 0.044f, 0.032f, 0.032f, segments = 12)
        }.build()
        rightHand = listOf(MeshPart(rG, matGlove), MeshPart(MeshBuilder().apply {
            addCylinderZ(0.040f, -0.125f, 0.095f, 0.30f, 0.036f, 0.044f, segments = 10)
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

class KarambitRig(tex: ProceduralTextures) {
    val knifeParts: List<MeshPart>
    val hand: List<MeshPart>

    init {
        val matBlade = MaterialDef(0.68f, 0.72f, 0.78f, metallic = 0.98f, roughness = 0.14f, textureId = tex.gunmetal, bumpStrength = 0.2f)
        val matHandle = MaterialDef(0.11f, 0.12f, 0.13f, metallic = 0.12f, roughness = 0.65f, textureId = tex.polymer)
        val matAccent = MaterialDef(0.82f, 0.58f, 0.16f, metallic = 0.92f, roughness = 0.24f)
        val matGlove = MaterialDef(0.92f, 0.90f, 0.86f, metallic = 0.02f, roughness = 0.82f, textureId = tex.gloveOlive, uvScaleX = 1.5f, uvScaleY = 1.5f, bumpStrength = 0.45f)
        val matSuit = MaterialDef(0.92f, 0.92f, 0.88f, metallic = 0.02f, roughness = 0.86f, textureId = tex.camoSleeve, uvScaleX = 2f, uvScaleY = 2f, bumpStrength = 0.28f)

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
        val blade = MeshBuilder().apply { addExtrudedYZ(bladeProfile, 0f, 0.0042f) }.build()
        val handleProfile = listOf(
            floatArrayOf(-0.02f, 0.08f), floatArrayOf(0.01f, 0.03f), floatArrayOf(0.03f, -0.02f),
            floatArrayOf(0.00f, -0.04f), floatArrayOf(-0.03f, 0.02f), floatArrayOf(-0.05f, 0.07f)
        )
        val handle = MeshBuilder().apply { addExtrudedYZ(handleProfile, 0f, 0.010f) }.build()
        val ring = MeshBuilder().apply {
            val segs = 14
            for (i in 0 until segs) {
                val a = i * (2f * Math.PI.toFloat() / segs)
                addBox(0f, -0.048f + sin(a) * 0.022f, 0.095f + cos(a) * 0.022f, 0.009f, 0.008f, 0.008f)
            }
        }.build()

        knifeParts = listOf(MeshPart(blade, matBlade), MeshPart(handle, matHandle), MeshPart(ring, matAccent))
        hand = listOf(
            MeshPart(MeshBuilder().apply { addBox(0f, -0.015f, 0.048f, 0.044f, 0.054f, 0.074f) }.build(), matGlove),
            MeshPart(MeshBuilder().apply { addCylinderZ(0.040f, -0.076f, 0.08f, 0.34f, 0.034f, 0.046f, segments = 12) }.build(), matSuit)
        )
    }

    fun release() {
        knifeParts.forEach { it.release() }
        hand.forEach { it.release() }
    }
}
