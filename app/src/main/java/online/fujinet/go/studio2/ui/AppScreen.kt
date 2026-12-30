package online.fujinet.go.studio2.ui

import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import java.io.File
import kotlinx.coroutines.delay
import online.fujinet.go.studio2.MainActivity
import online.fujinet.go.studio2.Prefs
import online.fujinet.go.studio2.Session
import online.fujinet.go.studio2.Touch
import online.fujinet.go.studio2.core.Controls
import online.fujinet.go.studio2.core.Machine
import online.fujinet.go.studio2.core.Native

/** What the running machine tells the screen, looked at a few times a second. */
private data class Status(
    val line: String = "Starting…",
    val linked: Boolean = false,
    val pads: Int = 0,
    val crc: Int = 0,
    val needsBios: Boolean = false,
)

private fun look(c: Controls): Status {
    c.look()
    val (line, on) = when {
        !c.running -> when (Session.state.value) {
            Session.State.STARTING -> "Starting…"
            else -> "Stopped"
        } to false
        c.needsBios -> "Needs the BIOS: see Settings" to (c.link == 1)
        c.crc != 0 && Session.cartPath.isNotEmpty() -> File(Session.cartPath).nameWithoutExtension to (c.link == 1)
        c.crc != 0 -> "Booted from FujiNet" to (c.link == 1)
        c.link == 1 -> "FujiNet connected" to true
        else -> "FujiNet is not connected" to false
    }
    return Status(line, on, Native.padCount(), c.crc, c.needsBios)
}

@Composable
fun AppScreen(ui: Ui) = AppTheme {
    val state by Session.state.collectAsState()
    val changes by Session.changes.collectAsState()
    var status by remember { mutableStateOf(Status()) }
    var message by remember { mutableStateOf("") }
    val activity = LocalContext.current as MainActivity

    LaunchedEffect(Unit) {
        var pads = 0
        val controls = Controls()
        while (true) {
            if (Session.ready) {
                val now = look(controls)
                if (now.pads != pads) {
                    pads = now.pads
                    Session.say(Native.padEvent())
                }
                if (now.needsBios && !status.needsBios) Session.say("This game needs the BIOS: turn on Use the BIOS in Settings")
                status = now
                if (Native.fujinetEnded()) {
                    Session.say("FujiNet restarted itself")
                    Session.run { Native.fujinetRestart() }
                }
                val asked = Native.takeSysaction()
                if (asked and 1 != 0) Session.resetToConfig()
            }
            delay(200)
        }
    }
    LaunchedEffect(Unit) { Session.messages.collect { message = it } }
    LaunchedEffect(message) { if (message.isNotEmpty()) { delay(4000); message = "" } }
    val orientation = LocalConfiguration.current.orientation
    LaunchedEffect(changes, orientation) { activity.systemBars() }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        BoxWithConstraints(Modifier.fillMaxSize().then(if (ui.tv) Modifier else Modifier.windowInsetsPadding(WindowInsets.safeDrawing))) {
            val portrait = maxHeight >= maxWidth
            val bars = !ui.tv && portrait
            Column(Modifier.fillMaxSize()) {
                if (bars) Toolbar(ui, status)
                Game(ui, status, changes, Modifier.weight(1f).fillMaxWidth())
            }
            if (!bars && ui.touch) IconButton({ ui.open(Screen.MENU) }, Modifier.align(Alignment.TopEnd)) {
                Icon(Icons.Default.Menu, "Menu", tint = Color(0xCCFFFFFF))
            }
        }
        if (state == Session.State.FAILED) Text("The Studio II could not start. ${Native.lastError()}",
            Modifier.align(Alignment.Center).padding(24.dp), color = Color.White)
        Screens(ui)
        if (message.isNotEmpty()) Text(
            message,
            Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 60.dp, vertical = 52.dp)
                .background(Color(0xE6242428), RoundedCornerShape(12.dp)).padding(horizontal = 18.dp, vertical = 10.dp),
            color = Color.White,
        )
    }
}

@Composable
private fun Toolbar(ui: Ui, status: Status) {
    @Composable fun Button(icon: ImageVector, name: String, on: Boolean = false, click: () -> Unit) =
        IconButton(click, Modifier.size(44.dp)) { Icon(icon, name, tint = if (on) Accent else Color(0xFFD6D6DC)) }
    Row(Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Button(Icons.Default.Menu, "Menu") { ui.open(Screen.MENU) }
        Box(Modifier.padding(horizontal = 6.dp).size(9.dp).background(if (status.linked) Accent else Color.Gray, CircleShape))
        Text(status.line, Modifier.weight(1f), color = Dim, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.End) {
            if (ui.touch) Button(Icons.Default.Gamepad, "Touch controls", Session.ready && Prefs.controls.on) { Prefs.controls.on = !Prefs.controls.on }
            Button(Icons.Default.FolderOpen, "Cartridges") { ui.open(Screen.CARTRIDGES) }
            Button(Icons.Default.Public, "FujiNet configuration") {
                if (Native.webUiUrl().isEmpty()) Session.say("FujiNet is not running here") else ui.open(Screen.WEB)
            }
            Button(Icons.Default.RestartAlt, "Reset to CONFIG") { Session.resetToConfig() }
        }
    }
}

/** The picture and the touch controls, in one coordinate system. */
@Composable
private fun Game(ui: Ui, status: Status, changes: Int, modifier: Modifier) = BoxWithConstraints(modifier) {
    val density = LocalDensity.current
    val dp = density.density
    val w = constraints.maxWidth.toFloat()
    val h = constraints.maxHeight.toFloat()
    val roomy = Layout.roomy(w, h, dp)
    val options = remember(status.crc, changes, Session.ready) {
        if (!Session.ready) LayoutOptions(controls = ui.touch) else Touch.of(status.crc).let { t ->
            LayoutOptions(
                controls = ui.touch && Prefs.controls.on,
                pads = t.pads,
                stick = t.stick,
                ratio = Machine.ratio(tv = Native.getInt("aspect", 0) == 0, border = Native.getInt("border", 0) != 0),
                swapSides = Prefs.swapSides.on,
            )
        }
    }
    val beside = ui.screen == Screen.KEYPAD
    val scene = remember(w, h, options, beside) {
        if (beside) Scene(Box(0f, 0f, w * (1 - REMOTE_KEYPAD), h)) else Layout.compute(w, h, dp, options)
    }
    val p = scene.picture
    // A SurfaceView: its own layer, straight to the display.
    AndroidView(
        { context ->
            SurfaceView(context).apply {
                holder.addCallback(object : SurfaceHolder.Callback {
                    override fun surfaceCreated(holder: SurfaceHolder) = Native.setSurface(holder.surface)
                    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = Native.setSurfaceSize(width, height)
                    override fun surfaceDestroyed(holder: SurfaceHolder) = Native.setSurface(null)
                })
            }
        },
        Modifier.offset { IntOffset(p.x.toInt(), p.y.toInt()) }
            .size(with(density) { p.w.toDp() }, with(density) { p.h.toDp() }),
    )
    if (ui.touch) AndroidView(
        { context ->
            ControlsView(context)
        },
        Modifier.fillMaxSize(),
        update = {
            it.scene = scene
            it.onPads = {
                // both, A, B; a small screen has one stick at a time
                val next = if (options.stick && !roomy) if (options.pads == 1) 0 else 1 else (options.pads + 1) % 3
                Touch.keep(status.crc, Touch(next, options.stick))
            }
            it.onMode = { Touch.keep(status.crc, Touch(options.pads, !options.stick)) }
            if (Session.ready) {
                it.haptics = Prefs.haptics.on
                it.showBindings = Prefs.showBindings.on
            }
        },
    )
}
