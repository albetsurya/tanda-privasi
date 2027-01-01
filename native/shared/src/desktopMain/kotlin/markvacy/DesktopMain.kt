package markvacy

import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

private class DesktopStore:WorkspaceStore{
    private val dir=File(System.getProperty("user.home"),".markvacy-native-preview")
    private val file=File(dir,"workspace.json")
    override suspend fun read()=if(file.exists())file.readText() else null
    override suspend fun write(value:String){
        dir.mkdirs()
        val temp=File(dir,"workspace.tmp")
        temp.writeText(value)
        Files.move(temp.toPath(),file.toPath(),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE)
    }
}
private class DesktopServices:PlatformServices{
    override val motionEnabled=true
    override val frameProbeAvailable=false
    override fun startFrameProbe(){}
    override fun finishFrameProbe()=""
    override fun copyText(text:String){Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text),null)}
}
fun main()=application {
    Window(onCloseRequest=::exitApplication,title="Markvacy Native",state=rememberWindowState(width=411.dp,height=857.dp)){
        MarkvacyApp(remember{DesktopStore()},remember{DesktopServices()})
    }
}
