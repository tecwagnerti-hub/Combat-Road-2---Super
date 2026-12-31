package com.example.showroom.ui

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.unit.dp
import com.example.ui.theme.RaceAmber
import com.example.ui.theme.RaceOrange
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Unified menu input action mapped from keyboard, gamepad/joystick, and D-pad.
 */
enum class MenuInputAction {
    UP,
    DOWN,
    LEFT,
    RIGHT,
    CONFIRM,
    BACK,
    TAB_PREV,
    TAB_NEXT,
    OPTIONS,
    START
}

/**
 * Converts a KeyEvent into a MenuInputAction on ACTION_DOWN (ignoring repeats except arrows).
 */
fun keyEventToMenuAction(event: KeyEvent): MenuInputAction? {
    if (event.action != KeyEvent.ACTION_DOWN) return null
    val isRepeat = event.repeatCount > 0
    return when (event.keyCode) {
        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> MenuInputAction.UP
        KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> MenuInputAction.DOWN
        KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> MenuInputAction.LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> MenuInputAction.RIGHT
        KeyEvent.KEYCODE_ENTER,
        KeyEvent.KEYCODE_NUMPAD_ENTER,
        KeyEvent.KEYCODE_DPAD_CENTER,
        KeyEvent.KEYCODE_SPACE,
        KeyEvent.KEYCODE_BUTTON_A -> if (!isRepeat) MenuInputAction.CONFIRM else null
        KeyEvent.KEYCODE_ESCAPE,
        KeyEvent.KEYCODE_BACK,
        KeyEvent.KEYCODE_BUTTON_B -> if (!isRepeat) MenuInputAction.BACK else null
        KeyEvent.KEYCODE_Q,
        KeyEvent.KEYCODE_BUTTON_L1,
        KeyEvent.KEYCODE_PAGE_UP -> if (!isRepeat) MenuInputAction.TAB_PREV else null
        KeyEvent.KEYCODE_E,
        KeyEvent.KEYCODE_BUTTON_R1,
        KeyEvent.KEYCODE_PAGE_DOWN -> if (!isRepeat) MenuInputAction.TAB_NEXT else null
        KeyEvent.KEYCODE_O,
        KeyEvent.KEYCODE_BUTTON_X,
        KeyEvent.KEYCODE_BUTTON_SELECT,
        KeyEvent.KEYCODE_MENU -> if (!isRepeat) MenuInputAction.OPTIONS else null
        KeyEvent.KEYCODE_BUTTON_START -> if (!isRepeat) MenuInputAction.START else null
        KeyEvent.KEYCODE_TAB -> if (!isRepeat) {
            if (event.isShiftPressed) MenuInputAction.TAB_PREV else MenuInputAction.TAB_NEXT
        } else null
        else -> null
    }
}

/**
 * Stateful analog-stick / hat-switch decoder for navigating Compose menus with a joystick.
 */
class JoystickMenuRepeatDecoder {
    private var lastDirX = 0
    private var lastDirY = 0
    private var lastRepeatMs = 0L

    fun decode(event: MotionEvent): MenuInputAction? {
        if ((event.source and InputDevice.SOURCE_JOYSTICK) != InputDevice.SOURCE_JOYSTICK &&
            (event.source and InputDevice.SOURCE_GAMEPAD) != InputDevice.SOURCE_GAMEPAD
        ) {
            return null
        }
        val rawX = event.getAxisValue(MotionEvent.AXIS_X)
        val hatX = event.getAxisValue(MotionEvent.AXIS_HAT_X)
        val axisX = if (abs(rawX) > abs(hatX)) rawX else hatX

        val rawY = event.getAxisValue(MotionEvent.AXIS_Y)
        val hatY = event.getAxisValue(MotionEvent.AXIS_HAT_Y)
        val axisY = if (abs(rawY) > abs(hatY)) rawY else hatY

        val dirX = when {
            axisX < -0.52f -> -1
            axisX > 0.52f -> 1
            else -> 0
        }
        val dirY = when {
            axisY < -0.52f -> -1
            axisY > 0.52f -> 1
            else -> 0
        }

        val now = System.currentTimeMillis()
        val changed = dirX != lastDirX || dirY != lastDirY
        val repeatOk = (dirX != 0 || dirY != 0) && (now - lastRepeatMs >= 210L)
        if (!changed && !repeatOk) return null

        lastDirX = dirX
        lastDirY = dirY
        if (dirX == 0 && dirY == 0) return null
        lastRepeatMs = now

        return when {
            abs(axisY) >= abs(axisX) && dirY < 0 -> MenuInputAction.UP
            abs(axisY) >= abs(axisX) && dirY > 0 -> MenuInputAction.DOWN
            dirX < 0 -> MenuInputAction.LEFT
            dirX > 0 -> MenuInputAction.RIGHT
            else -> null
        }
    }
}

/**
 * Custom dark motorsport Indication replacing Compose's default whitish focus/hover overlay.
 * Prevents the entire screen or buttons from turning washed-out white when keyboard/mouse/gamepad is active.
 */
object MotorsportDarkIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        MotorsportDarkIndicationNode(interactionSource)

    override fun hashCode(): Int = 31337
    override fun equals(other: Any?): Boolean = other === this
}

private class MotorsportDarkIndicationNode(
    private val interactionSource: InteractionSource
) : Modifier.Node(), DrawModifierNode {
    private var isPressed = false
    private var isHovered = false
    private var isFocused = false

    override fun onAttach() {
        coroutineScope.launch {
            var pressCount = 0
            var hoverCount = 0
            var focusCount = 0
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> pressCount++
                    is PressInteraction.Release, is PressInteraction.Cancel -> pressCount--
                    is HoverInteraction.Enter -> hoverCount++
                    is HoverInteraction.Exit -> hoverCount--
                    is FocusInteraction.Focus -> focusCount++
                    is FocusInteraction.Unfocus -> focusCount--
                }
                val newPressed = pressCount > 0
                val newHovered = hoverCount > 0
                val newFocused = focusCount > 0
                if (newPressed != isPressed || newHovered != isHovered || newFocused != isFocused) {
                    isPressed = newPressed
                    isHovered = newHovered
                    isFocused = newFocused
                    invalidateDraw()
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        when {
            isPressed -> drawRect(color = RaceOrange.copy(alpha = 0.20f), size = size)
            isFocused -> drawRect(color = RaceAmber.copy(alpha = 0.12f), size = size)
            isHovered -> drawRect(color = Color(0x18FF8A2B), size = size)
        }
    }
}

/**
 * Crisp motorsport focus ring (amber/orange glow) for keyboard/gamepad cursor navigation.
 */
fun Modifier.motorsportFocusedBorder(isFocused: Boolean, shape: Shape): Modifier =
    if (isFocused) {
        this.border(width = 2.5.dp, color = RaceAmber, shape = shape)
    } else {
        this
    }
