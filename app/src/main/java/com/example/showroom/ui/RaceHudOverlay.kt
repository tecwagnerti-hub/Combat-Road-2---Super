package com.example.showroom.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Garage
import androidx.compose.material.icons.filled.KeyboardDoubleArrowDown
import androidx.compose.material.icons.filled.KeyboardDoubleArrowUp
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import android.os.SystemClock
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.showroom.engine.model.SteeringControlMode
import com.example.showroom.engine.race.LeaderboardEntry
import com.example.showroom.engine.race.MinimapCarDot
import com.example.showroom.engine.race.RaceHudSnapshot
import com.example.showroom.engine.race.RaceRenderer
import com.example.ui.theme.AsphaltObsidian
import com.example.ui.theme.CarbonPanelGlass
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.RaceAmber
import com.example.ui.theme.RaceOrange
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.TelemetrySubtle
import com.example.ui.theme.TelemetryWhite
import com.example.ui.theme.TrackGreen
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private fun formatRaceTimeCompact(ms: Long): String {
    val totalSec = ms / 1000L
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    val tenths = (ms % 1000L) / 100L
    return String.format(Locale.US, "%02d:%02d.%d", mins, secs, tenths)
}

private fun formatLapTime(ms: Long): String {
    val totalSec = ms / 1000L
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    val hundredths = (ms % 1000L) / 10L
    return String.format(Locale.US, "%d:%02d.%02d", mins, secs, hundredths)
}

private val HudStrokeShadow = Shadow(
    color = Color(0xEE000000),
    offset = Offset(1.5f, 2f),
    blurRadius = 3f
)

private val RankBadgePalette = listOf(
    Color(0xFF3B82F6), // 1 - Blue
    Color(0xFF38BDF8), // 2 - Light Blue
    Color(0xFF60A5FA), // 3 - Azure
    Color(0xFFEC4899), // 4 - Rose/Red
    Color(0xFFC026D3), // 5 - Magenta
    Color(0xFFA855F7)  // 6 - Violet
)

@Composable
fun RaceHudOverlay(
    hud: RaceHudSnapshot,
    isPaused: Boolean,
    onSteerLeftChanged: (Boolean) -> Unit,
    onSteerRightChanged: (Boolean) -> Unit,
    onBrakeChanged: (Boolean) -> Unit,
    onGasChanged: (Boolean) -> Unit = {},
    onDriftChanged: (Boolean) -> Unit = {},
    onToggleAutoThrottle: () -> Unit,
    onNitroTap: () -> Unit,
    onSwitchCamera: () -> Unit,
    onTogglePause: () -> Unit,
    onRestart: () -> Unit,
    onReturnGarage: () -> Unit,
    onSelectBagSlot: (Int) -> Unit = {},
    onCycleBagSlot: (Int) -> Unit = {},
    onFirePowerUp: (Boolean) -> Unit = {},
    onDiscardPowerUp: () -> Unit = {},
    onAnalogSteerChanged: (Float) -> Unit = {},
    onNitroHeldChanged: ((Boolean) -> Unit)? = null,
    onOpenOptions: () -> Unit = {},
    motionBlurEnabled: Boolean = true,
    motionBlurStrength: Float = 0.75f,
    rearViewMirrorEnabled: Boolean = true,
    steeringMode: SteeringControlMode = SteeringControlMode.JOYSTICK,
    showFpsCounter: Boolean = false,
    fpsValue: Int = 60,
    pauseFocusedIndex: Int = 0, // 0=resume, 1=options, 2=restart, 3=garage
    finishFocusedIndex: Int = 0, // 0=restart, 1=garage
    modifier: Modifier = Modifier
) {
    val animNitro by animateFloatAsState(
        targetValue = hud.nitroNormalized.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = 280f, dampingRatio = 0.85f),
        label = "nitro_fill"
    )
    val nitroReady = hud.nitroNormalized >= 0.16f

    // Crisp HUD micro-shake synced from collisionShake telemetry
    val shakeAmp = hud.collisionShake.coerceIn(0f, 1f)
    val shakePhase = (hud.currentLapTimeMs % 1000L) * 0.08f
    val shakeX = if (shakeAmp > 0.04f) sin(shakePhase * 3.1f) * shakeAmp * 14f else 0f
    val shakeY = if (shakeAmp > 0.04f) sin(shakePhase * 4.7f + 1.2f) * shakeAmp * 10f else 0f
    val shakeRot = if (shakeAmp > 0.08f) sin(shakePhase * 2.3f) * shakeAmp * 0.85f else 0f

    var bagSizePx by remember { mutableStateOf(IntSize.Zero) }
    val density = LocalDensity.current

    DisposableEffect(steeringMode) {
        onDispose {
            onAnalogSteerChanged(0f)
            onSteerLeftChanged(false)
            onSteerRightChanged(false)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                translationX = shakeX
                translationY = shakeY
                rotationZ = shakeRot
            }
    ) {
        val screenWpx = with(density) { maxWidth.toPx() }
        val screenHpx = with(density) { maxHeight.toPx() }
        val mirrorLeftPx = screenWpx * RaceRenderer.MIRROR_LEFT_FRAC
        val mirrorTopPx = screenHpx * RaceRenderer.MIRROR_TOP_FRAC
        val mirrorWidthPx = screenWpx * RaceRenderer.MIRROR_WIDTH_FRAC
        val mirrorHeightPx = screenHpx * RaceRenderer.MIRROR_HEIGHT_FRAC
        val mirrorBottomDp = with(density) { (mirrorTopPx + mirrorHeightPx).toDp() }

        // 1. Peripheral speed vignette + road-edge motion streaks (respects graphics settings)
        if (motionBlurEnabled && motionBlurStrength > 0.05f) {
            SpeedMotionBlurOverlay(
                speedKmh = (hud.speedKmh * motionBlurStrength).roundToInt(),
                nitroActive = hud.nitroActive,
                modifier = Modifier.fillMaxSize()
            )
        }

        // 1b. Impact flash vignette on hard collision / explosion
        if (hud.damageFlash > 0.04f) {
            val fAlpha = (hud.damageFlash * 0.48f).coerceIn(0f, 0.48f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Transparent,
                                0.45f to CrimsonAlert.copy(alpha = fAlpha * 0.28f),
                                1.0f to RaceOrange.copy(alpha = fAlpha)
                            )
                        )
                    )
            )
        }

        // 1c. Pulsing crimson rear-threat arc (incoming Energy Bolt alert)
        if (hud.isCombatMode && hud.incomingBoltWarning && !hud.isCrashing) {
            RearThreatArc(modifier = Modifier.fillMaxSize())
        }

        // 1d. Full-screen multi-touch steering + combat-swipe layer (active when user selects TOUCH_SIDES)
        if (!isPaused && !hud.isFinished && !hud.isCrashing && steeringMode == SteeringControlMode.TOUCH_SIDES) {
            SteeringTouchLayer(
                isCombatMode = hud.isCombatMode,
                onSteerLeftChanged = onSteerLeftChanged,
                onSteerRightChanged = onSteerRightChanged,
                onBrakeChanged = onBrakeChanged,
                onDriftChanged = onDriftChanged,
                onCycleBagSlot = onCycleBagSlot,
                onFirePowerUp = onFirePowerUp,
                modifier = Modifier.fillMaxSize()
            )
        }

        // 2. TOP-LEFT: FPS + Curved Arc Tachometer wrapping Speed, KM/H, and Skewed Gear Box
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(start = 10.dp, top = 6.dp)
                .size(width = 216.dp, height = 132.dp)
        ) {
            if (showFpsCounter) {
                Text(
                    text = "$fpsValue FPS",
                    fontFamily = JetBrainsMonoFont,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (fpsValue >= 50) TrackGreen else if (fpsValue >= 30) RaceAmber else Color(0xFFFF5555),
                    style = MaterialTheme.typography.labelSmall.copy(shadow = HudStrokeShadow),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 4.dp, top = 2.dp)
                        .testTag("hud_fps_counter")
                )
            }

            CurvedArcTachometer(
                rpmNormalized = hud.rpmNormalized,
                nitroActive = hud.nitroActive,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 4.dp)
                    .size(width = 166.dp, height = 118.dp)
            )

            // Speed readout right-aligned inside the curved arc so digits grow right-to-left without shifting,
            // tucked slightly lower & clearer of the RPM ticks with a compact skewed Gear box
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 24.dp, top = 26.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier.width(96.dp)
                ) {
                    Text(
                        text = "${hud.speedKmh}",
                        fontFamily = JetBrainsMonoFont,
                        fontSize = 38.sp,
                        lineHeight = 34.sp,
                        fontWeight = FontWeight.Black,
                        fontStyle = FontStyle.Italic,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        softWrap = false,
                        color = Color.White,
                        style = MaterialTheme.typography.displayLarge.copy(
                            shadow = HudStrokeShadow,
                            fontFeatureSettings = "tnum"
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "KM/H",
                        textAlign = TextAlign.End,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontStyle = FontStyle.Italic,
                            letterSpacing = 0.8.sp,
                            shadow = HudStrokeShadow
                        ),
                        color = Color.White.copy(alpha = 0.94f),
                        modifier = Modifier.padding(end = 2.dp)
                    )
                }

                SkewedGearBox(
                    gear = hud.gear,
                    nitroActive = hud.nitroActive,
                    modifier = Modifier
                        .padding(bottom = 10.dp)
                        .size(width = 30.dp, height = 34.dp)
                )
            }
        }

        // 3. TOP-CENTER: Flanking Circular Pause & Camera Buttons + Trapezoid Mirror + 5-Segment INTEGRITY Bar
        if (!hud.isCrashing && !hud.isFinished) {
            val mirrorLeftDp = with(density) { mirrorLeftPx.toDp() }
            val mirrorTopDp = with(density) { mirrorTopPx.toDp() }
            val mirrorWidthDp = with(density) { mirrorWidthPx.toDp() }
            val mirrorHeightDp = with(density) { mirrorHeightPx.toDp() }

            // Flanking Pause circle button (left of mirror)
            IconButton(
                onClick = onTogglePause,
                modifier = Modifier
                    .offset(x = mirrorLeftDp - 66.dp, y = mirrorTopDp + (mirrorHeightDp * 0.14f))
                    .size(54.dp)
                    .testTag("race_pause_button")
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color(0x5520242A))
                        .border(1.dp, Color.White.copy(alpha = 0.42f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Pause,
                        contentDescription = stringResource(R.string.cd_pause_race),
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            // Center Trapezoid Mirror Frame (around stencil-masked live 3D GL rear view!)
            if (rearViewMirrorEnabled) {
                TrapezoidMirrorFrame(
                    health = hud.playerHealth,
                    repairAuraActive = hud.repairAuraActive,
                    showIntegrityBar = true,
                    modifier = Modifier
                        .offset(x = mirrorLeftDp, y = mirrorTopDp)
                        .width(mirrorWidthDp),
                    mirrorWidthDp = mirrorWidthDp,
                    mirrorHeightDp = mirrorHeightDp
                )
            }

            // Camera circle button tucked cleanly between mirror right edge and top-right position readout
            val camBtnSize = 48.dp
            val mirrorRightDp = mirrorLeftDp + mirrorWidthDp
            val rightClusterStartDp = maxWidth - 196.dp
            val camGapCenterX = ((mirrorRightDp + rightClusterStartDp) * 0.5f - camBtnSize * 0.5f)
                .coerceIn(mirrorRightDp + 8.dp, (maxWidth - 178.dp).coerceAtLeast(mirrorRightDp + 8.dp))
            IconButton(
                onClick = onSwitchCamera,
                modifier = Modifier
                    .offset(x = camGapCenterX, y = mirrorTopDp + (mirrorHeightDp * 0.08f))
                    .size(48.dp)
                    .testTag("race_camera_button")
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(0x6620242A))
                        .border(1.2.dp, Color.White.copy(alpha = 0.50f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Videocam,
                        contentDescription = stringResource(R.string.cd_switch_camera),
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // 3b. Center status alerts / starting lights neatly below the INTEGRITY bar
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = mirrorBottomDp + 38.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (!hud.isRaceStarted) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xEE181C24), Color(0xEE0D1015))
                            )
                        )
                        .border(1.5.dp, Color(0xCC94A3B8), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (idx in 1..5) {
                        val lit = idx <= hud.countdownLights
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(
                                    if (lit) {
                                        Brush.radialGradient(
                                            colors = listOf(
                                                Color(0xFFFF7A66),
                                                Color(0xFFFF2D20),
                                                Color(0xFF991B1B)
                                            )
                                        )
                                    } else {
                                        Brush.radialGradient(
                                            colors = listOf(
                                                Color(0xFF232830),
                                                Color(0xFF14181E)
                                            )
                                        )
                                    }
                                )
                                .border(
                                    width = 1.5.dp,
                                    color = if (lit) Color(0xFFFF8F7D) else Color(0xFF333B47),
                                    shape = CircleShape
                                )
                        )
                    }
                }
            } else {
                AnimatedVisibility(
                    visible = hud.isRespawnGhost || hud.isOffTrack,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    val col = if (hud.isRespawnGhost) SignalCyan else CrimsonAlert
                    Text(
                        text = if (hud.isRespawnGhost) stringResource(R.string.label_recovering) else "FORA DA PISTA",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontStyle = FontStyle.Italic,
                            letterSpacing = 1.5.sp,
                            shadow = HudStrokeShadow
                        ),
                        color = col
                    )
                }
            }

            AnimatedVisibility(
                visible = hud.isDrifting && hud.activeDriftPoints >= 20 && !hud.isCrashing,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Text(
                    text = "+${hud.activeDriftPoints} DRIFT",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Black,
                        fontStyle = FontStyle.Italic,
                        letterSpacing = 1.2.sp,
                        shadow = HudStrokeShadow
                    ),
                    color = RaceAmber
                )
            }

            AnimatedVisibility(
                visible = hud.isCombatMode && hud.incomingBoltWarning && !hud.isCrashing,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(CrimsonAlert.copy(alpha = 0.88f))
                        .border(1.2.dp, Color.White, RoundedCornerShape(6.dp))
                        .padding(horizontal = 12.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "⚠ ${stringResource(R.string.label_incoming_bolt)}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontStyle = FontStyle.Italic,
                            letterSpacing = 1.sp
                        ),
                        color = Color.White
                    )
                }
            }

            AnimatedVisibility(
                visible = hud.isCombatMode && hud.oilSlipActive && !hud.isCrashing,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Text(
                    text = stringResource(R.string.label_oil_slip),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontStyle = FontStyle.Italic,
                        letterSpacing = 1.sp,
                        shadow = HudStrokeShadow
                    ),
                    color = Color(0xFFECFCCB)
                )
            }

            AnimatedVisibility(
                visible = hud.isCombatMode && hud.lockedRivalDistM > 0 && !hud.incomingBoltWarning && !hud.oilSlipActive && !hud.isCrashing,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Text(
                    text = "${stringResource(R.string.label_target_lock)} • ${hud.lockedRivalDistM}m",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontStyle = FontStyle.Italic,
                        shadow = HudStrokeShadow
                    ),
                    color = Color(0xFFFACC15)
                )
            }

            AnimatedVisibility(
                visible = hud.isCombatMode && hud.combatToast.isNotEmpty() && !hud.isCrashing,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Text(
                    text = hud.combatToast,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontStyle = FontStyle.Italic,
                        letterSpacing = 1.2.sp,
                        shadow = HudStrokeShadow
                    ),
                    color = SignalCyan
                )
            }
        }

        // 4. TOP-RIGHT: Position (1/12) + TIME on same top line, clean floating minimap + 6-row leaderboard
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(end = 14.dp, top = 6.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "${hud.position}",
                        fontFamily = JetBrainsMonoFont,
                        fontSize = 36.sp,
                        lineHeight = 32.sp,
                        fontWeight = FontWeight.Black,
                        fontStyle = FontStyle.Italic,
                        color = Color.White,
                        style = MaterialTheme.typography.displayMedium.copy(shadow = HudStrokeShadow)
                    )
                    Text(
                        text = "/${hud.totalRacers}",
                        fontFamily = JetBrainsMonoFont,
                        fontSize = 15.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.Bold,
                        fontStyle = FontStyle.Italic,
                        color = Color.White.copy(alpha = 0.92f),
                        style = MaterialTheme.typography.labelMedium.copy(shadow = HudStrokeShadow),
                        modifier = Modifier.padding(bottom = 3.dp, start = 1.dp)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(bottom = 5.dp)
                ) {
                    Text(
                        text = "TIME",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontStyle = FontStyle.Italic,
                        letterSpacing = 0.8.sp,
                        color = Color.White.copy(alpha = 0.92f),
                        style = MaterialTheme.typography.labelSmall.copy(shadow = HudStrokeShadow)
                    )
                    Text(
                        text = formatRaceTimeCompact(hud.currentLapTimeMs),
                        fontFamily = JetBrainsMonoFont,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontStyle = FontStyle.Italic,
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium.copy(shadow = HudStrokeShadow)
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                MinimalTrackOutline(
                    outline = hud.minimapOutline,
                    cars = hud.minimapCars,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(width = 58.dp, height = 84.dp)
                )

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val board = hud.leaderboard
                    val visibleBoard = if (board.size <= 6) {
                        board
                    } else {
                        val playerIdx = board.indexOfFirst { it.isPlayer }.coerceAtLeast(0)
                        val start = (playerIdx - 2).coerceIn(0, board.size - 6)
                        board.subList(start, start + 6)
                    }
                    visibleBoard.forEach { entry ->
                        LeaderboardStripRow(entry = entry)
                    }
                }
            }
        }

        // 5. BOTTOM-LEFT: Analog Virtual Steering Joystick + compact AUTO/MAN pill (plus SEMI badge when active)
        if (!isPaused && !hud.isFinished && !hud.isCrashing) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(start = 12.dp, bottom = 8.dp)
                    .size(width = 188.dp, height = 148.dp)
            ) {
                if (steeringMode == SteeringControlMode.JOYSTICK) {
                    VirtualSteeringJoystick(
                        onSteerChanged = onAnalogSteerChanged,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(start = 24.dp)
                            .size(116.dp)
                            .testTag("race_steering_joystick")
                    )
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .widthIn(min = 56.dp)
                            .clickable(onClick = onToggleAutoThrottle)
                            .testTag("race_auto_throttle_toggle"),
                        contentAlignment = Alignment.BottomStart
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(bottom = 4.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (hud.autoThrottle) Color(0x8814222B) else Color(0x88161920))
                                .border(
                                    width = 1.dp,
                                    color = if (hud.autoThrottle) Color.White.copy(alpha = 0.56f) else Color.White.copy(alpha = 0.28f),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (hud.autoThrottle) "AUTO" else "MAN",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontStyle = FontStyle.Italic,
                                    letterSpacing = 0.8.sp
                                ),
                                color = if (hud.autoThrottle) Color.White else Color.White.copy(alpha = 0.72f)
                            )
                        }
                    }

                    if (hud.semiAutoActive) {
                        Box(
                            modifier = Modifier
                                .padding(bottom = 4.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(SignalCyan.copy(alpha = 0.20f))
                                .border(1.dp, SignalCyan.copy(alpha = 0.72f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 7.dp, vertical = 4.dp)
                                .testTag("race_semi_auto_badge"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "SEMI 50%",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Black,
                                    fontStyle = FontStyle.Italic
                                ),
                                color = SignalCyan
                            )
                        }
                    }
                }
            }
        }

        // 6. BOTTOM-RIGHT: Clean Aligned Grid (Power-Up Squares + Gas + Cycle + Brake/Handbrake/Nitro)
        if (!isPaused && !hud.isFinished && !hud.isCrashing) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(end = 12.dp, bottom = 10.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Upper 2-row block: [Cycle] + [FireUp / Discard] over [FireDown / Gas Pedal]
                // end padding 11.dp aligns right column center directly over the 76.dp Nitro circle center
                Box(
                    modifier = Modifier.padding(end = 11.dp),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    if (hud.isCombatMode) {
                        // CYCLE / Swap Power-Up Slot — circle centered vertically to the left of the squares
                        GlowingCircleActionButton(
                            tint = Color(0xFF94A3B8),
                            onClick = { onCycleBagSlot(1) },
                            contentDescription = "Trocar power-up",
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 128.dp)
                                .size(48.dp)
                                .testTag("combat_cycle_slot_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SwapHoriz,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.94f),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (hud.isCombatMode) {
                            // Row 1: Fire Forward (cyan rounded square) + Discard (red rounded square)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                GlowingSquareActionButton(
                                    tint = Color(0xFF38E8F8),
                                    onClick = { onFirePowerUp(true) },
                                    contentDescription = "Disparar à frente",
                                    modifier = Modifier
                                        .size(54.dp)
                                        .testTag("combat_fire_forward_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.KeyboardDoubleArrowUp,
                                        contentDescription = null,
                                        tint = Color(0xFF9DF6FF),
                                        modifier = Modifier.size(30.dp)
                                    )
                                }

                                GlowingSquareActionButton(
                                    tint = Color(0xFFFF4D5A),
                                    onClick = onDiscardPowerUp,
                                    contentDescription = "Descartar power-up",
                                    modifier = Modifier
                                        .size(54.dp)
                                        .testTag("combat_discard_slot_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = null,
                                        tint = Color(0xFFFFCDD2),
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                        }

                        // Row 2: Fire Backward (amber rounded square) + Gas Pedal (rounded square directly above Nitro)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (hud.isCombatMode) {
                                GlowingSquareActionButton(
                                    tint = Color(0xFFF59E0B),
                                    onClick = { onFirePowerUp(false) },
                                    contentDescription = "Disparar atrás",
                                    modifier = Modifier
                                        .size(54.dp)
                                        .testTag("combat_fire_back_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.KeyboardDoubleArrowDown,
                                        contentDescription = null,
                                        tint = Color(0xFFFDE68A),
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }

                            HoldControlSquareButton(
                                contentDescription = "Acelerador",
                                onHeldChanged = onGasChanged,
                                modifier = Modifier
                                    .size(54.dp)
                                    .testTag("race_gas_button")
                            ) { active ->
                                GasPedalGlyph(
                                    color = if (active) SignalCyan else Color.White.copy(alpha = 0.95f),
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                    }
                }

                // Row 3 (bottom baseline): Brake Pedal + Handbrake Lever + Circular Nitro Button
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HoldControlSquareButton(
                        contentDescription = "Freio",
                        onHeldChanged = onBrakeChanged,
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("race_brake_button")
                    ) { active ->
                        BrakePedalGlyph(
                            color = if (active) Color(0xFFFFB4A2) else Color.White.copy(alpha = 0.95f),
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    HoldControlSquareButton(
                        contentDescription = "Freio de mão",
                        onHeldChanged = onDriftChanged,
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("race_handbrake_button")
                    ) { active ->
                        HandbrakeLeverGlyph(
                            color = if (active) SignalCyan else Color.White.copy(alpha = 0.95f),
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    CircularNitroButton(
                        nitroNormalized = animNitro,
                        nitroActive = hud.nitroActive,
                        nitroReady = nitroReady,
                        onClick = onNitroTap,
                        onHeldChanged = onNitroHeldChanged,
                        modifier = Modifier
                            .size(76.dp)
                            .testTag("race_nitro_button")
                    )
                }
            }
        }

        // 6b. Floating Blur holographic 3-tile bag anchored beneath the rear bumper
        if (hud.isCombatMode && hud.isRaceStarted && !hud.isFinished && !hud.isCrashing && hud.bagAnchorVisible) {
            BlurPowerUpBag(
                slots = hud.bagSlots,
                selectedIndex = hud.selectedBagSlot,
                lockedRivalDistM = hud.lockedRivalDistM,
                onSelectSlot = onSelectBagSlot,
                onCycleSlot = onCycleBagSlot,
                onFire = onFirePowerUp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .onSizeChanged { bagSizePx = it }
                    .offset {
                        val halfW = bagSizePx.width * 0.5f
                        val halfH = bagSizePx.height * 0.5f
                        val rawX = screenWpx * hud.bagAnchorX - halfW
                        val rawY = screenHpx * hud.bagAnchorY - halfH
                        val maxX = (screenWpx - bagSizePx.width - 12f).coerceAtLeast(12f)
                        val maxY = (screenHpx - bagSizePx.height - 10f).coerceAtLeast(52f)
                        IntOffset(
                            rawX.coerceIn(12f, maxX).roundToInt(),
                            rawY.coerceIn(52f, maxY).roundToInt()
                        )
                    }
                    .graphicsLayer {
                        scaleX = hud.bagScale
                        scaleY = hud.bagScale
                        rotationZ = hud.bagRollDeg
                    }
            )
        }

        // 6c. Dramatic Slow-Motion Crash-Cam Cinema Letterbox Bars
        AnimatedVisibility(
            visible = hud.isCrashing,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(34.dp)
                        .background(Color.Black.copy(alpha = 0.88f))
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(42.dp)
                        .background(Color.Black.copy(alpha = 0.88f)),
                    contentAlignment = Alignment.Center
                ) {
                    val reasonLabel = hud.crashReason.ifEmpty { stringResource(R.string.label_crash_slowmo) }
                    val showSlowTag = hud.crashSlowMoFactor < 0.78f
                    Text(
                        text = if (showSlowTag) "$reasonLabel  •  SLOW-MO" else reasonLabel,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 2.4.sp
                        ),
                        color = RaceOrange
                    )
                }
            }
        }

        // 7. Pause Modal Overlay
        AnimatedVisibility(
            visible = isPaused && !hud.isFinished,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(AsphaltObsidian.copy(alpha = 0.72f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .width(340.dp)
                        .clip(chamferShape(24f))
                        .background(CarbonPanelGlass)
                        .border(1.5.dp, RaceOrange, chamferShape(24f))
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.label_paused),
                        style = MaterialTheme.typography.displaySmall,
                        color = RaceAmber
                    )
                    Text(
                        text = "Volta ${hud.lap}/${hud.totalLaps} • ${hud.position}º lugar • Drift ${hud.totalDriftScore}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TelemetrySubtle
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    MotorsportPrimaryButton(
                        text = stringResource(R.string.action_resume),
                        icon = Icons.Filled.PlayArrow,
                        onClick = onTogglePause,
                        testTag = "pause_resume_button",
                        isFocused = pauseFocusedIndex == 0,
                        modifier = Modifier.fillMaxWidth()
                    )
                    MotorsportSecondaryButton(
                        text = "OPÇÕES / GRÁFICOS",
                        icon = Icons.Filled.Tune,
                        onClick = onOpenOptions,
                        testTag = "pause_options_button",
                        isFocused = pauseFocusedIndex == 1,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MotorsportSecondaryButton(
                            text = stringResource(R.string.action_restart),
                            icon = Icons.Filled.Replay,
                            onClick = onRestart,
                            testTag = "pause_restart_button",
                            isFocused = pauseFocusedIndex == 2,
                            modifier = Modifier.weight(1f)
                        )
                        MotorsportSecondaryButton(
                            text = "GARAGEM",
                            icon = Icons.Filled.Garage,
                            onClick = onReturnGarage,
                            testTag = "pause_garage_button",
                            isFocused = pauseFocusedIndex == 3,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 8. Race Finish Podium & Technical Telemetry Overlay (Target Chamfered Metallic Glass)
        AnimatedVisibility(
            visible = hud.isFinished,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x8A06090F))
                    .windowInsetsPadding(WindowInsets.safeDrawing),
                contentAlignment = Alignment.Center
            ) {
                val totalHits = hud.carCollisionsCount + hud.wallHitsCount
                val panelShape = chamferShape(26f)
                val bevelBorderBrush = Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xDCE2E8F0),
                        Color(0x6694A3B8),
                        Color(0xBBF1F5F9),
                        Color(0x6694A3B8),
                        Color(0xDCE2E8F0)
                    )
                )
                val panelBgBrush = Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xE8131922),
                        Color(0xEC242D38),
                        Color(0xE818202A),
                        Color(0xEC212934),
                        Color(0xE8121820)
                    )
                )
                Column(
                    modifier = Modifier
                        .widthIn(max = 500.dp)
                        .fillMaxWidth(0.88f)
                        .clip(panelShape)
                        .background(panelBgBrush)
                        .border(1.8.dp, bevelBorderBrush, panelShape)
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.EmojiEvents,
                        contentDescription = null,
                        tint = Color(0xFFFFB020),
                        modifier = Modifier.size(34.dp)
                    )
                    Text(
                        text = stringResource(R.string.label_finish_title),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Black,
                            fontStyle = FontStyle.Italic,
                            letterSpacing = 1.0.sp,
                            shadow = HudStrokeShadow
                        ),
                        color = Color.White,
                        maxLines = 1
                    )

                    // Skewed split hero rank badge: [ 1º ] [ / 12 ]
                    val rankSkew = parallelogramShape(0.24f)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(vertical = 2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .widthIn(min = 96.dp)
                                .clip(rankSkew)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0x6645260C), Color(0x88241408))
                                    )
                                )
                                .border(2.2.dp, Color(0xFFFFAA22), rankSkew)
                                .padding(horizontal = 20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${hud.position}º",
                                fontFamily = JetBrainsMonoFont,
                                fontSize = 32.sp,
                                lineHeight = 32.sp,
                                fontWeight = FontWeight.Black,
                                fontStyle = FontStyle.Italic,
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                        Box(
                            modifier = Modifier
                                .offset(x = (-8).dp)
                                .height(38.dp)
                                .widthIn(min = 66.dp)
                                .clip(rankSkew)
                                .background(Color(0xBB18202B))
                                .border(1.2.dp, Color(0x99CBD5E1), rankSkew)
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "/ ${hud.totalRacers}",
                                fontFamily = JetBrainsMonoFont,
                                fontSize = 18.sp,
                                lineHeight = 18.sp,
                                fontWeight = FontWeight.Bold,
                                fontStyle = FontStyle.Italic,
                                color = Color(0xFFE2E8F0),
                                maxLines = 1
                            )
                        }
                    }

                    // Hairline-separated sleek gradient stats rows
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        FinishStatRow(
                            label = "TEMPO TOTAL",
                            value = if (hud.totalRaceTimeMs > 0L) formatLapTime(hud.totalRaceTimeMs) else "--:--",
                            valueColor = Color.White
                        )
                        FinishStatRow(
                            label = "MELHOR VOLTA",
                            value = hud.bestLapTimeMs?.let(::formatLapTime) ?: "--:--",
                            valueColor = Color(0xFFFFBA3A)
                        )
                        FinishStatRow(
                            label = "DRIFT SCORE",
                            value = "${hud.totalDriftScore} PTS",
                            valueColor = Color(0xFF38BDF8)
                        )
                        FinishStatRow(
                            label = "BATIDAS SOFRIDAS",
                            value = "$totalHits (${hud.carCollisionsCount} CARRO / ${hud.wallHitsCount} MURO)",
                            valueColor = if (totalHits == 0) TrackGreen else Color(0xFFFB923C)
                        )
                        if (hud.isCombatMode) {
                            FinishStatRow(
                                label = "POWER-UPS COLETADOS",
                                value = "${hud.powerUpsCollectedCount}",
                                valueColor = Color(0xFF38BDF8)
                            )
                            FinishStatRow(
                                label = "ACERTOS POWER-UP",
                                value = "${hud.powerUpHitsDealtCount} FEITOS / ${hud.powerUpHitsTakenCount} RECEB.",
                                valueColor = Color(0xFFFFBA3A)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    // Two sleek unclipped skewed parallelogram buttons
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SkewedFinishButton(
                            text = stringResource(R.string.action_restart),
                            icon = Icons.Filled.Replay,
                            filled = true,
                            isFocused = finishFocusedIndex == 0,
                            onClick = onRestart,
                            testTag = "finish_restart_button",
                            modifier = Modifier.weight(1f)
                        )
                        SkewedFinishButton(
                            text = "GARAGEM",
                            icon = Icons.Filled.Garage,
                            filled = false,
                            isFocused = finishFocusedIndex == 1,
                            onClick = onReturnGarage,
                            testTag = "finish_garage_button",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

private fun parallelogramShape(skewFraction: Float = 0.18f) = GenericShape { size, _ ->
    val dx = size.height * skewFraction
    moveTo(dx, 0f)
    lineTo(size.width, 0f)
    lineTo(size.width - dx, size.height)
    lineTo(0f, size.height)
    close()
}

@Composable
private fun FinishStatRow(
    label: String,
    value: String,
    valueColor: Color
) {
    val rowSkew = parallelogramShape(0.16f)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(26.dp)
            .clip(rowSkew)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        Color(0x88131A24),
                        Color(0xAA25303E),
                        Color(0x88161E29)
                    )
                )
            )
            .border(0.8.dp, Color.White.copy(alpha = 0.24f), rowSkew)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                fontFamily = JetBrainsMonoFont,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.6.sp,
                color = Color(0xFFD6DEE8),
                maxLines = 1
            )
            Text(
                text = value,
                fontFamily = JetBrainsMonoFont,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = valueColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SkewedFinishButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    filled: Boolean,
    isFocused: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val shape = parallelogramShape(0.22f)
    val bgBrush = if (filled) {
        Brush.horizontalGradient(
            listOf(Color(0xFFFF6E00), Color(0xFFFF4A00))
        )
    } else {
        Brush.horizontalGradient(
            listOf(Color(0xCC1B222C), Color(0xCC131820))
        )
    }
    val borderColor = when {
        filled && isFocused -> Color.White
        filled -> Color(0xFFFFB26B)
        isFocused -> SignalCyan
        else -> Color.White.copy(alpha = 0.88f)
    }
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(shape)
            .background(bgBrush)
            .border(if (isFocused) 2.2.dp else 1.6.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black,
                    fontStyle = FontStyle.Italic,
                    letterSpacing = 1.0.sp
                ),
                color = Color.White,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SkewedGearBox(
    gear: String,
    nitroActive: Boolean,
    modifier: Modifier = Modifier
) {
    val shape = parallelogramShape(0.16f)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xCC222933), Color(0xDD11161D))
                )
            )
            .border(1.8.dp, if (nitroActive) SignalCyan else Color.White.copy(alpha = 0.90f), shape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = gear,
            fontFamily = JetBrainsMonoFont,
            fontSize = 18.sp,
            fontWeight = FontWeight.Black,
            fontStyle = FontStyle.Italic,
            color = if (nitroActive) SignalCyan else Color.White
        )
    }
}

@Composable
private fun CurvedArcTachometer(
    rpmNormalized: Float,
    nitroActive: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Arc center shifted slightly right & down so segments sweep cleanly around the left and top of the speedometer
        val cx = w * 0.56f
        val cy = h * 0.78f
        val outerR = minOf(w * 0.54f, h * 0.74f)
        val innerR = outerR * 0.80f

        val startDeg = 162f
        val sweepTotal = 160f // Sweeps clockwise from bottom-left (162°) up over top to redline (322°)
        val segments = 26
        val litCount = (rpmNormalized.coerceIn(0f, 1f) * segments).roundToInt().coerceIn(2, segments)

        // Subtle curved dark glass backing arc
        val backTopLeft = Offset(cx - (outerR + innerR) * 0.5f, cy - (outerR + innerR) * 0.5f)
        val backSize = Size(outerR + innerR, outerR + innerR)
        drawArc(
            color = Color(0x4410161F),
            startAngle = startDeg,
            sweepAngle = sweepTotal,
            useCenter = false,
            topLeft = backTopLeft,
            size = backSize,
            style = Stroke(width = outerR - innerR + 4f)
        )

        // Outer & inner razor-sharp highlight arcs
        val outerRectTL = Offset(cx - outerR, cy - outerR)
        val outerRectSize = Size(outerR * 2f, outerR * 2f)
        drawArc(
            color = Color.White.copy(alpha = 0.58f),
            startAngle = startDeg,
            sweepAngle = sweepTotal * 0.72f,
            useCenter = false,
            topLeft = outerRectTL,
            size = outerRectSize,
            style = Stroke(width = 1.6f)
        )
        drawArc(
            color = Color(0xFFFF4B3A).copy(alpha = 0.78f),
            startAngle = startDeg + sweepTotal * 0.72f,
            sweepAngle = sweepTotal * 0.28f,
            useCenter = false,
            topLeft = outerRectTL,
            size = outerRectSize,
            style = Stroke(width = 2.0f)
        )

        // 26 slanted radial tachometer segments
        val segStep = sweepTotal / segments
        val degToRad = (PI / 180.0).toFloat()
        for (i in 0 until segments) {
            val a0 = (startDeg + i * segStep + segStep * 0.16f) * degToRad
            val a1 = (startDeg + (i + 1) * segStep - segStep * 0.16f) * degToRad
            val frac = i.toFloat() / (segments - 1)
            val slant = 0.04f // subtle forward lean
            val path = Path().apply {
                moveTo(cx + cos(a0) * innerR, cy + sin(a0) * innerR)
                lineTo(cx + cos(a0 + slant) * (outerR - 2f), cy + sin(a0 + slant) * (outerR - 2f))
                lineTo(cx + cos(a1 + slant) * (outerR - 2f), cy + sin(a1 + slant) * (outerR - 2f))
                lineTo(cx + cos(a1) * innerR, cy + sin(a1) * innerR)
                close()
            }
            val isRedline = i >= 19
            val isLit = i < litCount
            val color = when {
                !isLit && isRedline -> Color(0x88DC2626)
                !isLit -> Color(0x44E2E8F0)
                nitroActive -> Color(0xFF7BE8FF)
                isRedline -> Color(0xFFFF3B30)
                frac > 0.62f -> Color(0xFFF8FAFC)
                else -> Color(0xFF38D9CC)
            }
            drawPath(path, color = color)
        }
    }
}

@Composable
private fun VirtualSteeringJoystick(
    onSteerChanged: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestOnSteer by rememberUpdatedState(onSteerChanged)
    var knobOffsetX by remember { mutableStateOf(0f) }
    var knobOffsetY by remember { mutableStateOf(0f) }
    var isActive by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose { latestOnSteer(0f) }
    }

    Canvas(
        modifier = modifier
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    var activeId: PointerId? = null
                    val maxRadius = (minOf(size.width, size.height) * 0.34f).coerceAtLeast(22f)
                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val cx = size.width * 0.5f
                            val cy = size.height * 0.5f
                            if (activeId == null) {
                                val down = event.changes.firstOrNull { !it.previousPressed && it.pressed && !it.isConsumed }
                                if (down != null) {
                                    activeId = down.id
                                    isActive = true
                                    val dx = (down.position.x - cx)
                                    val dy = (down.position.y - cy)
                                    val dist = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
                                    val clamped = minOf(dist, maxRadius) / dist
                                    knobOffsetX = dx * clamped
                                    knobOffsetY = dy * clamped * 0.45f
                                    latestOnSteer((knobOffsetX / maxRadius).coerceIn(-1f, 1f))
                                    down.consume()
                                }
                            } else {
                                val tracked = event.changes.firstOrNull { it.id == activeId }
                                if (tracked == null || !tracked.pressed) {
                                    tracked?.consume()
                                    activeId = null
                                    isActive = false
                                    knobOffsetX = 0f
                                    knobOffsetY = 0f
                                    latestOnSteer(0f)
                                } else {
                                    val dx = (tracked.position.x - cx)
                                    val dy = (tracked.position.y - cy)
                                    val dist = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
                                    val clamped = minOf(dist, maxRadius) / dist
                                    knobOffsetX = dx * clamped
                                    knobOffsetY = dy * clamped * 0.45f
                                    latestOnSteer((knobOffsetX / maxRadius).coerceIn(-1f, 1f))
                                    tracked.consume()
                                }
                            }
                        }
                    } finally {
                        if (activeId != null) latestOnSteer(0f)
                    }
                }
            }
            .semantics { contentDescription = "Direção" }
    ) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val outerR = minOf(size.width, size.height) * 0.48f

        // Outer translucent glass dome
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0x55E2E8F0),
                    Color(0x3894A3B8),
                    Color(0x28475569)
                ),
                center = Offset(cx, cy),
                radius = outerR
            ),
            radius = outerR,
            center = Offset(cx, cy)
        )
        drawCircle(
            color = Color.White.copy(alpha = if (isActive) 0.78f else 0.52f),
            radius = outerR,
            center = Offset(cx, cy),
            style = Stroke(width = 1.6.dp.toPx())
        )
        // Crosshair subtle ticks
        val innerCross = outerR * 0.56f
        val outerCross = outerR * 0.96f
        drawLine(Color.White.copy(alpha = 0.28f), Offset(cx - outerCross, cy), Offset(cx - innerCross, cy), 1.4.dp.toPx())
        drawLine(Color.White.copy(alpha = 0.28f), Offset(cx + innerCross, cy), Offset(cx + outerCross, cy), 1.4.dp.toPx())
        drawLine(Color.White.copy(alpha = 0.28f), Offset(cx, cy - outerCross), Offset(cx, cy - innerCross), 1.4.dp.toPx())
        drawLine(Color.White.copy(alpha = 0.28f), Offset(cx, cy + innerCross), Offset(cx, cy + outerCross), 1.4.dp.toPx())

        // Glowing cyan ring halo centered on thumb knob
        val kx = cx + knobOffsetX
        val ky = cy + knobOffsetY
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xAA4BEFFF),
                    Color(0x5500D4FF),
                    Color.Transparent
                ),
                center = Offset(kx, ky),
                radius = outerR * 0.58f
            ),
            radius = outerR * 0.58f,
            center = Offset(kx, ky)
        )

        // Inner glossy thumb cap
        val capR = outerR * 0.34f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFFFFFF), Color(0xFFDCE6EF), Color(0xFF9FB0C2)),
                center = Offset(kx - capR * 0.18f, ky - capR * 0.22f),
                radius = capR * 1.25f
            ),
            radius = capR,
            center = Offset(kx, ky)
        )
        drawCircle(
            color = Color.White,
            radius = capR,
            center = Offset(kx, ky),
            style = Stroke(width = 1.6.dp.toPx())
        )
    }
}

@Composable
private fun GlowingCircleActionButton(
    tint: Color,
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(tint.copy(alpha = 0.26f), tint.copy(alpha = 0.12f), Color(0x550C1219))
                )
            )
            .border(1.8.dp, tint.copy(alpha = 0.88f), CircleShape)
            .clickable(onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun GlowingSquareActionButton(
    tint: Color,
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(tint.copy(alpha = 0.24f), tint.copy(alpha = 0.14f), Color(0x700E131A))
                )
            )
            .border(1.8.dp, tint.copy(alpha = 0.90f), shape)
            .clickable(onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun GasPedalGlyph(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val pedalPath = Path().apply {
            moveTo(w * 0.24f, h * 0.10f)
            lineTo(w * 0.62f, h * 0.10f)
            lineTo(w * 0.80f, h * 0.88f)
            lineTo(w * 0.30f, h * 0.88f)
            close()
        }
        drawPath(pedalPath, color = color)
        val dotColor = Color(0xFF1F2630)
        val rows = 5
        for (r in 0 until rows) {
            val t = (r + 0.7f) / (rows + 0.4f)
            val cy = h * (0.14f + t * 0.70f)
            val leftX = w * (0.25f + t * 0.06f)
            val rightX = w * (0.62f + t * 0.15f)
            val cols = 3
            for (c in 0 until cols) {
                val u = (c + 0.5f) / cols
                val cx = leftX + (rightX - leftX) * u
                drawCircle(
                    color = dotColor,
                    radius = w * 0.042f,
                    center = Offset(cx, cy)
                )
            }
        }
    }
}

@Composable
private fun HoldControlSquareButton(
    contentDescription: String,
    onHeldChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (Boolean) -> Unit
) {
    val latestOnHeld by rememberUpdatedState(onHeldChanged)
    var pressed by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose { latestOnHeld(false) }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (pressed) Color(0xAA2D3748) else Color(0x781A2029)
            )
            .border(
                width = if (pressed) 1.6.dp else 1.2.dp,
                color = Color.White.copy(alpha = if (pressed) 0.92f else 0.62f),
                shape = RoundedCornerShape(10.dp)
            )
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    var trackedId: PointerId? = null
                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            if (trackedId == null) {
                                val down = event.changes.firstOrNull { !it.previousPressed && it.pressed && !it.isConsumed }
                                if (down != null) {
                                    trackedId = down.id
                                    pressed = true
                                    latestOnHeld(true)
                                    down.consume()
                                }
                            } else {
                                val tracked = event.changes.firstOrNull { it.id == trackedId }
                                if (tracked == null || !tracked.pressed) {
                                    tracked?.consume()
                                    trackedId = null
                                    pressed = false
                                    latestOnHeld(false)
                                } else {
                                    tracked.consume()
                                }
                            }
                        }
                    } finally {
                        if (trackedId != null) {
                            pressed = false
                            latestOnHeld(false)
                        }
                    }
                }
            }
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        content(pressed)
    }
}

@Composable
private fun BrakePedalGlyph(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val padPath = Path().apply {
            moveTo(w * 0.14f, h * 0.14f)
            lineTo(w * 0.86f, h * 0.14f)
            lineTo(w * 0.78f, h * 0.86f)
            lineTo(w * 0.22f, h * 0.86f)
            close()
        }
        drawPath(padPath, color = color)
        val gripColor = Color(0xFF1F2630)
        for (i in 0..2) {
            val y = h * (0.31f + i * 0.19f)
            drawLine(
                color = gripColor,
                start = Offset(w * 0.28f, y),
                end = Offset(w * 0.72f, y),
                strokeWidth = h * 0.085f,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun HandbrakeLeverGlyph(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Angled lever arm
        drawLine(
            color = color,
            start = Offset(w * 0.20f, h * 0.68f),
            end = Offset(w * 0.78f, h * 0.24f),
            strokeWidth = h * 0.13f,
            cap = StrokeCap.Round
        )
        // Thick grip handle
        drawLine(
            color = color,
            start = Offset(w * 0.56f, h * 0.40f),
            end = Offset(w * 0.80f, h * 0.22f),
            strokeWidth = h * 0.22f,
            cap = StrokeCap.Round
        )
        // Pivot dome + base plate
        drawCircle(
            color = color,
            radius = w * 0.13f,
            center = Offset(w * 0.26f, h * 0.70f)
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.12f, h * 0.72f),
            size = Size(w * 0.76f, h * 0.15f),
            cornerRadius = CornerRadius(4f, 4f)
        )
    }
}

@Composable
private fun TrapezoidMirrorFrame(
    health: Float,
    repairAuraActive: Boolean,
    showIntegrityBar: Boolean,
    mirrorWidthDp: androidx.compose.ui.unit.Dp,
    mirrorHeightDp: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Sleek rounded-rectangle black-framed rear-view mirror matching the GL stencil mask
        Canvas(
            modifier = Modifier
                .width(mirrorWidthDp)
                .height(mirrorHeightDp)
        ) {
            val w = size.width
            val h = size.height
            val padX = w * 0.008f
            val padY = h * 0.02f
            val radX = w * 0.044f
            val radY = h * 0.142f
            val corner = CornerRadius(radX, radY)
            // Outer thick black mirror casing bezel
            drawRoundRect(
                color = Color(0xFF0A0D12),
                topLeft = Offset(padX, padY),
                size = Size(w - padX * 2f, h - padY * 2f),
                cornerRadius = corner,
                style = Stroke(width = 4.2.dp.toPx())
            )
            // Subtle crisp inner glass rim glint
            drawRoundRect(
                color = Color.White.copy(alpha = 0.42f),
                topLeft = Offset(padX + 2.dp.toPx(), padY + 2.dp.toPx()),
                size = Size(w - (padX + 2.dp.toPx()) * 2f, h - (padY + 2.dp.toPx()) * 2f),
                cornerRadius = CornerRadius((radX - 2.dp.toPx()).coerceAtLeast(2f), (radY - 2.dp.toPx()).coerceAtLeast(2f)),
                style = Stroke(width = 0.9.dp.toPx())
            )
        }

        // Compact black pill pod fused directly beneath mirror rim with 5 glowing vertical green bars!
        if (showIntegrityBar) {
            val segs = 5
            val activeCount = ((health / 100f).coerceIn(0f, 1f) * segs).let { raw ->
                if (health > 1f) kotlin.math.ceil(raw).toInt().coerceIn(1, segs) else 0
            }
            val fillCol = when {
                repairAuraActive -> Color(0xFF4ADE80)
                activeCount >= 3 -> Color(0xFF22E553)
                activeCount == 2 -> Color(0xFFFACC15)
                else -> Color(0xFFFF3B4E)
            }
            val glowCol = fillCol.copy(alpha = 0.38f)
            Canvas(
                modifier = Modifier
                    .offset(y = (-3).dp)
                    .width((mirrorWidthDp * 0.24f).coerceAtLeast(62.dp))
                    .height(17.dp)
                    .testTag("mirror_health_leds")
            ) {
                val w = size.width
                val h = size.height
                val pillCorner = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                drawRoundRect(
                    color = Color(0xFF0A0D12),
                    topLeft = Offset.Zero,
                    size = Size(w, h),
                    cornerRadius = pillCorner
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.16f),
                    topLeft = Offset(0.6.dp.toPx(), 0.6.dp.toPx()),
                    size = Size(w - 1.2.dp.toPx(), h - 1.2.dp.toPx()),
                    cornerRadius = CornerRadius(5.5.dp.toPx(), 5.5.dp.toPx()),
                    style = Stroke(width = 0.7.dp.toPx())
                )
                val padX = w * 0.11f
                val padY = h * 0.22f
                val innerW = w - padX * 2f
                val step = innerW / segs
                val gap = step * 0.24f
                val barW = step - gap
                val barH = h - padY * 2f
                val barCorner = CornerRadius(barW * 0.32f, barW * 0.32f)
                for (i in 0 until segs) {
                    val x0 = padX + i * step + gap * 0.5f
                    val isLit = i < activeCount
                    if (isLit) {
                        drawRoundRect(
                            color = glowCol,
                            topLeft = Offset(x0 - 1.5.dp.toPx(), padY - 1.5.dp.toPx()),
                            size = Size(barW + 3.dp.toPx(), barH + 3.dp.toPx()),
                            cornerRadius = CornerRadius(barW * 0.48f, barW * 0.48f)
                        )
                    }
                    drawRoundRect(
                        color = if (isLit) fillCol else Color(0xFF1F2722),
                        topLeft = Offset(x0, padY),
                        size = Size(barW, barH),
                        cornerRadius = barCorner
                    )
                    if (isLit) {
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.38f),
                            topLeft = Offset(x0 + barW * 0.2f, padY + barH * 0.12f),
                            size = Size(barW * 0.35f, barH * 0.28f),
                            cornerRadius = CornerRadius(barW * 0.18f, barW * 0.18f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LeaderboardStripRow(entry: LeaderboardEntry) {
    val badgeColor = RankBadgePalette.getOrElse(entry.rank - 1) { Color(0xFF6366F1) }
    val rowSkew = parallelogramShape(0.20f)
    Row(
        modifier = Modifier
            .width(142.dp)
            .height(19.dp)
            .clip(rowSkew)
            .background(
                if (entry.isPlayer) Color(0xCC3B1D0A) else Color(0x9A1E242E)
            )
            .then(
                if (entry.isPlayer) Modifier.border(0.9.dp, RaceOrange.copy(alpha = 0.95f), rowSkew)
                else Modifier
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(width = 22.dp, height = 19.dp)
                .background(if (entry.isPlayer) RaceOrange else badgeColor),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "${entry.rank}",
                fontFamily = JetBrainsMonoFont,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                fontStyle = FontStyle.Italic,
                color = Color.White
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = entry.name,
            fontSize = 10.sp,
            fontWeight = if (entry.isPlayer) FontWeight.ExtraBold else FontWeight.SemiBold,
            fontStyle = FontStyle.Italic,
            color = if (entry.isPlayer) RaceAmber else Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        CheckeredFlagIcon(
            modifier = Modifier
                .padding(end = 5.dp)
                .size(width = 13.dp, height = 9.dp)
        )
    }
}

@Composable
private fun CheckeredFlagIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val cols = 4
        val rows = 3
        val cw = size.width / cols
        val ch = size.height / rows
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                drawRect(
                    color = if ((r + c) % 2 == 0) Color.White else Color(0xFF111318),
                    topLeft = Offset(c * cw, r * ch),
                    size = Size(cw + 0.4f, ch + 0.4f)
                )
            }
        }
    }
}

@Composable
private fun MinimalTrackOutline(
    outline: List<Pair<Float, Float>>,
    cars: List<MinimapCarDot>,
    modifier: Modifier = Modifier
) {
    val cachedPath = remember(outline) {
        Path().apply {
            if (outline.size >= 3) {
                moveTo(outline[0].first, outline[0].second)
                for (i in 1 until outline.size) {
                    lineTo(outline[i].first, outline[i].second)
                }
                close()
            }
        }
    }
    Canvas(modifier = modifier) {
        if (outline.size < 3) return@Canvas
        scale(scaleX = size.width, scaleY = size.height, pivot = Offset.Zero) {
            drawPath(
                cachedPath,
                color = Color(0xAA0C1118),
                style = Stroke(width = 8.4f / maxOf(size.width, 1f))
            )
            drawPath(
                cachedPath,
                color = Color.White.copy(alpha = 0.96f),
                style = Stroke(width = 4.2f / maxOf(size.width, 1f))
            )
        }
        cars.forEach { dot ->
            if (!dot.isPlayer) {
                drawCircle(
                    color = Color(0xFF38BDF8),
                    radius = 3.2f,
                    center = Offset(dot.x * size.width, dot.y * size.height)
                )
            }
        }
        cars.lastOrNull { it.isPlayer }?.let { player ->
            drawCircle(
                color = Color.White,
                radius = 5.8f,
                center = Offset(player.x * size.width, player.y * size.height)
            )
            drawCircle(
                color = CrimsonAlert,
                radius = 3.6f,
                center = Offset(player.x * size.width, player.y * size.height)
            )
        }
    }
}

@Composable
private fun RearThreatArc(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val arcW = w * 0.62f
        val arcH = h * 0.24f
        val topLeft = Offset((w - arcW) * 0.5f, h - arcH * 0.68f)
        drawArc(
            color = Color(0x66FF1E42),
            startAngle = 195f,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = topLeft,
            size = Size(arcW, arcH),
            style = Stroke(width = 18f, cap = StrokeCap.Round)
        )
        drawArc(
            color = Color(0xE6FF4D6D),
            startAngle = 198f,
            sweepAngle = 144f,
            useCenter = false,
            topLeft = topLeft,
            size = Size(arcW, arcH),
            style = Stroke(width = 6f, cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun SpeedMotionBlurOverlay(
    speedKmh: Int,
    nitroActive: Boolean,
    modifier: Modifier = Modifier
) {
    val speedFactor = ((speedKmh - 120f) / 180f).coerceIn(0f, 1.0f)
    val targetIntensity = if (nitroActive) maxOf(speedFactor, 1.0f) else speedFactor
    if (targetIntensity <= 0.03f && !nitroActive) return

    val warpPhase = if (nitroActive) {
        val infiniteTransition = rememberInfiniteTransition(label = "nitro_warp")
        val anim by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 360, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "nitro_warp_phase"
        )
        anim
    } else 0f

    val qIntensity = ((targetIntensity * 12f).toInt() / 12f).coerceIn(0f, 1f)
    val vigAlpha = if (nitroActive) 0.42f else (0.08f + qIntensity * 0.24f).coerceAtMost(0.34f)
    val edgeAlpha = (qIntensity * 0.09f + if (nitroActive) 0.24f else 0f).coerceAtMost(0.32f)
    val edgeTint = if (nitroActive) SignalCyan else RaceAmber
    val streakAlpha = (qIntensity * 0.14f + if (nitroActive) 0.56f else 0f).coerceAtMost(0.75f)
    val streakTint = if (nitroActive) Color(0xFF93E5FF) else Color(0xFFFFE4B5)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = if (nitroActive) h * 0.46f else h * 0.52f
        val maxR = maxOf(w, h) * 0.84f

        // Hyperspace blue-cyan tunnel vignette during nitro, dark speed vignette otherwise
        drawRect(
            brush = Brush.radialGradient(
                colorStops = if (nitroActive) {
                    arrayOf(
                        0.0f to Color.Transparent,
                        0.32f to Color.Transparent,
                        0.68f to Color(0xFF0A4D8C).copy(alpha = 0.26f),
                        0.88f to Color(0xFF032347).copy(alpha = vigAlpha * 0.85f),
                        1.0f to Color(0xFF00142E).copy(alpha = vigAlpha)
                    )
                } else {
                    arrayOf(
                        0.0f to Color.Transparent,
                        0.54f to Color.Transparent,
                        0.85f to AsphaltObsidian.copy(alpha = vigAlpha * 0.52f),
                        1.0f to AsphaltObsidian.copy(alpha = vigAlpha)
                    )
                },
                center = Offset(cx, cy),
                radius = maxR
            ),
            size = size
        )

        if (nitroActive) {
            // 36 animated radial hyperspace warp streaks shooting outward from the focal point
            val warpCount = 36
            val cyanCore = Color(0xFF38BDF8)
            val whiteHot = Color(0xFFEFFBFF)
            val starBlue = Color(0xFF7BE8FF)
            for (i in 0 until warpCount) {
                val baseAngle = (i * 2.0 * PI / warpCount).toFloat()
                val jitter = ((i * 73) % 19 - 9) * 0.0085f
                val angle = baseAngle + jitter
                val dirX = cos(angle)
                val dirY = sin(angle)

                val phaseOffset = ((i * 0.6180339f) % 1f)
                val p = (warpPhase + phaseOffset) % 1f
                // Quadratic radial surge so streaks accelerate sharply past the camera like warp drive
                val rInnerFrac = 0.14f + p * p * 0.58f
                val streakLenFrac = 0.10f + p * 0.34f + (i % 3) * 0.045f
                val rOuterFrac = rInnerFrac + streakLenFrac

                val rxScale = w * 0.68f
                val ryScale = h * 0.72f
                val sx = cx + dirX * rxScale * rInnerFrac
                val sy = cy + dirY * ryScale * rInnerFrac
                val ex = cx + dirX * rxScale * rOuterFrac
                val ey = cy + dirY * ryScale * rOuterFrac

                val fadeIn = (p / 0.18f).coerceIn(0f, 1f)
                val fadeOut = ((1f - p) / 0.22f).coerceIn(0f, 1f)
                val lineAlpha = (0.28f + p * 0.62f) * fadeIn * fadeOut
                if (lineAlpha <= 0.02f) continue

                val isWhite = (i % 4 == 0)
                val tint = when {
                    isWhite -> whiteHot
                    i % 2 == 0 -> starBlue
                    else -> cyanCore
                }
                val sw = (1.8f + (i % 3) * 1.15f) + p * 5.2f

                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            tint.copy(alpha = lineAlpha * 0.72f),
                            whiteHot.copy(alpha = lineAlpha),
                            Color.Transparent
                        ),
                        start = Offset(sx, sy),
                        end = Offset(ex, ey)
                    ),
                    start = Offset(sx, sy),
                    end = Offset(ex, ey),
                    strokeWidth = sw,
                    cap = StrokeCap.Round
                )
            }
            // Subtle central warp energy halo right past the horizon vanishing point
            val pulse = 0.78f + 0.22f * sin(warpPhase * 2f * PI.toFloat())
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0xFFB5F4FF).copy(alpha = 0.10f * pulse),
                        0.38f to cyanCore.copy(alpha = 0.08f * pulse),
                        1.0f to Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = minOf(w, h) * 0.42f
                ),
                radius = minOf(w, h) * 0.42f,
                center = Offset(cx, cy)
            )
        } else if (streakAlpha > 0.03f) {
            val sideAngles = floatArrayOf(0.24f, 0.36f, 0.49f, 0.62f, 0.78f)
            for (i in sideAngles.indices) {
                val frac = sideAngles[i]
                val innerXLeft = cx - w * (0.20f + frac * 0.08f)
                val innerXRight = cx + w * (0.20f + frac * 0.08f)
                val innerY = cy + h * (0.04f + frac * 0.06f)
                val outerY = (cy + h * (0.14f + frac * 0.44f)).coerceAtMost(h * 1.02f)
                val sw = (1.6f + frac * 3.8f) * (0.6f + qIntensity * 0.8f)

                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.Transparent, streakTint.copy(alpha = streakAlpha * (0.55f + frac * 0.45f)), Color.Transparent),
                        start = Offset(innerXLeft, innerY),
                        end = Offset(0f, outerY)
                    ),
                    start = Offset(innerXLeft, innerY),
                    end = Offset(0f, outerY),
                    strokeWidth = sw,
                    cap = StrokeCap.Round
                )
                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.Transparent, streakTint.copy(alpha = streakAlpha * (0.55f + frac * 0.45f)), Color.Transparent),
                        start = Offset(innerXRight, innerY),
                        end = Offset(w, outerY)
                    ),
                    start = Offset(innerXRight, innerY),
                    end = Offset(w, outerY),
                    strokeWidth = sw,
                    cap = StrokeCap.Round
                )
            }
        }

        if (edgeAlpha > 0.02f) {
            val bandW = w * (if (nitroActive) 0.18f else 0.14f)
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(edgeTint.copy(alpha = edgeAlpha), Color.Transparent),
                    startX = 0f,
                    endX = bandW
                ),
                size = Size(bandW, h)
            )
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, edgeTint.copy(alpha = edgeAlpha)),
                    startX = w - bandW,
                    endX = w
                ),
                topLeft = Offset(w - bandW, 0f),
                size = Size(bandW, h)
            )
        }
    }
}

@Composable
private fun CircularNitroButton(
    nitroNormalized: Float,
    nitroActive: Boolean,
    nitroReady: Boolean,
    onClick: () -> Unit,
    onHeldChanged: ((Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val clamped = nitroNormalized.coerceIn(0f, 1f)
    val glowAlpha by animateFloatAsState(
        targetValue = when {
            nitroActive -> 0.92f
            nitroReady -> 0.62f
            else -> 0.16f
        },
        animationSpec = spring(stiffness = 280f, dampingRatio = 0.80f),
        label = "nitro_btn_glow"
    )
    val latestOnHeld = rememberUpdatedState(onHeldChanged)
    val latestOnClick = rememberUpdatedState(onClick)
    val gestureMod = Modifier.pointerInput(onHeldChanged != null) {
        awaitPointerEventScope {
            var trackedId: PointerId? = null
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    if (trackedId == null) {
                        val down = event.changes.firstOrNull { !it.previousPressed && it.pressed && !it.isConsumed }
                        if (down != null) {
                            down.consume()
                            trackedId = down.id
                            val heldCb = latestOnHeld.value
                            if (heldCb != null) heldCb(true) else latestOnClick.value()
                        }
                    } else {
                        val tracked = event.changes.firstOrNull { it.id == trackedId }
                        if (tracked == null || !tracked.pressed) {
                            tracked?.consume()
                            trackedId = null
                            latestOnHeld.value?.invoke(false)
                        } else {
                            tracked.consume()
                        }
                    }
                }
            } finally {
                if (trackedId != null) {
                    latestOnHeld.value?.invoke(false)
                }
            }
        }
    }
    Box(
        modifier = modifier
            .size(82.dp)
            .clip(CircleShape)
            .then(gestureMod)
            .semantics { contentDescription = "Nitro" },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.5f
            val outerR = minOf(w, h) * 0.48f

            // Soft cyan ambient glow halo behind ready/active button
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF00E5FF).copy(alpha = glowAlpha * 0.42f),
                        Color(0xFF00B4D8).copy(alpha = glowAlpha * 0.16f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = outerR * 1.18f
                ),
                radius = outerR * 1.18f,
                center = Offset(cx, cy)
            )

            // Dark translucent glassmorphic circular base
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xCC0D1B2A),
                        Color(0xAA071019)
                    ),
                    center = Offset(cx, cy - outerR * 0.25f),
                    radius = outerR
                ),
                radius = outerR * 0.92f,
                center = Offset(cx, cy)
            )

            // Subtle perimeter tick marks around inner bezel (dashboard tachometer detail!)
            val tickCount = 24
            for (i in 0 until tickCount) {
                val a = (i * (360f / tickCount) - 90f) * (PI.toFloat() / 180f)
                val innerT = outerR * if (i % 6 == 0) 0.67f else 0.72f
                val outerT = outerR * 0.77f
                val filledTick = (i.toFloat() / tickCount) <= clamped
                drawLine(
                    color = if (filledTick) Color(0xFF7BE8FF).copy(alpha = 0.78f) else Color.White.copy(alpha = 0.18f),
                    start = Offset(cx + cos(a) * innerT, cy + sin(a) * innerT),
                    end = Offset(cx + cos(a) * outerT, cy + sin(a) * outerT),
                    strokeWidth = if (i % 6 == 0) 2.2f else 1.2f,
                    cap = StrokeCap.Round
                )
            }

            // Recessed background track arc
            val arcInset = outerR * 0.16f
            val arcSize = Size((outerR - arcInset) * 2f, (outerR - arcInset) * 2f)
            val arcTopLeft = Offset(cx - (outerR - arcInset), cy - (outerR - arcInset))
            drawArc(
                color = Color.White.copy(alpha = 0.16f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = 4.6.dp.toPx(), cap = StrokeCap.Round)
            )

            // Dynamic glowing cyan-blue radial progress arc (0% -> 100%)
            if (clamped > 0.01f) {
                val sweep = clamped * 360f
                drawArc(
                    color = Color(0xFF00D4FF).copy(alpha = 0.34f + glowAlpha * 0.25f),
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = 9.0.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    brush = Brush.sweepGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0xFF0096C7),
                            0.45f to Color(0xFF22D3EE),
                            0.85f to Color(0xFFA5F3FC),
                            1.0f to Color(0xFF0096C7)
                        ),
                        center = Offset(cx, cy)
                    ),
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = 4.6.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Crisp micro rim border
            drawCircle(
                color = if (nitroActive) Color.White.copy(alpha = 0.92f) else Color.White.copy(alpha = 0.34f),
                radius = outerR * 0.93f,
                center = Offset(cx, cy),
                style = Stroke(width = 1.2.dp.toPx())
            )
        }

        // Luminous centered flame icon
        Icon(
            imageVector = Icons.Filled.LocalFireDepartment,
            contentDescription = null,
            tint = when {
                nitroActive -> Color.White
                nitroReady -> Color(0xFF7BE8FF)
                else -> Color.White.copy(alpha = 0.48f)
            },
            modifier = Modifier.size(30.dp)
        )
    }
}

@Composable
private fun SteeringTouchLayer(
    isCombatMode: Boolean,
    onSteerLeftChanged: (Boolean) -> Unit,
    onSteerRightChanged: (Boolean) -> Unit,
    onBrakeChanged: (Boolean) -> Unit,
    onDriftChanged: (Boolean) -> Unit,
    onCycleBagSlot: (Int) -> Unit,
    onFirePowerUp: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val curLeft by rememberUpdatedState(onSteerLeftChanged)
    val curRight by rememberUpdatedState(onSteerRightChanged)
    val curBrake by rememberUpdatedState(onBrakeChanged)
    val curDrift by rememberUpdatedState(onDriftChanged)
    val curCycle by rememberUpdatedState(onCycleBagSlot)
    val curFire by rememberUpdatedState(onFirePowerUp)
    val density = LocalDensity.current
    val swipeThresholdPx = with(density) { 34.dp.toPx() }.coerceAtLeast(36f)

    var brakeIndicator by remember { mutableStateOf(false) }
    var driftIndicator by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            curLeft(false)
            curRight(false)
            curBrake(false)
            curDrift(false)
        }
    }

    Box(
        modifier = modifier
            .pointerInput(isCombatMode) {
                awaitPointerEventScope {
                    // role: -1 = left steer, 0 = middle brake, 1 = right steer
                    val pointerRole = HashMap<PointerId, Int>()
                    val steerOrder = ArrayList<PointerId>()
                    val ignoredIds = HashSet<PointerId>()
                    var lastLeft = false
                    var lastRight = false
                    var lastBrake = false
                    var lastDrift = false
                    var swipeId: PointerId? = null
                    var swipeStart = Offset.Zero
                    var swipeFired = false

                    fun zoneForX(x: Float, width: Float): Int {
                        val norm = (x / width.coerceAtLeast(1f)).coerceIn(0f, 1f)
                        return when {
                            norm < 0.36f -> -1
                            norm > 0.64f -> 1
                            else -> 0
                        }
                    }

                    fun emitControls() {
                        var l = false
                        var r = false
                        var drift = false
                        val primaryId = steerOrder.firstOrNull { pointerRole[it] == -1 || pointerRole[it] == 1 }
                        if (primaryId != null) {
                            val primaryRole = pointerRole[primaryId] ?: 0
                            if (primaryRole == -1) l = true else if (primaryRole == 1) r = true
                            val oppositeRole = -primaryRole
                            drift = steerOrder.any { pointerRole[it] == oppositeRole }
                        }
                        val brk = pointerRole.values.any { it == 0 }

                        if (l != lastLeft) {
                            lastLeft = l
                            curLeft(l)
                        }
                        if (r != lastRight) {
                            lastRight = r
                            curRight(r)
                        }
                        if (brk != lastBrake) {
                            lastBrake = brk
                            brakeIndicator = brk
                            curBrake(brk)
                        }
                        if (drift != lastDrift) {
                            lastDrift = drift
                            driftIndicator = drift
                            curDrift(drift)
                        }
                    }

                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val widthF = size.width.coerceAtLeast(1).toFloat()

                            for (change in event.changes) {
                                val id = change.id
                                if (!change.pressed) {
                                    ignoredIds.remove(id)
                                    pointerRole.remove(id)
                                    steerOrder.remove(id)
                                    if (id == swipeId) {
                                        swipeId = null
                                        swipeFired = false
                                    }
                                    continue
                                }

                                if (id in ignoredIds) continue

                                if (!change.previousPressed && change.pressed) {
                                    if (change.isConsumed) {
                                        // Button or Power-Up bag above claimed this finger
                                        ignoredIds.add(id)
                                        continue
                                    }
                                    val role = zoneForX(change.position.x, widthF)
                                    pointerRole[id] = role
                                    if (role != 0 && id !in steerOrder) {
                                        steerOrder.add(id)
                                    }
                                    if (isCombatMode && swipeId == null && role != 0) {
                                        swipeId = id
                                        swipeStart = change.position
                                        swipeFired = false
                                    }
                                    change.consume()
                                } else if (id in pointerRole) {
                                    val prevRole = pointerRole[id] ?: 0
                                    val nextRole = zoneForX(change.position.x, widthF)
                                    if (nextRole != prevRole) {
                                        pointerRole[id] = nextRole
                                        if (nextRole == 0) {
                                            steerOrder.remove(id)
                                        } else if (id !in steerOrder) {
                                            steerOrder.add(id)
                                        }
                                    }
                                    if (isCombatMode && !swipeFired && id == swipeId) {
                                        val dx = change.position.x - swipeStart.x
                                        val dy = change.position.y - swipeStart.y
                                        val adx = kotlin.math.abs(dx)
                                        val ady = kotlin.math.abs(dy)
                                        if (maxOf(adx, ady) >= swipeThresholdPx) {
                                            swipeFired = true
                                            if (ady >= adx) {
                                                curFire(dy < 0f)
                                            } else {
                                                curCycle(if (dx > 0f) 1 else -1)
                                            }
                                        }
                                    }
                                }
                            }
                            emitControls()
                        }
                    } finally {
                        if (lastLeft) curLeft(false)
                        if (lastRight) curRight(false)
                        if (lastBrake) curBrake(false)
                        if (lastDrift) curDrift(false)
                    }
                }
            }
    ) {
        // Subtle non-blocking status pill when middle-screen Brake or opposite-side Handbrake is active
        if (brakeIndicator || driftIndicator) {
            val isDrift = driftIndicator
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 64.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (isDrift) SignalCyan.copy(alpha = 0.28f) else CrimsonAlert.copy(alpha = 0.34f)
                    )
                    .border(
                        width = 1.dp,
                        color = if (isDrift) SignalCyan.copy(alpha = 0.85f) else RaceOrange.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(10.dp)
                    )
                    .padding(horizontal = 14.dp, vertical = 4.dp)
                    .testTag("race_touch_brake_drift_indicator")
            ) {
                Text(
                    text = if (isDrift) "FREIO DE MÃO" else "FREIO",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        fontStyle = FontStyle.Italic,
                        letterSpacing = 1.2.sp,
                        shadow = HudStrokeShadow
                    ),
                    color = if (isDrift) Color(0xFFE0FAFF) else Color.White
                )
            }
        }
    }
}

