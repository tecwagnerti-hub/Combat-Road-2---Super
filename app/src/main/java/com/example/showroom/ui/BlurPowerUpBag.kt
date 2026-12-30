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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.Shadow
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
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.RaceAmber
import com.example.ui.theme.TelemetryWhite
import com.example.ui.theme.TrackGreen
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Truly frameless floating Blur-style 3-orb Power-Up Bag projected directly behind the car's tail.
 *
 * Gesture grammar:
 *  - Swipe LEFT / RIGHT: select previous / next slot
 *  - Tap a slot: select that slot immediately
 *  - Swipe UP: deploy selected power-up FORWARD
 *  - Swipe DOWN: deploy selected power-up BACKWARD
 * Includes a slim translucent floating HP bar suspended directly underneath the orbs.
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
    val horizThresholdPx = with(density) { 28.dp.toPx() }
    val vertThresholdPx = with(density) { 24.dp.toPx() }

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
                            if (abs(dragX) >= horizThresholdPx * 1.1f && abs(dragX) > abs(dragY) * 1.25f) {
                                onCycleSlot(if (dragX > 0f) 1 else -1)
                                dragX = 0f
                                firedThisGesture = true
                            } else if (dragY <= -vertThresholdPx * 1.2f && abs(dragY) > abs(dragX)) {
                                onFire(true)
                                dragY = 0f
                                firedThisGesture = true
                            } else if (dragY >= vertThresholdPx * 1.2f && abs(dragY) > abs(dragX)) {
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
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        // Live swipe directional hint pill (appears cleanly only while dragging up/down)
        AnimatedVisibility(
            visible = selectedSlot != null && dragDirection != 0,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            val accent = Color(selectedSlot?.type?.colorHex ?: 0xFFFFFFFFL)
            Text(
                text = if (dragDirection > 0) {
                    "▲ ${stringResource(R.string.label_fire_forward)}"
                } else {
                    "▼ ${stringResource(R.string.label_fire_back)}"
                },
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.2.sp,
                    shadow = Shadow(color = Color.Black, offset = Offset(0f, 1.5f), blurRadius = 6f)
                ),
                color = accent
            )
        }

        // Minimalist floating power-up name right above the glowing orb (no heavy box!)
        if (selectedSlot != null && dragDirection == 0) {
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
                    letterSpacing = 1.1.sp,
                    shadow = Shadow(color = Color.Black, offset = Offset(0f, 1.5f), blurRadius = 5f)
                ),
                color = accent
            )
        }

        // Frameless floating Blur-style 3 translucent orbs hovering directly over the track/car tail!
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            safeSlots.forEachIndexed { idx, slot ->
                val isSelected = idx == selectedIndex
                val hasItem = slot != null
                val slotColor = slot?.let { Color(it.type.colorHex) } ?: TelemetryWhite
                val visualSize = when {
                    isSelected && hasItem -> 50.dp
                    hasItem -> 40.dp
                    isSelected -> 40.dp
                    else -> 34.dp
                }

                // Touch area always >=48dp while keeping floating orb silhouette sleek & frameless
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(if (isSelected) 54.dp else 48.dp)
                        .pointerInput(idx) {
                            detectTapGestures(
                                onTap = { onSelectSlot(idx) }
                            )
                        }
                        .testTag("powerup_slot_$idx"),
                    contentAlignment = Alignment.Center
                ) {
                    // Outer neon halo glow ring for active filled slot (pure Blur vibe!)
                    if (isSelected && hasItem) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            slotColor.copy(alpha = 0.36f),
                                            slotColor.copy(alpha = 0.0f)
                                        )
                                    )
                                )
                        )
                    }

                    // Translucent floating glass ring/orb directly over the 3D scene
                    Box(
                        modifier = Modifier
                            .size(visualSize)
                            .clip(CircleShape)
                            .background(
                                if (hasItem) {
                                    Brush.radialGradient(
                                        colors = listOf(
                                            slotColor.copy(alpha = if (isSelected) 0.44f else 0.24f),
                                            AsphaltObsidian.copy(alpha = if (isSelected) 0.42f else 0.26f)
                                        )
                                    )
                                } else {
                                    Brush.radialGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            AsphaltObsidian.copy(alpha = if (isSelected) 0.24f else 0.14f)
                                        )
                                    )
                                }
                            )
                            .border(
                                width = when {
                                    isSelected && hasItem -> 2.2.dp
                                    hasItem -> 1.4.dp
                                    isSelected -> 1.4.dp
                                    else -> 1.dp
                                },
                                color = when {
                                    isSelected && hasItem -> slotColor
                                    hasItem -> slotColor.copy(alpha = 0.65f)
                                    isSelected -> TelemetryWhite.copy(alpha = 0.58f)
                                    else -> TelemetryWhite.copy(alpha = 0.24f)
                                },
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (slot != null) {
                            PowerUpIconGlyph(
                                type = slot.type,
                                color = slotColor,
                                modifier = Modifier.size(if (isSelected) 27.dp else 21.dp)
                            )
                            // Compact floating charge dot (shows 3 -> 2 -> 1 on Machine Gun!)
                            if (slot.type.maxCharges > 1 || slot.charges > 1) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .clip(CircleShape)
                                        .background(AsphaltObsidian.copy(alpha = 0.85f))
                                        .border(1.dp, slotColor, CircleShape)
                                        .padding(horizontal = 3.dp)
                                ) {
                                    Text(
                                        text = "${slot.charges}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        ),
                                        color = TelemetryWhite
                                    )
                                }
                            }
                        } else {
                            // Subtle hollow center pip showing slot is empty and ready for track pickup
                            Box(
                                modifier = Modifier
                                    .size(if (isSelected) 5.dp else 4.dp)
                                    .clip(CircleShape)
                                    .background(TelemetryWhite.copy(alpha = if (isSelected) 0.45f else 0.18f))
                            )
                        }
                    }
                }
            }
        }

        // Ultra-slim translucent floating HP strip right under the orbs (zero bulky frame!)
        Box(
            modifier = Modifier
                .width(126.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(AsphaltObsidian.copy(alpha = 0.42f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(healthNorm)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(healthColor.copy(alpha = 0.72f), healthColor)
                        )
                    )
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
