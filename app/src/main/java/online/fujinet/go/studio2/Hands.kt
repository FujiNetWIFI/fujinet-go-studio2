package online.fujinet.go.studio2

import online.fujinet.go.studio2.core.Machine
import online.fujinet.go.studio2.core.Native

/** The two keypads as the screen and a remote hold them: the machine gets the union, so none lets go of another's. Main
 *  thread. */
object Hands {
    enum class From { SCREEN, REMOTE }
    private val held = Array(Machine.PADS) { IntArray(From.entries.size) }
    private val sent = IntArray(Machine.PADS)

    fun hold(from: From, pad: Int, mask: Int) {
        held[pad][from.ordinal] = mask
        val all = held[pad].fold(0) { a, b -> a or b }
        if (all != sent[pad]) { sent[pad] = all; Native.hold(pad, all) }
    }

    fun letGo() {
        for (p in held.indices) { held[p].fill(0); sent[p] = 0 }
        Native.releaseAll()
    }
}
