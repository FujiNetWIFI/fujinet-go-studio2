package online.fujinet.go.studio2.ui

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.min

/** The keypads and the CLEAR key, drawn as the desktop app's Controllers window
 *  has them, from photographs of the console. */
class ControllerArt {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }

    private fun c(rgb: Int) = 0xFF000000.toInt() or rgb
    private fun solid(rgb: Int): Paint { fill.shader = null; fill.color = c(rgb); return fill }
    private fun stroke(rgb: Int, w: Float): Paint { line.color = c(rgb); line.strokeWidth = w; return line }
    private fun Canvas.round(b: Box, r: Float, p: Paint) = drawRoundRect(b.x, b.y, b.right, b.bottom, r, r, p)

    // A scene's parts are few and stay put: what they are drawn with is made once.
    private val shaders = HashMap<Any, Shader>()
    fun forget() = shaders.clear()
    private fun shaded(b: Box, top: Int, bottom: Int): Paint {
        fill.color = Color.BLACK
        fill.shader = shaders.getOrPut(b to top) { LinearGradient(0f, b.y, 0f, b.bottom, c(top), c(bottom), Shader.TileMode.CLAMP) }
        return fill
    }

    private fun Canvas.label(s: String, b: Box, size: Float, rgb: Int) {
        text.color = c(rgb)
        text.textSize = 100f
        text.textSize = min(size, 100f * b.w / text.measureText(s))
        drawText(s, b.cx, b.cy + text.textSize * 0.36f, text)
    }

    fun body(canvas: Canvas, b: Body, dp: Float) = with(canvas) {
        val x = b.box
        when (b.art) {
            Art.CASE -> {
                round(x, 8 * dp, shaded(x, 0xD2C099, 0xBCA97F))
                round(x.inset(dp / 2), 8 * dp, stroke(0xA8946A, dp))
            }
            Art.WELL -> {
                round(x, 9 * dp, solid(0x1C1A16))
                val plate = x.inset(3.5f * dp)
                round(plate, 6 * dp, solid(0xC0C1BB))
                var y = plate.y + 4 * dp                    // brushed, along the console
                while (y < plate.bottom - 3 * dp) {
                    drawLine(plate.x + 3 * dp, y, plate.right - 3 * dp, y, stroke(0xB6B7B1, dp / 2))
                    y += 2.5f * dp
                }
                if (b.pad >= 0) {                           // beside the 0, where there is no key
                    val s = min(plate.w * 0.16f, 34 * dp)
                    label("AB"[b.pad].toString(), Box(plate.x + 8 * dp, plate.bottom - s - 6 * dp, s, s), s, INK)
                }
            }
            Art.GOLD -> {
                round(x, 4 * dp, solid(0xC4B58C))
                var at = x.x + 6 * dp
                while (at < x.right - 5 * dp) {
                    drawLine(at, x.y + 4 * dp, at, x.bottom - 4 * dp, stroke(0xB3AC7C, dp))
                    at += 4 * dp
                }
                val h = min(x.h * 0.5f, 26 * dp)
                val w = min(x.w * 0.55f, 210 * dp)
                val plate = Box(x.cx - w / 2, x.cy - h / 2, w, h)
                round(plate, 2 * dp, solid(0xCDCEC1))
                round(plate, 2 * dp, stroke(0x8D8A72, dp))
                text.letterSpacing = 0.12f
                label("STUDIO II", plate.inset(5 * dp), h * 0.55f, INK)
                text.letterSpacing = 0f
            }
        }
    }

    private val arrow = Path().apply { moveTo(0f, -1f); lineTo(0.9f, 0.6f); lineTo(-0.9f, 0.6f); close() }
    private fun Canvas.arrow(x: Float, y: Float, size: Float, turn: Float, rgb: Int) {
        val n = save()
        translate(x, y); rotate(turn); scale(size, size)
        drawPath(arrow, solid(rgb))
        restoreToCount(n)
    }

    /** All ten; [held] is the keypad's mask. */
    fun keys(canvas: Canvas, b: Box, held: Int, dp: Float) { for (k in 0..9) key(canvas, keyBox(b, k), k, held shr k and 1 != 0, dp) }

    fun key(canvas: Canvas, b: Box, key: Int, lit: Boolean, dp: Float) = with(canvas) {
        val r = min(b.w, b.h) * 0.12f
        val deep = min(4 * dp, b.h * 0.08f)
        val top = b.copy(y = b.y + if (lit) deep * 0.6f else 0f, h = b.h - deep)
        round(b.below(deep), r, solid(if (lit) HELD_DARK else 0x0D0C0A))
        round(top, r, if (lit) solid(HELD) else shaded(top, 0x35332C, 0x24221D))
        round(top, r, stroke(if (lit) HELD_DARK else 0x4A473E, (if (lit) 2f else 1f) * dp))
        val ink = if (lit) INK else 0xF2F2EC
        label(key.toString(), top, b.h * 0.5f, ink)
        // the four that steer have their triangles, at the edge they point to
        val s = b.h * 0.075f
        when (key) {
            2 -> arrow(top.cx, top.y + s * 1.7f, s, 0f, ink)
            6 -> arrow(top.right - s * 1.9f, top.cy, s, 90f, ink)
            8 -> arrow(top.cx, top.bottom - s * 1.7f, s, 180f, ink)
            4 -> arrow(top.x + s * 1.9f, top.cy, s, 270f, ink)
        }
    }

    /** The keys round the 5 as a stick's plate: what they are is written round it. */
    fun stick(canvas: Canvas, b: Box, held: Int, dp: Float) = with(canvas) {
        val r = b.w / 2
        val way = RING.indexOfFirst { held and it != 0 }
        drawCircle(b.cx, b.cy, r - dp, solid(0x1C1A16))
        drawCircle(b.cx, b.cy, r - dp, stroke(if (way >= 0) HELD else 0x4A473E, (if (way >= 0) 3f else 1.5f) * dp))
        RING.forEachIndexed { i, mask ->
            val lit = held and mask != 0
            val a = Math.toRadians(i * 45.0)
            val x = b.cx + (Math.sin(a) * r * 0.74f).toFloat()
            val y = b.cy - (Math.cos(a) * r * 0.74f).toFloat()
            if (lit) drawCircle(x, y, r * 0.2f, solid(HELD))
            val s = r * 0.25f
            label(Integer.numberOfTrailingZeros(mask).toString(), Box(x - s, y - s, 2 * s, 2 * s), s, if (lit) INK else if (i % 2 == 0) 0xF2F2EC else 0x9A968A)
        }
        // the knob leans the way it is pushed
        val a = Math.toRadians(way * 45.0)
        val lean = if (way >= 0) r * 0.13f else 0f
        val x = b.cx + (Math.sin(a) * lean).toFloat()
        val y = b.cy - (Math.cos(a) * lean).toFloat()
        drawCircle(x, y + 3 * dp, r * 0.38f, solid(0x0D0C0A))
        drawCircle(x, y, r * 0.38f, solid(0x3A372F))
        drawCircle(x, y, r * 0.38f, stroke(0x5C584C, 1.5f * dp))
        drawCircle(x, y, r * 0.2f, stroke(0x4A473E, 1.5f * dp))
    }

    fun fire(canvas: Canvas, b: Box, held: Int, dp: Float) {
        val (five, zero) = fireBoxes(b)
        key(canvas, five, 5, held shr 5 and 1 != 0, dp)
        key(canvas, zero, 0, held and 1 != 0, dp)
    }

    /** CLEAR, with its lamp, or one of the app's own two. */
    fun cap(canvas: Canvas, p: Part, lit: Boolean, dp: Float) = with(canvas) {
        val clear = p.kind == Kind.CLEAR
        val b = p.box.copy(y = p.box.y + if (lit) 1.5f * dp else 0f, h = p.box.h - 3 * dp)
        round(p.box.below(3 * dp), 4 * dp, solid(0x6E6648))
        if (clear) round(b, 4 * dp, solid(if (lit) 0x000000 else 0x1C1A16)) else round(b, 4 * dp, solid(if (lit) HELD_DARK else 0xCDCEC1))
        round(b, 4 * dp, stroke(if (clear) 0x3A372F else 0x8D8A72, dp))
        val led = if (clear) min(b.h * 0.13f, 5 * dp) else 0f
        if (clear) drawCircle(b.x + led * 2.4f, b.cy, led, solid(if (lit) 0xE8372E else 0x8E1E1A))
        label(p.label, b.after(led * 3.6f).inset(5 * dp), min(b.h * 0.42f, 15 * dp), if (clear) 0xF2F2EC else INK)
    }

    /** Where a remote's arrows are. */
    fun chosen(canvas: Canvas, b: Box, dp: Float) = canvas.round(b.inset(-3 * dp), 6 * dp, stroke(0xE8372E, 3 * dp))

    /** The key or button a control has, over it. */
    fun tag(canvas: Canvas, x: Float, y: Float, s: String, dp: Float, widest: Float) {
        text.textSize = 10 * dp
        val w = min(text.measureText(s) + 8 * dp, widest)
        fill.shader = null
        fill.color = 0xD0000000.toInt()
        val b = Box(x - w / 2, y - 7.5f * dp, w, 15 * dp)
        canvas.round(b, 5 * dp, fill)
        canvas.label(s, Box(b.x + 3 * dp, b.y, b.w - 6 * dp, b.h), 10 * dp, 0xFFFFFF)
    }

    private companion object {
        const val INK = 0x1A1814
        const val HELD = 0xC8B58C
        const val HELD_DARK = 0x7A6652
    }
}
