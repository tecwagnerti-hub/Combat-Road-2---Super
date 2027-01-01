package com.example.showroom.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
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
import kotlin.math.abs

private fun powerUpDrawableRes(type: PowerUpType): Int = when (type) {
    PowerUpType.MINE -> R.drawable.ic_powerup_mine
    PowerUpType.ENERGY_BOLT -> R.drawable.ic_powerup_shunt
    PowerUpType.NITRO -> R.drawable.ic_powerup_nitro
    PowerUpType.SHELLSHOCK -> R.drawable.ic_powerup_shock
    PowerUpType.MACHINE_GUN -> R.drawable.ic_powerup_bolt
    PowerUpType.REPAIR -> R.drawable.ic_powerup_repair
    PowerUpType.OIL_SLICK -> R.drawable.ic_powerup_oil
}

/**
 * Floating 3-slot holographic Power-Up Bag using the exact cropped neon icons from the
 * user's reference image with amplified neon bloom:
 *  - Active occupied slot scales boldly with subtle 3D perspective tilt, intense outer neon
 *    glow pool, and double-layered neon icon rendering for extra punch
 *  - Secondary occupied slots render smaller & softer in the power-up's exact neon artwork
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
            // Intense neon light pool on the asphalt/bumper beneath the active slot
            if (activeGlowColor != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .width(184.dp)
                        .height(44.dp)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    activeGlowColor.copy(alpha = 0.72f),
                                    activeGlowColor.copy(alpha = 0.28f),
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
                            isSelected -> 1.28f
                            hasItem -> 0.90f
                            else -> 0.84f
                        },
                        animationSpec = spring(stiffness = 380f, dampingRatio = 0.76f),
                        label = "bag_tile_scale_$idx"
                    )
                    val animOffsetY by animateFloatAsState(
                        targetValue = if (isSelected) 2f else 0f,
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
                    val emptyTileShape = RoundedCornerShape(10.dp)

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
                        if (hasItem && slot != null) {
                            val painter = painterResource(powerUpDrawableRes(slot.type))

                            // Amplified outer neon radial aura behind the exact artwork
                            Box(
                                modifier = Modifier
                                    .size(if (isSelected) 78.dp else 56.dp)
                                    .background(
                                        Brush.radialGradient(
                                            colors = listOf(
                                                neonColor.copy(alpha = if (isSelected) 0.92f else 0.48f),
                                                neonColor.copy(alpha = if (isSelected) 0.40f else 0.16f),
                                                Color.Transparent
                                            )
                                        )
                                    )
                            )

                            // Soft magnified glow pass beneath sharp icon for extra-strong neon
                            Image(
                                painter = painter,
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .size(if (isSelected) 54.dp else 46.dp)
                                    .alpha(if (isSelected) 0.62f else 0.36f)
                            )

                            // Exact cropped neon icon straight from the user's reference image
                            Image(
                                painter = painter,
                                contentDescription = slot.type.shortLabel,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .alpha(if (isSelected) 1.0f else 0.86f)
                            )

                            // Charge counter badge (3 -> 2 -> 1 on Bolt / Machine Gun)
                            if (slot.type.maxCharges > 1 || slot.charges > 1) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(2.dp)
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
                        } else {
                            // Empty slot: completely hollow dark rounded outline with nothing inside
                            Box(
                                modifier = Modifier
                                    .size(width = 40.dp, height = 38.dp)
                                    .clip(emptyTileShape)
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                Color(0x280B0E14),
                                                Color(0x1C06080C)
                                            )
                                        )
                                    )
                                    .border(
                                        width = 1.0.dp,
                                        color = Color.White.copy(alpha = 0.16f),
                                        shape = emptyTileShape
                                    )
                            )
                        }
                    }
                }
            }
        }
    }
}
