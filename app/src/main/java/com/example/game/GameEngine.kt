package com.example.game

import android.content.Context
import com.example.game.audio.SoundEngine
import com.example.game.math.AABB
import com.example.game.math.Math3D
import com.example.game.math.WalkSurface
import com.example.online.RoomPlayer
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
    var coverX: Float, var coverZ: Float,
    var peekX: Float, var peekZ: Float,
    var patrolSpeed: Float,
    var phaseOffset: Float,
    var nodeIdx: Int = 0,
    var y: Float = 0f,
    var coverY: Float = 0f,
    var peekY: Float = 0f,
    var hp: Float = 1f,
    var maxHp: Float = 1f,
    var alive: Boolean = true,
    var yaw: Float = 0f,
    var walkCycle: Float = 0f,
    var moveSpeedRatio: Float = 0f,
    var aimWeight: Float = 0.2f,
    var crouch: Float = 0.85f,
    var leanRoll: Float = 0f,
    var targetLeanRoll: Float = 0f,
    var torsoLean: Float = 8f,
    var recoilKick: Float = 0f,
    var peekCount: Int = 0,
    // AI states: 0 = HIDE in cover, 1 = PEEK out & lean/shoot, 2 = DUCK back to cover, 3 = FLANK to neighbor cover node
    var aiState: Int = 0,
    var stateTimer: Float = 1.4f,
    var burstLeft: Int = 0,
    var fireTimer: Float = 0.8f,
    var muzzleFlash: Float = 0f,
    var alertTime: Float = 0f,
    var losTimer: Float = 0f,
    var cachedSees: Boolean = false,
    var panicTimer: Float = 0f,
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
    var hitFlash: Float = 0f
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

    // Player state (spawns in enlarged south courtyard behind tactical crate looking toward the compound!)
    var playerX = 0f
    var footY = 0f
    var playerY = 1.65f
    var playerZ = 13.5f
    private var verticalVel = 0f
    var isGrounded = true
    private var currentEyeHeight = 1.65f
    var yaw = 0f      // 0 faces -Z into the compound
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
    var waveClearTimer = 0f
    private var waveTransitionPending = false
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

    // Online Multiplayer state
    @Volatile var isOnlineMatch = false
    @Volatile var onlineRoomCode = ""
    @Volatile var onlineMode = "PVP"
    @Volatile var onlinePlayerCount = 0
    @Volatile var onlineHpProtectedTimer = 0f
    @Volatile var onlineKills = 0
    @Volatile var onlineDeaths = 0
    @Volatile var localShotSeq = 0
    @Volatile var onlineRespawnTimer = 0f
    private var respawnTimestampMs = 0L
    private var onlineSpawnSeed = 0
    @Volatile var remoteOperators: List<RemoteOperator> = emptyList()
    private val remoteMap = LinkedHashMap<String, RemoteOperator>()
    var onRemoteHit: ((targetUid: String, damage: Int, crit: Boolean) -> Unit)? = null
    var onLocalRespawn: (() -> Unit)? = null

    private var worldColliders: List<AABB> = emptyList()
    private var walkSurfaces: List<WalkSurface> = emptyList()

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
    private val tmpTargetBox = AABB(0f, 0f, 0f, 0f, 0f, 0f)

    private data class CoverNode(
        val cx: Float, val cz: Float,
        val px: Float, val pz: Float,
        val spd: Float,
        val neighbors: IntArray,
        val cy: Float = 0f
    )

    // 20 interconnected ground + 2nd-floor cover & flanking nodes (verified 0-collision peeks & transitions)
    private val coverNodes = listOf(
        CoverNode(-5.2f, 0.8f, -7.2f, 0.8f, 2.55f, intArrayOf(1)),            // 0: Living Room front pier -> left window
        CoverNode(-5.2f, -6.4f, -2.2f, -6.4f, 2.75f, intArrayOf(0, 6)),       // 1: Living Room arch -> grand corridor
        CoverNode(-12.8f, -10.2f, -13.2f, -7.8f, 2.70f, intArrayOf(10)),      // 2: Left breach corner -> side breach door
        CoverNode(5.2f, 0.8f, 7.2f, 0.8f, 2.55f, intArrayOf(4)),              // 3: Kitchen front pier -> right window
        CoverNode(5.2f, -6.4f, 2.2f, -6.4f, 2.75f, intArrayOf(3, 8)),         // 4: Kitchen arch -> grand corridor
        CoverNode(12.4f, -9.8f, 12.4f, -7.8f, 2.70f, intArrayOf(8, 12)),      // 5: Right breach corner -> side breach door
        CoverNode(-8.8f, -16.2f, -8.8f, -12.8f, 2.65f, intArrayOf(1, 7)),     // 6: Bedroom crosswall -> left doorway
        CoverNode(-5.0f, -21.4f, -2.2f, -21.4f, 2.70f, intArrayOf(6, 9)),     // 7: Bedroom rear arch -> rear corridor
        CoverNode(8.8f, -16.2f, 8.8f, -12.8f, 2.65f, intArrayOf(4, 5, 9)),    // 8: Den crosswall -> right doorway
        CoverNode(5.0f, -21.4f, 2.2f, -21.4f, 2.70f, intArrayOf(7, 8)),       // 9: Den rear arch -> rear corridor
        CoverNode(-16.4f, -8.4f, -14.5f, -8.4f, 2.85f, intArrayOf(2, 11)),    // 10: Left Alley breach cover -> doorway peek
        CoverNode(-16.4f, -17.6f, -16.4f, -13.6f, 2.95f, intArrayOf(10, 14)), // 11: Left Alley mid crate -> advance peek
        CoverNode(16.4f, -8.4f, 14.5f, -8.4f, 2.85f, intArrayOf(5, 13)),      // 12: Right Alley breach cover -> doorway peek
        CoverNode(19.6f, -18.5f, 18.1f, -17.2f, 2.95f, intArrayOf(12)),       // 13: Right Alley east crate -> flank peek (clear of stairs)
        CoverNode(-16.4f, -31.8f, -16.4f, -26.8f, 2.90f, intArrayOf(11, 15)), // 14: Left Alley rear crate -> alley flank
        CoverNode(-14.2f, -40.6f, -14.2f, -37.2f, 2.80f, intArrayOf(14)),     // 15: Rear courtyard cargo crate -> flank peek
        CoverNode(-3.2f, -1.2f, -0.2f, 2.8f, 2.55f, intArrayOf(17), cy = 3.80f),   // 16: 2nd Floor South Balcony Overlook
        CoverNode(-8.5f, -12.2f, -9.0f, -9.2f, 2.60f, intArrayOf(16, 18), cy = 3.80f), // 17: 2nd Floor SW Wing -> front window
        CoverNode(-8.5f, -26.2f, -5.8f, -24.5f, 2.65f, intArrayOf(17, 19), cy = 3.80f), // 18: 2nd Floor NW Wing -> gallery arch
        CoverNode(8.5f, -12.2f, 8.5f, -9.2f, 2.60f, intArrayOf(16), cy = 3.80f)     // 19: 2nd Floor SE Wing -> landing/window
    )

    private val onlineSpawns = arrayOf(
        floatArrayOf(0f, 0f, 13.5f, 0f),
        floatArrayOf(0f, 0f, -41.5f, 180f),
        floatArrayOf(-18.5f, 0f, -15.0f, 90f),
        floatArrayOf(18.5f, 0f, -15.0f, -90f),
        floatArrayOf(-10.5f, 3.80f, -6.5f, 25f),
        floatArrayOf(0f, 3.80f, -25.0f, 180f)
    )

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

    fun setWalkSurfaces(surfaces: List<WalkSurface>) {
        walkSurfaces = surfaces
    }

    private fun resolveGroundHeight(x: Float, z: Float, curFootY: Float): Float {
        var best = 0f
        for (s in walkSurfaces) {
            if (x >= s.minX - 0.16f && x <= s.maxX + 0.16f && z >= s.minZ - 0.16f && z <= s.maxZ + 0.16f) {
                val sy = s.heightAt(z)
                if (sy <= curFootY + 0.65f && sy > best) {
                    best = sy
                }
            }
        }
        return best
    }



    private fun computeLeanRollForTarget(t: TacticalTarget, targetX: Float, targetZ: Float): Float {
        val fx = targetX - t.coverX
        val fz = targetZ - t.coverZ
        val len = sqrt(fx * fx + fz * fz).coerceAtLeast(0.01f)
        // Enemy local +X right vector when facing (fx, fz) is (fz/len, -fx/len)
        val rx = fz / len
        val rz = -fx / len
        val px = t.peekX - t.coverX
        val pz = t.peekZ - t.coverZ
        val dot = px * rx + pz * rz
        return if (dot >= 0f) -11.5f else 11.5f
    }

    private fun setupHouseEnemies(waveNum: Int = 1) {
        targets.clear()
        val desiredCount = minOf(6 + waveNum, coverNodes.size - 2)
        // Spawn strictly on cover nodes hidden from player's current position (never in front of player!)
        val candidateIndices = coverNodes.indices.sortedBy { i ->
            val s = coverNodes[i]
            val hidden = !hasLineOfSight(s.cx, s.cy + 1.48f, s.cz, playerX, playerY - 0.12f, playerZ)
            val dx = s.cx - playerX; val dz = s.cz - playerZ
            val dist = sqrt(dx * dx + dz * dz)
            (if (hidden) 0f else 1000f) - dist
        }
        val selected = candidateIndices.take(desiredCount).shuffled()
        selected.forEachIndexed { idx, nodeIdx ->
            val s = coverNodes[nodeIdx]
            val faceAngle = atan2(playerX - s.cx, playerZ - s.cz) * 57.29578f
            targets.add(
                TacticalTarget(
                    x = s.cx, z = s.cz,
                    coverX = s.cx, coverZ = s.cz,
                    peekX = s.px, peekZ = s.pz,
                    patrolSpeed = s.spd,
                    phaseOffset = idx * 0.9f,
                    nodeIdx = nodeIdx,
                    y = s.cy,
                    coverY = s.cy,
                    peekY = s.cy,
                    hp = 1f, maxHp = 1f,
                    yaw = faceAngle,
                    crouch = 0.86f,
                    torsoLean = 8f,
                    aiState = 0,
                    stateTimer = 0.9f + idx * 0.55f + Random.nextFloat() * 0.8f,
                    losTimer = idx * 0.015f
                )
            )
        }
        if (drums.isEmpty()) {
            drums.add(HazardDrum(-11.5f, 5.0f))
            drums.add(HazardDrum(11.5f, -35.0f))
        } else {
            drums.forEach { it.alive = true; it.respawnTimer = 0f }
        }
    }



    private fun applySpawnIndex(idx: Int) {
        val sp = onlineSpawns[((idx % onlineSpawns.size) + onlineSpawns.size) % onlineSpawns.size]
        playerX = sp[0]; footY = sp[1]; playerZ = sp[2]
        verticalVel = 0f; isGrounded = true
        currentEyeHeight = 1.65f
        playerY = footY + currentEyeHeight
        yaw = sp[3]; pitch = 0f
        moveVelX = 0f; moveVelZ = 0f
    }

    fun startOnlineMatch(roomCode: String, mode: String, spawnIndex: Int) {
        isOnlineMatch = true
        onlineRoomCode = roomCode
        onlineMode = if (mode == "COOP") "COOP" else "PVP"
        onlinePlayerCount = 1
        onlineKills = 0
        onlineDeaths = 0
        onlineRespawnTimer = 0f
        onlineHpProtectedTimer = 1.5f
        onlineSpawnSeed = spawnIndex

        phase = GamePhase.PLAYING
        applySpawnIndex(spawnIndex)
        playerHp = 100f; damageFlash = 0f; timeSinceHit = 5f
        score = 0; wave = 1; waveClearTimer = 0f; waveTransitionPending = false
        streak = 0; streakTimer = 0f
        totalKills = 0; totalHeadshots = 0; shotsFired = 0; shotsHit = 0
        focusEnergy = 1f; isFocusActive = false
        wantsAds = false; isCrouching = false; isFiringHeld = false
        ammoMag[WeaponType.M4A1] = WeaponType.M4A1.magSize
        ammoMag[WeaponType.USPS] = WeaponType.USPS.magSize
        ammoReserve[WeaponType.M4A1] = WeaponType.M4A1.reserveStart
        ammoReserve[WeaponType.USPS] = WeaponType.USPS.reserveStart
        currentWeapon = WeaponType.M4A1
        animator.resetForWeapon(WeaponType.M4A1)
        animator.resetDeathFall()
        animator.syncEmptyState(WeaponType.M4A1, WeaponType.M4A1.magSize)
        if (onlineMode == "COOP") {
            setupHouseEnemies(1)
        } else {
            targets.clear()
        }
        decals.forEach { it.active = false }
        tracers.forEach { it.active = false }
        emitHud()
    }

    fun leaveOnlineMatch() {
        isOnlineMatch = false
        onlineRoomCode = ""
        onlinePlayerCount = 0
        onlineRespawnTimer = 0f
        onRemoteHit = null
        onLocalRespawn = null
        animator.resetDeathFall()
        synchronized(remoteMap) {
            remoteMap.clear()
            remoteOperators = emptyList()
        }
        phase = GamePhase.TITLE
        isFiringHeld = false
        setupHouseEnemies(1)
        emitHud()
    }

    fun updateRemoteOperators(players: List<RoomPlayer>, selfUid: String, memberUids: List<String>) {
        onlinePlayerCount = maxOf(players.size, memberUids.size)
        synchronized(remoteMap) {
            val activeUids = HashSet<String>()
            for (p in players) {
                if (p.playerUid == selfUid || p.playerUid.isBlank()) continue
                activeUids.add(p.playerUid)
                val existing = remoteMap[p.playerUid]
                if (existing == null) {
                    val created = RemoteOperator(
                        uid = p.playerUid,
                        callsign = p.callsign.ifBlank { "OP" },
                        x = p.x.toFloat(),
                        y = p.y.toFloat(),
                        z = p.z.toFloat(),
                        targetX = p.x.toFloat(),
                        targetY = p.y.toFloat(),
                        targetZ = p.z.toFloat(),
                        yaw = p.yaw.toFloat(),
                        targetYaw = p.yaw.toFloat(),
                        pitch = p.pitch.toFloat(),
                        crouch = p.crouch.toFloat(),
                        targetCrouch = p.crouch.toFloat(),
                        leanRoll = p.leanRoll.toFloat(),
                        weapon = p.weapon,
                        hp = p.hp,
                        alive = p.alive,
                        kills = p.kills,
                        deaths = p.deaths,
                        shotSeq = p.shotSeq
                    )
                    remoteMap[p.playerUid] = created
                } else {
                    val nx = p.x.toFloat(); val ny = p.y.toFloat(); val nz = p.z.toFloat()
                    val jumpDist = abs(nx - existing.targetX) + abs(nz - existing.targetZ)
                    if (jumpDist > 8f || (!existing.alive && p.alive)) {
                        existing.x = nx; existing.y = ny; existing.z = nz
                        existing.yaw = p.yaw.toFloat()
                    }
                    if (!existing.alive && p.alive) {
                        existing.fallAngle = 0f
                    }
                    existing.targetX = nx; existing.targetY = ny; existing.targetZ = nz
                    existing.targetYaw = p.yaw.toFloat()
                    existing.pitch = p.pitch.toFloat()
                    existing.targetCrouch = p.crouch.toFloat()
                    existing.leanRoll = p.leanRoll.toFloat()
                    existing.weapon = p.weapon
                    existing.hp = p.hp
                    existing.alive = p.alive
                    existing.kills = p.kills
                    existing.deaths = p.deaths
                    if (p.shotSeq > existing.shotSeq) {
                        existing.shotSeq = p.shotSeq
                        existing.muzzleFlash = 0.065f
                        existing.recoilKick = 1.0f
                        spawnRemoteTracer(existing)
                    }
                }
            }
            val it = remoteMap.keys.iterator()
            while (it.hasNext()) {
                if (!activeUids.contains(it.next())) it.remove()
            }
            remoteOperators = remoteMap.values.toList()
        }
    }

    private fun spawnRemoteTracer(r: RemoteOperator) {
        if (!r.alive || r.weapon == "KARAMBIT") return
        val modelYaw = 180f - r.yaw
        val yawRad = modelYaw * Math3D.DEG_TO_RAD
        val fx = sin(yawRad)
        val fz = cos(yawRad)
        val pitchRad = r.pitch * Math3D.DEG_TO_RAD
        val cp = cos(pitchRad)
        val dx = fx * cp
        val dy = sin(pitchRad)
        val dz = fz * cp
        val ox = r.x + fx * 0.70f
        val oy = r.y + 1.32f - r.crouch * 0.34f
        val oz = r.z + fz * 0.70f
        spawnTracer(ox, oy, oz, ox + dx * 28f, oy + dy * 28f, oz + dz * 28f, isEnemy = true)
    }

    fun registerOnlineKill(targetCallsign: String, crit: Boolean) {
        onlineKills++
        totalKills++
        if (crit) totalHeadshots++
        streak++
        streakTimer = 5f
        val pts = if (crit) 250 else 100
        score += pts
        killFeedText = if (crit) "HEADSHOT ${targetCallsign.uppercase()} +$pts" else "ELIMINATED ${targetCallsign.uppercase()} +$pts"
        killFeedAlpha = 2.0f
        emitHud()
    }

    private fun triggerOnlineDowned(feedText: String) {
        playerHp = 0f
        damageFlash = 1f
        timeSinceHit = 0f
        onlineDeaths++
        onlineRespawnTimer = 2.1f
        isFiringHeld = false
        wantsAds = false
        animator.triggerHitFlinch(if (Random.nextBoolean()) 1f else -1f)
        killFeedText = feedText
        killFeedAlpha = 2.1f
        emitHud()
    }

    fun syncSelfHealthFromServer(serverHp: Int, serverAlive: Boolean) {
        if (!isOnlineMatch || onlineRespawnTimer > 0f || onlineHpProtectedTimer > 0f) return
        if (System.currentTimeMillis() - respawnTimestampMs < 2600L) return
        if (!serverAlive || serverHp <= 0) {
            triggerOnlineDowned("ELIMINATED • RESPAWNING")
        } else if (serverHp < playerHp.toInt()) {
            playerHp = serverHp.toFloat()
            damageFlash = 0.85f
            timeSinceHit = 0f
            animator.triggerHitFlinch(if (Random.nextBoolean()) 1f else -1f)
            emitHud()
        }
    }

    fun startGame() {
        isOnlineMatch = false
        onlineRoomCode = ""
        onlinePlayerCount = 0
        onlineRespawnTimer = 0f
        onRemoteHit = null
        synchronized(remoteMap) {
            remoteMap.clear()
            remoteOperators = emptyList()
        }
        phase = GamePhase.PLAYING
        playerX = 0f; footY = 0f; playerZ = 13.5f
        verticalVel = 0f; isGrounded = true; currentEyeHeight = 1.65f
        playerY = 1.65f
        yaw = 0f; pitch = 0f
        playerHp = 100f; damageFlash = 0f; timeSinceHit = 5f
        score = 0; wave = 1; waveClearTimer = 0f; waveTransitionPending = false
        streak = 0; streakTimer = 0f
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
        animator.resetDeathFall()
        animator.syncEmptyState(WeaponType.M4A1, WeaponType.M4A1.magSize)
        setupHouseEnemies(1)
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
        val cdx = Math3D.clamp(dx, -90f, 90f)
        val cdy = Math3D.clamp(dy, -90f, 90f)
        val isDownedOnline = isOnlineMatch && onlineRespawnTimer > 0f
        val adsMul = if (wantsAds && !isDownedOnline) 0.54f else if (isDownedOnline) 0.35f else 1.0f
        val sensScale = 0.16f * sensitivity * adsMul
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

    fun triggerJump() {
        if (phase != GamePhase.PLAYING) return
        if (isOnlineMatch && onlineRespawnTimer > 0f) return
        if (!isGrounded) return
        isGrounded = false
        isCrouching = false
        verticalVel = 7.35f
        animator.triggerJump()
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

        // Online spawn protection & respawn countdown
        if (isOnlineMatch) {
            if (onlineHpProtectedTimer > 0f) {
                onlineHpProtectedTimer = (onlineHpProtectedTimer - dt).coerceAtLeast(0f)
            }
            if (onlineRespawnTimer > 0f) {
                onlineRespawnTimer = (onlineRespawnTimer - dt).coerceAtLeast(0f)
                damageFlash = Math3D.expDecay(damageFlash, 0.45f, 4f, dt)
                if (onlineRespawnTimer <= 0f) {
                    respawnTimestampMs = System.currentTimeMillis()
                    onlineSpawnSeed++
                    applySpawnIndex(onlineSpawnSeed)
                    playerHp = 100f
                    onlineHpProtectedTimer = 1.8f
                    isCrouching = false
                    wantsAds = false
                    ammoMag[WeaponType.M4A1] = WeaponType.M4A1.magSize
                    ammoMag[WeaponType.USPS] = WeaponType.USPS.magSize
                    animator.resetDeathFall()
                    animator.syncEmptyState(currentWeapon, ammoMag[currentWeapon] ?: 0)
                    killFeedText = "REDEPLOYED"
                    killFeedAlpha = 1.4f
                    onLocalRespawn?.invoke()
                }
            }
        }

        // Agent Focus (disabled when dead in online respawn wait)
        if (isFocusActive && !isOnlineMatch) {
            focusEnergy = (focusEnergy - dt * 0.24f).coerceAtLeast(0f)
            if (focusEnergy <= 0.01f) isFocusActive = false
        } else {
            focusEnergy = (focusEnergy + dt * 0.14f).coerceAtMost(1f)
            if (isOnlineMatch) isFocusActive = false
        }
        val timeScale = if (isFocusActive && !isOnlineMatch) 0.36f else 1.0f
        soundEngine.slowMoFactor = if (isFocusActive && !isOnlineMatch) 0.58f else 1.0f
        val simDt = dt * timeScale

        // Out-of-combat health regeneration & damage flash decay (solo/coop)
        timeSinceHit += dt
        if (onlineRespawnTimer <= 0f) {
            damageFlash = (damageFlash - dt * 1.9f).coerceAtLeast(0f)
        }
        if (!isOnlineMatch && timeSinceHit > 3.6f && playerHp < 100f) {
            playerHp = (playerHp + dt * 10f).coerceAtMost(100f)
        }

        // Grounded + vertical staircase & jump physics
        val isDownedOnline = isOnlineMatch && onlineRespawnTimer > 0f
        val moveDt = dt * (if (isFocusActive) 0.65f else 1.0f)
        val effInX = if (isDownedOnline) 0f else moveInputX
        val effInY = if (isDownedOnline) 0f else moveInputY
        val moveLen = sqrt(effInX * effInX + effInY * effInY)
        val speed = if (isCrouching) 3.1f else if (wantsAds) 3.4f else 5.8f
        var targetVelX = 0f
        var targetVelZ = 0f
        if (moveLen > 0.04f) {
            Math3D.forwardFromYawPitch(yaw, 0f, tmpFwd)
            Math3D.rightFromYaw(yaw, tmpRight)
            val normLen = if (moveLen > 1f) moveLen else 1f
            val ix = effInX / normLen
            val iy = effInY / normLen
            targetVelX = (tmpRight[0] * ix + tmpFwd[0] * iy) * speed
            targetVelZ = (tmpRight[2] * ix + tmpFwd[2] * iy) * speed
        }
        val accelRate = if (moveLen > 0.04f) 14.5f else 12.5f
        moveVelX = Math3D.expDecay(moveVelX, targetVelX, accelRate, moveDt)
        moveVelZ = Math3D.expDecay(moveVelZ, targetVelZ, accelRate, moveDt)
        val velSpeed = sqrt(moveVelX * moveVelX + moveVelZ * moveVelZ)
        if (velSpeed > 0.01f && !isDownedOnline) {
            moveWithCollision(moveVelX * moveDt, moveVelZ * moveDt)
        }

        // Vertical gravity + staircase / deck surface tracking
        val wasGrounded = isGrounded
        verticalVel -= 19.5f * moveDt
        footY += verticalVel * moveDt
        val groundY = resolveGroundHeight(playerX, playerZ, footY)
        if (footY <= groundY) {
            if (!wasGrounded && verticalVel < -2.0f) {
                animator.triggerLanding(-verticalVel)
            }
            footY = groundY
            verticalVel = 0f
            isGrounded = true
        } else if (footY - groundY > 0.22f) {
            isGrounded = false
        }

        val targetEyeHeight = if (isDownedOnline) 0.48f else if (isCrouching) 1.08f else 1.65f
        currentEyeHeight = Math3D.expDecay(currentEyeHeight, targetEyeHeight, if (isDownedOnline) 6.0f else 10f, dt)
        playerY = footY + currentEyeHeight

        val animMoveSpeed = Math3D.clamp(velSpeed / 5.8f, 0f, 1f)
        animator.update(
            dt = dt * (if (isFocusActive) 0.62f else 1.0f),
            weapon = currentWeapon,
            moveSpeed = animMoveSpeed,
            strafeInput = effInX,
            forwardInput = effInY,
            wantsAds = wantsAds && !isDownedOnline,
            isCrouching = isCrouching,
            isTitleScreen = false,
            isGrounded = isGrounded,
            isDowned = isDownedOnline
        )

        fireCooldown = (fireCooldown - dt * (if (isFocusActive) 0.52f else 1.0f)).coerceAtLeast(0f)
        val canFire = !isDownedOnline && !animator.isReloading && !animator.isSwitching && !animator.isTogglingSupp && fireCooldown <= 0f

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

        val allowAi = !isOnlineMatch || onlineMode == "COOP"
        updateWorldEntities(simDt, canEnemiesShoot = allowAi)
        updateRemoteOperatorsMotion(dt)
        updatePools(simDt)

        hudEmitTimer += dt
        if (hudEmitTimer >= 0.05f) {
            hudEmitTimer = 0f
            emitHud()
        }
    }

    private fun updateRemoteOperatorsMotion(dt: Float) {
        val list = remoteOperators
        for (r in list) {
            val prevX = r.x; val prevZ = r.z
            r.x = Math3D.expDecay(r.x, r.targetX, 14f, dt)
            r.z = Math3D.expDecay(r.z, r.targetZ, 14f, dt)
            r.y = Math3D.expDecay(r.y, r.targetY, 14f, dt)
            r.yaw = lerpAngleDeg(r.yaw, r.targetYaw, (15f * dt).coerceIn(0f, 1f))
            r.crouch = Math3D.expDecay(r.crouch, r.targetCrouch, 10f, dt)
            if (!r.alive) {
                r.fallAngle = (r.fallAngle + 340f * dt).coerceAtMost(86f)
            } else {
                r.fallAngle = Math3D.expDecay(r.fallAngle, 0f, 18f, dt)
            }
            val dx = r.x - prevX; val dz = r.z - prevZ
            val step = sqrt(dx * dx + dz * dz)
            val spd = (step / dt).coerceIn(0f, 7f)
            r.moveSpeedRatio = Math3D.expDecay(r.moveSpeedRatio, (spd / 5.5f).coerceIn(0f, 1.15f), 9f, dt)
            r.walkCycle += step * 6.5f
            r.phaseOffset += dt * 1.9f
            r.muzzleFlash = (r.muzzleFlash - dt).coerceAtLeast(0f)
            r.recoilKick = Math3D.expDecay(r.recoilKick, 0f, 14f, dt)
            r.hitFlash = (r.hitFlash - dt * 5f).coerceAtLeast(0f)
        }
    }

    private fun moveWithCollision(dx: Float, dz: Float) {
        val r = 0.40f
        val bodyMin = footY + 0.42f
        val bodyMax = footY + (if (isCrouching) 1.18f else 1.72f)
        val nextX = playerX + dx
        var hitX = false
        for (b in worldColliders) {
            if (bodyMax > b.minY && bodyMin < b.maxY && nextX + r > b.minX && nextX - r < b.maxX && playerZ + r > b.minZ && playerZ - r < b.maxZ) {
                hitX = true; break
            }
        }
        if (!hitX) playerX = nextX

        val nextZ = playerZ + dz
        var hitZ = false
        for (b in worldColliders) {
            if (bodyMax > b.minY && bodyMin < b.maxY && playerX + r > b.minX && playerX - r < b.maxX && nextZ + r > b.minZ && nextZ - r < b.maxZ) {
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
        localShotSeq++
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
        if (isOnlineMatch && onlineMode == "PVP") {
            val remotes = remoteOperators
            for (r in remotes) {
                if (!r.alive) continue
                val dx = r.x - playerX
                val dy = r.y - footY
                val dz = r.z - playerZ
                val dist = sqrt(dx * dx + dz * dz)
                if (dist < 3.4f && abs(dy) < 1.8f) {
                    val dot = (dx * tmpFwd[0] + dz * tmpFwd[2]) / dist.coerceAtLeast(0.01f)
                    if (dot > 0.45f) {
                        applyRemotePvpHit(r, dmg = 100, crit = true, r.x, r.y + 1.30f, r.z, tmpFwd[0], tmpFwd[2])
                        return
                    }
                }
            }
        }
        for (t in targets) {
            if (!t.alive) continue
            val dx = t.x - playerX
            val dy = t.y - footY
            val dz = t.z - playerZ
            val dist = sqrt(dx * dx + dz * dz)
            if (dist < 3.4f && abs(dy) < 1.8f) {
                val dot = (dx * tmpFwd[0] + dz * tmpFwd[2]) / dist.coerceAtLeast(0.01f)
                if (dot > 0.45f) {
                    applyTargetHit(t, WeaponType.KARAMBIT.damage, crit = true, t.x, t.y + 1.30f, t.z, tmpFwd[0], tmpFwd[2])
                    return
                }
            }
        }
    }

    private fun performBulletRaycast(ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float, weapon: WeaponType) {
        var bestDist = 105f
        var hitKind = 0 // 0 none, 1 wall, 2 enemy body, 3 enemy head, 5 drum, 6 remote body, 7 remote head
        var hitTarget: TacticalTarget? = null
        var hitRemote: RemoteOperator? = null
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
        if (dy < -1e-4f && oy > 0f) {
            val fd = -oy / dy
            if (fd in 0f..bestDist) {
                bestDist = fd
                hitKind = 1
                hitNx = 0f; hitNy = 1f; hitNz = 0f
            }
        }

        // Articulated Humanoid head sphere & crouched/leaning body AABB (1-shot lethal elimination!)
        for (t in targets) {
            if (!t.alive) continue
            val crouchDrop = t.crouch * 0.34f
            val yRad = t.yaw * Math3D.DEG_TO_RAD
            val rx = cos(yRad); val rz = -sin(yRad)
            val leanShift = -sin(t.leanRoll * Math3D.DEG_TO_RAD) * 0.44f
            val headX = t.x + rx * leanShift
            val headY = t.y + 1.60f - crouchDrop
            val headZ = t.z + rz * leanShift
            val hd = Math3D.intersectRaySphere(ox, oy, oz, dx, dy, dz, headX, headY, headZ, 0.20f, bestDist)
            if (hd in 0f..bestDist) {
                bestDist = hd; hitKind = 3; hitTarget = t; hitNx = -dx; hitNy = 0f; hitNz = -dz
            }
            val midX = t.x + rx * (leanShift * 0.5f)
            val midZ = t.z + rz * (leanShift * 0.5f)
            val padX = 0.31f + abs(rx * leanShift) * 0.5f
            val padZ = 0.26f + abs(rz * leanShift) * 0.5f
            tmpTargetBox.minX = midX - padX; tmpTargetBox.minY = t.y + 0.06f; tmpTargetBox.minZ = midZ - padZ
            tmpTargetBox.maxX = midX + padX; tmpTargetBox.maxY = t.y + 1.48f - crouchDrop; tmpTargetBox.maxZ = midZ + padZ
            val bd = Math3D.intersectRayAABB(ox, oy, oz, dx, dy, dz, tmpTargetBox, bestDist, tmpNorm)
            if (bd in 0f..bestDist) {
                bestDist = bd; hitKind = 2; hitTarget = t; hitNx = tmpNorm[0]; hitNy = tmpNorm[1]; hitNz = tmpNorm[2]
            }
        }

        // Live Online PvP Operator hitboxes
        if (isOnlineMatch && onlineMode == "PVP") {
            val remotes = remoteOperators
            for (r in remotes) {
                if (!r.alive) continue
                val crouchDrop = r.crouch * 0.34f
                val headY = r.y + 1.60f - crouchDrop
                val hd = Math3D.intersectRaySphere(ox, oy, oz, dx, dy, dz, r.x, headY, r.z, 0.21f, bestDist)
                if (hd in 0f..bestDist) {
                    bestDist = hd; hitKind = 7; hitRemote = r; hitNx = -dx; hitNy = 0f; hitNz = -dz
                }
                tmpTargetBox.minX = r.x - 0.32f; tmpTargetBox.minY = r.y + 0.06f; tmpTargetBox.minZ = r.z - 0.30f
                tmpTargetBox.maxX = r.x + 0.32f; tmpTargetBox.maxY = r.y + 1.48f - crouchDrop; tmpTargetBox.maxZ = r.z + 0.30f
                val bd = Math3D.intersectRayAABB(ox, oy, oz, dx, dy, dz, tmpTargetBox, bestDist, tmpNorm)
                if (bd in 0f..bestDist) {
                    bestDist = bd; hitKind = 6; hitRemote = r; hitNx = tmpNorm[0]; hitNy = tmpNorm[1]; hitNz = tmpNorm[2]
                }
            }
        }

        for (dr in drums) {
            if (!dr.alive) continue
            tmpTargetBox.minX = dr.x - 0.36f; tmpTargetBox.minY = 0f; tmpTargetBox.minZ = dr.z - 0.36f
            tmpTargetBox.maxX = dr.x + 0.36f; tmpTargetBox.maxY = 1.06f; tmpTargetBox.maxZ = dr.z + 0.36f
            val dd = Math3D.intersectRayAABB(ox, oy, oz, dx, dy, dz, tmpTargetBox, bestDist, tmpNorm)
            if (dd in 0f..bestDist) {
                bestDist = dd; hitKind = 5; hitDrum = dr; hitNx = tmpNorm[0]; hitNy = tmpNorm[1]; hitNz = tmpNorm[2]
            }
        }

        val hx = ox + dx * bestDist
        val hy = oy + dy * bestDist
        val hz = oz + dz * bestDist

        // Alert/suppress alive enemies if a bullet passes dangerously close to them!
        for (t in targets) {
            if (!t.alive || t === hitTarget) continue
            val ex = t.x - ox; val ey = (t.y + 1.25f - t.crouch * 0.26f) - oy; val ez = t.z - oz
            val proj = ex * dx + ey * dy + ez * dz
            if (proj > 0f && proj < bestDist + 0.8f) {
                val px = ox + dx * proj - t.x
                val py = oy + dy * proj - (t.y + 1.25f - t.crouch * 0.26f)
                val pz = oz + dz * proj - t.z
                if (px * px + py * py + pz * pz < 4.5f) {
                    t.panicTimer = 1.35f
                    if (t.aiState == 1) {
                        t.aiState = 2 // Duck back into cover immediately!
                        t.stateTimer = 0.8f + Random.nextFloat() * 0.7f
                    }
                }
            }
        }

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
            6 -> {
                shotsHit++
                hitRemote?.let { applyRemotePvpHit(it, dmg = 45, crit = false, hx, hy, hz, dx, dz) }
            }
            7 -> {
                shotsHit++
                hitRemote?.let { applyRemotePvpHit(it, dmg = 100, crit = true, hx, hy, hz, dx, dz) }
            }
        }
    }

    private fun applyRemotePvpHit(
        r: RemoteOperator,
        dmg: Int,
        crit: Boolean,
        hx: Float,
        hy: Float,
        hz: Float,
        bulletDx: Float,
        bulletDz: Float
    ) {
        r.hitFlash = 1f
        hitMarkerAlpha = 1f
        hitMarkerCrit = crit
        if (crit) animator.triggerHeadshotZoom()
        soundEngine.playHit(crit)
        spawnSparks(hx, hy, hz, -bulletDx * 0.5f, 0.25f, -bulletDz * 0.5f, if (crit) 16 else 10, 0.90f, 0.14f, 0.14f)
        spawnSmoke(hx, hy, hz, big = false)
        onRemoteHit?.invoke(r.uid, dmg, crit)
        emitHud()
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

        val remaining = targets.count { it.alive }
        if (remaining == 0) {
            waveTransitionPending = true
            waveClearTimer = 2.4f
            killFeedText = "WAVE $wave CLEARED"
            killFeedAlpha = 2.2f
        } else {
            killFeedText = if (crit) "HEADSHOT +$totalPts • $remaining LEFT" else "ELIMINATED +$totalPts • $remaining LEFT"
            killFeedAlpha = 1.6f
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
        val waveSpeed = 1f + (wave - 1) * 0.08f
        if (canEnemiesShoot && waveTransitionPending) {
            waveClearTimer -= dt
            if (waveClearTimer <= 0f) {
                waveTransitionPending = false
                wave++
                ammoReserve[WeaponType.M4A1] = ((ammoReserve[WeaponType.M4A1] ?: 0) + 60).coerceAtMost(240)
                ammoReserve[WeaponType.USPS] = ((ammoReserve[WeaponType.USPS] ?: 0) + 24).coerceAtMost(96)
                setupHouseEnemies(wave)
                killFeedText = "WAVE $wave"
                killFeedAlpha = 2.0f
                emitHud()
            }
        }

        for (t in targets) {
            t.hitFlash = (t.hitFlash - dt * 5f).coerceAtLeast(0f)
            t.muzzleFlash = (t.muzzleFlash - dt).coerceAtLeast(0f)
            t.recoilKick = Math3D.expDecay(t.recoilKick, 0f, 14f, dt)

            if (t.alive) {
                t.panicTimer = (t.panicTimer - dt).coerceAtLeast(0f)
                val dxP = playerX - t.x
                val dzP = playerZ - t.z
                val distP = sqrt(dxP * dxP + dzP * dzP).coerceAtLeast(0.01f)
                t.losTimer -= dt
                if (t.losTimer <= 0f) {
                    t.losTimer = 0.09f
                    val eyeY = t.y + 1.48f - t.crouch * 0.34f
                    t.cachedSees = canEnemiesShoot && distP < 44f && hasLineOfSight(t.x, eyeY, t.z, playerX, playerY - 0.12f, playerZ)
                }
                val seesPlayer = canEnemiesShoot && t.cachedSees

                val goalX: Float
                val goalZ: Float
                val targetCrouch: Float
                val targetLeanDeg: Float
                val targetTorsoDeg: Float
                val speedMul: Float

                when (t.aiState) {
                    0 -> { // HIDE crouched behind cover
                        goalX = t.coverX; goalZ = t.coverZ
                        targetCrouch = 0.84f
                        targetLeanDeg = 0f
                        targetTorsoDeg = 6f
                        speedMul = 0.92f
                        if (seesPlayer) {
                            t.aiState = 1
                            t.burstLeft = 1 + Random.nextInt(2)
                            t.alertTime = 0.16f
                            t.fireTimer = (0.38f + Random.nextFloat() * 0.22f) / (1f + (wave - 1) * 0.06f)
                        } else if (canEnemiesShoot) {
                            t.stateTimer -= dt * (if (t.panicTimer > 0f) 0.45f else 1.0f)
                            if (t.stateTimer <= 0f) {
                                val neighbors = coverNodes[t.nodeIdx].neighbors
                                val wantFlank = (t.peekCount >= 2 || (t.panicTimer > 0f && Random.nextFloat() < 0.65f)) && neighbors.isNotEmpty()
                                val nextNode = if (wantFlank) {
                                    neighbors.firstOrNull { n -> targets.none { other -> other !== t && other.alive && other.nodeIdx == n } }
                                } else null

                                if (nextNode != null) {
                                    t.nodeIdx = nextNode
                                    val cn = coverNodes[nextNode]
                                    t.coverX = cn.cx; t.coverZ = cn.cz
                                    t.peekX = cn.px; t.peekZ = cn.pz
                                    t.coverY = cn.cy; t.peekY = cn.cy
                                    t.patrolSpeed = cn.spd
                                    t.peekCount = 0
                                    t.aiState = 3
                                    t.stateTimer = 4.5f
                                } else {
                                    t.aiState = 1
                                    t.burstLeft = 1 + Random.nextInt(2)
                                    t.stateTimer = 1.55f + Random.nextFloat() * 0.75f
                                    t.alertTime = 0f
                                    t.fireTimer = (0.44f + Random.nextFloat() * 0.22f) / (1f + (wave - 1) * 0.06f)
                                }
                            }
                        }
                    }
                    1 -> { // PEEK out, lean torso around wall edge, fire burst, then duck back!
                        goalX = t.peekX; goalZ = t.peekZ
                        targetCrouch = 0.22f
                        targetLeanDeg = computeLeanRollForTarget(t, playerX, playerZ)
                        targetTorsoDeg = 8f
                        speedMul = 1.08f
                        if (seesPlayer) {
                            t.alertTime += dt
                            if (t.alertTime > 0.30f) {
                                t.fireTimer -= dt
                                if (t.fireTimer <= 0f && t.burstLeft > 0) {
                                    t.burstLeft--
                                    t.fireTimer = 0.30f
                                    enemyFireShot(t, distP)
                                    if (t.burstLeft <= 0) {
                                        t.aiState = 2
                                        t.peekCount++
                                        t.stateTimer = 1.15f + Random.nextFloat() * 1.25f
                                    }
                                }
                            }
                        } else {
                            t.stateTimer -= dt
                            if (t.stateTimer <= 0f) {
                                t.aiState = 2
                                t.peekCount++
                                t.stateTimer = 1.0f + Random.nextFloat() * 1.1f
                            }
                        }
                    }
                    2 -> { // DUCK crouched & sprint back behind cover
                        goalX = t.coverX; goalZ = t.coverZ
                        targetCrouch = 0.88f
                        targetLeanDeg = 0f
                        targetTorsoDeg = 11f
                        speedMul = 1.32f
                        val distCover = sqrt((goalX - t.x) * (goalX - t.x) + (goalZ - t.z) * (goalZ - t.z))
                        if (distCover < 0.14f) {
                            t.aiState = 0
                            t.stateTimer = 1.0f + Random.nextFloat() * 1.3f
                        }
                    }
                    else -> { // 3: FLANK / RELOCATE athletically to neighboring CoverNode
                        goalX = t.coverX; goalZ = t.coverZ
                        targetCrouch = 0.16f
                        targetLeanDeg = 0f
                        targetTorsoDeg = 12f
                        speedMul = 1.38f
                        t.stateTimer -= dt
                        val distGoal = sqrt((goalX - t.x) * (goalX - t.x) + (goalZ - t.z) * (goalZ - t.z))
                        if (distGoal < 0.16f || t.stateTimer <= 0f) {
                            t.aiState = 0
                            t.stateTimer = 0.7f + Random.nextFloat() * 0.9f
                        }
                    }
                }

                t.phaseOffset += dt * 1.9f
                t.crouch = Math3D.expDecay(t.crouch, targetCrouch, 5.8f, dt)
                t.leanRoll = Math3D.expDecay(t.leanRoll, targetLeanDeg, 6.8f, dt)
                t.torsoLean = Math3D.expDecay(t.torsoLean, targetTorsoDeg, 6.2f, dt)

                t.y = Math3D.expDecay(t.y, if (t.aiState == 1) t.peekY else t.coverY, 8f, dt)
                val gx = goalX - t.x
                val gz = goalZ - t.z
                val gDist = sqrt(gx * gx + gz * gz)
                if (gDist > 0.04f) {
                    val easeArrive = (gDist / 0.55f).coerceIn(0.32f, 1.0f)
                    val targetSpd = t.patrolSpeed * waveSpeed * speedMul * easeArrive
                    t.moveSpeedRatio = Math3D.expDecay(t.moveSpeedRatio, (targetSpd / 3.2f).coerceIn(0.0f, 1.15f), 7.5f, dt)
                    val moveSpd = t.moveSpeedRatio * 3.2f
                    val step = minOf(gDist, moveSpd * dt)
                    t.x += (gx / gDist) * step
                    t.z += (gz / gDist) * step
                    t.walkCycle += step * 6.8f
                } else {
                    t.moveSpeedRatio = Math3D.expDecay(t.moveSpeedRatio, 0f, 8.5f, dt)
                }

                val targetAim = if (seesPlayer || t.aiState == 1) 1.0f else 0.20f
                t.aimWeight = Math3D.expDecay(t.aimWeight, targetAim, 6.8f, dt)
                val lookYaw = if (seesPlayer || t.aiState == 1 || gDist < 0.18f) {
                    atan2(dxP, dzP) * 57.29578f
                } else {
                    atan2(gx, gz) * 57.29578f
                }
                t.yaw = lerpAngleDeg(t.yaw, lookYaw, 7.8f * dt)
            } else {
                // Multi-stage physics-driven ragdoll collapse onto floor (remains down until wave clears!)
                t.fallVel += 420f * dt
                val targetAngle = 86f
                t.fallAngle = (t.fallAngle + t.fallVel * dt).coerceAtMost(targetAngle)
                if (t.fallAngle >= targetAngle && t.fallVel > 40f) {
                    t.fallVel = -t.fallVel * 0.18f // subtle floor thud settle
                    spawnSmoke(t.x, t.y + 0.12f, t.z, big = false)
                }
                val prog = (t.fallAngle / targetAngle).coerceIn(0f, 1f)
                t.crumpleY = Math3D.lerp(0f, -0.18f, Math3D.smoothstep(prog * 1.4f))
                t.fallRoll = Math3D.lerp(0f, t.targetRoll, prog)
                t.fallYaw = Math3D.lerp(0f, t.targetFallYaw, prog)
                t.headSnap = Math3D.lerp(0f, -t.fallDirSign * 28f, Math3D.smoothstep(prog * 1.8f))
                t.armDrop = Math3D.smoothstep(prog * 1.2f)
                t.legFold = Math3D.smoothstep(prog * 1.3f)
            }
        }
        for (dr in drums) {
            if (!dr.alive) {
                dr.respawnTimer -= dt
                if (dr.respawnTimer <= 0f) dr.alive = true
            }
        }
    }

    private fun enemyFireShot(t: TacticalTarget, dist: Float) {
        val eyeY = t.y + 1.48f - t.crouch * 0.34f
        // Double-check live LOS right as trigger pulls so player stepping into cover is protected
        if (!hasLineOfSight(t.x, eyeY, t.z, playerX, playerY - 0.12f, playerZ)) return
        t.muzzleFlash = 0.065f
        t.recoilKick = 1.0f
        soundEngine.playM4Shot(suppressed = false)
        val yawRad = t.yaw * Math3D.DEG_TO_RAD
        val fx = sin(yawRad)
        val fz = cos(yawRad)
        val rx = cos(yawRad)
        val rz = -sin(yawRad)
        val leanOff = -t.leanRoll * 0.011f
        val muzzleX = t.x + fx * 0.58f + rx * leanOff
        val muzzleY = t.y + 1.30f - t.crouch * 0.34f
        val muzzleZ = t.z + fz * 0.58f + rz * leanOff

        val miss = (Random.nextFloat() * 2f - 1f) * (0.28f + dist * 0.025f)
        val tx = playerX + miss
        val ty = playerY - 0.14f + (Random.nextFloat() * 2f - 1f) * 0.18f
        val tz = playerZ + miss * 0.6f
        spawnTracer(muzzleX, muzzleY, muzzleZ, tx, ty, tz, isEnemy = true)

        // Realistic 1-shot player lethality! Moving/crouching reduces enemy hit probability.
        if (isOnlineMatch && (onlineRespawnTimer > 0f || onlineHpProtectedTimer > 0f)) return
        var hitChance = (0.30f - dist * 0.011f).coerceIn(0.10f, 0.28f)
        val pSpeed = sqrt(moveVelX * moveVelX + moveVelZ * moveVelZ)
        if (pSpeed > 1.2f) hitChance *= 0.62f
        if (isCrouching) hitChance *= 0.68f
        if (Random.nextFloat() < hitChance) {
            if (isOnlineMatch) {
                triggerOnlineDowned("DOWNED • RESPAWNING")
            } else {
                playerHp = 0f
                damageFlash = 1.0f
                timeSinceHit = 0f
                animator.triggerHitFlinch(if (Random.nextBoolean()) 1f else -1f)
                isFiringHeld = false
                phase = GamePhase.GAME_OVER
                killFeedText = "KIA"
                killFeedAlpha = 2.0f
                emitHud()
            }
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
            isGrounded = isGrounded,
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
            sensitivity = sensitivity,
            isOnlineMatch = isOnlineMatch,
            onlineRoomCode = onlineRoomCode,
            onlineMode = onlineMode,
            onlinePlayerCount = onlinePlayerCount,
            respawnTimer = onlineRespawnTimer
        )
    }

    fun release() {
        soundEngine.release()
    }
}
