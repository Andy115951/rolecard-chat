package app.nicecard.tavern.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.sun.jna.NativeLibrary
import java.awt.Window
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent

@Composable
internal fun rememberMacReduceMotion(window: Window): Boolean {
    var reduced by remember(window) { mutableStateOf(readMacReduceMotion()) }
    DisposableEffect(window) {
        val listener = object : WindowAdapter() {
            override fun windowGainedFocus(event: WindowEvent) {
                reduced = readMacReduceMotion()
            }
        }
        window.addWindowFocusListener(listener)
        onDispose { window.removeWindowFocusListener(listener) }
    }
    return reduced
}

private fun readMacReduceMotion(): Boolean {
    if (!System.getProperty("os.name").startsWith("Mac")) return false
    return runCatching(MacWorkspaceMotion::reduced).getOrDefault(true)
}

private object MacWorkspaceMotion {
    private val objc by lazy { NativeLibrary.getInstance("objc") }
    private val send by lazy { objc.getFunction("objc_msgSend") }
    private val workspace by lazy {
        val type = objc.getFunction("objc_getClass").invokePointer(arrayOf("NSWorkspace"))
        requireNotNull(send.invokePointer(arrayOf(type, selector("sharedWorkspace"))))
    }
    private val reduceMotion by lazy { selector("accessibilityDisplayShouldReduceMotion") }

    private fun selector(name: String) = objc.getFunction("sel_registerName").invokePointer(arrayOf(name))

    fun reduced(): Boolean = send.invoke(Byte::class.javaObjectType, arrayOf(workspace, reduceMotion)) != 0.toByte()
}
