package online.fujinet.go.studio2.ui

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/*
 * Where the picture and the touch controls go, for any screen: plain numbers in,
 * plain numbers out, in pixels. The controls are the console's own: its two
 * keypads, A and B, and its CLEAR key. Held on its side, a phone has a keypad at
 * each edge. Most games steer with 2 4 6 8 and the corners round the 5, so a
 * keypad can be a stick instead, with the 5 and the 0 as buttons beside it.
 */

data class Box(val x: Float, val y: Float, val w: Float, val h: Float) {
    val right get() = x + w
    val bottom get() = y + h
    val cx get() = x + w / 2
    val cy get() = y + h / 2
    fun contains(px: Float, py: Float) = px >= x && px < right && py >= y && py < bottom
    fun inset(d: Float) = Box(x + d, y + d, w - 2 * d, h - 2 * d)
    fun top(height: Float) = copy(h = height)
    fun below(height: Float) = Box(x, y + height, w, h - height)
    fun left(width: Float) = copy(w = width)
    fun after(width: Float) = Box(x + width, y, w - width, h)
}

enum class Art { CASE, WELL, GOLD }
/** [pad] is a well's letter. */
data class Body(val art: Art, val box: Box, val pad: Int = -1)

enum class Kind { KEYS, STICK, FIRE, CLEAR, PADS, MODE }

/** Something to touch: drawn in [box], and hit within [reach]. */
data class Part(
    val kind: Kind,
    val box: Box,
    val reach: Box,
    val pad: Int = 0,
    val label: String = "",
)

data class Scene(val picture: Box, val bodies: List<Body> = emptyList(), val parts: List<Part> = emptyList()) {
    /** The part under a finger. Where reaches overlap the nearest wins. */
    fun hit(x: Float, y: Float): Int {
        var best = -1
        var bestD = Float.MAX_VALUE
        parts.forEachIndexed { i, p ->
            if (p.reach.contains(x, y)) {
                val dx = max(0f, max(p.box.x - x, x - p.box.right))
                val dy = max(0f, max(p.box.y - y, y - p.box.bottom))
                val d = hypot(dx, dy)
                if (d < bestD) { bestD = d; best = i }
            }
        }
        return best
    }
}

// ---- a keypad: 1 to 9 in three rows, and 0 below the 8 ----

/** A key's cell in the keypad's box. */
fun keyCell(b: Box, key: Int): Box {
    val col = if (key == 0) 1 else (key - 1) % 3
    val row = if (key == 0) 3 else (key - 1) / 3
    return Box(b.x + col * b.w / 3, b.y + row * b.h / 4, b.w / 3, b.h / 4)
}

/** The key itself, a little wider than high as on the console. */
fun keyBox(b: Box, key: Int): Box = keyCell(b, key).let {
    val gap = min(it.w, it.h) * 0.09f
    val w = min(it.w - 2 * gap, (it.h - 2 * gap) * 1.35f)
    Box(it.cx - w / 2, it.y + gap, w, it.h - 2 * gap)
}

/** The mask of the key under a finger, which has the whole of its cell; beside
 *  the 0 there is nothing else, so its whole row is its own. The key that is
 *  [held] gives way a little late, so a thumb resting on a line does not flicker. */
fun keyBits(x: Float, y: Float, b: Box, held: Int = 0): Int {
    val col = (x - b.x) / (b.w / 3)
    val row = (y - b.y) / (b.h / 4)
    if (held != 0) {
        val key = Integer.numberOfTrailingZeros(held)
        val c = keyCell(b, key)
        val far = if (key == 0) 0f else abs(x - c.cx) / c.w
        if (far < LATE && abs(y - c.cy) / c.h < LATE) return held
    }
    val r = floor(row).toInt().coerceIn(0, 3)
    return 1 shl if (r == 3) 0 else r * 3 + floor(col).toInt().coerceIn(0, 2) + 1
}
private const val LATE = 0.58f

// ---- the stick ----

/** The keys round the 5, clockwise from straight up, as masks. */
val RING = intArrayOf(2, 3, 6, 9, 8, 7, 4, 1).map { 1 shl it }.toIntArray()

/** The key a stick pushed to ([dx], [dy]) from its centre presses: eight
 *  45-degree sectors, nothing within a fifth of the reach. The sector that is
 *  [held] gives way a little late, as the keys do. */
fun stickBits(dx: Float, dy: Float, radius: Float, held: Int = 0): Int {
    if (hypot(dx, dy) < radius * if (held != 0) 0.16f else 0.2f) return 0
    val clockwise = Math.toDegrees(atan2(dx.toDouble(), -dy.toDouble()))
    val was = RING.indexOf(held)
    if (was >= 0 && abs(Math.IEEEremainder(clockwise - was * 45, 360.0)) < 27) return held
    return RING[Math.floorMod(Math.round(clockwise / 45).toInt(), 8)]
}

/** The 5 and the 0 beside a stick: two squares, a quarter of one apart. */
fun fireBoxes(b: Box): Pair<Box, Box> = Box(b.x, b.y, b.h, b.h) to Box(b.right - b.h, b.y, b.h, b.h)

/** What a finger at [x] holds of the two: one, or both where they meet, so that
 *  a thumb laid across holds the two and one rolled sideways changes between
 *  them. */
fun fireBits(x: Float, b: Box, held: Int = 0): Int {
    val five = 1 shl 5
    val zero = 1
    val off = (x - b.cx) / b.h                          // in buttons
    val edge = 0.27f + when (held) { 0 -> 0f; five or zero -> 0.05f; else -> -0.05f }
    return when { off < -edge -> five; off > edge -> zero; else -> five or zero }
}

data class LayoutOptions(
    val controls: Boolean = true,
    /** 0 for A, 1 for B, 2 for both; two sticks only where there is room. */
    val pads: Int = Layout.BOTH,
    val stick: Boolean = false,
    /** The picture's width over its height. */
    val ratio: Float = 4f / 3f,
    val swapSides: Boolean = false,                     // the stick, or a lone keypad, at the other side
)

object Layout {
    private const val TABLET_DP = 600
    const val BOTH = 2

    /** The largest box in [area] with [ratio]. */
    fun fit(area: Box, ratio: Float): Box {
        val w = min(area.w, area.h * ratio)
        val h = w / ratio
        return Box(area.x + (area.w - w) / 2, area.y + (area.h - h) / 2, w, h)
    }

    /** Two sticks fit side by side. */
    fun roomy(w: Float, h: Float, dp: Float) = min(w, h) >= TABLET_DP * dp

    /** The keypads that [o] puts on a screen of this size. */
    fun shown(o: LayoutOptions, roomy: Boolean) = when {
        o.pads != BOTH -> listOf(o.pads)
        o.stick && !roomy -> listOf(0)
        else -> listOf(0, 1)
    }

    fun compute(w: Float, h: Float, dp: Float, o: LayoutOptions): Scene {
        val all = Box(0f, 0f, w, h)
        if (!o.controls) return Scene(all)
        return Builder(dp, o, roomy(w, h, dp)).run {
            // a screen that is nearly square, such as a fold's cover, has no room at its sides
            if (h >= w || (w < h * 1.3f && w < TABLET_DP * dp)) portrait(all) else landscape(all)
        }
    }

    /** Both keypads, one over the other, for a remote. */
    fun alone(area: Box, dp: Float): Scene = Builder(dp, LayoutOptions(), true).run {
        bodies += Body(Art.CASE, area)
        val room = area.inset(6 * dp)
        val high = (room.h - 6 * dp) / 2
        keypad(room.top(high), 0)
        keypad(room.below(high + 6 * dp), 1)
        Scene(area, bodies, parts)
    }

    private class Builder(val dp: Float, val o: LayoutOptions, val tablet: Boolean) {
        val bodies = ArrayList<Body>()
        val parts = ArrayList<Part>()
        val shown = shown(o, tablet)
        val both = shown.size == 2

        fun portrait(all: Box): Scene {
            // the controls want this much, and a low window gives the picture the rest
            val want = if (o.stick) 300 * dp else 330 * dp
            val picture = Box(0f, 0f, all.w, min(all.w / o.ratio, max(110 * dp, all.h - want)))
            val case = all.below(picture.h + 2 * dp)
            bodies += Body(Art.CASE, case)
            val rest = case.inset(6 * dp)
            val row = min(50 * dp, rest.h * 0.16f)
            strip(rest.top(row), listOf(Kind.PADS, Kind.MODE, Kind.CLEAR))
            val room = rest.below(row + 6 * dp)
            val high = min(room.h, if (o.stick) if (both) room.w * 0.36f else max(room.w * 0.62f, 260 * dp)
                else min(room.w * if (both) 0.72f else 1.1f, if (tablet) 480 * dp else 420 * dp))
            // what is left over is the console's gold plate, and the keys stay near the thumbs
            val spare = room.h - high
            val gold = if (spare > 46 * dp) min(spare - 6 * dp, 90 * dp) else 0f
            if (gold > 0) bodies += Body(Art.GOLD, room.top(gold))
            val low = (spare - if (gold > 0) gold + 6 * dp else 0f) / 2
            row(Box(room.x, room.bottom - low - high, room.w, high))
            return Scene(picture, bodies, parts)
        }

        /** The keypads or the sticks, side by side. */
        private fun row(area: Box) {
            val w = if (both) area.w / 2 - 3 * dp else area.w
            shown.forEachIndexed { i, pad ->
                val b = Box(area.x + i * (area.w - w), area.y, w, area.h)
                if (!o.stick) keypad(b, pad) else {
                    bodies += Body(Art.WELL, b, pad)
                    val inner = b.inset(12 * dp)
                    val move = inner.w * 0.54f
                    stick(if (o.swapSides) inner.after(inner.w - move) else inner.left(move), pad)
                    fire(if (o.swapSides) inner.left(inner.w - move) else inner.after(move), pad)
                }
            }
        }

        fun landscape(all: Box): Scene {
            val menu = 44 * dp                              // the menu button, top right
            if (both && o.stick) {
                val low = min(all.h * 0.4f, 320 * dp)
                val upper = all.top(all.h - low - 2 * dp)
                val margin = max((all.w - upper.h * o.ratio) / 2, 170 * dp)
                val left = upper.left(margin).inset(6 * dp)
                val right = upper.after(all.w - margin).below(menu).inset(6 * dp)
                bodies += Body(Art.CASE, all.below(all.h - low))
                row(all.below(all.h - low).inset(6 * dp))
                bodies += Body(Art.CASE, left.top(62 * dp))
                bodies += Body(Art.CASE, right.top(62 * dp))
                strip(left.top(62 * dp).inset(6 * dp), listOf(Kind.PADS, Kind.MODE))
                strip(right.top(62 * dp).inset(6 * dp), listOf(Kind.CLEAR))
                return Scene(fit(Box(margin, 0f, all.w - 2 * margin, upper.h), o.ratio), bodies, parts)
            }
            val wide = max(min(all.w * 0.215f, (if (tablet) 260 else 200) * dp), 152 * dp)
            if (!both && !o.stick) return lone(all, wide * 1.12f, menu)
            val margin = max((all.w - all.h * o.ratio) / 2, wide)
            val picture = fit(Box(margin, 0f, all.w - 2 * margin, all.h), o.ratio)
            val left = Box(all.x, all.y, margin - 2 * dp, all.h)
            val right = Box(all.w - margin + 2 * dp, all.y + menu, margin - 2 * dp, all.h - menu)
            bodies += Body(Art.CASE, left)
            bodies += Body(Art.CASE, right)
            val row = min(46 * dp, all.h * 0.13f)
            strip(left.inset(5 * dp).top(row), listOf(Kind.PADS, Kind.MODE))
            strip(right.inset(5 * dp).top(row), listOf(Kind.CLEAR))
            // both end at the same height, so that the keys are level
            val high = min(right.h - 10 * dp - row - 5 * dp, margin * if (o.stick) 1.2f else 1.5f)
            for ((side, first) in listOf(left to true, right to false)) {
                val b = side.inset(5 * dp).let { Box(it.x, it.bottom - high, it.w, high) }
                if (!o.stick) keypad(b, if (first != o.swapSides) 0 else 1) else {
                    bodies += Body(Art.WELL, b, if (first) shown[0] else -1)
                    if (first != o.swapSides) stick(b.inset(10 * dp), shown[0]) else fire(b.inset(10 * dp), shown[0])
                }
            }
            return Scene(picture, bodies, parts)
        }

        /** One keypad under one thumb, and the other keys in a column under the other. */
        private fun lone(all: Box, wide: Float, menu: Float): Scene {
            val slim = 92 * dp
            val spare = max(0f, all.w - all.h * o.ratio - wide - slim) / 2
            val keys = wide + spare
            val rest = slim + spare
            val left = o.swapSides                          // a right thumb has the keys, as most want
            val pad = if (left) Box(0f, 0f, keys - 2 * dp, all.h) else Box(all.w - keys + 2 * dp, menu, keys - 2 * dp, all.h - menu)
            val side = if (left) Box(all.w - rest + 2 * dp, menu, rest - 2 * dp, all.h - menu) else Box(0f, 0f, rest - 2 * dp, all.h)
            bodies += Body(Art.CASE, pad)
            bodies += Body(Art.CASE, side)
            val inner = pad.inset(5 * dp)
            val high = min(inner.h, keys * 1.45f)
            keypad(Box(inner.x, inner.bottom - high, inner.w, high), shown[0])
            val column = side.inset(5 * dp).let { val h = min(it.h, 240 * dp); Box(it.x, it.bottom - h, it.w, h) }
            val each = column.h / 3
            listOf(Kind.PADS, Kind.MODE, Kind.CLEAR).forEachIndexed { i, kind ->
                button(kind, Box(column.x, column.y + i * each, column.w, each))
            }
            return Scene(fit(Box(if (left) keys else rest, 0f, all.w - keys - rest, all.h), o.ratio), bodies, parts)
        }

        fun keypad(area: Box, pad: Int) {
            bodies += Body(Art.WELL, area, pad)
            val room = area.inset(9 * dp)
            // keys stay near the console's shape: 1.6 by 1.5 a cell
            val h = min(room.h, room.w / 3 / 0.8f * 4)
            val w = min(room.w, h / 4 * 1.7f * 3)
            parts += Part(Kind.KEYS, Box(room.cx - w / 2, room.cy - h / 2, w, h), area, pad)
        }

        private fun stick(area: Box, pad: Int) {
            val r = min(min(area.w, area.h) / 2, 130 * dp)
            parts += Part(Kind.STICK, Box(area.cx - r, area.cy - r, 2 * r, 2 * r), area, pad)
        }

        private fun fire(area: Box, pad: Int) {
            val s = min(min((area.w - 4 * dp) / 2.25f, area.h * 0.7f), 110 * dp)
            parts += Part(Kind.FIRE, Box(area.cx - s * 1.125f, area.cy - s / 2, s * 2.25f, s), area, pad)
        }

        private fun strip(box: Box, wanted: List<Kind>) {
            val each = box.w / wanted.size
            wanted.forEachIndexed { i, kind -> button(kind, Box(box.x + i * each, box.y, each, box.h)) }
        }

        private fun button(kind: Kind, r: Box) {
            parts += Part(kind, r.inset(3 * dp), r, label = when (kind) {
                Kind.PADS -> if (both) "A + B" else if (shown[0] == 0) "A" else "B"
                Kind.MODE -> if (o.stick) "KEYS" else "STICK"
                else -> "CLEAR"
            })
        }
    }
}
