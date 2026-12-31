package com.example.showroom.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Garage
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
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
    onNitroHeldChanged: ((Boolean) -> Unit)? = null,
    onOpenOptions: () -> Unit = {},
    motionBlurEnabled: Boolean = true,
    motionBlurStrength: Float = 0.75f,
    rearViewMirrorEnabled: Boolean = true,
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

        // 1d. Full-screen multi-touch steering + combat-swipe layer INSIDE Compose!
        // Because buttons below (Pause, Camera, AUTO, Brake/Drift, Nitro, Power-Up bag)
        // sit ABOVE this layer and consume their own down events, Android dispatches ALL
        // simultaneous fingers through this single Compose pointer tree so steering works
        // cleanly while holding Nitro, Brake, or Drift!
        if (!isPaused && !hud.isFinished && !hud.isCrashing) {
            SteeringTouchLayer(
                isCombatMode = hud.isCombatMode,
                onSteerLeftChanged = onSteerLeftChanged,
                onSteerRightChanged = onSteerRightChanged,
                onCycleBagSlot = onCycleBagSlot,
                onFirePowerUp = onFirePowerUp,
                modifier = Modifier.fillMaxSize()
            )
        }

        // 2. TOP-LEFT: Floating Italic Speedometer + Curved Segmented RPM Bar + Square Gear Box
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 22.dp, top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            // Bold italic white outlined speed + KM/H floating cleanly over sky
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.padding(start = 18.dp)
            ) {
                Text(
                    text = "${hud.speedKmh}",
                    fontFamily = JetBrainsMonoFont,
                    fontSize = 44.sp,
                    lineHeight = 40.sp,
                    fontWeight = FontWeight.Black,
                    fontStyle = FontStyle.Italic,
                    color = Color.White,
                    style = MaterialTheme.typography.displayLarge.copy(shadow = HudStrokeShadow)
                )
                Text(
                    text = "KM/H",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontStyle = FontStyle.Italic,
                        shadow = HudStrokeShadow
                    ),
                    color = Color.White,
                    modifier = Modifier.padding(bottom = 5.dp)
                )
            }

            // Sweeping curved parallelogram segmented RPM gauge + small white-bordered Gear Box
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CurvedSegmentedRpmBar(
                    rpmNormalized = hud.rpmNormalized,
                    nitroNormalized = animNitro,
                    nitroActive = hud.nitroActive,
                    modifier = Modifier.size(width = 182.dp, height = 38.dp)
                )

                // Crisp dark rounded-square Gear box with white outline (exact reference match!)
                Box(
                    modifier = Modifier
                        .offset(y = 2.dp)
                        .size(width = 34.dp, height = 34.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xD8151921))
                        .border(2.dp, Color.White.copy(alpha = 0.92f), RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = hud.gear,
                        fontFamily = JetBrainsMonoFont,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontStyle = FontStyle.Italic,
                        color = if (hud.nitroActive) SignalCyan else Color.White
                    )
                }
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

            // Flanking Camera circle button (right of mirror)
            IconButton(
                onClick = onSwitchCamera,
                modifier = Modifier
                    .offset(x = mirrorLeftDp + mirrorWidthDp + 12.dp, y = mirrorTopDp + (mirrorHeightDp * 0.14f))
                    .size(54.dp)
                    .testTag("race_camera_button")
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
                        imageVector = Icons.Filled.Videocam,
                        contentDescription = stringResource(R.string.cd_switch_camera),
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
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
                        .clip(RoundedCornerShape(8.dp))
                        .background(AsphaltObsidian.copy(alpha = 0.85f))
                        .border(1.5.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    for (idx in 1..5) {
                        val lit = idx <= hud.countdownLights
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(if (lit) CrimsonAlert else Color(0xFF2B2E36))
                                .border(1.dp, if (lit) RaceAmber else SteelBorder, CircleShape)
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

        // 4. TOP-RIGHT: Floating Position (1°/4) + Completion % + TIME + Live Vertical Leaderboard + Minimal Track Outline
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 18.dp, top = 8.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top telemetry line (Position + % on left, TIME + Clock on right — zero box!)
            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.Top) {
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
                        Column(horizontalAlignment = Alignment.Start) {
                            Text(
                                text = "°",
                                fontSize = 14.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.Black,
                                fontStyle = FontStyle.Italic,
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge.copy(shadow = HudStrokeShadow)
                            )
                            Text(
                                text = "/${hud.totalRacers}",
                                fontFamily = JetBrainsMonoFont,
                                fontSize = 13.sp,
                                lineHeight = 13.sp,
                                fontWeight = FontWeight.Bold,
                                fontStyle = FontStyle.Italic,
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium.copy(shadow = HudStrokeShadow)
                            )
                        }
                    }
                    Text(
                        text = "${hud.raceCompletionPct}%",
                        fontFamily = JetBrainsMonoFont,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontStyle = FontStyle.Italic,
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall.copy(shadow = HudStrokeShadow)
                    )
                }

                // Right: TIME label + live clock
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Text(
                        text = "TIME",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontStyle = FontStyle.Italic,
                        letterSpacing = 0.8.sp,
                        color = Color.White.copy(alpha = 0.9f),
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

            // Minimal floating track outline beside the live vertical leaderboard
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                MinimalTrackOutline(
                    outline = hud.minimapOutline,
                    cars = hud.minimapCars,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(width = 58.dp, height = 74.dp)
                )

                // Exact vertical smoked-bar leaderboard (compact window for 12-racer grid!)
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
                    // Subtle compact lap indicator right under leaderboard
                    Text(
                        text = "${stringResource(R.string.label_lap)} ${hud.lap}/${hud.totalLaps}" +
                            (if (hud.totalDriftScore > 0) " • ${hud.totalDriftScore} PTS" else ""),
                        fontFamily = JetBrainsMonoFont,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontStyle = FontStyle.Italic,
                        color = Color.White.copy(alpha = 0.86f),
                        style = MaterialTheme.typography.labelSmall.copy(shadow = HudStrokeShadow),
                        modifier = Modifier
                            .align(Alignment.End)
                            .padding(top = 2.dp, end = 2.dp)
                    )
                    if (showFpsCounter) {
                        Text(
                            text = "$fpsValue FPS",
                            fontFamily = JetBrainsMonoFont,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (fpsValue >= 50) TrackGreen else if (fpsValue >= 30) RaceAmber else CrimsonAlert,
                            style = MaterialTheme.typography.labelSmall.copy(shadow = HudStrokeShadow),
                            modifier = Modifier
                                .align(Alignment.End)
                                .padding(top = 2.dp, end = 2.dp)
                                .testTag("hud_fps_counter")
                        )
                    }
                }
            }
        }

        // 5. BOTTOM-LEFT: Clean discrete dark translucent MAN / AUTO pill (no arrow clutter!)
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 18.dp, bottom = 16.dp)
                .size(width = 54.dp, height = 48.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (hud.autoThrottle) Color(0x66102A24) else Color(0x6612161C))
                .border(
                    width = 1.dp,
                    color = if (hud.autoThrottle) SignalCyan.copy(alpha = 0.52f) else Color.White.copy(alpha = 0.28f),
                    shape = RoundedCornerShape(10.dp)
                )
                .clickable(onClick = onToggleAutoThrottle)
                .testTag("race_auto_throttle_toggle"),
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
                color = if (hud.autoThrottle) SignalCyan else Color.White.copy(alpha = 0.82f)
            )
        }

        // 5b. BOTTOM-CENTER: Ergonomic dual-action Brake / Drift touch button (1x hold = FREIO, 2x tap+hold = DRIFT)
        if (!isPaused && hud.isRaceStarted && !hud.isFinished && !hud.isCrashing) {
            CenterBrakeDriftButton(
                onBrakeChanged = onBrakeChanged,
                onDriftChanged = onDriftChanged,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp)
                    .testTag("race_center_brake_drift_button")
            )
        }

        // 6. BOTTOM-RIGHT: Sleek Circular Radial Nitro Button with tick ring, cyan progress arc & glowing flame
        CircularNitroButton(
            nitroNormalized = animNitro,
            nitroActive = hud.nitroActive,
            nitroReady = nitroReady,
            onClick = onNitroTap,
            onHeldChanged = onNitroHeldChanged,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 14.dp)
                .testTag("race_nitro_button")
        )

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

        // 8. Race Finish Podium & Technical Telemetry Overlay
        AnimatedVisibility(
            visible = hud.isFinished,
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
                val totalHits = hud.carCollisionsCount + hud.wallHitsCount
                Column(
                    modifier = Modifier
                        .widthIn(max = 460.dp)
                        .fillMaxWidth(0.92f)
                        .clip(chamferShape(24f))
                        .background(CarbonPanelGlass)
                        .border(2.dp, TrackGreen, chamferShape(24f))
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.EmojiEvents,
                        contentDescription = null,
                        tint = RaceAmber,
                        modifier = Modifier.size(34.dp)
                    )
                    Text(
                        text = stringResource(R.string.label_finish_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = TrackGreen
                    )
                    Text(
                        text = "${hud.position}º / ${hud.totalRacers}",
                        style = MaterialTheme.typography.displayLarge.copy(fontSize = 38.sp),
                        color = TelemetryWhite
                    )
                    // Technical telemetry grid
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(chamferShape(12f))
                            .background(Color(0x8810161F))
                            .border(1.dp, Color(0x44FFFFFF), chamferShape(12f))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("TEMPO TOTAL", fontFamily = JetBrainsMonoFont, fontSize = 10.sp, color = Color(0xFF94A3B8))
                            Text(
                                if (hud.totalRaceTimeMs > 0L) formatLapTime(hud.totalRaceTimeMs) else "--:--",
                                fontFamily = JetBrainsMonoFont, fontSize = 11.sp, color = TelemetryWhite
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("MELHOR VOLTA", fontFamily = JetBrainsMonoFont, fontSize = 10.sp, color = Color(0xFF94A3B8))
                            Text(
                                hud.bestLapTimeMs?.let(::formatLapTime) ?: "--:--",
                                fontFamily = JetBrainsMonoFont, fontSize = 11.sp, color = RaceAmber
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("DRIFT SCORE", fontFamily = JetBrainsMonoFont, fontSize = 10.sp, color = Color(0xFF94A3B8))
                            Text("${hud.totalDriftScore} PTS", fontFamily = JetBrainsMonoFont, fontSize = 11.sp, color = SignalCyan)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("BATIDAS SOFRIDAS", fontFamily = JetBrainsMonoFont, fontSize = 10.sp, color = Color(0xFF94A3B8))
                            Text(
                                "$totalHits (${hud.carCollisionsCount} CARRO / ${hud.wallHitsCount} MURO)",
                                fontFamily = JetBrainsMonoFont, fontSize = 11.sp,
                                color = if (totalHits == 0) TrackGreen else Color(0xFFF97316)
                            )
                        }
                        if (hud.isCombatMode) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("POWER-UPS COLETADOS", fontFamily = JetBrainsMonoFont, fontSize = 10.sp, color = Color(0xFF94A3B8))
                                Text("${hud.powerUpsCollectedCount}", fontFamily = JetBrainsMonoFont, fontSize = 11.sp, color = Color(0xFF38BDF8))
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("ACERTOS POWER-UP", fontFamily = JetBrainsMonoFont, fontSize = 10.sp, color = Color(0xFF94A3B8))
                                Text(
                                    "${hud.powerUpHitsDealtCount} FEITOS / ${hud.powerUpHitsTakenCount} RECEB.",
                                    fontFamily = JetBrainsMonoFont, fontSize = 11.sp, color = RaceAmber
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MotorsportPrimaryButton(
                            text = stringResource(R.string.action_restart),
                            icon = Icons.Filled.Replay,
                            onClick = onRestart,
                            testTag = "finish_restart_button",
                            isFocused = finishFocusedIndex == 0,
                            modifier = Modifier.weight(1f)
                        )
                        MotorsportSecondaryButton(
                            text = "GARAGEM",
                            icon = Icons.Filled.Garage,
                            onClick = onReturnGarage,
                            testTag = "finish_garage_button",
                            isFocused = finishFocusedIndex == 1,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CurvedSegmentedRpmBar(
    rpmNormalized: Float,
    nitroNormalized: Float,
    nitroActive: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val segments = 10
        val litCount = (rpmNormalized.coerceIn(0f, 1f) * segments).roundToInt().coerceIn(1, segments)

        // Outer swept parallelogram track matching the exact Combat Road curved tach silhouette
        val trackPath = Path().apply {
            moveTo(0f, h * 0.90f)
            lineTo(w * 0.14f, h * 0.22f)
            lineTo(w * 0.99f, h * 0.14f)
            lineTo(w * 0.94f, h * 0.68f)
            lineTo(w * 0.14f, h * 0.72f)
            close()
        }
        drawPath(trackPath, color = Color(0x99181D24))
        drawPath(trackPath, color = Color.White.copy(alpha = 0.85f), style = Stroke(width = 2.dp.toPx()))

        // 10 slanted inner RPM segments (green -> yellow/amber -> red)
        val startX = w * 0.15f
        val endX = w * 0.94f
        val segSpan = (endX - startX) / segments
        val gap = segSpan * 0.15f
        val skew = w * 0.036f
        for (i in 0 until segments) {
            val x0 = startX + i * segSpan + gap * 0.5f
            val x1 = x0 + segSpan - gap
            val topY = h * (0.28f - (i.toFloat() / segments) * 0.06f)
            val botY = h * (0.64f - (i.toFloat() / segments) * 0.04f)
            val p = Path().apply {
                moveTo(x0, botY)
                lineTo(x0 + skew, topY)
                lineTo(x1 + skew, topY)
                lineTo(x1, botY)
                close()
            }
            val isLit = i < litCount
            val segColor = when {
                !isLit -> Color(0x66404952)
                nitroActive -> SignalCyan
                i >= 8 -> Color(0xFFFF3B30)
                i >= 6 -> Color(0xFFFACC15)
                else -> Color(0xFF22C55E)
            }
            drawPath(p, color = segColor)
        }

        // Sleek integrated cyan/teal nitro trim hugging the bottom lip (exact visual match!)
        val nitroEndX = startX + (endX - startX) * nitroNormalized.coerceIn(0f, 1f)
        drawLine(
            color = if (nitroActive) Color.White else SignalCyan,
            start = Offset(w * 0.04f, h * 0.88f),
            end = Offset(nitroEndX.coerceAtLeast(w * 0.05f), h * 0.72f),
            strokeWidth = 2.6.dp.toPx(),
            cap = StrokeCap.Round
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
        // Subtle crisp outline tracing the exact GL stencil-masked trapezoid mirror
        Canvas(
            modifier = Modifier
                .width(mirrorWidthDp)
                .height(mirrorHeightDp)
        ) {
            val w = size.width
            val h = size.height
            val trapPath = Path().apply {
                moveTo(w * 0.08f, h * 0.02f)
                lineTo(w * 0.92f, h * 0.02f)
                lineTo(w * 0.99f, h * 0.98f)
                lineTo(w * 0.01f, h * 0.98f)
                close()
            }
            drawPath(trapPath, color = Color(0xAA0D1116), style = Stroke(width = 2.2.dp.toPx()))
            drawPath(trapPath, color = Color.White.copy(alpha = 0.58f), style = Stroke(width = 1.0.dp.toPx()))
        }

        // Compact 5-segment slanted INTEGRITY bar centered cleanly below the trapezoid mirror
        if (showIntegrityBar) {
            Spacer(modifier = Modifier.height(6.dp))
            val segs = 5
            val activeCount = ((health / 100f).coerceIn(0f, 1f) * segs).let { raw ->
                if (health > 1f) kotlin.math.ceil(raw).toInt().coerceIn(1, segs) else 0
            }
            val fillCol = when {
                repairAuraActive -> Color(0xFF4ADE80)
                activeCount >= 3 -> Color(0xFF2DD4BF)
                activeCount == 2 -> Color(0xFFFACC15)
                else -> Color(0xFFFF3B4E)
            }
            Canvas(
                modifier = Modifier
                    .width(mirrorWidthDp * 0.44f)
                    .height(9.dp)
                    .testTag("mirror_health_leds")
            ) {
                val w = size.width
                val h = size.height
                val skew = h * 0.55f
                val track = Path().apply {
                    moveTo(skew, 0f)
                    lineTo(w, 0f)
                    lineTo(w - skew, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(track, color = Color(0xB30F172A))
                val innerSpan = (w - skew * 1.4f) / segs
                for (i in 0 until segs) {
                    val x0 = skew * 0.7f + i * innerSpan + 2f
                    val x1 = x0 + innerSpan - 4f
                    val seg = Path().apply {
                        moveTo(x0 + skew * 0.35f, 2f)
                        lineTo(x1 + skew * 0.35f, 2f)
                        lineTo(x1 - skew * 0.35f, h - 2f)
                        lineTo(x0 - skew * 0.35f, h - 2f)
                        close()
                    }
                    drawPath(seg, color = if (i < activeCount) fillCol else Color(0x44334155))
                }
                drawPath(track, color = Color(0xFF0A0D12), style = Stroke(width = 1.6.dp.toPx()))
                drawPath(track, color = Color.White.copy(alpha = 0.65f), style = Stroke(width = 0.7.dp.toPx()))
            }
            Text(
                text = "INTEGRITY",
                fontSize = 8.5.sp,
                fontWeight = FontWeight.ExtraBold,
                fontStyle = FontStyle.Italic,
                letterSpacing = 1.1.sp,
                color = Color.White.copy(alpha = 0.92f),
                style = MaterialTheme.typography.labelSmall.copy(shadow = HudStrokeShadow),
                modifier = Modifier.padding(top = 1.dp)
            )
        }
    }
}

@Composable
private fun LeaderboardStripRow(entry: LeaderboardEntry) {
    val badgeColor = RankBadgePalette.getOrElse(entry.rank - 1) { Color(0xFF6366F1) }
    Row(
        modifier = Modifier
            .width(142.dp)
            .height(20.dp)
            .background(
                if (entry.isPlayer) Color(0xCC2A1A10) else Color(0x9E20232A)
            )
            .then(
                if (entry.isPlayer) Modifier.border(0.8.dp, RaceOrange.copy(alpha = 0.9f))
                else Modifier
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Colored numeric rank square badge
        Box(
            modifier = Modifier
                .size(20.dp)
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
        // Tiny crisp checkered flag marker matching screenshot right edge
        CheckeredFlagIcon(
            modifier = Modifier
                .padding(end = 3.dp)
                .size(width = 14.dp, height = 10.dp)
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
                color = Color(0xEE111318),
                style = Stroke(width = 6.8f / maxOf(size.width, 1f))
            )
            drawPath(
                cachedPath,
                color = Color.White.copy(alpha = 0.92f),
                style = Stroke(width = 3.2f / maxOf(size.width, 1f))
            )
        }
        cars.forEach { dot ->
            if (!dot.isPlayer) {
                drawCircle(
                    color = Color(0xFF38BDF8),
                    radius = 3.0f,
                    center = Offset(dot.x * size.width, dot.y * size.height)
                )
            }
        }
        cars.lastOrNull { it.isPlayer }?.let { player ->
            drawCircle(
                color = Color.White,
                radius = 5.5f,
                center = Offset(player.x * size.width, player.y * size.height)
            )
            drawCircle(
                color = CrimsonAlert,
                radius = 3.4f,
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
    val targetIntensity = if (nitroActive) maxOf(speedFactor, 0.90f) else speedFactor
    if (targetIntensity <= 0.03f && !nitroActive) return

    val qIntensity = ((targetIntensity * 12f).toInt() / 12f).coerceIn(0f, 1f)
    val vigAlpha = (0.08f + qIntensity * 0.24f).coerceAtMost(0.34f)
    val edgeAlpha = (qIntensity * 0.09f + if (nitroActive) 0.14f else 0f).coerceAtMost(0.24f)
    val edgeTint = if (nitroActive) SignalCyan else RaceAmber
    val streakAlpha = (qIntensity * 0.14f + if (nitroActive) 0.10f else 0f).coerceAtMost(0.24f)
    val streakTint = if (nitroActive) Color(0xFF93E5FF) else Color(0xFFFFE4B5)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.52f
        val maxR = maxOf(w, h) * 0.80f

        drawRect(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to Color.Transparent,
                    0.54f to Color.Transparent,
                    0.85f to AsphaltObsidian.copy(alpha = vigAlpha * 0.52f),
                    1.0f to AsphaltObsidian.copy(alpha = vigAlpha)
                ),
                center = Offset(cx, cy),
                radius = maxR
            ),
            size = size
        )

        if (streakAlpha > 0.03f) {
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
            val bandW = w * 0.14f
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
private fun CenterBrakeDriftButton(
    onBrakeChanged: (Boolean) -> Unit,
    onDriftChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentOnBrake by rememberUpdatedState(onBrakeChanged)
    val currentOnDrift by rememberUpdatedState(onDriftChanged)
    // 0 = idle, 1 = brake (single press & hold), 2 = drift (double tap & hold)
    var activeMode by remember { mutableStateOf(0) }
    var lastDownMs by remember { mutableStateOf(0L) }

    val bgColor = when (activeMode) {
        1 -> CrimsonAlert.copy(alpha = 0.42f)
        2 -> SignalCyan.copy(alpha = 0.36f)
        else -> Color(0x5210141B)
    }
    val borderColor = when (activeMode) {
        1 -> RaceOrange.copy(alpha = 0.92f)
        2 -> SignalCyan.copy(alpha = 0.95f)
        else -> Color.White.copy(alpha = 0.28f)
    }
    val titleText = when (activeMode) {
        1 -> "FREIO"
        2 -> "DRIFT"
        else -> "FREIO"
    }
    val titleColor = when (activeMode) {
        1 -> Color.White
        2 -> Color(0xFFE0FAFF)
        else -> Color.White.copy(alpha = 0.86f)
    }
    val hintText = when (activeMode) {
        1 -> "SEGURAR: FREANDO"
        2 -> "DUPLO TOQUE: DRIFT"
        else -> "1× FREIO  •  2× DRIFT"
    }
    val hintColor = when (activeMode) {
        1 -> RaceAmber.copy(alpha = 0.95f)
        2 -> SignalCyan.copy(alpha = 0.95f)
        else -> Color.White.copy(alpha = 0.56f)
    }

    Box(
        modifier = modifier
            .size(width = 148.dp, height = 52.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .border(
                width = if (activeMode != 0) 2.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(14.dp)
            )
            .semantics {
                contentDescription = "Freio e Drift. Segure para frear ou toque duas vezes para fazer drift."
            }
            .pointerInput(Unit) {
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
                                    val now = SystemClock.uptimeMillis()
                                    val isDoubleTap = lastDownMs > 0L && (now - lastDownMs) <= 320L
                                    if (isDoubleTap) {
                                        lastDownMs = 0L
                                        activeMode = 2
                                        currentOnBrake(false)
                                        currentOnDrift(true)
                                    } else {
                                        lastDownMs = now
                                        activeMode = 1
                                        currentOnDrift(false)
                                        currentOnBrake(true)
                                    }
                                }
                            } else {
                                val tracked = event.changes.firstOrNull { it.id == trackedId }
                                if (tracked == null || !tracked.pressed) {
                                    tracked?.consume()
                                    trackedId = null
                                    activeMode = 0
                                    currentOnBrake(false)
                                    currentOnDrift(false)
                                } else {
                                    tracked.consume()
                                }
                            }
                        }
                    } finally {
                        if (trackedId != null) {
                            activeMode = 0
                            currentOnBrake(false)
                            currentOnDrift(false)
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = titleText,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Black,
                    fontStyle = FontStyle.Italic,
                    letterSpacing = 1.6.sp,
                    shadow = HudStrokeShadow
                ),
                color = titleColor
            )
            Text(
                text = hintText,
                fontFamily = JetBrainsMonoFont,
                fontSize = 7.8.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp,
                color = hintColor,
                maxLines = 1,
                overflow = TextOverflow.Clip
            )
        }
    }
}

@Composable
private fun SteeringTouchLayer(
    isCombatMode: Boolean,
    onSteerLeftChanged: (Boolean) -> Unit,
    onSteerRightChanged: (Boolean) -> Unit,
    onCycleBagSlot: (Int) -> Unit,
    onFirePowerUp: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val curLeft by rememberUpdatedState(onSteerLeftChanged)
    val curRight by rememberUpdatedState(onSteerRightChanged)
    val curCycle by rememberUpdatedState(onCycleBagSlot)
    val curFire by rememberUpdatedState(onFirePowerUp)
    val density = LocalDensity.current
    val swipeThresholdPx = with(density) { 34.dp.toPx() }.coerceAtLeast(36f)

    DisposableEffect(Unit) {
        onDispose {
            curLeft(false)
            curRight(false)
        }
    }

    Box(
        modifier = modifier
            .pointerInput(isCombatMode) {
                awaitPointerEventScope {
                    val steeringSideById = HashMap<PointerId, Boolean>() // true=left, false=right
                    val ignoredIds = HashSet<PointerId>()
                    var lastLeft = false
                    var lastRight = false
                    var swipeId: PointerId? = null
                    var swipeStart = Offset.Zero
                    var swipeFired = false

                    fun emitSteer() {
                        var l = false
                        var r = false
                        for (isLeft in steeringSideById.values) {
                            if (isLeft) l = true else r = true
                        }
                        if (l != lastLeft) {
                            lastLeft = l
                            curLeft(l)
                        }
                        if (r != lastRight) {
                            lastRight = r
                            curRight(r)
                        }
                    }

                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val halfW = size.width.coerceAtLeast(1) * 0.5f

                            for (change in event.changes) {
                                val id = change.id
                                if (!change.pressed) {
                                    ignoredIds.remove(id)
                                    steeringSideById.remove(id)
                                    if (id == swipeId) {
                                        swipeId = null
                                        swipeFired = false
                                    }
                                    continue
                                }

                                if (id in ignoredIds) continue

                                if (!change.previousPressed && change.pressed) {
                                    if (change.isConsumed) {
                                        // Button above this layer claimed this finger (Nitro/Brake/Pause/etc.)
                                        ignoredIds.add(id)
                                        continue
                                    }
                                    steeringSideById[id] = change.position.x < halfW
                                    if (isCombatMode && swipeId == null) {
                                        swipeId = id
                                        swipeStart = change.position
                                        swipeFired = false
                                    }
                                    change.consume()
                                } else if (id in steeringSideById) {
                                    steeringSideById[id] = change.position.x < halfW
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
                            emitSteer()
                        }
                    } finally {
                        if (lastLeft) curLeft(false)
                        if (lastRight) curRight(false)
                    }
                }
            }
    )
}

