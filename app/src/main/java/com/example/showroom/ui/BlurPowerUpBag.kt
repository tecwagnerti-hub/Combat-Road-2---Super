package com.example.showroom.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.showroom.engine.race.PowerUpSlot
import com.example.showroom.engine.race.PowerUpType
import com.example.ui.theme.AsphaltObsidian
import com.example.ui.theme.CarbonPanelGlass
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.RaceAmber
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.TelemetrySubtle
import com.example.ui.theme.TelemetryWhite
import com.example.ui.theme.TrackGreen
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Floating Blur-style 3-slot Power-Up Bag anchored behind/below the player's car.
 *
 * Gesture grammar:
 *  - Swipe LEFT / RIGHT: select previous / next slot
 *  - Tap a slot: select that slot immediately
 *  - Swipe UP: deploy selected power-up FORWARD
 *  - Swipe DOWN: deploy selected power-up BACKWARD
 * Includes an integrated compact vehicle health bar right underneath the slots.
 */
@Composable
fun BlurPowerUpBag(
    slots: List<PowerUpSlot?>,
    selectedIndex: Int,
    health: Float,
    lockedRivalDistM: Int,
    repairAuraActive: Boolean,
    onSelectSlot: (Int) -> Unit,
    onCycleSlot: (Int) -> Unit,
    onFire: (isForward: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val horizThresholdPx = with(density) { 30.dp.toPx() }
    val vertThresholdPx = with(density) { 26.dp.toPx() }

    var dragX by remember { mutableFloatStateOf(0f) }
    var dragY by remember { mutableFloatStateOf(0f) }
    var firedThisGesture by remember { mutableStateOf(false) }

    val safeSlots = remember(slots) {
        List(3) { i -> slots.getOrNull(i) }
    }
    val selectedSlot = safeSlots.getOrNull(selectedIndex)
    val dragDirection = when {
        dragY < -vertThresholdPx * 0.45f -> 1   // UP -> Forward
        dragY > vertThresholdPx * 0.45f -> -1   // DOWN -> Backward
        else -> 0
    }
    val cdBag = stringResource(R.string.cd_powerup_bag)
    val healthNorm = (health / 100f).coerceIn(0f, 1f)
    val healthColor = when {
        repairAuraActive -> Color(0xFF4ADE80)
        healthNorm > 0.60f -> TrackGreen
        healthNorm > 0.30f -> RaceAmber
        else -> CrimsonAlert
    }

    Column(
        modifier = modifier
            .semantics { contentDescription = cdBag }
            .pointerInput(selectedIndex) {
                detectDragGestures(
                    onDragStart = {
                        dragX = 0f
                        dragY = 0f
                        firedThisGesture = false
                    },
                    onDragEnd = {
                        if (!firedThisGesture) {
                            when {
                                dragY <= -vertThresholdPx -> onFire(true)
                                dragY >= vertThresholdPx -> onFire(false)
                                dragX <= -horizThresholdPx -> onCycleSlot(-1)
                                dragX >= horizThresholdPx -> onCycleSlot(1)
                            }
                        }
                        dragX = 0f
                        dragY = 0f
                        firedThisGesture = false
                    },
                    onDragCancel = {
                        dragX = 0f
                        dragY = 0f
                        firedThisGesture = false
                    },
                    onDrag = { change, amount ->
                        change.consume()
                        dragX += amount.x
                        dragY += amount.y
                        if (!firedThisGesture) {
                            if (abs(dragX) >= horizThresholdPx * 1.15f && abs(dragX) > abs(dragY) * 1.3f) {
                                onCycleSlot(if (dragX > 0f) 1 else -1)
                                dragX = 0f
                                firedThisGesture = true
                            } else if (dragY <= -vertThresholdPx * 1.25f && abs(dragY) > abs(dragX)) {
                                onFire(true)
                                dragY = 0f
                                firedThisGesture = true
                            } else if (dragY >= vertThresholdPx * 1.25f && abs(dragY) > abs(dragX)) {
                                onFire(false)
                                dragY = 0f
                                firedThisGesture = true
                            }
                        }
                    }
                )
            }
            .testTag("combat_powerup_bag"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        // Live swipe directional hint pill (appears cleanly as soon as player drags up/down)
        AnimatedVisibility(
            visible = selectedSlot != null && dragDirection != 0,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .clip(slantButtonShape(10f))
                    .background(AsphaltObsidian.copy(alpha = 0.88f))
                    .border(
                        1.dp,
                        Color(selectedSlot?.type?.colorHex ?: 0xFFFFFFFFL),
                        slantButtonShape(10f)
                    )
                    .padding(horizontal = 10.dp, vertical = 2.dp)
            ) {
                Text(
                    text = if (dragDirection > 0) {
                        "▲ ${stringResource(R.string.label_fire_forward)}"
                    } else {
                        "▼ ${stringResource(R.string.label_fire_back)}"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp
                    ),
                    color = Color(selectedSlot?.type?.colorHex ?: 0xFFFFFFFFL)
                )
            }
        }

        // Small name badge + lock-on distance if Machine Gun has a rival within 100m
        if (selectedSlot != null) {
            val accent = Color(selectedSlot.type.colorHex)
            val labelText = if (selectedSlot.type == PowerUpType.MACHINE_GUN && lockedRivalDistM > 0) {
                "${selectedSlot.type.shortLabel} • ${lockedRivalDistM}m"
            } else {
                selectedSlot.type.shortLabel
            }
            Text(
                text = labelText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.1.sp
                ),
                color = accent
            )
        }

        // Floating Blur-style 3-slot dock
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(chamferShape(14f))
                .background(CarbonPanelGlass.copy(alpha = 0.68f))
                .border(1.dp, SteelBorder.copy(alpha = 0.65f), chamferShape(14f))
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            safeSlots.forEachIndexed { idx, slot ->
                val isSelected = idx == selectedIndex
                val slotColor = slot?.let { Color(it.type.colorHex) } ?: SteelBorder
                val boxSize = if (isSelected) 54.dp else 46.dp
                Box(
                    modifier = Modifier
                        .size(boxSize)
                        .clip(chamferShape(12f))
                        .background(
                            if (slot != null) {
                                Brush.radialGradient(
                                    colors = listOf(
                                        slotColor.copy(alpha = if (isSelected) 0.42f else 0.20f),
                                        AsphaltObsidian.copy(alpha = 0.82f)
                                    )
                                )
                            } else {
                                Brush.radialGradient(
                                    colors = listOf(
                                        AsphaltObsidian.copy(alpha = 0.48f),
                                        AsphaltObsidian.copy(alpha = 0.72f)
                                    )
                                )
                            }
                        )
                        .border(
                            width = if (isSelected) 2.2.dp else 1.dp,
                            color = if (isSelected) {
                                if (slot != null) slotColor else RaceAmber.copy(alpha = 0.7f)
                            } else {
                                slotColor.copy(alpha = if (slot != null) 0.55f else 0.35f)
                            },
                            shape = chamferShape(12f)
                        )
                        .pointerInput(idx) {
                            detectTapGestures(
                                onTap = { onSelectSlot(idx) }
                            )
                        }
                        .testTag("powerup_slot_$idx"),
                    contentAlignment = Alignment.Center
                ) {
                    if (slot != null) {
                        PowerUpIconGlyph(
                            type = slot.type,
                            color = slotColor,
                            modifier = Modifier.size(if (isSelected) 30.dp else 24.dp)
                        )
                        // Charge counter pill (shows 3x -> 2x -> 1x on Machine Gun!)
                        if (slot.type.maxCharges > 1 || slot.charges > 1) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(2.dp)
                                    .clip(CircleShape)
                                    .background(AsphaltObsidian.copy(alpha = 0.92f))
                                    .border(1.dp, slotColor, CircleShape)
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = "${slot.charges}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = TelemetryWhite
                                )
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(TelemetrySubtle.copy(alpha = 0.28f))
                        )
                    }
                }
            }
        }

        // Integrated compact chassis health bar right below the Blur bag
        Row(
            modifier = Modifier
                .width(172.dp)
                .clip(chamferShape(6f))
                .background(AsphaltObsidian.copy(alpha = 0.80f))
                .border(1.dp, healthColor.copy(alpha = 0.65f), chamferShape(6f))
                .padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "HP",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 8.sp,
                    fontWeight = FontWeight.ExtraBold
                ),
                color = healthColor
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(5.dp)
                    .background(SteelBorder.copy(alpha = 0.45f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(healthNorm)
                        .fillMaxHeight()
                        .background(healthColor)
                )
            }
            Text(
                text = "${health.toInt()}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = TelemetryWhite
            )
        }
    }
}

@Composable
private fun PowerUpIconGlyph(
    type: PowerUpType,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        when (type) {
            PowerUpType.MINE -> {
                // Spiked mine circle + pulsing center
                for (i in 0 until 8) {
                    val a = i * (PI.toFloat() / 4f)
                    drawLine(
                        color = color,
                        start = Offset(cx + cos(a) * w * 0.22f, cy + sin(a) * h * 0.22f),
                        end = Offset(cx + cos(a) * w * 0.44f, cy + sin(a) * h * 0.44f),
                        strokeWidth = w * 0.09f,
                        cap = StrokeCap.Round
                    )
                }
                drawCircle(color = color, radius = w * 0.26f, center = Offset(cx, cy))
                drawCircle(color = Color.White, radius = w * 0.09f, center = Offset(cx, cy))
            }
            PowerUpType.OIL_SLICK -> {
                // Glossy droplet puddle
                val p = Path().apply {
                    moveTo(cx, h * 0.12f)
                    quadraticTo(w * 0.86f, h * 0.58f, w * 0.72f, h * 0.80f)
                    quadraticTo(cx, h * 0.94f, w * 0.28f, h * 0.80f)
                    quadraticTo(w * 0.14f, h * 0.58f, cx, h * 0.12f)
                    close()
                }
                drawPath(p, color = color)
                drawCircle(
                    color = Color.White.copy(alpha = 0.65f),
                    radius = w * 0.08f,
                    center = Offset(cx - w * 0.11f, cy + h * 0.10f)
                )
            }
            PowerUpType.ENERGY_BOLT -> {
                // Aggressive sharp lightning bolt
                val bolt = Path().apply {
                    moveTo(cx + w * 0.08f, h * 0.08f)
                    lineTo(cx - w * 0.22f, h * 0.52f)
                    lineTo(cx + w * 0.02f, h * 0.52f)
                    lineTo(cx - w * 0.12f, h * 0.92f)
                    lineTo(cx + w * 0.26f, h * 0.42f)
                    lineTo(cx + w * 0.01f, h * 0.42f)
                    close()
                }
                drawPath(bolt, color = color)
                drawPath(bolt, color = Color.White.copy(alpha = 0.7f), style = Stroke(width = w * 0.04f))
            }
            PowerUpType.REPAIR -> {
                // Crisp medical/wrench cross
                val arm = w * 0.22f
                val len = w * 0.36f
                drawLine(color = color, start = Offset(cx, cy - len), end = Offset(cx, cy + len), strokeWidth = arm, cap = StrokeCap.Butt)
                drawLine(color = color, start = Offset(cx - len, cy), end = Offset(cx + len, cy), strokeWidth = arm, cap = StrokeCap.Butt)
                drawCircle(color = Color.White.copy(alpha = 0.85f), radius = w * 0.06f, center = Offset(cx, cy))
            }
            PowerUpType.MACHINE_GUN -> {
                // Triple slanted armor-piercing rounds
                for (dx in floatArrayOf(-0.24f, 0f, 0.24f)) {
                    val bx = cx + w * dx
                    drawLine(
                        color = color,
                        start = Offset(bx, h * 0.80f),
                        end = Offset(bx, h * 0.32f),
                        strokeWidth = w * 0.13f,
                        cap = StrokeCap.Butt
                    )
                    drawCircle(color = Color.White, radius = w * 0.065f, center = Offset(bx, h * 0.24f))
                }
            }
            PowerUpType.SHELLSHOCK -> {
                // Concentric purple sonic pulse rings
                drawCircle(color = color.copy(alpha = 0.36f), radius = w * 0.44f, center = Offset(cx, cy))
                drawCircle(color = color, radius = w * 0.42f, center = Offset(cx, cy), style = Stroke(width = w * 0.08f))
                drawCircle(color = Color(0xFFE9D5FF), radius = w * 0.24f, center = Offset(cx, cy), style = Stroke(width = w * 0.06f))
                drawCircle(color = Color.White, radius = w * 0.09f, center = Offset(cx, cy))
            }
            PowerUpType.NITRO -> {
                drawCircle(color = color, radius = w * 0.32f, center = Offset(cx, cy))
            }
        }
    }
}
