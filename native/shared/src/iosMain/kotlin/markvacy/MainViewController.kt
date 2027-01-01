package markvacy

import androidx.compose.ui.window.ComposeUIViewController
import platform.Foundation.NSUserDefaults
import platform.UIKit.UIPasteboard
import platform.UIKit.UIAccessibilityIsReduceMotionEnabled

private class IosWorkspaceStore : WorkspaceStore {
    private val defaults=NSUserDefaults.standardUserDefaults
    override suspend fun read():String? = defaults.stringForKey("markvacy_native_preview_workspace_v1")
    override suspend fun write(value:String) { defaults.setObject(value,forKey="markvacy_native_preview_workspace_v1") }
}
private class IosServices:PlatformServices {
    override val motionEnabled:Boolean get()=!UIAccessibilityIsReduceMotionEnabled()
    override val frameProbeAvailable:Boolean=false
    override fun startFrameProbe() {}
    override fun finishFrameProbe()="Profil frame tersedia pada Android dalam tahap ini."
    override fun copyText(text:String){UIPasteboard.generalPasteboard.string=text}
}
fun MainViewController() = ComposeUIViewController { MarkvacyApp(IosWorkspaceStore(),IosServices()) }
