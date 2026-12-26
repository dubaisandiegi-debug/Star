package com.example.game

import android.content.Context
import com.example.game.audio.SoundEngine
import com.example.game.math.AABB
import com.example.game.math.Math3D
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class TacticalTarget(
    var x: Float, var z: Float,
    var homeX: Float, var homeZ: Float,
    var endX: Float, var endZ: Float,
    var patrolSpeed: Float,
    var phaseOffset: Float,
    var hp: Float = 100f,
    var maxHp: Float = 100f,
    var alive: Boolean = true,
    var yaw: Float = 0f,
    var walkCycle: Float = 0f,
    var aimWeight: Float = 0f,
    var fireTimer: Float = 1.2f,
    var muzzleFlash: Float = 0f,
    var alertTime: Float = 0f,
    // Realistic multi-axis ragdoll collapse state
    var fallAngle: Float = 0f,
    var fallVel: Float = 0f,
    var fallDirSign: Float = -1f, // -1 falls backward, +1 falls forward
    var fallRoll: Float = 0f,
    var targetRoll: Float = 16f,
    var fallYaw: Float = 0f,
    var targetFallYaw: Float = 0f,
    var crumpleY: Float = 0f,
    var headSnap: Float = 0f,
    var armDrop: Float = 0f,
    var legFold: Float = 0f,
    var hitFlash: Float = 0f,
    var respawnTimer: Float = 0f
)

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
    var age: Float = 0f, var life: Float = 0.09f,
    var isEnemy: Boolean = false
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

    // Player state (spawns in courtyard looking straight at the house front entrance!)
    var playerX = 0f
    var playerY = 1.65f
    var playerZ = 6.2f
    var yaw = 0f      // 0 faces -Z into the house
    var pitch = 0f
    var playerHp = 100f
    var damageFlash = 0f
    private var timeSinceHit = 0f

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

    private var worldColliders: List<AABB> = emptyList()

    // Armed tactical hostiles & explosive canisters
    val targets = mutableListOf<TacticalTarget>()
    val drums = mutableListOf<HazardDrum>()

    // Zero-allocation pools
    val casings = Array(28) { ShellCasing() }
    private var casingIdx = 0
    val tracers = Array(18) { Tracer() }
    private var tracerIdx = 0
    val particles = Array(96) { Particle() }
    private var particleIdx = 0
    val decals = Array(42) { Decal() }
    private var decalIdx = 0

    private var frameCount = 0
    private var fpsTimer = 0f
    private var currentFps = 60
    private var hudEmitTimer = 0f
    private var totalTime = 0f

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
        setupHouseEnemies()
    }

    fun setWorldColliders(colliders: List<AABB>) {
        worldColliders = colliders
    }

    private fun setupHouseEnemies() {
        targets.clear()
        drums.clear()

        // 8 armed hostiles stationed around the porch, windows, living room, kitchen, hallway, bedroom & rear patio!
        targets.add(TacticalTarget(2.6f, 2.5f, 1.2f, 2.4f, 3.6f, 2.6f, 0.72f, 0.3f, hp = 1f, maxHp = 1f, fireTimer = 1.4f))
        targets.add(TacticalTarget(-5.2f, -1.2f, -6.5f, -1.0f, -4.0f, -2.8f, 0.65f, 1.4f, hp = 1f, maxHp = 1f, fireTimer = 1.8f))
        targets.add(TacticalTarget(5.4f, -1.4f, 4.2f, -0.8f, 7.2f, -3.2f, 0.68f, 2.5f, hp = 1f, maxHp = 1f, fireTimer = 1.6f))
        targets.add(TacticalTarget(0.0f, -6.5f, -0.8f, -4.2f, 0.8f, -12.0f, 0.58f, 0.8f, hp = 1f, maxHp = 1f, fireTimer = 1.5f))
        targets.add(TacticalTarget(6.6f, -6.8f, 4.0f, -7.8f, 7.8f, -6.6f, 0.62f, 3.4f, hp = 1f, maxHp = 1f, fireTimer = 2.0f))
        targets.add(TacticalTarget(-4.2f, -5.8f, -4.2f, -6.5f, -4.2f, -3.2f, 0.64f, 4.1f, hp = 1f, maxHp = 1f, fireTimer = 1.7f))
        targets.add(TacticalTarget(-5.2f, -13.5f, -6.8f, -13.0f, -3.8f, -17.2f, 0.60f, 2.1f, hp = 1f, maxHp = 1f, fireTimer = 1.9f))
        targets.add(TacticalTarget(4.8f, -13.8f, 3.8f, -13.0f, 4.2f, -18.5f, 0.64f, 5.0f, hp = 1f, maxHp = 1f, fireTimer = 1.7f))

        // Explosive fuel canisters on the side yard & rear patio
        drums.add(HazardDrum(-7.6f, 2.6f))
        drums.add(HazardDrum(7.4f, -22.2f))
    }

    fun startGame() {
        phase = GamePhase.PLAYING
        playerX = 0f; playerZ = 6.2f; playerY = 1.65f
        yaw = 0f; pitch = 0f
        playerHp = 100f; damageFlash = 0f; timeSinceHit = 5f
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
        setupHouseEnemies()
        decals.forEach { it.active = false }
        tracers.forEach { it.active = false }
        emitHud()
    }

    fun togglePause() {
        phase = when (phase) {
            GamePhase.PLAYING -> GamePhase.PAUSED
            GamePhase.PAUSED -> GamePhase.PLAYING
            else -> phase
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
            updateWorldEntities(dt * 0.45f, canEnemiesShoot = false)
            hudEmitTimer += dt
            if (hudEmitTimer >= 0.15f) {
                hudEmitTimer = 0f
                emitHud()
            }
            return
        }

        if (phase == GamePhase.PAUSED || phase == GamePhase.GAME_OVER) {
            if (phase == GamePhase.GAME_OVER) {
                damageFlash = Math3D.expDecay(damageFlash, 0.55f, 3f, dt)
                updatePools(dt * 0.35f)
            }
            return
        }

        // Agent Focus
        if (isFocusActive) {
            focusEnergy = (focusEnergy - dt * 0.24f).coerceAtLeast(0f)
            if (focusEnergy <= 0.01f) isFocusActive = false
        } else {
            focusEnergy = (focusEnergy + dt * 0.14f).coerceAtMost(1f)
        }
        val timeScale = if (isFocusActive) 0.36f else 1.0f
        soundEngine.slowMoFactor = if (isFocusActive) 0.58f else 1.0f
        val simDt = dt * timeScale

        // Out-of-combat health regeneration & damage flash decay
        timeSinceHit += dt
        damageFlash = (damageFlash - dt * 1.9f).coerceAtLeast(0f)
        if (timeSinceHit > 3.6f && playerHp < 100f) {
            playerHp = (playerHp + dt * 10f).coerceAtMost(100f)
        }

        // Grounded movement with collision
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

        val targetEyeY = if (isCrouching) 1.08f else 1.65f
        playerY = Math3D.expDecay(playerY, targetEyeY, 10f, dt)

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

        hitMarkerAlpha = (hitMarkerAlpha - dt * 4.0f).coerceAtLeast(0f)
        killFeedAlpha = (killFeedAlpha - dt * 0.85f).coerceAtLeast(0f)
        muzzleFlashTimer = (muzzleFlashTimer - simDt).coerceAtLeast(0f)
        pointLightIntensity = Math3D.expDecay(pointLightIntensity, 0f, 18f, dt)
        if (streakTimer > 0f) {
            streakTimer -= dt
            if (streakTimer <= 0f) streak = 0
        }

        updateWorldEntities(simDt, canEnemiesShoot = true)
        updatePools(simDt)

        hudEmitTimer += dt
        if (hudEmitTimer >= 0.05f) {
            hudEmitTimer = 0f
            emitHud()
        }
    }

    private fun moveWithCollision(dx: Float, dz: Float) {
        val r = 0.40f
        val nextX = playerX + dx
        var hitX = false
        for (b in worldColliders) {
            if (playerY > b.minY && 0.25f < b.maxY && nextX + r > b.minX && nextX - r < b.maxX && playerZ + r > b.minZ && playerZ - r < b.maxZ) {
                hitX = true; break
            }
        }
        if (!hitX) playerX = nextX

        val nextZ = playerZ + dz
        var hitZ = false
        for (b in worldColliders) {
            if (playerY > b.minY && 0.25f < b.maxY && playerX + r > b.minX && playerX - r < b.maxX && nextZ + r > b.minZ && nextZ - r < b.maxZ) {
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

        muzzleFlashTimer = if (suppressed) 0.025f else 0.052f
        muzzleFlashScale = if (suppressed) 0.42f else Random.nextFloat() * 0.45f + 0.85f
        Math3D.forwardFromYawPitch(yaw + animator.camRecoilYaw, pitch + animator.camRecoilPitch, tmpFwd)
        pointLightX = playerX + tmpFwd[0] * 0.8f
        pointLightY = playerY + tmpFwd[1] * 0.8f - 0.1f
        pointLightZ = playerZ + tmpFwd[2] * 0.8f
        pointLightR = 1.0f; pointLightG = 0.70f; pointLightB = 0.26f
        pointLightIntensity = if (suppressed) 0.65f else 3.4f

        spawnCasing(w)

        val spreadDeg = when {
            wantsAds -> if (w == WeaponType.M4A1) 0.20f else 0.28f
            isCrouching -> 0.75f
            else -> if (w == WeaponType.M4A1) 1.35f else 1.1f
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
                    applyTargetHit(t, WeaponType.KARAMBIT.damage, crit = true, t.x, 1.30f, t.z, tmpFwd[0], tmpFwd[2])
                    return
                }
            }
        }
    }

    private fun performBulletRaycast(ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float, weapon: WeaponType) {
        var bestDist = 60f
        var hitKind = 0 // 0 none, 1 wall, 2 enemy body, 3 enemy head, 5 drum
        var hitTarget: TacticalTarget? = null
        var hitDrum: HazardDrum? = null
        var hitNx = 0f; var hitNy = 1f; var hitNz = 0f

        for (b in worldColliders) {
            val d = Math3D.intersectRayAABB(ox, oy, oz, dx, dy, dz, b, bestDist, tmpNorm)
            if (d in 0f..bestDist) {
                bestDist = d
                hitKind = 1
                hitNx = tmpNorm[0]; hitNy = tmpNorm[1]; hitNz = tmpNorm[2]
            }
        }
        if (dy < -1e-4f) {
            val fd = -oy / dy
            if (fd in 0f..bestDist) {
                bestDist = fd
                hitKind = 1
                hitNx = 0f; hitNy = 1f; hitNz = 0f
            }
        }

        // Humanoid head sphere + full standing torso/legs AABB (1-shot kill everywhere!)
        for (t in targets) {
            if (!t.alive) continue
            val hd = Math3D.intersectRaySphere(ox, oy, oz, dx, dy, dz, t.x, 1.60f, t.z, 0.19f, bestDist)
            if (hd in 0f..bestDist) {
                bestDist = hd; hitKind = 3; hitTarget = t; hitNx = -dx; hitNy = 0f; hitNz = -dz
            }
            val box = AABB(t.x - 0.30f, 0.08f, t.z - 0.24f, t.x + 0.30f, 1.48f, t.z + 0.24f)
            val bd = Math3D.intersectRayAABB(ox, oy, oz, dx, dy, dz, box, bestDist, tmpNorm)
            if (bd in 0f..bestDist) {
                bestDist = bd; hitKind = 2; hitTarget = t; hitNx = tmpNorm[0]; hitNy = tmpNorm[1]; hitNz = tmpNorm[2]
            }
        }

        for (dr in drums) {
            if (!dr.alive) continue
            val box = AABB(dr.x - 0.36f, 0f, dr.z - 0.36f, dr.x + 0.36f, 1.06f, dr.z + 0.36f)
            val dd = Math3D.intersectRayAABB(ox, oy, oz, dx, dy, dz, box, bestDist, tmpNorm)
            if (dd in 0f..bestDist) {
                bestDist = dd; hitKind = 5; hitDrum = dr; hitNx = tmpNorm[0]; hitNy = tmpNorm[1]; hitNz = tmpNorm[2]
            }
        }

        val hx = ox + dx * bestDist
        val hy = oy + dy * bestDist
        val hz = oz + dz * bestDist

        Math3D.rightFromYaw(yaw, tmpRight)
        spawnTracer(
            ox + tmpRight[0] * 0.14f + dx * 0.65f,
            oy - 0.11f + dy * 0.65f,
            oz + tmpRight[2] * 0.14f + dz * 0.65f,
            hx, hy, hz,
            isEnemy = false
        )
        spawnSmoke(ox + tmpRight[0] * 0.12f + dx * 0.72f, oy - 0.08f + dy * 0.72f, oz + tmpRight[2] * 0.12f + dz * 0.72f)

        when (hitKind) {
            1 -> {
                spawnDecal(hx + hitNx * 0.01f, hy + hitNy * 0.01f, hz + hitNz * 0.01f, hitNx, hitNy, hitNz)
                spawnSparks(hx, hy, hz, hitNx, hitNy, hitNz, 8, 1f, 0.85f, 0.6f)
            }
            2 -> {
                shotsHit++
                hitTarget?.let { applyTargetHit(it, weapon.damage, crit = false, hx, hy, hz, dx, dz) }
            }
            3 -> {
                shotsHit++
                hitTarget?.let { applyTargetHit(it, weapon.damage * weapon.headshotMultiplier, crit = true, hx, hy, hz, dx, dz) }
            }
            5 -> {
                shotsHit++
                hitDrum?.let { detonateDrum(it) }
            }
        }
    }

    private fun applyTargetHit(
        t: TacticalTarget,
        dmg: Float,
        crit: Boolean,
        hx: Float,
        hy: Float,
        hz: Float,
        bulletDx: Float,
        bulletDz: Float
    ) {
        if (!t.alive) return
        // Instant 1-shot lethal elimination on any body/head hit!
        t.hp = 0f
        t.alive = false
        t.hitFlash = 1f
        t.muzzleFlash = 0f
        t.respawnTimer = 5.2f

        // Compute realistic fall direction relative to enemy facing & shot vector
        val fx = sin(t.yaw * Math3D.DEG_TO_RAD)
        val fz = cos(t.yaw * Math3D.DEG_TO_RAD)
        val dotFront = bulletDx * fx + bulletDz * fz
        t.fallDirSign = if (dotFront <= 0f) -1f else 1f // bullet from front knocks enemy backward!
        t.fallVel = if (crit) 240f else 165f
        t.targetRoll = (if (Random.nextBoolean()) 1f else -1f) * (14f + Random.nextFloat() * 14f)
        t.targetFallYaw = (Random.nextFloat() * 2f - 1f) * 32f

        hitMarkerAlpha = 1f
        hitMarkerCrit = crit
        if (crit) animator.triggerHeadshotZoom()
        soundEngine.playHit(crit)

        // Crimson impact mist + dust burst
        spawnSparks(hx, hy, hz, -bulletDx * 0.5f, 0.25f, -bulletDz * 0.5f, if (crit) 18 else 12, 0.85f, 0.10f, 0.10f)
        spawnSmoke(hx, hy, hz, big = false)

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
        focusEnergy = (focusEnergy + if (crit) 0.22f else 0.14f).coerceAtMost(1f)
        killFeedText = if (crit) "HEADSHOT +$totalPts" else "ELIMINATED +$totalPts"
        killFeedAlpha = 1.6f
        waveKills++
        if (waveKills >= 8) {
            waveKills = 0
            wave++
            // Refill slight reserve ammo on wave clear!
            ammoReserve[WeaponType.M4A1] = ((ammoReserve[WeaponType.M4A1] ?: 0) + 60).coerceAtMost(240)
            ammoReserve[WeaponType.USPS] = ((ammoReserve[WeaponType.USPS] ?: 0) + 24).coerceAtMost(96)
            killFeedText = "WAVE $wave"
            killFeedAlpha = 2.0f
        }
        emitHud()
    }

    private fun detonateDrum(dr: HazardDrum) {
        dr.alive = false
        dr.respawnTimer = 10.0f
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
        for (t in targets) {
            if (!t.alive) continue
            val dx = t.x - dr.x
            val dz = t.z - dr.z
            val d = sqrt(dx * dx + dz * dz).coerceAtLeast(0.01f)
            if (d < 6.8f) {
                applyTargetHit(t, 200f, crit = true, t.x, 1.2f, t.z, dx / d, dz / d)
            }
        }
    }

    private fun hasLineOfSight(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float): Boolean {
        val dx = bx - ax
        val dy = by - ay
        val dz = bz - az
        val dist = sqrt(dx * dx + dy * dy + dz * dz)
        if (dist < 0.1f) return true
        val inv = 1f / dist
        val ndx = dx * inv
        val ndy = dy * inv
        val ndz = dz * inv
        for (b in worldColliders) {
            val hit = Math3D.intersectRayAABB(ax, ay, az, ndx, ndy, ndz, b, dist - 0.35f, tmpNorm)
            if (hit in 0f..(dist - 0.35f)) return false
        }
        return true
    }

    private fun updateWorldEntities(dt: Float, canEnemiesShoot: Boolean) {
        val waveSpeed = 1f + (wave - 1) * 0.10f
        for (t in targets) {
            t.hitFlash = (t.hitFlash - dt * 5f).coerceAtLeast(0f)
            t.muzzleFlash = (t.muzzleFlash - dt).coerceAtLeast(0f)

            if (t.alive) {
                val dxP = playerX - t.x
                val dzP = playerZ - t.z
                val distP = sqrt(dxP * dxP + dzP * dzP).coerceAtLeast(0.01f)
                val seesPlayer = canEnemiesShoot && distP < 22f && hasLineOfSight(t.x, 1.48f, t.z, playerX, playerY - 0.12f, playerZ)

                if (seesPlayer) {
                    t.alertTime += dt
                    t.aimWeight = Math3D.expDecay(t.aimWeight, 1f, 8f, dt)
                    val targetYaw = atan2(dxP, dzP) * 57.29578f
                    t.yaw = lerpAngleDeg(t.yaw, targetYaw, 10f * dt)

                    // Subtle tactical strafe/hold while engaging, slows down cleanly to shoot
                    val moveMod = if (t.alertTime < 0.5f) 0.55f else 0.22f
                    val u = 0.5f + 0.5f * sin(totalTime * t.patrolSpeed * waveSpeed * moveMod + t.phaseOffset)
                    val nx = Math3D.lerp(t.homeX, t.endX, u)
                    val nz = Math3D.lerp(t.homeZ, t.endZ, u)
                    val stepD = sqrt((nx - t.x) * (nx - t.x) + (nz - t.z) * (nz - t.z))
                    t.x = nx; t.z = nz
                    t.walkCycle += (stepD * 6.5f)

                    // Fire bursts after reaction window
                    if (t.alertTime > 0.55f) {
                        t.fireTimer -= dt
                        if (t.fireTimer <= 0f) {
                            t.fireTimer = (1.15f + Random.nextFloat() * 0.95f) / (1f + (wave - 1) * 0.08f)
                            enemyFireShot(t, dxP, playerY - 0.15f - 1.32f, dzP, distP)
                        }
                    }
                } else {
                    t.alertTime = 0f
                    t.aimWeight = Math3D.expDecay(t.aimWeight, 0.15f, 5f, dt)
                    val prevX = t.x; val prevZ = t.z
                    val u = 0.5f + 0.5f * sin(totalTime * t.patrolSpeed * waveSpeed + t.phaseOffset)
                    t.x = Math3D.lerp(t.homeX, t.endX, u)
                    t.z = Math3D.lerp(t.homeZ, t.endZ, u)
                    val vx = t.x - prevX
                    val vz = t.z - prevZ
                    val spd = sqrt(vx * vx + vz * vz)
                    if (spd > 0.001f) {
                        val moveYaw = atan2(vx, vz) * 57.29578f
                        t.yaw = lerpAngleDeg(t.yaw, moveYaw, 6f * dt)
                        t.walkCycle += spd * 7.2f
                    }
                }
            } else {
                // Multi-stage physics-driven ragdoll collapse onto floor!
                t.fallVel += 420f * dt
                val targetAngle = 86f
                t.fallAngle = (t.fallAngle + t.fallVel * dt).coerceAtMost(targetAngle)
                if (t.fallAngle >= targetAngle && t.fallVel > 40f) {
                    t.fallVel = -t.fallVel * 0.18f // subtle floor thud settle
                    spawnSmoke(t.x, 0.12f, t.z, big = false)
                }
                val prog = (t.fallAngle / targetAngle).coerceIn(0f, 1f)
                t.crumpleY = Math3D.lerp(0f, -0.18f, Math3D.smoothstep(prog * 1.4f))
                t.fallRoll = Math3D.lerp(0f, t.targetRoll, prog)
                t.fallYaw = Math3D.lerp(0f, t.targetFallYaw, prog)
                t.headSnap = Math3D.lerp(0f, -t.fallDirSign * 28f, Math3D.smoothstep(prog * 1.8f))
                t.armDrop = Math3D.smoothstep(prog * 1.2f)
                t.legFold = Math3D.smoothstep(prog * 1.3f)

                t.respawnTimer -= dt
                if (t.respawnTimer <= 0f) {
                    // Respawn fresh reinforcement at patrol anchor
                    t.alive = true
                    t.hp = 1f
                    t.x = t.homeX; t.z = t.homeZ
                    t.fallAngle = 0f; t.fallVel = 0f
                    t.fallRoll = 0f; t.fallYaw = 0f
                    t.crumpleY = 0f; t.headSnap = 0f
                    t.armDrop = 0f; t.legFold = 0f
                    t.alertTime = 0f
                    t.fireTimer = 1.2f + Random.nextFloat() * 0.8f
                }
            }
        }
        for (dr in drums) {
            if (!dr.alive) {
                dr.respawnTimer -= dt
                if (dr.respawnTimer <= 0f) dr.alive = true
            }
        }
    }

    private fun enemyFireShot(t: TacticalTarget, dx: Float, dy: Float, dz: Float, dist: Float) {
        t.muzzleFlash = 0.065f
        soundEngine.playM4Shot(suppressed = false)
        val fx = sin(t.yaw * Math3D.DEG_TO_RAD)
        val fz = cos(t.yaw * Math3D.DEG_TO_RAD)
        val muzzleX = t.x + fx * 0.55f
        val muzzleY = 1.32f
        val muzzleZ = t.z + fz * 0.55f

        val miss = (Random.nextFloat() * 2f - 1f) * (0.28f + dist * 0.025f)
        val tx = playerX + miss
        val ty = playerY - 0.14f + (Random.nextFloat() * 2f - 1f) * 0.18f
        val tz = playerZ + miss * 0.6f
        spawnTracer(muzzleX, muzzleY, muzzleZ, tx, ty, tz, isEnemy = true)

        // Check if shot hits player (closer enemies hit more reliably, fair tactical gunplay!)
        val hitChance = (0.42f - dist * 0.015f).coerceIn(0.14f, 0.42f)
        if (Random.nextFloat() < hitChance) {
            playerHp = (playerHp - 13f).coerceAtLeast(0f)
            damageFlash = 1.0f
            timeSinceHit = 0f
            animator.addLookSway((Random.nextFloat() * 2f - 1f) * 3.5f, -4.0f)
            if (playerHp <= 0f) {
                phase = GamePhase.GAME_OVER
                isFiringHeld = false
                killFeedText = "DOWNED"
                killFeedAlpha = 2.0f
            }
            emitHud()
        }
    }

    private fun lerpAngleDeg(a: Float, b: Float, t: Float): Float {
        var diff = ((b - a + 540f) % 360f) - 180f
        return a + diff * t.coerceIn(0f, 1f)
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

    private fun spawnTracer(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, isEnemy: Boolean) {
        val tr = tracers[tracerIdx]
        tracerIdx = (tracerIdx + 1) % tracers.size
        tr.active = true; tr.x0 = x0; tr.y0 = y0; tr.z0 = z0; tr.x1 = x1; tr.y1 = y1; tr.z1 = z1
        tr.age = 0f; tr.life = if (isEnemy) 0.11f else 0.075f
        tr.isEnemy = isEnemy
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
            playerHp = playerHp.toInt().coerceIn(0, 100),
            maxHp = 100,
            damageFlash = damageFlash.coerceIn(0f, 1f),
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
