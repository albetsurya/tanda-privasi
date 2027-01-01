package markvacy

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertTrue

private class MemoryStore(initial:Workspace?=null):WorkspaceStore{
    var raw=initial?.let(WorkspaceCodec::encode)
    override suspend fun read()=raw
    override suspend fun write(value:String){raw=value}
}
private object FakeServices:PlatformServices{
    override val motionEnabled=false
    override val frameProbeAvailable=true
    override fun startFrameProbe(){}
    override fun finishFrameProbe()="uji fixture"
    override fun copyText(text:String){}
}

@OptIn(ExperimentalTestApi::class)
class AppUiTest {
    @Test fun createFolderAndNavigate()=runDesktopComposeUiTest(width=411,height=857) {
        val store=MemoryStore()
        setContent { Box(Modifier.requiredSize(411.dp,857.dp)){MarkvacyApp(store,FakeServices)} }
        waitUntil(timeoutMillis=5000){store.raw!=null}
        snapshot(captureToImage(),"01-collection-light")
        onNodeWithTag("add").performClick()
        snapshot(captureToImage(),"02-create-sheet")
        onNodeWithTag("folderName").performTextInput("Identitas uji")
        onNodeWithTag("submitFolder").performClick()
        onNodeWithText("Folder kosong").assertExists()
        onNodeWithContentDescription("Kembali").performClick()
        onNodeWithText("Identitas uji").assertExists()
        assertTrue(WorkspaceCodec.decode(store.raw!!).folders.any{it.name=="Identitas uji"})
    }
    @Test fun themeGridSearchAndProbe()=runDesktopComposeUiTest(width=411,height=857) {
        val store=MemoryStore(Workspace().addSamples())
        setContent { Box(Modifier.requiredSize(411.dp,857.dp)){MarkvacyApp(store,FakeServices)} }
        onNodeWithTag("more").performClick()
        snapshot(captureToImage(),"03-popover")
        onNodeWithText("Tampilkan grid").performClick()
        onNodeWithText("Contoh pekerjaan").assertExists()
        onNodeWithTag("more").performClick()
        onNodeWithText("Tampilan",substring=false).performClick()
        onNodeWithText("Gelap").performClick()
        snapshot(captureToImage(),"04-grid-dark")
        onNodeWithTag("search").performClick()
        onNodeWithTag("searchInput").performTextInput("pekerjaan")
        onNodeWithText("Contoh pekerjaan").assertExists()
        onNodeWithText("Contoh identitas").assertDoesNotExist()
        onNodeWithContentDescription("Tutup pencarian").performClick()
        onNodeWithTag("more").performClick()
        onNodeWithText("Uji kelancaran").performClick()
        onNodeWithTag("finishProbe").performClick()
        onNodeWithText("uji fixture").assertExists()
        onNodeWithTag("copyReport").performClick()
        assertTrue(WorkspaceCodec.decode(store.raw!!).theme==ThemeMode.Dark)
    }
    @Test fun animatedMenuAndNavigationCycles()=runDesktopComposeUiTest(width=411,height=857) {
        val store=MemoryStore(Workspace().addSamples())
        val services=object:PlatformServices by FakeServices { override val motionEnabled=true }
        setContent { MarkvacyApp(store,services) }
        repeat(5) {
            onNodeWithTag("more").performClick()
            onNodeWithTag("menu").assertExists()
            onNodeWithContentDescription("Tutup menu atau formulir").performClick()
            onNodeWithTag("menu").assertDoesNotExist()
        }
        repeat(3) {
            onNodeWithTag("add").performClick()
            onNodeWithTag("folderForm").assertExists()
            onNodeWithContentDescription("Tutup formulir").performClick()
            onNodeWithTag("folderForm").assertDoesNotExist()
        }
        onNodeWithTag("folder-1").performClick()
        onNodeWithText("Contoh kartu").assertExists()
        onNodeWithContentDescription("Kembali").performClick()
        onNodeWithTag("folder-1").assertExists()
    }
    @Test fun interruptibleAnchorsAndSheetDrag()=runDesktopComposeUiTest(width=411,height=857) {
        val store=MemoryStore(Workspace().addSamples())
        val services=object:PlatformServices by FakeServices { override val motionEnabled=true }
        setContent { MarkvacyApp(store,services) }
        onNodeWithTag("more").assertExists()
        mainClock.autoAdvance=false
        onNodeWithTag("more").performClick()
        mainClock.advanceTimeBy(45)
        onNodeWithTag("more").performClick()
        mainClock.advanceTimeBy(45)
        onNodeWithTag("more").performClick()
        mainClock.advanceTimeBy(900)
        onNodeWithTag("menu").assertExists()
        onNodeWithTag("more").performClick()
        mainClock.advanceTimeBy(900)
        onNodeWithTag("menu").assertDoesNotExist()
        mainClock.autoAdvance=true
        onNodeWithTag("add").performClick()
        onNodeWithContentDescription("Tutup formulir").assertExists()
        onNodeWithTag("folderForm").assertExists()
        snapshot(captureToImage(),"05-rotated-plus-sheet")
        onNodeWithTag("sheetHandle").performTouchInput { swipe(center,center+Offset(0f,25f),durationMillis=400) }
        onNodeWithTag("folderForm").assertExists()
        onNodeWithTag("sheetHandle").performTouchInput { swipe(center,center+Offset(0f,140f),durationMillis=180) }
        onNodeWithTag("folderForm").assertDoesNotExist()
        onNodeWithContentDescription("Buat folder").assertExists()
        onNodeWithTag("add").performClick()
        onNodeWithTag("add").performClick()
        onNodeWithTag("folderForm").assertDoesNotExist()
    }
    @Test fun outsideDismissLongPressAndDocumentPages()=runDesktopComposeUiTest(width=411,height=857) {
        val store=MemoryStore(Workspace().addSamples())
        setContent { MarkvacyApp(store,FakeServices) }
        onNodeWithTag("more").performClick()
        onNodeWithContentDescription("Tutup menu atau formulir").performClick()
        onNodeWithTag("menu").assertDoesNotExist()
        onNodeWithTag("folder-1").performTouchInput { longClick() }
        onNodeWithText("1 dipilih").assertExists()
        onNodeWithContentDescription("Batal memilih").performClick()
        onNodeWithTag("folder-1").performClick()
        onNodeWithText("Contoh surat").performClick()
        onNodeWithText("1 / 2").assertExists()
        onNodeWithText("Berikutnya").performClick()
        onNodeWithText("2 / 2").assertExists()
        onNodeWithText("Sebelumnya").performClick()
        onNodeWithText("1 / 2").assertExists()
        onNodeWithContentDescription("Kembali").performClick()
        onNodeWithText("Contoh surat").assertExists()
    }
    @Test fun invalidPersistenceAndDuplicateRecovery()=runDesktopComposeUiTest(width=360,height=720) {
        val store=MemoryStore().apply{raw="invalid"}
        setContent { MarkvacyApp(store,FakeServices) }
        onNodeWithText("Koleksi gagal dimuat").assertExists()
        store.raw=WorkspaceCodec.encode(Workspace().createFolder("Uji"))
        onNodeWithText("Coba lagi").performClick()
        onNodeWithTag("add").performClick()
        onNodeWithTag("submitFolder").assertIsNotEnabled()
        onNodeWithTag("folderName").performTextInput("uji")
        onNodeWithTag("submitFolder").performClick()
        onNodeWithText("Nama folder sudah digunakan.").assertExists()
        onNodeWithContentDescription("Tutup formulir").performClick()
        onNodeWithText("Uji").assertExists()
    }
    @Test fun emptyAndSelectAndRename()=runDesktopComposeUiTest(width=360,height=720) {
        val store=MemoryStore(Workspace().createFolder("Dokumen uji"))
        setContent { Box(Modifier.requiredSize(360.dp,720.dp)){MarkvacyApp(store,FakeServices)} }
        onNodeWithTag("more").performClick()
        onNodeWithText("Pilih folder").performClick()
        onNodeWithTag("folder-1").performClick()
        onNodeWithTag("rename").performClick()
        onNodeWithTag("folderName").performTextClearance()
        onNodeWithTag("folderName").performTextInput("Nama baru")
        onNodeWithTag("submitFolder").performClick()
        onNodeWithText("Nama baru").assertExists()
        onNodeWithTag("more").performClick()
        onNodeWithText("Pilih folder").performClick()
        onNodeWithTag("selectAll").performClick()
        onNodeWithTag("delete").performClick()
        onNodeWithTag("confirmDelete").performClick()
        onNodeWithText("Belum ada folder").assertExists()
        assertTrue(WorkspaceCodec.decode(store.raw!!).folders.isEmpty())
    }
}

private fun snapshot(image:ImageBitmap,name:String) {
    val pixels=IntArray(image.width*image.height)
    image.readPixels(pixels)
    val out=BufferedImage(image.width,image.height,BufferedImage.TYPE_INT_ARGB)
    out.setRGB(0,0,image.width,image.height,pixels,0,image.width)
    val path=File("build/reports/native-ui/$name.png")
    path.parentFile.mkdirs()
    ImageIO.write(out,"png",path)
}
