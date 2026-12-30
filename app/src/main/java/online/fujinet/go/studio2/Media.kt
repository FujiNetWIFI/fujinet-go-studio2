package online.fujinet.go.studio2

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.annotation.WorkerThread
import java.io.File
import java.util.zip.ZipInputStream
import online.fujinet.go.studio2.core.Native

/** Files the user picks: copied in, then used from there. */
object Media {
    private const val MAX = 64L * 1024 * 1024
    const val MAX_CART = 193 * 256                       // an ST2 of 192 blocks and its header
    private const val MIN_CART = 16
    private val EXTENSIONS = listOf("st2", "bin", "rom")

    class Cart(val name: String, val image: ByteArray)

    private fun cartFolder(context: Context) = File(context.filesDir, "studio2/carts").apply { mkdirs() }

    /** Cartridges opened before, newest first. */
    fun carts(context: Context): List<File> =
        cartFolder(context).listFiles()?.filter { it.isFile }?.sortedByDescending { it.lastModified() }.orEmpty()

    fun remove(cart: File) { cart.delete() }

    fun openFile(context: Context, file: File) = play(keepCart(file, cartFolder(context)))

    /** Takes in a BIOS, or plays a cartridge. Either may be in a zip. */
    @WorkerThread
    fun open(context: Context, uri: Uri) = withCopy(context, uri) { copy ->
        val said = importBioses(copy, unknown = false)
        if (said != null) { Session.say(said); Session.restartNow() }
        else play(keepCart(copy, cartFolder(context)))
    }

    /** The BIOS page's: several files, and one that nobody knows is taken too. */
    @WorkerThread
    fun openBios(context: Context, uris: List<Uri>) {
        var got: String? = null
        var not = ""
        for (uri in uris) withCopy(context, uri) { copy ->
            importBioses(copy, unknown = true)?.let { got = it } ?: run { not = "${copy.name} is not a Studio II BIOS" }
        }
        Session.say(got ?: not)
        if (got != null) Session.restartNow()
    }

    /** What was imported, for the user, or null. A zip can hold several, such as
     *  MAME's; from one only those that are known. */
    private fun importBioses(file: File, unknown: Boolean): String? {
        fun one(f: File) = Native.biosImport(f.path).takeIf { it.startsWith("+") }?.drop(1)
        if (!isZip(file)) return if (unknown || Native.isBios(file.path)) one(file) else null
        val part = File(file.parentFile, "bios.part")
        val said = ArrayList<String>()
        for ((_, image) in zipped(file)) {
            part.writeBytes(image)
            if (Native.isBios(part.path)) one(part)?.let(said::add)
        }
        part.delete()
        return if (said.size > 1) "${said.size} BIOS files were imported" else said.firstOrNull()
    }

    /** Where files may be put from outside, for a device without a file picker. */
    fun dropFolder(context: Context): File? = context.getExternalFilesDir(null)

    /** Takes in what is in the drop folder: BIOSes, and cartridges for the list or the SD. */
    @WorkerThread
    fun importLeft(context: Context, toSd: Boolean = false): Boolean {
        val folder = if (toSd) sdFolder(context) else cartFolder(context)
        val files = dropFolder(context)?.listFiles()?.filter { it.isFile }.orEmpty()
        var bios: String? = null
        var carts = 0
        for (file in files) {
            val said = importBioses(file, unknown = false)
            if (said != null) bios = said
            else if (runCatching { if (toSd) keepOnSd(file, folder) else keepCart(file, folder) }.isSuccess) carts++
            else continue
            remove(file)                                // the app has its own copy now
        }
        if (bios != null) { Session.say(bios); Session.restartNow() }
        else if (carts > 0) { Session.say("$carts found: " + if (toSd) "on the SD host, for CONFIG to boot" else "under Cartridges"); Session.changed() }
        return bios != null || carts > 0
    }

    @WorkerThread
    fun play(cart: File) {
        cart.setLastModified(System.currentTimeMillis())
        Session.insertNow(cart.path)
    }

    /** Copies the cartridge that [file] is, or holds, into [folder]. */
    fun keepCart(file: File, folder: File, problem: (ByteArray) -> String? = Native::cartProblem): File =
        cartIn(file, problem).let { cart -> File(folder, safeName(cart.name)).apply { writeBytes(cart.image) } }

    /** What the cartridge cannot run is refused here, before it is played. From
     *  a zip: the first file named like a cartridge that is one. Nothing else in
     *  it will do: a small text file could pass for a raw image. */
    fun cartIn(file: File, problem: (ByteArray) -> String?): Cart {
        fun extension(name: String) = name.substringAfterLast('.', "").lowercase()
        if (!isZip(file)) {
            val ext = extension(file.name)
            val image = if (file.length() in MIN_CART..MAX_CART) file.readBytes() else ByteArray(0)
            check(image.isNotEmpty() && (ext in EXTENSIONS || isSt2(image))) { "${file.name} is not a Studio II cartridge" }
            problem(image)?.let { error("${file.name}: $it") }
            return Cart(file.nameWithoutExtension + "." + if (ext in EXTENSIONS) ext else "st2", image)
        }
        val (name, image) = zipped(file).firstOrNull {
            it.second.size >= MIN_CART && (extension(it.first) in EXTENSIONS || isSt2(it.second)) && problem(it.second) == null
        } ?: error("There is no Studio II cartridge in ${file.name}")
        return Cart(file.nameWithoutExtension + "." + extension(name).let { if (it in EXTENSIONS) it else "st2" }, image)
    }

    /** Copies it into the SD folder as an .st2, which is all that FujiNet boots:
     *  a plain image, which goes to $0400 and up, gets the header that says so. */
    fun keepOnSd(file: File, folder: File, problem: (ByteArray) -> String? = Native::cartProblem): File {
        val cart = cartIn(file, problem)
        val image = if (isSt2(cart.image)) cart.image else asSt2(cart.image)
        return File(folder, safeName(cart.name.substringBeforeLast('.') + ".st2")).apply { writeBytes(image) }
    }

    private fun asSt2(raw: ByteArray): ByteArray {
        val pages = (raw.size + 255) / 256
        return ByteArray(256 * (pages + 1)).also {
            "RCA2".toByteArray().copyInto(it)
            it[4] = (pages + 1).toByte()                // with the header's own block
            it[5] = 1
            for (i in 0 until pages) it[64 + i] = (4 + i).toByte()
            raw.copyInto(it, 256)
        }
    }

    private fun isSt2(image: ByteArray) = image.size >= 512 && String(image, 0, 4, Charsets.ISO_8859_1) == "RCA2"

    private fun isZip(file: File) = file.inputStream().use { it.read() == 'P'.code && it.read() == 'K'.code }

    /** What a zip holds, but for what is too big to be a cartridge. */
    private fun zipped(file: File): List<Pair<String, ByteArray>> = buildList {
        ZipInputStream(file.inputStream()).use { entries ->
            while (size < 100) {
                val entry = entries.nextEntry ?: break
                if (!entry.isDirectory) entries.readAtMost(MAX_CART)?.let { add(entry.name to it) }
            }
        }
    }

    private fun ZipInputStream.readAtMost(max: Int): ByteArray? {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val n = read(buffer)
            if (n < 0) return out.toByteArray()
            if (out.size() + n > max) return null
            out.write(buffer, 0, n)
        }
    }

    private fun sdFolder(context: Context) = File(context.filesDir, "studio2/fujinet/SD").apply { mkdirs() }

    @WorkerThread
    fun importToSd(context: Context, uri: Uri) = withCopy(context, uri) { copy ->
        val image = keepOnSd(copy, sdFolder(context))
        Session.say("${image.name} is on the SD host: boot it from CONFIG")
    }

    private inline fun withCopy(context: Context, uri: Uri, use: (File) -> Unit) {
        val dir = File(context.cacheDir, "picked").apply { deleteRecursively(); mkdirs() }
        try {
            val copy = File(dir, name(context, uri))
            val input = context.contentResolver.openInputStream(uri) ?: error("The file could not be read")
            input.use { from ->
                copy.outputStream().use { to ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val n = from.read(buffer)
                        if (n < 0) break
                        total += n
                        check(total <= MAX) { "The file is too large" }
                        to.write(buffer, 0, n)
                    }
                }
            }
            use(copy)
        } finally {
            dir.deleteRecursively()
        }
    }

    // The provider names the file: keep only what a name may hold.
    private fun name(context: Context, uri: Uri): String {
        val given = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null } ?: uri.lastPathSegment ?: "file"
        return safeName(given)
    }

    fun safeName(given: String): String =
        given.substringAfterLast('/').replace(Regex("""[\\:*?"<>|\u0000-\u001f]"""), "_").trimStart('.').ifBlank { "file" }.takeLast(120)
}
