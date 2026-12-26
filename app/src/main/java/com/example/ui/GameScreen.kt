package com.example.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Adjust
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.game.GameEngine
import com.example.game.GamePhase
import com.example.game.HudSnapshot
import com.example.game.TacticalSurfaceView
import com.example.game.WeaponType
import com.example.ui.theme.AmberGold
import com.example.ui.theme.BunkerSurface
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LaserGreen
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.SteelMuted
import com.example.ui.theme.ThreatCrimson
import com.example.ui.theme.TungstenWhite
import kotlin.math.roundToInt
import kotlin.math.sqrt

@Composable
fun GameScreen() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val engine = remember { GameEngine(context) }
    var surfaceView by remember { mutableStateOf<TacticalSurfaceView?>(null) }
    val hud by engine.hudState.collectAsStateWithLifecycle()

    val exportHtmlLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/html")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    context.assets.open("Black_Site_3D_M4.html").use { inp ->
                        inp.copyTo(out)
                    }
                }
            }.onSuccess {
                Toast.makeText(context, context.getString(R.string.msg_html_saved), Toast.LENGTH_LONG).show()
            }
        }
    }

    DisposableEffect(lifecycleOwner, surfaceView) {
        val sv = surfaceView
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> sv?.onResume()
                Lifecycle.Event.ON_PAUSE -> sv?.onPause()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            surfaceView?.cleanup()
            engine.release()
        }
    }

    BackHandler(enabled = hud.phase == GamePhase.PLAYING) {
        engine.togglePause()
    }

    Box(modifier = Modifier.fillMaxSize().background(ObsidianBg)) {
        // Full-bleed live 3D OpenGL ES 3.0 scene
        AndroidView(
            factory = { ctx ->
                TacticalSurfaceView(ctx, engine).also { surfaceView = it }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Cinematic spy vignette: darker edges when aiming down sights, cool cyan in Agent Focus!
        val vignetteAlpha = when {
            hud.isFocusActive -> 0.72f
            else -> 0.36f + hud.adsBlend * 0.44f
        }
        val vignetteRadius = if (hud.isFocusActive) 1050f else (1200f - hud.adsBlend * 320f)
        val vignetteEdgeColor = if (hud.isFocusActive) Color(0xFF0A1D29) else Color.Black
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color.Transparent, vignetteEdgeColor.copy(alpha = vignetteAlpha)),
                        radius = vignetteRadius
                    )
                )
        )

        // Active Gameplay HUD
        if (hud.phase == GamePhase.PLAYING) {
            GameplayHud(
                hud = hud,
                engine = engine,
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            )
        }

        // Title Overlay over live orbiting M4A1 bunker showcase
        AnimatedVisibility(
            visible = hud.phase == GamePhase.TITLE,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            TitleOverlay(
                bestScore = hud.bestScore,
                onDeploy = { engine.startGame() },
                onExportHtml = { exportHtmlLauncher.launch("Black_Site_3D_M4.html") }
            )
        }

        // Pause Overlay
        AnimatedVisibility(
            visible = hud.phase == GamePhase.PAUSED,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            PauseOverlay(
                hud = hud,
                onResume = { engine.togglePause() },
                onRestart = { engine.startGame() },
                onSensitivityChange = { engine.setSensitivityValue(it) },
                onExportHtml = { exportHtmlLauncher.launch("Black_Site_3D_M4.html") }
            )
        }
    }
}

@Composable
private fun TitleOverlay(bestScore: Int, onDeploy: () -> Unit, onExportHtml: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        ObsidianBg.copy(alpha = 0.88f),
                        ObsidianBg.copy(alpha = 0.36f),
                        Color.Transparent
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 32.dp, vertical = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .widthIn(max = 420.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Subtle amber tactical bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(28.dp)
                        .height(3.dp)
                        .background(AmberGold)
                )
                Text(
                    text = stringResource(R.string.mission_subtitle),
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberGold
                )
            }

            Text(
                text = stringResource(R.string.app_name).uppercase(),
                style = MaterialTheme.typography.displayLarge,
                color = TungstenWhite
            )

            if (bestScore > 0) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = BunkerSurface.copy(alpha = 0.82f),
                    modifier = Modifier.border(1.dp, SteelBorder, RoundedCornerShape(4.dp))
                ) {
                    Text(
                        text = "${stringResource(R.string.label_best)}  $bestScore",
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberGold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onDeploy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AmberGold,
                        contentColor = ObsidianBg
                    ),
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier
                        .height(54.dp)
                        .widthIn(min = 165.dp)
                        .testTag("play_button")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.action_deploy),
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 18.sp)
                    )
                }

                OutlinedButton(
                    onClick = onExportHtml,
                    shape = RoundedCornerShape(4.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, SteelBorder),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = BunkerSurface.copy(alpha = 0.85f),
                        contentColor = TungstenWhite
                    ),
                    modifier = Modifier
                        .height(54.dp)
                        .testTag("export_html_button")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, tint = AmberGold, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_export_html),
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp)
                    )
                }
            }
        }
    }
}

@Composable
private fun GameplayHud(
    hud: HudSnapshot,
    engine: GameEngine,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
        // Dynamic tactical crosshair + hitmarker centered on screen
        CrosshairOverlay(
            spread = hud.crosshairSpread,
            hitMarkerAlpha = hud.hitMarkerAlpha,
            hitMarkerCrit = hud.hitMarkerCrit,
            hideForHolo = hud.isAds && hud.weapon == WeaponType.M4A1,
            isFocus = hud.isFocusActive,
            modifier = Modifier.align(Alignment.Center)
        )

        // Kill-confirm / wave banner above center
        if (hud.killFeedAlpha > 0.05f && hud.killFeedText.isNotEmpty()) {
            Text(
                text = hud.killFeedText,
                style = MaterialTheme.typography.titleMedium,
                color = if (hud.killFeedText.startsWith("CRITICAL") || hud.killFeedText.startsWith("DETONATION")) AmberGold else TungstenWhite,
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = (-64).dp)
                    .background(ObsidianBg.copy(alpha = 0.55f * hud.killFeedAlpha), RoundedCornerShape(4.dp))
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }

        // Top minimal telemetry strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TelemetryChip(label = stringResource(R.string.label_score), value = hud.score.toString(), accent = AmberGold)
                TelemetryChip(label = stringResource(R.string.label_wave), value = hud.wave.toString())
                if (hud.streak >= 2) {
                    TelemetryChip(label = stringResource(R.string.label_combo), value = "x${hud.streak}", accent = LaserGreen)
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = ObsidianBg.copy(alpha = 0.65f),
                    modifier = Modifier.border(1.dp, SteelBorder.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                ) {
                    Text(
                        text = "${hud.fps} ${stringResource(R.string.label_fps)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hud.fps >= 45) LaserGreen else AmberGold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                IconButton(
                    onClick = { engine.toggleMute() },
                    modifier = Modifier
                        .background(ObsidianBg.copy(alpha = 0.6f), CircleShape)
                        .border(1.dp, SteelBorder, CircleShape)
                        .testTag("mute_button")
                ) {
                    Icon(
                        imageVector = if (hud.isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = stringResource(R.string.cd_mute),
                        tint = if (hud.isMuted) SteelMuted else TungstenWhite,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = { engine.togglePause() },
                    modifier = Modifier
                        .background(ObsidianBg.copy(alpha = 0.6f), CircleShape)
                        .border(1.dp, SteelBorder, CircleShape)
                        .testTag("pause_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Pause,
                        contentDescription = stringResource(R.string.cd_pause),
                        tint = TungstenWhite,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Left Virtual Movement Joystick
        VirtualJoystick(
            onMove = { x, y -> engine.setMoveInput(x, y) },
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 8.dp, bottom = 54.dp)
        )

        // Right Tactical Fire / ADS / Reload / Crouch Cluster
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 6.dp, bottom = 54.dp)
                .size(width = 178.dp, height = 166.dp)
        ) {
            // Primary FIRE Trigger Button (supports hold for full-auto!)
            val fireBorder = if (hud.weapon == WeaponType.M4A1 && !hud.m4Suppressed) AmberGold else LaserGreen
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(78.dp)
                    .clip(CircleShape)
                    .background(ObsidianBg.copy(alpha = 0.72f))
                    .border(2.5.dp, fireBorder.copy(alpha = 0.9f), CircleShape)
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            engine.setFiring(true)
                            waitForUpOrCancellation()
                            engine.setFiring(false)
                        }
                    }
                    .testTag("fire_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.CenterFocusStrong,
                    contentDescription = stringResource(R.string.cd_fire),
                    tint = fireBorder,
                    modifier = Modifier.size(34.dp)
                )
            }

            // ADS Scope Toggle Button
            TacticalRoundButton(
                active = hud.isAds,
                onClick = { engine.toggleAds() },
                contentDescription = stringResource(R.string.cd_ads),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 8.dp)
                    .testTag("ads_button")
            ) {
                Icon(
                    Icons.Filled.Adjust,
                    contentDescription = null,
                    tint = if (hud.isAds) ObsidianBg else TungstenWhite,
                    modifier = Modifier.size(24.dp)
                )
            }

            // RELOAD Button with live circular reload progress ring!
            val lowAmmo = hud.weapon != WeaponType.KARAMBIT && hud.ammoInMag <= (hud.maxMag * 0.25f)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(bottom = 14.dp)
            ) {
                TacticalRoundButton(
                    active = false,
                    highlight = lowAmmo,
                    onClick = { engine.triggerReload() },
                    contentDescription = stringResource(R.string.cd_reload),
                    modifier = Modifier.testTag("reload_button")
                ) {
                    Icon(
                        Icons.Filled.Refresh,
                        contentDescription = null,
                        tint = if (lowAmmo) AmberGold else TungstenWhite,
                        modifier = Modifier.size(22.dp)
                    )
                }
                if (hud.isReloading) {
                    CircularProgressIndicator(
                        progress = { hud.reloadProgress },
                        modifier = Modifier.size(54.dp),
                        color = AmberGold,
                        strokeWidth = 3.dp,
                        trackColor = SteelBorder
                    )
                }
            }

            // CROUCH Button
            TacticalRoundButton(
                active = hud.isCrouching,
                onClick = { engine.toggleCrouch() },
                contentDescription = stringResource(R.string.cd_crouch),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 18.dp, top = 20.dp)
                    .testTag("crouch_button")
            ) {
                Text(
                    text = "CR",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (hud.isCrouching) ObsidianBg else TungstenWhite
                )
            }
        }

        // Bottom Weapon Arsenal + Spy Actions + Ammo Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: Quick weapon switch chips (triggers rich switching animations!)
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WeaponPill("M4A1", hud.weapon == WeaponType.M4A1, "weapon_m4_button") {
                    engine.switchWeapon(WeaponType.M4A1)
                }
                WeaponPill("USP-S", hud.weapon == WeaponType.USPS, "weapon_usps_button") {
                    engine.switchWeapon(WeaponType.USPS)
                }
                WeaponPill("BLADE", hud.weapon == WeaponType.KARAMBIT, "weapon_blade_button") {
                    engine.switchWeapon(WeaponType.KARAMBIT)
                }
            }

            // Center: Suppressor toggle, Fire mode, Inspect, Agent Focus slow-mo!
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (hud.weapon == WeaponType.M4A1) {
                    CompactActionChip(
                        text = hud.fireMode.label,
                        active = false,
                        testTag = "fire_mode_button",
                        onClick = { engine.cycleFireMode() }
                    )
                    CompactActionChip(
                        text = if (hud.m4Suppressed) "SUPP ON" else "SUPP",
                        active = hud.m4Suppressed,
                        activeColor = LaserGreen,
                        testTag = "suppressor_button",
                        onClick = { engine.toggleSuppressor() }
                    )
                }
                IconButton(
                    onClick = { engine.triggerInspect() },
                    modifier = Modifier
                        .background(ObsidianBg.copy(alpha = 0.65f), RoundedCornerShape(4.dp))
                        .border(1.dp, SteelBorder, RoundedCornerShape(4.dp))
                        .testTag("inspect_button")
                ) {
                    Icon(
                        Icons.Filled.Visibility,
                        contentDescription = stringResource(R.string.cd_inspect),
                        tint = TungstenWhite,
                        modifier = Modifier.size(18.dp)
                    )
                }
                // Agent Focus (Slow-Mo Bullet Time) with live energy bar
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = if (hud.isFocusActive) AmberGold else ObsidianBg.copy(alpha = 0.68f),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(36.dp)
                        .border(1.dp, if (hud.isFocusActive) AmberGold else SteelBorder, RoundedCornerShape(4.dp))
                        .clickable { engine.toggleFocus() }
                        .testTag("focus_button")
                ) {
                    Column(
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(
                                Icons.Filled.SlowMotionVideo,
                                contentDescription = stringResource(R.string.cd_focus),
                                tint = if (hud.isFocusActive) ObsidianBg else AmberGold,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = stringResource(R.string.label_focus),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = if (hud.isFocusActive) ObsidianBg else TungstenWhite
                            )
                        }
                        Box(
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .width(46.dp)
                                .height(3.dp)
                                .background(if (hud.isFocusActive) ObsidianBg.copy(alpha = 0.3f) else SteelBorder)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(hud.focusEnergy.coerceIn(0f, 1f))
                                    .background(if (hud.isFocusActive) ObsidianBg else AmberGold)
                            )
                        }
                    }
                }
            }

            // Right: Crisp Monospace Ammo Counter
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = ObsidianBg.copy(alpha = 0.72f),
                modifier = Modifier.border(1.dp, SteelBorder, RoundedCornerShape(4.dp))
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    if (hud.weapon == WeaponType.KARAMBIT) {
                        Text(
                            text = "MELEE",
                            style = MaterialTheme.typography.titleMedium,
                            color = AmberGold
                        )
                    } else {
                        Text(
                            text = if (hud.isReloading) "RLD" else hud.ammoInMag.toString().padStart(2, '0'),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            color = if (hud.ammoInMag <= 5 && !hud.isReloading) ThreatCrimson else TungstenWhite
                        )
                        Text(
                            text = "/ ${hud.ammoReserve}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.sp,
                            color = SteelMuted,
                            modifier = Modifier.padding(bottom = 3.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryChip(label: String, value: String, accent: Color = TungstenWhite) {
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = ObsidianBg.copy(alpha = 0.65f),
        modifier = Modifier.border(1.dp, SteelBorder.copy(alpha = 0.8f), RoundedCornerShape(4.dp))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            Text(text = label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = SteelMuted)
            Text(text = value, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = accent)
        }
    }
}

@Composable
private fun WeaponPill(label: String, selected: Boolean, testTag: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = if (selected) AmberGold else ObsidianBg.copy(alpha = 0.68f),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(34.dp)
            .border(1.dp, if (selected) AmberGold else SteelBorder, RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (selected) ObsidianBg else TungstenWhite
            )
        }
    }
}

@Composable
private fun CompactActionChip(
    text: String,
    active: Boolean,
    activeColor: Color = AmberGold,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = if (active) activeColor else ObsidianBg.copy(alpha = 0.68f),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(34.dp)
            .border(1.dp, if (active) activeColor else SteelBorder, RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 9.dp)) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                color = if (active) ObsidianBg else TungstenWhite
            )
        }
    }
}

@Composable
private fun TacticalRoundButton(
    active: Boolean,
    highlight: Boolean = false,
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val bg = if (active) AmberGold else ObsidianBg.copy(alpha = 0.68f)
    val border = if (active || highlight) AmberGold else SteelBorder
    Surface(
        shape = CircleShape,
        color = bg,
        modifier = modifier
            .size(48.dp)
            .border(1.5.dp, border, CircleShape)
            .clickable(onClickLabel = contentDescription, onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}

@Composable
private fun CrosshairOverlay(
    spread: Float,
    hitMarkerAlpha: Float,
    hitMarkerCrit: Boolean,
    hideForHolo: Boolean,
    isFocus: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(120.dp)) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val color = if (isFocus) LaserGreen else TungstenWhite
        if (!hideForHolo) {
            val gap = (8.dp.toPx() + spread * 46.dp.toPx())
            val len = 9.dp.toPx()
            val sw = 1.8.dp.toPx()
            drawLine(color.copy(alpha = 0.88f), Offset(cx - gap - len, cy), Offset(cx - gap, cy), sw, StrokeCap.Round)
            drawLine(color.copy(alpha = 0.88f), Offset(cx + gap, cy), Offset(cx + gap + len, cy), sw, StrokeCap.Round)
            drawLine(color.copy(alpha = 0.88f), Offset(cx, cy - gap - len), Offset(cx, cy - gap), sw, StrokeCap.Round)
            drawLine(color.copy(alpha = 0.88f), Offset(cx, cy + gap), Offset(cx, cy + gap + len), sw, StrokeCap.Round)
            drawCircle(AmberGold, radius = 1.8.dp.toPx(), center = Offset(cx, cy))
        }
        // Crisp diagonal hit-marker X on target impact!
        if (hitMarkerAlpha > 0.02f) {
            val hColor = (if (hitMarkerCrit) ThreatCrimson else AmberGold).copy(alpha = hitMarkerAlpha)
            val d0 = 7.dp.toPx()
            val d1 = if (hitMarkerCrit) 19.dp.toPx() else 14.dp.toPx()
            val sw = if (hitMarkerCrit) 2.8.dp.toPx() else 2.2.dp.toPx()
            drawLine(hColor, Offset(cx - d1, cy - d1), Offset(cx - d0, cy - d0), sw, StrokeCap.Round)
            drawLine(hColor, Offset(cx + d1, cy - d1), Offset(cx + d0, cy - d0), sw, StrokeCap.Round)
            drawLine(hColor, Offset(cx - d1, cy + d1), Offset(cx - d0, cy + d0), sw, StrokeCap.Round)
            drawLine(hColor, Offset(cx + d1, cy + d1), Offset(cx + d0, cy + d0), sw, StrokeCap.Round)
        }
    }
}

@Composable
private fun VirtualJoystick(
    onMove: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val outerPx = with(LocalDensity.current) { 54.dp.toPx() }
    var thumbX by remember { mutableFloatStateOf(0f) }
    var thumbY by remember { mutableFloatStateOf(0f) }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(116.dp)
            .clip(CircleShape)
            .background(ObsidianBg.copy(alpha = 0.36f))
            .border(1.5.dp, SteelBorder.copy(alpha = 0.85f), CircleShape)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = {},
                    onDragEnd = {
                        thumbX = 0f; thumbY = 0f
                        onMove(0f, 0f)
                    },
                    onDragCancel = {
                        thumbX = 0f; thumbY = 0f
                        onMove(0f, 0f)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        var nx = thumbX + dragAmount.x
                        var ny = thumbY + dragAmount.y
                        val dist = sqrt(nx * nx + ny * ny)
                        if (dist > outerPx) {
                            nx = (nx / dist) * outerPx
                            ny = (ny / dist) * outerPx
                        }
                        thumbX = nx; thumbY = ny
                        onMove(nx / outerPx, -ny / outerPx) // forward is positive Y!
                    }
                )
            }
            .testTag("move_joystick")
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(thumbX.roundToInt(), thumbY.roundToInt()) }
                .size(44.dp)
                .clip(CircleShape)
                .background(AmberGold.copy(alpha = 0.32f))
                .border(2.dp, AmberGold.copy(alpha = 0.85f), CircleShape)
        )
    }
}

@Composable
private fun PauseOverlay(
    hud: HudSnapshot,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onSensitivityChange: (Float) -> Unit,
    onExportHtml: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg.copy(alpha = 0.78f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = BunkerSurface.copy(alpha = 0.96f),
            modifier = Modifier
                .widthIn(min = 320.dp, max = 420.dp)
                .border(1.dp, SteelBorder, RoundedCornerShape(8.dp))
                .padding(24.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "PAUSED",
                    style = MaterialTheme.typography.headlineMedium,
                    color = AmberGold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    StatBlock(stringResource(R.string.label_score), hud.score.toString())
                    StatBlock(stringResource(R.string.label_kills), hud.kills.toString())
                    StatBlock(stringResource(R.string.label_headshots), hud.headshots.toString())
                    StatBlock(stringResource(R.string.label_acc), "${hud.accuracyPercent}%")
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "SENSITIVITY  ${"%.1f".format(hud.sensitivity)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SteelMuted
                    )
                    Slider(
                        value = hud.sensitivity,
                        onValueChange = onSensitivityChange,
                        valueRange = 0.4f..2.2f,
                        colors = SliderDefaults.colors(thumbColor = AmberGold, activeTrackColor = AmberGold)
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = onRestart,
                        colors = ButtonDefaults.buttonColors(containerColor = SteelBorder, contentColor = TungstenWhite),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("restart_button")
                    ) {
                        Icon(Icons.Filled.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_restart), style = MaterialTheme.typography.labelLarge)
                    }
                    Button(
                        onClick = onResume,
                        colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = ObsidianBg),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("resume_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_resume), style = MaterialTheme.typography.labelLarge)
                    }
                }

                OutlinedButton(
                    onClick = onExportHtml,
                    shape = RoundedCornerShape(4.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, SteelBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TungstenWhite),
                    modifier = Modifier.fillMaxWidth().height(44.dp).testTag("pause_export_html_button")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, tint = AmberGold, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_export_html), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun StatBlock(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = TungstenWhite)
        Text(text = label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = SteelMuted)
    }
}
