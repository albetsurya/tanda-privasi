package id.askstudio.markvacy

import android.animation.ValueAnimator
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.os.Handler
import android.os.HandlerThread
import android.view.FrameMetrics
import android.view.Window
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import markvacy.*
import androidx.compose.ui.graphics.ImageBitmap
import markvacy.MarkvacyApp
import markvacy.PlatformServices
import markvacy.WorkspaceStore
import kotlin.math.ceil

class MainActivity : ComponentActivity() {
    private lateinit var services: AndroidServices
    private lateinit var storage: AndroidPermanentStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        services = AndroidServices(this)
        storage = AndroidPermanentStore(this)
        setContent { MarkvacyApp(storage, services) }
    }
    override fun onStart() {
        super.onStart()
        if (::services.isInitialized) services.onForeground()
    }
    override fun onTrimMemory(level:Int) {
        super.onTrimMemory(level)
        if (::services.isInitialized) services.clearPreviews()
    }
    override fun onDestroy() {
        if (::services.isInitialized) services.close()
        if (::storage.isInitialized) storage.close()
        super.onDestroy()
    }
}

private class AndroidServices(private val activity:MainActivity):PlatformServices {
    private val files=AndroidFiles(activity)
    private val update=NativeUpdate(activity)
    override val supportsUpdates=true
    private val foreground=MutableStateFlow(0L)
    override val updateForegroundEvents=foreground
    private val updateCheckLock=Mutex()
    private val updateCadence=UpdateCheckCadence()
    fun onForeground(){foreground.value=foreground.value+1}
    override fun installedVersion()=update.installedVersion()
    override suspend fun checkAutomaticUpdate():UpdateInfo?=updateCheckLock.withLock {
        if(!updateCadence.claim(SystemClock.elapsedRealtime()))null else update.check()
    }
    override suspend fun checkUpdate()=updateCheckLock.withLock {
        updateCadence.claim(SystemClock.elapsedRealtime(),manual=true)
        update.check()
    }
    override suspend fun downloadUpdate(info:UpdateInfo,onProgress:(String)->Unit)=update.download(info,onProgress)
    override val supportsFiles=true
    override fun today()=files.date()
    override suspend fun importDocument(kind:ImportKind,onProgress:(String)->Unit)=files.import(kind,onProgress)
    override suspend fun loadPage(asset:PageAsset,thumbnail:Boolean)=files.load(asset,thumbnail)
    override suspend fun exportDocument(doc:SampleDocument,recipe:SampleWatermark,format:OutputFormat,page:Int,onProgress:(String)->Unit)=files.export(doc,recipe,format,page,onProgress)
    override suspend fun shareDocuments(docs:List<SampleDocument>,onProgress:(String)->Unit)=files.share(docs,onProgress)
    override suspend fun cropPage(asset:PageAsset,left:Float,top:Float,right:Float,bottom:Float)=files.crop(asset,left,top,right,bottom)
    override suspend fun cleanupUnreferenced(workspace:Workspace)=files.prune(workspace)
    override suspend fun perspectivePage(asset:PageAsset,corners:FloatArray,filter:Int)=files.perspective(asset,corners,filter)
    override suspend fun detectPage(asset:PageAsset)=files.detect(asset)
    override suspend fun compressPdf(doc:SampleDocument,target:Int,onProgress:(String)->Unit)=files.compress(doc,target,onProgress)
    override val supportsVault=true
    override val supportsOcr=true
    override suspend fun recognizeText(doc:SampleDocument,onProgress:(String)->Unit)=files.ocr(doc,onProgress)
    override suspend fun backupDocuments(docs:List<SampleDocument>,password:String,onProgress:(String)->Unit)=files.backup(docs,password,onProgress)
    override suspend fun restoreDocuments(password:String,onProgress:(String)->Unit)=files.restore(password,onProgress)
    override suspend fun lockDocuments(docs:List<SampleDocument>,password:String,onProgress:(String)->Unit)=files.lock(docs,password,onProgress)
    override suspend fun unlockDocument(doc:SampleDocument,password:String,onProgress:(String)->Unit)=files.unlock(doc,password,onProgress)
    private var probe:FrameProbe?=null
    private var lastAppearance:Boolean?=null
    override val motionEnabled:Boolean get() = if(Build.VERSION.SDK_INT>=26) ValueAnimator.areAnimatorsEnabled() else true
    override val frameProbeAvailable:Boolean get()=true
    override val systemFontWeightAdjustment:Int get()=if(Build.VERSION.SDK_INT>=31)activity.resources.configuration.fontWeightAdjustment.takeUnless{it==Int.MAX_VALUE}?:0 else 0
    override fun setAppearance(dark:Boolean) {
        if (lastAppearance==dark) return
        lastAppearance=dark
        val controller=WindowCompat.getInsetsController(activity.window,activity.window.decorView)
        controller.isAppearanceLightStatusBars=!dark
        controller.isAppearanceLightNavigationBars=!dark
    }
    override fun startFrameProbe(){
        close();probe=FrameProbe(activity.window,installedVersion()).also { it.start() }
    }
    override fun finishFrameProbe():String{
        val sampler=probe?:return "Belum ada perekaman."
        probe=null
        val report=sampler.finish()
        val fontAdjustment=if(Build.VERSION.SDK_INT>=31)activity.resources.configuration.fontWeightAdjustment else 0
        return report+"\nPenyesuaian ketebalan font sistem: "+(if(fontAdjustment==Int.MAX_VALUE)"default" else fontAdjustment.toString())+"\nSkala font sistem: "+activity.resources.configuration.fontScale
    }
    override fun copyText(text:String) {
        (activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Markvacy Native",text))
    }
    fun clearPreviews(){files.clearPreviews()}
    fun close(){clearPreviews();probe?.stop();probe=null}
}

private class FrameProbe(private val window:Window,private val version:String) {
    private val handlerThread=HandlerThread("MarkvacyNativeFrameProbe")
    private val total=ArrayList<Long>(1000)
    private val gpu=ArrayList<Long>(1000)
    private var deadlineCount=0
    private var missed=0
    private var dropped=0
    private var running=false
    private val deadline=System.nanoTime()+90_000_000_000L
    private val listener=Window.OnFrameMetricsAvailableListener { _,metrics,drop -> record(metrics,drop) }
    fun start(){
        handlerThread.start()
        synchronized(this){running=true}
        window.addOnFrameMetricsAvailableListener(listener,Handler(handlerThread.looper))
    }
    @Synchronized private fun record(metrics:FrameMetrics,drop:Int){
        if(!running||total.size>=4000||System.nanoTime()>deadline)return
        dropped += drop.coerceAtLeast(0)
        if(metrics.getMetric(FrameMetrics.FIRST_DRAW_FRAME)==1L)return
        val t=metrics.getMetric(FrameMetrics.TOTAL_DURATION)
        if(t<0)return
        total.add(t)
        if(Build.VERSION.SDK_INT>=31){
            val g=metrics.getMetric(FrameMetrics.GPU_DURATION);if(g>=0)gpu.add(g)
            val d=metrics.getMetric(FrameMetrics.DEADLINE)
            if(d>0){deadlineCount++;if(t>=d)missed++}
        }
    }
    fun stop(){
        synchronized(this){running=false}
        try { window.removeOnFrameMetricsAvailableListener(listener) } catch(_:IllegalArgumentException){}
        handlerThread.quitSafely()
    }
    fun finish():String{
        stop()
        synchronized(this){
            fun ms(value:Long)=String.format(java.util.Locale.US,"%.1f",value/1e6)
            fun p95(list:List<Long>):String=if(list.isEmpty())"-" else ms(list.sorted()[(ceil(list.size*.95).toInt()-1).coerceIn(0,list.lastIndex)])
            return buildString {
                appendLine("Markvacy Native $version")
                appendLine("Android ${Build.VERSION.RELEASE} | Compose, tanpa WebView")
                appendLine("Window FrameMetrics (bukan FPS presentasi)")
                appendLine("Frame: ${total.size} | callback terlewat: $dropped")
                appendLine("Durasi p95: ${p95(total)} ms | maks: ${total.maxOrNull()?.let(::ms)?:"-"} ms")
                appendLine("GPU p95: ${p95(gpu)} ms")
                appendLine("Durasi >25 ms: ${total.count{it>25_000_000}}")
                appendLine("Deadline miss: ${if(deadlineCount>0)"$missed/$deadlineCount" else "-"}")
            }
        }
    }
}
