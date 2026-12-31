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
import androidx.compose.foundation.layout.fillMaxSize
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
import com.example.ui.theme.TelemetryWhite
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Exact 3D perspective-angled holographic Power-Up Bag matching the user's reference:
 *  - 3 translucent frosted-glass rounded-square tiles fanned in a subtle 3D arc beneath the rear bumper
 *  - Left & right slots tilt gently inward with true perspective (`rotationY` / `rotationZ` / `cameraDistance`)
 *  - Active selected slot scales up boldly with crisp bright glowing rim, vivid radial bloom,
 *    soft asphalt light wash underneath, and luminous white outer-glow icon glyph
 *  - Empty slots appear as sleek faint frosted glass rounded outlines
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
    val activeGlowColor = selectedSlot?.let { Color(it.type.colorHex) }

    val curOnSelect by rememberUpdatedState(onSelectSlot)
    val curOnCycle by rememberUpdatedState(onCycleSlot)
    val curOnFire by rememberUpdatedState(onFire)

    Column(
        modifier = modifier
            .semantics { contentDescription = cdBag }
            .pointerInput(Unit) {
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
                                                curOnSelect(tappedSlot)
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
        // Show directional hint or lock distance only when actively dragging / locked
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
            // Soft neon asphalt light reflection pool directly underneath the active holographic tile
            if (activeGlowColor != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .width(172.dp)
                        .height(42.dp)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    activeGlowColor.copy(alpha = 0.50f),
                                    activeGlowColor.copy(alpha = 0.16f),
                                    Color.Transparent
                                )
                            )
                        )
                )
            }

            // 3D curved perspective fan of 3 frosted holographic rounded-square tiles
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                safeSlots.forEachIndexed { idx, slot ->
                    val isSelected = idx == selectedIndex
                    val hasItem = slot != null
                    val slotColor = slot?.let { Color(it.type.colorHex) } ?: Color(0xFFB5ECFF)
                    val activeAccent = if (hasItem) slotColor else Color(0xFFB5ECFF)

                    val targetScale = when {
                        isSelected -> 1.18f
                        hasItem -> 0.88f
                        else -> 0.84f
                    }
                    val animScale by animateFloatAsState(
                        targetValue = targetScale,
                        animationSpec = spring(stiffness = 380f, dampingRatio = 0.74f),
                        label = "bag_tile_scale_$idx"
                    )
                    val animGlowAlpha by animateFloatAsState(
                        targetValue = when {
                            isSelected && hasItem -> 0.86f
                            isSelected -> 0.56f
                            hasItem -> 0.34f
                            else -> 0.14f
                        },
                        animationSpec = spring(stiffness = 320f, dampingRatio = 0.82f),
                        label = "bag_tile_glow_$idx"
                    )
                    val animOffsetY by animateFloatAsState(
                        targetValue = when {
                            isSelected -> 3f
                            idx == 1 -> 1f
                            else -> -2f
                        },
                        animationSpec = spring(stiffness = 380f, dampingRatio = 0.78f),
                        label = "bag_tile_y_$idx"
                    )

                    val tiltY = when (idx) {
                        0 -> 16f
                        2 -> -16f
                        else -> 0f
                    }
                    val tiltZ = when (idx) {
                        0 -> -3f
                        2 -> 3f
                        else -> 0f
                    }
                    val tiltX = if (isSelected) 6f else 3f
                    val tileShape = RoundedCornerShape(10.dp)
                    val outerRimShape = RoundedCornerShape(12.dp)

                    Box(
                        modifier = Modifier
                            .zIndex(if (isSelected) 2f else 1f)
                            .minimumInteractiveComponentSize()
                            .size(width = 50.dp, height = 50.dp)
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
                        // Soft radial neon bloom halo behind active/loaded tile (strongest on active slot!)
                        if (hasItem || isSelected) {
                            Box(
                                modifier = Modifier
                                    .size(if (isSelected) 68.dp else 52.dp)
                                    .background(
                                        Brush.radialGradient(
                                            colors = listOf(
                                                activeAccent.copy(alpha = animGlowAlpha * 0.72f),
                                                activeAccent.copy(alpha = animGlowAlpha * 0.24f),
                                                Color.Transparent
                                            )
                                        )
                                    )
                            )
                        }

                        // Outer second neon white-cyan ring for the active selected tile (exact Blur double-border!)
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .size(width = 48.dp, height = 46.dp)
                                    .border(
                                        width = 1.4.dp,
                                        color = activeAccent.copy(alpha = 0.76f),
                                        shape = outerRimShape
                                    )
                            )
                        }

                        // Translucent dark glassmorphism rounded square tile
                        Box(
                            modifier = Modifier
                                .size(width = 43.dp, height = 41.dp)
                                .clip(tileShape)
                                .background(
                                    if (hasItem) {
                                        Brush.verticalGradient(
                                            colors = if (isSelected) {
                                                listOf(
                                                    slotColor.copy(alpha = 0.56f),
                                                    Color(0x55101824),
                                                    slotColor.copy(alpha = 0.44f)
                                                )
                                            } else {
                                                listOf(
                                                    Color(0x5C121923),
                                                    slotColor.copy(alpha = 0.28f)
                                                )
                                            }
                                        )
                                    } else {
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                Color(0x54111822),
                                                Color(0x3C0B1018)
                                            )
                                        )
                                    }
                                )
                                .border(
                                    width = when {
                                        isSelected -> 2.1.dp
                                        hasItem -> 1.5.dp
                                        else -> 1.1.dp
                                    },
                                    color = when {
                                        isSelected -> Color.White.copy(alpha = 0.96f)
                                        hasItem -> slotColor.copy(alpha = 0.88f)
                                        else -> TelemetryWhite.copy(alpha = 0.48f)
                                    },
                                    shape = tileShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (hasItem && slot != null) {
                                // Subtle curved top glass reflection strip
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .fillMaxWidth(0.76f)
                                        .height(5.dp)
                                        .padding(top = 2.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(
                                                    Color.White.copy(alpha = if (isSelected) 0.48f else 0.20f),
                                                    Color.Transparent
                                                )
                                            )
                                        )
                                )

                                // Thick luminous white inner icon glyph with neon halo
                                PowerUpIconGlyph(
                                    type = slot.type,
                                    haloColor = if (isSelected) slotColor else slotColor.copy(alpha = 0.75f),
                                    glyphColor = if (isSelected) Color.White else Color.White.copy(alpha = 0.90f),
                                    modifier = Modifier.size(if (isSelected) 27.dp else 22.dp)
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
                            } else {
                                // Hollow white/cyan hexagon-shield outline on empty/inactive slot (exact Blur aesthetic!)
                                Canvas(modifier = Modifier.size(22.dp)) {
                                    val r = size.minDimension * 0.40f
                                    val c = Offset(size.width * 0.5f, size.height * 0.5f)
                                    val hex = Path().apply {
                                        for (i in 0 until 6) {
                                            val a = i * (PI.toFloat() / 3f)
                                            val px = c.x + cos(a) * r
                                            val py = c.y + sin(a) * r
                                            if (i == 0) moveTo(px, py) else lineTo(px, py)
                                        }
                                        close()
                                    }
                                    if (isSelected) {
                                        drawPath(
                                            hex,
                                            color = Color(0xFF7BE8FF).copy(alpha = 0.55f),
                                            style = Stroke(width = 4.2.dp.toPx(), join = StrokeJoin.Round)
                                        )
                                    }
                                    drawPath(
                                        hex,
                                        color = if (isSelected) Color.White.copy(alpha = 0.96f) else TelemetryWhite.copy(alpha = 0.54f),
                                        style = Stroke(width = if (isSelected) 2.2.dp.toPx() else 1.5.dp.toPx(), join = StrokeJoin.Round)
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
                // Crisp diagonal open-end wrench (chave de boca) icon
                val handleStart = Offset(w * 0.24f, h * 0.78f)
                val handleEnd = Offset(w * 0.64f, h * 0.36f)
                drawLine(haloColor.copy(alpha = 0.55f), handleStart, handleEnd, strokeWidth = w * 0.24f, cap = StrokeCap.Round)
                drawLine(glyphColor, handleStart, handleEnd, strokeWidth = w * 0.13f, cap = StrokeCap.Round)

                // Open C-shaped wrench jaw angled at upper-right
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

                // Subtle bottom pommel ring notch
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
                // Iconic thick luminous hexagon ring straight out of the reference image!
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
                // Iconic luminous double upward chevron arrows straight out of the reference image!
                val bot = Path().apply {
                    moveTo(w * 0.18f, h * 0.72f)
                    lineTo(cx, h * 0.44f)
                    lineTo(w * 0.82f, h * 0.72f)
                }
                val top = Path().apply {
                    moveTo(w * 0.22f, h * 0.46f)
                    lineTo(cx, h * 0.18f)
                    lineTo(w * 0.78f, h * 0.46f)
                }
                drawPath(bot, color = haloColor.copy(alpha = 0.60f), style = Stroke(width = w * 0.22f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(top, color = haloColor.copy(alpha = 0.60f), style = Stroke(width = w * 0.22f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(bot, color = glyphColor, style = Stroke(width = w * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(top, color = glyphColor, style = Stroke(width = w * 0.11f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}
