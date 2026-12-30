package online.fujinet.go.studio2.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.view.KeyEvent
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import online.fujinet.go.studio2.Hands
import online.fujinet.go.studio2.MainActivity
import online.fujinet.go.studio2.core.Controls

/** Its part of the screen. */
const val REMOTE_KEYPAD = 0.26f

/** The keypads beside the picture, for a remote or a gamepad: the arrows go
 *  from key to key, OK presses one, Back puts them away. */
@Composable
fun RemoteKeypad(ui: Ui) = Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterEnd) {
    AndroidView({ RemoteKeypadView(it) { ui.closeAll() } },
        Modifier.fillMaxHeight().fillMaxWidth(REMOTE_KEYPAD).padding(10.dp))
}

/** The key that an arrow goes to from [key] of keypad [pad]: 0 is below the 8,
 *  and past it B is below A. */
fun keyBeside(pad: Int, key: Int, code: Int): Pair<Int, Int> = when (code) {
    KeyEvent.KEYCODE_DPAD_LEFT -> pad to if (key != 0 && key % 3 != 1) key - 1 else key
    KeyEvent.KEYCODE_DPAD_RIGHT -> pad to if (key % 3 != 0) key + 1 else key
    KeyEvent.KEYCODE_DPAD_UP -> when {
        key == 0 -> pad to 8
        key > 3 -> pad to key - 3
        else -> if (pad == 1) 0 to 0 else pad to key
    }
    KeyEvent.KEYCODE_DPAD_DOWN -> when {
        key == 0 -> if (pad == 0) 1 to 2 else pad to key
        key > 6 -> pad to 0
        else -> pad to key + 3
    }
    else -> pad to key
}

@SuppressLint("ViewConstructor")
private class RemoteKeypadView(context: Context, private val close: () -> Unit) : View(context) {
    private val art = ControllerArt()
    private val dp = resources.displayMetrics.density
    private var scene = Scene(Box(0f, 0f, 0f, 0f))
    private val now = Controls()
    /** The key it is on; A's 1 at first, which is what menus ask for. */
    private var at = 0 to 1
    private var held: Pair<Int, Int>? = null

    init { isFocusable = true; isFocusableInTouchMode = true; defaultFocusHighlightEnabled = false; contentDescription = "Keypads" }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); post { requestFocus() } }
    override fun onDetachedFromWindow() { release(); super.onDetachedFromWindow() }
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        art.forget()
        scene = Layout.alone(Box(0f, 0f, w.toFloat(), h.toFloat()), dp)
    }

    private fun release() { held?.let { Hands.hold(Hands.From.REMOTE, it.first, 0) }; held = null; invalidate() }

    override fun onKeyDown(code: Int, event: KeyEvent): Boolean {
        when (code) {
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN ->
                at = keyBeside(at.first, at.second, code)
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_BUTTON_A ->
                if (event.repeatCount == 0) { release(); held = at; Hands.hold(Hands.From.REMOTE, at.first, 1 shl at.second) }
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> if (event.repeatCount == 0) close()
            else -> return super.onKeyDown(code, event)
        }
        invalidate()
        return true
    }

    override fun onKeyUp(code: Int, event: KeyEvent): Boolean = when (code) {
        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_BUTTON_A -> {
            val key = held
            if (event.eventTime - event.downTime >= MainActivity.SHORTEST_MS) release()
            else postDelayed({ if (held === key) release() }, MainActivity.SHORTEST_MS)
            true
        }
        else -> super.onKeyUp(code, event)
    }

    override fun onDraw(canvas: Canvas) {
        now.look()
        for (b in scene.bodies) art.body(canvas, b, dp)
        for (p in scene.parts) {
            art.keys(canvas, p.box, now.pad(p.pad), dp)
            if (p.pad == at.first) art.chosen(canvas, keyBox(p.box, at.second), dp)
        }
    }
}
