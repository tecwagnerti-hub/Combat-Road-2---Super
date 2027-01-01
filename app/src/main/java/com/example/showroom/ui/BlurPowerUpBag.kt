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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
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
 * Floating 3-slot holographic Power-Up Bag with high-intensity neon tube borders and
 * rebuilt neon-linework icons matching the reference sheet:
 *  - Active occupied slot scales boldly with subtle 3D perspective tilt, bright double-bloom
 *    neon border, dark smoked-glass center for sharp contrast, and electric glowing icon glyph
 *  - Secondary occupied slots render smaller & softer in the power-up's neon color
 *  - Empty slots remain completely hollow dark-tinted rounded outlines (never selected or cycled)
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
                    shadow = Shadow(color = accent, offset = Offset.Zero, blurRadius = 10f)
                ),
                color = if (dragDirection != 0) Color.White else lerp(accent, Color.White, 0.35f),
                modifier = Modifier.padding(bottom = 2.dp)
            )
        }

        Box(contentAlignment = Alignment.Center) {
            // Intense neon asphalt reflection pool beneath the active tile
            if (activeGlowColor != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .width(178.dp)
                        .height(42.dp)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    activeGlowColor.copy(alpha = 0.68f),
                                    activeGlowColor.copy(alpha = 0.24f),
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
                    val neonColor = slot?.let { Color(it.type.colorHex) } ?: Color.Transparent
                    val hotCoreColor = if (hasItem) lerp(neonColor, Color.White, 0.62f) else Color.White.copy(alpha = 0.16f)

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
                    val midGlowShape = RoundedCornerShape(11.dp)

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
                        // Wide electric neon radial halo behind occupied tiles
                        if (hasItem) {
                            Box(
                                modifier = Modifier
                                    .size(if (isSelected) 76.dp else 56.dp)
                                    .background(
                                        Brush.radialGradient(
                                            colors = listOf(
                                                neonColor.copy(alpha = if (isSelected) 0.88f else 0.44f),
                                                neonColor.copy(alpha = if (isSelected) 0.36f else 0.14f),
                                                Color.Transparent
                                            )
                                        )
                                    )
                            )
                        }

                        // Multi-pass glowing outer neon tube rim on occupied tiles
                        if (hasItem) {
                            Box(
                                modifier = Modifier
                                    .size(width = 48.dp, height = 44.dp)
                                    .border(
                                        width = if (isSelected) 3.2.dp else 2.0.dp,
                                        color = neonColor.copy(alpha = if (isSelected) 0.56f else 0.34f),
                                        shape = outerGlowShape
                                    )
                            )
                            Box(
                                modifier = Modifier
                                    .size(width = 45.dp, height = 41.dp)
                                    .border(
                                        width = if (isSelected) 2.4.dp else 1.6.dp,
                                        color = neonColor.copy(alpha = if (isSelected) 0.94f else 0.72f),
                                        shape = midGlowShape
                                    )
                            )
                        }

                        // Smoked dark glass tile core so the vivid neon linework really pops!
                        Box(
                            modifier = Modifier
                                .size(width = 42.dp, height = 38.dp)
                                .clip(tileShape)
                                .background(
                                    if (hasItem) {
                                        Brush.radialGradient(
                                            colors = if (isSelected) {
                                                listOf(
                                                    Color(0xB8080A10),
                                                    neonColor.copy(alpha = 0.28f),
                                                    neonColor.copy(alpha = 0.48f)
                                                )
                                            } else {
                                                listOf(
                                                    Color(0xA6080A10),
                                                    neonColor.copy(alpha = 0.18f),
                                                    neonColor.copy(alpha = 0.30f)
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
                                        isSelected -> 2.1.dp
                                        hasItem -> 1.5.dp
                                        else -> 1.0.dp
                                    },
                                    color = when {
                                        isSelected -> hotCoreColor.copy(alpha = 0.98f)
                                        hasItem -> lerp(neonColor, Color.White, 0.42f).copy(alpha = 0.86f)
                                        else -> Color.White.copy(alpha = 0.16f)
                                    },
                                    shape = tileShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (hasItem && slot != null) {
                                PowerUpIconGlyph(
                                    type = slot.type,
                                    neonColor = neonColor,
                                    boost = if (isSelected) 1.0f else 0.72f,
                                    modifier = Modifier.size(if (isSelected) 30.dp else 24.dp)
                                )

                                // Charge counter badge (3 -> 2 -> 1 on Machine Gun / Bolt!)
                                if (slot.type.maxCharges > 1 || slot.charges > 1) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(1.5.dp)
                                            .clip(CircleShape)
                                            .background(AsphaltObsidian.copy(alpha = 0.92f))
                                            .border(1.2.dp, hotCoreColor, CircleShape)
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

private fun DrawScope.drawNeonPath(
    path: Path,
    neon: Color,
    core: Color,
    coreWidth: Float,
    boost: Float
) {
    drawPath(
        path,
        color = neon.copy(alpha = (0.34f * boost).coerceAtMost(0.55f)),
        style = Stroke(width = coreWidth * 4.4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    drawPath(
        path,
        color = neon.copy(alpha = (0.78f * boost).coerceAtMost(0.95f)),
        style = Stroke(width = coreWidth * 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    drawPath(
        path,
        color = core,
        style = Stroke(width = coreWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

private fun DrawScope.drawNeonLine(
    start: Offset,
    end: Offset,
    neon: Color,
    core: Color,
    coreWidth: Float,
    boost: Float
) {
    drawLine(neon.copy(alpha = (0.34f * boost).coerceAtMost(0.55f)), start, end, strokeWidth = coreWidth * 4.4f, cap = StrokeCap.Round)
    drawLine(neon.copy(alpha = (0.78f * boost).coerceAtMost(0.95f)), start, end, strokeWidth = coreWidth * 2.2f, cap = StrokeCap.Round)
    drawLine(core, start, end, strokeWidth = coreWidth, cap = StrokeCap.Round)
}

private fun DrawScope.drawNeonCircle(
    center: Offset,
    radius: Float,
    neon: Color,
    core: Color,
    coreWidth: Float,
    boost: Float
) {
    drawCircle(neon.copy(alpha = (0.34f * boost).coerceAtMost(0.55f)), radius, center, style = Stroke(width = coreWidth * 4.2f))
    drawCircle(neon.copy(alpha = (0.78f * boost).coerceAtMost(0.95f)), radius, center, style = Stroke(width = coreWidth * 2.1f))
    drawCircle(core, radius, center, style = Stroke(width = coreWidth))
}

@Composable
private fun PowerUpIconGlyph(
    type: PowerUpType,
    neonColor: Color,
    boost: Float,
    modifier: Modifier = Modifier
) {
    val coreColor = lerp(neonColor, Color.White, 0.72f)
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val sw = (w * 0.046f).coerceAtLeast(1.1f)

        when (type) {
            PowerUpType.MINE -> {
                // Spiked naval sea-mine: hollow inner ring, scalloped outer body, 8 sharp triangular spikes
                val rOuter = w * 0.255f
                drawNeonCircle(Offset(cx, cy), rOuter, neonColor, coreColor, sw, boost)
                drawNeonCircle(Offset(cx, cy), w * 0.088f, neonColor, coreColor, sw * 0.9f, boost)
                for (i in 0 until 8) {
                    val a = i * (PI.toFloat() / 4f)
                    val px = -sin(a) * w * 0.072f
                    val py = cos(a) * h * 0.072f
                    val b = Offset(cx + cos(a) * rOuter, cy + sin(a) * rOuter)
                    val tip = Offset(cx + cos(a) * w * 0.45f, cy + sin(a) * h * 0.45f)
                    val spike = Path().apply {
                        moveTo(b.x + px, b.y + py)
                        lineTo(tip.x, tip.y)
                        lineTo(b.x - px, b.y - py)
                        close()
                    }
                    drawNeonPath(spike, neonColor, coreColor, sw * 0.85f, boost)
                }
            }
            PowerUpType.ENERGY_BOLT -> {
                // SHUNT: Round core ball upper-center trailing sharp jagged downward flare spikes
                val ballC = Offset(cx, h * 0.31f)
                val ballR = w * 0.17f
                val burst = Path().apply {
                    moveTo(cx - w * 0.34f, h * 0.44f)
                    lineTo(cx - w * 0.26f, h * 0.30f)
                    lineTo(cx - w * 0.14f, h * 0.18f)
                    moveTo(cx + w * 0.34f, h * 0.44f)
                    lineTo(cx + w * 0.26f, h * 0.30f)
                    lineTo(cx + w * 0.14f, h * 0.18f)
                    // Sharp downward tail spikes fanning out
                    moveTo(cx - w * 0.35f, h * 0.45f)
                    lineTo(cx - w * 0.42f, h * 0.68f)
                    lineTo(cx - w * 0.24f, h * 0.56f)
                    lineTo(cx - w * 0.26f, h * 0.80f)
                    lineTo(cx - w * 0.10f, h * 0.62f)
                    lineTo(cx, h * 0.94f)
                    lineTo(cx + w * 0.10f, h * 0.62f)
                    lineTo(cx + w * 0.26f, h * 0.80f)
                    lineTo(cx + w * 0.24f, h * 0.56f)
                    lineTo(cx + w * 0.42f, h * 0.68f)
                    lineTo(cx + w * 0.35f, h * 0.45f)
                }
                drawNeonPath(burst, neonColor, coreColor, sw * 0.88f, boost)
                drawNeonCircle(ballC, ballR, neonColor, coreColor, sw, boost)
            }
            PowerUpType.NITRO -> {
                // 3 stacked hollow outlined neon-green upward chevrons
                for (i in 0 until 3) {
                    val topY = h * (0.10f + i * 0.22f)
                    val wingY = topY + h * 0.24f
                    val thick = h * 0.095f
                    val chev = Path().apply {
                        moveTo(cx, topY)
                        lineTo(w * 0.82f, wingY)
                        lineTo(w * 0.82f, wingY + thick)
                        lineTo(cx, topY + thick)
                        lineTo(w * 0.18f, wingY + thick)
                        lineTo(w * 0.18f, wingY)
                        close()
                    }
                    drawNeonPath(chev, neonColor, coreColor, sw * 0.88f, boost)
                }
            }
            PowerUpType.SHELLSHOCK -> {
                // SHOCK: Half-dome shield sitting on elliptical base with electric lightning arcs!
                val domeRect = Rect(cx - w * 0.30f, h * 0.42f, cx + w * 0.30f, h * 0.94f)
                val dome = Path().apply {
                    arcTo(domeRect, 180f, 180f, false)
                }
                val base = Path().apply {
                    addOval(Rect(cx - w * 0.30f, h * 0.61f, cx + w * 0.30f, h * 0.77f))
                }
                drawNeonPath(base, neonColor, coreColor, sw * 0.82f, boost)
                drawNeonPath(dome, neonColor, coreColor, sw * 0.96f, boost)

                // Center tall jagged lightning bolt
                val midBolt = Path().apply {
                    moveTo(cx - w * 0.04f, h * 0.06f)
                    lineTo(cx + w * 0.09f, h * 0.24f)
                    lineTo(cx - w * 0.05f, h * 0.29f)
                    lineTo(cx + w * 0.04f, h * 0.46f)
                }
                // Left & right erupting arcs
                val leftBolt = Path().apply {
                    moveTo(w * 0.22f, h * 0.52f)
                    lineTo(w * 0.10f, h * 0.34f)
                    lineTo(w * 0.18f, h * 0.30f)
                    lineTo(w * 0.06f, h * 0.16f)
                }
                val rightBolt = Path().apply {
                    moveTo(w * 0.78f, h * 0.52f)
                    lineTo(w * 0.90f, h * 0.34f)
                    lineTo(w * 0.82f, h * 0.30f)
                    lineTo(w * 0.94f, h * 0.16f)
                }
                val lowLeft = Path().apply {
                    moveTo(w * 0.19f, h * 0.62f)
                    lineTo(w * 0.05f, h * 0.52f)
                }
                val lowRight = Path().apply {
                    moveTo(w * 0.81f, h * 0.62f)
                    lineTo(w * 0.95f, h * 0.52f)
                }
                drawNeonPath(midBolt, neonColor, coreColor, sw * 0.88f, boost)
                drawNeonPath(leftBolt, neonColor, coreColor, sw * 0.78f, boost)
                drawNeonPath(rightBolt, neonColor, coreColor, sw * 0.78f, boost)
                drawNeonPath(lowLeft, neonColor, coreColor, sw * 0.72f, boost)
                drawNeonPath(lowRight, neonColor, coreColor, sw * 0.72f, boost)
            }
            PowerUpType.MACHINE_GUN -> {
                // BOLT: 3 vertical outlined bullets/rockets (center taller) with thruster flames
                val xs = floatArrayOf(w * 0.24f, cx, w * 0.76f)
                val tops = floatArrayOf(h * 0.20f, h * 0.08f, h * 0.20f)
                val bodyHalfW = w * 0.082f
                val botY = h * 0.66f
                for (i in xs.indices) {
                    val bx = xs[i]
                    val topY = tops[i]
                    val shoulderY = topY + h * 0.16f
                    val rocket = Path().apply {
                        moveTo(bx, topY)
                        quadraticTo(bx + bodyHalfW, shoulderY - h * 0.04f, bx + bodyHalfW, shoulderY)
                        lineTo(bx + bodyHalfW, botY)
                        lineTo(bx - bodyHalfW, botY)
                        lineTo(bx - bodyHalfW, shoulderY)
                        quadraticTo(bx - bodyHalfW, shoulderY - h * 0.04f, bx, topY)
                        close()
                    }
                    drawNeonPath(rocket, neonColor, coreColor, sw * 0.82f, boost)
                    drawNeonLine(
                        Offset(bx - bodyHalfW, shoulderY + h * 0.06f),
                        Offset(bx + bodyHalfW, shoulderY + h * 0.06f),
                        neonColor, coreColor, sw * 0.65f, boost
                    )
                    // Exhaust flame beneath each rocket
                    val flame = Path().apply {
                        moveTo(bx - bodyHalfW * 0.65f, botY + h * 0.05f)
                        lineTo(bx, botY + h * 0.26f)
                        lineTo(bx + bodyHalfW * 0.65f, botY + h * 0.05f)
                    }
                    drawNeonPath(flame, neonColor, coreColor, sw * 0.68f, boost)
                }
            }
            PowerUpType.REPAIR -> {
                // Outlined medical cross behind diagonal double-ended open-jaw wrench
                val cross = Path().apply {
                    moveTo(w * 0.36f, h * 0.14f); lineTo(w * 0.64f, h * 0.14f)
                    lineTo(w * 0.64f, h * 0.36f); lineTo(w * 0.86f, h * 0.36f)
                    lineTo(w * 0.86f, h * 0.64f); lineTo(w * 0.64f, h * 0.64f)
                    lineTo(w * 0.64f, h * 0.86f); lineTo(w * 0.36f, h * 0.86f)
                    lineTo(w * 0.36f, h * 0.64f); lineTo(w * 0.14f, h * 0.64f)
                    lineTo(w * 0.14f, h * 0.36f); lineTo(w * 0.36f, h * 0.36f)
                    close()
                }
                drawNeonPath(cross, neonColor, coreColor, sw * 0.72f, boost * 0.85f)

                val wrench = Path().apply {
                    // Upper-right open C-jaw -> shaft -> lower-left open C-jaw
                    moveTo(w * 0.68f, h * 0.16f)
                    lineTo(w * 0.56f, h * 0.28f)
                    lineTo(w * 0.28f, h * 0.56f)
                    lineTo(w * 0.16f, h * 0.68f)
                    lineTo(w * 0.22f, h * 0.76f)
                    lineTo(w * 0.32f, h * 0.68f)
                    lineTo(w * 0.36f, h * 0.72f)
                    lineTo(w * 0.26f, h * 0.82f)
                    lineTo(w * 0.34f, h * 0.86f)
                    lineTo(w * 0.44f, h * 0.72f)
                    lineTo(w * 0.72f, h * 0.44f)
                    lineTo(w * 0.86f, h * 0.34f)
                    lineTo(w * 0.82f, h * 0.26f)
                    lineTo(w * 0.72f, h * 0.36f)
                    lineTo(w * 0.68f, h * 0.32f)
                    lineTo(w * 0.76f, h * 0.22f)
                    close()
                }
                drawNeonPath(wrench, neonColor, coreColor, sw * 0.90f, boost)
            }
            PowerUpType.OIL_SLICK -> {
                // Tall neon-white teardrop suspended over wide undulating splash puddle + droplets
                val drop = Path().apply {
                    moveTo(cx, h * 0.08f)
                    quadraticTo(w * 0.72f, h * 0.44f, w * 0.63f, h * 0.60f)
                    quadraticTo(cx, h * 0.70f, w * 0.37f, h * 0.60f)
                    quadraticTo(w * 0.28f, h * 0.44f, cx, h * 0.08f)
                    close()
                }
                val puddle = Path().apply {
                    addOval(Rect(w * 0.10f, h * 0.70f, w * 0.90f, h * 0.89f))
                }
                val splashL = Path().apply {
                    moveTo(w * 0.25f, h * 0.66f)
                    quadraticTo(w * 0.14f, h * 0.56f, w * 0.11f, h * 0.48f)
                }
                val splashR = Path().apply {
                    moveTo(w * 0.75f, h * 0.66f)
                    quadraticTo(w * 0.86f, h * 0.56f, w * 0.89f, h * 0.48f)
                }
                drawNeonPath(puddle, neonColor, coreColor, sw * 0.82f, boost)
                drawNeonPath(splashL, neonColor, coreColor, sw * 0.68f, boost)
                drawNeonPath(splashR, neonColor, coreColor, sw * 0.68f, boost)
                drawNeonPath(drop, neonColor, coreColor, sw * 0.96f, boost)
                drawNeonLine(
                    Offset(cx - w * 0.08f, h * 0.52f),
                    Offset(cx - w * 0.05f, h * 0.34f),
                    neonColor, coreColor, sw * 0.55f, boost * 0.8f
                )
            }
        }
    }
}
