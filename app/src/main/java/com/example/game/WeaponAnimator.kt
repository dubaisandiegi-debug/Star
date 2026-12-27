package com.example.game

import com.example.game.audio.SoundEngine
import com.example.game.math.Math3D
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Physics-driven AAA tactical FPS weapon & camera animator:
 *  - Continuous Catmull-Rom spline keyframes for zero-snap reload, bolt-catch slap & slide-rack animations
 *  - Under-damped mass-spring-damper recoil, inertia sway, strafe cant, crouch dip & body-weight impulses
 *  - Persistent empty bolt lock-back (M4A1) and slide lock-back (USP-S)
 *  - Organic multi-harmonic handheld breathing & continuous footstep gait (no white-noise shaking!)
 */
class WeaponAnimator(private val soundEngine: SoundEngine) {
    // Final weapon transform offsets (consumed by renderer)
    var posX = 0f; var posY = 0f; var posZ = 0f
    var rotX = 0f; var rotY = 0f; var rotZ = 0f // degrees

    // Sub-assembly articulated offsets (rotated around anatomical pivots in renderer!)
    var magOffX = 0f; var magOffY = 0f; var magOffZ = 0f
    var magRotX = 0f; var magRotY = 0f; var magRotZ = 0f
    var boltOffZ = 0f
    var boltCatchPress = 0f // negative = protruding while locked back, positive = depressed on slap
    var handleOffZ = 0f
    var dustCoverOpen = 0f // 0 closed -> 1 flipped open
    var triggerPull = 0f
    var suppOffZ = 0f
    var suppRotZ = 0f
    var suppVisible = false
    var slideOffZ = 0f

    // Left support hand articulated offsets (rotated around palm pivot in renderer!)
    var leftHandOffX = 0f; var leftHandOffY = 0f; var leftHandOffZ = 0f
    var leftHandRotX = 0f; var leftHandRotY = 0f; var leftHandRotZ = 0f

    // Camera recoil, body motion & organic shake (consumed by renderer)
    var camRecoilPitch = 0f
    var camRecoilYaw = 0f
    var camShakeX = 0f
    var camShakeY = 0f
    var camFovOffset = 0f
    var camRoll = 0f
    var camPushZ = 0f
    var headshotZoom = 0f
    var autoFireZoom = 0f

    // Smooth blend states
    var adsBlend = 0f
    var crouchBlend = 0f
    private var moveBlend = 0f
    private var walkCycle = 0f
    private var idleTime = 0f
    private var lastCrouchState = false

    // Mass-spring-damper states: [value, velocity]
    private val spSwayX = FloatArray(2)
    private val spSwayY = FloatArray(2)
    private val spKickZ = FloatArray(2)
    private val spKickP = FloatArray(2)
    private val spKickY = FloatArray(2)
    private val spKickR = FloatArray(2)
    private val spCamImpP = FloatArray(2)
    private val spCamImpY = FloatArray(2)
    private val spCamImpR = FloatArray(2)
    private val spCamBack = FloatArray(2)
    private val spCrouchDip = FloatArray(2)
    private val spStrafeX = FloatArray(2)
    private val spStrafeRoll = FloatArray(2)
    private val spAdsArc = FloatArray(2)

    private var boltCycle = 0f
    private var boltLockedBack = false
    private var slideLockedBack = false
    private var recoilCamTargetP = 0f
    private var recoilCamTargetY = 0f
    private var recoilCamPitchState = 0f
    private var recoilCamYawState = 0f
    private var shakeEnergy = 0f
    private var shakePhase = 0f
    private var braceTension = 0f
    private var bracePhase = 0f

    // Reload state
    var isReloading = false
    private var reloadTime = 0f
    private var reloadDuration = 1.85f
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
    private val inspectDuration = 2.85f

    // Suppressor toggle animation
    var isTogglingSupp = false
    private var suppAnimTime = 0f
    private val suppAnimDuration = 0.92f
    private var suppTargetState = false
    private var suppSwapped = false
    var m4Suppressed = false

    // Karambit slash animation
    private var slashTime = -1f
    private val slashDuration = 0.36f
    private var slashCombo = 0

    // Persistent recoil dust cover opened flag
    private var m4DustOpen = false

    // Reusable scratch buffers (zero GC allocation per frame)
    private val tmpW = FloatArray(6)
    private val tmpM = FloatArray(6)
    private val tmpH = FloatArray(6)
    private val tmpC = FloatArray(6)

    fun resetForWeapon(weapon: WeaponType) {
        isReloading = false
        isInspecting = false
        isTogglingSupp = false
        slashTime = -1f
        reloadProgress = 0f
        dustCoverOpen = if (weapon == WeaponType.M4A1 && m4DustOpen) 1f else 0f
    }

    fun syncEmptyState(weapon: WeaponType, ammoInMag: Int) {
        if (weapon == WeaponType.M4A1) boltLockedBack = (ammoInMag == 0)
        if (weapon == WeaponType.USPS) slideLockedBack = (ammoInMag == 0)
    }

    fun addLookSway(dx: Float, dy: Float) {
        spSwayX[1] = Math3D.clamp(spSwayX[1] - dx * 0.038f, -0.18f, 0.18f)
        spSwayY[1] = Math3D.clamp(spSwayY[1] + dy * 0.028f, -0.14f, 0.14f)
    }

    fun triggerShotRecoil(weapon: WeaponType, suppressed: Boolean) {
        val adsMul = if (adsBlend > 0.5f) 0.42f else 1.0f
        val supMul = if (suppressed) 0.80f else 1.0f
        when (weapon) {
            WeaponType.M4A1 -> {
                m4DustOpen = true
                spKickZ[1] += (if (adsBlend > 0.5f) 1.44f else 1.66f) * supMul
                spKickP[1] += 116f * adsMul * supMul
                val horiz = (Random.nextFloat() * 2f - 1f) * 0.85f * adsMul
                spKickR[1] += -10f * adsMul * supMul + horiz * 40f
                spKickY[1] += horiz * 18f
                boltCycle = 1f
                triggerPull = 1f
                recoilCamTargetP = (recoilCamTargetP + 1.56f * adsMul * supMul).coerceAtMost(11.5f)
                recoilCamTargetY = Math3D.clamp(recoilCamTargetY + (Random.nextFloat() * 2f - 1f) * 0.40f * adsMul, -3.8f, 3.8f)
                spCamImpP[1] += 26.0f * adsMul * supMul
                spCamImpR[1] += horiz * 16f
                spCamBack[1] += 1.02f * adsMul * supMul
                spCrouchDip[1] -= 0.16f * adsMul * supMul
                braceTension = (braceTension + 0.36f * supMul).coerceAtMost(1.0f)
                shakeEnergy = (shakeEnergy + 0.68f * supMul).coerceAtMost(1.40f)
                camFovOffset = (camFovOffset + 1.72f * supMul).coerceAtMost(4.4f)
                autoFireZoom = (autoFireZoom + 0.58f).coerceAtMost(2.2f)
            }
            WeaponType.USPS -> {
                spKickZ[1] += 1.12f * adsMul
                spKickP[1] += 138f * adsMul
                val horiz = (Random.nextFloat() * 2f - 1f) * 1.0f * adsMul
                spKickR[1] += horiz * 52f
                boltCycle = 1f
                triggerPull = 1f
                recoilCamTargetP = (recoilCamTargetP + 1.24f * adsMul).coerceAtMost(9.0f)
                recoilCamTargetY = Math3D.clamp(recoilCamTargetY + (Random.nextFloat() * 2f - 1f) * 0.30f * adsMul, -2.8f, 2.8f)
                spCamImpP[1] += 20.0f * adsMul
                spCamImpR[1] += horiz * 14f
                spCamBack[1] += 0.48f * adsMul
                spCrouchDip[1] -= 0.08f * adsMul
                braceTension = (braceTension + 0.22f).coerceAtMost(0.75f)
                shakeEnergy = (shakeEnergy + 0.52f).coerceAtMost(1.1f)
                camFovOffset = (camFovOffset + 1.25f).coerceAtMost(3.2f)
                autoFireZoom = (autoFireZoom + 0.45f).coerceAtMost(1.8f)
            }
            WeaponType.KARAMBIT -> {
                slashTime = 0f
                slashCombo = (slashCombo + 1) % 2
                val dir = if (slashCombo == 0) 1f else -1f
                spCamImpR[1] -= dir * 18f
                spCamImpY[1] += dir * 14f
                spCamImpP[1] -= 7f
                shakeEnergy = 0.35f
            }
        }
    }

    fun triggerHeadshotZoom() {
        headshotZoom = 8.2f
        spCamImpP[1] += 9f
    }

    fun startReload(weapon: WeaponType, empty: Boolean) {
        if (weapon == WeaponType.KARAMBIT || isReloading || isSwitching || isTogglingSupp) return
        isInspecting = false
        isReloading = true
        reloadTime = 0f
        reloadEmpty = empty
        if (weapon == WeaponType.M4A1 && empty) boltLockedBack = true
        if (weapon == WeaponType.USPS && empty) slideLockedBack = true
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
        spCamImpP[1] -= 14f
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
        strafeInput: Float,
        forwardInput: Float,
        wantsAds: Boolean,
        isCrouching: Boolean,
        isTitleScreen: Boolean
    ) {
        idleTime += dt
        shakePhase += dt * 42f

        // Detect crouch transition for realistic knee-bend weight dip
        if (isCrouching != lastCrouchState) {
            lastCrouchState = isCrouching
            spCrouchDip[1] += if (isCrouching) -0.45f else 0.42f
            spCamImpP[1] += if (isCrouching) -14f else 12f
            spKickR[1] += if (isCrouching) -26f else 22f
        }

        val effectiveAds = wantsAds && !isReloading && !isSwitching && !isTogglingSupp && !isInspecting && weapon != WeaponType.KARAMBIT
        val prevAds = adsBlend
        adsBlend = Math3D.expDecay(adsBlend, if (effectiveAds) 1f else 0f, 13.5f, dt)
        val adsVel = (adsBlend - prevAds) / dt.coerceAtLeast(0.001f)
        Math3D.springStep(spAdsArc, adsVel * 0.0042f, 195f, 19f, dt)
        crouchBlend = Math3D.expDecay(crouchBlend, if (isCrouching) 1f else 0f, 9f, dt)

        // Smooth mass-spring-damper inertia sway, corner turn lag & strafe lean
        Math3D.springStep(spSwayX, 0f, 135f, 16.5f, dt)
        Math3D.springStep(spSwayY, 0f, 140f, 17.0f, dt)
        Math3D.springStep(spStrafeX, -strafeInput * 0.011f * (1f - adsBlend * 0.65f), 115f, 15f, dt)
        Math3D.springStep(spStrafeRoll, -strafeInput * (if (effectiveAds) 0.35f else 1.15f), 105f, 14.5f, dt)
        Math3D.springStep(spCrouchDip, 0f, 145f, 15.5f, dt)

        // Continuous grounded figure-8 tactical stride (never snaps/freezes mid-step!)
        moveBlend = Math3D.expDecay(moveBlend, Math3D.clamp(moveSpeed, 0f, 1f), 9.0f, dt)
        val strideFreq = if (isCrouching) 6.4f else if (effectiveAds) 7.2f else 9.4f
        walkCycle += dt * strideFreq * (0.18f + moveBlend * 0.82f)
        val bobScale = moveBlend * (1f - adsBlend * 0.78f)
        val bobX = sin(walkCycle * 0.5f) * 0.0095f * bobScale
        // Asymmetric footstep vertical curve: quick plant, soft rise
        val stepRaw = sin(walkCycle)
        val bobY = (stepRaw * 0.5f + sin(walkCycle * 2f) * 0.14f) * 0.0095f * bobScale
        val bobZ = -abs(cos(walkCycle * 0.5f)) * 0.006f * bobScale * (0.5f + abs(forwardInput) * 0.5f)
        val bobRoll = cos(walkCycle * 0.5f) * 1.15f * bobScale

        // Organic 3-frequency handheld muscle breathing (human drift, not mechanical sine!)
        val brScale = if (effectiveAds) (if (isCrouching) 0.14f else 0.24f) else 0.90f
        val breatheX = (sin(idleTime * 0.83f) * 0.65f + sin(idleTime * 1.71f + 1.2f) * 0.35f) * 0.0022f * brScale
        val breatheY = (cos(idleTime * 1.42f) * 0.7f + sin(idleTime * 2.33f + 0.6f) * 0.3f) * 0.0030f * brScale
        val breatheR = sin(idleTime * 0.67f + 0.4f) * 0.42f * brScale

        // Step mass-spring-damper recoil oscillators (crisp shoulder kick & rapid sight return!)
        Math3D.springStep(spKickZ, 0f, 212f, 20.5f, dt)
        Math3D.springStep(spKickP, 0f, 198f, 18.5f, dt)
        Math3D.springStep(spKickY, 0f, 198f, 18.5f, dt)
        Math3D.springStep(spKickR, 0f, 195f, 18.2f, dt)

        // Asymmetric chest-shove & muscular bracing spring (fast push back, stiff stance fight back forward)
        bracePhase += dt * (11f + braceTension * 7f)
        braceTension = Math3D.expDecay(braceTension, 0f, 3.6f, dt)
        val backStiff = if (spCamBack[1] > 0f) 125f else 210f
        val backDamp = if (spCamBack[1] > 0f) 14.0f else 21.0f
        Math3D.springStep(spCamBack, 0f, backStiff, backDamp, dt)
        camPushZ = Math3D.clamp(spCamBack[0], 0f, 0.088f)

        // Camera damped impulse & organic harmonic shake (zero random frame static!)
        Math3D.springStep(spCamImpP, 0f, 175f, 18f, dt)
        Math3D.springStep(spCamImpY, 0f, 170f, 18f, dt)
        Math3D.springStep(spCamImpR, 0f, 160f, 17.5f, dt)

        boltCycle = Math3D.expDecay(boltCycle, 0f, 22f, dt)
        triggerPull = Math3D.expDecay(triggerPull, 0f, 26f, dt)
        shakeEnergy = Math3D.expDecay(shakeEnergy, 0f, if (isReloading) 32f else 11.5f, dt)
        camFovOffset = Math3D.expDecay(camFovOffset, 0f, 12.0f, dt)
        headshotZoom = Math3D.expDecay(headshotZoom, 0f, 8.5f, dt)
        autoFireZoom = Math3D.expDecay(autoFireZoom, 0f, 6.2f, dt)

        // Smooth camera recoil climb + bracing counter-pressure recovery (isolated from reload/impulse offsets so zero jitter!)
        val recLag = 22f
        val braceCounterP = -braceTension * 0.48f * (0.65f + 0.35f * sin(bracePhase))
        recoilCamPitchState = Math3D.expDecay(recoilCamPitchState, recoilCamTargetP, recLag, dt)
        recoilCamYawState = Math3D.expDecay(recoilCamYawState, recoilCamTargetY, recLag, dt)
        camRecoilPitch = recoilCamPitchState + spCamImpP[0] + braceCounterP
        camRecoilYaw = recoilCamYawState + spCamImpY[0]
        recoilCamTargetP = Math3D.expDecay(recoilCamTargetP, 0f, 6.2f, dt)
        recoilCamTargetY = Math3D.expDecay(recoilCamTargetY, 0f, 7.6f, dt)

        // Multi-frequency damped camera impulse shake (silenced cleanly while reloading so screen stays rock-steady!)
        val shakeMul = if (isReloading) 0f else 1f
        val shX = (sin(shakePhase * 1.13f) * 0.65f + cos(shakePhase * 2.41f) * 0.35f) * shakeEnergy * 0.010f * shakeMul
        val shY = (cos(shakePhase * 1.47f) * 0.7f + sin(shakePhase * 2.89f) * 0.3f) * shakeEnergy * 0.011f * shakeMul
        val camBobY = (stepRaw * 0.5f + sin(walkCycle * 2f) * 0.14f) * 0.013f * moveBlend * (1f - adsBlend * 0.65f)
        val camBobR = cos(walkCycle * 0.5f) * 0.34f * moveBlend * (1f - adsBlend * 0.65f)
        val braceRoll = sin(bracePhase * 0.7f) * braceTension * 0.65f * shakeMul
        camShakeX = shX + bobX * 0.28f
        camShakeY = shY + camBobY + spCrouchDip[0] * 0.052f - braceTension * 0.006f * shakeMul
        camRoll = spStrafeRoll[0] * 0.45f + camBobR + spCamImpR[0] + braceRoll

        // Base weapon hip vs ADS placement (tactical canted ready stance + crisp centered sight picture!)
        var bx: Float; var by: Float; var bz: Float
        var brx = 0f; var bry = 0f; var brz = 0f

        when (weapon) {
            WeaponType.M4A1 -> {
                if (isTitleScreen) {
                    bx = 0.06f + sin(idleTime * 0.42f) * 0.018f
                    by = -0.122f + cos(idleTime * 0.58f) * 0.008f
                    bz = -0.34f
                    brx = 4f + sin(idleTime * 0.38f) * 1.4f
                    bry = -18f + cos(idleTime * 0.32f) * 5.5f
                    brz = -12f
                } else {
                    // Frontlines-style canted high-ready tactical stance: top tilted top-left (+rz), muzzle angled slightly left (+ry), clockwise snap to ADS!
                    val moveTuck = moveBlend * (1f - adsBlend)
                    val crouchCant = crouchBlend * (1f - adsBlend) * 5.0f
                    bx = Math3D.lerp(0.064f, 0.0f, adsBlend) + spStrafeX[0] - moveTuck * 0.010f
                    by = Math3D.lerp(-0.092f, -0.080f, adsBlend) - moveTuck * 0.008f + spAdsArc[0] * 0.65f
                    bz = Math3D.lerp(-0.268f, -0.186f, adsBlend) - moveTuck * 0.014f
                    brx = -2.5f * (1f - adsBlend) - moveTuck * 2.0f
                    bry = Math3D.lerp(13.0f, 0f, adsBlend) + moveTuck * 2.5f
                    brz = Math3D.lerp(24.0f, 0f, adsBlend) + moveTuck * 4.5f + crouchCant + bobRoll + spStrafeRoll[0] * 1.45f - spAdsArc[0] * 38f
                }
            }
            WeaponType.USPS -> {
                val moveTuck = moveBlend * (1f - adsBlend)
                bx = Math3D.lerp(0.086f, 0.0f, adsBlend) + spStrafeX[0] - moveTuck * 0.008f
                by = Math3D.lerp(-0.088f, -0.044f, adsBlend) - moveTuck * 0.006f + spAdsArc[0] * 0.45f
                bz = Math3D.lerp(-0.292f, -0.252f, adsBlend) - moveTuck * 0.010f
                bry = Math3D.lerp(9.0f, 0f, adsBlend) + moveTuck * 1.8f
                brz = Math3D.lerp(16.0f, 0f, adsBlend) + moveTuck * 3.5f + bobRoll * 1.1f + spStrafeRoll[0] * 1.35f - spAdsArc[0] * 26f
            }
            WeaponType.KARAMBIT -> {
                bx = 0.185f + spStrafeX[0]
                by = -0.125f
                bz = -0.305f
                brx = 12f
                bry = 22f
                brz = -16f + bobRoll * 1.2f + spStrafeRoll[0] * 1.4f
            }
        }

        // Reset articulated sub-parts
        magOffX = 0f; magOffY = 0f; magOffZ = 0f; magRotX = 0f; magRotY = 0f; magRotZ = 0f
        boltOffZ = if (weapon == WeaponType.M4A1 && boltLockedBack) 0.062f else boltCycle * 0.052f
        boltCatchPress = if (weapon == WeaponType.M4A1 && boltLockedBack) -0.45f else 0f
        slideOffZ = if (weapon == WeaponType.USPS && slideLockedBack) 0.050f else boltCycle * 0.048f
        handleOffZ = 0f
        dustCoverOpen = if (weapon == WeaponType.M4A1 && m4DustOpen) 1f else 0f
        leftHandOffX = 0f; leftHandOffY = 0f; leftHandOffZ = 0f
        leftHandRotX = 0f; leftHandRotY = 0f; leftHandRotZ = 0f
        suppOffZ = 0f; suppRotZ = 0f
        suppVisible = m4Suppressed

        // --- Smooth Catmull-Rom Spline Reloads ---
        if (isReloading) {
            reloadTime += dt
            val t = Math3D.clamp(reloadTime / reloadDuration, 0f, 1f)
            reloadProgress = t
            if (weapon == WeaponType.M4A1) {
                if (reloadEmpty) animateM4EmptyReload(t) else animateM4TacticalReload(t)
            } else if (weapon == WeaponType.USPS) {
                if (reloadEmpty) animatePistolEmptyReload(t) else animatePistolTacticalReload(t)
            }
            bx += tmpW[0]; by += tmpW[1]; bz += tmpW[2]
            brx += tmpW[3]; bry += tmpW[4]; brz += tmpW[5]
            magOffX = tmpM[0]; magOffY = tmpM[1]; magOffZ = tmpM[2]
            magRotX = tmpM[3]; magRotY = tmpM[4]; magRotZ = tmpM[5]
            leftHandOffX = tmpH[0]; leftHandOffY = tmpH[1]; leftHandOffZ = tmpH[2]
            leftHandRotX = tmpH[3]; leftHandRotY = tmpH[4]; leftHandRotZ = tmpH[5]
            camRoll += tmpC[0]
            camRecoilPitch += tmpC[1]
            if (t >= 1f) {
                isReloading = false
                reloadProgress = 0f
                boltLockedBack = false
                slideLockedBack = false
                onReloadComplete?.invoke()
            }
        }

        // --- Smooth Weapon Switching Animation ---
        if (isSwitching) {
            switchTime += dt
            val halfDur = 0.25f
            if (switchPhase == 0) {
                val p = Math3D.easeInOutCubic(switchTime / halfDur)
                bx += p * 0.045f
                by -= p * 0.34f
                bz += p * 0.085f
                brx -= p * 44f
                bry -= p * 18f
                brz += p * 32f
                camRoll += p * 1.4f
                if (switchTime >= halfDur) {
                    switchPhase = 1
                    switchTime = 0f
                    pendingWeapon?.let { onSwitchSwap?.invoke(it) }
                    pendingWeapon = null
                    spCamImpP[1] += 10f
                }
            } else {
                val raw = Math3D.clamp(switchTime / 0.38f, 0f, 1f)
                val p = Math3D.easeOutCubic(raw)
                // Subtle settle overshoot on shoulder snap
                val settle = sin(raw * PI.toFloat()) * (1f - raw) * 0.022f
                val inv = 1f - p
                bx -= inv * 0.04f
                by -= inv * 0.32f - settle
                bz += inv * 0.08f
                brx -= inv * 34f + settle * 120f
                if (weapon == WeaponType.KARAMBIT) {
                    brz += inv * 360f
                } else {
                    brz += inv * 24f
                }
                if (raw >= 1f) isSwitching = false
            }
        }

        // --- Suppressor Attach / Detach Animation ---
        if (isTogglingSupp) {
            suppAnimTime += dt
            val t = Math3D.clamp(suppAnimTime / suppAnimDuration, 0f, 1f)
            val tilt = Math3D.smoothstep(t * 3.8f) * Math3D.smoothstep((1f - t) * 3.8f)
            bx -= tilt * 0.068f
            by += tilt * 0.018f
            bz += tilt * 0.036f
            brx += tilt * 11f
            bry -= tilt * 30f
            brz += tilt * 26f
            camRoll += tilt * 1.6f
            leftHandOffX += tilt * 0.028f
            leftHandOffY += tilt * 0.062f
            leftHandOffZ -= tilt * 0.275f
            leftHandRotZ += sin(t * PI.toFloat() * 4f) * 24f * tilt
            if (t >= 0.5f && !suppSwapped) {
                m4Suppressed = suppTargetState
                suppSwapped = true
                soundEngine.playBoltRack()
                spKickZ[1] += 0.30f
                spKickR[1] -= 18f
            }
            suppVisible = m4Suppressed || (t > 0.24f && suppTargetState)
            val slideAmt = if (suppTargetState) (1f - Math3D.clamp((t - 0.22f) / 0.56f, 0f, 1f)) else Math3D.clamp((t - 0.14f) / 0.68f, 0f, 1f)
            suppOffZ = -slideAmt * 0.14f
            suppRotZ = t * 540f
            if (t >= 1f) {
                isTogglingSupp = false
                suppVisible = m4Suppressed
                suppOffZ = 0f
                suppRotZ = 0f
            }
        }

        // --- Smooth Weapon Inspect Animation ---
        if (isInspecting) {
            inspectTime += dt
            val t = Math3D.clamp(inspectTime / inspectDuration, 0f, 1f)
            Math3D.samplePose7(M4_INSPECT_KEYS, t, tmpW)
            bx += tmpW[0]; by += tmpW[1]; bz += tmpW[2]
            brx += tmpW[3]; bry += tmpW[4]; brz += tmpW[5]
            camRoll += tmpW[5] * 0.045f
            if (weapon == WeaponType.M4A1 && t in 0.42f..0.72f) {
                val p = Math3D.bellCurve((t - 0.42f) / 0.30f)
                handleOffZ = p * 0.036f
                boltOffZ = maxOf(boltOffZ, handleOffZ * 0.92f)
            }
            if (weapon == WeaponType.KARAMBIT) {
                brz += Math3D.easeInOutCubic(t) * 720f
            }
            if (t >= 1f) isInspecting = false
        }

        // --- Karambit Melee Slash ---
        if (weapon == WeaponType.KARAMBIT && slashTime >= 0f) {
            slashTime += dt
            val t = Math3D.clamp(slashTime / slashDuration, 0f, 1f)
            val arc = sin(Math3D.easeOutCubic(t) * PI.toFloat())
            val dir = if (slashCombo == 0) 1f else -1f
            bx -= arc * 0.35f * dir + (if (dir < 0) -0.17f * arc else 0f)
            by += arc * 0.055f
            bz -= arc * 0.145f
            brx -= arc * 26f
            bry += arc * 56f * dir
            brz += arc * 66f * dir
            if (t >= 1f) slashTime = -1f
        }

        // Final weapon transform with clamped inertia sway, wrist turn roll lag, smooth figure-8 bob & shoulder bracing!
        val swayScale = 1f - adsBlend * 0.78f
        val sx = Math3D.clamp(spSwayX[0], -0.018f, 0.018f)
        val sy = Math3D.clamp(spSwayY[0], -0.014f, 0.014f)
        val braceLeanZ = -braceTension * 0.008f
        val braceLeanP = -braceTension * 1.45f
        posX = bx + bobX + breatheX + sx * swayScale
        posY = by + bobY + breatheY + sy * swayScale + spCrouchDip[0] * 0.016f + spKickZ[0] * 0.022f + spKickP[0] * 0.00075f
        posZ = bz + bobZ + spKickZ[0] + braceLeanZ
        rotX = brx + spKickP[0] + braceLeanP + sy * 64f * swayScale + breatheR * 0.35f
        rotY = bry + spKickY[0] + sx * -88f * swayScale
        rotZ = brz + spKickR[0] + breatheR + sx * 360f * (1f - adsBlend * 0.55f)
    }

    private fun animateM4TacticalReload(t: Float) {
        Math3D.samplePose7(M4_TAC_WEAPON, t, tmpW)
        Math3D.samplePose7(M4_TAC_MAG, t, tmpM)
        Math3D.samplePose7(M4_TAC_HAND, t, tmpH)
        tmpC[0] = tmpW[5] * 0.022f // Gentle head tilt, zero screen shake
        tmpC[1] = 0f

        if (t >= 0.18f && !reloadMagOutPlayed) {
            reloadMagOutPlayed = true
            soundEngine.playMagOut()
            spKickP[1] += 14f
            spKickZ[1] -= 0.12f
        }
        if (t >= 0.68f && !reloadMagInPlayed) {
            reloadMagInPlayed = true
            soundEngine.playMagIn()
            spKickP[1] -= 36f
            spKickZ[1] -= 0.26f
            spKickR[1] += 18f
        }
    }

    private fun animateM4EmptyReload(t: Float) {
        Math3D.samplePose7(M4_EMP_WEAPON, t, tmpW)
        Math3D.samplePose7(M4_EMP_MAG, t, tmpM)
        Math3D.samplePose7(M4_EMP_HAND, t, tmpH)
        tmpC[0] = tmpW[5] * 0.022f
        tmpC[1] = 0f

        if (t >= 0.15f && !reloadMagOutPlayed) {
            reloadMagOutPlayed = true
            soundEngine.playMagOut()
            spKickP[1] += 14f
            spKickZ[1] -= 0.12f
        }
        if (t >= 0.56f && !reloadMagInPlayed) {
            reloadMagInPlayed = true
            soundEngine.playMagIn()
            spKickP[1] -= 38f
            spKickZ[1] -= 0.28f
            spKickR[1] += 20f
        }
        // Physical ping-pong bolt catch depression right as the left hand strikes!
        if (t in 0.74f..0.83f) {
            boltCatchPress = Math3D.bellCurve((t - 0.74f) / 0.09f) * 1.15f
        }
        // Bolt catch slap releases the locked-back chrome BCG sharply home (weapon-only kick, rock-steady camera!)
        if (t >= 0.76f && !reloadBoltPlayed) {
            reloadBoltPlayed = true
            boltLockedBack = false
            boltCycle = 0.85f
            soundEngine.playBoltRack()
            spKickZ[1] += 0.52f
            spKickP[1] += 34f
            spKickR[1] -= 26f
        }
    }

    private fun animatePistolTacticalReload(t: Float) {
        Math3D.samplePose7(USP_TAC_WEAPON, t, tmpW)
        Math3D.samplePose7(USP_TAC_MAG, t, tmpM)
        Math3D.samplePose7(USP_TAC_HAND, t, tmpH)
        tmpC[0] = tmpW[5] * -0.020f
        tmpC[1] = 0f

        if (t >= 0.14f && !reloadMagOutPlayed) {
            reloadMagOutPlayed = true
            soundEngine.playMagOut()
            spKickP[1] += 12f
        }
        if (t >= 0.64f && !reloadMagInPlayed) {
            reloadMagInPlayed = true
            soundEngine.playMagIn()
            spKickP[1] -= 32f
            spKickZ[1] -= 0.18f
        }
    }

    private fun animatePistolEmptyReload(t: Float) {
        Math3D.samplePose7(USP_EMP_WEAPON, t, tmpW)
        Math3D.samplePose7(USP_EMP_MAG, t, tmpM)
        Math3D.samplePose7(USP_EMP_HAND, t, tmpH)
        tmpC[0] = tmpW[5] * -0.020f
        tmpC[1] = 0f

        if (t >= 0.12f && !reloadMagOutPlayed) {
            reloadMagOutPlayed = true
            soundEngine.playMagOut()
            spKickP[1] += 12f
        }
        if (t >= 0.52f && !reloadMagInPlayed) {
            reloadMagInPlayed = true
            soundEngine.playMagIn()
            spKickP[1] -= 34f
            spKickZ[1] -= 0.20f
        }
        // Left hand overhand pulls rear slide slightly then releases locked-back slide forward!
        if (t in 0.66f..0.77f) {
            val u = Math3D.clamp((t - 0.66f) / 0.11f, 0f, 1f)
            slideOffZ = 0.050f + u * 0.022f
        }
        if (t >= 0.77f && !reloadBoltPlayed) {
            reloadBoltPlayed = true
            slideLockedBack = false
            boltCycle = 0.65f
            soundEngine.playBoltRack()
            spKickZ[1] += 0.34f
            spKickP[1] += 22f
            spKickR[1] -= 18f
        }
    }

    companion object {
        // Keyframe format: [t, x, y, z, rx, ry, rz]
        // M4A1 left hand rests at (-0.010, -0.056, -0.308), magwell mouth is at (0, -0.025, -0.102)
        // So moving left hand onto magwell requires delta (~ +0.010, -0.055, +0.205)

        private val M4_TAC_WEAPON = floatArrayOf(
            0.00f,  0.000f,  0.000f,  0.000f,   0f,   0f,   0f,
            0.14f, -0.042f, -0.014f,  0.044f,  10f, -20f,  34f,
            0.22f, -0.046f, -0.008f,  0.046f,  13f, -22f,  37f,
            0.38f, -0.042f,  0.008f,  0.042f,  16f, -20f,  39f,
            0.50f, -0.040f,  0.014f,  0.040f,  18f, -22f,  40f,
            0.64f, -0.044f,  0.002f,  0.044f,  15f, -21f,  36f,
            0.70f, -0.046f,  0.028f,  0.036f,   9f, -20f,  31f, // Firm magwell seat impulse!
            0.76f, -0.040f,  0.032f,  0.034f,  10f, -18f,  28f, // Crisp baseplate palm smack!
            0.83f, -0.032f,  0.008f,  0.030f,   9f, -14f,  22f,
            0.92f, -0.008f, -0.004f,  0.004f,   1f,   2f,  -3f, // Natural overshoot settle
            1.00f,  0.000f,  0.000f,  0.000f,   0f,   0f,   0f
        )
        private val M4_TAC_MAG = floatArrayOf(
            0.00f,  0.000f,  0.000f,  0.000f,   0f,  0f,   0f,
            0.17f,  0.000f,  0.000f,  0.000f,   0f,  0f,   0f,
            0.24f,  0.000f, -0.055f,  0.012f, -10f,  0f,   4f, // Release & rock forward-down
            0.38f, -0.078f, -0.340f,  0.055f, -28f,  8f,  14f, // Pull clear out of frame
            0.48f, -0.095f, -0.440f,  0.068f, -32f,  8f,  16f, // Pouch swap
            0.60f, -0.018f, -0.105f,  0.022f, -14f,  2f,   5f, // Fresh mag aligned under mouth
            0.64f, -0.003f, -0.048f,  0.008f,  -6f,  0f,   1f, // Brief indexing beat
            0.69f,  0.000f,  0.000f,  0.000f,   0f,  0f,   0f, // Driven home!
            1.00f,  0.000f,  0.000f,  0.000f,   0f,  0f,   0f
        )
        private val M4_TAC_HAND = floatArrayOf(
            0.00f,  0.000f,  0.000f,  0.000f,   0f,  0f,   0f,
            0.14f,  0.008f, -0.066f,  0.205f,  16f, -6f,  -8f, // Grabs PMAG squarely
            0.24f,  0.008f, -0.120f,  0.214f,   6f, -4f,  -4f, // Pulls straight down with mag
            0.38f, -0.068f, -0.360f,  0.252f, -16f,  4f,   8f,
            0.48f, -0.085f, -0.420f,  0.262f, -20f,  4f,  10f,
            0.60f, -0.008f, -0.172f,  0.222f,   0f, -2f,  -2f,
            0.64f,  0.006f, -0.118f,  0.210f,  10f, -5f,  -6f,
            0.69f,  0.010f, -0.066f,  0.204f,  18f, -6f,  -8f, // Locks mag in
            0.73f,  0.010f, -0.112f,  0.204f,  10f, -5f,  -6f, // Pull hand slightly below baseplate
            0.77f,  0.010f, -0.068f,  0.204f,  20f, -5f,  -6f, // Firm upward palm slap on baseplate!
            0.82f,  0.006f, -0.095f,  0.195f,  10f, -4f,  -5f,
            0.91f, -0.004f,  0.004f, -0.008f,  -2f,  1f,   2f, // Overshoot return to foregrip
            1.00f,  0.000f,  0.000f,  0.000f,   0f,  0f,   0f
        )

        // M4A1 Empty Reload: rolls rifle left-side-up (+ry, -rz) so bright ribbed bolt catch faces camera before palm slap!
        private val M4_EMP_WEAPON = floatArrayOf(
            0.00f,  0.000f,  0.000f,  0.000f,   0f,   0f,   0f,
            0.12f, -0.044f, -0.016f,  0.046f,  10f, -20f,  35f,
            0.19f, -0.048f, -0.008f,  0.048f,  14f, -23f,  38f,
            0.32f, -0.042f,  0.008f,  0.044f,  16f, -21f,  40f,
            0.41f, -0.040f,  0.014f,  0.040f,  18f, -22f,  41f,
            0.52f, -0.046f,  0.000f,  0.044f,  15f, -21f,  36f,
            0.57f, -0.048f,  0.028f,  0.038f,   8f, -14f,  24f, // Hard magwell seat!
            0.65f, -0.072f,  0.016f,  0.056f,   5f,  24f, -24f, // Roll LEFT receiver & bright bolt catch cleanly toward camera!
            0.73f, -0.070f,  0.015f,  0.056f,   4f,  24f, -24f, // Hold clear unobstructed view of protruding paddle before slap
            0.77f, -0.052f,  0.006f,  0.062f,   2f,  18f, -16f, // Bolt catch slap impact + bolt slam kick!
            0.84f, -0.032f,  0.002f,  0.032f,   2f,  10f, -10f,
            0.93f, -0.006f, -0.003f,  0.004f,   1f,   2f,  -3f, // Shoulder settle overshoot
            1.00f,  0.000f,  0.000f,  0.000f,   0f,   0f,   0f
        )
        private val M4_EMP_MAG = floatArrayOf(
            0.00f,  0.000f,  0.000f,  0.000f,   0f,  0f,   0f,
            0.14f,  0.000f,  0.000f,  0.000f,   0f,  0f,   0f,
            0.20f,  0.000f, -0.060f,  0.012f, -10f,  0f,   4f,
            0.31f, -0.082f, -0.350f,  0.056f, -28f,  8f,  15f,
            0.40f, -0.098f, -0.440f,  0.068f, -32f,  8f,  16f,
            0.49f, -0.018f, -0.105f,  0.022f, -14f,  2f,   5f,
            0.53f, -0.003f, -0.048f,  0.008f,  -6f,  0f,   1f,
            0.56f,  0.000f,  0.000f,  0.000f,   0f,  0f,   0f,
            1.00f,  0.000f,  0.000f,  0.000f,   0f,  0f,   0f
        )
        private val M4_EMP_HAND = floatArrayOf(
            0.00f,  0.000f,  0.000f,  0.000f,   0f,   0f,   0f,
            0.12f,  0.008f, -0.066f,  0.205f,  16f,  -6f,  -8f,
            0.20f,  0.008f, -0.124f,  0.214f,   6f,  -4f,  -4f,
            0.31f, -0.072f, -0.365f,  0.252f, -16f,   4f,   8f,
            0.40f, -0.088f, -0.425f,  0.262f, -20f,   4f,  10f,
            0.49f, -0.008f, -0.172f,  0.222f,   0f,  -2f,  -2f,
            0.53f,  0.006f, -0.118f,  0.210f,  10f,  -5f,  -6f,
            0.56f,  0.010f, -0.066f,  0.204f,  18f,  -6f,  -8f,
            0.61f,  0.010f, -0.088f,  0.206f,  12f,  -5f,  -6f,
            0.67f, -0.078f,  0.024f,  0.238f,   8f, -10f, -34f, // Swing WIDE left clear of bolt catch
            0.73f, -0.078f,  0.060f,  0.246f,   8f, -10f, -36f, // Pause clearly to the left of bright paddle!
            0.77f, -0.024f,  0.062f,  0.246f,  12f,  -4f, -20f, // Crisp palm slap squarely onto bolt catch paddle!
            0.82f, -0.058f,  0.044f,  0.220f,   4f,  -6f, -24f, // Clean rebound off paddle
            0.93f, -0.004f,  0.004f, -0.008f,  -2f,   1f,   2f, // Return cleanly to foregrip
            1.00f,  0.000f,  0.000f,  0.000f,   0f,   0f,   0f
        )

        // USP-S Tactical & Empty Reloads (left hand follows angled grip axis & physically racks slide!)
        private val USP_TAC_WEAPON = floatArrayOf(
            0.00f,  0.000f,  0.000f,  0.000f,   0f,   0f,   0f,
            0.16f, -0.044f, -0.018f,  0.026f,  16f, -14f, -28f,
            0.34f, -0.048f, -0.010f,  0.026f,  20f, -16f, -32f,
            0.54f, -0.046f, -0.016f,  0.026f,  18f, -15f, -30f,
            0.66f, -0.046f,  0.010f,  0.022f,  12f, -14f, -26f, // Firm mag slap!
            0.84f, -0.008f, -0.003f,  0.004f,   1f,   2f,   3f,
            1.00f,  0.000f,  0.000f,  0.000f,   0f,   0f,   0f
        )
        private val USP_TAC_MAG = floatArrayOf(
            0.00f,  0.000f,  0.000f,  0.000f,   0f,  0f,  0f,
            0.14f,  0.000f,  0.000f,  0.000f,   0f,  0f,  0f,
            0.32f, -0.018f, -0.260f,  0.072f, -14f,  0f,  0f,
            0.46f, -0.028f, -0.340f,  0.095f, -18f,  0f,  0f,
            0.58f, -0.008f, -0.078f,  0.022f,  -4f,  0f,  0f,
            0.65f,  0.000f,  0.000f,  0.000f,   0f,  0f,  0f,
            1.00f,  0.000f,  0.000f,  0.000f,   0f,  0f,  0f
        )
        private val USP_TAC_HAND = floatArrayOf(
            0.00f,  0.000f,  0.000f,  0.000f,   0f,  0f,   0f,
            0.16f, -0.006f, -0.052f,  0.016f,   8f,  0f,  -6f,
            0.34f, -0.018f, -0.265f,  0.068f, -10f,  0f,   4f,
            0.46f, -0.024f, -0.320f,  0.088f, -12f,  0f,   4f,
            0.58f, -0.004f, -0.085f,  0.024f,   4f,  0f,  -4f,
            0.66f,  0.000f, -0.014f,  0.006f,   8f,  0f,  -4f,
            0.84f, -0.002f,  0.004f, -0.002f,  -1f,  0f,   1f,
            1.00f,  0.000f,  0.000f,  0.000f,   0f,  0f,   0f
        )

        private val USP_EMP_WEAPON = floatArrayOf(
            0.00f,  0.000f,  0.000f,  0.000f,   0f,   0f,   0f,
            0.12f, -0.046f, -0.018f,  0.028f,  16f, -14f, -28f,
            0.28f, -0.050f, -0.008f,  0.028f,  20f, -16f, -32f,
            0.44f, -0.046f, -0.016f,  0.028f,  18f, -15f, -30f,
            0.53f, -0.046f,  0.012f,  0.022f,  12f, -14f, -26f, // Mag seated!
            0.65f, -0.030f, -0.004f,  0.024f,   8f,  -8f, -18f, // Present rear slide
            0.76f, -0.024f, -0.010f,  0.042f,   3f,  -6f, -14f, // Pull slide back
            0.80f, -0.018f, -0.002f,  0.014f,   1f,  -4f,  -8f, // Slide slams home!
            0.92f, -0.006f, -0.002f,  0.003f,   1f,   2f,   2f,
            1.00f,  0.000f,  0.000f,  0.000f,   0f,   0f,   0f
        )
        private val USP_EMP_MAG = floatArrayOf(
            0.00f,  0.000f,  0.000f,  0.000f,   0f,  0f,  0f,
            0.11f,  0.000f,  0.000f,  0.000f,   0f,  0f,  0f,
            0.26f, -0.018f, -0.260f,  0.072f, -14f,  0f,  0f,
            0.37f, -0.028f, -0.340f,  0.095f, -18f,  0f,  0f,
            0.47f, -0.008f, -0.078f,  0.022f,  -4f,  0f,  0f,
            0.52f,  0.000f,  0.000f,  0.000f,   0f,  0f,  0f,
            1.00f,  0.000f,  0.000f,  0.000f,   0f,  0f,  0f
        )
        private val USP_EMP_HAND = floatArrayOf(
            0.00f,  0.000f,  0.000f,  0.000f,   0f,   0f,   0f,
            0.12f, -0.006f, -0.052f,  0.016f,   8f,   0f,  -6f,
            0.26f, -0.018f, -0.265f,  0.068f, -10f,   0f,   4f,
            0.37f, -0.024f, -0.320f,  0.088f, -12f,   0f,   4f,
            0.47f, -0.004f, -0.085f,  0.024f,   4f,   0f,  -4f,
            0.53f,  0.000f, -0.014f,  0.006f,   8f,   0f,  -4f,
            0.66f,  0.014f,  0.096f,  0.008f,  -8f, -10f, -22f, // Overhand grab slide!
            0.76f,  0.014f,  0.096f,  0.044f, -10f, -10f, -24f, // Pull slide back!
            0.80f, -0.014f,  0.086f,  0.052f,  -6f,  -4f, -16f, // Release!
            0.93f, -0.002f,  0.004f, -0.002f,  -1f,   0f,   1f,
            1.00f,  0.000f,  0.000f,  0.000f,   0f,   0f,   0f
        )

        private val M4_INSPECT_KEYS = floatArrayOf(
            0.00f,  0.000f,  0.000f,  0.000f,   0f,   0f,   0f,
            0.18f, -0.098f,  0.032f,  0.042f,  12f, -34f,  42f,
            0.42f, -0.112f,  0.040f,  0.038f,  16f, -38f,  46f,
            0.66f, -0.082f,  0.028f,  0.036f,   8f,  26f,  12f,
            0.84f, -0.040f,  0.010f,  0.020f,   4f,   8f,   6f,
            1.00f,  0.000f,  0.000f,  0.000f,   0f,   0f,   0f
        )
    }
}
