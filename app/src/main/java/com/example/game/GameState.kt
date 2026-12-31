package com.example.game

enum class GamePhase {
    TITLE,
    PLAYING,
    PAUSED,
    GAME_OVER
}

enum class WeaponType(
    val displayName: String,
    val magSize: Int,
    val reserveStart: Int,
    val fireInterval: Float,
    val damage: Float,
    val headshotMultiplier: Float,
    val reloadTimeTactical: Float,
    val reloadTimeEmpty: Float,
    val adsFov: Float,
    val supportsSuppressor: Boolean
) {
    M4A1(
        displayName = "M4A1 SOPMOD",
        magSize = 30,
        reserveStart = 180,
        fireInterval = 0.082f, // ~730 RPM crisp tactical cadence
        damage = 120f, // Realistic lethal 1-shot knockdown!
        headshotMultiplier = 2.0f,
        reloadTimeTactical = 1.85f,
        reloadTimeEmpty = 2.38f,
        adsFov = 46f,
        supportsSuppressor = true
    ),
    USPS(
        displayName = "USP-S TACTICAL",
        magSize = 12,
        reserveStart = 60,
        fireInterval = 0.165f,
        damage = 110f, // 1-shot tactical takedown
        headshotMultiplier = 2.2f,
        reloadTimeTactical = 1.38f,
        reloadTimeEmpty = 1.82f,
        adsFov = 54f,
        supportsSuppressor = false // integrated spy suppressor
    ),
    KARAMBIT(
        displayName = "KARAMBIT",
        magSize = 0,
        reserveStart = 0,
        fireInterval = 0.42f,
        damage = 150f,
        headshotMultiplier = 1.5f,
        reloadTimeTactical = 0f,
        reloadTimeEmpty = 0f,
        adsFov = 66f,
        supportsSuppressor = false
    )
}

enum class FireMode(val label: String) {
    AUTO("AUTO"),
    BURST("BURST"),
    SEMI("SEMI")
}

data class RemoteOperator(
    val uid: String,
    val callsign: String,
    var x: Float = 0f,
    var y: Float = 1.65f,
    var z: Float = 13.5f,
    var targetX: Float = 0f,
    var targetY: Float = 1.65f,
    var targetZ: Float = 13.5f,
    var yaw: Float = 0f,
    var targetYaw: Float = 0f,
    var pitch: Float = 0f,
    var crouch: Float = 0f,
    var targetCrouch: Float = 0f,
    var leanRoll: Float = 0f,
    var weapon: String = "M4A1",
    var hp: Int = 100,
    var alive: Boolean = true,
    var kills: Int = 0,
    var deaths: Int = 0,
    var shotSeq: Int = 0,
    var walkCycle: Float = 0f,
    var moveSpeedRatio: Float = 0f,
    var muzzleFlash: Float = 0f,
    var recoilKick: Float = 0f,
    var hitFlash: Float = 0f,
    var phaseOffset: Float = 0f,
    var fallAngle: Float = 0f
)

data class HudSnapshot(
    val phase: GamePhase = GamePhase.TITLE,
    val weapon: WeaponType = WeaponType.M4A1,
    val fireMode: FireMode = FireMode.AUTO,
    val ammoInMag: Int = 30,
    val ammoReserve: Int = 180,
    val maxMag: Int = 30,
    val m4Suppressed: Boolean = false,
    val isReloading: Boolean = false,
    val reloadProgress: Float = 0f,
    val isSwitching: Boolean = false,
    val isAds: Boolean = false,
    val adsBlend: Float = 0f,
    val isCrouching: Boolean = false,
    val isGrounded: Boolean = true,
    val isFocusActive: Boolean = false,
    val focusEnergy: Float = 1f,
    val playerHp: Int = 100,
    val maxHp: Int = 100,
    val damageFlash: Float = 0f,
    val crosshairSpread: Float = 0.15f,
    val hitMarkerAlpha: Float = 0f,
    val hitMarkerCrit: Boolean = false,
    val killFeedText: String = "",
    val killFeedAlpha: Float = 0f,
    val score: Int = 0,
    val bestScore: Int = 0,
    val wave: Int = 1,
    val streak: Int = 0,
    val kills: Int = 0,
    val headshots: Int = 0,
    val shotsFired: Int = 0,
    val shotsHit: Int = 0,
    val fps: Int = 60,
    val isMuted: Boolean = false,
    val sensitivity: Float = 1.0f,
    val isOnlineMatch: Boolean = false,
    val onlineRoomCode: String = "",
    val onlineMode: String = "PVP",
    val onlinePlayerCount: Int = 0,
    val respawnTimer: Float = 0f
) {
    val accuracyPercent: Int
        get() = if (shotsFired <= 0) 100 else ((shotsHit * 100) / shotsFired).coerceIn(0, 100)
}
