package markvacy

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import java.awt.image.BufferedImage
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import javax.imageio.ImageIO
import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.assertEquals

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
    private fun updateFixture(code:Long=99)=UpdateInfo("2.9.$code",code,"https://downloads.askstudio.web.id/markvacy/native/test/Markvacy.apk","a".repeat(64),8_618_949L)

    @Test fun automaticUpdateOffersLaterAndManualDownloadWithoutChangingWorkspace()=runDesktopComposeUiTest(width=411,height=857) {
        val store=MemoryStore(Workspace().addSamples())
        val original=store.raw
        val downloads=AtomicInteger()
        val autoChecks=AtomicInteger()
        val update=updateFixture()
        val services=object:PlatformServices by FakeServices{
            override val supportsUpdates=true
            override fun installedVersion()="2.0.3"
            override suspend fun checkAutomaticUpdate():UpdateInfo {autoChecks.incrementAndGet();return update}
            override suspend fun checkUpdate()=update
            override suspend fun downloadUpdate(info:UpdateInfo,onProgress:(String)->Unit):Boolean{
                assertEquals(update,info);downloads.incrementAndGet();onProgress("Mengunduh 100%");return true
            }
        }
        setContent{MarkvacyApp(store,services)}
        waitUntil(timeoutMillis=5000){onAllNodesWithText("Perbarui sekarang").fetchSemanticsNodes().isNotEmpty()}
        assertEquals(1,autoChecks.get());assertEquals(0,downloads.get())
        onNodeWithText("Markvacy ${update.version} tersedia.").assertExists()
        snapshot(captureToImage(),"45-automatic-update")
        onNodeWithText("Nanti").performClick()
        onNodeWithText("Perbarui sekarang").assertDoesNotExist()
        onNodeWithTag("more").performClick()
        onNodeWithText("Periksa pembaruan").performClick()
        waitUntil(timeoutMillis=5000){onAllNodesWithText("Perbarui sekarang").fetchSemanticsNodes().isNotEmpty()}
        onNodeWithText("Perbarui sekarang").performClick()
        waitUntil(timeoutMillis=5000){downloads.get()==1}
        assertEquals(original,store.raw)
    }
    @Test fun automaticUpdateDefersUntilEditorIsClosed()=runDesktopComposeUiTest(width=411,height=857){
        val store=MemoryStore(Workspace().addSamples())
        val pending=CompletableDeferred<UpdateInfo>()
        val checked=AtomicInteger()
        val services=object:PlatformServices by FakeServices{
            override val supportsUpdates=true
            override suspend fun checkAutomaticUpdate():UpdateInfo{val found=pending.await();checked.incrementAndGet();return found}
        }
        setContent{MarkvacyApp(store,services)}
        onNodeWithTag("folder-1").performClick()
        onNodeWithText("Contoh surat").performClick()
        pending.complete(updateFixture())
        waitUntil(timeoutMillis=5000){checked.get()==1}
        waitForIdle()
        onNodeWithTag("editorCanvas").assertExists()
        onNodeWithText("Perbarui sekarang").assertDoesNotExist()
        onNodeWithContentDescription("Kembali").performClick()
        onNodeWithText("Perbarui sekarang").assertDoesNotExist()
        onNodeWithContentDescription("Kembali").performClick()
        waitUntil(timeoutMillis=5000){onAllNodesWithText("Perbarui sekarang").fetchSemanticsNodes().isNotEmpty()}
        onNodeWithText("Nanti").performClick()
        onNodeWithTag("folder-1").assertExists()
    }
    @Test fun automaticCheckFailureIsSilentAndManualCheckStillWorks()=runDesktopComposeUiTest(width=360,height=720){
        val store=MemoryStore(Workspace().addSamples())
        val failed=AtomicInteger()
        val services=object:PlatformServices by FakeServices{
            override val supportsUpdates=true
            override suspend fun checkAutomaticUpdate():UpdateInfo?{failed.incrementAndGet();error("Offline")}
            override suspend fun checkUpdate():UpdateInfo?=null
        }
        setContent{MarkvacyApp(store,services)}
        waitUntil(timeoutMillis=5000){failed.get()==1}
        onNodeWithText("Offline").assertDoesNotExist()
        onNodeWithText("Perbarui sekarang").assertDoesNotExist()
        onNodeWithTag("more").performClick()
        onNodeWithText("Periksa pembaruan").performClick()
        waitUntil(timeoutMillis=5000){onAllNodesWithText("Kamu menggunakan versi terbaru.").fetchSemanticsNodes().isNotEmpty()}
        onNodeWithText("Selesai").performClick()
        onNodeWithTag("folder-1").assertExists()
    }
    @Test fun sameVersionIsNotRepeatedButNewVersionCanAppearOnForeground()=runDesktopComposeUiTest(width=411,height=857){
        val store=MemoryStore(Workspace().addSamples())
        val foreground=MutableStateFlow(0L)
        val checks=AtomicInteger()
        val services=object:PlatformServices by FakeServices{
            override val supportsUpdates=true
            override val updateForegroundEvents=foreground
            override suspend fun checkAutomaticUpdate()=updateFixture(if(checks.incrementAndGet()<3)99 else 100)
        }
        setContent{MarkvacyApp(store,services)}
        waitUntil(timeoutMillis=5000){onAllNodesWithText("Perbarui sekarang").fetchSemanticsNodes().isNotEmpty()}
        onNodeWithText("Nanti").performClick()
        foreground.value=1L
        waitUntil(timeoutMillis=5000){checks.get()==2}
        waitForIdle()
        onNodeWithText("Perbarui sekarang").assertDoesNotExist()
        foreground.value=2L
        waitUntil(timeoutMillis=5000){onAllNodesWithText("Markvacy 2.9.100 tersedia.").fetchSemanticsNodes().isNotEmpty()}
        onNodeWithText("Nanti").performClick()
    }

    @Test fun createFolderAndNavigate()=runDesktopComposeUiTest(width=411,height=857) {
        val store=MemoryStore()
        setContent { Box(Modifier.requiredSize(411.dp,857.dp)){MarkvacyApp(store,FakeServices)} }
        waitUntil(timeoutMillis=5000){store.raw!=null}
        snapshot(captureToImage(),"01-collection-light")
        onNodeWithTag("add").performClick()
        onNodeWithText("Buat folder").performClick()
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
        onNodeWithText("Tampilan folder").performClick()
        onNodeWithText("Grid 2 kolom").performClick()
        onNodeWithText("Terapkan").performClick()
        onNodeWithText("Contoh pekerjaan").assertExists()
        onNodeWithTag("more").performClick()
        onNodeWithText("Tema tampilan",substring=false).performClick()
        onNodeWithText("Gelap").performClick()
        onNodeWithText("Selesai").performClick()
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
            onNodeWithContentDescription("Tutup menu atau formulir").performTouchInput{click(Offset(5f,height-20f))}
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
        onNodeWithTag("sheetHandle").assertDoesNotExist()
        onNodeWithTag("add").performClick()
        onNodeWithTag("folderForm").assertDoesNotExist()
        onNodeWithContentDescription("Alat PDF").performClick()
        onNodeWithTag("sheetHandle").performTouchInput { swipe(center,center+Offset(0f,25f),durationMillis=400) }
        onNodeWithTag("folderForm").assertExists()
        onNodeWithTag("sheetHandle").performTouchInput { swipe(center,center+Offset(0f,140f),durationMillis=180) }
        onNodeWithTag("folderForm").assertDoesNotExist()
        onNodeWithContentDescription("Tambah dokumen atau folder").assertExists()
        onNodeWithTag("add").performClick()
        onNodeWithTag("add").performClick()
        onNodeWithTag("folderForm").assertDoesNotExist()
    }
    @Test fun outsideDismissLongPressAndDocumentPages()=runDesktopComposeUiTest(width=411,height=857) {
        val store=MemoryStore(Workspace().addSamples())
        setContent { MarkvacyApp(store,FakeServices) }
        onNodeWithTag("more").performClick()
        onNodeWithContentDescription("Tutup menu atau formulir").performTouchInput{click(Offset(5f,height-20f))}
        onNodeWithTag("menu").assertDoesNotExist()
        onNodeWithTag("folder-1").performTouchInput { longClick() }
        onNodeWithText("1 dipilih").assertExists()
        onNodeWithContentDescription("Batal memilih").performClick()
        onNodeWithTag("folder-1").performClick()
        onNodeWithText("Contoh surat").performClick()
        onNodeWithText("1 / 2").assertExists()
        onNodeWithContentDescription("Berikutnya").performClick()
        onNodeWithText("2 / 2").assertExists()
        onNodeWithContentDescription("Sebelumnya").performClick()
        onNodeWithText("1 / 2").assertExists()
        onNodeWithContentDescription("Kembali").performClick()
        onNodeWithText("Contoh surat").assertExists()
    }
    @Test fun stableTopbarAndSearchAcrossRoutes()=runDesktopComposeUiTest(width=411,height=857) {
        val store=MemoryStore(Workspace().addSamples())
        setContent { MarkvacyApp(store,FakeServices) }
        val root=onNodeWithTag("topBar").fetchSemanticsNode().boundsInRoot
        val leading=onNodeWithTag("navLeading").fetchSemanticsNode().boundsInRoot
        val search=onNodeWithTag("search").fetchSemanticsNode().boundsInRoot
        val more=onNodeWithTag("more").fetchSemanticsNode().boundsInRoot
        assertEquals(leading.top,search.top)
        assertEquals(search.top,more.top)
        onNodeWithTag("search").performClick()
        assertEquals(root,onNodeWithTag("topBar").fetchSemanticsNode().boundsInRoot)
        onNodeWithTag("searchInput").performTextInput("Contoh surat")
        onNodeWithText("Contoh identitas").assertExists()
        onNodeWithText("Contoh pekerjaan").assertDoesNotExist()
        snapshot(captureToImage(),"06-search")
        onNodeWithTag("clearSearch").performClick()
        onNodeWithText("Contoh pekerjaan").assertExists()
        onNodeWithTag("cancelSearch").performClick()
        onNodeWithTag("folder-1").performClick()
        assertEquals(root,onNodeWithTag("topBar").fetchSemanticsNode().boundsInRoot)
        assertEquals(search,onNodeWithTag("search").fetchSemanticsNode().boundsInRoot)
        assertEquals(more,onNodeWithTag("more").fetchSemanticsNode().boundsInRoot)
        snapshot(captureToImage(),"07-folder")
        onNodeWithTag("search").performClick()
        onNodeWithTag("searchInput").performTextInput("surat")
        onNodeWithText("Contoh kartu").assertDoesNotExist()
        onNodeWithText("Contoh surat").performClick()
        assertEquals(root,onNodeWithTag("topBar").fetchSemanticsNode().boundsInRoot)
        assertEquals(leading,onNodeWithTag("navLeading").fetchSemanticsNode().boundsInRoot)
        onNodeWithTag("saveSample").assertIsNotEnabled()
        assertEquals(leading.top,onNodeWithTag("saveSample").fetchSemanticsNode().boundsInRoot.top)
        snapshot(captureToImage(),"08-editor")
    }
    @Test fun editorStableCanvasAndManualSampleSave()=runDesktopComposeUiTest(width=411,height=857) {
        val store=MemoryStore(Workspace().addSamples())
        setContent { MarkvacyApp(store,FakeServices) }
        onNodeWithTag("folder-1").performClick()
        onNodeWithText("Contoh surat").performClick()
        onNodeWithTag("editorContent").performClick()
        val canvas=onNodeWithTag("editorCanvas").fetchSemanticsNode().boundsInRoot
        val inspector=onNodeWithTag("editorInspector").fetchSemanticsNode().boundsInRoot
        snapshot(captureToImage(),"09-editor-content")
        onNodeWithTag("purpose").performTextClearance()
        onNodeWithTag("purpose").performTextInput("VERIFIKASI UJI")
        onNodeWithTag("saveSample").assertIsEnabled()
        onNodeWithTag("editorStyle").performClick()
        assertEquals(canvas,onNodeWithTag("editorCanvas").fetchSemanticsNode().boundsInRoot)
        assertEquals(inspector,onNodeWithTag("editorInspector").fetchSemanticsNode().boundsInRoot)
        onNodeWithContentDescription("Miring").performClick()
        snapshot(captureToImage(),"10-editor-style")
        onNodeWithTag("editorResult").performClick()
        assertEquals(canvas,onNodeWithTag("editorCanvas").fetchSemanticsNode().boundsInRoot)
        assertEquals(inspector,onNodeWithTag("editorInspector").fetchSemanticsNode().boundsInRoot)
        snapshot(captureToImage(),"11-editor-result")
        onNodeWithTag("saveSample").performClick()
        onNodeWithTag("saveSample").assertIsNotEnabled()
        val recipe=WorkspaceCodec.decode(store.raw!!).folders.first().documents[1].watermark
        assertEquals("VERIFIKASI UJI",recipe.purpose)
        assertTrue(recipe.italic)
        onNodeWithContentDescription("Kembali").performClick()
        onNodeWithText("Contoh surat").performClick()
        onNodeWithTag("editorContent").performClick()
        onNodeWithTag("purpose").assertTextContains("VERIFIKASI UJI")
        onNodeWithTag("clearPurpose").performClick()
        onNodeWithContentDescription("Kembali").performClick()
        onNodeWithText("Buang perubahan?").assertExists()
        onNodeWithText("Buang").performClick()
        onNodeWithText("Contoh surat").assertExists()
        assertEquals(recipe,WorkspaceCodec.decode(store.raw!!).folders.first().documents[1].watermark)
    }
    @Test fun compactDarkEditorAndPageGestures()=runDesktopComposeUiTest(width=360,height=720) {
        val store=MemoryStore(Workspace().addSamples().copy(theme=ThemeMode.Dark))
        setContent { MarkvacyApp(store,FakeServices) }
        onNodeWithContentDescription("Scan (belum tersedia)").assertIsNotEnabled()
        onNodeWithContentDescription("Alat PDF").assertIsEnabled()
        onNodeWithTag("folder-1").performClick()
        onNodeWithText("Contoh surat").performClick()
        onNodeWithTag("editorCanvas").performTouchInput { swipe(Offset(width*.8f,height*.5f),Offset(width*.15f,height*.5f),durationMillis=280) }
        onNodeWithText("2 / 2").assertExists()
        onNodeWithContentDescription("Pratinjau layar penuh").performClick()
        onNodeWithText("Pratinjau penuh").assertExists()
        onNodeWithText("Tutup").performClick()
        onNodeWithTag("editorStyle").performClick()
        onNodeWithText("Warna",substring=false).performClick()
        onNodeWithText("32%").assertExists()
        snapshot(captureToImage(),"12-editor-dark-compact")
        onNodeWithTag("editorStyle").performClick()
        onNodeWithTag("editorInspector").assertDoesNotExist()
        onNodeWithContentDescription("Ekspor (belum tersedia)").assertIsNotEnabled()
    }
    @Test fun referenceMenusSelectionAndTrash()=runDesktopComposeUiTest(width=411,height=857) {
        val store=MemoryStore(Workspace().addSamples().copy(theme=ThemeMode.Dark))
        setContent { MarkvacyApp(store,FakeServices) }
        onNodeWithTag("add").performClick()
        onNodeWithText("Pilih dokumen").assertExists()
        onNodeWithText("Scan dokumen").assertExists()
        snapshot(captureToImage(),"20-source-sheet")
        onNodeWithTag("add").performClick()
        onNodeWithTag("more").performClick()
        onNodeWithText("Tampilan folder").assertExists()
        onNodeWithText("Baru dihapus").assertExists()
        snapshot(captureToImage(),"21-full-menu")
        onNodeWithText("Tampilan folder").performClick()
        snapshot(captureToImage(),"22-layout")
        onNodeWithText("Grid 2 kolom").performClick()
        onNodeWithText("Terapkan").performClick()
        onNodeWithContentDescription("Alat PDF").performClick()
        onNodeWithText("Kompres PDF").assertExists()
        snapshot(captureToImage(),"23-pdf-tools")
        onNodeWithText("Batal").performClick()
        onNodeWithTag("folder-1").performClick()
        onNodeWithTag("document-2").performTouchInput{longClick()}
        onNodeWithTag("document-3").performClick()
        onNodeWithText("2 dipilih").assertExists()
        snapshot(captureToImage(),"24-multi-select")
        onNodeWithContentDescription("Lainnya").performClick()
        onNodeWithText("Favorit").performClick()
        onNodeWithContentDescription("Batal memilih").performClick()
        assertTrue(WorkspaceCodec.decode(store.raw!!).folders.first().documents.take(2).all{it.favorite})
        onNodeWithTag("document-2").performTouchInput{longClick()}
        onNodeWithTag("delete").performClick()
        onNodeWithTag("confirmDelete").performClick()
        onNodeWithContentDescription("Kembali").performClick()
        onNodeWithTag("more").performClick()
        onNodeWithText("Baru dihapus").performClick()
        onNodeWithTag("document-2").assertExists()
        onNodeWithTag("more").performClick()
        onNodeWithText("Pilih dokumen").performClick()
        onNodeWithTag("selectAll").performClick()
        onNodeWithText("1 dipilih").assertExists()
        onNodeWithContentDescription("Pulihkan").performClick()
        onNodeWithText("Contoh identitas").performClick()
        onNodeWithText("Pulihkan").performClick()
        assertTrue(WorkspaceCodec.decode(store.raw!!).trash.isEmpty())
    }
    @Test fun nativeReferenceEditorControls()=runDesktopComposeUiTest(width=411,height=857) {
        val store=MemoryStore(Workspace().addSamples().copy(theme=ThemeMode.Dark))
        val services=object:PlatformServices by FakeServices {override fun today()="2027-01-01"}
        setContent { MarkvacyApp(store,services) }
        onNodeWithTag("folder-1").performClick();onNodeWithTag("document-2").performClick()
        onNodeWithTag("editorContent").performClick()
        onNodeWithText("Preset").performClick()
        onNodeWithText("Lamaran kerja").performClick()
        onNodeWithTag("purpose").assertTextContains("Hanya untuk lamaran kerja")
        onNodeWithText("Pilih tanggal").performScrollTo().performClick()
        onNodeWithText("Hari ini").performClick()
        onNodeWithText("1 Jan 2027").assertExists()
        val canvas=onNodeWithTag("editorCanvas").fetchSemanticsNode().boundsInRoot
        snapshot(captureToImage(),"25-content")
        onNodeWithTag("editorStyle").performClick()
        onNodeWithText("Teks").assertExists()
        onNodeWithText("Sans serif").performClick()
        onNodeWithText("Serif").performClick()
        onNodeWithContentDescription("Miring").performClick()
        snapshot(captureToImage(),"26-text")
        onNodeWithText("Pola").performClick()
        onNodeWithText("Sedang").performClick()
        onNodeWithText("Rapat").performClick()
        snapshot(captureToImage(),"27-pattern")
        onNodeWithText("Warna").performClick()
        onNodeWithText("Kustom").performClick()
        onNodeWithTag("customHex").performTextClearance()
        onNodeWithTag("customHex").performTextInput("#112233")
        onNodeWithText("Terapkan").performClick()
        snapshot(captureToImage(),"28-color")
        onNodeWithTag("editorResult").performClick()
        onNodeWithText("PDF",substring=false).performClick()
        assertEquals(canvas,onNodeWithTag("editorCanvas").fetchSemanticsNode().boundsInRoot)
        snapshot(captureToImage(),"29-output")
        onNodeWithTag("saveSample").performClick()
        val recipe=WorkspaceCodec.decode(store.raw!!).folders.first().documents.first().watermark
        assertEquals("2027-01-01",recipe.date);assertEquals(1,recipe.font);assertEquals(4,recipe.density);assertEquals("#112233",recipe.customHex)
    }
    @Test fun platformImportExportAndUpdateEntryPoints()=runDesktopComposeUiTest(width=411,height=857) {
        val store=MemoryStore(Workspace().createFolder("Identitas"))
        val asset=PageAsset("a".repeat(32),1200,800)
        var source:ImportKind?=null
        var exported:OutputFormat?=null
        val services=object:PlatformServices by FakeServices{
            override val supportsFiles=true
            override val supportsUpdates=true
            override fun today()="2027-01-01"
            override fun installedVersion()="2.0.0-preview.4"
            override suspend fun checkUpdate():UpdateInfo?=null
            override suspend fun importDocument(kind:ImportKind,onProgress:(String)->Unit):ImportedDocument{source=kind;onProgress("Memuat");return ImportedDocument("Foto fixture",listOf(asset))}
            override suspend fun loadPage(asset:PageAsset,thumbnail:Boolean)=ImageBitmap(320,210)
            override suspend fun exportDocument(doc:SampleDocument,recipe:SampleWatermark,format:OutputFormat,page:Int,onProgress:(String)->Unit):Boolean{exported=format;return true}
        }
        setContent{MarkvacyApp(store,services)}
        onNodeWithTag("add").performClick()
        onNodeWithText("Foto",substring=false).performClick()
        onNodeWithText("Lanjutkan").performClick()
        onNodeWithText("Foto fixture").assertExists()
        assertEquals(ImportKind.Photo,source)
        assertEquals(asset,WorkspaceCodec.decode(store.raw!!).folders.first().documents.first().assets.first())
        onNodeWithTag("editorResult").performClick()
        onNodeWithText("JPG",substring=false).performClick()
        onNodeWithContentDescription("Ekspor").performClick()
        assertEquals(OutputFormat.JPG,exported)
        onNodeWithContentDescription("Kembali").performClick()
        onNodeWithContentDescription("Kembali").performClick()
        onNodeWithTag("more").performClick()
        onNodeWithText("Periksa pembaruan").performClick()
        onNodeWithText("Kamu menggunakan versi terbaru.").assertExists()
        onNodeWithText("Selesai").performClick()
    }
    @Test fun scanLandingAndTwoSidedPhotoRoute()=runDesktopComposeUiTest(width=411,height=857) {
        val store=MemoryStore(Workspace().createFolder("Identitas"))
        val seen=mutableListOf<ImportKind>()
        val services=object:PlatformServices by FakeServices{
            override val supportsFiles=true
            override suspend fun importDocument(kind:ImportKind,onProgress:(String)->Unit):ImportedDocument?{seen+=kind;return null}
        }
        setContent{MarkvacyApp(store,services)}
        onNodeWithContentDescription("Scan").performClick()
        onNodeWithTag("scanLanding").assertExists()
        onNodeWithText("Siapkan dokumenmu").assertExists()
        val modeBounds=onNodeWithTag("scanModeControl").fetchSemanticsNode().boundsInRoot
        val cameraBounds=onNodeWithTag("scanCamera").fetchSemanticsNode().boundsInRoot
        snapshot(captureToImage(),"30-scan-landing")
        onNodeWithText("Kartu ID (2 sisi)").performClick()
        onNodeWithText("Siapkan kartu identitasmu").assertExists()
        assertEquals(modeBounds,onNodeWithTag("scanModeControl").fetchSemanticsNode().boundsInRoot)
        assertEquals(cameraBounds,onNodeWithTag("scanCamera").fetchSemanticsNode().boundsInRoot)
        snapshot(captureToImage(),"31-scan-id")
        onNodeWithTag("scanPhotos").performClick()
        onNodeWithText("Lanjutkan").performClick()
        assertEquals(listOf(ImportKind.ScanIdPhoto),seen)
        onNodeWithTag("scanLanding").assertExists()
        onNodeWithContentDescription("Tutup scan").performClick()
        onNodeWithTag("scanLanding").assertDoesNotExist()
        onNodeWithTag("add").performClick()
        onNodeWithText("Scan dokumen").performClick()
        onNodeWithText("Siapkan dokumenmu").assertExists()
        onNodeWithTag("scanCamera").performClick()
        onNodeWithText("Lanjutkan").performClick()
        assertEquals(listOf(ImportKind.ScanIdPhoto,ImportKind.Scan),seen)
        onNodeWithTag("scanLanding").assertExists()
    }
    @Test fun editorInspectorDismissalKeepsDraftAndViewport()=runDesktopComposeUiTest(width=411,height=857) {
        val store=MemoryStore(Workspace().addSamples().copy(theme=ThemeMode.Dark))
        setContent{MarkvacyApp(store,FakeServices)}
        onNodeWithTag("folder-1").performClick()
        val viewport=onNodeWithTag("routeViewport").fetchSemanticsNode().boundsInRoot
        onNodeWithText("Contoh surat").performClick()
        assertEquals(viewport,onNodeWithTag("routeViewport").fetchSemanticsNode().boundsInRoot)
        onNodeWithTag("editorContent").performClick()
        onNodeWithTag("purpose").performTextClearance()
        onNodeWithTag("purpose").performTextInput("DRAFT UJI")
        onNodeWithTag("editorHandle").performTouchInput{swipe(center,center+Offset(0f,140f),durationMillis=300)}
        onNodeWithTag("editorInspector").assertDoesNotExist()
        onNodeWithTag("saveSample").assertIsEnabled()
        onNodeWithTag("editorContent").performClick()
        onNodeWithTag("purpose").assertTextContains("DRAFT UJI")
        onNodeWithTag("editorCanvas").performTouchInput{click(center)}
        onNodeWithTag("editorInspector").assertDoesNotExist()
        onNodeWithTag("editorContent").performClick()
        onNodeWithTag("purpose").assertTextContains("DRAFT UJI")
        snapshot(captureToImage(),"32-editor-dismiss")
    }
    @Test fun selectionBadgesStayOnFolderAndTrailingEdge()=runDesktopComposeUiTest(width=411,height=857){
        val fixture=Workspace().addSamples().copy(theme=ThemeMode.Dark)
        val store=MemoryStore(fixture)
        setContent{MarkvacyApp(store,FakeServices)}
        onNodeWithTag("folder-1").performTouchInput{longClick()}
        val f=onNodeWithTag("folder-1").fetchSemanticsNode().boundsInRoot
        val check=onNodeWithTag("folderCheck-1",useUnmergedTree=true).fetchSemanticsNode().boundsInRoot
        assertTrue(check.center.y>f.center.y-f.height*.12f)
        snapshot(captureToImage(),"33-folder-selected")
        onNodeWithContentDescription("Batal memilih").performClick()
        onNodeWithTag("folder-1").performClick()
        val d=fixture.folders.first().documents.first()
        onNodeWithTag("document-${d.id}").performTouchInput{longClick()}
        val row=onNodeWithTag("document-${d.id}").fetchSemanticsNode().boundsInRoot
        val thumb=onNodeWithTag("documentThumb-${d.id}",useUnmergedTree=true).fetchSemanticsNode().boundsInRoot
        val badge=onNodeWithTag("documentCheck-${d.id}",useUnmergedTree=true).fetchSemanticsNode().boundsInRoot
        assertTrue(row.left<2f&&row.right>409f)
        assertTrue(badge.left>thumb.right+100f&&badge.right>=row.right-20f)
        assertTrue(kotlin.math.abs(badge.center.y-row.center.y)<2f)
        onNodeWithTag("document-${d.id}").assertIsSelected()
        val second=fixture.folders.first().documents[1]
        val uncheckedBadge=onNodeWithTag("documentCheck-${second.id}",useUnmergedTree=true).fetchSemanticsNode().boundsInRoot
        assertEquals(badge.center.x,uncheckedBadge.center.x)
        onNodeWithTag("document-${second.id}").assertIsNotSelected()
        val initialRow=onNodeWithTag("document-${second.id}").fetchSemanticsNode().boundsInRoot
        onNodeWithTag("document-${second.id}").performClick().assertIsSelected()
        assertEquals(initialRow,onNodeWithTag("document-${second.id}").fetchSemanticsNode().boundsInRoot)
        onNodeWithTag("document-${second.id}").performClick().assertIsNotSelected()
        onNodeWithTag("selectAll").performClick()
        snapshot(captureToImage(),"34-documents-selected")
        onNodeWithContentDescription("Batal memilih").performClick()
        onNodeWithTag("documentCheck-${d.id}",useUnmergedTree=true).assertDoesNotExist()
    }
    @Test fun inspectorRapidRetapClipsExitAndReclaimsCanvas()=runDesktopComposeUiTest(width=411,height=857){
        val asset=PageAsset("b".repeat(32),1200,1600)
        val fixture=Workspace().createFolder("Identitas").addDocument(1,ImportedDocument("Foto uji",listOf(asset)),"2027-01-01").copy(theme=ThemeMode.Dark)
        val store=MemoryStore(fixture)
        val services=object:PlatformServices by FakeServices{
            override val motionEnabled=true
            override val supportsFiles=true
            override suspend fun loadPage(asset:PageAsset,thumbnail:Boolean)=ImageBitmap(300,400)
        }
        setContent{MarkvacyApp(store,services)}
        onNodeWithTag("folder-1").performClick()
        onNodeWithText("Foto uji").performClick()
        val dock=onNodeWithTag("editorDock").fetchSemanticsNode().boundsInRoot
        val canvas=onNodeWithTag("editorCanvas").fetchSemanticsNode().boundsInRoot
        mainClock.autoAdvance=false
        repeat(3){
            onNodeWithTag("editorContent").performClick()
            mainClock.advanceTimeBy(280)
            onNodeWithTag("editorInspector").assertExists()
            onNodeWithTag("editorContent").performClick()
            mainClock.advanceTimeBy(90)
            val slot=onNodeWithTag("editorInspectorSlot",useUnmergedTree=true).fetchSemanticsNode().boundsInRoot
            assertTrue(slot.bottom<=dock.top+1f)
            assertEquals(dock,onNodeWithTag("editorDock").fetchSemanticsNode().boundsInRoot)
            mainClock.advanceTimeBy(150)
            onNodeWithTag("editorInspector").assertDoesNotExist()
            assertEquals(canvas,onNodeWithTag("editorCanvas").fetchSemanticsNode().boundsInRoot)
        }
        // Reverse an unfinished close, then switch tab mid-animation.
        onNodeWithTag("editorContent").performClick()
        mainClock.advanceTimeBy(80)
        onNodeWithTag("editorContent").performClick()
        mainClock.advanceTimeBy(40)
        onNodeWithTag("editorStyle").performClick()
        mainClock.advanceTimeBy(280)
        onNodeWithTag("editorInspector").assertExists()
        onNodeWithText("Tampilan watermark").assertExists()
        assertEquals(dock,onNodeWithTag("editorDock").fetchSemanticsNode().boundsInRoot)
        onNodeWithTag("editorStyle").performClick()
        mainClock.advanceTimeBy(240)
        onNodeWithTag("editorInspector").assertDoesNotExist()
        assertEquals(canvas,onNodeWithTag("editorCanvas").fetchSemanticsNode().boundsInRoot)
        mainClock.autoAdvance=true
        snapshot(captureToImage(),"35-inspector-reclaimed")
    }
    @Test fun keyboardImeNextDoneAndOutsideTapKeepDraft()=runDesktopComposeUiTest(width=411,height=857){
        val store=MemoryStore(Workspace().addSamples())
        setContent{MarkvacyApp(store,FakeServices)}
        onNodeWithTag("search").performClick()
        onNodeWithTag("searchInput").performTextInput("identitas")
        onNodeWithTag("searchInput").performImeAction()
        onNodeWithTag("searchInput").assertIsNotFocused()
        onNodeWithTag("searchInput").assertTextContains("identitas")
        onNodeWithTag("cancelSearch").performClick()
        onNodeWithTag("add").performClick()
        onNodeWithText("Buat folder").performClick()
        onNodeWithTag("folderName").performTextInput("IME fixture")
        onNodeWithTag("folderName").performImeAction()
        onNodeWithTag("folderName").assertIsNotFocused()
        onNodeWithTag("folderName").assertTextContains("IME fixture")
        onNodeWithContentDescription("Tutup formulir").performClick()
        onNodeWithTag("folder-1").performClick()
        onNodeWithTag("document-"+Workspace().addSamples().folders.first().documents.first().id).performClick()
        onNodeWithTag("editorContent").performClick()
        onNodeWithTag("purpose").performTextClearance()
        onNodeWithTag("purpose").performTextInput("Verifikasi")
        onNodeWithTag("purpose").performImeAction()
        onNodeWithTag("recipient").assertIsFocused().performTextInput("Instansi uji")
        onNodeWithTag("recipient").performImeAction()
        onNodeWithTag("recipient").assertIsNotFocused()
        onNodeWithTag("purpose").assertTextContains("Verifikasi")
        onNodeWithTag("recipient").performTouchInput{click(center)}
        onNodeWithTag("recipient").assertIsFocused()
        onNodeWithText("Isi watermark").performTouchInput{click(center)}
        onNodeWithTag("recipient").assertIsNotFocused().assertTextContains("Instansi uji")
        snapshot(captureToImage(),"36-ime-draft")
    }
    @Test fun passwordNextDoneDoesNotCommit()=runDesktopComposeUiTest(width=411,height=857){
        val asset=PageAsset("c".repeat(32),800,1200)
        val fixture=Workspace().createFolder("Privat").addDocument(1,ImportedDocument("Kunci uji",listOf(asset)),"2027-01-01")
        val store=MemoryStore(fixture)
        val services=object:PlatformServices by FakeServices {
            override val supportsVault=true
            override val supportsFiles=true
            override suspend fun loadPage(asset:PageAsset,thumbnail:Boolean)=ImageBitmap(80,120)
        }
        setContent{MarkvacyApp(store,services)}
        onNodeWithTag("folder-1").performClick()
        onNodeWithTag("document-"+fixture.folders.first().documents.first().id).performTouchInput{longClick()}
        onNodeWithText("Lainnya").performClick()
        onNodeWithText("Kunci").performClick()
        onNodeWithTag("password").performTextInput("fixture-only-123")
        onNodeWithTag("password").performImeAction()
        onNodeWithTag("confirmPassword").assertIsFocused().performTextInput("fixture-only-123")
        onNodeWithTag("confirmPassword").performImeAction()
        onNodeWithTag("confirmPassword").assertIsNotFocused()
        assertTrue(!WorkspaceCodec.decode(store.raw!!).folders.first().documents.first().isLocked)
    }
    @Test fun folderEntryAnimatesThenSettlesWithoutRelayout()=runDesktopComposeUiTest(width=411,height=857){
        // The same pose functions used by Canvas: individual papers stagger, then return exactly to rest.
        assertEquals(0f,paperEntryLift(paperEntryPhase(0f,0)))
        assertTrue(paperEntryLift(paperEntryPhase(.40f,0))>.99f)
        assertEquals(0f,paperEntryLift(paperEntryPhase(.10f,2)))
        assertTrue(paperEntryLift(paperEntryPhase(.55f,2))>.8f)
        repeat(3){i->assertEquals(1f,paperEntryPhase(1f,i));assertEquals(0f,paperEntryLift(paperEntryPhase(1f,i)))}
        val store=MemoryStore(Workspace().addSamples().copy(theme=ThemeMode.Dark))
        val services=object:PlatformServices by FakeServices{override val motionEnabled=true}
        setContent{MarkvacyApp(store,services)}
        val folder=onNodeWithTag("folder-1")
        val bounds=folder.fetchSemanticsNode().boundsInRoot
        folder.performClick()
        onNodeWithContentDescription("Kembali").assertExists().performClick()
        folder.assertExists()
        waitForIdle()
        assertEquals(bounds,folder.fetchSemanticsNode().boundsInRoot)
        snapshot(captureToImage(),"37-folder-entry-settled")
    }
    @Test fun typographySlidersPreviewApplyCancelAndReset()=runDesktopComposeUiTest(width=411,height=857){
        val initial=Workspace().addSamples()
        val store=MemoryStore(initial)
        setContent { MarkvacyApp(store,FakeServices) }
        fun open(){onNodeWithTag("more").performClick();onNodeWithText("Tipografi").performScrollTo().performClick()}
        open()
        onNodeWithTag("uiFontSizeSlider").performScrollTo().performSemanticsAction(SemanticsActions.SetProgress){it(85f)}
        onNodeWithTag("uiFontWeightSlider").performScrollTo().performSemanticsAction(SemanticsActions.SetProgress){it(50f)}
        onNodeWithText("85%").assertExists()
        onNodeWithText("Normal").assertExists()
        snapshot(captureToImage(),"44-typography-compact")
        assertEquals(initial,WorkspaceCodec.decode(store.raw!!))
        onNodeWithText("Terapkan").performScrollTo().performClick()
        waitUntil(timeoutMillis=5000){WorkspaceCodec.decode(store.raw!!).uiFontSize==85}
        val changed=WorkspaceCodec.decode(store.raw!!)
        assertEquals(50,changed.uiFontWeight)
        assertEquals(initial.folders,changed.folders)
        open()
        onNodeWithText("85%").assertExists()
        onNodeWithTag("uiFontSizeSlider").performScrollTo().performSemanticsAction(SemanticsActions.SetProgress){it(100f)}
        onNodeWithText("100%").assertExists()
        snapshot(captureToImage(),"45-typography-max")
        onNodeWithText("Batal").performScrollTo().performClick()
        assertEquals(85,WorkspaceCodec.decode(store.raw!!).uiFontSize)
        open()
        onNodeWithText("Reset ke 90% · Ikuti sistem").performScrollTo().performClick()
        onNodeWithText("90%").assertExists()
        onNodeWithText("Terapkan").performScrollTo().performClick()
        waitUntil(timeoutMillis=5000){WorkspaceCodec.decode(store.raw!!).uiFontSize==90}
        assertEquals(100,WorkspaceCodec.decode(store.raw!!).uiFontWeight)
    }
    @Test fun typographyAdjustmentOnlyChangesUiWeightWhenExplicit(){
        assertEquals(600,UiTypography(100,100,120).weight(TypeRole.Navigation).weight)
        assertEquals(480,UiTypography(100,50,120).weight(TypeRole.Navigation).weight)
        assertEquals(380,UiTypography(100,0,120).weight(TypeRole.Navigation).weight)
        assertEquals(400,UiTypography(100,100,120).weight(TypeRole.Body).weight)
        assertEquals(280,UiTypography(100,50,120).weight(TypeRole.Body).weight)
        assertEquals(1f,UiTypography(100).scale)
        assertEquals(.85f,UiTypography(85).scale)
    }
    @Test fun semanticTypographyRolesHaveExplicitLeading(){
        assertEquals(20.sp,TypeRole.PageTitle.size)
        assertEquals(25.sp,TypeRole.PageTitle.leading)
        assertEquals(18.sp,TypeRole.SheetTitle.size)
        assertEquals(16.sp,TypeRole.Navigation.size)
        assertEquals(16.sp,TypeRole.Body.size)
        assertEquals(21.sp,TypeRole.Body.leading)
        assertEquals(14.sp,TypeRole.Label.size)
        assertEquals(16.sp,TypeRole.Headline.size)
        assertEquals(13.sp,TypeRole.Description.size)
        assertEquals(13.sp,TypeRole.Breadcrumb.size)
        assertEquals(14.sp,TypeRole.Action.size)
        assertEquals(13.sp,TypeRole.Metadata.size)
        assertEquals(12.sp,TypeRole.Dock.size)
        assertEquals(TypeRole.Dock.leading,TypeRole.DockActive.leading)
        TypeRole.entries.forEach{assertTrue(it.leading.value>it.size.value)}
    }
    @Test fun compactTypographyAt130Percent()=runDesktopComposeUiTest(width=360,height=720){
        val store=MemoryStore(Workspace().addSamples().copy(theme=ThemeMode.Dark))
        setContent{
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density,1.3f)){MarkvacyApp(store,FakeServices)}
        }
        val top=onNodeWithTag("topBar").fetchSemanticsNode().boundsInRoot
        onNodeWithTag("folder-1").performClick()
        assertEquals(top,onNodeWithTag("topBar").fetchSemanticsNode().boundsInRoot)
        onNodeWithTag("document-2").performClick()
        assertEquals(top,onNodeWithTag("topBar").fetchSemanticsNode().boundsInRoot)
        onNodeWithTag("editorContent").performClick()
        onNodeWithTag("purpose").performScrollTo().assertIsDisplayed()
        onNodeWithTag("recipient").performScrollTo().assertIsDisplayed()
        snapshot(captureToImage(),"38-type-130-editor")
        onNodeWithTag("editorResult").performClick()
        onNodeWithTag("format-PDF").performScrollTo().assertIsDisplayed()
        assertEquals(onNodeWithTag("format-PDF").fetchSemanticsNode().boundsInRoot.height,onNodeWithTag("format-ZIP").fetchSemanticsNode().boundsInRoot.height)
        assertTrue(onNodeWithTag("editorCanvas").fetchSemanticsNode().boundsInRoot.height>24f)
        snapshot(captureToImage(),"39-type-130-result")
    }
    @Test fun largeTypographyEditorAndFormsAt200Percent()=runDesktopComposeUiTest(width=411,height=857){
        val asset=PageAsset("d".repeat(32),1200,1600)
        val fixture=Workspace().createFolder("Dokumen dengan nama sangat panjang").addDocument(1,ImportedDocument("Dokumen panjang untuk aksesibilitas pengujian",listOf(asset)),"2027-01-01").copy(theme=ThemeMode.Dark)
        val store=MemoryStore(fixture)
        val services=object:PlatformServices by FakeServices{
            override val supportsFiles=true
            override fun today()="2027-01-01"
            override suspend fun loadPage(asset:PageAsset,thumbnail:Boolean)=ImageBitmap(300,400)
        }
        setContent{
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density,2f)){MarkvacyApp(store,services)}
        }
        val top=onNodeWithTag("topBar").fetchSemanticsNode().boundsInRoot
        onNodeWithTag("folder-1").performClick()
        assertEquals(top,onNodeWithTag("topBar").fetchSemanticsNode().boundsInRoot)
        onNodeWithTag("document-"+fixture.folders.first().documents.first().id).performClick()
        assertEquals(top,onNodeWithTag("topBar").fetchSemanticsNode().boundsInRoot)
        val dock=onNodeWithTag("editorDock").fetchSemanticsNode().boundsInRoot
        onNodeWithTag("editorContent").performClick()
        onNodeWithTag("purpose").performScrollTo().performTextInput("Verifikasi")
        onNodeWithTag("purpose").performImeAction()
        onNodeWithTag("recipient").performScrollTo().performTextInput("Instansi")
        onNodeWithTag("recipient").performImeAction()
        onNodeWithTag("recipient").assertIsNotFocused()
        assertEquals(dock,onNodeWithTag("editorDock").fetchSemanticsNode().boundsInRoot)
        assertTrue(onNodeWithTag("editorCanvas").fetchSemanticsNode().boundsInRoot.height>24f)
        snapshot(captureToImage(),"40-type-200-editor")
        onNodeWithTag("editorStyle").performClick()
        onNodeWithText("Font watermark").performScrollTo().assertIsDisplayed()
        onNodeWithText("Warna",substring=false).performScrollTo().performClick()
        onNodeWithText("Kustom").performScrollTo().assertIsDisplayed()
        onNodeWithTag("editorResult").performClick()
        onNodeWithTag("format-PDF").performScrollTo().performClick()
        assertEquals(onNodeWithTag("format-PDF").fetchSemanticsNode().boundsInRoot.height,onNodeWithTag("format-ZIP").fetchSemanticsNode().boundsInRoot.height)
        assertEquals(dock,onNodeWithTag("editorDock").fetchSemanticsNode().boundsInRoot)
        snapshot(captureToImage(),"41-type-200-result")
        onNodeWithTag("saveSample").performClick()
        onNodeWithTag("saveSample").assertIsNotEnabled()
        assertEquals("Verifikasi",WorkspaceCodec.decode(store.raw!!).folders.first().documents.first().watermark.purpose)
    }
    @Test fun largeTypographyScanAndCreateAt200Percent()=runDesktopComposeUiTest(width=411,height=857){
        val store=MemoryStore(Workspace().addSamples())
        val services=object:PlatformServices by FakeServices{override val supportsFiles=true}
        setContent{
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density,2f)){MarkvacyApp(store,services)}
        }
        onNodeWithTag("add").performClick()
        onNodeWithText("Buat folder").performScrollTo().performClick()
        onNodeWithTag("folderName").performScrollTo().performTextInput("Folder aksesibel")
        onNodeWithTag("folderName").performImeAction()
        onNodeWithTag("submitFolder").performScrollTo().assertIsDisplayed()
        snapshot(captureToImage(),"42-type-200-create")
        onNodeWithContentDescription("Tutup formulir").performClick()
        onNodeWithContentDescription("Scan").performScrollTo().performClick()
        onNodeWithText("Kartu ID (2 sisi)").performScrollTo().performClick()
        onNodeWithText("Siapkan kartu identitasmu").assertExists()
        onNodeWithTag("scanCamera").performScrollTo().assertIsDisplayed()
        onNodeWithTag("scanPhotos").performScrollTo().assertIsDisplayed()
        snapshot(captureToImage(),"43-type-200-scan")
        onNodeWithContentDescription("Tutup scan").performClick()
        onNodeWithTag("scanLanding").assertDoesNotExist()
    }
    @Test fun invalidPersistenceAndDuplicateRecovery()=runDesktopComposeUiTest(width=360,height=720) {
        val store=MemoryStore().apply{raw="invalid"}
        setContent { MarkvacyApp(store,FakeServices) }
        onNodeWithText("Koleksi gagal dimuat").assertExists()
        store.raw=WorkspaceCodec.encode(Workspace().createFolder("Uji"))
        onNodeWithText("Coba lagi").performClick()
        onNodeWithTag("add").performClick()
        onNodeWithText("Buat folder").performClick()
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
