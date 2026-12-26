package com.example.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.R
import kotlin.random.Random

class SoundEngine(context: Context) {
    private val appContext = context.applicationContext
    private val soundPool: SoundPool
    private val vibrator: Vibrator?

    @Volatile private var m4FireIds = IntArray(3)
    @Volatile private var m4SuppressedId: Int = 0
    @Volatile private var pistolFireId: Int = 0
    @Volatile private var magOutId: Int = 0
    @Volatile private var magInId: Int = 0
    @Volatile private var boltId: Int = 0
    @Volatile private var switchId: Int = 0
    @Volatile private var hitId: Int = 0
    @Volatile private var critId: Int = 0
    @Volatile private var dryFireId: Int = 0
    @Volatile private var released = false

    @Volatile
    var isMuted: Boolean = false

    @Volatile
    var slowMoFactor: Float = 1.0f // 1.0 normal, ~0.58 in Agent Focus

    private var lastShotIdx = -1

    init {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        soundPool = SoundPool.Builder()
            .setMaxStreams(12)
            .setAudioAttributes(attrs)
            .build()

        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }

        Thread({
            if (released) return@Thread
            try {
                m4FireIds = intArrayOf(
                    soundPool.load(appContext, R.raw.m4_fire_1, 1),
                    soundPool.load(appContext, R.raw.m4_fire_2, 1),
                    soundPool.load(appContext, R.raw.m4_fire_3, 1)
                )
                m4SuppressedId = soundPool.load(appContext, R.raw.m4_fire_suppressed, 1)
                pistolFireId = soundPool.load(appContext, R.raw.pistol_fire, 1)
                magOutId = soundPool.load(appContext, R.raw.reload_mag_out, 1)
                magInId = soundPool.load(appContext, R.raw.reload_mag_in, 1)
                boltId = soundPool.load(appContext, R.raw.reload_bolt, 1)
                switchId = soundPool.load(appContext, R.raw.weapon_switch, 1)
                hitId = soundPool.load(appContext, R.raw.target_hit, 1)
                critId = soundPool.load(appContext, R.raw.target_crit, 1)
                dryFireId = soundPool.load(appContext, R.raw.dry_fire, 1)
            } catch (_: Throwable) {
            }
        }, "SoundPoolLoader").start()
    }

    private fun play(id: Int, volume: Float = 1f, baseRate: Float = 1f, jitter: Float = 0.04f) {
        if (isMuted || id == 0) return
        val rate = (baseRate + (Random.nextFloat() * 2f - 1f) * jitter) * slowMoFactor
        val clampedRate = rate.coerceIn(0.5f, 1.5f)
        soundPool.play(id, volume, volume, 1, 0, clampedRate)
    }

    fun playM4Shot(suppressed: Boolean) {
        if (suppressed) {
            play(m4SuppressedId, volume = 0.92f, baseRate = 1.0f, jitter = 0.045f)
            hapticPulse(14L, 120)
        } else {
            // Rotate through the 3 authentic M4A1 shots extracted from the uploaded video!
            var idx = Random.nextInt(3)
            if (idx == lastShotIdx) idx = (idx + 1) % 3
            lastShotIdx = idx
            play(m4FireIds[idx], volume = 1.0f, baseRate = 1.0f, jitter = 0.04f)
            hapticPulse(22L, 195)
        }
    }

    fun playPistolShot() {
        play(pistolFireId, volume = 0.88f, baseRate = 1.03f, jitter = 0.05f)
        hapticPulse(14L, 110)
    }

    fun playKnifeSlash() {
        play(switchId, volume = 0.72f, baseRate = 1.38f, jitter = 0.06f)
        hapticPulse(16L, 95)
    }

    fun playMagOut() {
        play(magOutId, volume = 0.82f, baseRate = 1.0f, jitter = 0.02f)
    }

    fun playMagIn() {
        play(magInId, volume = 0.90f, baseRate = 1.0f, jitter = 0.02f)
        hapticPulse(12L, 90)
    }

    fun playBoltRack() {
        play(boltId, volume = 0.92f, baseRate = 1.0f, jitter = 0.02f)
        hapticPulse(16L, 115)
    }

    fun playSwitch() {
        play(switchId, volume = 0.75f, baseRate = 0.98f, jitter = 0.04f)
    }

    fun playHit(crit: Boolean) {
        if (crit) {
            play(critId, volume = 0.95f, baseRate = 1.0f, jitter = 0.03f)
        } else {
            play(hitId, volume = 0.72f, baseRate = 1.0f, jitter = 0.06f)
        }
    }

    fun playDryFire() {
        play(dryFireId, volume = 0.8f, baseRate = 1.0f, jitter = 0.02f)
    }

    private fun hapticPulse(ms: Long, amplitude: Int) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(ms, amplitude.coerceIn(1, 255)))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(ms)
            }
        } catch (_: Throwable) {
            // Safe ignore if vibration blocked by OS policy
        }
    }

    fun release() {
        released = true
        soundPool.release()
    }
}
