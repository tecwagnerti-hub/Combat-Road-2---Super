package com.example.showroom.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.showroom.engine.race.PowerUpSlot
import com.example.showroom.engine.race.PowerUpType
import com.example.ui.theme.AsphaltObsidian
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Floating 3-slot holographic Power-Up Bag rebuilt from the reference screenshot:
 *  - Positioned centered right beneath/over the car's rear bumper & exhaust shadow
 *  - Active occupied slot scales boldly with subtle 3D perspective tilt, glowing neon double-bloom
 *    border, translucent colored glass fill, and luminous white inner glyph
 *  - Secondary occupied slots render smaller & softer in the power-up's color
 *  - Empty slots remain completely hollow dark-tinted rounded outlines (no icon, no highlight,
 *    never selected or cycled through)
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

    val safeSlots = remember(slots) {
        List(3) { i -> slots.getOrNull(i) }
    }
    // Never treat an empty slot as actively selected/highlighted!
    val activeIdx = remember(safeSlots, selectedIndex) {
        when {
            safeSlots.getOrNull(selectedIndex) != null -> selectedIndex
            else -> safeSlots.indexOfFirst { it != null }
        }
    }
    val selectedSlot = if (activeIdx >= 0) safeSlots[activeIdx] else null
    val dragDirection = when {
        dragY < -vertThresholdPx * 0.45f -> 1   // UP -> Forward
        dragY > vertThresholdPx * 0.45f -> -1   // DOWN -> Backward
        else -> 0
    }
    val cdBag = stringResource(R.string.cd_powerup_bag)
    val activeGlowColor = selectedSlot?.let { Color(it.type.colorHex) }

    val curOnSelect by rememberUpdatedState(onSelectSlot)
    val curOnCycle by rememberUpdatedState(onCycleSlot)
    val curOnFire by rememberUpdatedState(onFire)

    Column(
        modifier = modifier
            .semantics { contentDescription = cdBag }
            .pointerInput(safeSlots) {
                awaitPointerEventScope {
                    var trackedId: PointerId? = null
                    var startPos = Offset.Zero
                    var firedThisPtr = false
                    var movedBeyondTap = false
                    val tapSlopPx = with(density) { 12.dp.toPx() }
                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            if (trackedId == null) {
                                val down = event.changes.firstOrNull { !it.previousPressed && it.pressed && !it.isConsumed }
                                if (down != null) {
                                    down.consume()
                                    trackedId = down.id
                                    startPos = down.position
                                    dragX = 0f
                                    dragY = 0f
                                    firedThisPtr = false
                                    movedBeyondTap = false
                                }
                            } else {
                                val ch = event.changes.firstOrNull { it.id == trackedId }
                                if (ch == null || !ch.pressed) {
                                    if (!firedThisPtr) {
                                        val dx = dragX
                                        val dy = dragY
                                        when {
                                            dy <= -vertThresholdPx -> curOnFire(true)
                                            dy >= vertThresholdPx -> curOnFire(false)
                                            dx <= -horizThresholdPx -> curOnCycle(-1)
                                            dx >= horizThresholdPx -> curOnCycle(1)
                                            !movedBeyondTap -> {
                                                val slotW = size.width.coerceAtLeast(1).toFloat()
                                                val tappedSlot = ((startPos.x / slotW) * 3f).toInt().coerceIn(0, 2)
                                                if (safeSlots.getOrNull(tappedSlot) != null) {
                                                    curOnSelect(tappedSlot)
                                                }
                                            }
                                        }
                                    }
                                    ch?.consume()
                                    trackedId = null
                                    dragX = 0f
                                    dragY = 0f
                                    firedThisPtr = false
                                    movedBeyondTap = false
                                } else {
                                    ch.consume()
                                    dragX = ch.position.x - startPos.x
                                    dragY = ch.position.y - startPos.y
                                    if (!movedBeyondTap && (abs(dragX) > tapSlopPx || abs(dragY) > tapSlopPx)) {
                                        movedBeyondTap = true
                                    }
                                    if (!firedThisPtr) {
                                        if (abs(dragX) >= horizThresholdPx * 1.1f && abs(dragX) > abs(dragY) * 1.25f) {
                                            curOnCycle(if (dragX > 0f) 1 else -1)
                                            dragX = 0f
                                            firedThisPtr = true
                                        } else if (dragY <= -vertThresholdPx * 1.15f && abs(dragY) > abs(dragX)) {
                                            curOnFire(true)
                                            dragY = 0f
                                            firedThisPtr = true
                                        } else if (dragY >= vertThresholdPx * 1.15f && abs(dragY) > abs(dragX)) {
                                            curOnFire(false)
                                            dragY = 0f
                                            firedThisPtr = true
                                        }
                                    }
                                }
                            }
                        }
                    } finally {
                        dragX = 0f
                        dragY = 0f
                    }
                }
            }
            .testTag("combat_powerup_bag"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AnimatedVisibility(
            visible = selectedSlot != null && (dragDirection != 0 || (selectedSlot.type == PowerUpType.MACHINE_GUN && lockedRivalDistM > 0)),
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            val accent = Color(selectedSlot?.type?.colorHex ?: 0xFFFFFFFFL)
            val txt = when {
                dragDirection > 0 -> "▲ ${stringResource(R.string.label_fire_forward)}"
                dragDirection < 0 -> "▼ ${stringResource(R.string.label_fire_back)}"
                else -> "${lockedRivalDistM}m"
            }
            Text(
                text = txt,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp,
                    shadow = Shadow(color = Color.Black, offset = Offset(0f, 1.5f), blurRadius = 6f)
                ),
                color = if (dragDirection != 0) Color.White else accent,
                modifier = Modifier.padding(bottom = 2.dp)
            )
        }

        Box(contentAlignment = Alignment.Center) {
            // Soft neon ground reflection pool only when an occupied slot is active
            if (activeGlowColor != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .width(158.dp)
                        .height(34.dp)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    activeGlowColor.copy(alpha = 0.44f),
                                    activeGlowColor.copy(alpha = 0.14f),
                                    Color.Transparent
                                )
                            )
                        )
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                safeSlots.forEachIndexed { idx, slot ->
                    val hasItem = slot != null
                    val isSelected = hasItem && idx == activeIdx
                    val slotColor = slot?.let { Color(it.type.colorHex) } ?: Color.Transparent
                    val hotBorderColor = if (hasItem) lerp(slotColor, Color.White, 0.52f) else Color.White.copy(alpha = 0.18f)

                    val animScale by animateFloatAsState(
                        targetValue = when {
                            isSelected -> 1.24f
                            hasItem -> 0.90f
                            else -> 0.86f
                        },
                        animationSpec = spring(stiffness = 380f, dampingRatio = 0.76f),
                        label = "bag_tile_scale_$idx"
                    )
                    val animOffsetY by animateFloatAsState(
                        targetValue = if (isSelected) 3f else -1f,
                        animationSpec = spring(stiffness = 380f, dampingRatio = 0.78f),
                        label = "bag_tile_y_$idx"
                    )

                    val tiltY = when (idx) {
                        0 -> 14f
                        2 -> -14f
                        else -> 0f
                    }
                    val tiltZ = when (idx) {
                        0 -> -4f
                        2 -> 4f
                        else -> 0f
                    }
                    val tiltX = if (isSelected) 7f else 4f
                    val tileShape = RoundedCornerShape(10.dp)
                    val outerGlowShape = RoundedCornerShape(12.dp)

                    Box(
                        modifier = Modifier
                            .zIndex(if (isSelected) 2f else 1f)
                            .minimumInteractiveComponentSize()
                            .size(width = 48.dp, height = 48.dp)
                            .graphicsLayer {
                                cameraDistance = 12f * density.density
                                scaleX = animScale
                                scaleY = animScale
                                rotationY = tiltY
                                rotationZ = tiltZ
                                rotationX = tiltX
                                translationY = animOffsetY * density.density
                            }
                            .testTag("powerup_slot_$idx"),
                        contentAlignment = Alignment.Center
                    ) {
                        // Outer radial neon bloom halo ONLY on occupied slots (strongest on active hero slot!)
                        if (hasItem) {
                            Box(
                                modifier = Modifier
                                    .size(if (isSelected) 66.dp else 48.dp)
                                    .background(
                                        Brush.radialGradient(
                                            colors = listOf(
                                                slotColor.copy(alpha = if (isSelected) 0.68f else 0.30f),
                                                slotColor.copy(alpha = if (isSelected) 0.24f else 0.08f),
                                                Color.Transparent
                                            )
                                        )
                                    )
                            )
                        }

                        // Soft outer glowing halo rim ONLY on active occupied slot
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .size(width = 47.dp, height = 43.dp)
                                    .border(
                                        width = 2.0.dp,
                                        color = slotColor.copy(alpha = 0.65f),
                                        shape = outerGlowShape
                                    )
                            )
                        }

                        // Frosted rounded-square tile (completely hollow & quiet when empty!)
                        Box(
                            modifier = Modifier
                                .size(width = 42.dp, height = 38.dp)
                                .clip(tileShape)
                                .background(
                                    if (hasItem) {
                                        Brush.verticalGradient(
                                            colors = if (isSelected) {
                                                listOf(
                                                    slotColor.copy(alpha = 0.62f),
                                                    slotColor.copy(alpha = 0.38f),
                                                    slotColor.copy(alpha = 0.56f)
                                                )
                                            } else {
                                                listOf(
                                                    slotColor.copy(alpha = 0.42f),
                                                    slotColor.copy(alpha = 0.24f),
                                                    slotColor.copy(alpha = 0.36f)
                                                )
                                            }
                                        )
                                    } else {
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                Color(0x280B0E14),
                                                Color(0x1C06080C)
                                            )
                                        )
                                    }
                                )
                                .border(
                                    width = when {
                                        isSelected -> 2.3.dp
                                        hasItem -> 1.6.dp
                                        else -> 1.0.dp
                                    },
                                    color = when {
                                        isSelected -> hotBorderColor.copy(alpha = 0.96f)
                                        hasItem -> hotBorderColor.copy(alpha = 0.78f)
                                        else -> Color.White.copy(alpha = 0.16f)
                                    },
                                    shape = tileShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (hasItem && slot != null) {
                                // Subtle curved top glass sheen
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .fillMaxWidth(0.74f)
                                        .height(5.dp)
                                        .padding(top = 2.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(
                                                    Color.White.copy(alpha = if (isSelected) 0.46f else 0.22f),
                                                    Color.Transparent
                                                )
                                            )
                                        )
                                )

                                // Glowing white inner glyph matching the reference aesthetic
                                PowerUpIconGlyph(
                                    type = slot.type,
                                    haloColor = if (isSelected) slotColor else slotColor.copy(alpha = 0.75f),
                                    glyphColor = if (isSelected) Color.White else Color.White.copy(alpha = 0.88f),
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
                                            .border(1.dp, Color.White.copy(alpha = 0.92f), CircleShape)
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
                            // Empty slots intentionally render NOTHING inside!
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
    haloColor: Color,
    glyphColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        when (type) {
            PowerUpType.MINE -> {
                for (i in 0 until 8) {
                    val a = i * (PI.toFloat() / 4f)
                    val s = Offset(cx + cos(a) * w * 0.22f, cy + sin(a) * h * 0.22f)
                    val e = Offset(cx + cos(a) * w * 0.45f, cy + sin(a) * h * 0.45f)
                    drawLine(haloColor.copy(alpha = 0.55f), s, e, strokeWidth = w * 0.17f, cap = StrokeCap.Round)
                    drawLine(glyphColor, s, e, strokeWidth = w * 0.09f, cap = StrokeCap.Round)
                }
                drawCircle(color = haloColor.copy(alpha = 0.45f), radius = w * 0.33f, center = Offset(cx, cy))
                drawCircle(color = glyphColor, radius = w * 0.24f, center = Offset(cx, cy))
                drawCircle(color = haloColor, radius = w * 0.09f, center = Offset(cx, cy))
            }
            PowerUpType.OIL_SLICK -> {
                val p = Path().apply {
                    moveTo(cx, h * 0.10f)
                    quadraticTo(w * 0.88f, h * 0.58f, w * 0.72f, h * 0.82f)
                    quadraticTo(cx, h * 0.94f, w * 0.28f, h * 0.82f)
                    quadraticTo(w * 0.12f, h * 0.58f, cx, h * 0.10f)
                    close()
                }
                drawPath(p, color = haloColor.copy(alpha = 0.55f), style = Stroke(width = w * 0.14f, join = StrokeJoin.Round))
                drawPath(p, color = glyphColor)
                drawCircle(
                    color = haloColor.copy(alpha = 0.8f),
                    radius = w * 0.09f,
                    center = Offset(cx - w * 0.10f, cy + h * 0.10f)
                )
            }
            PowerUpType.ENERGY_BOLT -> {
                val bolt = Path().apply {
                    moveTo(cx + w * 0.09f, h * 0.06f)
                    lineTo(cx - w * 0.24f, h * 0.52f)
                    lineTo(cx + w * 0.02f, h * 0.52f)
                    lineTo(cx - w * 0.12f, h * 0.94f)
                    lineTo(cx + w * 0.28f, h * 0.40f)
                    lineTo(cx + w * 0.02f, h * 0.40f)
                    close()
                }
                drawPath(bolt, color = haloColor.copy(alpha = 0.65f), style = Stroke(width = w * 0.14f, join = StrokeJoin.Round))
                drawPath(bolt, color = glyphColor)
            }
            PowerUpType.REPAIR -> {
                val handleStart = Offset(w * 0.24f, h * 0.78f)
                val handleEnd = Offset(w * 0.64f, h * 0.36f)
                drawLine(haloColor.copy(alpha = 0.55f), handleStart, handleEnd, strokeWidth = w * 0.24f, cap = StrokeCap.Round)
                drawLine(glyphColor, handleStart, handleEnd, strokeWidth = w * 0.13f, cap = StrokeCap.Round)

                val jaw = Path().apply {
                    moveTo(w * 0.56f, h * 0.22f)
                    lineTo(w * 0.76f, h * 0.14f)
                    lineTo(w * 0.88f, h * 0.26f)
                    lineTo(w * 0.72f, h * 0.38f)
                    lineTo(w * 0.82f, h * 0.44f)
                    lineTo(w * 0.66f, h * 0.52f)
                    lineTo(w * 0.52f, h * 0.38f)
                    close()
                }
                drawPath(jaw, color = haloColor.copy(alpha = 0.55f), style = Stroke(width = w * 0.12f, join = StrokeJoin.Round))
                drawPath(jaw, color = glyphColor)

                drawCircle(color = glyphColor, radius = w * 0.085f, center = Offset(w * 0.22f, h * 0.78f))
                drawCircle(color = haloColor.copy(alpha = 0.85f), radius = w * 0.036f, center = Offset(w * 0.22f, h * 0.78f))
            }
            PowerUpType.MACHINE_GUN -> {
                for (dx in floatArrayOf(-0.24f, 0f, 0.24f)) {
                    val bx = cx + w * dx
                    drawLine(haloColor.copy(alpha = 0.55f), Offset(bx, h * 0.84f), Offset(bx, h * 0.24f), strokeWidth = w * 0.18f, cap = StrokeCap.Round)
                    drawLine(glyphColor, Offset(bx, h * 0.82f), Offset(bx, h * 0.34f), strokeWidth = w * 0.12f, cap = StrokeCap.Butt)
                    drawCircle(color = glyphColor, radius = w * 0.065f, center = Offset(bx, h * 0.24f))
                }
            }
            PowerUpType.SHELLSHOCK -> {
                val r = w * 0.36f
                val hex = Path().apply {
                    for (i in 0 until 6) {
                        val a = i * (PI.toFloat() / 3f)
                        val px = cx + cos(a) * r
                        val py = cy + sin(a) * r
                        if (i == 0) moveTo(px, py) else lineTo(px, py)
                    }
                    close()
                }
                drawPath(hex, color = haloColor.copy(alpha = 0.62f), style = Stroke(width = w * 0.20f, join = StrokeJoin.Round))
                drawPath(hex, color = glyphColor, style = Stroke(width = w * 0.11f, join = StrokeJoin.Round))
            }
            PowerUpType.NITRO -> {
                // Iconic triple-chevron pyramid matching the reference screenshot
                val chevrons = arrayOf(
                    Offset(cx, h * 0.26f),
                    Offset(w * 0.28f, h * 0.58f),
                    Offset(w * 0.72f, h * 0.58f)
                )
                val half = w * 0.16f
                val drop = h * 0.16f
                for (c in chevrons) {
                    val p = Path().apply {
                        moveTo(c.x - half, c.y + drop)
                        lineTo(c.x, c.y)
                        lineTo(c.x + half, c.y + drop)
                    }
                    drawPath(p, color = haloColor.copy(alpha = 0.62f), style = Stroke(width = w * 0.19f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    drawPath(p, color = glyphColor, style = Stroke(width = w * 0.10f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
        }
    }
}
