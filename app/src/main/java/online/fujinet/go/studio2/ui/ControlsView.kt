package online.fujinet.go.studio2.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.view.Choreographer
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import online.fujinet.go.studio2.Hands
import online.fujinet.go.studio2.core.Controls
import online.fujinet.go.studio2.core.Machine
import online.fujinet.go.studio2.core.Native

/**
 * The touch controls. A plain View, not Compose: touches come here unbuffered,
 * straight from the event to the machine, and any number of fingers each hold
 * their own part.
 *
 * It also shows what every other source holds (a gamepad, a keyboard), as the
 * desktop's Controllers window does.
 */
@SuppressLint("ViewConstructor")
class ControlsView(context: Context) : View(context), Choreographer.FrameCallback {
    private val art = ControllerArt()
    private val dp = resources.displayMetrics.density

    var scene = Scene(Box(0f, 0f, 0f, 0f))
        set(value) { if (field != value) { releaseAll(); art.forget(); field = value; invalidate() } }
    var haptics = true
    var showBindings = false
        set(value) { if (field != value) { field = value; invalidate() } }
    var onPads: () -> Unit = {}
    var onMode: () -> Unit = {}

    private class Hold(val part: Part) { var bits = 0 }
    private val holds = HashMap<Int, Hold>()

    private var now = Controls()
    private var next = Controls()

    init { contentDescription = "Controllers" }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); Choreographer.getInstance().postFrameCallback(this) }
    override fun onDetachedFromWindow() {
        releaseAll()
        Choreographer.getInstance().removeFrameCallback(this)
        super.onDetachedFromWindow()
    }

    override fun doFrame(frameTimeNanos: Long) {
        Choreographer.getInstance().postFrameCallback(this)
        if (scene.parts.isEmpty()) return
        next.look()
        if (!next.v.contentEquals(now.v)) {
            now = next.also { next = now }
            invalidate()
        }
    }

    // ---- touch ---------------------------------------------------------------

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                if (e.actionMasked == MotionEvent.ACTION_DOWN) { releaseAll(); requestUnbufferedDispatch(e) }
                val i = e.actionIndex
                down(e.getPointerId(i), e.getX(i), e.getY(i))
            }
            MotionEvent.ACTION_MOVE ->
                for (i in 0 until e.pointerCount) holds[e.getPointerId(i)]?.let { move(it, e.getX(i), e.getY(i)) }
            // where a finger lifts is not a movement: it rolls as it goes
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP ->
                holds.remove(e.getPointerId(e.actionIndex))?.let { up(it, true) }
            MotionEvent.ACTION_CANCEL -> releaseAll()
        }
        return true
    }

    private fun down(id: Int, x: Float, y: Float) {
        val p = scene.parts.getOrNull(scene.hit(x, y)) ?: return
        // a second finger on the same stick changes nothing
        if (p.kind == Kind.STICK && holds.values.any { it.part === p }) return
        val h = Hold(p)
        holds[id] = h
        when (p.kind) {
            Kind.KEYS, Kind.STICK, Kind.FIRE -> move(h, x, y)
            Kind.CLEAR -> { Native.press(Machine.CLEAR, true); buzz() }
            Kind.PADS, Kind.MODE -> buzz()
        }
        invalidate()
    }

    /** A finger stays with the part it came down on, and slides from key to key over the whole of it. */
    private fun move(h: Hold, x: Float, y: Float) {
        val b = h.part.box
        val bits = when (h.part.kind) {
            Kind.KEYS -> keyBits(x, y, b, h.bits)
            Kind.STICK -> stickBits(x - b.cx, y - b.cy, b.w / 2, h.bits)
            Kind.FIRE -> fireBits(x, b, h.bits)
            else -> return
        }
        if (bits == h.bits) return
        val more = if (h.part.kind == Kind.STICK) h.bits == 0 else bits and h.bits.inv() != 0
        h.bits = bits
        send(h.part.pad)
        if (more) buzz()
    }

    private fun up(h: Hold, lifted: Boolean) {
        val p = h.part
        when (p.kind) {
            Kind.KEYS, Kind.STICK, Kind.FIRE -> send(p.pad)
            Kind.CLEAR -> if (holds.values.none { it.part === p }) Native.press(Machine.CLEAR, false)
            Kind.PADS -> if (lifted) onPads()
            Kind.MODE -> if (lifted) onMode()
        }
        invalidate()
    }

    /** Every finger's part of a keypad at once. */
    private fun send(pad: Int) = Hands.hold(Hands.From.SCREEN, pad,
        holds.values.fold(0) { all, h -> if (h.part.pad == pad) all or h.bits else all })

    fun releaseAll() {
        val all = holds.values.toList()
        holds.clear()
        all.forEach { up(it, false) }
    }

    private fun buzz() {
        if (haptics) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }

    // ---- drawing ----------------------------------------------------------------

    override fun onDraw(canvas: Canvas) {
        for (b in scene.bodies) art.body(canvas, b, dp)
        for (p in scene.parts) when (p.kind) {
            Kind.KEYS -> art.keys(canvas, p.box, now.pad(p.pad), dp)
            Kind.STICK -> art.stick(canvas, p.box, now.pad(p.pad), dp)
            Kind.FIRE -> art.fire(canvas, p.box, now.pad(p.pad), dp)
            Kind.CLEAR -> art.cap(canvas, p, now.clear, dp)
            Kind.PADS, Kind.MODE -> art.cap(canvas, p, holds.values.any { it.part === p }, dp)
        }
        if (showBindings) scene.parts.forEach { tags(canvas, it) }
    }

    private fun tags(canvas: Canvas, p: Part) {
        fun tag(target: Int, x: Float, y: Float, widest: Float) {
            val key = Native.bindingKey(target)
            val button = Native.padButtonNow(target)
            val names = listOfNotNull(
                if (key != 0) Native.keysymName(key).replace("Keypad ", "KP ") else null,
                if (button >= 0) Native.padButtonName(button) else null)
            if (names.isNotEmpty()) art.tag(canvas, x, y, names.joinToString(" / "), dp, widest)
        }
        fun mine(key: Int) = Machine.target(p.pad, key)
        val b = p.box
        when (p.kind) {
            Kind.KEYS -> for (k in 0 until Machine.KEYS) keyBox(b, k).let { tag(mine(k), it.cx, it.bottom - 6 * dp, it.w) }
            Kind.STICK -> RING.forEachIndexed { i, mask ->
                val a = Math.toRadians(i * 45.0)
                tag(mine(Integer.numberOfTrailingZeros(mask)), b.cx + (Math.sin(a) * b.w * 0.37f).toFloat(),
                    b.cy - (Math.cos(a) * b.w * 0.37f).toFloat() + 14 * dp, b.w * 0.27f)
            }
            Kind.FIRE -> fireBoxes(b).toList().forEachIndexed { i, k -> tag(mine(if (i == 0) 5 else 0), k.cx, k.bottom - 10 * dp, k.w) }
            Kind.CLEAR -> tag(Machine.CLEAR, b.cx, b.bottom - 4 * dp, b.w)
            Kind.PADS, Kind.MODE -> Unit
        }
    }
}
