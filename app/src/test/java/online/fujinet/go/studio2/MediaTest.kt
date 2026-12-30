package online.fujinet.go.studio2

import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class MediaTest {
    @get:Rule val tmp = TemporaryFolder()
    private val problem = { b: ByteArray -> if (b.size <= Media.MAX_CART) null else "too big" }
    private fun raw(fill: Int, size: Int = 1024) = ByteArray(size) { fill.toByte() }
    private fun st2(fill: Int) = raw(fill).also { "RCA2".toByteArray().copyInto(it) }
    private fun file(name: String, bytes: ByteArray) = File(tmp.root, name).apply { writeBytes(bytes) }
    private fun zip(vararg files: Pair<String, ByteArray>): File = tmp.newFile("Game (World).zip").also { f ->
        ZipOutputStream(f.outputStream()).use { z -> for ((n, b) in files) { z.putNextEntry(ZipEntry(n)); z.write(b) } }
    }

    @Test fun aPlainFile() {
        for ((given, want) in listOf("game.ST2" to "game.st2", "small.bin" to "small.bin", "one.rom" to "one.rom")) {
            val c = Media.cartIn(file(given, raw(1)), problem)
            assertEquals(want, c.name)
            assertArrayEquals(raw(1), c.image)
        }
        assertEquals("a file with no such name.st2", Media.cartIn(file("a file with no such name", st2(1)), problem).name)
    }

    @Test fun theCartridgeInAZip() {
        val c = Media.cartIn(zip("readme.txt" to raw(9, 300), "a/game.st2" to st2(2)), problem)
        assertEquals("Game (World).st2", c.name)
        assertArrayEquals(st2(2), c.image)
    }

    @Test fun oneByItsHeaderInAZip() = assertArrayEquals(st2(4), Media.cartIn(zip("notes.txt" to raw(5, 300), "odd" to st2(4)), problem).image)

    @Test fun keptUnderASafeName() {
        val kept = Media.keepCart(file("game.st2", st2(3)), tmp.newFolder("carts"), problem)
        assertEquals("game.st2", kept.name)
        assertArrayEquals(st2(3), kept.readBytes())
    }

    @Test fun aPlainImageGetsAHeaderForFujiNet() {
        val folder = tmp.newFolder("sd")
        val made = Media.keepOnSd(file("small.bin", raw(7, 300)), folder, problem)
        assertEquals("small.st2", made.name)
        val b = made.readBytes()
        assertEquals(3 * 256, b.size)
        assertEquals(listOf(3, 4, 5, 0), listOf(b[4], b[64], b[65], b[66]).map { it.toInt() })
        assertArrayEquals(raw(7, 300), b.copyOfRange(256, 556))
        assertArrayEquals(st2(3), Media.keepOnSd(file("game.st2", st2(3)), folder, problem).readBytes())
    }

    @Test fun whatIsNotOne() {
        assertThrows(IllegalStateException::class.java) { Media.cartIn(zip("tiny.st2" to raw(1, 4), "readme.txt" to raw(1)), problem) }
        for ((name, size) in listOf("huge.st2" to Media.MAX_CART + 1, "empty.st2" to 0, "letter.txt" to 500))
            assertThrows(IllegalStateException::class.java) { Media.cartIn(file(name, raw(1, size)), problem) }
        assertThrows(IllegalStateException::class.java) { Media.cartIn(file("bad.st2", raw(1))) { "no" } }
    }

    @Test fun namesAreSafe() {
        assertEquals("passwd", Media.safeName("../../etc/passwd"))
        assertEquals("a_b", Media.safeName("a:b"))
        assertEquals("file", Media.safeName(".."))
    }
}
