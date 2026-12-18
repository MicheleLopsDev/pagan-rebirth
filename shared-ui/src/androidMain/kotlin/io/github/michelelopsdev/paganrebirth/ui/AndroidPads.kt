package io.github.michelelopsdev.paganrebirth.ui

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent

/**
 * I pad su Android (docs/60): l'attività passa qui tasti e assi dei gamepad, che finiscono in un [PadState] letto dal
 * gioco come i pad del PC. True se l'evento era di un pad (allora non va oltre).
 */
object AndroidPads {
    val state = PadState()

    private val KEYS = mapOf(
        KeyEvent.KEYCODE_BUTTON_A to Btn.A, KeyEvent.KEYCODE_BUTTON_B to Btn.B,
        KeyEvent.KEYCODE_BUTTON_X to Btn.X, KeyEvent.KEYCODE_BUTTON_Y to Btn.Y,
        KeyEvent.KEYCODE_BUTTON_L1 to Btn.LB, KeyEvent.KEYCODE_BUTTON_R1 to Btn.RB,
        KeyEvent.KEYCODE_BUTTON_L2 to Btn.LT, KeyEvent.KEYCODE_BUTTON_R2 to Btn.RT,
        KeyEvent.KEYCODE_BUTTON_START to Btn.START, KeyEvent.KEYCODE_BUTTON_SELECT to Btn.BACK,
        KeyEvent.KEYCODE_BUTTON_THUMBL to Btn.L3, KeyEvent.KEYCODE_BUTTON_THUMBR to Btn.R3,
        KeyEvent.KEYCODE_DPAD_UP to Btn.D_UP, KeyEvent.KEYCODE_DPAD_DOWN to Btn.D_DOWN,
        KeyEvent.KEYCODE_DPAD_LEFT to Btn.D_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT to Btn.D_RIGHT,
    )

    private fun isPad(source: Int) =
        source and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD || source and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK

    fun key(event: KeyEvent): Boolean {
        if (!isPad(event.source)) return false
        val btn = KEYS[event.keyCode] ?: return false
        if (event.repeatCount == 0) state.button(event.deviceId, btn, event.action == KeyEvent.ACTION_DOWN)
        return true
    }

    fun motion(event: MotionEvent): Boolean {
        if (!isPad(event.source) || event.action != MotionEvent.ACTION_MOVE) return false
        fun a(axis: Int) = event.getAxisValue(axis)
        state.axes(
            event.deviceId,
            Stick(a(MotionEvent.AXIS_X), a(MotionEvent.AXIS_Y)),
            Stick(a(MotionEvent.AXIS_Z), a(MotionEvent.AXIS_RZ)),
            lt = maxOf(a(MotionEvent.AXIS_LTRIGGER), a(MotionEvent.AXIS_BRAKE)),
            rt = maxOf(a(MotionEvent.AXIS_RTRIGGER), a(MotionEvent.AXIS_GAS)),
            hatX = a(MotionEvent.AXIS_HAT_X),
            hatY = a(MotionEvent.AXIS_HAT_Y),
        )
        return true
    }

    /** Un dispositivo staccato. */
    fun removed(deviceId: Int) = state.removed(deviceId)
}
