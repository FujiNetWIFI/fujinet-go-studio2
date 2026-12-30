package online.fujinet.go.studio2

import android.view.KeyEvent
import online.fujinet.go.studio2.core.Machine
import online.fujinet.go.studio2.ui.Box
import online.fujinet.go.studio2.ui.Kind
import online.fujinet.go.studio2.ui.Layout
import online.fujinet.go.studio2.ui.LayoutOptions
import online.fujinet.go.studio2.ui.RING
import online.fujinet.go.studio2.ui.Scene
import online.fujinet.go.studio2.ui.fireBits
import online.fujinet.go.studio2.ui.fireBoxes
import online.fujinet.go.studio2.ui.keyBeside
import online.fujinet.go.studio2.ui.keyBits
import online.fujinet.go.studio2.ui.keyBox
import online.fujinet.go.studio2.ui.keyCell
import online.fujinet.go.studio2.ui.stickBits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutTest {
    private data class Device(val name: String, val w: Float, val h: Float, val dp: Float)
    private val devices = listOf(
        Device("phone", 1080f, 2140f, 2.625f), Device("phone on its side", 2300f, 1080f, 2.625f),
        Device("small phone", 720f, 1180f, 2f), Device("small phone on its side", 1280f, 670f, 2f),
        Device("cover screen", 1056f, 900f, 2.6f), Device("tablet", 1600f, 2400f, 2f),
        Device("tablet on its side", 2560f, 1500f, 2f), Device("split screen", 1080f, 1000f, 2.625f),
    )
    private fun roomy(d: Device) = Layout.roomy(d.w, d.h, d.dp)
    private fun all(test: (String, Device, LayoutOptions, Scene) -> Unit) {
        for (d in devices) for (pads in 0..2) for (stick in listOf(false, true))
            for (tv in listOf(true, false)) for (border in listOf(true, false)) for (swap in listOf(true, false)) {
                val o = LayoutOptions(true, pads, stick, Machine.ratio(tv, border), swap)
                test("${d.name} $o", d, o, Layout.compute(d.w, d.h, d.dp, o))
            }
    }
    private fun Box.inside(o: Box) = x >= o.x - 1 && y >= o.y - 1 && right <= o.right + 1 && bottom <= o.bottom + 1
    private fun Box.meets(o: Box) = x < o.right - 1 && o.x < right - 1 && y < o.bottom - 1 && o.y < bottom - 1

    @Test fun everythingIsOnTheScreenAndApart() = all { name, d, _, s ->
        val screen = Box(0f, 0f, d.w, d.h)
        assertTrue(name, s.picture.inside(screen) && s.picture.w > 0)
        val menu = Box(d.w - 44 * d.dp, 0f, 44 * d.dp, 44 * d.dp)
        for (b in s.bodies) assertTrue("$name $b", b.box.inside(screen) && !b.box.meets(s.picture))
        for (p in s.parts) {
            assertTrue("$name $p", p.box.inside(screen) && p.box.w > 0 && p.box.h > 0 && p.box.inside(p.reach))
            assertTrue("$name $p on the picture", !p.reach.meets(s.picture))
            if (d.w > d.h) assertTrue("$name $p under the menu button", !p.reach.meets(menu))
        }
        for ((i, a) in s.parts.withIndex()) for (b in s.parts.drop(i + 1)) assertTrue("$name $a $b", !a.reach.meets(b.reach))
    }

    @Test fun everyControlIsThereAndAnswers() = all { name, d, o, s ->
        val pads = if (o.pads != Layout.BOTH) listOf(o.pads) else if (o.stick && !roomy(d)) listOf(0) else listOf(0, 1)
        for (kind in if (o.stick) listOf(Kind.STICK, Kind.FIRE) else listOf(Kind.KEYS))
            assertEquals(name, pads, s.parts.filter { it.kind == kind }.map { it.pad }.sorted())
        for (kind in listOf(Kind.CLEAR, Kind.PADS, Kind.MODE)) assertEquals("$name $kind", 1, s.parts.count { it.kind == kind })
        assertEquals(name, pads.size * (if (o.stick) 2 else 1) + 3, s.parts.size)
        s.parts.forEachIndexed { i, p -> assertEquals("$name ${p.label}", i, s.hit(p.box.cx, p.box.cy)) }
    }

    @Test fun fingersFit() = all { name, d, _, s ->
        for (p in s.parts) when (p.kind) {
            Kind.KEYS -> keyCell(p.box, 5).let { assertTrue("$name $p $it", it.w >= 40 * d.dp && it.h >= 36 * d.dp) }
            Kind.STICK -> assertTrue("$name $p", p.box.w >= 90 * d.dp)
            Kind.FIRE -> assertTrue("$name $p", p.box.h >= 38 * d.dp)
            else -> assertTrue("$name $p", p.reach.w >= 40 * d.dp && p.reach.h >= 34 * d.dp)
        }
    }

    @Test fun thePictureIsNotTiny() = all { name, d, _, s -> assertTrue("$name ${s.picture}", s.picture.h >= 80 * d.dp && s.picture.w >= 100 * d.dp) }

    @Test fun theKeypadsAreLevel() = all { name, d, _, s ->
        val keys = s.parts.filter { it.kind == Kind.KEYS }
        if (keys.size == 2) assertTrue("$name $keys", kotlin.math.abs(keys[0].box.y - keys[1].box.y) < d.dp)
    }

    @Test fun withoutControlsThePictureHasItAll() {
        val s = Layout.compute(1920f, 1080f, 2f, LayoutOptions(controls = false))
        assertEquals(Box(0f, 0f, 1920f, 1080f), s.picture)
        assertTrue(s.parts.isEmpty())
    }

    private val pad = Box(100f, 50f, 300f, 400f)

    @Test fun everyKeyIsItsOwn() {
        for (k in 0..9) {
            val b = keyBox(pad, k)
            for ((x, y) in listOf(b.cx to b.cy, b.x + 1 to b.y + 1, b.right - 1 to b.bottom - 1))
                assertEquals("$k", 1 shl k, keyBits(x, y, pad))
        }
        // beside the 0, and off every edge
        assertEquals(1, keyBits(110f, 440f, pad))
        assertEquals(1, keyBits(390f, 440f, pad))
        assertEquals(1 shl 1, keyBits(0f, 0f, pad))
        assertEquals(1 shl 9, keyBits(900f, 300f, pad))
        assertEquals(1, keyBits(250f, 900f, pad))
    }

    @Test fun slidingOverTheKeysNeverLetsGo() {
        var held = 0
        val seen = ArrayList<Int>()
        fun to(x: Float, y: Float) { held = keyBits(x, y, pad, held); assertEquals(1, Integer.bitCount(held)); if (seen.lastOrNull() != held) seen += held }
        for (x in 110..390) to(x.toFloat(), 100f)
        for (y in 100..440) to(390f, y.toFloat())
        assertEquals(listOf(1, 2, 3, 6, 9, 0).map { 1 shl it }, seen)
    }

    @Test fun aThumbOnALineDoesNotFlicker() {
        var held = keyBits(198f, 100f, pad)
        for (i in 0..50) { held = keyBits(200f + if (i % 2 == 0) 5 else -5, 100f, pad, held); assertEquals(1 shl 1, held) }
        for (i in 0..50) { held = keyBits(150f, 150f + if (i % 2 == 0) 5 else -5, pad, held); assertEquals(1 shl 1, held) }
    }

    @Test fun theStickHasEightWays() {
        fun key(n: Int) = 1 shl n
        assertEquals(0, stickBits(5f, 5f, 100f))
        assertEquals(key(2), stickBits(10f, -90f, 100f))
        assertEquals(key(3), stickBits(70f, -70f, 100f))
        assertEquals(key(6), stickBits(400f, 20f, 100f))
        assertEquals(key(9), stickBits(60f, 70f, 100f))
        assertEquals(key(8), stickBits(0f, 50f, 100f))
        assertEquals(key(7), stickBits(-70f, 70f, 100f))
        assertEquals(key(4), stickBits(-50f, 0f, 100f))
        assertEquals(key(1), stickBits(-70f, -60f, 100f))
    }

    @Test fun slidingRoundTheStickGoesThroughAllEightAndNeverLetsGo() {
        var held = 0
        val seen = ArrayList<Int>()
        for (deg in 0..360) {
            val a = Math.toRadians(deg.toDouble())
            held = stickBits((Math.sin(a) * 70).toFloat(), (-Math.cos(a) * 70).toFloat(), 100f, held)
            if (seen.lastOrNull() != held) seen += held
        }
        assertEquals(RING.toList() + RING[0], seen)
    }

    @Test fun oneThumbHoldsTheFiveAndTheZero() {
        val b = Box(100f, 50f, 225f, 100f)
        val (five, zero) = fireBoxes(b)
        assertEquals(1 shl 5, fireBits(five.cx, b))
        assertEquals(1, fireBits(zero.cx, b))
        var held = 0
        val seen = ArrayList<Int>()
        for (x in 0..400) { held = fireBits(x.toFloat(), b, held); if (seen.lastOrNull() != held) seen += held }
        assertEquals(listOf(1 shl 5, 1 shl 5 or 1, 1), seen)
    }

    @Test fun aRemoteReachesEveryKey() {
        val seen = hashSetOf(0 to 1)
        val left = ArrayDeque(seen)
        while (left.isNotEmpty()) {
            val (pad, key) = left.removeFirst()
            for (code in KeyEvent.KEYCODE_DPAD_UP..KeyEvent.KEYCODE_DPAD_RIGHT) keyBeside(pad, key, code).let { if (seen.add(it)) left += it }
        }
        assertEquals(20, seen.size)
        assertEquals(1 to 2, keyBeside(0, 0, KeyEvent.KEYCODE_DPAD_DOWN))
        assertEquals(0 to 0, keyBeside(1, 3, KeyEvent.KEYCODE_DPAD_UP))
        assertEquals(0 to 3, keyBeside(0, 3, KeyEvent.KEYCODE_DPAD_RIGHT))
        assertEquals(1 to 0, keyBeside(1, 0, KeyEvent.KEYCODE_DPAD_LEFT))
    }
}
