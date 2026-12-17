package io.github.michelelopsdev.paganrebirth.ui

import org.lwjgl.glfw.GLFW
import org.lwjgl.glfw.GLFWGamepadState
import kotlin.math.abs

/**
 * I pad sul PC con GLFW di LWJGL (docs/27): GLFW riconosce i pad con la tabella di SDL e dà tasti e stick con i nomi
 * dell'Xbox. Non manda eventi: a ogni [poll] si legge lo stato di ogni pad e si confronta con quello di prima (premuto,
 * lasciato, staccato). Va chiamato sempre dallo stesso thread, quello che l'ha aperto ([open]).
 */
class GlfwPads private constructor() : PadReader {
    private val state = GLFWGamepadState.create()

    /** I tasti giù di ogni pad alla lettura prima (un bit per tasto di [Btn]). */
    private val last = HashMap<Int, Int>()

    override fun poll(followed: Int?): Pair<List<Pair<Int, Raw>>, List<Stick>?> {
        GLFW.glfwPollEvents() // (attaccare e staccare i pad arriva da qui)
        val raw = mutableListOf<Pair<Int, Raw>>()
        var sticks: List<Stick>? = null
        for (jid in GLFW.GLFW_JOYSTICK_1..GLFW.GLFW_JOYSTICK_LAST) {
            if (!GLFW.glfwJoystickIsGamepad(jid) || !GLFW.glfwGetGamepadState(jid, state)) {
                if (last.remove(jid) != null) raw += jid to Raw.Gone
                continue
            }
            var mask = 0
            for ((i, b) in Btn.entries.withIndex()) if (down(b)) mask = mask or (1 shl i)
            val before = last.put(jid, mask) ?: 0
            for ((i, b) in Btn.entries.withIndex()) {
                val bit = 1 shl i
                if (mask and bit != 0 && before and bit == 0) raw += jid to Raw.Press(b)
                if (mask and bit == 0 && before and bit != 0) raw += jid to Raw.Release(b)
            }
            // (Gli assi di GLFW sono già quelli dello schermo: in su è negativo.)
            val left = Stick(axis(GLFW.GLFW_GAMEPAD_AXIS_LEFT_X), axis(GLFW.GLFW_GAMEPAD_AXIS_LEFT_Y))
            val right = Stick(axis(GLFW.GLFW_GAMEPAD_AXIS_RIGHT_X), axis(GLFW.GLFW_GAMEPAD_AXIS_RIGHT_Y))
            if (listOf(left.x, left.y, right.x, right.y).any { abs(it) > 0.5f }) raw += jid to Raw.Axis(far = true)
            if (jid == followed) sticks = listOf(left, right)
        }
        return raw to sticks
    }

    private fun axis(a: Int): Float = state.axes(a)

    /** Il tasto [b] è giù; i grilletti (assi da -1 a 1) contano da metà corsa. */
    private fun down(b: Btn): Boolean = when (b) {
        Btn.LT -> axis(GLFW.GLFW_GAMEPAD_AXIS_LEFT_TRIGGER) > 0f
        Btn.RT -> axis(GLFW.GLFW_GAMEPAD_AXIS_RIGHT_TRIGGER) > 0f
        else -> state.buttons(BUTTONS.getValue(b)).toInt() == GLFW.GLFW_PRESS
    }

    companion object {
        private val BUTTONS = mapOf(
            Btn.A to GLFW.GLFW_GAMEPAD_BUTTON_A, Btn.B to GLFW.GLFW_GAMEPAD_BUTTON_B,
            Btn.X to GLFW.GLFW_GAMEPAD_BUTTON_X, Btn.Y to GLFW.GLFW_GAMEPAD_BUTTON_Y,
            Btn.LB to GLFW.GLFW_GAMEPAD_BUTTON_LEFT_BUMPER, Btn.RB to GLFW.GLFW_GAMEPAD_BUTTON_RIGHT_BUMPER,
            Btn.START to GLFW.GLFW_GAMEPAD_BUTTON_START, Btn.BACK to GLFW.GLFW_GAMEPAD_BUTTON_BACK,
            Btn.L3 to GLFW.GLFW_GAMEPAD_BUTTON_LEFT_THUMB, Btn.R3 to GLFW.GLFW_GAMEPAD_BUTTON_RIGHT_THUMB,
            Btn.D_UP to GLFW.GLFW_GAMEPAD_BUTTON_DPAD_UP, Btn.D_DOWN to GLFW.GLFW_GAMEPAD_BUTTON_DPAD_DOWN,
            Btn.D_LEFT to GLFW.GLFW_GAMEPAD_BUTTON_DPAD_LEFT, Btn.D_RIGHT to GLFW.GLFW_GAMEPAD_BUTTON_DPAD_RIGHT,
        )

        /**
         * GLFW aperto per i pad, o null se non parte (sul Mac GLFW vuole il thread principale, che è di AWT; un sistema
         * senza schermo; i file nativi che non si caricano): allora si gioca senza pad, come prima.
         */
        fun open(): GlfwPads? = runCatching {
            if (System.getProperty("os.name").orEmpty().lowercase().contains("mac")) return null
            GLFW.glfwInitHint(GLFW.GLFW_JOYSTICK_HAT_BUTTONS, GLFW.GLFW_FALSE)
            if (GLFW.glfwInit()) GlfwPads() else null
        }.getOrNull()
    }
}
