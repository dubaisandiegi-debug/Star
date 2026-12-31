package com.example.game.gl

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.game.GameEngine
import com.example.game.GamePhase
import com.example.game.RemoteOperator
import com.example.game.WeaponAnimator
import com.example.game.WeaponType
import com.example.game.math.Math3D
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Zero-allocation OpenGL ES 3.0 renderer delivering realistic wet-concrete bunker lighting,
 * reactive 3D targets, volumetric muzzle flash/laser/tracer VFX, and articulated first-person weapons.
 */
class TacticalRenderer(private val engine: GameEngine) : GLSurfaceView.Renderer {
    private lateinit var pbrShader: ShaderProgram
    private lateinit var unlitShader: ShaderProgram
    private var shadowShader: ShaderProgram? = null
    private lateinit var textures: ProceduralTextures
    private lateinit var env: EnvironmentScene
    private lateinit var m4Rig: M4A1Rig
    private var uspsRig: UspsRig? = null
    private var karambitRig: KarambitRig? = null

    // Shadow map FBO (1024x1024 depth-only for zero-lag 60fps soft PCF shadows)
    private val shadowSize = 1024
    private val shadowFbo = IntArray(1)
    private val shadowTex = IntArray(1)
    private var shadowInitialized = false
    private var shadowReady = false
    private var frameCounter = 0
    private var uShadowLightMVP = 0

    // Cached PBR uniform locations
    private var uMVP = 0; private var uModel = 0; private var uLightVP = 0; private var uNormalMat = 0; private var uUvScale = 0
    private var uTex = 0; private var uShadowMap = 0; private var uUseTex = 0; private var uShadowEnabled = 0; private var uBumpStrength = 0
    private var uBaseColor = 0
    private var uMetallic = 0; private var uRoughness = 0
    private var uEmissive = 0; private var uEmissiveColor = 0
    private var uCamPos = 0
    private var uLightDir = 0; private var uLightColor = 0
    private var uFillDir = 0; private var uFillColor = 0
    private var uPointPos = 0; private var uPointColor = 0; private var uPointIntensity = 0
    private var uFogColor = 0; private var uFogDensity = 0; private var uIsViewModel = 0

    // Cached unlit uniform locations
    private var ulMVP = 0; private var ulTex = 0; private var ulUseTex = 0; private var ulColor = 0

    // Reusable matrix scratchpad (zero GC allocations in onDrawFrame!)
    private val projMat = FloatArray(16)
    private val viewMat = FloatArray(16)
    private val vpMat = FloatArray(16)
    private val lightViewMat = FloatArray(16)
    private val lightProjMat = FloatArray(16)
    private val lightVPMat = FloatArray(16)
    private val identityMat = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }
    private val modelMat = FloatArray(16)
    private val torsoMat = FloatArray(16)
    private val localMat = FloatArray(16)
    private val kneeMat = FloatArray(16)
    private val childMat = FloatArray(16)
    private val mvpMat = FloatArray(16)
    private val normalMat = FloatArray(9)
    private val tmpVec = FloatArray(3)
    private val weaponProjMat = FloatArray(16)
    private val poseOut = FloatArray(6) // [hipY, torsoPitch, thighL, kneeL, thighR, kneeR]

    // GL state cache to avoid redundant texture binds and uniform uploads per frame
    private var cachedTex0 = -1
    private var cachedUseTex = -1
    private var cachedMat: MaterialDef? = null
    private var cachedEmissive = Float.NaN
    private val sunLen = sqrt(0.34f * 0.34f + 0.86f * 0.86f + 0.38f * 0.38f)
    private val sunDirX = 0.34f / sunLen; private val sunDirY = 0.86f / sunLen; private val sunDirZ = 0.38f / sunLen
    private val fillLen = sqrt(0.52f * 0.52f + 0.50f * 0.50f + 0.68f * 0.68f)
    private val fillDirX = -0.52f / fillLen; private val fillDirY = 0.50f / fillLen; private val fillDirZ = -0.68f / fillLen
    private val vmSunLen = sqrt(0.34f * 0.34f + 0.88f * 0.88f + 0.42f * 0.42f)
    private val vmSunDirX = 0.34f / vmSunLen; private val vmSunDirY = 0.88f / vmSunLen; private val vmSunDirZ = 0.42f / vmSunLen
    private val vmFillLen = sqrt(0.65f * 0.65f + 0.30f * 0.30f + 0.48f * 0.48f)
    private val vmFillDirX = -0.65f / vmFillLen; private val vmFillDirY = 0.30f / vmFillLen; private val vmFillDirZ = 0.48f / vmFillLen

    private var screenW = 1280
    private var screenH = 720
    private var lastNs = System.nanoTime()

    private fun resetPbrCache() {
        cachedTex0 = -1
        cachedUseTex = -1
        cachedMat = null
        cachedEmissive = Float.NaN
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glClearColor(0.50f, 0.59f, 0.68f, 1.0f)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)

        pbrShader = ShaderProgram(ShaderProgram.PBR_VERTEX_SHADER, ShaderProgram.PBR_FRAGMENT_SHADER)
        unlitShader = ShaderProgram(ShaderProgram.UNLIT_VERTEX_SHADER, ShaderProgram.UNLIT_FRAGMENT_SHADER)
        cacheUniforms()

        // Overhead directional sunlight shadow frustum covering 44m x 64m compound (X: -22..22, Z: -46..18)
        Matrix.setLookAtM(lightViewMat, 0, 12.0f, 36f, 4.0f, 0f, 0f, -14f, 0f, 0f, -1f)
        Matrix.orthoM(lightProjMat, 0, -25f, 25f, -35f, 35f, 2f, 75f)
        Matrix.multiplyMM(lightVPMat, 0, lightProjMat, 0, lightViewMat, 0)

        textures = ProceduralTextures()
        env = EnvironmentScene(textures)
        m4Rig = M4A1Rig(textures)
        uspsRig = null
        karambitRig = null
        shadowShader = null
        shadowInitialized = false
        shadowReady = false
        frameCounter = 0

        engine.setWorldColliders(env.colliders)
        engine.setWalkSurfaces(env.walkSurfaces)
        lastNs = System.nanoTime()
    }

    private fun initShadowFbo() {
        shadowShader = ShaderProgram(ShaderProgram.SHADOW_VERTEX_SHADER, ShaderProgram.SHADOW_FRAGMENT_SHADER).also {
            uShadowLightMVP = it.uniform("uLightMVP")
        }
        GLES30.glGenFramebuffers(1, shadowFbo, 0)
        GLES30.glGenTextures(1, shadowTex, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, shadowTex[0])
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D, 0, GLES30.GL_DEPTH_COMPONENT24,
            shadowSize, shadowSize, 0,
            GLES30.GL_DEPTH_COMPONENT, GLES30.GL_UNSIGNED_INT, null
        )
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, shadowFbo[0])
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT, GLES30.GL_TEXTURE_2D, shadowTex[0], 0)
        GLES30.glDrawBuffers(1, intArrayOf(GLES30.GL_NONE), 0)
        GLES30.glReadBuffer(GLES30.GL_NONE)
        var status = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)
        if (status != GLES30.GL_FRAMEBUFFER_COMPLETE) {
            GLES30.glTexImage2D(
                GLES30.GL_TEXTURE_2D, 0, GLES30.GL_DEPTH_COMPONENT16,
                shadowSize, shadowSize, 0,
                GLES30.GL_DEPTH_COMPONENT, GLES30.GL_UNSIGNED_SHORT, null
            )
            status = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)
        }
        shadowReady = status == GLES30.GL_FRAMEBUFFER_COMPLETE
        shadowInitialized = true
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
    }

    private fun cacheUniforms() {
        uMVP = pbrShader.uniform("uMVP")
        uModel = pbrShader.uniform("uModel")
        uLightVP = pbrShader.uniform("uLightVP")
        uNormalMat = pbrShader.uniform("uNormalMat")
        uUvScale = pbrShader.uniform("uUvScale")
        uTex = pbrShader.uniform("uTex")
        uShadowMap = pbrShader.uniform("uShadowMap")
        uUseTex = pbrShader.uniform("uUseTex")
        uShadowEnabled = pbrShader.uniform("uShadowEnabled")
        uBumpStrength = pbrShader.uniform("uBumpStrength")
        uBaseColor = pbrShader.uniform("uBaseColor")
        uMetallic = pbrShader.uniform("uMetallic")
        uRoughness = pbrShader.uniform("uRoughness")
        uEmissive = pbrShader.uniform("uEmissive")
        uEmissiveColor = pbrShader.uniform("uEmissiveColor")
        uCamPos = pbrShader.uniform("uCamPos")
        uLightDir = pbrShader.uniform("uLightDir")
        uLightColor = pbrShader.uniform("uLightColor")
        uFillDir = pbrShader.uniform("uFillDir")
        uFillColor = pbrShader.uniform("uFillColor")
        uPointPos = pbrShader.uniform("uPointPos")
        uPointColor = pbrShader.uniform("uPointColor")
        uPointIntensity = pbrShader.uniform("uPointIntensity")
        uFogColor = pbrShader.uniform("uFogColor")
        uFogDensity = pbrShader.uniform("uFogDensity")
        uIsViewModel = pbrShader.uniform("uIsViewModel")

        ulMVP = unlitShader.uniform("uMVP")
        ulTex = unlitShader.uniform("uTex")
        ulUseTex = unlitShader.uniform("uUseTex")
        ulColor = unlitShader.uniform("uColor")
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        screenW = width.coerceAtLeast(1)
        screenH = height.coerceAtLeast(1)
        GLES30.glViewport(0, 0, screenW, screenH)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastNs) / 1_000_000_000.0f).coerceIn(0.001f, 0.05f)
        lastNs = now

        engine.update(dt)
        val anim = engine.animator
        val aspect = screenW.toFloat() / screenH.toFloat()

        // Smooth FOV interpolation: deeper ADS zoom + sustained-fire zoom + sudden headshot micro-zoom!
        val targetAdsFov = when (engine.currentWeapon) {
            WeaponType.M4A1 -> 38f
            WeaponType.USPS -> 46f
            WeaponType.KARAMBIT -> 64f
        }
        val baseFov = Math3D.lerp(68f, targetAdsFov, anim.adsBlend) + anim.camFovOffset - anim.autoFireZoom - anim.headshotZoom
        val fov = if (engine.phase == GamePhase.TITLE) 58f else baseFov.coerceIn(30f, 82f)
        Matrix.perspectiveM(projMat, 0, fov, aspect, 0.1f, 140f)
        Matrix.perspectiveM(weaponProjMat, 0, if (engine.phase == GamePhase.TITLE) 52f else 58f, aspect, 0.03f, 5f)

        // Camera position & look matrix (dramatic slow orbit across enlarged compound courtyard!)
        val camX: Float; val camY: Float; val camZ: Float
        if (engine.phase == GamePhase.TITLE) {
            val t = engine.titleOrbitTime
            camX = sin(t * 0.25f) * 2.2f
            camY = 2.15f + cos(t * 0.35f) * 0.12f
            camZ = 15.5f
            Matrix.setLookAtM(viewMat, 0, camX, camY, camZ, sin(t * 0.18f) * 1.6f, 1.85f, -4.0f, 0f, 1f, 0f)
        } else {
            val yawRad = (engine.yaw + anim.camRecoilYaw) * Math3D.DEG_TO_RAD
            val pushBack = anim.camPushZ.coerceIn(0f, 0.088f)
            camX = engine.playerX + anim.camShakeX - sin(yawRad) * pushBack
            camY = engine.playerY + anim.camShakeY
            camZ = engine.playerZ + cos(yawRad) * pushBack
            Math3D.forwardFromYawPitch(engine.yaw + anim.camRecoilYaw, engine.pitch + anim.camRecoilPitch, tmpVec)
            val rollRad = anim.camRoll * Math3D.DEG_TO_RAD
            Matrix.setLookAtM(
                viewMat, 0,
                camX, camY, camZ,
                camX + tmpVec[0], camY + tmpVec[1], camZ + tmpVec[2],
                sin(rollRad), cos(rollRad), 0f
            )
        }
        Matrix.multiplyMM(vpMat, 0, projMat, 0, viewMat, 0)

        if (frameCounter >= 1 && !shadowInitialized) {
            initShadowFbo()
        }
        frameCounter++

        // --- PASS 0: 1024x1024 Real-Time Directional Shadow Pass ---
        val shShader = shadowShader
        if (shadowReady && shShader != null) {
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, shadowFbo[0])
            GLES30.glViewport(0, 0, shadowSize, shadowSize)
            GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
            shShader.use()
            GLES30.glCullFace(GLES30.GL_FRONT)
            GLES30.glEnable(GLES30.GL_POLYGON_OFFSET_FILL)
            GLES30.glPolygonOffset(2.0f, 4.0f)

            Matrix.setIdentityM(modelMat, 0)
            drawShadowMesh(env.shadowStaticMesh, modelMat)
            for (t in engine.targets) {
                if (!t.alive && t.fallAngle > 65f) continue
                computeEnemyPose(t, poseOut)
                buildEnemyRootMatrix(t, modelMat)
                buildEnemyTorsoMatrix(t, modelMat, poseOut[0], poseOut[1], torsoMat)
                drawShadowPart(env.enemyTorsoMesh, torsoMat)
                drawShadowPart(env.enemyHeadMesh, torsoMat)
                drawEnemyShadowLeg(t, -0.105f, poseOut[0], poseOut[2], poseOut[3], 1f)
                drawEnemyShadowLeg(t, 0.105f, poseOut[0], poseOut[4], poseOut[5], -1f)
            }
            val remotes = engine.remoteOperators
            for (r in remotes) {
                if (!r.alive && r.fallAngle > 65f) continue
                computeRemotePose(r, poseOut)
                buildRemoteRootMatrix(r, modelMat)
                buildRemoteTorsoMatrix(r, modelMat, poseOut[0], poseOut[1], torsoMat)
                drawShadowPart(env.enemyTorsoMesh, torsoMat)
                drawShadowPart(env.enemyHeadMesh, torsoMat)
                drawRemoteShadowLeg(-0.105f, poseOut[0], poseOut[2], poseOut[3])
                drawRemoteShadowLeg(0.105f, poseOut[0], poseOut[4], poseOut[5])
            }
            for (dr in engine.drums) {
                if (!dr.alive) continue
                Matrix.setIdentityM(modelMat, 0)
                Matrix.translateM(modelMat, 0, dr.x, 0f, dr.z)
                drawShadowPart(env.drumMesh, modelMat)
            }

            GLES30.glDisable(GLES30.GL_POLYGON_OFFSET_FILL)
            GLES30.glCullFace(GLES30.GL_BACK)
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
            GLES30.glViewport(0, 0, screenW, screenH)
        }

        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        // --- PASS 1: World Environment & Articulated Combatants (PBR) ---
        pbrShader.use()
        resetPbrCache()
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, if (shadowReady) shadowTex[0] else 0)
        GLES30.glUniform1i(uShadowMap, 1)
        GLES30.glUniform1i(uShadowEnabled, if (shadowReady) 1 else 0)
        GLES30.glUniformMatrix4fv(uLightVP, 1, false, lightVPMat, 0)
        GLES30.glUniform3f(uCamPos, camX, camY, camZ)
        GLES30.glUniform3f(uLightDir, sunDirX, sunDirY, sunDirZ)
        GLES30.glUniform3f(uLightColor, 2.25f, 2.18f, 2.04f) // warm afternoon daylight sun
        GLES30.glUniform3f(uFillDir, fillDirX, fillDirY, fillDirZ)
        GLES30.glUniform3f(uFillColor, 0.62f, 0.68f, 0.78f) // crisp sky & interior bounce fill
        GLES30.glUniform3f(uPointPos, engine.pointLightX, engine.pointLightY, engine.pointLightZ)
        GLES30.glUniform3f(uPointColor, engine.pointLightR, engine.pointLightG, engine.pointLightB)
        GLES30.glUniform1f(uPointIntensity, engine.pointLightIntensity)
        GLES30.glUniform3f(uFogColor, 0.48f, 0.56f, 0.64f)
        GLES30.glUniform1f(uFogDensity, 0.0052f)
        GLES30.glUniform1f(uIsViewModel, 0.0f)
        GLES30.glUniform1i(uTex, 0)

        Matrix.setIdentityM(modelMat, 0)
        for (part in env.staticParts) {
            drawPbrPart(part, modelMat, vpMat)
        }

        // Articulated Human Combatants (walking stride, rifle aim, & 1-shot ragdoll collapse!)
        for (t in engine.targets) {
            drawEnemyAgent(t)
        }
        val remotes = engine.remoteOperators
        for (r in remotes) {
            drawRemoteAgent(r)
        }

        // Explosive Hazard Canisters
        for (dr in engine.drums) {
            if (!dr.alive) continue
            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, dr.x, 0f, dr.z)
            drawPbrPart(env.drumMesh, modelMat, vpMat)
        }

        // Spinning 3D Brass Shell Casings
        for (c in engine.casings) {
            if (!c.active) continue
            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, c.x, c.y, c.z)
            Matrix.rotateM(modelMat, 0, c.rx, 1f, 0f, 0f)
            Matrix.rotateM(modelMat, 0, c.ry, 0f, 1f, 0f)
            drawPbrPart(env.casingMesh, modelMat, vpMat)
        }

        // --- PASS 2: World Unlit & Additive VFX (Lights, Tracers, Sparks, Decals) ---
        unlitShader.use()
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glDepthMask(false)

        // Overhead glowing fluorescent ceiling strips
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        for (lf in env.lightFixtures) {
            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, lf[0], lf[1], lf[2])
            Matrix.rotateM(modelMat, 0, 90f, 1f, 0f, 0f)
            Matrix.scaleM(modelMat, 0, lf[3], lf[4], 1f)
            Matrix.multiplyMM(mvpMat, 0, vpMat, 0, modelMat, 0)
            drawUnlit(env.quadMesh, mvpMat, 0, 0.92f, 0.95f, 0.98f, 0.96f)
        }

        // Bullet impact decals
        for (d in engine.decals) {
            if (!d.active) continue
            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, d.x, d.y, d.z)
            if (kotlin.math.abs(d.ny) > 0.7f) Matrix.rotateM(modelMat, 0, -90f, 1f, 0f, 0f)
            else if (kotlin.math.abs(d.nx) > 0.7f) Matrix.rotateM(modelMat, 0, if (d.nx > 0) 90f else -90f, 0f, 1f, 0f)
            Matrix.scaleM(modelMat, 0, 0.14f, 0.14f, 1f)
            Matrix.multiplyMM(mvpMat, 0, vpMat, 0, modelMat, 0)
            drawUnlit(env.quadMesh, mvpMat, textures.impactDecal, 1f, 1f, 1f, 0.85f)
        }

        // Additive sparks, tracers & enemy muzzle flashes
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
        for (t in engine.targets) {
            if (!t.alive || t.muzzleFlash <= 0f) continue
            val yawRad = t.yaw * Math3D.DEG_TO_RAD
            val fx = sin(yawRad)
            val fz = cos(yawRad)
            val rx = cos(yawRad)
            val rz = -sin(yawRad)
            val leanOff = -t.leanRoll * 0.011f
            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(
                modelMat, 0,
                t.x + fx * 0.72f + rx * leanOff,
                t.y + 1.30f - t.crouch * 0.34f,
                t.z + fz * 0.72f + rz * leanOff
            )
            Matrix.rotateM(modelMat, 0, -engine.yaw, 0f, 1f, 0f)
            Matrix.scaleM(modelMat, 0, 0.42f, 0.42f, 1f)
            Matrix.multiplyMM(mvpMat, 0, vpMat, 0, modelMat, 0)
            drawUnlit(env.quadMesh, mvpMat, textures.flashStar, 1f, 0.78f, 0.32f, 0.95f)
        }
        val remotesFlash = engine.remoteOperators
        for (r in remotesFlash) {
            if (!r.alive || r.muzzleFlash <= 0f) continue
            val modelYaw = 180f - r.yaw
            val yawRad = modelYaw * Math3D.DEG_TO_RAD
            val fx = sin(yawRad)
            val fz = cos(yawRad)
            val rx = cos(yawRad)
            val rz = -sin(yawRad)
            val leanOff = -r.leanRoll * 0.011f
            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(
                modelMat, 0,
                r.x + fx * 0.72f + rx * leanOff,
                r.y + 1.30f - r.crouch * 0.34f,
                r.z + fz * 0.72f + rz * leanOff
            )
            Matrix.rotateM(modelMat, 0, -engine.yaw, 0f, 1f, 0f)
            Matrix.scaleM(modelMat, 0, 0.40f, 0.40f, 1f)
            Matrix.multiplyMM(mvpMat, 0, vpMat, 0, modelMat, 0)
            drawUnlit(env.quadMesh, mvpMat, textures.flashStar, 0.48f, 0.86f, 1.0f, 0.95f)
        }

        for (tr in engine.tracers) {
            if (!tr.active) continue
            val alpha = 1f - (tr.age / tr.life)
            val dx = tr.x1 - tr.x0; val dy = tr.y1 - tr.y0; val dz = tr.z1 - tr.z0
            val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.05f)
            val seg = minOf(len, 4.2f)
            val p0 = (tr.age / tr.life) * 0.75f
            val cx = tr.x0 + dx * p0
            val cy = tr.y0 + dy * p0
            val cz = tr.z0 + dz * p0
            val yawT = kotlin.math.atan2(dx, dz) * 57.29578f
            val pitchT = -kotlin.math.asin((dy / len).coerceIn(-1f, 1f)) * 57.29578f
            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, cx, cy, cz)
            Matrix.rotateM(modelMat, 0, yawT, 0f, 1f, 0f)
            Matrix.rotateM(modelMat, 0, pitchT, 1f, 0f, 0f)
            Matrix.scaleM(modelMat, 0, if (tr.isEnemy) 0.030f else 0.022f, if (tr.isEnemy) 0.030f else 0.022f, seg)
            Matrix.multiplyMM(mvpMat, 0, vpMat, 0, modelMat, 0)
            if (tr.isEnemy) {
                drawUnlit(env.sparkMesh.mesh, mvpMat, 0, 1.0f, 0.35f, 0.14f, alpha)
            } else {
                drawUnlit(env.sparkMesh.mesh, mvpMat, 0, 1.0f, 0.82f, 0.36f, alpha)
            }
        }

        for (p in engine.particles) {
            if (!p.active) continue
            val lifeFrac = 1f - (p.age / p.life)
            Matrix.setIdentityM(modelMat, 0)
            Matrix.translateM(modelMat, 0, p.x, p.y, p.z)
            // Orient billboard cleanly toward camera
            Matrix.rotateM(modelMat, 0, -engine.yaw, 0f, 1f, 0f)
            Matrix.scaleM(modelMat, 0, p.size, p.size, 1f)
            Matrix.multiplyMM(mvpMat, 0, vpMat, 0, modelMat, 0)
            if (p.isSmoke) {
                GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
                drawUnlit(env.quadMesh, mvpMat, textures.smokePuff, p.r, p.g, p.b, lifeFrac * 0.42f)
            } else {
                GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
                drawUnlit(env.quadMesh, mvpMat, textures.flashStar, p.r, p.g, p.b, lifeFrac)
            }
        }

        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)

        // --- PASS 3: Depth-Cleared Articulated First-Person Weapon Viewmodel ---
        GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
        renderViewModel(anim)
    }

    private fun renderViewModel(anim: WeaponAnimator) {
        pbrShader.use()
        resetPbrCache()
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, if (shadowReady) shadowTex[0] else 0)
        GLES30.glUniform1i(uShadowMap, 1)
        GLES30.glUniform1i(uShadowEnabled, 0)
        GLES30.glUniformMatrix4fv(uLightVP, 1, false, identityMat, 0)
        GLES30.glUniform3f(uCamPos, 0f, 0f, 0f)
        GLES30.glUniform3f(uLightDir, vmSunDirX, vmSunDirY, vmSunDirZ)
        GLES30.glUniform3f(uLightColor, 2.20f, 2.18f, 2.12f)
        GLES30.glUniform3f(uFillDir, vmFillDirX, vmFillDirY, vmFillDirZ)
        GLES30.glUniform3f(uFillColor, 0.58f, 0.66f, 0.78f)
        // Bright local muzzle flash illumination kissing the weapon rails & hands!
        val flashLight = if (engine.muzzleFlashTimer > 0f) engine.pointLightIntensity * 0.9f else 0f
        GLES30.glUniform3f(uPointPos, 0f, 0.04f, -0.65f)
        GLES30.glUniform3f(uPointColor, 1.0f, 0.68f, 0.24f)
        GLES30.glUniform1f(uPointIntensity, flashLight)
        GLES30.glUniform1f(uIsViewModel, 1.0f)
        GLES30.glUniform1i(uTex, 0)

        // Build base weapon transform in camera space
        Matrix.setIdentityM(modelMat, 0)
        Matrix.translateM(modelMat, 0, anim.posX, anim.posY, anim.posZ)
        Matrix.rotateM(modelMat, 0, anim.rotY, 0f, 1f, 0f)
        Matrix.rotateM(modelMat, 0, anim.rotX, 1f, 0f, 0f)
        Matrix.rotateM(modelMat, 0, anim.rotZ, 0f, 0f, 1f)

        when (engine.currentWeapon) {
            WeaponType.M4A1 -> drawM4A1(anim)
            WeaponType.USPS -> drawUsps(anim)
            WeaponType.KARAMBIT -> drawKarambit()
        }
    }

    private fun drawM4A1(anim: WeaponAnimator) {
        // Static receiver / rail / barrel / stock / PEQ-15
        for (p in m4Rig.receiverBody) drawPbrPart(p, modelMat, weaponProjMat)

        // Articulated ping-pong bolt catch paddle (tilts out when locked back, snaps in when slapped)
        Matrix.setIdentityM(localMat, 0)
        Matrix.translateM(localMat, 0, -0.021f + anim.boltCatchPress * 0.0032f, -0.003f, -0.062f)
        Matrix.rotateM(localMat, 0, -anim.boltCatchPress * 16f, 0f, 0f, 1f)
        Matrix.translateM(localMat, 0, 0.021f, 0.003f, 0.062f)
        Matrix.multiplyMM(childMat, 0, modelMat, 0, localMat, 0)
        for (p in m4Rig.boltCatch) drawPbrPart(p, childMat, weaponProjMat)

        // Articulated curved STANAG magazine (pivoted around magwell mouth)
        Matrix.setIdentityM(localMat, 0)
        Matrix.translateM(localMat, 0, anim.magOffX, -0.025f + anim.magOffY, -0.102f + anim.magOffZ)
        Matrix.rotateM(localMat, 0, anim.magRotY, 0f, 1f, 0f)
        Matrix.rotateM(localMat, 0, anim.magRotX, 1f, 0f, 0f)
        Matrix.rotateM(localMat, 0, anim.magRotZ, 0f, 0f, 1f)
        Matrix.translateM(localMat, 0, 0f, 0.025f, 0.102f)
        Matrix.multiplyMM(childMat, 0, modelMat, 0, localMat, 0)
        for (p in m4Rig.magazine) drawPbrPart(p, childMat, weaponProjMat)

        // Reciprocating Chrome Bolt Carrier Group
        Matrix.setIdentityM(localMat, 0)
        Matrix.translateM(localMat, 0, 0f, 0f, anim.boltOffZ)
        Matrix.multiplyMM(childMat, 0, modelMat, 0, localMat, 0)
        drawPbrPart(m4Rig.boltCarrier, childMat, weaponProjMat)

        // Animated T-Charging Handle
        Matrix.setIdentityM(localMat, 0)
        Matrix.translateM(localMat, 0, 0f, 0f, anim.handleOffZ)
        Matrix.multiplyMM(childMat, 0, modelMat, 0, localMat, 0)
        drawPbrPart(m4Rig.chargingHandle, childMat, weaponProjMat)

        // Hinged Dust Cover (flips open after first shot!)
        if (anim.dustCoverOpen < 0.5f) {
            drawPbrPart(m4Rig.dustCover, modelMat, weaponProjMat)
        }

        // Moving trigger
        Matrix.setIdentityM(localMat, 0)
        Matrix.translateM(localMat, 0, 0f, 0f, anim.triggerPull * 0.008f)
        Matrix.multiplyMM(childMat, 0, modelMat, 0, localMat, 0)
        drawPbrPart(m4Rig.trigger, childMat, weaponProjMat)

        // Detachable SOCOM Suppressor
        if (anim.suppVisible) {
            Matrix.setIdentityM(localMat, 0)
            Matrix.translateM(localMat, 0, 0f, 0f, anim.suppOffZ)
            Matrix.rotateM(localMat, 0, anim.suppRotZ, 0f, 0f, 1f)
            Matrix.multiplyMM(childMat, 0, modelMat, 0, localMat, 0)
            drawPbrPart(m4Rig.suppressor, childMat, weaponProjMat)
        }

        // Tactical gloved hands + silver spy watch cuff
        for (p in m4Rig.rightHand) drawPbrPart(p, modelMat, weaponProjMat)
        Matrix.setIdentityM(localMat, 0)
        Matrix.translateM(localMat, 0, -0.010f + anim.leftHandOffX, -0.056f + anim.leftHandOffY, -0.308f + anim.leftHandOffZ)
        Matrix.rotateM(localMat, 0, anim.leftHandRotY, 0f, 1f, 0f)
        Matrix.rotateM(localMat, 0, anim.leftHandRotX, 1f, 0f, 0f)
        Matrix.rotateM(localMat, 0, anim.leftHandRotZ, 0f, 0f, 1f)
        Matrix.translateM(localMat, 0, 0.010f, 0.056f, 0.308f)
        Matrix.multiplyMM(childMat, 0, modelMat, 0, localMat, 0)
        for (p in m4Rig.leftHand) drawPbrPart(p, childMat, weaponProjMat)

        // Transparent EOTech holographic glass + crisp glowing reticle + PEQ-15 green laser beam + Muzzle Flash!
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glDepthMask(false)
        GLES30.glDisable(GLES30.GL_CULL_FACE)

        // Tinted optic glass
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        drawPbrPart(m4Rig.glassPanel, modelMat, weaponProjMat)

        // Additive EOTech holographic reticle
        unlitShader.use()
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
        Matrix.multiplyMM(mvpMat, 0, weaponProjMat, 0, modelMat, 0)
        drawUnlit(m4Rig.holoReticleQuad, mvpMat, textures.holoReticle, 1f, 1f, 1f, 0.96f)

        // Green PEQ-15 tactical laser beam
        if (engine.phase == GamePhase.PLAYING) {
            Matrix.setIdentityM(localMat, 0)
            Matrix.translateM(localMat, 0, 0.038f, 0.040f, -1.65f)
            Matrix.scaleM(localMat, 0, 0.0028f, 0.0028f, 2.55f)
            Matrix.multiplyMM(childMat, 0, modelMat, 0, localMat, 0)
            Matrix.multiplyMM(mvpMat, 0, weaponProjMat, 0, childMat, 0)
            drawUnlit(env.sparkMesh.mesh, mvpMat, 0, 0.22f, 1.0f, 0.48f, if (anim.adsBlend > 0.5f) 0.14f else 0.34f)
        }

        // Starburst Muzzle Flash!
        if (engine.muzzleFlashTimer > 0f) {
            val tip = if (anim.m4Suppressed) m4Rig.muzzleTipSuppressed else m4Rig.muzzleTipUnsuppressed
            Matrix.setIdentityM(localMat, 0)
            Matrix.translateM(localMat, 0, tip[0], tip[1], tip[2] - 0.06f)
            Matrix.rotateM(localMat, 0, (System.nanoTime() % 360000L) / 1000f, 0f, 0f, 1f)
            val s = 0.28f * engine.muzzleFlashScale
            Matrix.scaleM(localMat, 0, s, s, 1f)
            Matrix.multiplyMM(childMat, 0, modelMat, 0, localMat, 0)
            Matrix.multiplyMM(mvpMat, 0, weaponProjMat, 0, childMat, 0)
            drawUnlit(env.quadMesh, mvpMat, textures.flashStar, 1f, 0.90f, 0.60f, 0.95f)
        }

        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)
    }

    private fun drawUsps(anim: WeaponAnimator) {
        val rig = uspsRig ?: UspsRig(textures).also { uspsRig = it }
        for (p in rig.frame) drawPbrPart(p, modelMat, weaponProjMat)
        for (p in rig.rightHand) drawPbrPart(p, modelMat, weaponProjMat)

        Matrix.setIdentityM(localMat, 0)
        Matrix.translateM(localMat, 0, 0f, 0f, anim.slideOffZ)
        Matrix.multiplyMM(childMat, 0, modelMat, 0, localMat, 0)
        for (p in rig.slide) drawPbrPart(p, childMat, weaponProjMat)

        // Articulated USP-S magazine (pivoted around grip magwell)
        Matrix.setIdentityM(localMat, 0)
        Matrix.translateM(localMat, 0, anim.magOffX, -0.055f + anim.magOffY, -0.012f + anim.magOffZ)
        Matrix.rotateM(localMat, 0, anim.magRotY, 0f, 1f, 0f)
        Matrix.rotateM(localMat, 0, anim.magRotX, 1f, 0f, 0f)
        Matrix.rotateM(localMat, 0, anim.magRotZ, 0f, 0f, 1f)
        Matrix.translateM(localMat, 0, 0f, 0.055f, 0.012f)
        Matrix.multiplyMM(childMat, 0, modelMat, 0, localMat, 0)
        for (p in rig.magazine) drawPbrPart(p, childMat, weaponProjMat)

        // Articulated left support hand (pivoted around palm center)
        Matrix.setIdentityM(localMat, 0)
        Matrix.translateM(localMat, 0, -0.020f + anim.leftHandOffX, -0.068f + anim.leftHandOffY, -0.018f + anim.leftHandOffZ)
        Matrix.rotateM(localMat, 0, anim.leftHandRotY, 0f, 1f, 0f)
        Matrix.rotateM(localMat, 0, anim.leftHandRotX, 1f, 0f, 0f)
        Matrix.rotateM(localMat, 0, anim.leftHandRotZ, 0f, 0f, 1f)
        Matrix.translateM(localMat, 0, 0.020f, 0.068f, 0.018f)
        Matrix.multiplyMM(childMat, 0, modelMat, 0, localMat, 0)
        for (p in rig.leftHand) drawPbrPart(p, childMat, weaponProjMat)

        if (engine.muzzleFlashTimer > 0f) {
            unlitShader.use()
            GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
            GLES30.glDepthMask(false)
            Matrix.setIdentityM(localMat, 0)
            Matrix.translateM(localMat, 0, rig.muzzleTip[0], rig.muzzleTip[1], rig.muzzleTip[2] - 0.04f)
            Matrix.scaleM(localMat, 0, 0.11f, 0.11f, 1f)
            Matrix.multiplyMM(childMat, 0, modelMat, 0, localMat, 0)
            Matrix.multiplyMM(mvpMat, 0, weaponProjMat, 0, childMat, 0)
            drawUnlit(env.quadMesh, mvpMat, textures.flashStar, 1f, 0.90f, 0.60f, 0.72f)
            GLES30.glDepthMask(true)
            GLES30.glDisable(GLES30.GL_BLEND)
        }
    }

    private fun drawKarambit() {
        val rig = karambitRig ?: KarambitRig(textures).also { karambitRig = it }
        for (p in rig.knifeParts) drawPbrPart(p, modelMat, weaponProjMat)
        for (p in rig.hand) drawPbrPart(p, modelMat, weaponProjMat)
    }

    private fun computeEnemyPose(t: com.example.game.TacticalTarget, out: FloatArray) {
        val crouchFlex = if (t.alive) t.crouch * 52f else (t.crouch * 36f * (1f - t.armDrop))
        val walkScale = if (t.alive) (t.moveSpeedRatio * (1f - t.crouch * 0.35f)).coerceIn(0f, 1.1f) else 0f
        val sRad = t.walkCycle
        val stanceSplit = if (t.alive) (1f - walkScale.coerceIn(0f, 1f)) * (7f + t.crouch * 4f) else 0f
        val swingL = if (t.alive) sin(sRad) * (24f - t.crouch * 8f) * walkScale + stanceSplit else t.legFold * 26f
        val swingR = if (t.alive) -sin(sRad) * (24f - t.crouch * 8f) * walkScale - stanceSplit else -t.legFold * 18f
        val idleKnee = if (t.alive) 10f else 0f
        val thighL = -crouchFlex - 5f + swingL
        val thighR = -crouchFlex - 5f + swingR
        val kneeL = crouchFlex * 1.82f + idleKnee + maxOf(0f, -cos(sRad)) * 28f * walkScale + t.legFold * 56f
        val kneeR = crouchFlex * 1.82f + idleKnee + maxOf(0f, cos(sRad)) * 28f * walkScale + t.legFold * 40f

        val hL = cos(thighL * Math3D.DEG_TO_RAD) + cos((thighL + kneeL) * Math3D.DEG_TO_RAD)
        val hR = cos(thighR * Math3D.DEG_TO_RAD) + cos((thighR + kneeR) * Math3D.DEG_TO_RAD)
        val breath = if (t.alive) sin(t.phaseOffset) * 1.2f else 0f
        val hipY = (0.44f * maxOf(hL, hR)).coerceIn(0.42f, 0.87f)
        val torsoPitch = t.torsoLean * 0.65f + t.crouch * 11f + t.aimWeight * 3f - t.recoilKick * 5f + breath * 0.6f

        out[0] = hipY
        out[1] = torsoPitch
        out[2] = thighL
        out[3] = kneeL
        out[4] = thighR
        out[5] = kneeR
    }

    private fun buildEnemyRootMatrix(t: com.example.game.TacticalTarget, out: FloatArray) {
        Matrix.setIdentityM(out, 0)
        val proneLift = (t.fallAngle / 86f).coerceIn(0f, 1f) * 0.14f
        Matrix.translateM(out, 0, t.x, t.y + t.crumpleY + proneLift, t.z)
        Matrix.rotateM(out, 0, t.yaw + t.fallYaw, 0f, 1f, 0f)
        // Pivot ragdoll collapse cleanly around knees/pelvis
        Matrix.translateM(out, 0, 0f, 0.24f, 0f)
        Matrix.rotateM(out, 0, t.fallAngle * t.fallDirSign, 1f, 0f, 0f)
        Matrix.rotateM(out, 0, t.fallRoll, 0f, 0f, 1f)
        Matrix.translateM(out, 0, 0f, -0.24f, 0f)
    }

    private fun buildEnemyTorsoMatrix(t: com.example.game.TacticalTarget, root: FloatArray, hipY: Float, torsoPitch: Float, out: FloatArray) {
        val lean = t.leanRoll * (1f - t.armDrop)
        Matrix.setIdentityM(localMat, 0)
        Matrix.translateM(localMat, 0, 0f, hipY, 0f)
        Matrix.rotateM(localMat, 0, lean, 0f, 0f, 1f)
        Matrix.rotateM(localMat, 0, torsoPitch, 1f, 0f, 0f)
        Matrix.translateM(localMat, 0, 0f, -0.88f, 0f)
        Matrix.multiplyMM(out, 0, root, 0, localMat, 0)
    }

    private fun drawEnemyLeg(t: com.example.game.TacticalTarget, hipX: Float, hipY: Float, thighDeg: Float, kneeDeg: Float, foldSign: Float, flashAdd: Float) {
        Matrix.setIdentityM(localMat, 0)
        Matrix.translateM(localMat, 0, hipX, hipY, 0f)
        Matrix.rotateM(localMat, 0, thighDeg, 1f, 0f, 0f)
        Matrix.rotateM(localMat, 0, t.legFold * 12f * foldSign, 0f, 0f, 1f)
        Matrix.multiplyMM(childMat, 0, modelMat, 0, localMat, 0)
        drawPbrPart(env.enemyThighMesh, childMat, vpMat, emissiveOverride = flashAdd)

        Matrix.setIdentityM(kneeMat, 0)
        Matrix.translateM(kneeMat, 0, 0f, -0.44f, 0f)
        Matrix.rotateM(kneeMat, 0, kneeDeg, 1f, 0f, 0f)
        Matrix.multiplyMM(localMat, 0, childMat, 0, kneeMat, 0)
        drawPbrPart(env.enemyShinMesh, localMat, vpMat, emissiveOverride = flashAdd)
    }

    private fun drawEnemyShadowLeg(t: com.example.game.TacticalTarget, hipX: Float, hipY: Float, thighDeg: Float, kneeDeg: Float, foldSign: Float) {
        Matrix.setIdentityM(localMat, 0)
        Matrix.translateM(localMat, 0, hipX, hipY, 0f)
        Matrix.rotateM(localMat, 0, thighDeg, 1f, 0f, 0f)
        Matrix.rotateM(localMat, 0, t.legFold * 12f * foldSign, 0f, 0f, 1f)
        Matrix.multiplyMM(childMat, 0, modelMat, 0, localMat, 0)
        drawShadowPart(env.enemyThighMesh, childMat)

        Matrix.setIdentityM(kneeMat, 0)
        Matrix.translateM(kneeMat, 0, 0f, -0.44f, 0f)
        Matrix.rotateM(kneeMat, 0, kneeDeg, 1f, 0f, 0f)
        Matrix.multiplyMM(localMat, 0, childMat, 0, kneeMat, 0)
        drawShadowPart(env.enemyShinMesh, localMat)
    }

    private fun drawEnemyAgent(t: com.example.game.TacticalTarget) {
        computeEnemyPose(t, poseOut)
        val hipY = poseOut[0]
        val torsoPitch = poseOut[1]
        buildEnemyRootMatrix(t, modelMat)
        buildEnemyTorsoMatrix(t, modelMat, hipY, torsoPitch, torsoMat)

        val flashAdd = t.hitFlash * 1.1f
        drawPbrPart(env.enemyTorsoMesh, torsoMat, vpMat, emissiveOverride = flashAdd)
        drawPbrPart(env.enemyVestMesh, torsoMat, vpMat, emissiveOverride = flashAdd)

        // Head counter-rotates against crouch hunch & sideways corner lean so eyes stay level on target!
        val lean = t.leanRoll * (1f - t.armDrop)
        Matrix.setIdentityM(localMat, 0)
        Matrix.translateM(localMat, 0, 0f, 1.48f, 0f)
        Matrix.rotateM(localMat, 0, -torsoPitch * 0.72f + t.headSnap, 1f, 0f, 0f)
        Matrix.rotateM(localMat, 0, -lean * 0.56f, 0f, 0f, 1f)
        Matrix.translateM(localMat, 0, 0f, -1.48f, 0f)
        Matrix.multiplyMM(childMat, 0, torsoMat, 0, localMat, 0)
        drawPbrPart(env.enemyHeadMesh, childMat, vpMat, emissiveOverride = flashAdd)
        drawPbrPart(env.enemyCapMesh, childMat, vpMat, emissiveOverride = flashAdd)

        // Articulated Thigh + Knee/Shin + Boot joints (planted on y = 0!)
        drawEnemyLeg(t, -0.105f, hipY, poseOut[2], poseOut[3], 1f, flashAdd)
        drawEnemyLeg(t, 0.105f, hipY, poseOut[4], poseOut[5], -1f, flashAdd)

        // Raised aiming arms + rifle (low-ready tucked when in cover, smoothly shouldered when peeking!)
        val lowReady = 1f - t.aimWeight
        val breathArm = if (t.alive) sin(t.phaseOffset) * 1.4f else 0f
        val armAimPitch = -t.aimWeight * 50f - torsoPitch * 0.75f + t.armDrop * 44f - t.recoilKick * 8f + lowReady * 10f + breathArm
        Matrix.setIdentityM(localMat, 0)
        Matrix.translateM(localMat, 0, -0.24f, 1.38f, 0.02f - t.recoilKick * 0.028f)
        Matrix.rotateM(localMat, 0, armAimPitch, 1f, 0f, 0f)
        Matrix.rotateM(localMat, 0, t.armDrop * 34f, 0f, 0f, 1f)
        Matrix.multiplyMM(childMat, 0, torsoMat, 0, localMat, 0)
        drawPbrPart(env.enemyArmLMesh, childMat, vpMat, emissiveOverride = flashAdd)

        Matrix.setIdentityM(localMat, 0)
        Matrix.translateM(localMat, 0, 0.24f, 1.38f, 0.02f - t.recoilKick * 0.028f)
        Matrix.rotateM(localMat, 0, armAimPitch, 1f, 0f, 0f)
        Matrix.rotateM(localMat, 0, -t.armDrop * 38f, 0f, 0f, 1f)
        Matrix.multiplyMM(childMat, 0, torsoMat, 0, localMat, 0)
        drawPbrPart(env.enemyArmRMesh, childMat, vpMat, emissiveOverride = flashAdd)

        // Enemy rifle held braced at shoulder with natural low-ready tuck
        Matrix.setIdentityM(localMat, 0)
        Matrix.translateM(localMat, 0, 0.14f - lowReady * 0.04f, 1.24f + t.aimWeight * 0.09f, 0.16f - t.recoilKick * 0.036f)
        Matrix.rotateM(localMat, 0, lowReady * 26f - torsoPitch * 0.78f + t.armDrop * 35f - t.recoilKick * 7f + breathArm, 1f, 0f, 0f)
        Matrix.rotateM(localMat, 0, -lowReady * 18f + t.armDrop * 45f, 0f, 1f, 0f)
        Matrix.multiplyMM(childMat, 0, torsoMat, 0, localMat, 0)
        drawPbrPart(env.enemyRifleMesh, childMat, vpMat)
    }

    private fun computeRemotePose(r: RemoteOperator, out: FloatArray) {
        val crouchFlex = r.crouch * 52f
        val walkScale = (r.moveSpeedRatio * (1f - r.crouch * 0.35f)).coerceIn(0f, 1.15f)
        val sRad = r.walkCycle
        val stanceSplit = (1f - walkScale.coerceIn(0f, 1f)) * (7f + r.crouch * 4f)
        val swingL = sin(sRad) * (24f - r.crouch * 8f) * walkScale + stanceSplit
        val swingR = -sin(sRad) * (24f - r.crouch * 8f) * walkScale - stanceSplit
        val thighL = -crouchFlex - 5f + swingL
        val thighR = -crouchFlex - 5f + swingR
        val kneeL = crouchFlex * 1.82f + 10f + maxOf(0f, -cos(sRad)) * 28f * walkScale
        val kneeR = crouchFlex * 1.82f + 10f + maxOf(0f, cos(sRad)) * 28f * walkScale
        val hL = cos(thighL * Math3D.DEG_TO_RAD) + cos((thighL + kneeL) * Math3D.DEG_TO_RAD)
        val hR = cos(thighR * Math3D.DEG_TO_RAD) + cos((thighR + kneeR) * Math3D.DEG_TO_RAD)
        val breath = sin(r.phaseOffset) * 1.2f
        val hipY = (0.44f * maxOf(hL, hR)).coerceIn(0.42f, 0.87f)
        val torsoPitch = 5f + r.crouch * 11f - r.recoilKick * 5f + breath * 0.6f
        out[0] = hipY; out[1] = torsoPitch; out[2] = thighL; out[3] = kneeL; out[4] = thighR; out[5] = kneeR
    }

    private fun buildRemoteRootMatrix(r: RemoteOperator, out: FloatArray) {
        Matrix.setIdentityM(out, 0)
        val collapseT = (r.fallAngle / 86f).coerceIn(0f, 1f)
        val proneDrop = -collapseT * 0.06f
        Matrix.translateM(out, 0, r.x, r.y + proneDrop, r.z)
        Matrix.rotateM(out, 0, 180f - r.yaw, 0f, 1f, 0f)
        if (r.fallAngle > 0.5f) {
            Matrix.translateM(out, 0, 0f, 0.24f, 0f)
            Matrix.rotateM(out, 0, -r.fallAngle, 1f, 0f, 0f)
            Matrix.rotateM(out, 0, collapseT * 14f, 0f, 0f, 1f)
            Matrix.translateM(out, 0, 0f, -0.24f, 0f)
        }
    }

    private fun buildRemoteTorsoMatrix(r: RemoteOperator, root: FloatArray, hipY: Float, torsoPitch: Float, out: FloatArray) {
        Matrix.setIdentityM(localMat, 0)
        Matrix.translateM(localMat, 0, 0f, hipY, 0f)
        Matrix.rotateM(localMat, 0, r.leanRoll, 0f, 0f, 1f)
        Matrix.rotateM(localMat, 0, torsoPitch, 1f, 0f, 0f)
        Matrix.translateM(localMat, 0, 0f, -0.88f, 0f)
        Matrix.multiplyMM(out, 0, root, 0, localMat, 0)
    }

    private fun drawRemoteLeg(hipX: Float, hipY: Float, thighDeg: Float, kneeDeg: Float, flashAdd: Float) {
        Matrix.setIdentityM(localMat, 0)
        Matrix.translateM(localMat, 0, hipX, hipY, 0f)
        Matrix.rotateM(localMat, 0, thighDeg, 1f, 0f, 0f)
        Matrix.multiplyMM(childMat, 0, modelMat, 0, localMat, 0)
        drawPbrPart(env.enemyThighMesh, childMat, vpMat, emissiveOverride = flashAdd)

        Matrix.setIdentityM(kneeMat, 0)
        Matrix.translateM(kneeMat, 0, 0f, -0.44f, 0f)
        Matrix.rotateM(kneeMat, 0, kneeDeg, 1f, 0f, 0f)
        Matrix.multiplyMM(localMat, 0, childMat, 0, kneeMat, 0)
        drawPbrPart(env.enemyShinMesh, localMat, vpMat, emissiveOverride = flashAdd)
    }

    private fun drawRemoteShadowLeg(hipX: Float, hipY: Float, thighDeg: Float, kneeDeg: Float) {
        Matrix.setIdentityM(localMat, 0)
        Matrix.translateM(localMat, 0, hipX, hipY, 0f)
        Matrix.rotateM(localMat, 0, thighDeg, 1f, 0f, 0f)
        Matrix.multiplyMM(childMat, 0, modelMat, 0, localMat, 0)
        drawShadowPart(env.enemyThighMesh, childMat)

        Matrix.setIdentityM(kneeMat, 0)
        Matrix.translateM(kneeMat, 0, 0f, -0.44f, 0f)
        Matrix.rotateM(kneeMat, 0, kneeDeg, 1f, 0f, 0f)
        Matrix.multiplyMM(localMat, 0, childMat, 0, kneeMat, 0)
        drawShadowPart(env.enemyShinMesh, localMat)
    }

    private fun drawRemoteAgent(r: RemoteOperator) {
        computeRemotePose(r, poseOut)
        val hipY = poseOut[0]
        val torsoPitch = poseOut[1]
        buildRemoteRootMatrix(r, modelMat)
        buildRemoteTorsoMatrix(r, modelMat, hipY, torsoPitch, torsoMat)

        val flashAdd = r.hitFlash * 1.1f
        drawPbrPart(env.enemyTorsoMesh, torsoMat, vpMat, emissiveOverride = flashAdd)
        drawPbrPart(env.remoteVestMesh, torsoMat, vpMat, emissiveOverride = flashAdd)

        Matrix.setIdentityM(localMat, 0)
        Matrix.translateM(localMat, 0, 0f, 1.48f, 0f)
        Matrix.rotateM(localMat, 0, -torsoPitch * 0.72f - r.pitch * 0.45f, 1f, 0f, 0f)
        Matrix.rotateM(localMat, 0, -r.leanRoll * 0.56f, 0f, 0f, 1f)
        Matrix.translateM(localMat, 0, 0f, -1.48f, 0f)
        Matrix.multiplyMM(childMat, 0, torsoMat, 0, localMat, 0)
        drawPbrPart(env.enemyHeadMesh, childMat, vpMat, emissiveOverride = flashAdd)
        drawPbrPart(env.remoteCapMesh, childMat, vpMat, emissiveOverride = flashAdd)

        drawRemoteLeg(-0.105f, hipY, poseOut[2], poseOut[3], flashAdd)
        drawRemoteLeg(0.105f, hipY, poseOut[4], poseOut[5], flashAdd)

        val breathArm = sin(r.phaseOffset) * 1.2f
        val armAimPitch = -50f - torsoPitch * 0.75f - r.pitch * 0.65f - r.recoilKick * 8f + breathArm
        Matrix.setIdentityM(localMat, 0)
        Matrix.translateM(localMat, 0, -0.24f, 1.38f, 0.02f - r.recoilKick * 0.028f)
        Matrix.rotateM(localMat, 0, armAimPitch, 1f, 0f, 0f)
        Matrix.multiplyMM(childMat, 0, torsoMat, 0, localMat, 0)
        drawPbrPart(env.enemyArmLMesh, childMat, vpMat, emissiveOverride = flashAdd)

        Matrix.setIdentityM(localMat, 0)
        Matrix.translateM(localMat, 0, 0.24f, 1.38f, 0.02f - r.recoilKick * 0.028f)
        Matrix.rotateM(localMat, 0, armAimPitch, 1f, 0f, 0f)
        Matrix.multiplyMM(childMat, 0, torsoMat, 0, localMat, 0)
        drawPbrPart(env.enemyArmRMesh, childMat, vpMat, emissiveOverride = flashAdd)

        if (r.weapon != "KARAMBIT") {
            Matrix.setIdentityM(localMat, 0)
            Matrix.translateM(localMat, 0, 0.14f, 1.33f, 0.16f - r.recoilKick * 0.036f)
            Matrix.rotateM(localMat, 0, -torsoPitch * 0.78f - r.pitch * 0.65f - r.recoilKick * 7f + breathArm, 1f, 0f, 0f)
            Matrix.multiplyMM(childMat, 0, torsoMat, 0, localMat, 0)
            drawPbrPart(env.enemyRifleMesh, childMat, vpMat)
        }
    }

    private fun drawShadowMesh(mesh: Mesh, model: FloatArray) {
        Matrix.multiplyMM(mvpMat, 0, lightVPMat, 0, model, 0)
        GLES30.glUniformMatrix4fv(uShadowLightMVP, 1, false, mvpMat, 0)
        mesh.draw()
    }

    private fun drawShadowPart(part: MeshPart, model: FloatArray) {
        drawShadowMesh(part.mesh, model)
    }

    private fun drawPbrPart(part: MeshPart, model: FloatArray, vp: FloatArray, emissiveOverride: Float = -1f) {
        val m = part.material
        Matrix.multiplyMM(mvpMat, 0, vp, 0, model, 0)
        // Extract upper 3x3 for normal transform
        normalMat[0] = model[0]; normalMat[1] = model[1]; normalMat[2] = model[2]
        normalMat[3] = model[4]; normalMat[4] = model[5]; normalMat[5] = model[6]
        normalMat[6] = model[8]; normalMat[7] = model[9]; normalMat[8] = model[10]

        GLES30.glUniformMatrix4fv(uMVP, 1, false, mvpMat, 0)
        GLES30.glUniformMatrix4fv(uModel, 1, false, model, 0)
        GLES30.glUniformMatrix3fv(uNormalMat, 1, false, normalMat, 0)

        val em = if (emissiveOverride >= 0f) emissiveOverride else m.emissive
        if (cachedMat !== m) {
            cachedMat = m
            GLES30.glUniform2f(uUvScale, m.uvScaleX, m.uvScaleY)
            GLES30.glUniform1f(uBumpStrength, m.bumpStrength)
            GLES30.glUniform4f(uBaseColor, m.r, m.g, m.b, m.a)
            GLES30.glUniform1f(uMetallic, m.metallic)
            GLES30.glUniform1f(uRoughness, m.roughness)
            GLES30.glUniform3f(uEmissiveColor, m.emissiveR, m.emissiveG, m.emissiveB)
            val useTex = if (m.textureId != 0) 1 else 0
            if (useTex != cachedUseTex) {
                cachedUseTex = useTex
                GLES30.glUniform1i(uUseTex, useTex)
            }
            if (m.textureId != 0 && m.textureId != cachedTex0) {
                cachedTex0 = m.textureId
                GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, m.textureId)
            }
        }
        if (em != cachedEmissive) {
            cachedEmissive = em
            GLES30.glUniform1f(uEmissive, em)
        }
        part.mesh.draw()
    }

    private fun drawUnlit(mesh: Mesh, mvp: FloatArray, texId: Int, r: Float, g: Float, b: Float, a: Float) {
        GLES30.glUniformMatrix4fv(ulMVP, 1, false, mvp, 0)
        GLES30.glUniform4f(ulColor, r, g, b, a)
        if (texId != 0) {
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
            GLES30.glUniform1i(ulTex, 0)
            GLES30.glUniform1i(ulUseTex, 1)
        } else {
            GLES30.glUniform1i(ulUseTex, 0)
        }
        mesh.draw()
    }

    fun release() {
        if (shadowFbo[0] != 0) GLES30.glDeleteFramebuffers(1, shadowFbo, 0)
        if (shadowTex[0] != 0) GLES30.glDeleteTextures(1, shadowTex, 0)
        if (::pbrShader.isInitialized) pbrShader.release()
        if (::unlitShader.isInitialized) unlitShader.release()
        shadowShader?.release()
        if (::textures.isInitialized) textures.release()
        if (::env.isInitialized) env.release()
        if (::m4Rig.isInitialized) m4Rig.release()
        uspsRig?.release()
        karambitRig?.release()
    }
}
