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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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
    onBrakeChanged: (Boolean) -> Unit,
    onToggleAutoThrottle: () -> Unit,
    onNitroTap: () -> Unit,
    onSwitchCamera: () -> Unit,
    onTogglePause: () -> Unit,
    onRestart: () -> Unit,
    onReturnGarage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val animNitro by animateFloatAsState(
        targetValue = hud.nitroNormalized.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = 280f, dampingRatio = 0.85f),
        label = "nitro_fill"
    )

    Box(modifier = modifier.fillMaxSize()) {
        // 1. Dynamic Nitro Warp Speed Lines around screen edges!
        if (hud.nitroActive) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val cx = w * 0.5f
                val cy = h * 0.52f
                val lineColor = SignalCyan.copy(alpha = 0.32f)
                for (i in 0 until 18) {
                    val angle = (i * (Math.PI * 2.0) / 18.0)
                    val cosA = kotlin.math.cos(angle).toFloat()
                    val sinA = kotlin.math.sin(angle).toFloat()
                    val startR = minOf(w, h) * 0.40f
                    val endR = maxOf(w, h) * 0.72f
                    drawLine(
                        color = lineColor,
                        start = Offset(cx + cosA * startR, cy + sinA * startR),
                        end = Offset(cx + cosA * endR, cy + sinA * endR),
                        strokeWidth = if (i % 2 == 0) 3.5f else 2f,
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        // 2. Subtle left/right screen-edge steering chevrons (visual hint without blocking the road!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.Center)
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.ChevronLeft,
                contentDescription = null,
                tint = if (hud.steerVisual < -0.25f) RaceAmber.copy(alpha = 0.85f) else TelemetryWhite.copy(alpha = 0.16f),
                modifier = Modifier.size(34.dp)
            )
            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = if (hud.steerVisual > 0.25f) RaceAmber.copy(alpha = 0.85f) else TelemetryWhite.copy(alpha = 0.16f),
                modifier = Modifier.size(34.dp)
            )
        }

        // 3. TOP-LEFT: GRID 2 Position + Lap + Live Lap Timer
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 18.dp, top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            // Slanted Position Badge
            Box(
                modifier = Modifier
                    .clip(slantButtonShape(16f))
                    .background(CarbonPanelGlass)
                    .border(1.5.dp, RaceOrange, slantButtonShape(16f))
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "${hud.position}º",
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = 28.sp,
                            lineHeight = 28.sp
                        ),
                        color = RaceAmber
                    )
                    Text(
                        text = "/${hud.totalRacers}",
                        style = MaterialTheme.typography.labelMedium,
                        color = TelemetrySubtle,
                        modifier = Modifier.padding(bottom = 3.dp)
                    )
                }
            }

            // Lap & Timer Strip
            Column(
                modifier = Modifier
                    .clip(chamferShape(12f))
                    .background(CarbonPanelGlass)
                    .border(1.dp, SteelBorder.copy(alpha = 0.8f), chamferShape(12f))
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${stringResource(R.string.label_lap)} ${hud.lap}/${hud.totalLaps}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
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
        }

        // 4. TOP-CENTER: Starting Gantry Lights + Corner Name + Drift Pop-up
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (!hud.isRaceStarted) {
                // Iconic 5 red starting gantry lights
                Row(
                    modifier = Modifier
                        .clip(chamferShape(14f))
                        .background(AsphaltObsidian.copy(alpha = 0.88f))
                        .border(1.5.dp, SteelBorder, chamferShape(14f))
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
                // Corner / Sector Name Banner
                Box(
                    modifier = Modifier
                        .clip(slantButtonShape(14f))
                        .background(CarbonPanelGlass.copy(alpha = 0.82f))
                        .border(1.dp, if (hud.isOffTrack) CrimsonAlert else SteelBorder.copy(alpha = 0.7f), slantButtonShape(14f))
                        .padding(horizontal = 16.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (hud.isOffTrack) "FORA DA PISTA" else hud.sectorName,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.4.sp
                        ),
                        color = if (hud.isOffTrack) CrimsonAlert else TelemetryWhite
                    )
                }
            }

            // Live Drift Points Popup
            AnimatedVisibility(
                visible = hud.isDrifting && hud.activeDriftPoints >= 20,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Box(
                    modifier = Modifier
                        .clip(slantButtonShape(12f))
                        .background(RaceOrange.copy(alpha = 0.85f))
                        .padding(horizontal = 14.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "+${hud.activeDriftPoints} DRIFT",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = AsphaltObsidian
                    )
                }
            }
        }

        // 5. TOP-RIGHT: Dynamic Interlagos Vector Minimap + Camera & Pause Buttons
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 16.dp, top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            // Minimap Card
            InterlagosMinimap(
                outline = hud.minimapOutline,
                cars = hud.minimapCars,
                modifier = Modifier
                    .size(width = 96.dp, height = 74.dp)
                    .clip(chamferShape(12f))
                    .background(AsphaltObsidian.copy(alpha = 0.65f))
                    .border(1.dp, SteelBorder.copy(alpha = 0.75f), chamferShape(12f))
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

        // 6. BOTTOM-LEFT: Brake/Drift Hold Button + Auto-Throttle Toggle + Active Input Pill
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 18.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Touch-friendly Brake/Drift pad using raw press/release
                Box(
                    modifier = Modifier
                        .size(width = 88.dp, height = 52.dp)
                        .clip(chamferShape(14f))
                        .background(CrimsonAlert.copy(alpha = 0.25f))
                        .border(1.5.dp, CrimsonAlert.copy(alpha = 0.85f), chamferShape(14f))
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                onBrakeChanged(true)
                                waitForUpOrCancellation()
                                onBrakeChanged(false)
                            }
                        }
                        .testTag("race_brake_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.label_brake_drift),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        ),
                        color = TelemetryWhite
                    )
                }

                // Auto-Throttle Pill Toggle
                Box(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(chamferShape(12f))
                        .background(if (hud.autoThrottle) TrackGreen.copy(alpha = 0.22f) else CarbonPanelGlass)
                        .border(1.dp, if (hud.autoThrottle) TrackGreen else SteelBorder, chamferShape(12f))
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

            // Compact input & camera hint line
            Text(
                text = "${hud.inputSource.label} • ${hud.cameraMode.label} • ${stringResource(R.string.hint_race_controls)}",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = TelemetryWhite.copy(alpha = 0.62f)
            )
        }

        // 7. BOTTOM-RIGHT: Iconic GRID 2 Tachometer Arc + Gear + Speed + NFS NITRO Bar!
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 14.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Tachometer + Gear + Speed Cluster
            Box(
                modifier = Modifier
                    .size(width = 166.dp, height = 84.dp)
                    .clip(chamferShape(16f))
                    .background(CarbonPanelGlass)
                    .border(
                        1.5.dp,
                        if (hud.nitroActive) SignalCyan else SteelBorder,
                        chamferShape(16f)
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                // Curved Tachometer RPM Bar
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 2.dp)
                ) {
                    val stroke = Stroke(width = 9f, cap = StrokeCap.Butt)
                    drawArc(
                        color = SteelBorder.copy(alpha = 0.55f),
                        startAngle = 185f,
                        sweepAngle = 170f,
                        useCenter = false,
                        topLeft = Offset(0f, 8f),
                        size = Size(size.width, size.height * 1.45f),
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
                        topLeft = Offset(0f, 8f),
                        size = Size(size.width, size.height * 1.45f),
                        style = stroke
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 18.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Giant Gear Indicator
                    Text(
                        text = hud.gear,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = 40.sp,
                            lineHeight = 40.sp
                        ),
                        color = if (hud.nitroActive) SignalCyan else RaceAmber
                    )
                    // Digital Speedometer
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "${hud.speedKmh}",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontSize = 34.sp,
                                lineHeight = 32.sp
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
            }

            // Need for Speed-style Glowing NITRO Bar (clickable backup + double-tap hint!)
            Column(
                modifier = Modifier
                    .width(184.dp)
                    .clip(slantButtonShape(14f))
                    .background(AsphaltObsidian.copy(alpha = 0.86f))
                    .border(
                        1.5.dp,
                        when {
                            hud.nitroActive -> SignalCyan
                            hud.nitroNormalized >= 0.16f -> SignalCyan.copy(alpha = 0.7f)
                            else -> SteelBorder
                        },
                        slantButtonShape(14f)
                    )
                    .clickable(onClick = onNitroTap)
                    .testTag("race_nitro_bar")
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = null,
                            tint = if (hud.nitroNormalized >= 0.16f) SignalCyan else TelemetrySubtle,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(R.string.label_nitro),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (hud.nitroActive) SignalCyan else TelemetryWhite
                        )
                    }
                    Text(
                        text = if (hud.nitroActive) "BOOST!" else stringResource(R.string.label_nitro_ready),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (hud.nitroActive) Color(0xFFFFFFFF) else SignalCyan.copy(alpha = 0.85f)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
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

        // 8. Pause Modal Overlay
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

        // 9. Race Finish Podium Overlay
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
private fun InterlagosMinimap(
    outline: List<Pair<Float, Float>>,
    cars: List<MinimapCarDot>,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (outline.size < 3) return@Canvas
        val path = Path()
        val first = outline.first()
        path.moveTo(first.first * size.width, first.second * size.height)
        for (i in 1 until outline.size) {
            val pt = outline[i]
            path.lineTo(pt.first * size.width, pt.second * size.height)
        }
        path.close()

        // Road outline
        drawPath(path, color = SteelBorder.copy(alpha = 0.85f), style = Stroke(width = 7f))
        drawPath(path, color = TelemetryWhite.copy(alpha = 0.65f), style = Stroke(width = 3f))

        // Draw rivals first, then player on top
        cars.forEach { dot ->
            if (!dot.isPlayer) {
                drawCircle(
                    color = TelemetryWhite.copy(alpha = 0.85f),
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
