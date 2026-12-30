package online.fujinet.go.studio2

import android.content.Context
import android.util.Log
import androidx.annotation.WorkerThread
import java.io.File
import java.util.concurrent.Executors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import online.fujinet.go.studio2.core.Native

/**
 * The one machine this process runs. It outlives every activity: the service
 * keeps the process, and the machine and FujiNet go on behind another screen.
 *
 * What can take time (starting, stopping, loading, importing) runs in order on
 * a worker thread of its own, and reports through [state] and [messages].
 */
object Session {
    enum class State { STOPPED, STARTING, RUNNING, FAILED }

    private const val TAG = "studio2"
    private lateinit var app: Context
    private val worker = Executors.newSingleThreadExecutor { Thread(it, "studio2-session") }
    private val scope = CoroutineScope(SupervisorJob() + worker.asCoroutineDispatcher())

    private val _state = MutableStateFlow(State.STOPPED)
    val state = _state.asStateFlow()

    /** Lines for the user: a pad connected, a cartridge would not load. */
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val messages = _messages.asSharedFlow()
    fun say(text: String) { if (text.isNotEmpty()) _messages.tryEmit(text) }

    /** Bumped when a setting that the UI shows has changed underneath it. */
    private val _changes = MutableStateFlow(0)
    val changes = _changes.asStateFlow()
    fun changed() { _changes.value++ }

    @Volatile var ready = false
        private set

    fun init(context: Context) {
        app = context.applicationContext
        // adb shell setprop log.tag.studio2perf VERBOSE, then start the app: a
        // line of frame, latency and sound figures every five seconds.
        if (Log.isLoggable("studio2perf", Log.VERBOSE)) kotlin.concurrent.thread(name = "studio2-perf", isDaemon = true) {
            while (true) {
                Thread.sleep(5000)
                if (Native.isRunning()) Log.v("studio2perf", Native.report())
            }
        }
    }

    fun start() = run { startNow() }

    @WorkerThread
    private fun startNow() {
        if (Native.isRunning()) { _state.value = State.RUNNING; return }
        _state.value = State.STARTING
        val root = RuntimeInstaller(app).install()
        check(Native.create(root.path, root.path)) { "the session could not be made" }
        ready = true
        Pads.start(app)
        // A cartridge that no longer loads gives way to CONFIG by itself.
        val cart = Native.getStr("cart", "")
        check(Native.start()) { Native.lastError() }
        if (cart.isNotEmpty() && Native.getStr("cart", "").isEmpty()) say("The last cartridge did not start")
        _state.value = State.RUNNING
        changed()
    }

    fun stop() = run {
        Native.stop()
        _state.value = State.STOPPED
    }

    /** Settings changed that only a new start applies. */
    fun restart() = run { restartNow() }

    @WorkerThread
    fun restartNow() {
        _state.value = State.STARTING
        check(Native.restart()) { Native.lastError() }
        _state.value = State.RUNNING
        changed()
    }

    /** Plays a cartridge that is where it will stay; "" goes back to CONFIG. */
    @WorkerThread
    fun insertNow(path: String) {
        val ok = Native.insert(path)
        changed()
        check(ok) { Native.lastError() }
    }

    fun resetToConfig() = run { insertNow("") }
    /** The cartridge opened from a file, or "". */
    val cartPath: String get() = if (ready) Native.getStr("cart", "") else ""

    fun clear() = Native.clear()

    /** Anything that may block, in order with the rest. */
    fun run(block: suspend () -> Unit) {
        scope.launch {
            try {
                block()
            } catch (e: Exception) {
                Log.e(TAG, "session", e)
                if (!Native.isRunning()) _state.value = State.FAILED
                say(e.message ?: e.toString())
            }
        }
    }
}
