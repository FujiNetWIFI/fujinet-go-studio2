package online.fujinet.go.studio2

import android.content.pm.PackageManager
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.MotionEvent.PointerCoords
import android.view.MotionEvent.PointerProperties
import android.view.View
import android.view.ViewGroup
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlin.math.cos
import kotlin.math.sin
import online.fujinet.go.studio2.core.Controls
import online.fujinet.go.studio2.core.Machine
import online.fujinet.go.studio2.core.Native
import online.fujinet.go.studio2.ui.ControlsView
import online.fujinet.go.studio2.ui.Kind
import online.fujinet.go.studio2.ui.RING
import online.fujinet.go.studio2.ui.fireBoxes
import online.fujinet.go.studio2.ui.keyBox
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Fingers and keys, all the way to the machine. */
@RunWith(AndroidJUnit4::class)
class MachineTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private lateinit var scenario: ActivityScenario<MainActivity>
    private lateinit var view: ControlsView
    // a TV has no touch controls, whatever it says about its screen
    private val touch = !inst.targetContext.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)

    @Before fun start() {
        inst.runOnMainSync { if (Session.ready) { Prefs.controls.on = true; Touch.keep(0, Touch()) } }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitFor("running") { Session.state.value == Session.State.RUNNING }
        Session.resetToConfig()
        waitFor("CONFIG") { state().run { running && crc == 0 } }
        layout(Touch())
        SystemClock.sleep(500)
        if (touch) waitFor("a controls view") {
            var found: ControlsView? = null
            scenario.onActivity { found = find(it.window.decorView) }
            found?.let { view = it }
            found != null && found!!.scene.parts.isNotEmpty()
        }
    }

    @After fun end() {
        layout(Touch())
        scenario.close()
    }

    private fun layout(t: Touch) {
        inst.runOnMainSync { Prefs.controls.on = true; Touch.keep(0, t) }
        if (::view.isInitialized) waitFor("$t") { view.scene.parts.any { it.kind == if (t.stick) Kind.STICK else Kind.KEYS } }
    }

    private fun find(v: View): ControlsView? = when (v) {
        is ControlsView -> v
        is ViewGroup -> (0 until v.childCount).firstNotNullOfOrNull { find(v.getChildAt(it)) }
        else -> null
    }

    private fun waitFor(what: String, ok: () -> Boolean) {
        val end = SystemClock.uptimeMillis() + 20_000
        while (!ok()) { assertTrue("no $what", SystemClock.uptimeMillis() < end); SystemClock.sleep(20) }
    }

    private fun state() = Controls().look()

    private fun part(kind: Kind, pad: Int = 0) = view.scene.parts.first { it.kind == kind && it.pad == pad }
    private fun held(p: Int = 0) = state().pad(p)

    // ---- fingers ----
    private val fingers = sortedMapOf<Int, Pair<Float, Float>>()
    private var downAt = 0L

    private fun send(action: Int) {
        val ids = fingers.keys.toList()
        val at = IntArray(2)
        inst.runOnMainSync { view.getLocationOnScreen(at) }
        val props = ids.map { PointerProperties().apply { id = it; toolType = MotionEvent.TOOL_TYPE_FINGER } }.toTypedArray()
        val coords = ids.map { i -> PointerCoords().apply { x = fingers[i]!!.first + at[0]; y = fingers[i]!!.second + at[1]; pressure = 1f; size = 1f } }.toTypedArray()
        val e = MotionEvent.obtain(downAt, SystemClock.uptimeMillis(), action, ids.size, props, coords, 0, 0, 1f, 1f, 0, 0,
            android.view.InputDevice.SOURCE_TOUCHSCREEN, 0)
        inst.sendPointerSync(e)
        e.recycle()
    }
    private fun index(id: Int) = fingers.keys.indexOf(id) shl MotionEvent.ACTION_POINTER_INDEX_SHIFT
    private fun down(id: Int, x: Float, y: Float) {
        if (fingers.isEmpty()) downAt = SystemClock.uptimeMillis()
        fingers[id] = x to y
        send(if (fingers.size == 1) MotionEvent.ACTION_DOWN else MotionEvent.ACTION_POINTER_DOWN or index(id))
    }
    private fun move(id: Int, x: Float, y: Float) { fingers[id] = x to y; send(MotionEvent.ACTION_MOVE) }
    private fun up(id: Int) {
        send(if (fingers.size == 1) MotionEvent.ACTION_UP else MotionEvent.ACTION_POINTER_UP or index(id))
        fingers.remove(id)
    }

    private fun bit(key: Int) = 1 shl key
    private fun at(key: Int, pad: Int = 0) = keyBox(part(Kind.KEYS, pad).box, key)

    @Test fun everyKeyOfBothKeypads() {
        assumeTrue(touch)
        for (p in 0..1) for (k in 0..9) {
            down(0, at(k, p).cx, at(k, p).cy)
            assertEquals("$p $k", bit(k), held(p))
            assertEquals("$p $k on the other", 0, held(1 - p))
            up(0)
            assertEquals(0, held(p))
        }
    }

    @Test fun aThumbSlidesAndTwoHoldTwo() {
        assumeTrue(touch)
        down(0, at(4).cx, at(4).cy)
        val seen = arrayListOf(held())
        for (i in 1..40) {
            move(0, at(4).cx + (at(6).cx - at(4).cx) * i / 40, at(4).cy)
            if (held() != seen.last()) seen += held()
        }
        assertEquals("from the 4 to the 6 without letting go", listOf(bit(4), bit(5), bit(6)), seen)
        down(1, at(0).cx, at(0).cy)
        assertEquals(bit(6) or bit(0), held())
        down(2, at(5, 1).cx, at(5, 1).cy)
        assertEquals(bit(5), held(1))
        assertEquals(bit(6) or bit(0), held())
        up(0)
        assertEquals(bit(0), held())
        up(1); up(2)
        assertEquals(0, held() or held(1))
    }

    @Test fun roundTheStickAndFire() {
        assumeTrue(touch)
        layout(Touch(0, stick = true))
        val b = part(Kind.STICK).box
        fun at(deg: Double) = Math.toRadians(deg).let { b.cx + (sin(it) * b.w * 0.35f).toFloat() to b.cy - (cos(it) * b.h * 0.35f).toFloat() }
        down(0, at(0.0).first, at(0.0).second)
        val seen = arrayListOf(held())
        for (deg in 0..360 step 5) {
            at(deg.toDouble()).let { (x, y) -> move(0, x, y) }
            if (held() != seen.last()) seen += held()
        }
        assertEquals("all eight, and nothing between them", RING.toList() + RING[0], seen)
        val fire = part(Kind.FIRE).box
        val (five, zero) = fireBoxes(fire)
        down(1, five.cx, five.cy)
        assertEquals(bit(2) or bit(5), held())
        move(1, fire.cx, fire.cy)
        assertEquals(bit(2) or bit(5) or bit(0), held())
        move(1, zero.cx, zero.cy)
        assertEquals(bit(2) or bit(0), held())
        up(1)
        move(0, b.cx, b.cy)
        assertEquals("the middle", 0, held())
        up(0)
    }

    @Test fun theClearKey() {
        assumeTrue(touch)
        val b = part(Kind.CLEAR).box
        down(0, b.cx, b.cy)
        assertTrue(state().clear)
        SystemClock.sleep(200)
        up(0)
        waitFor("CLEAR let go") { !state().clear }
        waitFor("a picture after it") { lit() > 200 }
    }

    /** How many of the picture's pixels are white. */
    private fun lit() = Native.screenshot()?.count { it == -1 } ?: 0

    @Test fun aKeyboard() {
        fun key(action: Int, code: Int) = inst.sendKeySync(KeyEvent(action, code))
        for ((code, want) in listOf(KeyEvent.KEYCODE_DPAD_LEFT to (0 to 4), KeyEvent.KEYCODE_Q to (0 to 1), KeyEvent.KEYCODE_C to (0 to 9),
            KeyEvent.KEYCODE_ALT_LEFT to (0 to 0), KeyEvent.KEYCODE_ENTER to (0 to 5), KeyEvent.KEYCODE_NUMPAD_7 to (1 to 1),
            KeyEvent.KEYCODE_NUMPAD_3 to (1 to 9), KeyEvent.KEYCODE_NUMPAD_0 to (1 to 0))) {
            key(KeyEvent.ACTION_DOWN, code)
            waitFor("$want") { held(want.first) == bit(want.second) && held(1 - want.first) == 0 }
            key(KeyEvent.ACTION_UP, code)
            waitFor("nothing held") { held(want.first) == 0 }
        }
    }

    @Test fun thePictureAndItsPace() {
        val from = Native.frameCount()
        val t = SystemClock.elapsedRealtimeNanos()
        SystemClock.sleep(5000)
        val hz = (Native.frameCount() - from) * 1e9 / (SystemClock.elapsedRealtimeNanos() - t)
        assertTrue("$hz frames a second", hz in 59.0..61.0)
        assertEquals(Machine.WIDTH * Machine.HEIGHT, Native.screenshot()!!.size)
        assertTrue("CONFIG is on the screen", lit() > 200)
    }

    @Test fun theLayoutIsKeptForEachCartridge() {
        inst.runOnMainSync {
            Touch.keep(0x1234, Touch(1, true))
            assertEquals(Touch(1, true), Touch.of(0x1234))
            assertEquals(Touch(), Touch.of(0x4321))
            Native.setStr("touch_%08x".format(0x1234), "")
            assertEquals(Touch(), Touch.of(0x1234))
        }
    }

    @Test fun leavingLetsGo() {
        assumeTrue(touch)
        down(0, at(2).cx, at(2).cy)
        assertEquals(bit(2), held())
        scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
        waitFor("the 2 let go") { held() == 0 }
        assertTrue("the machine goes on", Native.isRunning())
        scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        fingers.clear()
    }
}
