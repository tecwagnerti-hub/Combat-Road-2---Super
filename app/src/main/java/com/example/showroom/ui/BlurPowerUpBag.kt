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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Shadow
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
import com.example.ui.theme.TelemetryWhite
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Authentic Blur-style floating holographic 3-tile Power-Up Bag anchored to the lower rear bumper.
 *
 * Visual language from Blur references:
 *  - Rounded translucent beveled glass squares (NOT a heavy opaque container card!)
 *  - Active selected tile glows intensely and casts a soft colored light pool below the bumper
 *  - Empty slots appear as sleek faint translucent hollow square outlines awaiting track pickups
 *  - Vehicle health moved cleanly to the 6-LED pod integrated under the top-center rear-view mirror!
 *
 * Gesture grammar:
 *  - Swipe LEFT / RIGHT: select previous / next slot
 *  - Tap a slot: select that slot immediately
 *  - Swipe UP: deploy selected power-up FORWARD
 *  - Swipe DOWN: deploy selected power-up BACKWARD
 */
@Composable
fun BlurPowerUpBag(
    slots: List<PowerUpSlot?>,
    selectedIndex: Int,
    lockedRivalDistM: Int,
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
    val glowColor = selectedSlot?.let { Color(it.type.colorHex) }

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
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Subtle directional swipe hint or selected power-up label floating right above bumper tiles
        AnimatedVisibility(
            visible = selectedSlot != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            val accent = Color(selectedSlot?.type?.colorHex ?: 0xFFFFFFFFL)
            val txt = when {
                dragDirection > 0 -> "▲ ${stringResource(R.string.label_fire_forward)}"
                dragDirection < 0 -> "▼ ${stringResource(R.string.label_fire_back)}"
                selectedSlot?.type == PowerUpType.MACHINE_GUN && lockedRivalDistM > 0 ->
                    "${selectedSlot.type.shortLabel} • ${lockedRivalDistM}m"
                else -> selectedSlot?.type?.shortLabel ?: ""
            }
            Text(
                text = txt,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.1.sp,
                    shadow = Shadow(color = Color.Black, offset = Offset(0f, 1.5f), blurRadius = 6f)
                ),
                color = if (dragDirection != 0) Color.White else accent,
                modifier = Modifier.padding(bottom = 2.dp)
            )
        }

        // Box layers the soft neon bumper underglow reflection right underneath the 3 glass tiles
        Box(contentAlignment = Alignment.Center) {
            if (glowColor != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .width(126.dp)
                        .height(32.dp)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    glowColor.copy(alpha = 0.42f),
                                    glowColor.copy(alpha = 0.14f),
                                    Color.Transparent
                                )
                            )
                        )
                )
            }

            // 3 Frameless holographic rounded-bevel tiles straight out of Blur!
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                safeSlots.forEachIndexed { idx, slot ->
                    val isSelected = idx == selectedIndex
                    val hasItem = slot != null
                    val slotColor = slot?.let { Color(it.type.colorHex) } ?: TelemetryWhite
                    val tileW = when {
                        isSelected && hasItem -> 50.dp
                        hasItem -> 38.dp
                        isSelected -> 38.dp
                        else -> 34.dp
                    }
                    val tileH = when {
                        isSelected && hasItem -> 46.dp
                        hasItem -> 35.dp
                        isSelected -> 35.dp
                        else -> 31.dp
                    }
                    val tileShape = RoundedCornerShape(if (isSelected) 11.dp else 8.dp)

                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(width = 54.dp, height = 50.dp)
                            .pointerInput(idx) {
                                detectTapGestures(onTap = { onSelectSlot(idx) })
                            }
                            .testTag("powerup_slot_$idx"),
                        contentAlignment = Alignment.Center
                    ) {
                        // Outer soft holographic bloom behind selected glowing tile
                        if (isSelected && hasItem) {
                            Box(
                                modifier = Modifier
                                    .size(width = 56.dp, height = 52.dp)
                                    .background(
                                        Brush.radialGradient(
                                            colors = listOf(
                                                slotColor.copy(alpha = 0.52f),
                                                slotColor.copy(alpha = 0.0f)
                                            )
                                        )
                                    )
                            )
                        }

                        // Translucent beveled glass square hovering on the rear bumper
                        Box(
                            modifier = Modifier
                                .size(width = tileW, height = tileH)
                                .clip(tileShape)
                                .background(
                                    if (hasItem) {
                                        Brush.verticalGradient(
                                            colors = if (isSelected) {
                                                listOf(
                                                    slotColor.copy(alpha = 0.85f),
                                                    slotColor.copy(alpha = 0.58f),
                                                    slotColor.copy(alpha = 0.42f)
                                                )
                                            } else {
                                                listOf(
                                                    slotColor.copy(alpha = 0.36f),
                                                    AsphaltObsidian.copy(alpha = 0.48f)
                                                )
                                            }
                                        )
                                    } else {
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                Color(0x281B2C44),
                                                Color(0x380A101C)
                                            )
                                        )
                                    }
                                )
                                .border(
                                    width = when {
                                        isSelected && hasItem -> 2.dp
                                        hasItem -> 1.2.dp
                                        isSelected -> 1.3.dp
                                        else -> 1.dp
                                    },
                                    color = when {
                                        isSelected && hasItem -> Color.White.copy(alpha = 0.90f)
                                        hasItem -> slotColor.copy(alpha = 0.85f)
                                        isSelected -> Color(0xFFB3E5FC).copy(alpha = 0.58f)
                                        else -> TelemetryWhite.copy(alpha = 0.28f)
                                    },
                                    shape = tileShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (slot != null) {
                                // Subtle glossy top glass reflection edge inside the holo-square
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .fillMaxWidth(0.76f)
                                        .height(2.dp)
                                        .padding(top = 1.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = if (isSelected) 0.55f else 0.22f))
                                )
                                PowerUpIconGlyph(
                                    type = slot.type,
                                    color = if (isSelected) Color.White else slotColor,
                                    modifier = Modifier.size(if (isSelected) 27.dp else 21.dp)
                                )
                                // Charge counter badge (3 -> 2 -> 1 on Machine Gun!)
                                if (slot.type.maxCharges > 1 || slot.charges > 1) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(2.dp)
                                            .clip(CircleShape)
                                            .background(AsphaltObsidian.copy(alpha = 0.88f))
                                            .border(1.dp, Color.White.copy(alpha = 0.8f), CircleShape)
                                            .padding(horizontal = 3.5.dp)
                                    ) {
                                        Text(
                                            text = "${slot.charges}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 8.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            ),
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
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
