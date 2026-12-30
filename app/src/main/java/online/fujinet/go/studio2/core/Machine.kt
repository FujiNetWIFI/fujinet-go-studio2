package online.fujinet.go.studio2.core

/** studio2session.h's numbers. */
object Machine {
    const val WIDTH = 100
    const val HEIGHT = 246
    /** What of it is shown without the border: display.cpp's kActive. */
    const val ACTIVE_WIDTH = 72
    const val ACTIVE_HEIGHT = 136

    const val PADS = 2                                  // keypad A and keypad B
    const val KEYS = 10                                 // 0 to 9, each its own number

    // the targets that keys and gamepad buttons are given to
    const val CLEAR = 20
    const val RESET_CONFIG = 21
    const val DEBUG_TARGET = 22                         // the desktop's debugger
    const val TARGETS = 23
    fun target(pad: Int, key: Int) = pad * KEYS + key

    /** The picture's width over its height: as a television shows it, or with square pixels. */
    fun ratio(tv: Boolean, border: Boolean): Float {
        val pixel = if (tv) 4f / 3f * HEIGHT / WIDTH else 1f
        return pixel * if (border) WIDTH / HEIGHT.toFloat() else ACTIVE_WIDTH / ACTIVE_HEIGHT.toFloat()
    }
}

/** What the running cartridge is. */
enum class Kind { CONFIG, GAME, APP }

/** What [Native.controls] fills in. */
class Controls {
    val v = IntArray(9)
    fun look() = apply { Native.controls(v) }

    /** The keys held on a keypad, a bit for each. */
    fun pad(pad: Int) = v[pad]
    val clear get() = v[2] != 0
    val padGeneration get() = v[3]
    val running get() = v[4] != 0
    /** The running image's, however it was booted; 0 for CONFIG. */
    val crc get() = v[5]
    /** 1 up, 0 down, -1 not running. */
    val link get() = v[6]
    val kind get() = Kind.entries[v[7]]
    val needsBios get() = v[8] != 0
}
