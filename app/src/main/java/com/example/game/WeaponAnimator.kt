package com.example.game

import com.example.game.audio.SoundEngine
import com.example.game.math.Math3D
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * High-craft procedural + keyframed spy-movie FPS weapon animation system.
 * Drives:
 *  - Breathing idle & spy inertia sway (lagging smoothly behind camera look!)
 *  - Figure-8 tactical walk bob + subtle cant
 *  - Spring-damped ADS transition directly behind EOTech / tritium sights
 *  - Multi-stage Tactical Reload & Empty Reload (mag out -> fresh mag in -> bolt/charging handle rack!)
 *  - Suppressor attach/detach animation (weapon tilts diagonally, hand twists suppressor!)
 *  - Cinematic Weapon Inspect animation
 *  - Weapon Switch animations (M4 shoulder snap, USP-S canted press-out, Karambit finger-ring spin!)
 *  - Layered Recoil (vertical climb, horizontal drift, backward kick, bolt reciprocation, trigger pull, FOV punch!)
 */
class WeaponAnimator(private val soundEngine: SoundEngine) {
    // Current final weapon transform offsets (consumed by renderer)
    var posX = 0f; var posY = 0f; var posZ = 0f
    var rotX = 0f; var rotY = 0f; var rotZ = 0f // degrees

    // Sub-assembly articulated offsets
    var magOffX = 0f; var magOffY = 0f; var magOffZ = 0f
    var magRotX = 0f; var magRotZ = 0f
    var boltOffZ = 0f
    var handleOffZ = 0f
    var dustCoverOpen = 0f // 0 closed -> 1 flipped open
    var triggerPull = 0f
    var suppOffZ = 0f
    var suppRotZ = 0f
    var suppVisible = false
    var slideOffZ = 0f

    // Left support hand extra articulation (moves off foregrip to mag / charging handle / suppressor!)
    var leftHandOffX = 0f; var leftHandOffY = 0f; var leftHandOffZ = 0f
    var leftHandRotX = 0f; var leftHandRotZ = 0f

    // Camera recoil & shake feedback (consumed by renderer)
    var camRecoilPitch = 0f
    var camRecoilYaw = 0f
    var camShakeX = 0f
    var camShakeY = 0f
    var camFovOffset = 0f
    var camRoll = 0f
    var headshotZoom = 0f
    var autoFireZoom = 0f

    // Smooth state values
    var adsBlend = 0f
    var crouchBlend = 0f
    private var swayX = 0f
    private var swayY = 0f
    private var swayVelX = 0f
    private var swayVelY = 0f
    private var walkCycle = 0f
    private var idleTime = 0f

    // Recoil spring accumulators
    private var kickZ = 0f
    private var kickPitch = 0f
    private var kickRoll = 0f
    private var kickYaw = 0f
    private var boltCycle = 0f
    private var recoilCamTargetP = 0f
    private var recoilCamTargetY = 0f
    private var shakeEnergy = 0f

    // Reload state
    var isReloading = false
    private var reloadTime = 0f
    private var reloadDuration = 1.65f
    private var reloadEmpty = false
    private var reloadMagOutPlayed = false
    private var reloadMagInPlayed = false
    private var reloadBoltPlayed = false
    var reloadProgress = 0f
    var onReloadComplete: (() -> Unit)? = null

    // Weapon switch state
    var isSwitching = false
    private var switchTime = 0f
    private var switchPhase = 0 // 0 = holstering old, 1 = drawing new
    private var pendingWeapon: WeaponType? = null
    var onSwitchSwap: ((WeaponType) -> Unit)? = null

    // Inspect state
    var isInspecting = false
    private var inspectTime = 0f
    private val inspectDuration = 2.65f

    // Suppressor toggle animation
    var isTogglingSupp = false
    private var suppAnimTime = 0f
    private val suppAnimDuration = 0.85f
    private var suppTargetState = false
    private var suppSwapped = false
    var m4Suppressed = false

    // Karambit slash animation
    private var slashTime = -1f
    private val slashDuration = 0.34f
    private var slashCombo = 0

    // Persistent recoil dust cover opened flag
    private var m4DustOpen = false

    fun resetForWeapon(weapon: WeaponType) {
        isReloading = false
        isInspecting = false
        isTogglingSupp = false
        slashTime = -1f
        reloadProgress = 0f
        dustCoverOpen = if (weapon == WeaponType.M4A1 && m4DustOpen) 1f else 0f
    }

    fun addLookSway(dx: Float, dy: Float) {
        swayVelX = Math3D.clamp(swayVelX - dx * 0.0045f, -0.048f, 0.048f)
        swayVelY = Math3D.clamp(swayVelY + dy * 0.0040f, -0.040f, 0.040f)
    }

    fun triggerShotRecoil(weapon: WeaponType, suppressed: Boolean) {
        val adsMul = if (adsBlend > 0.5f) 0.56f else 1.0f
        val supMul = if (suppressed) 0.78f else 1.0f
        when (weapon) {
            WeaponType.M4A1 -> {
                m4DustOpen = true
                kickZ = (kickZ + 0.052f * adsMul * supMul).coerceAtMost(0.088f)
                kickPitch = (kickPitch + 3.4f * adsMul * supMul).coerceAtMost(8.5f)
                val horiz = (Random.nextFloat() * 2f - 1f) * 1.45f * adsMul
                kickRoll = Math3D.clamp(kickRoll + horiz * 1.9f, -6f, 6f)
                kickYaw = Math3D.clamp(kickYaw + horiz * 0.65f, -3.5f, 3.5f)
                boltCycle = 1f
                triggerPull = 1f
                recoilCamTargetP += (1.18f * adsMul * supMul)
                recoilCamTargetY += (Random.nextFloat() * 2f - 1f) * 0.42f * adsMul
                shakeEnergy = (shakeEnergy + 0.85f * supMul).coerceAtMost(1.8f)
                camFovOffset += 1.25f * supMul
                autoFireZoom = (autoFireZoom + 0.9f).coerceAtMost(3.6f)
            }
            WeaponType.USPS -> {
                kickZ = (kickZ + 0.045f * adsMul).coerceAtMost(0.075f)
                kickPitch = (kickPitch + 4.8f * adsMul).coerceAtMost(10f)
                kickRoll = Math3D.clamp(kickRoll + (Random.nextFloat() * 2f - 1f) * 2.2f, -6f, 6f)
                boltCycle = 1f
                triggerPull = 1f
                recoilCamTargetP += 0.92f * adsMul
                recoilCamTargetY += (Random.nextFloat() * 2f - 1f) * 0.25f * adsMul
                shakeEnergy = (shakeEnergy + 0.50f).coerceAtMost(1.1f)
                camFovOffset += 0.8f
                autoFireZoom = (autoFireZoom + 0.7f).coerceAtMost(2.5f)
            }
            WeaponType.KARAMBIT -> {
                slashTime = 0f
                slashCombo = (slashCombo + 1) % 2
                shakeEnergy = 0.65f
                camRoll = if (slashCombo == 0) -2.2f else 2.2f
            }
        }
    }

    fun triggerHeadshotZoom() {
        headshotZoom = 8.5f
    }

    fun startReload(weapon: WeaponType, empty: Boolean) {
        if (weapon == WeaponType.KARAMBIT || isReloading || isSwitching || isTogglingSupp) return
        isInspecting = false
        isReloading = true
        reloadTime = 0f
        reloadEmpty = empty
        reloadDuration = if (empty) weapon.reloadTimeEmpty else weapon.reloadTimeTactical
        reloadMagOutPlayed = false
        reloadMagInPlayed = false
        reloadBoltPlayed = false
        reloadProgress = 0f
    }

    fun startSwitch(target: WeaponType, current: WeaponType) {
        if (target == current || isSwitching) return
        isReloading = false
        isInspecting = false
        isTogglingSupp = false
        slashTime = -1f
        isSwitching = true
        switchPhase = 0
        switchTime = 0f
        pendingWeapon = target
        soundEngine.playSwitch()
    }

    fun startInspect(weapon: WeaponType) {
        if (isReloading || isSwitching || isTogglingSupp || isInspecting) return
        isInspecting = true
        inspectTime = 0f
    }

    fun startSuppressorToggle(currentWeapon: WeaponType) {
        if (currentWeapon != WeaponType.M4A1 || isReloading || isSwitching || isTogglingSupp) return
        isInspecting = false
        isTogglingSupp = true
        suppAnimTime = 0f
        suppTargetState = !m4Suppressed
        suppSwapped = false
    }

    fun update(
        dt: Float,
        weapon: WeaponType,
        moveSpeed: Float,
        wantsAds: Boolean,
        isCrouching: Boolean,
        isTitleScreen: Boolean
    ) {
        idleTime += dt
        val effectiveAds = wantsAds && !isReloading && !isSwitching && !isTogglingSupp && !isInspecting && weapon != WeaponType.KARAMBIT
        adsBlend = Math3D.expDecay(adsBlend, if (effectiveAds) 1f else 0f, 13f, dt)
        crouchBlend = Math3D.expDecay(crouchBlend, if (isCrouching) 1f else 0f, 10f, dt)

        // Smooth inertia sway
        swayX = Math3D.expDecay(swayX, swayVelX, 11f, dt)
        swayY = Math3D.expDecay(swayY, swayVelY, 11f, dt)
        swayVelX = Math3D.expDecay(swayVelX, 0f, 14f, dt)
        swayVelY = Math3D.expDecay(swayVelY, 0f, 14f, dt)

        // Walk figure-8 bobbing
        val bobAmp = Math3D.clamp(moveSpeed, 0f, 1f) * (1f - adsBlend * 0.72f)
        if (moveSpeed > 0.05f) {
            walkCycle += dt * (7.2f + moveSpeed * 3.0f)
        }
        val bobX = sin(walkCycle) * 0.011f * bobAmp
        val bobY = kotlin.math.abs(cos(walkCycle)) * -0.013f * bobAmp
        val breatheY = sin(idleTime * 1.9f) * (if (effectiveAds) 0.0012f else 0.0038f)
        val breatheX = cos(idleTime * 0.95f) * (if (effectiveAds) 0.0008f else 0.0022f)

        // Decay recoil springs
        kickZ = Math3D.expDecay(kickZ, 0f, 16f, dt)
        kickPitch = Math3D.expDecay(kickPitch, 0f, 14f, dt)
        kickRoll = Math3D.expDecay(kickRoll, 0f, 15f, dt)
        kickYaw = Math3D.expDecay(kickYaw, 0f, 15f, dt)
        boltCycle = Math3D.expDecay(boltCycle, 0f, 24f, dt)
        triggerPull = Math3D.expDecay(triggerPull, 0f, 28f, dt)
        shakeEnergy = Math3D.expDecay(shakeEnergy, 0f, 16f, dt)
        camFovOffset = Math3D.expDecay(camFovOffset, 0f, 14f, dt)
        camRoll = Math3D.expDecay(camRoll, 0f, 10f, dt)
        headshotZoom = Math3D.expDecay(headshotZoom, 0f, 9.5f, dt)
        autoFireZoom = Math3D.expDecay(autoFireZoom, 0f, 6.5f, dt)

        // Camera recoil smoothly kicks up then recovers naturally
        camRecoilPitch = Math3D.expDecay(camRecoilPitch, recoilCamTargetP, 20f, dt)
        camRecoilYaw = Math3D.expDecay(camRecoilYaw, recoilCamTargetY, 20f, dt)
        recoilCamTargetP = Math3D.expDecay(recoilCamTargetP, 0f, 7.5f, dt)
        recoilCamTargetY = Math3D.expDecay(recoilCamTargetY, 0f, 8.5f, dt)

        camShakeX = (Random.nextFloat() * 2f - 1f) * shakeEnergy * 0.018f
        camShakeY = (Random.nextFloat() * 2f - 1f) * shakeEnergy * 0.014f

        // Base weapon hip vs ADS placement
        var bx: Float; var by: Float; var bz: Float
        var brx = 0f; var bry = 0f; var brz = 0f

        when (weapon) {
            WeaponType.M4A1 -> {
                if (isTitleScreen) {
                    // Dramatic hero showcase angle on title screen!
                    bx = 0.06f + sin(idleTime * 0.45f) * 0.018f
                    by = -0.135f + cos(idleTime * 0.6f) * 0.008f
                    bz = -0.34f
                    brx = 4f + sin(idleTime * 0.4f) * 1.5f
                    bry = -18f + cos(idleTime * 0.35f) * 6f
                    brz = -10f
                } else {
                    // Align EOTech reticle center (0, 0.084, -0.095) perfectly with camera center during ADS!
                    bx = Math3D.lerp(0.165f, 0.0f, adsBlend)
                    by = Math3D.lerp(-0.148f, -0.084f, adsBlend)
                    bz = Math3D.lerp(-0.295f, -0.185f, adsBlend)
                    brz = Math3D.lerp(-2.5f, 0f, adsBlend) + bobX * 140f
                }
            }
            WeaponType.USPS -> {
                // Iconic spy C.A.R. slight canted hip pose -> crisp centered tritium sights in ADS!
                bx = Math3D.lerp(0.145f, 0.0f, adsBlend)
                by = Math3D.lerp(-0.118f, -0.044f, adsBlend)
                bz = Math3D.lerp(-0.34f, -0.255f, adsBlend)
                brz = Math3D.lerp(-14f, 0f, adsBlend) // cool spy cant!
            }
            WeaponType.KARAMBIT -> {
                bx = 0.21f
                by = -0.14f
                bz = -0.31f
                brx = 12f
                bry = 22f
                brz = -18f
            }
        }

        // Reset articulated sub-parts
        magOffX = 0f; magOffY = 0f; magOffZ = 0f; magRotX = 0f; magRotZ = 0f
        boltOffZ = boltCycle * 0.052f
        slideOffZ = boltCycle * 0.048f
        handleOffZ = 0f
        dustCoverOpen = if (weapon == WeaponType.M4A1 && m4DustOpen) 1f else 0f
        leftHandOffX = 0f; leftHandOffY = 0f; leftHandOffZ = 0f
        leftHandRotX = 0f; leftHandRotZ = 0f
        suppOffZ = 0f; suppRotZ = 0f
        suppVisible = m4Suppressed

        // --- Reload Animation ---
        if (isReloading) {
            reloadTime += dt
            val t = Math3D.clamp(reloadTime / reloadDuration, 0f, 1f)
            reloadProgress = t
            if (weapon == WeaponType.M4A1) {
                animateM4Reload(t, reloadEmpty).also {
                    bx += it[0]; by += it[1]; bz += it[2]
                    brx += it[3]; bry += it[4]; brz += it[5]
                }
            } else if (weapon == WeaponType.USPS) {
                animatePistolReload(t, reloadEmpty).also {
                    bx += it[0]; by += it[1]; bz += it[2]
                    brx += it[3]; bry += it[4]; brz += it[5]
                }
            }
            if (t >= 1f) {
                isReloading = false
                reloadProgress = 0f
                onReloadComplete?.invoke()
            }
        }

        // --- Weapon Switching Animation ---
        if (isSwitching) {
            switchTime += dt
            val halfDur = 0.24f
            if (switchPhase == 0) {
                val p = Math3D.easeInOutCubic(switchTime / halfDur)
                by -= p * 0.34f
                bz += p * 0.08f
                brx -= p * 42f
                brz += p * 28f
                if (switchTime >= halfDur) {
                    switchPhase = 1
                    switchTime = 0f
                    pendingWeapon?.let { onSwitchSwap?.invoke(it) }
                    pendingWeapon = null
                }
            } else {
                val p = Math3D.easeOutCubic(switchTime / 0.34f)
                val inv = 1f - p
                by -= inv * 0.32f
                bz += inv * 0.07f
                brx -= inv * 34f
                if (weapon == WeaponType.KARAMBIT) {
                    // Stylish Karambit finger-ring spin draw!
                    brz += inv * 360f
                } else {
                    brz += inv * 24f
                }
                if (switchTime >= 0.34f) isSwitching = false
            }
        }

        // --- Suppressor Attach / Detach Animation ---
        if (isTogglingSupp) {
            suppAnimTime += dt
            val t = Math3D.clamp(suppAnimTime / suppAnimDuration, 0f, 1f)
            val tilt = Math3D.bellCurve(t)
            bx -= tilt * 0.07f
            by += tilt * 0.02f
            bz += tilt * 0.04f
            brx += tilt * 12f
            bry -= tilt * 32f
            brz += tilt * 24f
            // Left hand reaches forward to the muzzle crown and twists suppressor!
            leftHandOffX += tilt * 0.02f
            leftHandOffY += tilt * 0.05f
            leftHandOffZ -= tilt * 0.28f
            leftHandRotZ += sin(t * PI.toFloat() * 4f) * 18f * tilt
            if (t >= 0.5f && !suppSwapped) {
                m4Suppressed = suppTargetState
                suppSwapped = true
                soundEngine.playBoltRack()
            }
            suppVisible = m4Suppressed || (t > 0.25f && suppTargetState)
            val slideAmt = if (suppTargetState) (1f - Math3D.clamp((t - 0.25f) / 0.55f, 0f, 1f)) else Math3D.clamp((t - 0.15f) / 0.65f, 0f, 1f)
            suppOffZ = -slideAmt * 0.14f
            suppRotZ = t * 540f
            if (t >= 1f) {
                isTogglingSupp = false
                suppVisible = m4Suppressed
                suppOffZ = 0f
                suppRotZ = 0f
            }
        }

        // --- Weapon Inspect Animation ---
        if (isInspecting) {
            inspectTime += dt
            val t = Math3D.clamp(inspectTime / inspectDuration, 0f, 1f)
            val envelope = Math3D.smoothstep(t * 4f) * Math3D.smoothstep((1f - t) * 4f)
            val phase2 = Math3D.bellCurve(Math3D.clamp((t - 0.25f) / 0.55f, 0f, 1f))
            bx -= envelope * 0.11f
            by += envelope * 0.04f
            bz += envelope * 0.04f
            brx += envelope * 14f
            bry -= envelope * 36f - phase2 * 64f
            brz += envelope * 42f - phase2 * 30f
            if (weapon == WeaponType.M4A1 && t in 0.4f..0.72f) {
                handleOffZ = Math3D.bellCurve((t - 0.4f) / 0.32f) * 0.036f
                boltOffZ = handleOffZ * 0.9f
            }
            if (weapon == WeaponType.KARAMBIT) {
                brz += t * 720f
            }
            if (t >= 1f) isInspecting = false
        }

        // --- Karambit Melee Slash ---
        if (weapon == WeaponType.KARAMBIT && slashTime >= 0f) {
            slashTime += dt
            val t = Math3D.clamp(slashTime / slashDuration, 0f, 1f)
            val arc = sin(t * PI.toFloat())
            val dir = if (slashCombo == 0) 1f else -1f
            bx -= arc * 0.36f * dir + (if (dir < 0) -0.18f * arc else 0f)
            by += arc * 0.06f
            bz -= arc * 0.14f
            brx -= arc * 26f
            bry += arc * 58f * dir
            brz += arc * 68f * dir
            if (t >= 1f) slashTime = -1f
        }

        // Apply final transform with sway, bob, breathing, and recoil
        val swayScale = 1f - adsBlend * 0.72f
        posX = bx + bobX + breatheX + swayX * swayScale
        posY = by + bobY + breatheY + swayY * swayScale - kickZ * 0.12f
        posZ = bz + kickZ
        rotX = brx + kickPitch + swayY * 140f * swayScale
        rotY = bry + kickYaw + swayX * -175f * swayScale
        rotZ = brz + kickRoll
    }

    private fun animateM4Reload(t: Float, empty: Boolean): FloatArray {
        val out = FloatArray(6)
        // Stage 1 (0.00 - 0.18): Cant weapon smoothly left, exposing left magwell & receiver; left hand reaches down to curved PMAG
        if (t < 0.18f) {
            val p = Math3D.easeInOutCubic(t / 0.18f)
            out[0] = -0.048f * p; out[1] = -0.012f * p; out[2] = 0.036f * p
            out[3] = 11f * p; out[4] = -24f * p; out[5] = 34f * p
            leftHandOffX = 0.012f * p
            leftHandOffY = -0.088f * p
            leftHandOffZ = 0.20f * p
            leftHandRotX = 14f * p
        }
        // Stage 2 (0.18 - 0.44): Press mag release & yank empty magazine diagonally down-left out of frame!
        else if (t < 0.44f) {
            if (!reloadMagOutPlayed) {
                reloadMagOutPlayed = true
                soundEngine.playMagOut()
                kickPitch += 0.45f
            }
            val p = Math3D.easeInOutCubic((t - 0.18f) / 0.26f)
            out[0] = -0.048f; out[1] = -0.012f + 0.022f * p; out[2] = 0.036f
            out[3] = 11f + 7f * p; out[4] = -24f; out[5] = 34f + 11f * p
            magOffX = -0.14f * p
            magOffY = -0.44f * p
            magOffZ = 0.08f * p
            magRotX = -32f * p
            magRotZ = 18f * p
            leftHandOffX = 0.012f - 0.11f * p
            leftHandOffY = -0.088f - 0.34f * p
            leftHandOffZ = 0.20f + 0.07f * p
            leftHandRotX = 14f - 28f * p
        }
        // Stage 3 (0.44 - 0.70): Bring fresh curved PMAG from bottom-left, align, then slam sharply into magwell!
        else if (t < 0.70f) {
            val raw = (t - 0.44f) / 0.26f
            // First 62% sweeps up near magwell, final 38% locks cleanly upward!
            val p = if (raw < 0.62f) Math3D.easeOutCubic(raw / 0.62f) * 0.78f else 0.78f + Math3D.easeInOutCubic((raw - 0.62f) / 0.38f) * 0.22f
            val inv = 1f - p
            val seatThump = if (raw > 0.84f) sin((raw - 0.84f) / 0.16f * PI.toFloat()) * 0.032f else 0f
            out[0] = -0.048f; out[1] = 0.010f + seatThump; out[2] = 0.036f - seatThump * 0.3f
            out[3] = 18f - 6f * p - seatThump * 80f; out[4] = -24f; out[5] = 45f - 13f * p
            magOffX = -0.14f * inv
            magOffY = -0.44f * inv
            magOffZ = 0.08f * inv
            magRotX = -32f * inv
            magRotZ = 18f * inv
            leftHandOffX = 0.012f - 0.11f * inv
            leftHandOffY = -0.088f - 0.34f * inv
            leftHandOffZ = 0.20f + 0.07f * inv
            leftHandRotX = 14f * p
            if (raw > 0.84f && !reloadMagInPlayed) {
                reloadMagInPlayed = true
                soundEngine.playMagIn()
                kickPitch -= 1.8f
                kickZ -= 0.016f
                shakeEnergy = (shakeEnergy + 0.55f).coerceAtMost(1.4f)
            }
        }
        // Stage 4: If EMPTY reload -> left hand sweeps up & racks T-charging handle sharply, slamming chrome BCG home!
        else if (empty && t < 0.89f) {
            val p = Math3D.clamp((t - 0.70f) / 0.19f, 0f, 1f)
            // Fast pull back (0..0.52), instant spring slam forward (0.52..0.75)
            val pull = if (p < 0.55f) Math3D.easeOutCubic(p / 0.55f) else (1f - Math3D.clamp((p - 0.55f) / 0.22f, 0f, 1f))
            out[0] = -0.048f + 0.025f * p; out[1] = 0.010f; out[2] = 0.036f + 0.042f * pull
            out[3] = 12f - 10f * pull; out[4] = -24f + 14f * p; out[5] = 32f - 22f * p
            handleOffZ = pull * 0.074f
            boltOffZ = pull * 0.068f
            leftHandOffX = 0.038f * pull
            leftHandOffY = 0.115f * pull - 0.088f * (1f - pull)
            leftHandOffZ = 0.36f * pull + 0.20f * (1f - pull)
            leftHandRotX = -16f * pull
            leftHandRotZ = -18f * pull
            if (p > 0.56f && !reloadBoltPlayed) {
                reloadBoltPlayed = true
                soundEngine.playBoltRack()
                kickZ += 0.026f
                kickPitch += 1.6f
                kickRoll -= 1.5f
                shakeEnergy = (shakeEnergy + 0.70f).coerceAtMost(1.5f)
            }
        }
        // Stage 5: Smooth return to tactical ready stance
        else {
            val startT = if (empty) 0.89f else 0.70f
            val p = Math3D.easeOutCubic((t - startT) / (1f - startT))
            val inv = 1f - p
            out[0] = -0.048f * inv; out[1] = 0.010f * inv; out[2] = 0.036f * inv
            out[3] = 12f * inv; out[4] = -24f * inv; out[5] = 32f * inv
            leftHandOffX = 0.012f * inv
            leftHandOffY = -0.088f * inv
            leftHandOffZ = 0.20f * inv
            leftHandRotX = 14f * inv
        }
        return out
    }

    private fun animatePistolReload(t: Float, empty: Boolean): FloatArray {
        val out = FloatArray(6)
        if (t < 0.34f) {
            if (t > 0.10f && !reloadMagOutPlayed) {
                reloadMagOutPlayed = true
                soundEngine.playMagOut()
                kickPitch += 0.35f
            }
            val p = Math3D.easeInOutCubic(t / 0.34f)
            out[0] = -0.055f * p; out[1] = -0.022f * p; out[2] = 0.02f * p
            out[3] = 18f * p; out[4] = -14f * p; out[5] = -34f * p
            magOffX = -0.06f * p
            magOffY = -0.34f * p
            magOffZ = 0.04f * p
            leftHandOffY = -0.24f * p
            leftHandOffZ = 0.05f * p
        } else if (t < 0.70f) {
            val raw = (t - 0.34f) / 0.36f
            val p = Math3D.easeOutCubic(raw)
            val inv = 1f - p
            val thump = if (raw > 0.84f) sin((raw - 0.84f) / 0.16f * PI.toFloat()) * 0.024f else 0f
            out[0] = -0.055f; out[1] = -0.022f + thump; out[2] = 0.02f
            out[3] = 18f - thump * 60f; out[4] = -14f; out[5] = -34f
            magOffX = -0.06f * inv
            magOffY = -0.34f * inv
            magOffZ = 0.04f * inv
            leftHandOffY = -0.24f * inv
            leftHandOffZ = 0.05f * inv
            if (raw > 0.82f && !reloadMagInPlayed) {
                reloadMagInPlayed = true
                soundEngine.playMagIn()
                kickPitch -= 1.4f
                shakeEnergy = (shakeEnergy + 0.45f).coerceAtMost(1.2f)
            }
        } else {
            val p = Math3D.clamp((t - 0.70f) / 0.30f, 0f, 1f)
            val inv = 1f - Math3D.easeOutCubic(p)
            out[0] = -0.055f * inv; out[2] = 0.02f * inv
            out[3] = 18f * inv; out[4] = -14f * inv; out[5] = -34f * inv
            if (empty) {
                val rack = if (p < 0.5f) Math3D.easeOutCubic(p / 0.5f) else (1f - Math3D.clamp((p - 0.5f) / 0.28f, 0f, 1f))
                slideOffZ = rack * 0.058f
                out[2] += rack * 0.025f
                if (p > 0.48f && !reloadBoltPlayed) {
                    reloadBoltPlayed = true
                    soundEngine.playBoltRack()
                    kickZ += 0.020f
                    shakeEnergy = (shakeEnergy + 0.5f).coerceAtMost(1.2f)
                }
            }
        }
        return out
    }
}
