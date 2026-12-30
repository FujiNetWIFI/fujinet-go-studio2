package online.fujinet.go.studio2.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.io.File
import online.fujinet.go.studio2.Session
import online.fujinet.go.studio2.core.Native

@Composable
fun BiosPage(ui: Ui) = Page(ui, "BIOS", help = "the-bios") {
    val changes by Session.changes.collectAsState()
    Text("The console's own BIOS is in the app: nothing has to be imported. A BIOS of your own takes its place.",
        Modifier.padding(horizontal = 14.dp, vertical = 4.dp), color = Dim)
    Item("Import…", "A 2K or 1K image, the four ROMs, or a zip such as MAME's studio2.zip", Icons.Default.FileOpen, first = true) { ui.closeAll(); ui.importBios() }
    for (i in 0 until Native.biosCount()) {
        val there = remember(changes) { Native.biosAvailable(i) }
        val file = remember { File(Native.biosFile(i)) }
        Item(Native.biosTitle(i), if (there) "Imported" else "Not imported", end = {
            if (there) IconButton({ file.delete(); Session.restart() }) { Icon(Icons.Default.Delete, "Remove ${file.name}", tint = Dim) }
        })
    }
}
