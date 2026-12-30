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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Garage
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import kotlin.math.roundToInt
import kotlin.math.sin
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.showroom.engine.race.MinimapCarDot
import com.example.showroom.engine.race.RaceHudSnapshot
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

private fun formatLapTime(ms: Long): String {
    val totalSec = ms / 1000L
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    val hundredths = (ms % 1000L) / 10L
    return String.format(Locale.US, "%d:%02d.%02d", mins, secs, hundredths)
}

@Composable
fun RaceHudOverlay(
    hud: RaceHudSnapshot,
    isPaused: Boolean,
    onSteerLeftChanged: (Boolean) -> Unit,
    onSteerRightChanged: (Boolean) -> Unit,
    onBrakeChanged: (Boolean) -> Unit,
    onToggleAutoThrottle: () -> Unit,
    onNitroTap: () -> Unit,
    onSwitchCamera: () -> Unit,
    onTogglePause: () -> Unit,
    onRestart: () -> Unit,
    onReturnGarage: () -> Unit,
    onSelectBagSlot: (Int) -> Unit = {},
    onCycleBagSlot: (Int) -> Unit = {},
    onFirePowerUp: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val animNitro by animateFloatAsState(
        targetValue = hud.nitroNormalized.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = 280f, dampingRatio = 0.85f),
        label = "nitro_fill"
    )
    var steerLeftPressed by remember { mutableStateOf(false) }
    var steerRightPressed by remember { mutableStateOf(false) }
    var brakePressed by remember { mutableStateOf(false) }

    val cdSteerLeft = stringResource(R.string.cd_steer_left)
    val cdSteerRight = stringResource(R.string.cd_steer_right)
    val nitroReady = hud.nitroNormalized >= 0.16f

    // Crisp HUD micro-shake synced from collisionShake telemetry (zero 60Hz animation overhead!)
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
        // 1. Clean low-overhead peripheral speed vignette (zero 60Hz overdraw, zero sky streaks)
        SpeedMotionBlurOverlay(
            speedKmh = hud.speedKmh,
            nitroActive = hud.nitroActive,
            modifier = Modifier.fillMaxSize()
        )

        // 1b. Dramatic crimson/orange impact flash vignette on hard collision, mine, bolt or shellshock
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

        // 2. TOP-LEFT: GRID 2 Position Badge + Lap/Timer + AUTO toggle chip
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 18.dp, top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            // Slanted GRID 2 Position Badge with bold orange stripe
            Box(
                modifier = Modifier
                    .clip(slantButtonShape(18f))
                    .background(CarbonPanelGlass)
                    .border(1.5.dp, RaceOrange, slantButtonShape(18f))
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.padding(start = 14.dp, end = 16.dp, top = 4.dp, bottom = 5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(26.dp)
                            .background(RaceOrange)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${hud.position}º",
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = 29.sp,
                            lineHeight = 29.sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = RaceAmber
                    )
                    Text(
                        text = "/${hud.totalRacers}",
                        style = MaterialTheme.typography.labelMedium,
                        color = TelemetrySubtle,
                        modifier = Modifier.padding(bottom = 3.dp, start = 2.dp)
                    )
                }
            }

            // Lap & Monospace Telemetry Strip
            Column(
                modifier = Modifier
                    .clip(slantButtonShape(14f))
                    .background(CarbonPanelGlass)
                    .border(1.dp, SteelBorder.copy(alpha = 0.85f), slantButtonShape(14f))
                    .padding(horizontal = 14.dp, vertical = 5.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${stringResource(R.string.label_lap)} ${hud.lap}/${hud.totalLaps}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        ),
                        color = TelemetryWhite
                    )
                    Text(
                        text = formatLapTime(hud.currentLapTimeMs),
                        fontFamily = JetBrainsMonoFont,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = RaceAmber
                    )
                }
                hud.bestLapTimeMs?.let { best ->
                    Text(
                        text = "${stringResource(R.string.label_best_lap)} ${formatLapTime(best)}",
                        fontFamily = JetBrainsMonoFont,
                        fontSize = 9.sp,
                        color = TrackGreen
                    )
                }
            }

            // Compact AUTO-throttle toggle chip (>=48.dp touch target)
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .clip(slantButtonShape(12f))
                    .background(if (hud.autoThrottle) TrackGreen.copy(alpha = 0.22f) else CarbonPanelGlass)
                    .border(1.dp, if (hud.autoThrottle) TrackGreen else SteelBorder, slantButtonShape(12f))
                    .clickable(onClick = onToggleAutoThrottle)
                    .testTag("race_auto_throttle_toggle")
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (hud.autoThrottle) "${stringResource(R.string.label_auto_throttle)} ON" else "${stringResource(R.string.label_auto_throttle)} OFF",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (hud.autoThrottle) TrackGreen else TelemetrySubtle
                )
            }
        }

        // 3. TOP-CENTER: Starting Gantry Lights + Sector/Recovery Banner + Live Drift Pop-up
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (!hud.isRaceStarted) {
                Row(
                    modifier = Modifier
                        .clip(chamferShape(14f))
                        .background(AsphaltObsidian.copy(alpha = 0.90f))
                        .border(1.5.dp, RaceOrange.copy(alpha = 0.85f), chamferShape(14f))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    for (idx in 1..5) {
                        val lit = idx <= hud.countdownLights
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(if (lit) CrimsonAlert else Color(0xFF2B2E36))
                                .border(1.dp, if (lit) RaceAmber else SteelBorder, CircleShape)
                        )
                    }
                }
            } else {
                val bannerBorder = when {
                    hud.isRespawnGhost -> SignalCyan
                    hud.isOffTrack -> CrimsonAlert
                    else -> SteelBorder.copy(alpha = 0.78f)
                }
                val bannerTextColor = when {
                    hud.isRespawnGhost -> SignalCyan
                    hud.isOffTrack -> CrimsonAlert
                    else -> TelemetryWhite
                }
                val bannerText = when {
                    hud.isRespawnGhost -> stringResource(R.string.label_recovering)
                    hud.isOffTrack -> "FORA DA PISTA"
                    else -> hud.sectorName
                }
                Box(
                    modifier = Modifier
                        .clip(slantButtonShape(16f))
                        .background(CarbonPanelGlass.copy(alpha = 0.88f))
                        .border(1.2.dp, bannerBorder, slantButtonShape(16f))
                        .padding(horizontal = 18.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = bannerText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.6.sp
                        ),
                        color = bannerTextColor
                    )
                }
            }

            // Live Drift Points Popup
            AnimatedVisibility(
                visible = hud.isDrifting && hud.activeDriftPoints >= 20 && !hud.isCrashing,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Box(
                    modifier = Modifier
                        .clip(slantButtonShape(14f))
                        .background(
                            Brush.horizontalGradient(listOf(RaceOrange, RaceAmber))
                        )
                        .padding(horizontal = 16.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "+${hud.activeDriftPoints} DRIFT",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp
                        ),
                        color = AsphaltObsidian
                    )
                }
            }

            // Incoming Homing Energy Bolt alert (Combat Road only)
            AnimatedVisibility(
                visible = hud.isCombatMode && hud.incomingBoltWarning && !hud.isCrashing,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Box(
                    modifier = Modifier
                        .clip(slantButtonShape(14f))
                        .background(CrimsonAlert.copy(alpha = 0.90f))
                        .border(1.5.dp, Color.White, slantButtonShape(14f))
                        .padding(horizontal = 14.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "⚠ ${stringResource(R.string.label_incoming_bolt)}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.2.sp
                        ),
                        color = Color.White
                    )
                }
            }

            // Oil slick low-grip warning (Combat Road only)
            AnimatedVisibility(
                visible = hud.isCombatMode && hud.oilSlipActive && !hud.isCrashing,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Box(
                    modifier = Modifier
                        .clip(slantButtonShape(14f))
                        .background(Color(0xDD4C571E))
                        .border(1.2.dp, Color(0xFFD9F99D), slantButtonShape(14f))
                        .padding(horizontal = 14.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = stringResource(R.string.label_oil_slip),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.1.sp
                        ),
                        color = Color(0xFFECFCCB)
                    )
                }
            }

            // Target Lock-On pill for Machine Gun (within 100m ahead, Combat Road only)
            AnimatedVisibility(
                visible = hud.isCombatMode && hud.lockedRivalDistM > 0 && !hud.incomingBoltWarning && !hud.oilSlipActive && !hud.isCrashing,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Box(
                    modifier = Modifier
                        .clip(slantButtonShape(12f))
                        .background(AsphaltObsidian.copy(alpha = 0.80f))
                        .border(1.dp, Color(0xFFFACC15), slantButtonShape(12f))
                        .padding(horizontal = 12.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "${stringResource(R.string.label_target_lock)} • ${hud.lockedRivalDistM}m",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color(0xFFFACC15)
                    )
                }
            }

            // Combat action toast (Combat Road only: NITRO 100%, SHELLSHOCK, MINA +150m, NOCAUTE!)
            AnimatedVisibility(
                visible = hud.isCombatMode && hud.combatToast.isNotEmpty() && !hud.isCrashing,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Box(
                    modifier = Modifier
                        .clip(slantButtonShape(14f))
                        .background(CarbonPanelGlass.copy(alpha = 0.92f))
                        .border(1.5.dp, SignalCyan, slantButtonShape(14f))
                        .padding(horizontal = 14.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = hud.combatToast,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.2.sp
                        ),
                        color = TelemetryWhite
                    )
                }
            }
        }

        // 4. TOP-RIGHT: Interlagos Vector Minimap + Pause & Camera Buttons
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 16.dp, top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            InterlagosMinimap(
                outline = hud.minimapOutline,
                cars = hud.minimapCars,
                modifier = Modifier
                    .size(width = 96.dp, height = 74.dp)
                    .clip(chamferShape(12f))
                    .background(AsphaltObsidian.copy(alpha = 0.70f))
                    .border(1.dp, RaceOrange.copy(alpha = 0.55f), chamferShape(12f))
                    .padding(6.dp)
            )

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                IconButton(
                    onClick = onTogglePause,
                    modifier = Modifier.testTag("race_pause_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(chamferShape(10f))
                            .background(CarbonPanelGlass)
                            .border(1.dp, SteelBorder, chamferShape(10f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Pause,
                            contentDescription = stringResource(R.string.cd_pause_race),
                            tint = TelemetryWhite,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onSwitchCamera,
                    modifier = Modifier.testTag("race_camera_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(chamferShape(10f))
                            .background(CarbonPanelGlass)
                            .border(1.dp, SteelBorder, chamferShape(10f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Videocam,
                            contentDescription = stringResource(R.string.cd_switch_camera),
                            tint = RaceAmber,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // 5. BOTTOM-LEFT: Dedicated GRID 2 Virtual Steering Pads (Left / Right)
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 18.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val leftActive = steerLeftPressed || hud.steerVisual < -0.25f
            val rightActive = steerRightPressed || hud.steerVisual > 0.25f

            Box(
                modifier = Modifier
                    .size(width = 78.dp, height = 68.dp)
                    .clip(slantButtonShape(16f))
                    .background(
                        if (leftActive) RaceOrange.copy(alpha = 0.42f) else CarbonPanelGlass.copy(alpha = 0.72f)
                    )
                    .border(
                        width = if (leftActive) 2.dp else 1.5.dp,
                        color = if (leftActive) RaceAmber else SteelBorder.copy(alpha = 0.9f),
                        shape = slantButtonShape(16f)
                    )
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            steerLeftPressed = true
                            onSteerLeftChanged(true)
                            waitForUpOrCancellation()
                            steerLeftPressed = false
                            onSteerLeftChanged(false)
                        }
                    }
                    .semantics { contentDescription = cdSteerLeft }
                    .testTag("race_steer_left_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.ChevronLeft,
                    contentDescription = null,
                    tint = if (leftActive) RaceAmber else TelemetryWhite.copy(alpha = 0.88f),
                    modifier = Modifier.size(38.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(width = 78.dp, height = 68.dp)
                    .clip(slantButtonShape(16f))
                    .background(
                        if (rightActive) RaceOrange.copy(alpha = 0.42f) else CarbonPanelGlass.copy(alpha = 0.72f)
                    )
                    .border(
                        width = if (rightActive) 2.dp else 1.5.dp,
                        color = if (rightActive) RaceAmber else SteelBorder.copy(alpha = 0.9f),
                        shape = slantButtonShape(16f)
                    )
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            steerRightPressed = true
                            onSteerRightChanged(true)
                            waitForUpOrCancellation()
                            steerRightPressed = false
                            onSteerRightChanged(false)
                        }
                    }
                    .semantics { contentDescription = cdSteerRight }
                    .testTag("race_steer_right_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.ChevronRight,
                    contentDescription = null,
                    tint = if (rightActive) RaceAmber else TelemetryWhite.copy(alpha = 0.88f),
                    modifier = Modifier.size(38.dp)
                )
            }
        }

        // 6. BOTTOM-RIGHT: GRID 2 Telemetry Cluster + Right-Side NITRO & FREIO Controls
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 14.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Slanted GRID 2 Tachometer Arc + Gear + Digital Speed + Integrated Nitro Bar
            Box(
                modifier = Modifier
                    .size(width = 184.dp, height = 82.dp)
                    .clip(slantButtonShape(16f))
                    .background(CarbonPanelGlass.copy(alpha = 0.90f))
                    .border(
                        1.5.dp,
                        when {
                            hud.nitroActive -> SignalCyan
                            hud.isRespawnGhost -> SignalCyan.copy(alpha = 0.7f)
                            hud.isDrifting -> RaceOrange
                            else -> SteelBorder
                        },
                        slantButtonShape(16f)
                    )
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 1.dp)
                ) {
                    val stroke = Stroke(width = 8.5f, cap = StrokeCap.Butt)
                    drawArc(
                        color = SteelBorder.copy(alpha = 0.50f),
                        startAngle = 185f,
                        sweepAngle = 170f,
                        useCenter = false,
                        topLeft = Offset(0f, 6f),
                        size = Size(size.width, size.height * 1.48f),
                        style = stroke
                    )
                    val rpmColor = when {
                        hud.nitroActive -> SignalCyan
                        hud.rpmNormalized > 0.84f -> CrimsonAlert
                        hud.rpmNormalized > 0.65f -> RaceAmber
                        else -> RaceOrange
                    }
                    drawArc(
                        color = rpmColor,
                        startAngle = 185f,
                        sweepAngle = 170f * hud.rpmNormalized.coerceIn(0f, 1f),
                        useCenter = false,
                        topLeft = Offset(0f, 6f),
                        size = Size(size.width, size.height * 1.48f),
                        style = stroke
                    )
                }

                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(top = 14.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = hud.gear,
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontSize = 36.sp,
                                lineHeight = 36.sp
                            ),
                            color = if (hud.nitroActive) SignalCyan else RaceAmber
                        )
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${hud.speedKmh}",
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontSize = 30.sp,
                                    lineHeight = 28.sp
                                ),
                                color = TelemetryWhite
                            )
                            Text(
                                text = "KM/H",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = TelemetrySubtle
                            )
                        }
                    }

                    // Slim integrated GRID 2 nitro charge bar inside the cluster
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .background(SteelBorder.copy(alpha = 0.45f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animNitro)
                                .fillMaxHeight()
                                .background(
                                    Brush.horizontalGradient(
                                        colors = if (hud.nitroActive) {
                                            listOf(Color(0xFF00B4D8), Color(0xFFCAF0F8))
                                        } else {
                                            listOf(RaceOrange, SignalCyan)
                                        }
                                    )
                                )
                        )
                    }
                }
            }

            // Right-Hand Thumb Controls: NITRO Button + FREIO/DRIFT Hold Button
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Dedicated NITRO Button (replaces double-tap!)
                Box(
                    modifier = Modifier
                        .size(width = 88.dp, height = 60.dp)
                        .clip(slantButtonShape(16f))
                        .background(AsphaltObsidian.copy(alpha = 0.85f))
                        .border(
                            width = if (hud.nitroActive || nitroReady) 2.dp else 1.dp,
                            color = when {
                                hud.nitroActive -> Color.White
                                nitroReady -> SignalCyan
                                else -> SteelBorder
                            },
                            shape = slantButtonShape(16f)
                        )
                        .clickable(onClick = onNitroTap)
                        .testTag("race_nitro_button")
                ) {
                    // Live cyan fill meter directly inside button
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animNitro)
                            .fillMaxHeight()
                            .background(
                                Brush.horizontalGradient(
                                    colors = if (hud.nitroActive) {
                                        listOf(SignalCyan.copy(alpha = 0.72f), Color(0xCCCAF0F8))
                                    } else {
                                        listOf(RaceOrange.copy(alpha = 0.45f), SignalCyan.copy(alpha = 0.55f))
                                    }
                                )
                            )
                    )
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = null,
                            tint = if (nitroReady || hud.nitroActive) Color.White else TelemetrySubtle,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (hud.nitroActive) "BOOST!" else stringResource(R.string.label_nitro),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.2.sp
                            ),
                            color = if (nitroReady || hud.nitroActive) Color.White else TelemetrySubtle
                        )
                    }
                }

                // Dedicated Right-Side FREIO / DRIFT Hold Button
                Box(
                    modifier = Modifier
                        .size(width = 96.dp, height = 60.dp)
                        .clip(slantButtonShape(16f))
                        .background(
                            if (brakePressed) CrimsonAlert.copy(alpha = 0.62f) else CrimsonAlert.copy(alpha = 0.28f)
                        )
                        .border(
                            width = if (brakePressed) 2.dp else 1.5.dp,
                            color = if (brakePressed) RaceAmber else CrimsonAlert.copy(alpha = 0.92f),
                            shape = slantButtonShape(16f)
                        )
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                brakePressed = true
                                onBrakeChanged(true)
                                waitForUpOrCancellation()
                                brakePressed = false
                                onBrakeChanged(false)
                            }
                        }
                        .testTag("race_brake_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.label_brake_drift),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.4.sp
                        ),
                        color = TelemetryWhite
                    )
                }
            }
        }

        // 6b. True 3D-projected frameless floating Blur Power-Up Bag hovering right behind the car!
        if (hud.isCombatMode && hud.isRaceStarted && !hud.isFinished && !hud.isCrashing && hud.bagAnchorVisible) {
            BlurPowerUpBag(
                slots = hud.bagSlots,
                selectedIndex = hud.selectedBagSlot,
                health = hud.playerHealth,
                lockedRivalDistM = hud.lockedRivalDistM,
                repairAuraActive = hud.repairAuraActive,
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
                        val maxY = (screenHpx - bagSizePx.height - 14f).coerceAtLeast(48f)
                        IntOffset(
                            rawX.coerceIn(12f, maxX).roundToInt(),
                            rawY.coerceIn(48f, maxY).roundToInt()
                        )
                    }
            )
        }

        // 6c. Dramatic Slow-Motion Crash-Cam Cinema Letterbox Bars & Callout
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
                            modifier = Modifier.weight(1f)
                        )
                        MotorsportSecondaryButton(
                            text = "GARAGEM",
                            icon = Icons.Filled.Garage,
                            onClick = onReturnGarage,
                            testTag = "pause_garage_button",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 8. Race Finish Podium Overlay
        AnimatedVisibility(
            visible = hud.isFinished,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(AsphaltObsidian.copy(alpha = 0.78f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .width(380.dp)
                        .clip(chamferShape(24f))
                        .background(CarbonPanelGlass)
                        .border(2.dp, TrackGreen, chamferShape(24f))
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.EmojiEvents,
                        contentDescription = null,
                        tint = RaceAmber,
                        modifier = Modifier.size(38.dp)
                    )
                    Text(
                        text = stringResource(R.string.label_finish_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = TrackGreen
                    )
                    Text(
                        text = "${hud.position}º LUGAR",
                        style = MaterialTheme.typography.displayLarge.copy(fontSize = 36.sp),
                        color = TelemetryWhite
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text(
                            text = "MELHOR: ${hud.bestLapTimeMs?.let(::formatLapTime) ?: "--:--"}",
                            fontFamily = JetBrainsMonoFont,
                            fontSize = 11.sp,
                            color = RaceAmber
                        )
                        Text(
                            text = "DRIFT: ${hud.totalDriftScore}",
                            fontFamily = JetBrainsMonoFont,
                            fontSize = 11.sp,
                            color = SignalCyan
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MotorsportPrimaryButton(
                            text = stringResource(R.string.action_restart),
                            icon = Icons.Filled.Replay,
                            onClick = onRestart,
                            testTag = "finish_restart_button",
                            modifier = Modifier.weight(1f)
                        )
                        MotorsportSecondaryButton(
                            text = "GARAGEM",
                            icon = Icons.Filled.Garage,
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

@Composable
private fun SpeedMotionBlurOverlay(
    speedKmh: Int,
    nitroActive: Boolean,
    modifier: Modifier = Modifier
) {
    val speedFactor = ((speedKmh - 125f) / 185f).coerceIn(0f, 1.0f)
    val targetIntensity = if (nitroActive) maxOf(speedFactor, 0.85f) else speedFactor
    if (targetIntensity <= 0.03f && !nitroActive) return

    // Quantize slightly so minor 1-2 km/h fluctuations don't redraw the full-screen overlay every tick
    val qIntensity = ((targetIntensity * 12f).toInt() / 12f).coerceIn(0f, 1f)
    val vigAlpha = (0.06f + qIntensity * 0.24f).coerceAtMost(0.32f)
    val edgeAlpha = (qIntensity * 0.07f + if (nitroActive) 0.11f else 0f).coerceAtMost(0.20f)
    val edgeTint = if (nitroActive) SignalCyan else RaceAmber

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.54f
        val maxR = maxOf(w, h) * 0.80f

        // Smooth peripheral tunnel vignette (darkens screen corners at high speed, keeps sky clean)
        drawRect(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to Color.Transparent,
                    0.56f to Color.Transparent,
                    0.85f to AsphaltObsidian.copy(alpha = vigAlpha * 0.48f),
                    1.0f to AsphaltObsidian.copy(alpha = vigAlpha)
                ),
                center = Offset(cx, cy),
                radius = maxR
            ),
            size = size
        )

        // Subtle lateral edge glow (warm amber at very high speed, crisp cyan on nitro)
        if (edgeAlpha > 0.02f) {
            val bandW = w * 0.13f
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
private fun InterlagosMinimap(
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
                color = SteelBorder.copy(alpha = 0.85f),
                style = Stroke(width = 7f / maxOf(size.width, 1f))
            )
            drawPath(
                cachedPath,
                color = TelemetryWhite.copy(alpha = 0.70f),
                style = Stroke(width = 3f / maxOf(size.width, 1f))
            )
        }

        cars.forEach { dot ->
            if (!dot.isPlayer) {
                drawCircle(
                    color = TelemetryWhite.copy(alpha = 0.88f),
                    radius = 4f,
                    center = Offset(dot.x * size.width, dot.y * size.height)
                )
            }
        }
        cars.lastOrNull { it.isPlayer }?.let { player ->
            drawCircle(
                color = RaceOrange,
                radius = 6.5f,
                center = Offset(player.x * size.width, player.y * size.height)
            )
            drawCircle(
                color = RaceAmber,
                radius = 3f,
                center = Offset(player.x * size.width, player.y * size.height)
            )
        }
    }
}
