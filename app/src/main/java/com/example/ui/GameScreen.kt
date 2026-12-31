package com.example.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.game.GameEngine
import com.example.game.GamePhase
import com.example.game.HudSnapshot
import com.example.game.TacticalSurfaceView
import com.example.game.WeaponType
import com.example.online.GoogleSignInButton
import com.example.online.OnlineRepository
import com.example.online.OnlineRoom
import com.example.online.OnlineViewModel
import com.example.online.RoomPlayer
import com.example.online.UiState
import com.example.online.attemptAutoSignIn
import com.example.online.signOut
import com.example.ui.theme.AmberGold
import com.example.ui.theme.BunkerSurface
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LaserGreen
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.SteelMuted
import com.example.ui.theme.ThreatCrimson
import com.example.ui.theme.TungstenWhite
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.math.sqrt

private val HudGlassBg = Color(0x9C12161C)
private val HudGlassBorder = Color(0x52C8D4E0)

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun GameScreen() {
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val engine = remember { GameEngine(context) }
    var surfaceView by remember { mutableStateOf<TacticalSurfaceView?>(null) }
    var isFullscreen by remember { mutableStateOf(true) }
    val hud by engine.hudState.collectAsStateWithLifecycle()

    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }
    var showOnlineLobby by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    val toggleFullscreen: () -> Unit = {
        val next = !isFullscreen
        isFullscreen = next
        context.findActivity()?.window?.let { win ->
            val ctrl = WindowCompat.getInsetsController(win, view)
            ctrl.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (next) ctrl.hide(WindowInsetsCompat.Type.systemBars())
            else ctrl.show(WindowInsetsCompat.Type.systemBars())
        }
    }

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

        // Subtle vignette (crimson edge flash on enemy hit, cyan in Agent Focus, dark on ADS)
        val vignetteAlpha = when {
            hud.damageFlash > 0.02f -> 0.22f + hud.damageFlash * 0.56f
            hud.isFocusActive -> 0.56f
            else -> 0.16f + hud.adsBlend * 0.44f
        }
        val vignetteRadius = if (hud.isFocusActive) 1050f else (1300f - hud.adsBlend * 380f)
        val vignetteEdgeColor = when {
            hud.damageFlash > 0.02f -> ThreatCrimson
            hud.isFocusActive -> Color(0xFF0A1D29)
            else -> Color.Black
        }
        val vignetteBrush = remember(vignetteEdgeColor, (vignetteAlpha * 40).toInt(), (vignetteRadius / 20).toInt()) {
            Brush.radialGradient(
                colors = listOf(Color.Transparent, vignetteEdgeColor.copy(alpha = vignetteAlpha)),
                radius = vignetteRadius
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(vignetteBrush)
        )

        // Active Gameplay HUD
        if (hud.phase == GamePhase.PLAYING) {
            GameplayHud(
                hud = hud,
                engine = engine,
                isFullscreen = isFullscreen,
                onToggleFullscreen = toggleFullscreen,
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            )
        }

        var activeOnlineVm by remember { mutableStateOf<OnlineViewModel?>(null) }
        val signedInUser = currentUser
        if (signedInUser != null && (showOnlineLobby || hud.isOnlineMatch)) {
            key(signedInUser.uid) {
                val onlineVm: OnlineViewModel = viewModel(
                    key = signedInUser.uid,
                    factory = viewModelFactory {
                        initializer {
                            OnlineViewModel(
                                repository = OnlineRepository(context.applicationContext),
                                userId = signedInUser.uid,
                                initialDisplayName = signedInUser.displayName ?: "OPERATOR"
                            )
                        }
                    }
                )
                activeOnlineVm = onlineVm
                val roomState by onlineVm.roomState.collectAsStateWithLifecycle()
                val playersState by onlineVm.playersState.collectAsStateWithLifecycle()
                LaunchedEffect(roomState, playersState) {
                    onlineVm.bindToEngine(engine)
                    val activeRoom = (roomState as? UiState.Success)?.data
                    if (activeRoom != null && activeRoom.status == "ACTIVE") {
                        showOnlineLobby = false
                    }
                }
            }
        } else {
            activeOnlineVm = null
        }

        // Title Overlay over sunlit furnished tactical house
        AnimatedVisibility(
            visible = hud.phase == GamePhase.TITLE && !showOnlineLobby,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            TitleOverlay(
                bestScore = hud.bestScore,
                isFullscreen = isFullscreen,
                onToggleFullscreen = toggleFullscreen,
                onDeploy = { engine.startGame() },
                onOpenOnline = { showOnlineLobby = true },
                onExportHtml = { exportHtmlLauncher.launch("Black_Site_3D_M4.html") }
            )
        }

        // Online Multiplayer Gate / Lobby Modal
        AnimatedVisibility(
            visible = showOnlineLobby,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            OnlineOverlay(
                user = signedInUser,
                onlineVm = activeOnlineVm,
                engine = engine,
                onClose = { showOnlineLobby = false }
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
                onRestart = {
                    if (hud.isOnlineMatch) activeOnlineVm?.leaveRoom(engine) else engine.startGame()
                },
                onLeaveOnline = if (hud.isOnlineMatch) {
                    {
                        activeOnlineVm?.leaveRoom(engine)
                        showOnlineLobby = false
                    }
                } else null,
                onSensitivityChange = { engine.setSensitivityValue(it) },
                onExportHtml = { exportHtmlLauncher.launch("Black_Site_3D_M4.html") }
            )
        }

        // Game Over / Redeploy Overlay
        AnimatedVisibility(
            visible = hud.phase == GamePhase.GAME_OVER,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            GameOverOverlay(
                hud = hud,
                onRedeploy = { engine.startGame() }
            )
        }
    }
}

@Composable
private fun TitleOverlay(
    bestScore: Int,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onDeploy: () -> Unit,
    onOpenOnline: () -> Unit,
    onExportHtml: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        ObsidianBg.copy(alpha = 0.78f),
                        ObsidianBg.copy(alpha = 0.28f),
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
                    shape = RoundedCornerShape(6.dp),
                    color = HudGlassBg,
                    modifier = Modifier.border(1.dp, HudGlassBorder, RoundedCornerShape(6.dp))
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

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onDeploy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AmberGold,
                        contentColor = ObsidianBg
                    ),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .height(52.dp)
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

                Button(
                    onClick = onOpenOnline,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF1D4ED8),
                        contentColor = TungstenWhite
                    ),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("online_button")
                ) {
                    Icon(Icons.Filled.Public, contentDescription = null, modifier = Modifier.size(19.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_online),
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp)
                    )
                }

                OutlinedButton(
                    onClick = onExportHtml,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, HudGlassBorder),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = HudGlassBg,
                        contentColor = TungstenWhite
                    ),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("export_html_button")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, tint = AmberGold, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_export_html),
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp)
                    )
                }

                IconButton(
                    onClick = onToggleFullscreen,
                    modifier = Modifier
                        .size(52.dp)
                        .background(HudGlassBg, RoundedCornerShape(6.dp))
                        .border(1.dp, HudGlassBorder, RoundedCornerShape(6.dp))
                        .testTag("title_fullscreen_button")
                ) {
                    Icon(
                        imageVector = if (isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                        contentDescription = stringResource(R.string.cd_fullscreen),
                        tint = TungstenWhite,
                        modifier = Modifier.size(22.dp)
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
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
        // Dynamic haloed white crosshair + amber dot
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
                    .offset(y = (-68).dp)
                    .background(HudGlassBg.copy(alpha = 0.85f * hud.killFeedAlpha), RoundedCornerShape(6.dp))
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }

        // Online Respawn Countdown banner
        if (hud.isOnlineMatch && hud.respawnTimer > 0f) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = ThreatCrimson.copy(alpha = 0.88f),
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = (-18).dp)
                    .border(1.dp, TungstenWhite.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
            ) {
                Text(
                    text = "RESPAWNING  ${"%.1f".format(hud.respawnTimer)}s",
                    style = MaterialTheme.typography.titleMedium,
                    color = TungstenWhite,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                )
            }
        }

        // Top glass telemetry bar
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
                val hpColor = when {
                    hud.playerHp <= 30 -> ThreatCrimson
                    hud.playerHp <= 60 -> AmberGold
                    else -> LaserGreen
                }
                TelemetryChip(label = stringResource(R.string.label_hp), value = "${hud.playerHp}", accent = hpColor)
                TelemetryChip(label = stringResource(R.string.label_score), value = hud.score.toString(), accent = AmberGold)
                if (hud.isOnlineMatch) {
                    TelemetryChip(label = "ROOM", value = hud.onlineRoomCode, accent = Color(0xFF60A5FA))
                    TelemetryChip(label = "OPS", value = "${hud.onlinePlayerCount}", accent = LaserGreen)
                } else {
                    TelemetryChip(label = stringResource(R.string.label_wave), value = hud.wave.toString())
                }
                if (hud.streak >= 2) {
                    TelemetryChip(label = stringResource(R.string.label_combo), value = "x${hud.streak}", accent = LaserGreen)
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = HudGlassBg,
                    modifier = Modifier.border(1.dp, HudGlassBorder, RoundedCornerShape(6.dp))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = hud.fps.toString(),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = if (hud.fps >= 45) LaserGreen else AmberGold
                        )
                        Text(
                            text = stringResource(R.string.label_fps),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = TungstenWhite.copy(alpha = 0.72f)
                        )
                    }
                }
                HudCircleIconButton(
                    onClick = onToggleFullscreen,
                    contentDescription = stringResource(R.string.cd_fullscreen),
                    testTag = "fullscreen_button"
                ) {
                    Icon(
                        imageVector = if (isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                        contentDescription = null,
                        tint = TungstenWhite,
                        modifier = Modifier.size(21.dp)
                    )
                }
                HudCircleIconButton(
                    onClick = { engine.toggleMute() },
                    contentDescription = stringResource(R.string.cd_mute),
                    testTag = "mute_button"
                ) {
                    Icon(
                        imageVector = if (hud.isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = null,
                        tint = if (hud.isMuted) SteelMuted else TungstenWhite,
                        modifier = Modifier.size(20.dp)
                    )
                }
                HudCircleIconButton(
                    onClick = { engine.togglePause() },
                    contentDescription = stringResource(R.string.cd_pause),
                    testTag = "pause_button"
                ) {
                    Icon(
                        imageVector = Icons.Filled.Pause,
                        contentDescription = null,
                        tint = TungstenWhite,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }

        // Left Virtual Movement Joystick (amber-gold glowing thumb knob)
        VirtualJoystick(
            onMove = { x, y -> engine.setMoveInput(x, y) },
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 6.dp, bottom = 58.dp)
        )

        // Right Action Cluster matching reference layout (CR, JMP, RLD, ADS, amber-ringed FIRE)
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 2.dp, bottom = 54.dp)
                .size(width = 212.dp, height = 226.dp)
        ) {
            // Primary FIRE trigger button (hold for full-auto!)
            val fireBorder = if (hud.weapon == WeaponType.M4A1 && !hud.m4Suppressed) AmberGold else LaserGreen
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(HudGlassBg)
                    .border(2.5.dp, fireBorder, CircleShape)
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            engine.setFiring(true)
                            val pointerId = down.id
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                    if (!change.pressed) {
                                        change.consume()
                                        break
                                    }
                                    val delta = change.position - change.previousPosition
                                    if (delta.x != 0f || delta.y != 0f) {
                                        engine.addLookDelta(delta.x, delta.y)
                                    }
                                    change.consume()
                                }
                            } finally {
                                engine.setFiring(false)
                            }
                        }
                    }
                    .testTag("fire_button")
            ) {
                Text(
                    text = "FIRE",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp,
                    letterSpacing = 1.sp,
                    color = fireBorder
                )
            }

            // JMP button (far right top above ADS)
            TacticalRoundButton(
                active = !hud.isGrounded,
                onClick = { engine.triggerJump() },
                onLookDrag = { dx, dy -> engine.addLookDelta(dx, dy) },
                contentDescription = stringResource(R.string.cd_jump),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 4.dp, end = 6.dp)
                    .testTag("jump_button")
            ) {
                Text(
                    text = stringResource(R.string.label_jump),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = if (!hud.isGrounded) ObsidianBg else TungstenWhite
                )
            }

            // ADS button (far right between JMP and FIRE)
            TacticalRoundButton(
                active = hud.isAds,
                onClick = { engine.toggleAds() },
                onLookDrag = { dx, dy -> engine.addLookDelta(dx, dy) },
                contentDescription = stringResource(R.string.cd_ads),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 68.dp, end = 2.dp)
                    .testTag("ads_button")
            ) {
                Text(
                    text = "ADS",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = if (hud.isAds) ObsidianBg else TungstenWhite
                )
            }

            // RLD button (left of FIRE with circular reload ring)
            val lowAmmo = hud.weapon != WeaponType.KARAMBIT && hud.ammoInMag <= (hud.maxMag * 0.25f)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 42.dp, bottom = 8.dp)
            ) {
                TacticalRoundButton(
                    active = false,
                    highlight = lowAmmo,
                    onClick = { engine.triggerReload() },
                    onLookDrag = { dx, dy -> engine.addLookDelta(dx, dy) },
                    contentDescription = stringResource(R.string.cd_reload),
                    modifier = Modifier.testTag("reload_button")
                ) {
                    Text(
                        text = "RLD",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = if (lowAmmo) AmberGold else TungstenWhite
                    )
                }
                if (hud.isReloading) {
                    CircularProgressIndicator(
                        progress = { hud.reloadProgress },
                        modifier = Modifier.size(56.dp),
                        color = AmberGold,
                        strokeWidth = 3.dp,
                        trackColor = HudGlassBorder
                    )
                }
            }

            // CR button (mid-left-upper above RLD)
            TacticalRoundButton(
                active = hud.isCrouching,
                onClick = { engine.toggleCrouch() },
                onLookDrag = { dx, dy -> engine.addLookDelta(dx, dy) },
                contentDescription = stringResource(R.string.cd_crouch),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 24.dp, top = 54.dp)
                    .testTag("crouch_button")
            ) {
                Text(
                    text = "CR",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = if (hud.isCrouching) ObsidianBg else TungstenWhite
                )
            }
        }

        // Bottom bar: Weapon pills | Tactical actions | Clean ammo counter
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: weapon selector pills
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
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

            // Center: AUTO | SUPP | INSP | FOCUS
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                        text = stringResource(R.string.label_supp),
                        active = hud.m4Suppressed,
                        activeColor = LaserGreen,
                        testTag = "suppressor_button",
                        onClick = { engine.toggleSuppressor() }
                    )
                }
                CompactActionChip(
                    text = stringResource(R.string.label_insp),
                    active = false,
                    testTag = "inspect_button",
                    onClick = { engine.triggerInspect() }
                )
                // Agent Focus pill with amber bottom energy bar
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (hud.isFocusActive) AmberGold.copy(alpha = 0.28f) else HudGlassBg,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(38.dp)
                        .border(1.dp, if (hud.isFocusActive) AmberGold else HudGlassBorder, RoundedCornerShape(6.dp))
                        .clickable(onClickLabel = stringResource(R.string.cd_focus)) { engine.toggleFocus() }
                        .testTag("focus_button")
                ) {
                    Column(
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.label_focus),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp),
                            color = if (hud.isFocusActive) AmberGold else TungstenWhite
                        )
                        Box(
                            modifier = Modifier
                                .padding(top = 3.dp)
                                .width(50.dp)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color.White.copy(alpha = 0.24f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(hud.focusEnergy.coerceIn(0f, 1f))
                                    .background(AmberGold)
                            )
                        }
                    }
                }
            }

            // Right: clean glass ammo readout
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = HudGlassBg,
                modifier = Modifier.border(1.dp, HudGlassBorder.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                ) {
                    if (hud.weapon == WeaponType.KARAMBIT) {
                        Text(
                            text = "MELEE",
                            style = MaterialTheme.typography.titleMedium,
                            color = AmberGold
                        )
                    } else {
                        Text(
                            text = if (hud.isReloading) "RLD" else hud.ammoInMag.toString(),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 24.sp,
                            color = if (hud.ammoInMag <= 5 && !hud.isReloading) ThreatCrimson else TungstenWhite
                        )
                        Text(
                            text = "/ ${hud.ammoReserve}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 13.sp,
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
private fun HudCircleIconButton(
    onClick: () -> Unit,
    contentDescription: String,
    testTag: String,
    content: @Composable () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .background(HudGlassBg, CircleShape)
            .border(1.dp, HudGlassBorder, CircleShape)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}

@Composable
private fun TelemetryChip(label: String, value: String, accent: Color = TungstenWhite) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = HudGlassBg,
        modifier = Modifier.border(1.dp, HudGlassBorder, RoundedCornerShape(6.dp))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = TungstenWhite.copy(alpha = 0.72f)
            )
            Text(
                text = value,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = accent
            )
        }
    }
}

@Composable
private fun WeaponPill(label: String, selected: Boolean, testTag: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (selected) AmberGold else HudGlassBg,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(38.dp)
            .border(1.dp, if (selected) AmberGold else HudGlassBorder, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp),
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
        shape = RoundedCornerShape(6.dp),
        color = if (active) activeColor.copy(alpha = 0.24f) else HudGlassBg,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(38.dp)
            .border(1.dp, if (active) activeColor else HudGlassBorder, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp),
                color = if (active) activeColor else TungstenWhite
            )
        }
    }
}

@Composable
private fun TacticalRoundButton(
    active: Boolean,
    highlight: Boolean = false,
    onClick: () -> Unit,
    onLookDrag: (Float, Float) -> Unit = { _, _ -> },
    contentDescription: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val bg = if (active) AmberGold else HudGlassBg
    val border = if (active || highlight) AmberGold else HudGlassBorder
    val slopPx = with(LocalDensity.current) { 12.dp.toPx() }
    Surface(
        shape = CircleShape,
        color = bg,
        modifier = modifier
            .size(50.dp)
            .border(1.5.dp, border, CircleShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val pointerId = down.id
                    var totalMoved = 0f
                    var canceled = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        val delta = change.position - change.previousPosition
                        if (delta.x != 0f || delta.y != 0f) {
                            totalMoved += sqrt(delta.x * delta.x + delta.y * delta.y)
                            onLookDrag(delta.x, delta.y)
                        }
                        change.consume()
                    }
                    if (!canceled && totalMoved < slopPx) {
                        onClick()
                    }
                }
            }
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
            val len = 10.dp.toPx()
            val sw = 2.dp.toPx()
            val halo = Color.Black.copy(alpha = 0.65f)
            val haloW = 4.dp.toPx()
            // Dark shadow halo so white reticle pops against daylight walls
            drawLine(halo, Offset(cx - gap - len, cy), Offset(cx - gap, cy), haloW, StrokeCap.Round)
            drawLine(halo, Offset(cx + gap, cy), Offset(cx + gap + len, cy), haloW, StrokeCap.Round)
            drawLine(halo, Offset(cx, cy - gap - len), Offset(cx, cy - gap), haloW, StrokeCap.Round)
            drawLine(halo, Offset(cx, cy + gap), Offset(cx, cy + gap + len), haloW, StrokeCap.Round)

            drawLine(color.copy(alpha = 0.94f), Offset(cx - gap - len, cy), Offset(cx - gap, cy), sw, StrokeCap.Round)
            drawLine(color.copy(alpha = 0.94f), Offset(cx + gap, cy), Offset(cx + gap + len, cy), sw, StrokeCap.Round)
            drawLine(color.copy(alpha = 0.94f), Offset(cx, cy - gap - len), Offset(cx, cy - gap), sw, StrokeCap.Round)
            drawLine(color.copy(alpha = 0.94f), Offset(cx, cy + gap), Offset(cx, cy + gap + len), sw, StrokeCap.Round)
            drawCircle(AmberGold, radius = 2.dp.toPx(), center = Offset(cx, cy))
        }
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
            .size(118.dp)
            .clip(CircleShape)
            .background(Color(0x52181E24))
            .border(1.5.dp, Color(0x6BDCE4EC), CircleShape)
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
                        onMove(nx / outerPx, -ny / outerPx)
                    }
                )
            }
            .testTag("move_joystick")
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(thumbX.roundToInt(), thumbY.roundToInt()) }
                .size(46.dp)
                .clip(CircleShape)
                .background(AmberGold.copy(alpha = 0.44f))
                .border(2.5.dp, AmberGold.copy(alpha = 0.96f), CircleShape)
        )
    }
}

@Composable
private fun PauseOverlay(
    hud: HudSnapshot,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onLeaveOnline: (() -> Unit)?,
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
                    if (onLeaveOnline != null) {
                        Button(
                            onClick = onLeaveOnline,
                            colors = ButtonDefaults.buttonColors(containerColor = ThreatCrimson, contentColor = TungstenWhite),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("leave_online_button")
                        ) {
                            Text(stringResource(R.string.action_leave_room), style = MaterialTheme.typography.labelLarge)
                        }
                    } else {
                        Button(
                            onClick = onRestart,
                            colors = ButtonDefaults.buttonColors(containerColor = SteelBorder, contentColor = TungstenWhite),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("restart_button")
                        ) {
                            Icon(Icons.Filled.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_restart), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    Button(
                        onClick = onResume,
                        colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = ObsidianBg),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("resume_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_resume), style = MaterialTheme.typography.labelLarge)
                    }
                }

                OutlinedButton(
                    onClick = onExportHtml,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, SteelBorder),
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
private fun OnlineOverlay(
    user: FirebaseUser?,
    onlineVm: OnlineViewModel?,
    engine: GameEngine,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var authError by remember { mutableStateOf<String?>(null) }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg.copy(alpha = 0.84f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = BunkerSurface.copy(alpha = 0.97f),
            modifier = Modifier
                .widthIn(min = 320.dp, max = 520.dp)
                .border(1.dp, SteelBorder, RoundedCornerShape(10.dp))
                .padding(20.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Groups, contentDescription = null, tint = AmberGold, modifier = Modifier.size(22.dp))
                        Text(
                            text = stringResource(R.string.label_online_lobby),
                            style = MaterialTheme.typography.titleMedium,
                            color = AmberGold
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("close_online_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = TungstenWhite)
                    }
                }

                if (user == null) {
                    LaunchedEffect(Unit) {
                        attemptAutoSignIn(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = { authError = null },
                            onUnauthenticated = {},
                            scope = scope
                        )
                    }
                    Text(
                        text = "Sign in with Google to host or join multiplayer rooms and sync operator telemetry.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TungstenWhite.copy(alpha = 0.86f)
                    )
                    if (!authError.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = ThreatCrimson.copy(alpha = 0.22f),
                            modifier = Modifier.fillMaxWidth().border(1.dp, ThreatCrimson, RoundedCornerShape(6.dp))
                        ) {
                            Text(
                                text = authError ?: "",
                                style = MaterialTheme.typography.labelSmall,
                                color = TungstenWhite,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    GoogleSignInButton(
                        onAuthSuccess = { authError = null },
                        onAuthError = { authError = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else if (onlineVm != null) {
                    val callsign by onlineVm.callsign.collectAsStateWithLifecycle()
                    val selectedMode by onlineVm.selectedMode.collectAsStateWithLifecycle()
                    val roomState by onlineVm.roomState.collectAsStateWithLifecycle()
                    val playersState by onlineVm.playersState.collectAsStateWithLifecycle()
                    val actionMsg by onlineVm.actionMessage.collectAsStateWithLifecycle()
                    val isBusy by onlineVm.isBusy.collectAsStateWithLifecycle()

                    var joinCodeInput by remember { mutableStateOf("") }
                    val room = (roomState as? UiState.Success)?.data
                    val players = (playersState as? UiState.Success)?.data ?: emptyList()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "SIGNED IN: ${user.email ?: user.displayName ?: "OPERATOR"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = LaserGreen
                        )
                        OutlinedButton(
                            onClick = {
                                signOut(
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onSignOutComplete = { onlineVm.leaveRoom(engine) }
                                )
                            },
                            border = BorderStroke(1.dp, SteelBorder),
                            modifier = Modifier.height(36.dp).testTag("sign_out_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(14.dp), tint = TungstenWhite)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.action_sign_out), style = MaterialTheme.typography.labelSmall, color = TungstenWhite)
                        }
                    }

                    if (!actionMsg.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = ThreatCrimson.copy(alpha = 0.22f),
                            modifier = Modifier.fillMaxWidth().border(1.dp, ThreatCrimson, RoundedCornerShape(6.dp))
                        ) {
                            Text(
                                text = actionMsg ?: "",
                                style = MaterialTheme.typography.labelSmall,
                                color = TungstenWhite,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    if (room == null) {
                        OutlinedTextField(
                            value = callsign,
                            onValueChange = { onlineVm.setCallsign(it) },
                            label = { Text(stringResource(R.string.label_callsign)) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = AmberGold,
                                unfocusedBorderColor = SteelBorder,
                                focusedTextColor = TungstenWhite,
                                unfocusedTextColor = TungstenWhite,
                                focusedLabelColor = AmberGold,
                                unfocusedLabelColor = SteelMuted
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("callsign_input")
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = { onlineVm.selectMode("PVP") },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (selectedMode == "PVP") AmberGold else HudGlassBg,
                                    contentColor = if (selectedMode == "PVP") ObsidianBg else TungstenWhite
                                ),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.weight(1f).height(44.dp).testTag("mode_pvp_button")
                            ) {
                                Text(stringResource(R.string.mode_pvp), style = MaterialTheme.typography.labelSmall)
                            }
                            Button(
                                onClick = { onlineVm.selectMode("COOP") },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (selectedMode == "COOP") AmberGold else HudGlassBg,
                                    contentColor = if (selectedMode == "COOP") ObsidianBg else TungstenWhite
                                ),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.weight(1f).height(44.dp).testTag("mode_coop_button")
                            ) {
                                Text(stringResource(R.string.mode_coop), style = MaterialTheme.typography.labelSmall)
                            }
                        }

                        Button(
                            onClick = { onlineVm.createRoom() },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = ObsidianBg),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("create_room_button")
                        ) {
                            Text(stringResource(R.string.action_create_room), style = MaterialTheme.typography.labelLarge)
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = joinCodeInput,
                                onValueChange = { joinCodeInput = it.uppercase().take(6) },
                                label = { Text(stringResource(R.string.label_room_code)) },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = AmberGold,
                                    unfocusedBorderColor = SteelBorder,
                                    focusedTextColor = TungstenWhite,
                                    unfocusedTextColor = TungstenWhite,
                                    focusedLabelColor = AmberGold,
                                    unfocusedLabelColor = SteelMuted
                                ),
                                modifier = Modifier.weight(1f).testTag("room_code_input")
                            )
                            Button(
                                onClick = { onlineVm.joinRoom(joinCodeInput) },
                                enabled = !isBusy && joinCodeInput.length >= 4,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D4ED8), contentColor = TungstenWhite),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.height(52.dp).testTag("join_room_button")
                            ) {
                                Text(stringResource(R.string.action_join_room), style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = HudGlassBg,
                            modifier = Modifier.fillMaxWidth().border(1.dp, AmberGold.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(stringResource(R.string.label_room_code), style = MaterialTheme.typography.labelSmall, color = SteelMuted)
                                    Text(
                                        text = room.code,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 24.sp,
                                        color = AmberGold
                                    )
                                }
                                Text(
                                    text = "${room.mode} • ${players.size.coerceAtLeast(1)}/6 OPS",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = LaserGreen
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            players.forEach { p ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color(0x33FFFFFF), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = p.callsign + if (p.playerUid == room.hostUid) " [HOST]" else "",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = TungstenWhite
                                    )
                                    Text(
                                        text = "READY",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LaserGreen
                                    )
                                }
                            }
                        }

                        if (room.hostUid == onlineVm.userId) {
                            Button(
                                onClick = { onlineVm.startMatch() },
                                enabled = !isBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = ObsidianBg),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("start_match_button")
                            ) {
                                Text(stringResource(R.string.action_start_match), style = MaterialTheme.typography.labelLarge)
                            }
                        } else {
                            Text(
                                text = "Waiting for room host to deploy match...",
                                style = MaterialTheme.typography.labelSmall,
                                color = SteelMuted
                            )
                        }

                        OutlinedButton(
                            onClick = { onlineVm.leaveRoom(engine) },
                            border = BorderStroke(1.dp, ThreatCrimson),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.fillMaxWidth().height(44.dp).testTag("lobby_leave_room_button")
                        ) {
                            Text(stringResource(R.string.action_leave_room), style = MaterialTheme.typography.labelSmall, color = ThreatCrimson)
                        }
                    }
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

@Composable
private fun GameOverOverlay(
    hud: HudSnapshot,
    onRedeploy: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg.copy(alpha = 0.82f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = BunkerSurface.copy(alpha = 0.96f),
            modifier = Modifier
                .widthIn(min = 320.dp, max = 420.dp)
                .border(1.dp, ThreatCrimson.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                .padding(24.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.label_downed),
                    style = MaterialTheme.typography.headlineMedium,
                    color = ThreatCrimson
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
                Button(
                    onClick = onRedeploy,
                    colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = ObsidianBg),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("redeploy_button")
                ) {
                    Icon(Icons.Filled.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_redeploy), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
