package online.fujinet.go.studio2

import android.view.InputDevice
import android.view.KeyEvent
import online.fujinet.go.studio2.core.Native

/** Hardware keys as the session's keysyms: the physical key on a US layout, as
 *  the desktops do it, so WASD stays WASD on any keyboard. */
object Keys {
    const val LSHIFT = 0xffe1
    const val LCTRL = 0xffe3
    const val LALT = 0xffe9
    const val ESCAPE = 0xff1b
    const val RETURN = 0xff0d
    const val BACKSPACE = 0xff08
    const val TAB = 0xff09
    const val LEFT = 0xff51
    const val UP = 0xff52
    const val RIGHT = 0xff53
    const val DOWN = 0xff54

    fun isKeyboard(e: KeyEvent): Boolean {
        val d = e.device ?: return true       // injected
        return d.isVirtual || d.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC || d.supportsSource(InputDevice.SOURCE_KEYBOARD)
    }

    fun keysym(e: KeyEvent): Int {
        if (e.scanCode != 0) Native.keysymFromEvdev(e.scanCode).let { if (it != 0) return it }
        return when (val k = e.keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> UP
            KeyEvent.KEYCODE_DPAD_DOWN -> DOWN
            KeyEvent.KEYCODE_DPAD_LEFT -> LEFT
            KeyEvent.KEYCODE_DPAD_RIGHT -> RIGHT
            KeyEvent.KEYCODE_ESCAPE -> ESCAPE
            KeyEvent.KEYCODE_ENTER -> RETURN
            KeyEvent.KEYCODE_DEL -> BACKSPACE
            KeyEvent.KEYCODE_TAB -> TAB
            KeyEvent.KEYCODE_SHIFT_LEFT -> LSHIFT
            KeyEvent.KEYCODE_CTRL_LEFT -> LCTRL
            KeyEvent.KEYCODE_ALT_LEFT -> LALT
            KeyEvent.KEYCODE_NUMPAD_ENTER -> 0xff8d
            in KeyEvent.KEYCODE_F1..KeyEvent.KEYCODE_F12 -> 0xffbe + k - KeyEvent.KEYCODE_F1
            in KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_9 -> 0xffb0 + k - KeyEvent.KEYCODE_NUMPAD_0
            else -> e.getUnicodeChar(0).takeIf { it in 0x20..0x7e } ?: 0
        }
    }
}
