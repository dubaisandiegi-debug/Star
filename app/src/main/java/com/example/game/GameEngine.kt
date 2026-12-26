package com.example.game

import android.content.Context
import com.example.game.audio.SoundEngine
import com.example.game.math.AABB
import com.example.game.math.Math3D
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class TacticalTarget(
    var x: Float, var z: Float,
    var homeX: Float, var patrolAmp: Float, var patrolSpeed: Float,
    var phaseOffset: Float,
    var hp: Float = 100f,
    var maxHp: Float = 100f,
    var alive: Boolean = true,
    var fallAngle: Float = 0f,     // 0 upright -> 88 knocked down
    var hitFlash: Float = 0f,
    var staggerTilt: Float = 0f,
    var respawnTimer: Float = 0f
)

class SteelGong(val x: Float, val z: Float, var swingAngle: Float = 0f, var swingVel: Float = 0f, var hitFlash: Float = 0f)

class HazardDrum(val x: Float, val z: Float, var alive: Boolean = true, var respawnTimer: Float = 0f)

class ShellCasing(
    var active: Boolean = false,
    var x: Float = 0f, var y: Float = 0f, var z: Float = 0f,
    var vx: Float = 0f, var vy: Float = 0f, var vz: Float = 0f,
    var rx: Float = 0f, var ry: Float = 0f, var rz: Float = 0f,
    var vrx: Float = 0f, var vry: Float = 0f,
    var age: Float = 0f, var bounced: Boolean = false
)

class Tracer(
    var active: Boolean = false,
    var x0: Float = 0f, var y0: Float = 0f, var z0: Float = 0f,
    var x1: Float = 0f, var y1: Float = 0f, var z1: Float = 0f,
    var age: Float = 0f, var life: Float = 0.09f
)

class Particle(
    var active: Boolean = false,
    var x: Float = 0f, var y: Float = 0f, var z: Float = 0f,
    var vx: Float = 0f, var vy: Float = 0f, var vz: Float = 0f,
    var size: Float = 0.08f, var age: Float = 0f, var life: Float = 0.4f,
    var isSmoke: Boolean = false,
    var r: Float = 1f, var g: Float = 0.72f, var b: Float = 0.2f
)

class Decal(
    var active: Boolean = false,
    var x: Float = 0f, var y: Float = 0f, var z: Float = 0f,
    var nx: Float = 0f, var ny: Float = 0f, var nz: Float = 1f,
    var age: Float = 0f
)

class GameEngine(context: Context) {
    private val prefs = context.getSharedPreferences("black_site_prefs", Context.MODE_PRIVATE)
    val soundEngine = SoundEngine(context)
    val animator = WeaponAnimator(soundEngine)

    private val _hudState = MutableStateFlow(HudSnapshot(bestScore = prefs.getInt("best_score", 0)))
    val hudState: StateFlow<HudSnapshot> = _hudState.asStateFlow()

    // Player state
    var playerX = 0f
    var playerY = 1.65f
    var playerZ = 3.2f
    var yaw = 0f      // 0 faces -Z downrange
    var pitch = 0f
    private var moveInputX = 0f
    private var moveInputY = 0f
    private var moveVelX = 0f
    private var moveVelZ = 0f
    private var isFiringHeld = false
    private var fireJustPressed = false
    private var burstRemaining = 0
    private var fireCooldown = 0f
    private var wantsAds = false
    private var isCrouching = false
    var sensitivity = 1.0f

    // Game mode / stats
    @Volatile
    var phase: GamePhase = GamePhase.TITLE
    var currentWeapon: WeaponType = WeaponType.M4A1
    var fireMode: FireMode = FireMode.AUTO
    private val ammoMag = mutableMapOf(
        WeaponType.M4A1 to WeaponType.M4A1.magSize,
        WeaponType.USPS to WeaponType.USPS.magSize,
        WeaponType.KARAMBIT to 0
    )
    private val ammoReserve = mutableMapOf(
        WeaponType.M4A1 to WeaponType.M4A1.reserveStart,
        WeaponType.USPS to WeaponType.USPS.reserveStart,
        WeaponType.KARAMBIT to 0
    )

    var score = 0
    var bestScore = prefs.getInt("best_score", 0)
    var wave = 1
    var waveKills = 0
    var streak = 0
    private var streakTimer = 0f
    var totalKills = 0
    var totalHeadshots = 0
    var shotsFired = 0
    var shotsHit = 0

    // Agent Focus (Slow-Mo Bullet Time!)
    var isFocusActive = false
    var focusEnergy = 1.0f

    // Dynamic VFX timers & point light
    var muzzleFlashTimer = 0f
    var muzzleFlashScale = 1f
    var pointLightX = 0f; var pointLightY = 1.5f; var pointLightZ = 0f
    var pointLightR = 1f; var pointLightG = 0.68f; var pointLightB = 0.25f
    var pointLightIntensity = 0f
    var hitMarkerAlpha = 0f
    var hitMarkerCrit = false
    var killFeedText = ""
    var killFeedAlpha = 0f
    var titleOrbitTime = 0f

    // Colliders populated from EnvironmentScene
    private var worldColliders: List<AABB> = emptyList()

    // Reactive world entities
    val targets = mutableListOf<TacticalTarget>()
    val gongs = mutableListOf<SteelGong>()
    val drums = mutableListOf<HazardDrum>()

    // Zero-allocation pools!
    val casings = Array(28) { ShellCasing() }
    private var casingIdx = 0
    val tracers = Array(14) { Tracer() }
    private var tracerIdx = 0
    val particles = Array(96) { Particle() }
    private var particleIdx = 0
    val decals = Array(42) { Decal() }
    private var decalIdx = 0

    // FPS tracker & HUD throttle
    private var frameCount = 0
    private var fpsTimer = 0f
    private var currentFps = 60
    private var hudEmitTimer = 0f
    private var totalTime = 0f

    // Scratch arrays (zero per-frame allocations!)
    private val tmpFwd = FloatArray(3)
    private val tmpRight = FloatArray(3)
    private val tmpNorm = FloatArray(3)

    init {
        animator.onReloadComplete = {
            completeReload()
        }
        animator.onSwitchSwap = { next ->
            currentWeapon = next
            animator.resetForWeapon(next)
            animator.syncEmptyState(next, ammoMag[next] ?: 0)
            emitHud()
        }
        setupRangeEntities()
    }

    fun setWorldColliders(colliders: List<AABB>) {
        worldColliders = colliders
    }

    private fun setupRangeEntities() {
        targets.clear()
        gongs.clear()
        drums.clear()

        // Armored tactical spy targets staggered across 10m, 20m, 30m lanes
        targets.add(TacticalTarget(-2.8f, -10.5f, -2.8f, 1.4f, 0.9f, 0.2f))
        targets.add(TacticalTarget(2.6f, -14.2f, 2.6f, 1.8f, 1.15f, 1.8f))
        targets.add(TacticalTarget(-5.2f, -21.0f, -5.2f, 1.5f, 1.3f, 3.1f))
        targets.add(TacticalTarget(0.0f, -26.5f, 0.0f, 3.2f, 1.1f, 0.9f))
        targets.add(TacticalTarget(5.4f, -29.0f, 5.4f, 1.6f, 1.4f, 2.4f))
        targets.add(TacticalTarget(-3.0f, -34.5f, -3.0f, 2.8f, 1.5f, 4.2f))

        // Hanging steel gong targets (react with pendulum swing physics!)
        gongs.add(SteelGong(-7.2f, -15.5f))
        gongs.add(SteelGong(7.4f, -19.5f))
        gongs.add(SteelGong(0.0f, -36.5f))

        // Explosive tactical red hazard drums
        drums.add(HazardDrum(-6.4f, -7.8f))
        drums.add(HazardDrum(4.5f, -24.5f))
        drums.add(HazardDrum(1.4f, -31.8f))
    }

    fun startGame() {
        phase = GamePhase.PLAYING
        playerX = 0f; playerZ = 3.2f; playerY = 1.65f
        yaw = 0f; pitch = 0f
        score = 0; wave = 1; waveKills = 0; streak = 0; streakTimer = 0f
        totalKills = 0; totalHeadshots = 0; shotsFired = 0; shotsHit = 0
        focusEnergy = 1f; isFocusActive = false
        wantsAds = false; isCrouching = false; isFiringHeld = false
        ammoMag[WeaponType.M4A1] = WeaponType.M4A1.magSize
        ammoMag[WeaponType.USPS] = WeaponType.USPS.magSize
        ammoReserve[WeaponType.M4A1] = WeaponType.M4A1.reserveStart
        ammoReserve[WeaponType.USPS] = WeaponType.USPS.reserveStart
        currentWeapon = WeaponType.M4A1
        moveVelX = 0f
        moveVelZ = 0f
        animator.resetForWeapon(WeaponType.M4A1)
        animator.syncEmptyState(WeaponType.M4A1, WeaponType.M4A1.magSize)
        setupRangeEntities()
        decals.forEach { it.active = false }
        emitHud()
    }

    fun togglePause() {
        phase = when (phase) {
            GamePhase.PLAYING -> GamePhase.PAUSED
            GamePhase.PAUSED -> GamePhase.PLAYING
            GamePhase.TITLE -> GamePhase.TITLE
        }
        isFiringHeld = false
        emitHud()
    }

    fun setMoveInput(x: Float, y: Float) {
        moveInputX = Math3D.clamp(x, -1f, 1f)
        moveInputY = Math3D.clamp(y, -1f, 1f)
    }

    fun addLookDelta(dx: Float, dy: Float) {
        if (phase != GamePhase.PLAYING) return
        val cdx = Math3D.clamp(dx, -80f, 80f)
        val cdy = Math3D.clamp(dy, -80f, 80f)
        val adsMul = if (wantsAds) 0.58f else 1.0f
        val sensScale = 0.14f * sensitivity * adsMul
        yaw += cdx * sensScale
        pitch = Math3D.clamp(pitch - cdy * sensScale, -55f, 65f)
        animator.addLookSway(cdx * sensScale, cdy * sensScale)
    }

    fun setFiring(held: Boolean) {
        if (held && !isFiringHeld) fireJustPressed = true
        isFiringHeld = held
    }

    fun toggleAds() {
        if (phase != GamePhase.PLAYING) return
        wantsAds = !wantsAds
        emitHud()
    }

    fun setAds(enabled: Boolean) {
        wantsAds = enabled
    }

    fun toggleCrouch() {
        if (phase != GamePhase.PLAYING) return
        isCrouching = !isCrouching
        emitHud()
    }

    fun triggerReload() {
        if (phase != GamePhase.PLAYING) return
        val w = currentWeapon
        if (w == WeaponType.KARAMBIT) return
        val mag = ammoMag[w] ?: 0
        val res = ammoReserve[w] ?: 0
        if (mag >= w.magSize || res <= 0) return
        wantsAds = false
        animator.startReload(w, empty = (mag == 0))
        emitHud()
    }

    private fun completeReload() {
        val w = currentWeapon
        if (w == WeaponType.KARAMBIT) return
        val mag = ammoMag[w] ?: 0
        val res = ammoReserve[w] ?: 0
        val needed = w.magSize - mag
        val take = minOf(needed, res)
        ammoMag[w] = mag + take
        ammoReserve[w] = res - take
        emitHud()
    }

    fun switchWeapon(target: WeaponType) {
        if (phase != GamePhase.PLAYING) return
        wantsAds = false
        burstRemaining = 0
        animator.startSwitch(target, currentWeapon)
        emitHud()
    }

    fun cycleWeapon() {
        val next = when (currentWeapon) {
            WeaponType.M4A1 -> WeaponType.USPS
            WeaponType.USPS -> WeaponType.KARAMBIT
            WeaponType.KARAMBIT -> WeaponType.M4A1
        }
        switchWeapon(next)
    }

    fun cycleFireMode() {
        if (currentWeapon != WeaponType.M4A1) return
        fireMode = when (fireMode) {
            FireMode.AUTO -> FireMode.BURST
            FireMode.BURST -> FireMode.SEMI
            FireMode.SEMI -> FireMode.AUTO
        }
        soundEngine.playDryFire()
        emitHud()
    }

    fun toggleSuppressor() {
        if (phase != GamePhase.PLAYING) return
        animator.startSuppressorToggle(currentWeapon)
        emitHud()
    }

    fun triggerInspect() {
        if (phase != GamePhase.PLAYING) return
        wantsAds = false
        animator.startInspect(currentWeapon)
    }

    fun toggleFocus() {
        if (phase != GamePhase.PLAYING) return
        if (isFocusActive) {
            isFocusActive = false
        } else if (focusEnergy > 0.15f) {
            isFocusActive = true
        }
        emitHud()
    }

    fun toggleMute() {
        soundEngine.isMuted = !soundEngine.isMuted
        emitHud()
    }

    fun setSensitivityValue(v: Float) {
        sensitivity = Math3D.clamp(v, 0.4f, 2.2f)
        emitHud()
    }

    fun update(rawDt: Float) {
        val dt = Math3D.clamp(rawDt, 0.001f, 0.05f)
        totalTime += dt

        // FPS counter
        frameCount++
        fpsTimer += dt
        if (fpsTimer >= 0.5f) {
            currentFps = (frameCount / fpsTimer).toInt().coerceIn(1, 240)
            frameCount = 0
            fpsTimer = 0f
        }

        if (phase == GamePhase.TITLE) {
            titleOrbitTime += dt
            soundEngine.slowMoFactor = 1.0f
            animator.update(dt, WeaponType.M4A1, 0f, 0f, 0f, false, false, isTitleScreen = true)
            updateWorldEntities(dt * 0.5f)
            hudEmitTimer += dt
            if (hudEmitTimer >= 0.15f) {
                hudEmitTimer = 0f
                emitHud()
            }
            return
        }

        if (phase == GamePhase.PAUSED) {
            return
        }

        // Agent Focus (slow-mo bullet time!)
        if (isFocusActive) {
            focusEnergy = (focusEnergy - dt * 0.24f).coerceAtLeast(0f)
            if (focusEnergy <= 0.01f) isFocusActive = false
        } else {
            focusEnergy = (focusEnergy + dt * 0.14f).coerceAtMost(1f)
        }
        val timeScale = if (isFocusActive) 0.36f else 1.0f
        soundEngine.slowMoFactor = if (isFocusActive) 0.58f else 1.0f
        val simDt = dt * timeScale

        // Grounded movement with realistic inertia acceleration & braking (responsive even during slow-mo!)
        val moveDt = dt * (if (isFocusActive) 0.65f else 1.0f)
        val moveLen = sqrt(moveInputX * moveInputX + moveInputY * moveInputY)
        val speed = if (isCrouching) 3.1f else if (wantsAds) 3.4f else 5.8f
        var targetVelX = 0f
        var targetVelZ = 0f
        if (moveLen > 0.04f) {
            Math3D.forwardFromYawPitch(yaw, 0f, tmpFwd)
            Math3D.rightFromYaw(yaw, tmpRight)
            val normLen = if (moveLen > 1f) moveLen else 1f
            val ix = moveInputX / normLen
            val iy = moveInputY / normLen
            targetVelX = (tmpRight[0] * ix + tmpFwd[0] * iy) * speed
            targetVelZ = (tmpRight[2] * ix + tmpFwd[2] * iy) * speed
        }
        val accelRate = if (moveLen > 0.04f) 14.5f else 12.5f
        moveVelX = Math3D.expDecay(moveVelX, targetVelX, accelRate, moveDt)
        moveVelZ = Math3D.expDecay(moveVelZ, targetVelZ, accelRate, moveDt)
        val velSpeed = sqrt(moveVelX * moveVelX + moveVelZ * moveVelZ)
        if (velSpeed > 0.01f) {
            moveWithCollision(moveVelX * moveDt, moveVelZ * moveDt)
        }

        // Smooth eye height for crouch
        val targetEyeY = if (isCrouching) 1.08f else 1.65f
        playerY = Math3D.expDecay(playerY, targetEyeY, 10f, dt)

        // Animator runs crisp in real/slightly slowed time with real velocity ratio & strafe lean
        val animMoveSpeed = Math3D.clamp(velSpeed / 5.8f, 0f, 1f)
        animator.update(
            dt = dt * (if (isFocusActive) 0.62f else 1.0f),
            weapon = currentWeapon,
            moveSpeed = animMoveSpeed,
            strafeInput = moveInputX,
            forwardInput = moveInputY,
            wantsAds = wantsAds,
            isCrouching = isCrouching,
            isTitleScreen = false
        )

        // Firing logic
        fireCooldown = (fireCooldown - dt * (if (isFocusActive) 0.52f else 1.0f)).coerceAtLeast(0f)
        val canFire = !animator.isReloading && !animator.isSwitching && !animator.isTogglingSupp && fireCooldown <= 0f

        if (currentWeapon == WeaponType.M4A1) {
            val wantsShot = when (fireMode) {
                FireMode.AUTO -> isFiringHeld
                FireMode.BURST -> {
                    if (fireJustPressed) burstRemaining = 3
                    burstRemaining > 0
                }
                FireMode.SEMI -> fireJustPressed
            }
            if (wantsShot && canFire) {
                fireWeapon()
                if (fireMode == FireMode.BURST) burstRemaining = (burstRemaining - 1).coerceAtLeast(0)
            }
        } else {
            if ((fireJustPressed || (currentWeapon == WeaponType.KARAMBIT && isFiringHeld)) && canFire) {
                fireWeapon()
            }
        }
        fireJustPressed = false

        // Decay hitmarkers, kill feed, streak & flash light
        hitMarkerAlpha = (hitMarkerAlpha - dt * 4.0f).coerceAtLeast(0f)
        killFeedAlpha = (killFeedAlpha - dt * 0.85f).coerceAtLeast(0f)
        muzzleFlashTimer = (muzzleFlashTimer - simDt).coerceAtLeast(0f)
        pointLightIntensity = Math3D.expDecay(pointLightIntensity, 0f, 18f, dt)
        if (streakTimer > 0f) {
            streakTimer -= dt
            if (streakTimer <= 0f) streak = 0
        }

        // Update targets, steel gongs, drums & VFX pools
        updateWorldEntities(simDt)
        updatePools(simDt)

        hudEmitTimer += dt
        if (hudEmitTimer >= 0.05f) {
            hudEmitTimer = 0f
            emitHud()
        }
    }

    private fun moveWithCollision(dx: Float, dz: Float) {
        val r = 0.42f
        val nextX = playerX + dx
        var hitX = false
        for (b in worldColliders) {
            if (playerY > b.minY && 0.2f < b.maxY && nextX + r > b.minX && nextX - r < b.maxX && playerZ + r > b.minZ && playerZ - r < b.maxZ) {
                hitX = true; break
            }
        }
        if (!hitX) playerX = nextX

        val nextZ = playerZ + dz
        var hitZ = false
        for (b in worldColliders) {
            if (playerY > b.minY && 0.2f < b.maxY && playerX + r > b.minX && playerX - r < b.maxX && nextZ + r > b.minZ && nextZ - r < b.maxZ) {
                hitZ = true; break
            }
        }
        if (!hitZ) playerZ = nextZ
    }

    private fun fireWeapon() {
        val w = currentWeapon
        if (w == WeaponType.KARAMBIT) {
            fireCooldown = w.fireInterval
            soundEngine.playKnifeSlash()
            animator.triggerShotRecoil(w, suppressed = true)
            performMeleeSlash()
            return
        }

        val mag = ammoMag[w] ?: 0
        if (mag <= 0) {
            soundEngine.playDryFire()
            fireCooldown = 0.22f
            burstRemaining = 0
            triggerReload()
            return
        }

        val newMag = mag - 1
        ammoMag[w] = newMag
        animator.syncEmptyState(w, newMag)
        shotsFired++
        fireCooldown = w.fireInterval
        val suppressed = (w == WeaponType.M4A1 && animator.m4Suppressed) || w == WeaponType.USPS

        if (w == WeaponType.M4A1) {
            soundEngine.playM4Shot(suppressed)
        } else {
            soundEngine.playPistolShot()
        }

        animator.triggerShotRecoil(w, suppressed)

        // Muzzle flash & warm dynamic light illuminating rails, hands & bunker!
        muzzleFlashTimer = if (suppressed) 0.025f else 0.052f
        muzzleFlashScale = if (suppressed) 0.42f else Random.nextFloat() * 0.45f + 0.85f
        Math3D.forwardFromYawPitch(yaw + animator.camRecoilYaw, pitch + animator.camRecoilPitch, tmpFwd)
        pointLightX = playerX + tmpFwd[0] * 0.8f
        pointLightY = playerY + tmpFwd[1] * 0.8f - 0.1f
        pointLightZ = playerZ + tmpFwd[2] * 0.8f
        pointLightR = 1.0f; pointLightG = 0.70f; pointLightB = 0.26f
        pointLightIntensity = if (suppressed) 0.65f else 3.4f

        // Eject spinning 3D brass shell casing!
        spawnCasing(w)

        // Compute ray direction with slight weapon spread
        val spreadDeg = when {
            wantsAds -> if (w == WeaponType.M4A1) 0.25f else 0.35f
            isCrouching -> 0.85f
            else -> if (w == WeaponType.M4A1) 1.5f else 1.2f
        }
        val rYaw = yaw + animator.camRecoilYaw + (Random.nextFloat() * 2f - 1f) * spreadDeg
        val rPitch = pitch + animator.camRecoilPitch + (Random.nextFloat() * 2f - 1f) * spreadDeg
        Math3D.forwardFromYawPitch(rYaw, rPitch, tmpFwd)
        performBulletRaycast(playerX, playerY, playerZ, tmpFwd[0], tmpFwd[1], tmpFwd[2], w)

        if (ammoMag[w] == 0 && (ammoReserve[w] ?: 0) > 0) {
            triggerReload()
        }
    }

    private fun performMeleeSlash() {
        Math3D.forwardFromYawPitch(yaw, pitch, tmpFwd)
        for (t in targets) {
            if (!t.alive) continue
            val dx = t.x - playerX
            val dz = t.z - playerZ
            val dist = sqrt(dx * dx + dz * dz)
            if (dist < 3.4f) {
                val dot = (dx * tmpFwd[0] + dz * tmpFwd[2]) / dist.coerceAtLeast(0.01f)
                if (dot > 0.45f) {
                    applyTargetHit(t, WeaponType.KARAMBIT.damage, crit = true, t.x, 1.35f, t.z)
                    return
                }
            }
        }
    }

    private fun performBulletRaycast(ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float, weapon: WeaponType) {
        var bestDist = 60f
        var hitKind = 0 // 0 none, 1 wall, 2 target body, 3 target head, 4 gong, 5 drum
        var hitTarget: TacticalTarget? = null
        var hitGong: SteelGong? = null
        var hitDrum: HazardDrum? = null
        var hitNx = 0f; var hitNy = 1f; var hitNz = 0f

        // Check static environment walls/pillars/crates
        for (b in worldColliders) {
            val d = Math3D.intersectRayAABB(ox, oy, oz, dx, dy, dz, b, bestDist, tmpNorm)
            if (d in 0f..bestDist) {
                bestDist = d
                hitKind = 1
                hitNx = tmpNorm[0]; hitNy = tmpNorm[1]; hitNz = tmpNorm[2]
            }
        }
        // Floor check
        if (dy < -1e-4f) {
            val fd = -oy / dy
            if (fd in 0f..bestDist) {
                bestDist = fd
                hitKind = 1
                hitNx = 0f; hitNy = 1f; hitNz = 0f
            }
        }

        // Check armored targets (head sphere + torso AABB!)
        for (t in targets) {
            if (!t.alive) continue
            val hd = Math3D.intersectRaySphere(ox, oy, oz, dx, dy, dz, t.x, 1.66f, t.z, 0.24f, bestDist)
            if (hd in 0f..bestDist) {
                bestDist = hd; hitKind = 3; hitTarget = t; hitNx = -dx; hitNy = 0f; hitNz = -dz
            }
            val box = AABB(t.x - 0.36f, 0.56f, t.z - 0.20f, t.x + 0.36f, 1.48f, t.z + 0.20f)
            val bd = Math3D.intersectRayAABB(ox, oy, oz, dx, dy, dz, box, bestDist, tmpNorm)
            if (bd in 0f..bestDist) {
                bestDist = bd; hitKind = 2; hitTarget = t; hitNx = tmpNorm[0]; hitNy = tmpNorm[1]; hitNz = tmpNorm[2]
            }
        }

        // Check hanging steel gongs
        for (g in gongs) {
            val gd = Math3D.intersectRaySphere(ox, oy, oz, dx, dy, dz, g.x, 1.38f, g.z, 0.38f, bestDist)
            if (gd in 0f..bestDist) {
                bestDist = gd; hitKind = 4; hitGong = g; hitNx = 0f; hitNy = 0f; hitNz = 1f
            }
        }

        // Check explosive hazard drums
        for (dr in drums) {
            if (!dr.alive) continue
            val box = AABB(dr.x - 0.38f, 0f, dr.z - 0.38f, dr.x + 0.38f, 1.15f, dr.z + 0.38f)
            val dd = Math3D.intersectRayAABB(ox, oy, oz, dx, dy, dz, box, bestDist, tmpNorm)
            if (dd in 0f..bestDist) {
                bestDist = dd; hitKind = 5; hitDrum = dr; hitNx = tmpNorm[0]; hitNy = tmpNorm[1]; hitNz = tmpNorm[2]
            }
        }

        val hx = ox + dx * bestDist
        val hy = oy + dy * bestDist
        val hz = oz + dz * bestDist

        // Spawn glowing bullet tracer from right of weapon muzzle toward impact!
        Math3D.rightFromYaw(yaw, tmpRight)
        spawnTracer(
            ox + tmpRight[0] * 0.14f + dx * 0.65f,
            oy - 0.11f + dy * 0.65f,
            oz + tmpRight[2] * 0.14f + dz * 0.65f,
            hx, hy, hz
        )
        // Subtle barrel heat smoke puff
        spawnSmoke(ox + tmpRight[0] * 0.12f + dx * 0.72f, oy - 0.08f + dy * 0.72f, oz + tmpRight[2] * 0.12f + dz * 0.72f)

        when (hitKind) {
            1 -> {
                spawnDecal(hx + hitNx * 0.01f, hy + hitNy * 0.01f, hz + hitNz * 0.01f, hitNx, hitNy, hitNz)
                spawnSparks(hx, hy, hz, hitNx, hitNy, hitNz, 8, 1f, 0.85f, 0.6f)
            }
            2 -> {
                shotsHit++
                hitTarget?.let { applyTargetHit(it, weapon.damage, crit = false, hx, hy, hz) }
            }
            3 -> {
                shotsHit++
                hitTarget?.let { applyTargetHit(it, weapon.damage * weapon.headshotMultiplier, crit = true, hx, hy, hz) }
            }
            4 -> {
                shotsHit++
                hitGong?.let {
                    it.swingVel += 11.5f
                    it.hitFlash = 1.0f
                    score += 50
                    hitMarkerAlpha = 1f; hitMarkerCrit = false
                    soundEngine.playHit(false)
                    spawnSparks(hx, hy, hz, 0f, 0.2f, 1f, 14, 1f, 0.82f, 0.24f)
                }
            }
            5 -> {
                shotsHit++
                hitDrum?.let { detonateDrum(it) }
            }
        }
    }

    private fun applyTargetHit(t: TacticalTarget, dmg: Float, crit: Boolean, hx: Float, hy: Float, hz: Float) {
        t.hp -= dmg
        t.hitFlash = 1f
        t.staggerTilt = (if (crit) -18f else -9f)
        hitMarkerAlpha = 1f
        hitMarkerCrit = crit
        if (crit) animator.triggerHeadshotZoom()
        soundEngine.playHit(crit)
        spawnSparks(hx, hy, hz, 0f, 0.3f, 1f, if (crit) 18 else 10, 1f, if (crit) 0.45f else 0.78f, 0.15f)

        if (t.hp <= 0f) {
            t.alive = false
            t.respawnTimer = 3.2f
            totalKills++
            if (crit) totalHeadshots++
            streak++
            streakTimer = 4.5f
            val basePts = if (crit) 250 else 100
            val totalPts = basePts * (1 + (streak - 1).coerceAtMost(4))
            score += totalPts
            if (score > bestScore) {
                bestScore = score
                prefs.edit().putInt("best_score", bestScore).apply()
            }
            // Refill slight Agent Focus adrenaline on kills!
            focusEnergy = (focusEnergy + if (crit) 0.22f else 0.12f).coerceAtMost(1f)
            killFeedText = if (crit) "CRITICAL +$totalPts" else "NEUTRALIZED +$totalPts"
            killFeedAlpha = 1.6f
            waveKills++
            if (waveKills >= 6) {
                waveKills = 0
                wave++
                killFeedText = "WAVE $wave"
                killFeedAlpha = 2.0f
            }
            emitHud()
        }
    }

    private fun detonateDrum(dr: HazardDrum) {
        dr.alive = false
        dr.respawnTimer = 9.0f
        soundEngine.playM4Shot(false)
        spawnSparks(dr.x, 0.8f, dr.z, 0f, 1f, 0f, 36, 1.0f, 0.55f, 0.12f)
        for (i in 0 until 10) {
            spawnSmoke(
                dr.x + (Random.nextFloat() * 2f - 1f) * 0.6f,
                0.5f + Random.nextFloat() * 0.8f,
                dr.z + (Random.nextFloat() * 2f - 1f) * 0.6f,
                big = true
            )
        }
        pointLightX = dr.x; pointLightY = 1.8f; pointLightZ = dr.z
        pointLightR = 1.0f; pointLightG = 0.45f; pointLightB = 0.10f
        pointLightIntensity = 12f
        killFeedText = "DETONATION +300"
        killFeedAlpha = 1.8f
        score += 300
        if (score > bestScore) {
            bestScore = score
            prefs.edit().putInt("best_score", bestScore).apply()
        }
        // Splash neutralize nearby targets!
        for (t in targets) {
            if (!t.alive) continue
            val d = sqrt((t.x - dr.x) * (t.x - dr.x) + (t.z - dr.z) * (t.z - dr.z))
            if (d < 7.2f) {
                applyTargetHit(t, 150f, crit = true, t.x, 1.2f, t.z)
            }
        }
    }

    private fun updateWorldEntities(dt: Float) {
        val waveSpeed = 1f + (wave - 1) * 0.16f
        for (t in targets) {
            t.hitFlash = (t.hitFlash - dt * 5f).coerceAtLeast(0f)
            t.staggerTilt = Math3D.expDecay(t.staggerTilt, 0f, 9f, dt)
            if (t.alive) {
                t.x = t.homeX + sin(totalTime * t.patrolSpeed * waveSpeed + t.phaseOffset) * t.patrolAmp
                t.fallAngle = Math3D.expDecay(t.fallAngle, 0f, 11f, dt)
            } else {
                t.fallAngle = Math3D.expDecay(t.fallAngle, 86f, 10f, dt)
                t.respawnTimer -= dt
                if (t.respawnTimer <= 0f) {
                    t.alive = true
                    t.hp = t.maxHp + (wave - 1) * 15f
                }
            }
        }
        for (g in gongs) {
            val springAcc = -24f * g.swingAngle - 2.4f * g.swingVel
            g.swingVel += springAcc * dt
            g.swingAngle += g.swingVel * dt
            g.hitFlash = (g.hitFlash - dt * 4f).coerceAtLeast(0f)
        }
        for (dr in drums) {
            if (!dr.alive) {
                dr.respawnTimer -= dt
                if (dr.respawnTimer <= 0f) dr.alive = true
            }
        }
    }

    private fun spawnCasing(w: WeaponType) {
        val c = casings[casingIdx]
        casingIdx = (casingIdx + 1) % casings.size
        Math3D.rightFromYaw(yaw, tmpRight)
        Math3D.forwardFromYawPitch(yaw, pitch, tmpFwd)
        c.active = true
        c.x = playerX + tmpRight[0] * 0.22f + tmpFwd[0] * 0.32f
        c.y = playerY - 0.08f + tmpFwd[1] * 0.22f
        c.z = playerZ + tmpRight[2] * 0.22f + tmpFwd[2] * 0.32f
        val ejectSpd = if (w == WeaponType.M4A1) 2.2f else 1.7f
        c.vx = tmpRight[0] * ejectSpd + (Random.nextFloat() * 0.5f - 0.2f)
        c.vy = 1.65f + Random.nextFloat() * 0.65f
        c.vz = tmpRight[2] * ejectSpd + (Random.nextFloat() * 0.5f - 0.2f)
        c.rx = Random.nextFloat() * 360f
        c.ry = Random.nextFloat() * 360f
        c.vrx = 680f + Random.nextFloat() * 420f
        c.vry = 520f + Random.nextFloat() * 320f
        c.age = 0f
        c.bounced = false
    }

    private fun spawnTracer(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float) {
        val tr = tracers[tracerIdx]
        tracerIdx = (tracerIdx + 1) % tracers.size
        tr.active = true; tr.x0 = x0; tr.y0 = y0; tr.z0 = z0; tr.x1 = x1; tr.y1 = y1; tr.z1 = z1
        tr.age = 0f; tr.life = 0.075f
    }

    private fun spawnSparks(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, count: Int, r: Float, g: Float, b: Float) {
        for (i in 0 until count) {
            val p = particles[particleIdx]
            particleIdx = (particleIdx + 1) % particles.size
            p.active = true; p.isSmoke = false
            p.x = x; p.y = y; p.z = z
            p.vx = nx * (2.5f + Random.nextFloat() * 3f) + (Random.nextFloat() * 2f - 1f) * 3.8f
            p.vy = ny * (2.2f + Random.nextFloat() * 2.5f) + Random.nextFloat() * 3.4f
            p.vz = nz * (2.5f + Random.nextFloat() * 3f) + (Random.nextFloat() * 2f - 1f) * 3.8f
            p.size = 0.05f + Random.nextFloat() * 0.05f
            p.age = 0f; p.life = 0.28f + Random.nextFloat() * 0.22f
            p.r = r; p.g = g; p.b = b
        }
    }

    private fun spawnSmoke(x: Float, y: Float, z: Float, big: Boolean = false) {
        val p = particles[particleIdx]
        particleIdx = (particleIdx + 1) % particles.size
        p.active = true; p.isSmoke = true
        p.x = x; p.y = y; p.z = z
        p.vx = (Random.nextFloat() * 2f - 1f) * (if (big) 1.2f else 0.25f)
        p.vy = if (big) 1.5f + Random.nextFloat() * 1.4f else 0.55f + Random.nextFloat() * 0.3f
        p.vz = (Random.nextFloat() * 2f - 1f) * (if (big) 1.2f else 0.25f)
        p.size = if (big) 1.1f else 0.18f
        p.age = 0f; p.life = if (big) 1.2f else 0.45f
        p.r = 0.85f; p.g = 0.88f; p.b = 0.92f
    }

    private fun spawnDecal(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float) {
        val d = decals[decalIdx]
        decalIdx = (decalIdx + 1) % decals.size
        d.active = true; d.x = x; d.y = y; d.z = z; d.nx = nx; d.ny = ny; d.nz = nz; d.age = 0f
    }

    private fun updatePools(dt: Float) {
        for (c in casings) {
            if (!c.active) continue
            c.age += dt
            c.vy -= 9.8f * dt
            c.x += c.vx * dt; c.y += c.vy * dt; c.z += c.vz * dt
            c.rx += c.vrx * dt; c.ry += c.vry * dt
            if (c.y < 0.015f) {
                c.y = 0.015f
                c.vy = abs(c.vy) * 0.42f
                c.vx *= 0.6f; c.vz *= 0.6f
                c.vrx *= 0.5f; c.vry *= 0.5f
                c.bounced = true
            }
            if (c.age > 2.6f) c.active = false
        }
        for (tr in tracers) {
            if (!tr.active) continue
            tr.age += dt
            if (tr.age >= tr.life) tr.active = false
        }
        for (p in particles) {
            if (!p.active) continue
            p.age += dt
            if (!p.isSmoke) p.vy -= 11.5f * dt else p.size += dt * (if (p.size > 0.6f) 0.9f else 0.25f)
            p.x += p.vx * dt; p.y += p.vy * dt; p.z += p.vz * dt
            if (p.age >= p.life) p.active = false
        }
    }

    private fun emitHud() {
        val w = currentWeapon
        val spread = if (wantsAds) 0.04f else (0.14f + animator.camRecoilPitch * 0.03f)
        _hudState.value = HudSnapshot(
            phase = phase,
            weapon = w,
            fireMode = fireMode,
            ammoInMag = ammoMag[w] ?: 0,
            ammoReserve = ammoReserve[w] ?: 0,
            maxMag = w.magSize,
            m4Suppressed = animator.m4Suppressed,
            isReloading = animator.isReloading,
            reloadProgress = animator.reloadProgress,
            isSwitching = animator.isSwitching,
            isAds = animator.adsBlend > 0.5f,
            adsBlend = animator.adsBlend,
            isCrouching = isCrouching,
            isFocusActive = isFocusActive,
            focusEnergy = focusEnergy,
            crosshairSpread = Math3D.clamp(spread, 0.03f, 0.42f),
            hitMarkerAlpha = hitMarkerAlpha,
            hitMarkerCrit = hitMarkerCrit,
            killFeedText = killFeedText,
            killFeedAlpha = killFeedAlpha.coerceIn(0f, 1f),
            score = score,
            bestScore = bestScore,
            wave = wave,
            streak = streak,
            kills = totalKills,
            headshots = totalHeadshots,
            shotsFired = shotsFired,
            shotsHit = shotsHit,
            fps = currentFps,
            isMuted = soundEngine.isMuted,
            sensitivity = sensitivity
        )
    }

    fun release() {
        soundEngine.release()
    }
}
