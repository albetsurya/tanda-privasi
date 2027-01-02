package markvacy

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontSynthesis
import org.jetbrains.compose.resources.Font
import markvacy.resources.Res
import markvacy.resources.inter_regular
import markvacy.resources.inter_medium
import markvacy.resources.inter_semibold
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collect
import androidx.compose.ui.zIndex
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlin.math.roundToInt
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.max

private data class Palette(val bg:Color,val panel:Color,val secondary:Color,val text:Color,val muted:Color,val line:Color,val accent:Color,val primary:Color,val selected:Color,val danger:Color)
private val light=Palette(Color(0xFFF2F5F6),Color.White,Color(0xFFF1F3F4),Color(0xFF1D1D1F),Color(0xFF6E6E73),Color(0xFFD8DDDD),Color(0xFF176F58),Color(0xFF146B53),Color(0xFFDDEDE7),Color(0xFFBA3030))
private val dark=Palette(Color(0xFF121516),Color(0xFF202424),Color(0xFF2A2F2F),Color(0xFFF5F5F7),Color(0xFFA1A1A6),Color(0xFF414747),Color(0xFF68D8B6),Color(0xFF146B53),Color(0xFF29443B),Color(0xFFFF918A))
private val LocalPalette=staticCompositionLocalOf { light }
private val LocalMotion=staticCompositionLocalOf { true }
private val PageInset=16.dp
private val NavTop=12.dp
// Every screen shares the same compact navigation geometry; large type gets room for two lines.
private val NavHeight:Dp
    @Composable get()=maxOf(54.dp,with(LocalDensity.current){uiLeading(TypeRole.Navigation).toDp()+uiLeading(TypeRole.Metadata).toDp()+8.dp})
private val LargeType:Boolean
    @Composable get()=LocalDensity.current.fontScale*LocalUiTypography.current.scale>=1.35f
private val DockMinWidth:Dp
    @Composable get()=maxOf(65.dp,with(LocalDensity.current){(uiSize(TypeRole.Dock)*5.6f).toDp()+12.dp})
private val SaveWidth:Dp
    @Composable get()=maxOf(72.dp,with(LocalDensity.current){(uiSize(TypeRole.Action)*3.4f).toDp()+20.dp})
private val NavControl=44.dp
private val NavGap=8.dp
private val DockInset=12.dp
private val IconSize=22.dp
private val MenuIconSize=20.dp
/** Semantic text specifications in sp. UI and document rendering intentionally have separate typography. */
internal enum class TypeRole(val size:TextUnit,val leading:TextUnit,val weight:FontWeight){
    PageTitle(20.sp,25.sp,FontWeight.SemiBold),
    SheetTitle(18.sp,23.sp,FontWeight.SemiBold),
    Navigation(16.sp,21.sp,FontWeight.SemiBold),
    Headline(16.sp,21.sp,FontWeight.Medium),
    Body(16.sp,21.sp,FontWeight.Normal),
    Description(13.sp,18.sp,FontWeight.Normal),
    Label(14.sp,19.sp,FontWeight.Medium),
    Action(14.sp,19.sp,FontWeight.Medium),
    Breadcrumb(13.sp,18.sp,FontWeight.Medium),
    Metadata(13.sp,18.sp,FontWeight.Normal),
    Error(13.sp,18.sp,FontWeight.Medium),
    Data(13.sp,18.sp,FontWeight.Medium),
    Dock(12.sp,16.sp,FontWeight.Normal),
    DockActive(12.sp,16.sp,FontWeight.Medium)
}
private val LocalUiFont=staticCompositionLocalOf<FontFamily>{FontFamily.SansSerif}
internal data class UiTypography(val sizePercent:Int=90,val weightPercent:Int=100,val systemAdjustment:Int=0){
    val scale get()=sizePercent/100f
    fun weight(role:TypeRole):FontWeight{
        // Maximum preserves platform accessibility weight. A lower weight is explicit, app-only.
        val positive=systemAdjustment.coerceIn(0,900)
        val reduction=if(weightPercent>=50)positive*(100-weightPercent)/50
            else positive+(50-weightPercent)*2
        return FontWeight((role.weight.weight-reduction).coerceIn(1,1000))
    }
}
private val LocalUiTypography=compositionLocalOf{UiTypography()}
@Composable private fun uiSize(role:TypeRole)=role.size*LocalUiTypography.current.scale
@Composable private fun uiLeading(role:TypeRole)=role.leading*LocalUiTypography.current.scale
// Observe taps without consuming them or shifting layout before a button receives its click.
private class InputTarget(val registry:InputFocus?) {
    var bounds=Rect.Zero; var finish:()->Unit={}
    fun focus(value:Boolean){if(value)registry?.active=this else registry?.let{if(it.active===this)it.active=null}}
}
private class InputFocus { var active:InputTarget?=null }
private val LocalInputFocus=staticCompositionLocalOf<InputFocus?>{null}
@Composable private fun Modifier.outsideInputTap():Modifier {
    val registry=LocalInputFocus.current?:return this
    val coords=remember{arrayOfNulls<LayoutCoordinates>(1)}
    return onGloballyPositioned{coords[0]=it}.pointerInput(registry){
        awaitEachGesture {
            val down=awaitFirstDown(requireUnconsumed=false,pass=PointerEventPass.Initial)
            val target=registry.active
            val rootPoint=coords[0]?.takeIf{it.isAttached}?.localToRoot(down.position)
            val outside=target!=null&&rootPoint!=null&&!target.bounds.contains(rootPoint)
            var tap=true
            do {
                val event=awaitPointerEvent(PointerEventPass.Final)
                val change=event.changes.firstOrNull{it.id==down.id}
                if(change==null||event.changes.count{it.pressed}>1){tap=false;break}
                if((change.position-down.position).getDistance()>viewConfiguration.touchSlop)tap=false
                if(!change.pressed){
                    if(tap&&outside&&registry.active===target)target?.finish?.invoke()
                    break
                }
            }while(true)
        }
    }
}
@Composable private fun rememberInputTarget(finish:()->Unit):InputTarget{
    val registry=LocalInputFocus.current
    val target=remember(registry){InputTarget(registry)}
    val latest by rememberUpdatedState(finish)
    SideEffect{
        target.finish={latest()}
    }
    DisposableEffect(registry,target){onDispose{registry?.let{if(it.active===target)it.active=null}}}
    return target
}
@Composable private fun uiType(role:TypeRole)=TextStyle(
    fontFamily=LocalUiFont.current,fontSize=uiSize(role),lineHeight=uiLeading(role),fontWeight=LocalUiTypography.current.weight(role),fontSynthesis=FontSynthesis.None,letterSpacing=0.sp
)
@Composable private fun markvacyTypography()=Typography(
    displayLarge=uiType(TypeRole.PageTitle),displayMedium=uiType(TypeRole.PageTitle),displaySmall=uiType(TypeRole.PageTitle),
    headlineLarge=uiType(TypeRole.PageTitle),headlineMedium=uiType(TypeRole.SheetTitle),headlineSmall=uiType(TypeRole.SheetTitle),
    titleLarge=uiType(TypeRole.SheetTitle),titleMedium=uiType(TypeRole.Navigation),titleSmall=uiType(TypeRole.Label),
    bodyLarge=uiType(TypeRole.Body),bodyMedium=uiType(TypeRole.Description),bodySmall=uiType(TypeRole.Metadata),
    labelLarge=uiType(TypeRole.Action),labelMedium=uiType(TypeRole.Data),labelSmall=uiType(TypeRole.Dock)
)

private enum class Overlay { None, Menu, Source, Create, Rename, Appearance, Typography, Layout, PdfTools, PdfTarget, ImportFolder, SelectionMore, Move, Tag, RenameDocument, Privacy, Order, Backup, Restore, Lock, Unlock, Compress, Ocr, Update, Delete, Probe, Discard, Merge }
private data class Route(val folder:Long?=null,val document:Long?=null,val trash:Boolean=false) {
    val depth get()=if(document!=null)2 else if(folder!=null||trash)1 else 0
}
private fun Overlay.isPopover()=this==Overlay.Menu||this==Overlay.Appearance
private fun Overlay.isCreateMenu()=this==Overlay.Source||this==Overlay.Create
private fun Overlay.isForm()=this in listOf(Overlay.Source,Overlay.Create,Overlay.Rename,Overlay.Typography,Overlay.Layout,Overlay.PdfTools,Overlay.PdfTarget,Overlay.ImportFolder,Overlay.SelectionMore,Overlay.Move,Overlay.Tag,Overlay.RenameDocument,Overlay.Privacy,Overlay.Order,Overlay.Backup,Overlay.Restore,Overlay.Lock,Overlay.Unlock,Overlay.Compress,Overlay.Ocr,Overlay.Update)
private fun Overlay.isInline()=isPopover()||isForm()
private fun <T> spatialSpring(motion:Boolean,stiffness:Float=650f):FiniteAnimationSpec<T> =
    if(motion) spring(dampingRatio=1f,stiffness=stiffness) else snap()

@Composable
fun MarkvacyApp(store:WorkspaceStore, services:PlatformServices) {
    var pendingUpdate by remember(services){mutableStateOf<UpdateInfo?>(null)}
    var handledVersion by remember(services){mutableLongStateOf(0L)}
    LaunchedEffect(services){
        if(services.supportsUpdates)services.updateForegroundEvents.collect{
            // Not part of the workspace loading path. Errors are intentionally silent;
            // the manual check still exposes errors and always retries.
            kotlinx.coroutines.delay(700)
            try{
                val found=services.checkAutomaticUpdate()
                if(found!=null&&found.versionCode>handledVersion&&(pendingUpdate==null||found.versionCode>=pendingUpdate!!.versionCode))pendingUpdate=found
            }catch(e:CancellationException){throw e}
            catch(_:Exception){}
        }
    }
    fun handled(info:UpdateInfo){
        handledVersion=maxOf(handledVersion,info.versionCode)
        if((pendingUpdate?.versionCode?:0L)<=handledVersion)pendingUpdate=null
    }
    if(store is PermanentWorkspaceStore){
        var ready by remember(store){mutableStateOf(false)}
        if(!ready){
            PermanentLibraryGate(store,services){ready=true}
            return
        }
    }
    MarkvacyCollection(store,services,pendingUpdate,::handled)
}

@Composable
private fun PermanentLibraryGate(store:PermanentWorkspaceStore,services:PlatformServices,onReady:()->Unit){
    var location by remember{mutableStateOf<PermanentLocation?>(null)}
    var password by remember{mutableStateOf("")}
    var again by remember{mutableStateOf("")}
    var protect by remember{mutableStateOf(true)}
    var rememberDevice by remember{mutableStateOf(true)}
    var status by remember{mutableStateOf<String?>(null)}
    var error by remember{mutableStateOf<String?>(null)}
    var busy by remember{mutableStateOf(true)}
    val scope=rememberCoroutineScope()
    val keyboard=LocalSoftwareKeyboardController.current
    val focus=LocalFocusManager.current
    val secondFocus=remember{FocusRequester()}
    val inputFocus=remember{InputFocus()}
    val darkMode=isSystemInDarkTheme()
    val p=if(darkMode)dark else light
    val uiFamily=FontFamily(Font(Res.font.inter_regular,FontWeight.Normal),Font(Res.font.inter_medium,FontWeight.Medium),Font(Res.font.inter_semibold,FontWeight.SemiBold))
    SideEffect{services.setAppearance(darkMode)}
    LaunchedEffect(store){
        try{
            location=store.knownLocation()
            if(location?.existing==true && store.autoUnlockLocation{message->scope.launch{if(busy)status=message}}) onReady()
        }
        catch(e:CancellationException){throw e}
        catch(_:Exception){error="Lokasi sebelumnya tidak tersedia. Pilih kembali folder koleksi."}
        finally{busy=false}
    }
    fun choose(){
        if(busy)return
        focus.clearFocus();keyboard?.hide()
        busy=true;error=null;status="Memilih folder…"
        scope.launch{
            try{
                val picked=store.chooseLocation()
                if(picked!=null){
                    location=picked;password="";again="";protect=true;rememberDevice=true
                    if(picked.existing && store.autoUnlockLocation{message->scope.launch{if(busy)status=message}}) onReady()
                }
            }catch(e:CancellationException){throw e}
            catch(e:Exception){error=e.message?:"Folder tidak dapat dibuka."}
            finally{busy=false;status=null}
        }
    }
    fun unlock(){
        val loc=location?:return
        val needsPassword=if(loc.existing)loc.requiresPassword else protect
        if(busy||(needsPassword&&(password.length<8||(!loc.existing&&password!=again))))return
        focus.clearFocus();keyboard?.hide()
        val secret=if(needsPassword)password else null;password="";again=""
        busy=true;error=null;status="Membuka koleksi…"
        scope.launch{
            try{store.unlockLocation(secret,needsPassword&&rememberDevice){message->scope.launch{if(busy)status=message}};onReady()}
            catch(e:CancellationException){throw e}
            catch(e:Exception){
                error=e.message?.takeIf{it.isNotBlank()&&it.length<160} ?: "Kata sandi salah atau koleksi tidak dapat diverifikasi."
            }finally{busy=false;status=null}
        }
    }
    CompositionLocalProvider(LocalPalette provides p,LocalContentColor provides p.text,LocalUiFont provides uiFamily,LocalInputFocus provides inputFocus,LocalMotion provides services.motionEnabled,LocalUiTypography provides UiTypography(90,50,services.systemFontWeightAdjustment)){
        MaterialTheme(typography=markvacyTypography(),colorScheme=if(darkMode)darkColorScheme(primary=p.accent,onPrimary=Color.White,surface=p.panel,onSurface=p.text,background=p.bg,onBackground=p.text)else lightColorScheme(primary=p.accent,onPrimary=Color.White,surface=p.panel,onSurface=p.text,background=p.bg,onBackground=p.text)){
            Box(Modifier.fillMaxSize().background(p.bg).safeDrawingPadding().imePadding().outsideInputTap()){
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal=24.dp,vertical=32.dp).align(Alignment.Center),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(16.dp)){
                    Text("Markvacy",style=uiType(TypeRole.PageTitle),color=p.accent)
                    Text("Penyimpanan permanen",style=uiType(TypeRole.PageTitle),textAlign=TextAlign.Center)
                    Text("Koleksi tetap tersimpan di HP setelah aplikasi dilepas. Tanpa akun dan tanpa server.",style=uiType(TypeRole.Body),color=p.muted,textAlign=TextAlign.Center)
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(p.panel).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                        Text("Lokasi penyimpanan",style=uiType(TypeRole.Label))
                        Text(location?.label?:"Pilih Dokumen; folder Markvacy dibuat otomatis.",style=uiType(TypeRole.Body),color=if(location==null)p.muted else p.text)
                        TextAction(if(location==null)"Pilih folder" else "Ganti folder",enabled=!busy,tag="permanentFolder"){choose()}
                        location?.let{loc->
                            if(!loc.existing){
                                Text("Perlindungan arsip",style=uiType(TypeRole.Label))
                                RadioOption("Dengan kata sandi",protect,!busy){protect=true}
                                Text("Disarankan untuk KTP dan dokumen pribadi.",style=uiType(TypeRole.Description),color=p.muted)
                                RadioOption("Tanpa kata sandi",!protect,!busy){protect=false;password="";again=""}
                                if(!protect)Text("File dapat dibaca oleh pihak yang memperoleh akses ke folder. Tidak ada perlindungan enkripsi mandiri.",style=uiType(TypeRole.Description),color=p.danger)
                            }
                            if((loc.existing&&loc.requiresPassword)||(!loc.existing&&protect)){
                                Text(if(loc.existing)"Kata sandi koleksi" else "Buat kata sandi koleksi",style=uiType(TypeRole.Label))
                                PasswordField(password,{if(!busy)password=it.take(256)},"permanentPassword",nextFocus=if(loc.existing)null else secondFocus)
                                if(!loc.existing){
                                    Text("Ulangi kata sandi",style=uiType(TypeRole.Label))
                                    PasswordField(again,{if(!busy)again=it.take(256)},"permanentPasswordConfirm",requester=secondFocus)
                                    Text("Minimal 8 karakter. Gunakan kata sandi yang kuat dan simpan dengan aman.",style=uiType(TypeRole.Description),color=p.muted)
                                }
                                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                                    Column(Modifier.weight(1f)){
                                        Text("Ingat perangkat ini",style=uiType(TypeRole.Label))
                                        Text("Tidak perlu memasukkan kata sandi setiap kali membuka aplikasi.",style=uiType(TypeRole.Description),color=p.muted)
                                    }
                                    Switch(rememberDevice,{rememberDevice=it},enabled=!busy,colors=SwitchDefaults.colors(checkedTrackColor=p.primary))
                                }
                            }
                        }
                    }
                    if(error!=null)Text(error!!,style=uiType(TypeRole.Error),color=p.danger,textAlign=TextAlign.Center)
                    if(busy){CircularProgressIndicator(Modifier.size(24.dp),color=p.accent,strokeWidth=2.dp);Text(status?:"Memeriksa lokasi…",style=uiType(TypeRole.Description),color=p.muted,textAlign=TextAlign.Center)}
                    location?.let{loc->
                        val needsPassword=if(loc.existing)loc.requiresPassword else protect
                        PrimaryButton(if(loc.existing)"Buka koleksi" else "Simpan & buka koleksi",!busy&&(!needsPassword||(password.length>=8&&(loc.existing||password==again))),tag="permanentUnlock"){unlock()}
                    }
                    Text("Setelah instal ulang, pilih folder yang sama. Kata sandi diperlukan hanya untuk koleksi yang dilindungi. Jangan hapus folder.",style=uiType(TypeRole.Description),color=p.muted,textAlign=TextAlign.Center)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MarkvacyCollection(store:WorkspaceStore, services:PlatformServices,availableUpdate:UpdateInfo?,onUpdateHandled:(UpdateInfo)->Unit) {
    var workspace by remember { mutableStateOf(Workspace()) }
    var loaded by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var route by remember { mutableStateOf(Route()) }
    var pendingRoute by remember { mutableStateOf<Route?>(null) }
    var overlay by remember { mutableStateOf(Overlay.None) }
    var selection by remember { mutableStateOf(setOf<Long>()) }
    var choosing by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var search by remember { mutableStateOf(false) }
    var input by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var noticeEpoch by remember{mutableIntStateOf(0)}
    var noticeFailed by remember{mutableStateOf(false)}
    var workEpoch by remember{mutableIntStateOf(0)}
    fun showNotice(message:String?,failed:Boolean=false){notice=message;noticeFailed=failed;noticeEpoch++}
    var measuring by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf("") }
    var workStatus by remember { mutableStateOf<String?>(null) }
    var autoScan by remember{mutableStateOf<Long?>(null)}
    var scanOpen by remember{mutableStateOf(false)}
    var scanIdMode by remember{mutableStateOf(false)}
    fun openScanner(){overlay=Overlay.None;scanIdMode=false;scanOpen=true}
    var pendingImport by remember { mutableStateOf<ImportKind>(ImportKind.File) }
    var destination by remember { mutableStateOf<Long?>(null) }
    var copyFiles by remember { mutableStateOf(false) }
    var layoutChoice by remember { mutableStateOf(CollectionLayout.List) }
    var draftUiSize by remember{mutableIntStateOf(90)}
    var draftUiWeight by remember{mutableIntStateOf(100)}
    var pdfChoice by remember { mutableIntStateOf(0) }
    var secret by remember{mutableStateOf("")}
    var secretAgain by remember{mutableStateOf("")}
    var vaultDoc by remember{mutableStateOf<SampleDocument?>(null)}
    var vaultFolder by remember{mutableStateOf<Long?>(null)}
    var compressTarget by remember{mutableIntStateOf(500_000)}
    var updateInfo by remember{mutableStateOf<UpdateInfo?>(null)}
    var ocrText by remember{mutableStateOf("")}
    var orderDoc by remember { mutableStateOf<SampleDocument?>(null) }
    var order by remember { mutableStateOf(listOf<Int>()) }
    var exportFormat by remember(route.document){mutableStateOf(OutputFormat.PNG)}
    var activePage by remember(route.document){mutableIntStateOf(0)}

    val selectedFolder=workspace.folders.find{it.id==route.folder}
    val selectedDoc=selectedFolder?.documents?.find{it.id==route.document&&!it.isLocked}
    val selectableIds=if(route.trash)workspace.trash.map{it.id}.toSet() else if(route.folder!=null)selectedFolder?.documents?.map{it.id}?.toSet().orEmpty() else workspace.folders.map{it.id}.toSet()
    val selectedDocuments=(if(route.trash)workspace.trash else selectedFolder?.documents.orEmpty()).filter{it.id in selection}
    val docSelection=route.folder!=null||route.trash

    var editDraft by remember(route.document){mutableStateOf(selectedDoc?.watermark?:SampleWatermark())}
    var editAssets by remember(route.document){mutableStateOf(selectedDoc?.assets.orEmpty())}
    LaunchedEffect(selectedDoc?.pages){if(selectedDoc!=null&&editAssets.size!=selectedDoc.pages)editAssets=selectedDoc.assets}
    val dirty=selectedDoc!=null&&(editDraft!=selectedDoc.watermark||editAssets!=selectedDoc.assets)
    val scope=rememberCoroutineScope()
    val keyboard=LocalSoftwareKeyboardController.current
    val focusManager=LocalFocusManager.current
    val isDark=when(workspace.theme){ThemeMode.System->isSystemInDarkTheme();ThemeMode.Light->false;ThemeMode.Dark->true}
    val p=if(isDark) dark else light
    val motion=services.motionEnabled
    val scanMotion=updateTransition(scanOpen,label="scanner modal")
    val scanShown=scanOpen||scanMotion.currentState
    val overlayMotion=updateTransition(overlay,label="overlay surface")
    val retainedOverlay=if(overlay!=Overlay.None)overlay else overlayMotion.currentState
    val blocksBackground=overlay!=Overlay.None || overlayMotion.currentState!=Overlay.None
    val scrimAlpha by overlayMotion.animateFloat({spatialSpring(motion,650f)},label="sheet scrim") {
        if(it.isForm()) .25f else 0f
    }
    val plusAngle by overlayMotion.animateFloat({spatialSpring(motion,850f)},label="add close rotation") {
        if(it==Overlay.Source||it==Overlay.Create)45f else 0f
    }
    LaunchedEffect(overlay,overlayMotion.currentState,pendingRoute) {
        // Selecting a newly created folder after the sheet has left prevents two competing page motions.
        if(overlay==Overlay.None&&overlayMotion.currentState==Overlay.None&&pendingRoute!=null){
            route=pendingRoute!!;pendingRoute=null
        }
    }
    val readyForUpdate=loaded&&loadError==null&&!busy&&!scanShown&&!choosing&&!search&&!measuring&&route==Route()&&pendingRoute==null&&!blocksBackground
    LaunchedEffect(availableUpdate,readyForUpdate){
        if(availableUpdate!=null&&readyForUpdate){
            updateInfo=availableUpdate
            onUpdateHandled(availableUpdate) // Show at most once per version per activity; manual remains available.
            overlay=Overlay.Update
        }
    }
    SideEffect { services.setAppearance(isDark) }
    LaunchedEffect(attempt) {
        loaded=false; loadError=null
        try {
            val raw=store.read()
            workspace=if(raw==null) Workspace().addSamples().also { store.write(WorkspaceCodec.encode(it)) } else WorkspaceCodec.decode(raw)
            runCatching{services.cleanupUnreferenced(workspace)}.onFailure{showNotice("Koleksi dapat dibuka, tetapi ada file sementara yang belum dibersihkan.",true)}
            loaded=true
        } catch(e:Exception) { loadError=e.message ?: "Koleksi gagal dimuat." }
    }
    LaunchedEffect(noticeEpoch) { if(notice!=null){ kotlinx.coroutines.delay(2300);notice=null } }
    fun close(){if(!busy){if(overlay.isForm()){focusManager.clearFocus();keyboard?.hide()};overlay=Overlay.None;error=null;secret="";secretAgain=""}}
    fun endSearch(){focusManager.clearFocus();keyboard?.hide();search=false;query=""}
    fun navigate(next:Route){endSearch();if(next.document!=autoScan)autoScan=null;scanOpen=false;route=next}
    fun back(){
        if(busy)return
        when{
            overlay!=Overlay.None -> close()
            scanOpen -> scanOpen=false
            choosing -> {choosing=false;selection=emptySet()}
            search -> endSearch()
            route.document!=null -> if(dirty)overlay=Overlay.Discard else navigate(route.copy(document=null))
            route.folder!=null||route.trash -> navigate(Route())
        }
    }
    fun change(update:(Workspace)->Workspace,cleanup:Boolean=false,done:(Workspace)->Unit={}){
        if(busy||!loaded)return
        busy=true; error=null;focusManager.clearFocus();keyboard?.hide()
        val epoch=++workEpoch
        val indicator=scope.launch{kotlinx.coroutines.delay(180);if(busy&&workEpoch==epoch)workStatus="Menyimpan perubahan…"}
        scope.launch {
            try {
                val next=update(workspace).validated()
                store.write(WorkspaceCodec.encode(next))
                workspace=next; if(cleanup)services.cleanupUnreferenced(next); done(next)
            } catch(e:CancellationException){throw e} catch(e:Exception) {
                error=e.message ?: "Perubahan tidak dapat disimpan."
                showNotice(error,true)
            } finally { indicator.cancel();busy=false;workStatus=null }
        }
    }
    fun openCreate(){input="";error=null;overlay=Overlay.Create}
    fun finishSelection(){choosing=false;selection=emptySet();overlay=Overlay.None}
    fun runWork(label:String,action:suspend (onProgress:(String)->Unit)->Unit){
        if(busy)return
        busy=true;error=null;focusManager.clearFocus();keyboard?.hide();workStatus=label
        val epoch=++workEpoch
        scope.launch {
            try{action{msg->scope.launch{if(busy&&workEpoch==epoch)workStatus=msg}}}
            catch(e:CancellationException){throw e}
            catch(e:Throwable){error=e.message?:"Aksi tidak dapat diselesaikan.";showNotice(error,true)}
            finally{busy=false;workStatus=null}
        }
    }
    fun importTo(kind:ImportKind,folderId:Long){
        overlay=Overlay.None
        runWork("Memilih dokumen…"){progress->
            val imported=services.importDocument(kind,progress)?:return@runWork
            try {
                val next=workspace.addDocument(folderId,imported,services.today()).validated()
                progress("Menyimpan dokumen asli…");store.write(WorkspaceCodec.encode(next));workspace=next
                finishSelection();autoScan=if(kind.isScan)next.nextId-1 else null;navigate(Route(folderId,next.nextId-1));showNotice("Dokumen diimpor.")
            }catch(e:Throwable){services.cleanupUnreferenced(workspace);throw e}
        }
    }
    fun pickImport(kind:ImportKind){
        if(!services.supportsFiles)return
        val f=route.folder
        if(f!=null&&!route.trash)importTo(kind,f) else {
            pendingImport=kind;destination=workspace.folders.firstOrNull()?.id;input="";overlay=Overlay.ImportFolder
        }
    }
    fun exportCurrent(doc:SampleDocument){
        runWork("Menyiapkan ekspor…"){progress->
            if(services.exportDocument(doc.copy(assets=editAssets),editDraft,exportFormat,activePage.coerceIn(0,doc.pages-1),progress))showNotice("Hasil tersimpan.")
        }
    }
    fun openDocument(folderId:Long,doc:SampleDocument){
        if(doc.isLocked){vaultDoc=doc;vaultFolder=folderId;secret="";secretAgain="";overlay=Overlay.Unlock}
        else navigate(Route(folderId,doc.id))
    }
    fun startVault(action:Overlay){secret="";secretAgain="";input=if(action==Overlay.Restore)"Pulihan Markvacy" else "";overlay=action}
    fun launchPdfTool(doc:SampleDocument){
        orderDoc=doc
        when(pdfChoice){
            1->{order=(0 until doc.pages).toList();overlay=Overlay.Order}
            2->{compressTarget=500_000;overlay=Overlay.Compress}
            3->{ocrText="";overlay=Overlay.Ocr}
        }
    }
    fun beginOrder(doc:SampleDocument){orderDoc=doc;order=(0 until doc.pages).toList();overlay=Overlay.Order}
    fun openMove(){destination=workspace.folders.firstOrNull{it.id!=route.folder}?.id;copyFiles=false;overlay=Overlay.Move}

    fun openRename(id:Long){selection=setOf(id);input=workspace.folders.find{it.id==id}?.name.orEmpty();error=null;overlay=Overlay.Rename}
    fun select(id:Long){
        selection=if(!choosing)setOf(id) else if(id in selection)selection-id else selection+id
        choosing=true;endSearch()
    }
    PlatformBackHandler(blocksBackground||scanOpen||choosing||search||route.folder!=null||route.trash){if(overlay!=Overlay.None)back() else if(!blocksBackground)back()}
    val uiFamily=FontFamily(Font(Res.font.inter_regular,FontWeight.Normal),Font(Res.font.inter_medium,FontWeight.Medium),Font(Res.font.inter_semibold,FontWeight.SemiBold))
    val inputFocus=remember{InputFocus()}
    CompositionLocalProvider(LocalPalette provides p, LocalMotion provides motion, LocalContentColor provides p.text,LocalUiFont provides uiFamily,LocalInputFocus provides inputFocus,LocalUiTypography provides UiTypography(workspace.uiFontSize,workspace.uiFontWeight,services.systemFontWeightAdjustment)) {
        MaterialTheme(typography=markvacyTypography(),colorScheme=if(isDark) darkColorScheme(primary=p.accent,onPrimary=Color.White,surface=p.panel,onSurface=p.text,background=p.bg,onBackground=p.text) else lightColorScheme(primary=p.accent,onPrimary=Color.White,surface=p.panel,onSurface=p.text,background=p.bg,onBackground=p.text)) {
            Box(Modifier.fillMaxSize().background(p.bg).safeDrawingPadding().outsideInputTap().onPreviewKeyEvent {
                if(it.type==KeyEventType.KeyDown&&it.key==Key.Escape&&(blocksBackground||scanOpen||choosing||search||route.folder!=null||route.trash)){if(overlay!=Overlay.None||!blocksBackground)back();true}else false
            }) {
                val floatAdd=loaded&&!scanShown&&!choosing&&route.document==null&&!route.trash
                val floatMore=loaded&&!scanShown&&!choosing&&!search
                Column(Modifier.fillMaxSize().then(if(blocksBackground||scanShown) Modifier.clearAndSetSemantics{} else Modifier)) {
                    Box(Modifier.fillMaxWidth().padding(start=PageInset,end=PageInset,top=NavTop).height(NavHeight).testTag("topBar"),contentAlignment=Alignment.Center){
                        if(search){
                            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(NavGap)){
                                CleanField(query,{query=it},if(route.folder==null)"Cari folder atau dokumen" else "Cari di folder ini",Modifier.weight(1f),tag="searchInput",clearTag="clearSearch",searchField=true,autoFocus=true,onDone={keyboard?.hide()})
                                TextAction("Batal",tag="cancelSearch",description="Tutup pencarian",horizontalPadding=6.dp){endSearch()}
                            }
                        } else Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(NavGap)){
                            Box(Modifier.size(NavControl).testTag("navLeading"),contentAlignment=Alignment.Center){
                                if(choosing||route.folder!=null||route.trash)CircleControl(if(choosing)"close" else "back",if(choosing)"Batal memilih" else "Kembali",onClick={back()})
                                else BrandMark()
                            }
                            if(choosing) Text("${selection.size} dipilih",Modifier.weight(1f),style=uiType(TypeRole.Navigation),maxLines=1,overflow=TextOverflow.Ellipsis)
                            else AnimatedContent(targetState=route,modifier=Modifier.weight(1f).height(NavHeight).clipToBounds().testTag("navTitle"),contentAlignment=Alignment.Center,transitionSpec={
                                val forward=targetState.depth>initialState.depth
                                (slideInHorizontally(spatialSpring(motion,650f)){if(forward)it else -it/4} togetherWith slideOutHorizontally(spatialSpring(motion,650f)){if(forward)-it/4 else it}).apply{targetContentZIndex=if(forward)1f else -1f}.using(SizeTransform(clip=true))
                            },label="navigation title"){r->
                                val f=workspace.folders.find{it.id==r.folder}
                                val d=f?.documents?.find{it.id==r.document}
                                Column(Modifier.fillMaxWidth().height(NavHeight).background(p.bg),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
                                    Text(if(r.trash)"Baru dihapus" else d?.name?:f?.name?:"Dokumen Saya",style=uiType(TypeRole.Navigation),maxLines=if(LargeType&&d==null)2 else 1,overflow=TextOverflow.Ellipsis,textAlign=TextAlign.Center)
                                    if(d!=null&&f!=null)Text("Dokumen › ${f.name}",style=uiType(TypeRole.Metadata),color=p.muted,maxLines=1,overflow=TextOverflow.Ellipsis)
                                }
                            }
                            if(choosing) TextAction(if(selection==selectableIds)"Batal semua" else "Pilih semua",enabled=selectableIds.isNotEmpty(),tag="selectAll",horizontalPadding=4.dp){selection=if(selection==selectableIds)emptySet()else selectableIds}
                            else if(selectedDoc==null) {
                                if(loaded&&!route.trash)CircleControl("search",if(route.folder==null)"Cari folder atau dokumen" else "Cari di folder ini",onClick={search=true},tag="search")
                                else Spacer(Modifier.size(NavControl))
                                Spacer(Modifier.size(NavControl))
                            } else {
                                Spacer(Modifier.size(NavControl))
                                SaveControl(enabled=dirty&&!busy,text="Simpan",busy=busy){
                                    val doc=selectedDoc
                                    val folder=selectedFolder
                                    if(doc!=null&&folder!=null)change({it.updateSampleWatermark(folder.id,doc.id,editDraft).changeDocuments(setOf(doc.id)){d->d.copy(assets=editAssets,sourceAssets=if(d.assets!=editAssets&&d.sourceAssets.isEmpty())d.assets else d.sourceAssets)}},cleanup=true){showNotice("Perubahan tersimpan.")}
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    if(measuring) Row(Modifier.padding(horizontal=16.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(p.selected).padding(8.dp),verticalAlignment=Alignment.CenterVertically){
                        Text("Merekam durasi frame",Modifier.weight(1f),style=uiType(TypeRole.Metadata),color=p.text)
                        TextAction("Selesai",tag="finishProbe"){report=services.finishFrameProbe();measuring=false;overlay=Overlay.Probe}
                    }
                    Box(Modifier.weight(1f).fillMaxWidth()){
                        when{
                            loadError!=null->StateView("Koleksi gagal dimuat",loadError!!,"Coba lagi"){attempt++}
                            !loaded->RadialProgress(Modifier.align(Alignment.Center).size(28.dp))
                            else -> AnimatedContent(targetState=route,modifier=Modifier.fillMaxSize().clipToBounds(),contentAlignment=Alignment.TopStart,transitionSpec={
                                val forward=targetState.depth>initialState.depth
                                val enter=slideInHorizontally(spatialSpring(motion,520f)){if(forward)it else -it/4}
                                val exit=slideOutHorizontally(spatialSpring(motion,520f)){if(forward)-it/4 else it}
                                (enter togetherWith exit).apply{targetContentZIndex=if(forward)1f else -1f}.using(null)
                            },label="navigation"){r->
                                val folder=workspace.folders.find{it.id==r.folder}
                                val doc=folder?.documents?.find{it.id==r.document&&!it.isLocked}
                                Column(Modifier.fillMaxSize().background(p.bg).testTag("routeViewport")) {
                                Box(Modifier.weight(1f).fillMaxWidth()) {
                                when{
                                    doc!=null -> SamplePreview(if(route.document==doc.id&&editAssets.size==doc.pages)doc.copy(assets=editAssets)else doc,if(route.document==doc.id)editDraft else doc.watermark,{if(route.document==doc.id)editDraft=it},services,exportFormat,{exportFormat=it},{activePage=it},onExport={exportCurrent(doc)},autoCrop=autoScan==doc.id,allowPanelBack=!blocksBackground&&route.document==doc.id,onCrop={page,rect,filter->
                                        autoScan=null
                                        runWork("Memotong halaman…"){progress->
                                            val new=services.perspectivePage(editAssets[page],rect,filter)?:error("Potongan tidak tersedia.")
                                            editAssets=editAssets.mapIndexed{i,a->if(i==page)new else a};showNotice("Potongan diterapkan. Ketuk Simpan.")
                                        }
                                    })
                                    r.trash -> Column(Modifier.fillMaxSize()){
                                        if(workspace.trash.isEmpty())StateView("Belum ada dokumen terhapus","Dokumen yang dihapus akan muncul di sini.",null){}
                                        else LazyColumn{items(workspace.trash,key={it.id}){d->DocumentRow(d,services,choosing,d.id in selection,{if(choosing)select(d.id)else {selection=setOf(d.id);choosing=true}},{select(d.id)})}}
                                    }
                                    folder!=null -> Column(Modifier.fillMaxSize()){
                                        if(!choosing)Row(Modifier.fillMaxWidth().padding(horizontal=PageInset).heightIn(min=44.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)){
                                            TextAction("Dokumen Saya",horizontalPadding=4.dp,tag="breadcrumbHome",typeRole=TypeRole.Breadcrumb){navigate(Route())}
                                            Glyph("next",p.muted,Modifier.size(14.dp))
                                            Text(folder.name,Modifier.weight(1f),color=p.muted,style=uiType(TypeRole.Metadata),maxLines=1,overflow=TextOverflow.Ellipsis)
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        if(folder.documents.isEmpty()) StateView("Folder kosong","Folder ini belum berisi dokumen.",null){}
                                        else {
                                            val docs=folder.documents.filter{it.name.contains(query.trim(),ignoreCase=true)||it.tag.contains(query.trim(),ignoreCase=true)}
                                            if(docs.isEmpty())StateView("Dokumen tidak ditemukan","Coba nama dokumen yang berbeda.",null){}
                                            else LazyColumn(verticalArrangement=Arrangement.spacedBy(0.dp),modifier=Modifier.fillMaxSize(),contentPadding=PaddingValues(bottom=12.dp)){
                                                items(docs,key={it.id}){d->DocumentRow(d,services,choosing,d.id in selection,{if(choosing)select(d.id)else openDocument(folder.id,d)},{select(d.id)})}
                                            }
                                        }
                                    }
                                    else -> {
                                        val entry=remember{Animatable(if(motion)0f else 1f)}
                                        LaunchedEffect(route==r,scanOpen,motion){
                                            if(route==r&&!scanOpen&&motion){entry.snapTo(0f);entry.animateTo(1f,tween(620,easing=LinearEasing))}else entry.snapTo(1f)
                                        }
                                        val visible=remember(workspace.folders,query){workspace.folders.filter{f->f.name.contains(query.trim(),ignoreCase=true)||f.documents.any{it.name.contains(query.trim(),ignoreCase=true)}}.sortedWith(compareBy<Folder>{it.sample}.thenBy{if(it.sample) it.id else -it.id})}
                                        if(visible.isEmpty()) StateView(if(query.isNotBlank())"Folder tidak ditemukan" else "Belum ada folder",if(query.isNotBlank())"Coba nama yang berbeda." else "Buat folder untuk mengatur dokumen.",if(query.isBlank())"Buat folder" else null){openCreate()}
                                        else if(workspace.layout==CollectionLayout.Grid&&!LargeType) LazyVerticalGrid(columns=GridCells.Fixed(2),contentPadding=PaddingValues(16.dp,8.dp,16.dp,20.dp),horizontalArrangement=Arrangement.spacedBy(14.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
                                            items(visible,key={it.id}){f->FolderCard(f,choosing,f.id in selection,{if(choosing)select(f.id)else navigate(Route(f.id))},{select(f.id)},true,{entry.value})}
                                        } else LazyColumn(contentPadding=PaddingValues(16.dp,8.dp,16.dp,20.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                                            items(visible,key={it.id}){f->FolderCard(f,choosing,f.id in selection,{if(choosing)select(f.id)else navigate(Route(f.id))},{select(f.id)},false,{entry.value})}
                                        }
                                    }
                                }
                                }
                    if(doc==null) {
                        if(choosing) Column(Modifier.fillMaxWidth().padding(horizontal=PageInset,vertical=DockInset),verticalArrangement=Arrangement.spacedBy(8.dp)){
                            Text(if(store is PermanentWorkspaceStore && store.passwordProtected)"Koleksi lokal terenkripsi · tanpa sinkronisasi" else "Tersimpan lokal di perangkat ini, tanpa sinkronisasi.",style=uiType(TypeRole.Metadata),color=p.muted)
                            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).border(1.dp,p.line,RoundedCornerShape(28.dp)).background(p.panel).padding(4.dp).then(if(LargeType)Modifier.horizontalScroll(rememberScrollState())else Modifier),horizontalArrangement=Arrangement.SpaceEvenly){
                                val item=if(LargeType)Modifier.width(DockMinWidth) else Modifier.weight(1f)
                                if(r.trash){
                                    DockAction("folder","Pulihkan",item,selection.isNotEmpty()&&workspace.folders.isNotEmpty(),color=p.accent){openMove()}
                                    DockAction("trash","Hapus tetap",item,selection.isNotEmpty(),color=p.danger,tag="delete"){overlay=Overlay.Delete}
                                }else if(r.folder!=null||r.trash){
                                    DockAction("share","Bagikan",item,selection.isNotEmpty()&&services.supportsFiles&&selectedDocuments.none{it.isLocked},color=p.accent,twoLine=true){runWork("Menyiapkan PDF…"){progress->services.shareDocuments(selectedDocuments,progress)}}
                                    DockAction("folder","Pindah/Salin",item,selection.isNotEmpty()&&workspace.folders.isNotEmpty(),color=p.accent,twoLine=true){openMove()}
                                    if(selection.size>1)DockAction("merge","Gabung PDF",item,enabled=selectedDocuments.none{it.isLocked}&&selectedDocuments.map{it.isSample}.distinct().size==1,color=p.accent,twoLine=true){overlay=Overlay.Merge}
                                    else DockAction("edit","Ubah nama",item,selection.size==1,color=p.accent,twoLine=true){input=selectedDocuments.first().name;overlay=Overlay.RenameDocument}
                                    DockAction("trash","Hapus",item,selection.isNotEmpty(),color=p.danger,tag="delete",twoLine=true){overlay=Overlay.Delete}
                                    DockAction("more","Lainnya",item,selection.isNotEmpty(),color=p.accent,twoLine=true){overlay=Overlay.SelectionMore}
                                }else{
                                    DockAction("edit","Ubah nama",item,selection.size==1,tag="rename"){openRename(selection.first())}
                                    DockAction("trash","Hapus",item,selection.isNotEmpty(),color=p.danger,tag="delete"){overlay=Overlay.Delete}
                                }
                            }
                        } else Column(Modifier.fillMaxWidth().padding(horizontal=PageInset,vertical=DockInset),verticalArrangement=Arrangement.spacedBy(12.dp)){
                            Text(if(store is PermanentWorkspaceStore && store.passwordProtected)"Koleksi lokal terenkripsi · tanpa sinkronisasi" else "Tersimpan lokal di perangkat ini, tanpa sinkronisasi.",style=uiType(TypeRole.Metadata),color=p.muted)
                            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                                if(folder==null&&!r.trash)Row((if(LargeType)Modifier.weight(1f) else Modifier).clip(RoundedCornerShape(28.dp)).background(p.panel).border(1.dp,p.line,RoundedCornerShape(28.dp)).padding(4.dp).then(if(LargeType)Modifier.horizontalScroll(rememberScrollState())else Modifier),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(3.dp)){
                                    DockAction("folder","Dokumen",Modifier.width(if(LargeType)DockMinWidth else 65.dp),selected=true){endSearch()}
                                    DockAction("scan","Scan",Modifier.width(if(LargeType)DockMinWidth else 58.dp),enabled=services.supportsFiles){openScanner()}
                                    DockAction("document","Alat PDF",Modifier.width(if(LargeType)DockMinWidth else 63.dp)){pdfChoice=0;overlay=Overlay.PdfTools}
                                }else Row(Modifier.heightIn(min=50.dp).clip(RoundedCornerShape(28.dp)).background(p.panel).border(1.dp,p.line,RoundedCornerShape(28.dp)).padding(horizontal=16.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)){
                                    Glyph("folder",p.accent,Modifier.size(18.dp));Text("${if(r.trash)workspace.trash.size else folder?.documents?.size?:0} dokumen",style=uiType(TypeRole.Data),color=p.accent)
                                }
                                if(!LargeType||folder!=null||r.trash)Spacer(Modifier.weight(1f))
                                if(!r.trash) Spacer(Modifier.size(54.dp))
                            }
                        }
                    }
                                }
                            }
                        }
                        if(notice!=null)Surface(Modifier.align(Alignment.TopCenter).padding(horizontal=PageInset,vertical=4.dp).fillMaxWidth(),shape=RoundedCornerShape(16.dp),color=p.panel,shadowElevation=3.dp){
                            Row(Modifier.border(1.dp,p.line,RoundedCornerShape(16.dp)).padding(12.dp).semantics{liveRegion=LiveRegionMode.Polite},verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                                Glyph(if(noticeFailed)"pulse" else "check",if(noticeFailed)p.danger else p.accent,Modifier.size(22.dp))
                                Text(notice!!,Modifier.weight(1f),color=p.text,style=uiType(TypeRole.Action))
                            }
                        }
                    }
                }
                scanMotion.AnimatedVisibility(visible={it},modifier=Modifier.fillMaxSize().then(if(blocksBackground)Modifier.clearAndSetSemantics{} else Modifier),
                    enter=slideInVertically(spatialSpring(motion,600f)){it},
                    exit=if(route.document!=null)slideOutHorizontally(spatialSpring(motion,520f)){-it} else slideOutVertically(spatialSpring(motion,760f)){it}){
                    ScanLanding(idMode=scanIdMode,notice=notice,onModeChange={scanIdMode=it},onClose={scanOpen=false},
                        onCamera={pickImport(if(scanIdMode)ImportKind.ScanId else ImportKind.Scan)},
                        onPhotos={pickImport(if(scanIdMode)ImportKind.ScanIdPhoto else ImportKind.ScanPhoto)},
                        enabled=!busy&&services.supportsFiles)
                }
                // Spatial motion happens in native Compose, with a single bounded overlay.
                if(overlay.isInline()||overlayMotion.currentState.isInline()) {
                    Box(Modifier.matchParentSize().graphicsLayer{alpha=scrimAlpha}.background(Color.Black))
                    Box(Modifier.matchParentSize().clickable(indication=null,interactionSource=remember{MutableInteractionSource()},onClick={close()}).semantics{contentDescription="Tutup menu atau formulir"})
                }
                overlayMotion.AnimatedVisibility(visible={it.isPopover()},modifier=Modifier.align(Alignment.TopEnd).padding(top=NavTop+NavHeight+4.dp,end=if(selectedDoc!=null&&!LargeType)PageInset+SaveWidth+NavGap else PageInset,start=PageInset),
                    enter=scaleIn(spatialSpring(motion,760f),initialScale=.84f,transformOrigin=TransformOrigin(.91f,0f)),
                    exit=scaleOut(spatialSpring(motion,900f),targetScale=.84f,transformOrigin=TransformOrigin(.91f,0f))){
                    Surface(shape=RoundedCornerShape(22.dp),color=p.panel,shadowElevation=7.dp,modifier=Modifier.widthIn(max=if(LargeType)360.dp else if(retainedOverlay==Overlay.Appearance)280.dp else 254.dp).fillMaxWidth().testTag("menu")){
                        Column(Modifier.animateContentSize(spatialSpring(motion,760f),Alignment.TopEnd).verticalScroll(rememberScrollState()).padding(6.dp)){
                            if(retainedOverlay==Overlay.Appearance){
                                Row(Modifier.fillMaxWidth().padding(horizontal=10.dp),verticalAlignment=Alignment.CenterVertically){Text("Tema tampilan",Modifier.weight(1f),style=uiType(TypeRole.Navigation));TextAction("Selesai",horizontalPadding=4.dp){close()}}
                                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(p.secondary).padding(4.dp),horizontalArrangement=Arrangement.spacedBy(2.dp)){
                                    listOf(ThemeMode.Light,ThemeMode.Dark,ThemeMode.System).forEach{mode->
                                        DockAction(when(mode){ThemeMode.Light->"sun";ThemeMode.Dark->"moon";else->"theme"},when(mode){ThemeMode.Light->"Terang";ThemeMode.Dark->"Gelap";else->"Sistem"},Modifier.weight(1f),enabled=!busy,selected=workspace.theme==mode){change({it.copy(theme=mode)}){}}
                                    }
                                }
                                Text("Pilihan tersimpan di perangkat ini.",style=uiType(TypeRole.Metadata),color=p.muted,modifier=Modifier.padding(10.dp))
                            } else {
                                if(route.document!=null){
                                    MenuRow("Atur halaman","document",enabled=!dirty){beginOrder(selectedDoc!!)}
                                    MenuRow("Kompres PDF","document",enabled=services.supportsFiles&&!dirty){orderDoc=selectedDoc;compressTarget=500_000;overlay=Overlay.Compress}
                                    MenuRow("Ekstrak teks (OCR)","text",enabled=services.supportsOcr&&!dirty){orderDoc=selectedDoc;ocrText="";overlay=Overlay.Ocr}
                                    MenuRow("Ubah nama","edit"){selection=setOf(selectedDoc!!.id);input=selectedDoc.name;overlay=Overlay.RenameDocument}
                                    MenuRow("Bagikan PDF","share",enabled=services.supportsFiles){close();runWork("Menyiapkan PDF…"){progress->services.shareDocuments(listOf(selectedDoc!!),progress)}}
                                }else if(route.trash){
                                    MenuRow("Pilih dokumen","check",workspace.trash.isNotEmpty()){close();choosing=true;selection=emptySet()}
                                }else if(route.folder==null){
                                    MenuRow("Pilih folder", "check", workspace.folders.isNotEmpty()){close();choosing=true;selection=emptySet()}
                                    MenuRow("Tampilan folder","grid"){layoutChoice=workspace.layout;overlay=Overlay.Layout}
                                    MenuRow("Baru dihapus","trash"){close();navigate(Route(trash=true))}
                                    MenuRow("Pulihkan cadangan","restore",enabled=services.supportsVault){startVault(Overlay.Restore)}
                                }else{
                                    MenuRow("Pilih dokumen","check",selectedFolder?.documents?.isNotEmpty()==true){close();choosing=true;selection=emptySet()}
                                    MenuRow("Ubah nama folder","edit"){openRename(route.folder!!)}
                                    MenuRow("Hapus folder","trash",color=p.danger){selection=setOf(route.folder!!);choosing=false;overlay=Overlay.Delete}
                                }
                                if(services.supportsUpdates)MenuRow("Periksa pembaruan","export"){overlay=Overlay.None;runWork("Memeriksa pembaruan…"){_->val found=services.checkUpdate();updateInfo=found;found?.let(onUpdateHandled);overlay=Overlay.Update}}
                                if(services.frameProbeAvailable&&!measuring)MenuRow("Uji kelancaran","pulse"){services.startFrameProbe();measuring=true;overlay=Overlay.None}
                                MenuRow("Tema tampilan","theme"){overlay=Overlay.Appearance}
                                MenuRow("Tipografi","text"){draftUiSize=workspace.uiFontSize;draftUiWeight=workspace.uiFontWeight;overlay=Overlay.Typography}
                                MenuRow("Privasi & penyimpanan","lock"){overlay=Overlay.Privacy}
                                if(route.folder==null&&!route.trash)MenuRow("Coba dokumen contoh","document"){change({it.addSamples()}){overlay=Overlay.None;showNotice("Dokumen contoh tersedia.")}}
                            }
                        }
                    }
                }
                val formMode=if(overlay.isForm())overlay else if(overlayMotion.currentState.isForm())overlayMotion.currentState else Overlay.Create
                val sheetGap=if(formMode==Overlay.Source||formMode==Overlay.Create)80.dp else 12.dp
                val sheetTravel=with(LocalDensity.current){sheetGap.toPx().roundToInt()}
                // A contextual creation menu originates from the + control, not from the screen edge.
                val anchoredCreate=formMode.isCreateMenu()
                val createOrigin=TransformOrigin(.93f,1f)
                overlayMotion.AnimatedVisibility(visible={it.isForm()},modifier=Modifier.align(Alignment.BottomCenter).imePadding().padding(horizontal=PageInset).padding(bottom=sheetGap),
                    enter=if(anchoredCreate)scaleIn(spatialSpring(motion,760f),initialScale=.78f,transformOrigin=createOrigin) else slideInVertically(spatialSpring(motion,620f)){it+sheetTravel},
                    exit=if(anchoredCreate)scaleOut(spatialSpring(motion,900f),targetScale=.78f,transformOrigin=createOrigin) else slideOutVertically(spatialSpring(motion,760f)){it+sheetTravel}){
                    val rename=retainedOverlay==Overlay.Rename
                    var dragY by remember { mutableFloatStateOf(0f) }
                    var settleJob by remember { mutableStateOf<Job?>(null) }
                    val threshold=with(LocalDensity.current){80.dp.toPx()}
                    val flickThreshold=with(LocalDensity.current){900.dp.toPx()}
                    val dragState=rememberDraggableState{delta->dragY=(dragY+delta).coerceAtLeast(0f)}
                    DisposableEffect(Unit){onDispose{settleJob?.cancel()}}
                    Surface(color=p.panel,shape=RoundedCornerShape(28.dp),shadowElevation=7.dp,modifier=Modifier.fillMaxWidth().widthIn(max=500.dp).graphicsLayer{translationY=dragY}.testTag("folderForm")){
                        Column(Modifier.heightIn(max=650.dp).animateContentSize(spatialSpring(motion,760f),Alignment.BottomEnd).verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                            if(!anchoredCreate) Box(Modifier.fillMaxWidth().height(20.dp).testTag("sheetHandle").draggable(dragState,Orientation.Vertical,enabled=!busy,onDragStarted={settleJob?.cancel()},onDragStopped={velocity->
                                if(dragY>threshold||velocity>flickThreshold)close() else {
                                    settleJob?.cancel();settleJob=scope.launch { Animatable(dragY).animateTo(0f,spatialSpring(motion,700f),initialVelocity=velocity){dragY=value.coerceAtLeast(0f)} }
                                }
                            }),contentAlignment=Alignment.Center){Box(Modifier.width(34.dp).height(4.dp).clip(CircleShape).background(p.line))}
                            when(retainedOverlay){
                                Overlay.Source->{
                                    Text("Pilih dokumen",Modifier.fillMaxWidth(),style=uiType(TypeRole.SheetTitle),textAlign=TextAlign.Center)
                                    Text("Pilih file, foto, atau scan.",Modifier.fillMaxWidth(),style=uiType(TypeRole.Description),color=p.muted,textAlign=TextAlign.Center)
                                    if(route.folder==null)SourceRow("folder","Buat folder","Kelompokkan dokumen pentingmu"){openCreate()}
                                    SourceRow("scan","Scan dokumen","Ambil foto dokumen",services.supportsFiles){openScanner()}
                                    SourceRow("document","File","JPG, PNG, WebP, atau PDF",services.supportsFiles){pickImport(ImportKind.File)}
                                    SourceRow("photo","Foto","Satu atau banyak foto, maks. 20",services.supportsFiles){pickImport(ImportKind.Photo)}
                                }
                                Overlay.Typography->{
                                    SheetTitle("Tipografi","Sesuaikan teks antarmuka. Watermark dokumen tidak berubah.")
                                    TypographySettings(draftUiSize,draftUiWeight,services.systemFontWeightAdjustment,{draftUiSize=it},{draftUiWeight=it})
                                    TextAction("Reset ke 90% · Ikuti sistem",horizontalPadding=2.dp){draftUiSize=90;draftUiWeight=100}
                                    SheetActions("Terapkan",!busy,{close()}){change({it.copy(uiFontSize=draftUiSize,uiFontWeight=draftUiWeight)}){overlay=Overlay.None}}
                                }
                                Overlay.Layout->{
                                    SheetTitle("Tampilan folder","Pilih tampilan yang nyaman.")
                                    RadioOption("List",layoutChoice==CollectionLayout.List){layoutChoice=CollectionLayout.List}
                                    RadioOption("Grid 2 kolom",layoutChoice==CollectionLayout.Grid){layoutChoice=CollectionLayout.Grid}
                                    SheetActions("Terapkan",!busy,{close()}){change({it.copy(layout=layoutChoice)}){overlay=Overlay.None}}
                                }
                                Overlay.PdfTools->{
                                    SheetTitle("Alat PDF","Pilih alat yang kamu butuhkan.")
                                    listOf("Impor PDF","Atur halaman","Kompres PDF","Ekstrak teks (OCR)","Gabung PDF").forEachIndexed{i,label->
                                        RadioOption(label,pdfChoice==i,enabled=when(i){0,2->services.supportsFiles;3->services.supportsOcr;else->true}){pdfChoice=i}
                                    }
                                    SheetActions("Lanjutkan",!busy&&when(pdfChoice){0,2->services.supportsFiles;3->services.supportsOcr;else->true},{close()}){
                                        if(pdfChoice==0)pickImport(ImportKind.Pdf)else {overlay=Overlay.PdfTarget}
                                    }
                                }
                                Overlay.PdfTarget->{
                                    SheetTitle(if(pdfChoice==4)"Pilih folder untuk gabung PDF" else "Pilih dokumen","Pilih dari koleksi lokal.")
                                    Column(Modifier.heightIn(max=320.dp).verticalScroll(rememberScrollState())){
                                        if(pdfChoice==4)workspace.folders.forEach{f->MenuRow(f.name,"folder",f.documents.size>=2){close();navigate(Route(f.id));choosing=true;selection=emptySet()}}
                                        else workspace.folders.forEach{f->f.documents.forEach{d->MenuRow(d.name,"document",enabled=!d.isLocked){launchPdfTool(d)}}}
                                    }
                                    TextAction("Batal"){close()}
                                }
                                Overlay.ImportFolder->{
                                    SheetTitle("Simpan ke folder","Dokumen disimpan setelah kamu memilih sumber.")
                                    Column(Modifier.heightIn(max=220.dp).verticalScroll(rememberScrollState())){
                                        workspace.folders.forEach{f->RadioOption(f.name,destination==f.id){destination=f.id;input=""}}
                                    }
                                    Text("Atau buat folder baru",style=uiType(TypeRole.Label),color=p.muted)
                                    CleanField(input,{input=it.take(80);if(it.isNotBlank())destination=null},"Nama folder",Modifier.fillMaxWidth(),"importFolder","clearFolderName")
                                    SheetActions("Lanjutkan",destination!=null||input.isNotBlank(),{close()}){
                                        if(destination!=null)importTo(pendingImport,destination!!) else {
                                            val kind=pendingImport;change({it.createFolder(input)}){next->
                                                scope.launch{busy=false;importTo(kind,next.folders.last().id)}
                                            }
                                        }
                                    }
                                }
                                Overlay.SelectionMore->{
                                    SheetTitle("${selection.size} dokumen",null)
                                    MenuRow("Cadangkan terenkripsi","export",services.supportsVault){startVault(Overlay.Backup)}
                                    MenuRow("Favorit","star"){change({w->w.changeDocuments(selection){it.copy(favorite=!selectedDocuments.all{d->d.favorite})}}){showNotice("Favorit diperbarui.");overlay=Overlay.None}}
                                    MenuRow("Tag","tag"){input=selectedDocuments.firstOrNull()?.tag.orEmpty();overlay=Overlay.Tag}
                                    MenuRow(if(selectedDocuments.all{it.isLocked})"Buka kunci" else "Kunci","lock",services.supportsVault&&selectedDocuments.isNotEmpty()&&(selectedDocuments.none{it.isLocked}||selectedDocuments.size==1&&selectedDocuments.first().isLocked)){if(selectedDocuments.singleOrNull()?.isLocked==true){vaultDoc=selectedDocuments.first();vaultFolder=route.folder;startVault(Overlay.Unlock)}else startVault(Overlay.Lock)}
                                    SheetActions("Selesai",true,{close()}){close()}
                                }
                                Overlay.Move->{
                                    SheetTitle(if(route.trash)"Pulihkan dokumen" else "Pindah/Salin","Pilih folder tujuan.")
                                    if(!route.trash)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                                        SegmentButton("Pindahkan",!copyFiles,Modifier.weight(1f)){copyFiles=false};SegmentButton("Salin",copyFiles,Modifier.weight(1f)){copyFiles=true}
                                    }
                                    Column(Modifier.heightIn(max=250.dp).verticalScroll(rememberScrollState())){workspace.folders.forEach{f->RadioOption(f.name,destination==f.id){destination=f.id}}}
                                    SheetActions(if(route.trash)"Pulihkan" else if(copyFiles)"Salin" else "Pindahkan",destination!=null,{close()}){
                                        val target=destination!!;change({if(route.trash)it.restoreDocuments(selection,target)else it.moveDocuments(selection,target,copyFiles)}){finishSelection();showNotice("Dokumen diperbarui.")}
                                    }
                                }
                                Overlay.Tag,Overlay.RenameDocument->{
                                    SheetTitle(if(retainedOverlay==Overlay.Tag)"Tag" else "Ubah nama dokumen",null)
                                    CleanField(input,{input=it.take(if(retainedOverlay==Overlay.Tag)80 else 180)},if(retainedOverlay==Overlay.Tag)"Nama tag" else "Nama dokumen",Modifier.fillMaxWidth(),"documentName","clearFolderName")
                                    SheetActions("Simpan",retainedOverlay==Overlay.Tag||input.isNotBlank(),{close()}){
                                        val tagging=retainedOverlay==Overlay.Tag;change({w->w.changeDocuments(selection){if(tagging)it.copy(tag=input.trim())else it.copy(name=input.trim())}}){finishSelection();showNotice("Perubahan tersimpan.")}
                                    }
                                }
                                Overlay.Privacy->{
                                    SheetTitle("Privasi & penyimpanan",if(store is PermanentWorkspaceStore && store.passwordProtected)"Koleksi disimpan terenkripsi di folder lokal pilihanmu." else "File diproses dan disimpan lokal di perangkat ini.")
                                    if(store is PermanentWorkspaceStore){
                                        Text(if(store.passwordProtected)"Folder tetap ada setelah uninstall. Pilih folder yang sama dan masukkan kata sandi setelah instal ulang. Jika folder dihapus atau kata sandi terlupa, koleksi tidak dapat dipulihkan." else "Folder tetap ada setelah uninstall. Pilih folder yang sama untuk membuka kembali; arsip tidak dilindungi kata sandi. Jangan hapus folder.",style=uiType(TypeRole.Description),color=p.muted)
                                        var remembered by remember{mutableStateOf(store.remembersDevice)}
                                        if(store.passwordProtected && remembered)TextAction("Lupakan perangkat ini"){scope.launch{store.forgetRememberedDevice();remembered=false;showNotice("Kata sandi diperlukan saat membuka aplikasi berikutnya.")}}
                                    }
                                    Text("${workspace.folders.sumOf{it.documents.size}} dokumen · ${workspace.trash.size} baru dihapus",style=uiType(TypeRole.Description),color=p.muted)
                                    Text("Impor PDF diraster menjadi halaman gambar; dokumen sumber di luar aplikasi tidak diubah. Cadangan terenkripsi dan kunci menggunakan kata sandi. Pembukaan sementara dan biometrik belum tersedia.",style=uiType(TypeRole.Description),color=p.muted)
                                    PrimaryButton("Selesai"){close()}
                                }
                                Overlay.Backup,Overlay.Restore,Overlay.Lock,Overlay.Unlock->{
                                    val mode=retainedOverlay
                                    val newPassword=mode==Overlay.Backup||mode==Overlay.Lock
                                    SheetTitle(when(mode){Overlay.Backup->"Cadangkan terenkripsi";Overlay.Restore->"Pulihkan cadangan";Overlay.Lock->"Kunci dokumen";else->"Buka kunci"},when(mode){
                                        Overlay.Backup->"Cadangan berpassword. Kata sandi yang terlupa tidak dapat dipulihkan."
                                        Overlay.Restore->"Pulihkan sebagai folder baru, tanpa menimpa koleksi."
                                        Overlay.Lock->"Halaman dan pengaturan dienkripsi. Kata sandi yang terlupa tidak dapat dipulihkan."
                                        else->"Buka kunci secara permanen untuk mengedit dokumen."
                                    })
                                    Text("Kata sandi",style=uiType(TypeRole.Label),color=p.muted)
                                    val secondFocus=remember{FocusRequester()}
                                    PasswordField(secret,{secret=it.take(256)},"password",nextFocus=if(newPassword||mode==Overlay.Restore)secondFocus else null)
                                    if(newPassword){Text("Ulangi kata sandi",style=uiType(TypeRole.Label),color=p.muted);PasswordField(secretAgain,{secretAgain=it.take(256)},"confirmPassword",requester=secondFocus)}
                                    if(mode==Overlay.Restore){
                                        Text("Nama folder hasil",style=uiType(TypeRole.Label),color=p.muted)
                                        CleanField(input,{input=it.take(80)},"Pulihan Markvacy",Modifier.fillMaxWidth(),"restoreName","clearFolderName",requester=secondFocus)
                                    }
                                    if(error!=null)Text(error!!,color=p.danger,style=uiType(TypeRole.Error))
                                    val enabled=!busy&&if(newPassword)secret.length>=12&&secret==secretAgain else secret.isNotBlank()&&(mode!=Overlay.Restore||input.isNotBlank())
                                    SheetActions(when(mode){Overlay.Backup->"Unduh cadangan";Overlay.Restore->"Pilih berkas";Overlay.Lock->"Kunci";else->"Buka"},enabled,{close()}){
                                        val password=secret;val folderName=input.trim();val docs=selectedDocuments.toList();val doc=vaultDoc;val folderId=vaultFolder
                                        if(mode==Overlay.Restore&&workspace.folders.any{it.name.equals(folderName,true)}){error="Nama folder sudah dipakai.";return@SheetActions}
                                        secret="";secretAgain="";focusManager.clearFocus();keyboard?.hide();overlay=Overlay.None
                                        runWork(when(mode){Overlay.Backup->"Mencadangkan…";Overlay.Restore->"Memulihkan…";Overlay.Lock->"Mengunci…";else->"Membuka kunci…"}){progress->
                                            when(mode){
                                                Overlay.Backup->{if(services.backupDocuments(docs,password,progress))showNotice("Cadangan tersimpan.")}
                                                Overlay.Restore->{
                                                    val restored=services.restoreDocuments(password,progress)?:return@runWork
                                                    try{val next=workspace.restoreBackup(folderName,restored).validated();store.write(WorkspaceCodec.encode(next));workspace=next;navigate(Route(next.folders.last().id));showNotice("Cadangan dipulihkan.")}catch(e:Throwable){services.cleanupUnreferenced(workspace);throw e}
                                                }
                                                Overlay.Lock->{
                                                    val locked=services.lockDocuments(docs,password,progress).associateBy{it.id}
                                                    try{require(locked.size==docs.size);val next=workspace.changeDocuments(locked.keys){locked.getValue(it.id)}.validated();store.write(WorkspaceCodec.encode(next));workspace=next;services.cleanupUnreferenced(next);finishSelection();showNotice("Dokumen dikunci.")}catch(e:Throwable){services.cleanupUnreferenced(workspace);throw e}
                                                }
                                                Overlay.Unlock->{
                                                    require(doc!=null&&folderId!=null)
                                                    val unlocked=services.unlockDocument(doc,password,progress)?:error("Dokumen gagal dibuka.")
                                                    try{val next=workspace.changeDocuments(setOf(doc.id)){unlocked}.validated();store.write(WorkspaceCodec.encode(next));workspace=next;services.cleanupUnreferenced(next);finishSelection();navigate(Route(folderId,doc.id));showNotice("Kunci dibuka.")}catch(e:Throwable){services.cleanupUnreferenced(workspace);throw e}
                                                }
                                                else->Unit
                                            }
                                        }
                                    }
                                }
                                Overlay.Update->{
                                    val found=updateInfo
                                    SheetTitle("Pembaruan aplikasi",if(found!=null)"Markvacy ${found.version} tersedia." else "Kamu menggunakan versi terbaru.")
                                    Text("Versi terpasang: ${services.installedVersion()}",color=p.muted,style=uiType(TypeRole.Description))
                                    if(found!=null){
                                        Text("Ukuran unduhan: ${(found.size+999_999)/1_000_000} MB (perkiraan). Dokumen tetap tersimpan. Android akan meminta konfirmasi instalasi.",style=uiType(TypeRole.Description),color=p.muted)
                                        SheetActions("Perbarui sekarang",!busy,{close()},cancelLabel="Nanti"){overlay=Overlay.None;runWork("Mengunduh pembaruan…"){progress->if(services.downloadUpdate(found,progress))showNotice("Selesaikan instalasi melalui Android.") else {showNotice("Izinkan instalasi aplikasi ini, lalu coba lagi.",true);overlay=Overlay.Update}}}
                                    }else PrimaryButton("Selesai"){close()}
                                }
                                Overlay.Compress->{
                                    SheetTitle("Kompres PDF",orderDoc?.name)
                                    Text("Dokumen asli tetap disimpan. Ketajaman hasil dapat berkurang.",style=uiType(TypeRole.Description),color=p.muted)
                                    listOf(200_000,500_000,1_000_000).forEach{n->RadioOption(if(n==1_000_000)"1 MB" else "${n/1000} KB",compressTarget==n){compressTarget=n}}
                                    SheetActions("Kompres",orderDoc!=null&&!busy,{close()}){
                                        val doc=orderDoc!!;val target=compressTarget;overlay=Overlay.None
                                        runWork("Mengompres PDF…"){progress->if(services.compressPdf(doc,target,progress))showNotice("PDF kompresi tersimpan.")}
                                    }
                                }
                                Overlay.Ocr->{
                                    SheetTitle("Ekstrak teks (OCR)",orderDoc?.name)
                                    Text("Pemrosesan teks Latin di perangkat. Periksa kembali hasilnya.",style=uiType(TypeRole.Description),color=p.muted)
                                    if(ocrText.isNotEmpty())Text(ocrText,Modifier.heightIn(max=240.dp).verticalScroll(rememberScrollState()),style=uiType(TypeRole.Body))
                                    if(ocrText.isNotEmpty())PrimaryButton("Salin teks"){services.copyText(ocrText);showNotice("Teks disalin.")}
                                    SheetActions("Ekstrak teks",services.supportsOcr&&orderDoc!=null&&!busy,{close()}){
                                        val doc=orderDoc!!;overlay=Overlay.None
                                        runWork("Mengenali teks…"){progress->ocrText=services.recognizeText(doc,progress).ifBlank{"Tidak ada teks yang terbaca."};overlay=Overlay.Ocr}
                                    }
                                }
                                Overlay.Order->{
                                    SheetTitle("Atur halaman",orderDoc?.name)
                                    Column(Modifier.heightIn(max=360.dp).verticalScroll(rememberScrollState())){
                                        order.forEachIndexed{i,n->Row(Modifier.fillMaxWidth().padding(vertical=4.dp),verticalAlignment=Alignment.CenterVertically){
                                            Text("Halaman ${n+1}",Modifier.weight(1f),style=uiType(TypeRole.Headline))
                                            CircleControl("up","Naikkan halaman ${n+1}",{order=order.toMutableList().apply{add(i-1,removeAt(i))}},enabled=i>0)
                                            CircleControl("down","Turunkan halaman ${n+1}",{order=order.toMutableList().apply{add(i+1,removeAt(i))}},enabled=i<order.lastIndex)
                                            CircleControl("trash","Hapus halaman ${n+1}",{order=order.filter{it!=n}},enabled=order.size>1)
                                        }}
                                    }
                                    SheetActions("Simpan",order.isNotEmpty()&&order!=(0 until (orderDoc?.pages?:0)).toList(),{close()}){
                                        val doc=orderDoc?:return@SheetActions;val target=workspace.folders.first{f->f.documents.any{it.id==doc.id}}.id
                                        change({it.reorderPages(target,doc.id,order)}){next->if(route.document==doc.id)editAssets=next.folders.first{it.id==target}.documents.first{it.id==doc.id}.assets;overlay=Overlay.None;showNotice("Urutan halaman disimpan.")}
                                    }
                                }
                                else->{
                            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                                Text(if(rename)"Ubah nama folder" else "Folder baru",Modifier.weight(1f),style=uiType(TypeRole.SheetTitle))
                                if(rename)CircleControl("close","Tutup formulir",onClick={close()},enabled=!busy)
                            }
                            Column(verticalArrangement=Arrangement.spacedBy(6.dp)){
                                Text("Nama folder",style=uiType(TypeRole.Label),color=p.muted)
                                CleanField(input,{input=it.take(80);error=null},"Mis. Identitas",Modifier.fillMaxWidth(),tag="folderName",clearTag="clearFolderName",enabled=!busy,invalid=error!=null,onDone={keyboard?.hide()})
                            }
                            if(error!=null)Text(error!!,color=p.danger,style=uiType(TypeRole.Error))
                            PrimaryButton(if(busy)"Menyimpan…" else if(rename)"Simpan" else "Buat folder",enabled=!busy&&input.isNotBlank(),tag="submitFolder"){
                                val old=selection.firstOrNull()
                                change({if(rename&&old!=null)it.renameFolder(old,input) else it.createFolder(input)}){next->
                                    focusManager.clearFocus();keyboard?.hide();overlay=Overlay.None;choosing=false;selection=emptySet()
                                    if(!rename)pendingRoute=Route(next.folders.last().id)
                                    showNotice(if(rename)"Nama folder diperbarui." else "Folder dibuat.")
                                }
                            }
                                }
                            }
                        }
                    }
                }
                if(floatAdd&&(retainedOverlay==Overlay.None||retainedOverlay==Overlay.Source||retainedOverlay==Overlay.Create||retainedOverlay.isPopover())) Box(Modifier.align(Alignment.BottomEnd).imePadding().padding(horizontal=16.dp,vertical=12.dp)){
                    CircleControl("plus",when{overlay==Overlay.Source||overlay==Overlay.Create->"Tutup formulir";overlay!=Overlay.None->"Tutup menu";else->"Tambah dokumen atau folder"},onClick={if(overlay!=Overlay.None)close() else {pendingRoute=null;overlay=Overlay.Source}},primary=true,big=true,tag="add",rotation={plusAngle},enabled=!busy)
                }
                if(floatMore) Box(Modifier.align(Alignment.TopEnd).zIndex(if(retainedOverlay.isForm())-.1f else 1f).padding(end=if(selectedDoc!=null)PageInset+SaveWidth+NavGap else PageInset,top=NavTop+(NavHeight-NavControl)/2)){
                    CircleControl("more",if(overlay.isPopover())"Tutup menu" else "Menu",onClick={if(overlay!=Overlay.None)close()else overlay=Overlay.Menu},tag="more",enabled=!busy)
                }
                if(overlay==Overlay.Discard) ConfirmPrompt("Buang perubahan?","Pengaturan contoh yang belum disimpan akan hilang.","Buang",onCancel={close()},onConfirm={close();navigate(route.copy(document=null));runWork("Membersihkan perubahan…"){_->services.cleanupUnreferenced(workspace)}})
                if(overlay==Overlay.Merge)ConfirmPrompt("Gabung ${selection.size} dokumen?","Gabungkan halaman sumber menjadi dokumen baru. Watermark diatur kembali pada dokumen gabungan.","Gabung",onCancel={close()},onConfirm={
                    val f=route.folder?:return@ConfirmPrompt;change({it.mergeDocuments(f,selection,services.today())}){next->finishSelection();navigate(Route(f,next.nextId-1));showNotice("Dokumen digabung.")}
                })
                if(overlay==Overlay.Delete) ConfirmPrompt(if(route.trash)"Hapus permanen ${selection.size} dokumen?" else "Hapus ${selection.size} ${if(docSelection&&choosing)"dokumen" else "folder"}?",if(route.trash)"Aksi ini tidak dapat dibatalkan." else "Dokumen dipindahkan ke Baru dihapus.",if(busy)"Menghapus…" else "Hapus",busy=busy,error=error,tag="confirmDelete",onCancel={close()},onConfirm={
                    val removed=selection
                    change({w->when{route.trash->w.copy(trash=w.trash.filterNot{it.id in removed});docSelection&&choosing->w.trashDocuments(route.folder!!,removed);else->w.removeFolders(removed)}},cleanup=true){next->
                        val wasFolder=!choosing&&!route.trash||route.folder==null&&!route.trash
                        finishSelection();if(wasFolder)route=Route();showNotice("Dokumen dipindahkan.")
                    }
                })
                if(workStatus!=null)Dialog(onDismissRequest={}){
                    Surface(shape=RoundedCornerShape(24.dp),color=p.panel){Column(Modifier.padding(22.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(14.dp)){
                        RadialProgress(Modifier.size(28.dp),workStatus!!);Text(workStatus!!,style=uiType(TypeRole.Action),textAlign=TextAlign.Center)
                    }}
                }
                if(overlay==Overlay.Probe) Dialog(onDismissRequest={close()}){
                    Surface(shape=RoundedCornerShape(26.dp),color=p.panel){
                        Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                            Text("Hasil uji kelancaran",style=uiType(TypeRole.SheetTitle))
                            Text(report,Modifier.heightIn(max=300.dp).verticalScroll(rememberScrollState()),style=uiType(TypeRole.Metadata),color=p.muted)
                            PrimaryButton("Salin hasil",tag="copyReport"){services.copyText(report);close();showNotice("Hasil disalin.")}
                            TextAction("Tutup"){close()}
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun BrandMark(){
    Canvas(Modifier.size(NavControl).clip(RoundedCornerShape(12.dp))) {
        val w=size.width;val h=size.height
        drawRoundRect(Brush.linearGradient(listOf(Color(0xFF3A827F),Color(0xFF142E36))),cornerRadius=CornerRadius(w*.23f))
        rotate(10f,Offset(w*.52f,h*.5f)) { drawRoundRect(Color(0xFF86BFB7),Offset(w*.28f,h*.20f),Size(w*.47f,h*.58f),CornerRadius(w*.09f)) }
        val paper=Path().apply { moveTo(w*.32f,h*.20f);lineTo(w*.56f,h*.20f);lineTo(w*.71f,h*.35f);lineTo(w*.71f,h*.75f);quadraticTo(w*.71f,h*.81f,w*.64f,h*.81f);lineTo(w*.31f,h*.81f);quadraticTo(w*.25f,h*.81f,w*.25f,h*.75f);lineTo(w*.25f,h*.26f);quadraticTo(w*.25f,h*.20f,w*.32f,h*.20f);close() }
        drawPath(paper,Brush.linearGradient(listOf(Color.White,Color(0xFFC4E6DF))))
        val fold=Path().apply { moveTo(w*.56f,h*.20f);lineTo(w*.56f,h*.35f);lineTo(w*.71f,h*.35f);close() }
        drawPath(fold,Color(0xFFAFD5CD))
        for(i in 0..2)drawLine(Color(0xFF65918E),Offset(w*.34f,h*(.38f+i*.063f)),Offset(w*(if(i==1).63f else .55f),h*(.38f+i*.063f)),w*.025f,cap=StrokeCap.Round)
        rotate(-16f,Offset(w*.48f,h*.61f)){
            drawRoundRect(Color(0xFF356C6A),Offset(w*.33f,h*.56f),Size(w*.3f,h*.105f),CornerRadius(w*.025f))
            drawLine(Color(0xFFD4F7E8),Offset(w*.41f,h*.61f),Offset(w*.46f,h*.64f),w*.027f,cap=StrokeCap.Round)
            drawLine(Color(0xFFD4F7E8),Offset(w*.46f,h*.64f),Offset(w*.52f,h*.58f),w*.027f,cap=StrokeCap.Round)
        }
    }
}
@Composable private fun CircleControl(kind:String,label:String,onClick:()->Unit,primary:Boolean=false,big:Boolean=false,enabled:Boolean=true,tag:String?=null,rotation:()->Float={0f}){
    val p=LocalPalette.current
    val motion=LocalMotion.current
    val source=remember{MutableInteractionSource()}
    val pressed by source.collectIsPressedAsState()
    val focused by source.collectIsFocusedAsState()
    val scale by animateFloatAsState(if(pressed&&enabled).94f else 1f,spatialSpring(motion,1000f),label="control press")
    val pressedModifier=Modifier.size(if(big)54.dp else NavControl).graphicsLayer{scaleX=scale;scaleY=scale}.clip(CircleShape).background(if(!enabled)p.secondary else if(primary)p.primary else if(pressed)p.secondary else p.panel)
        .then(if(focused)Modifier.border(2.dp,p.accent,CircleShape)else Modifier)
        .clickable(enabled=enabled,role=Role.Button,interactionSource=source,indication=null,onClick=onClick).semantics{contentDescription=label}
    Box(if(tag==null)pressedModifier else pressedModifier.testTag(tag),contentAlignment=Alignment.Center){
        Glyph(kind,if(primary)Color.White else if(enabled)p.text else p.muted,Modifier.size(if(big)26.dp else IconSize).graphicsLayer{rotationZ=rotation()})
    }
}
@Composable private fun TextAction(text:String,enabled:Boolean=true,color:Color=LocalPalette.current.accent,tag:String?=null,description:String?=null,horizontalPadding:Dp=12.dp,modifier:Modifier=Modifier,typeRole:TypeRole=TypeRole.Action,onClick:()->Unit){
    val p=LocalPalette.current
    val source=remember{MutableInteractionSource()}
    val pressed by source.collectIsPressedAsState()
    val focused by source.collectIsFocusedAsState()
    val m=modifier.heightIn(min=44.dp).clip(RoundedCornerShape(12.dp)).background(if(pressed||focused)p.secondary else Color.Transparent)
        .clickable(enabled=enabled,role=Role.Button,interactionSource=source,indication=null,onClick=onClick)
        .then(if(description!=null)Modifier.semantics{contentDescription=description}else Modifier)
        .padding(horizontal=horizontalPadding,vertical=8.dp)
    Box(if(tag==null)m else m.testTag(tag),contentAlignment=Alignment.Center){Text(text,color=if(enabled)color else p.muted.copy(alpha=.65f),style=uiType(typeRole),maxLines=if(LargeType)3 else 1,overflow=TextOverflow.Ellipsis,textAlign=TextAlign.Center)}
}
@Composable private fun PrimaryButton(text:String,enabled:Boolean=true,tag:String?=null,onClick:()->Unit){
    val p=LocalPalette.current
    val source=remember{MutableInteractionSource()}
    val pressed by source.collectIsPressedAsState()
    val focused by source.collectIsFocusedAsState()
    val scale by animateFloatAsState(if(pressed&&enabled).97f else 1f,spatialSpring(LocalMotion.current,1000f),label="primary press")
    val m=Modifier.fillMaxWidth().heightIn(min=48.dp).graphicsLayer{scaleX=scale;scaleY=scale}.clip(RoundedCornerShape(24.dp)).background(if(enabled)p.primary else p.secondary)
        .then(if(focused)Modifier.border(2.dp,p.accent,RoundedCornerShape(24.dp))else Modifier)
        .clickable(enabled=enabled,role=Role.Button,interactionSource=source,indication=null,onClick=onClick).padding(12.dp)
    Box(if(tag==null)m else m.testTag(tag),contentAlignment=Alignment.Center){Text(text,color=if(enabled)Color.White else p.muted,style=uiType(TypeRole.Action),textAlign=TextAlign.Center)}
}
@Composable private fun CleanField(value:String,onValue:(String)->Unit,placeholder:String,modifier:Modifier=Modifier,tag:String,clearTag:String,searchField:Boolean=false,autoFocus:Boolean=false,enabled:Boolean=true,invalid:Boolean=false,onDone:()->Unit={},requester:FocusRequester?=null,nextFocus:FocusRequester?=null){
    val p=LocalPalette.current
    val ownFocus=remember{FocusRequester()}
    val focus=requester?:ownFocus
    var focused by remember{mutableStateOf(false)}
    val keyboard=LocalSoftwareKeyboardController.current
    val manager=LocalFocusManager.current
    val bring=remember{BringIntoViewRequester()}
    fun finish(){manager.clearFocus();keyboard?.hide();onDone()}
    fun advance(){if(nextFocus!=null)nextFocus.requestFocus() else finish()}
    val target=rememberInputTarget{finish()}
    LaunchedEffect(focused){if(focused){kotlinx.coroutines.delay(100);bring.bringIntoView()}}
    val shape=RoundedCornerShape(if(searchField)24.dp else 12.dp)
    val borderColor=if(invalid)p.danger else if(focused)p.accent else p.line
    LaunchedEffect(autoFocus){if(autoFocus){focus.requestFocus();keyboard?.show()}}
    Row(modifier.heightIn(min=46.dp).onGloballyPositioned{target.bounds=it.boundsInRoot()}.bringIntoViewRequester(bring).clip(shape).background(p.secondary).border(if(focused||invalid)1.5.dp else 1.dp,borderColor,shape).padding(start=12.dp),
        verticalAlignment=Alignment.CenterVertically){
        if(searchField){Glyph("search",p.muted,Modifier.size(20.dp));Spacer(Modifier.width(8.dp))}
        BasicTextField(value,onValue,Modifier.weight(1f).focusRequester(focus).onFocusChanged{focused=it.isFocused;target.focus(it.isFocused)}.onPreviewKeyEvent{if(it.type==KeyEventType.KeyDown&&(it.key==Key.Enter||it.key==Key.NumPadEnter)){advance();true}else false}.testTag(tag),enabled=enabled,singleLine=true,textStyle=uiType(TypeRole.Body).copy(color=p.text),cursorBrush=SolidColor(p.accent),
            keyboardOptions=KeyboardOptions(imeAction=if(searchField)ImeAction.Search else if(nextFocus!=null)ImeAction.Next else ImeAction.Done),keyboardActions=KeyboardActions(onSearch={finish()},onDone={finish()},onNext={advance()}),
            decorationBox={inner->Box(Modifier.heightIn(min=maxOf(44.dp,with(LocalDensity.current){uiLeading(TypeRole.Body).toDp()+12.dp})),contentAlignment=Alignment.CenterStart){if(value.isEmpty())Text(placeholder,color=p.muted,style=uiType(TypeRole.Body),maxLines=1,overflow=TextOverflow.Ellipsis);inner()}})
        if(value.isNotEmpty())Box(Modifier.size(44.dp).clip(CircleShape).clickable(enabled=enabled,role=Role.Button,onClick={onValue("");focus.requestFocus()}).semantics{contentDescription=when(clearTag){"clearSearch"->"Hapus teks pencarian";"clearPurpose"->"Hapus teks tujuan";"clearRecipient"->"Hapus teks penerima";else->"Hapus teks nama folder"}}.testTag(clearTag),contentAlignment=Alignment.Center){
            Glyph("clear",p.muted,Modifier.size(19.dp))
        }else Spacer(Modifier.width(44.dp))
    }
}
@Composable private fun MenuRow(text:String,icon:String,enabled:Boolean=true,color:Color=LocalPalette.current.text,onClick:()->Unit){
    val p=LocalPalette.current
    val source=remember{MutableInteractionSource()}
    val pressed by source.collectIsPressedAsState()
    val focused by source.collectIsFocusedAsState()
    Row(Modifier.fillMaxWidth().heightIn(min=48.dp).clip(RoundedCornerShape(12.dp)).background(if(pressed||focused)p.secondary else Color.Transparent).clickable(enabled=enabled,role=Role.Button,interactionSource=source,indication=null,onClick=onClick).padding(horizontal=12.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
        if(icon.isNotEmpty())Glyph(icon,if(enabled)color else p.muted,Modifier.size(MenuIconSize))
        Text(if(enabled)text else "$text · belum tersedia",Modifier.weight(1f),color=if(enabled)color else p.muted,style=uiType(TypeRole.Headline),maxLines=if(LargeType)Int.MAX_VALUE else 2)
    }
}
@Composable private fun ConfirmPrompt(title:String,description:String,confirm:String,busy:Boolean=false,error:String?=null,tag:String?=null,onCancel:()->Unit,onConfirm:()->Unit){
    val p=LocalPalette.current
    Dialog(onDismissRequest={if(!busy)onCancel()}){
        Surface(shape=RoundedCornerShape(24.dp),color=p.panel,modifier=Modifier.widthIn(max=320.dp)){
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),horizontalAlignment=Alignment.CenterHorizontally){
                Column(Modifier.padding(horizontal=20.dp,vertical=18.dp),verticalArrangement=Arrangement.spacedBy(8.dp),horizontalAlignment=Alignment.CenterHorizontally){
                    Text(title,style=uiType(TypeRole.SheetTitle),textAlign=TextAlign.Center)
                    Text(description,style=uiType(TypeRole.Description),color=p.muted,textAlign=TextAlign.Center)
                    if(error!=null)Text(error,style=uiType(TypeRole.Error),color=p.danger,textAlign=TextAlign.Center)
                }
                HorizontalDivider(color=p.line)
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)){
                    Box(Modifier.weight(1f),contentAlignment=Alignment.Center){TextAction("Batal",enabled=!busy){onCancel()}}
                    Box(Modifier.width(1.dp).fillMaxHeight().background(p.line))
                    Box(Modifier.weight(1f),contentAlignment=Alignment.Center){TextAction(confirm,enabled=!busy,color=p.danger,tag=tag){onConfirm()}}
                }
            }
        }
    }
}
@Composable private fun RadialProgress(modifier:Modifier=Modifier,label:String="Memuat koleksi"){
    val p=LocalPalette.current
    val motion=LocalMotion.current
    val phase=if(motion){val animation=rememberInfiniteTransition(label="loading");val angle by animation.animateFloat(0f,12f,infiniteRepeatable(tween(900,easing=LinearEasing),RepeatMode.Restart),label="loading spokes");angle}else 0f
    Canvas(modifier.semantics{contentDescription=label;progressBarRangeInfo=ProgressBarRangeInfo.Indeterminate}){
        val w=size.minDimension;val active=if(motion)phase.toInt()%12 else 0
        repeat(12){i->rotate(i*30f,center){drawLine(p.accent.copy(alpha=(1f-((active-i+12)%12)/12f).coerceAtLeast(.16f)),Offset(center.x,center.y-w*.42f),Offset(center.x,center.y-w*.25f),strokeWidth=w*.075f,cap=StrokeCap.Round)}}
    }
}
// Both strings are measured so the taller mode reserves space; only the active mode is visible/accessible.
@Composable private fun StableScanText(first:String,second:String,idMode:Boolean,style:TextStyle,color:Color){
    Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center){
        listOf(first,second).forEachIndexed{index,value->
            val visible=(index==1)==idMode
            Text(value,Modifier.fillMaxWidth().then(if(visible)Modifier else Modifier.graphicsLayer{alpha=0f}.clearAndSetSemantics{}),
                style=style,color=color,textAlign=TextAlign.Center)
        }
    }
}
@Composable private fun ScanLanding(idMode:Boolean,notice:String?,onModeChange:(Boolean)->Unit,onClose:()->Unit,onCamera:()->Unit,onPhotos:()->Unit,enabled:Boolean){
    val p=LocalPalette.current
    Column(Modifier.fillMaxSize().background(p.bg).testTag("scanLanding")){
        Box(Modifier.fillMaxWidth().padding(horizontal=PageInset).padding(top=NavTop).height(NavHeight),contentAlignment=Alignment.Center){
            Text("Scan dokumen",Modifier.padding(horizontal=NavControl+8.dp),style=uiType(TypeRole.Navigation),maxLines=2,overflow=TextOverflow.Ellipsis,textAlign=TextAlign.Center)
            Box(Modifier.align(Alignment.CenterStart)){CircleControl("close","Tutup scan",onClick=onClose)}
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(horizontal=24.dp)){
            val available=maxHeight
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min=available).padding(vertical=16.dp),
                horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
                Canvas(Modifier.size(100.dp)){
                    val u=size.width/100f;val h=size.height/100f
                    val outline=Path().apply{
                        moveTo(33*u,7*h);lineTo(15*u,7*h);quadraticTo(7*u,7*h,7*u,15*h);lineTo(7*u,33*h)
                        moveTo(67*u,7*h);lineTo(85*u,7*h);quadraticTo(93*u,7*h,93*u,15*h);lineTo(93*u,33*h)
                        moveTo(93*u,67*h);lineTo(93*u,85*h);quadraticTo(93*u,93*h,85*u,93*h);lineTo(67*u,93*h)
                        moveTo(33*u,93*h);lineTo(15*u,93*h);quadraticTo(7*u,93*h,7*u,85*h);lineTo(7*u,67*h)
                    }
                    drawPath(outline,p.accent,style=Stroke(3.2f*u,cap=StrokeCap.Round,join=StrokeJoin.Round))
                    if(idMode){drawRoundRect(p.accent.copy(alpha=.13f),Offset(19*u,30*h),Size(62*u,40*h),CornerRadius(7*u));drawCircle(p.accent.copy(alpha=.7f),8*u,Offset(34*u,48*h));repeat(3){i->drawLine(p.accent.copy(alpha=.7f),Offset(48*u,(40+i*8)*h),Offset(72*u,(40+i*8)*h),strokeWidth=2.6f*u,cap=StrokeCap.Round)}}
                    else {drawRoundRect(p.accent.copy(alpha=.11f),Offset(22*u,16*h),Size(56*u,68*h),CornerRadius(9*u));repeat(4){i->drawLine(p.accent.copy(alpha=.6f),Offset(30*u,(35+i*11)*h),Offset((if(i==3)51 else if(i==1)63 else 71)*u,(35+i*11)*h),strokeWidth=2.7f*u,cap=StrokeCap.Round)}}
                }
                Spacer(Modifier.height(28.dp))
                StableScanText("Siapkan dokumenmu","Siapkan kartu identitasmu",idMode,uiType(TypeRole.PageTitle),p.text)
                Spacer(Modifier.height(12.dp))
                StableScanText("Foto dari atas dengan keempat sudut terlihat. Markvacy mencoba mengenali tepi; kamu tetap bisa mengoreksi hasilnya.","Ambil foto sisi depan dan belakang. Kedua sisi akan disimpan sebagai dua halaman.",idMode,uiType(TypeRole.Description),p.muted)
                Spacer(Modifier.height(20.dp))
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp)).background(p.secondary).padding(4.dp).testTag("scanModeControl"),horizontalArrangement=Arrangement.spacedBy(3.dp)){
                    SegmentButton("Dokumen",!idMode,Modifier.weight(1f)){onModeChange(false)}
                    SegmentButton("Kartu ID (2 sisi)",idMode,Modifier.weight(1f)){onModeChange(true)}
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    Box(Modifier.weight(1f)){PrimaryButton("Ambil foto",enabled,tag="scanCamera",onClick=onCamera)}
                    Box(Modifier.weight(1f).heightIn(min=48.dp).clip(CircleShape).background(p.secondary).clickable(enabled=enabled,role=Role.Button,onClick=onPhotos).testTag("scanPhotos").padding(12.dp),contentAlignment=Alignment.Center){Text("Pilih foto",style=uiType(TypeRole.Action),color=if(enabled)p.text else p.muted)}
                }
                Spacer(Modifier.height(12.dp))
                StableScanText("Kamera langsung jika tersedia. Jika tidak, pilih foto dari perangkat.","Pilih tepat dua foto dari galeri, atau ambil dua foto dengan kamera.",idMode,uiType(TypeRole.Metadata),p.muted)
            }
        }
        Text(notice?:"Belum ada halaman.",Modifier.fillMaxWidth().padding(horizontal=PageInset,vertical=16.dp),style=uiType(TypeRole.Metadata),color=p.muted,textAlign=TextAlign.Center)
    }
}

@Composable private fun StateView(title:String,description:String,action:String?,onAction:()->Unit){
    val p=LocalPalette.current
    Column(Modifier.fillMaxSize().padding(32.dp).then(if(LargeType)Modifier.verticalScroll(rememberScrollState())else Modifier),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
        Glyph("folder",p.muted,Modifier.size(50.dp));Spacer(Modifier.height(18.dp));Text(title,style=uiType(TypeRole.PageTitle),textAlign=TextAlign.Center)
        Text(description,color=p.muted,style=uiType(TypeRole.Description),textAlign=TextAlign.Center,modifier=Modifier.padding(vertical=10.dp))
        if(action!=null)PrimaryButton(action,onClick=onAction)
    }
}
@OptIn(ExperimentalFoundationApi::class)
@Composable private fun FolderCard(f:Folder,choosing:Boolean,selected:Boolean,click:()->Unit,longClick:()->Unit,compact:Boolean,entrance:()->Float){
    val p=LocalPalette.current
    val motion=LocalMotion.current
    val source=remember{MutableInteractionSource()}
    val pressed by source.collectIsPressedAsState()
    val focused by source.collectIsFocusedAsState()
    val scale by animateFloatAsState(if(selected).97f else if(pressed).98f else 1f,spatialSpring(motion,850f),label="folder selection")
    Column(Modifier.fillMaxWidth().graphicsLayer{scaleX=scale;scaleY=scale}.clip(RoundedCornerShape(20.dp))
        .then(if(focused)Modifier.border(2.dp,p.accent,RoundedCornerShape(20.dp))else Modifier)
        .combinedClickable(role=Role.Button,interactionSource=source,indication=null,onClick=click,onLongClick=longClick)
        .semantics{this.selected=selected;contentDescription="${f.name}, ${f.documents.size} dokumen"}
        .testTag("folder-${f.id}"),horizontalAlignment=Alignment.CenterHorizontally){
        Box(Modifier.padding(if(compact)3.dp else 8.dp).fillMaxWidth().aspectRatio(if(compact)1.61f else if(f.documents.isEmpty())2.6f else 2.17f)) {
            FolderArt(f.tone,f.documents.size,Modifier.matchParentSize(),selected,pressed,entrance)
            if(choosing)Box(Modifier.align(Alignment.BottomEnd).padding(end=if(compact)11.dp else 16.dp,bottom=if(compact)14.dp else 24.dp).size(if(compact)28.dp else 34.dp).clip(CircleShape).background(if(selected)p.primary else Color.White.copy(alpha=.80f)).border(1.5.dp,if(selected)p.primary else Color(0xFF73918A),CircleShape).testTag("folderCheck-${f.id}"),contentAlignment=Alignment.Center){if(selected)Glyph("check",Color.White,Modifier.size(18.dp))}
            else Box(Modifier.align(Alignment.BottomEnd).padding(end=14.dp,bottom=if(compact)13.dp else 24.dp).size(if(compact)30.dp else 36.dp).clip(CircleShape).background(Color.White.copy(alpha=.94f)),contentAlignment=Alignment.Center){Glyph("next",Color(0xFF244039),Modifier.size(18.dp))}
        }
        Text(f.name,Modifier.padding(horizontal=4.dp),style=uiType(if(compact)TypeRole.Label else TypeRole.Headline),maxLines=if(LargeType)2 else 1,overflow=TextOverflow.Ellipsis,textAlign=TextAlign.Center)
        Text("${f.documents.size} dokumen",style=uiType(TypeRole.Metadata),color=p.muted,modifier=Modifier.padding(top=3.dp,bottom=6.dp))
    }
}
internal fun paperEntryPhase(progress:Float,index:Int)=((progress-index*.10f)/.80f).coerceIn(0f,1f)
internal fun paperEntryLift(phase:Float)=if(phase<=0f||phase>=1f)0f else kotlin.math.sin(phase*kotlin.math.PI).toFloat()
@Composable private fun FolderArt(tone:Int,count:Int,modifier:Modifier,selected:Boolean,pressed:Boolean,entrance:()->Float){
    val palette=LocalPalette.current
    val pocket=when(tone){0->Color(0xFFF2B4B6);1->Color(0xFFB6C6F1);else->Color(0xFFAFD9CB)}
    val depth=when(tone){0->Color(0xFFCB8490);1->Color(0xFF8195CD);else->Color(0xFF77AC9C)}
    val motion=LocalMotion.current
    val fan by animateFloatAsState(if(selected)1f else if(pressed).22f else 0f,spatialSpring(motion,650f),label="paper fan")
    Canvas(modifier){
        val w=size.width;val h=size.height
        val radius=h*.17f
        val top=if(count==0).07f else .265f
        val backOffset=Offset(w*.025f,h*top);val backSize=Size(w*.95f,h*(.97f-top))
        drawRoundRect(Color.Black.copy(alpha=.10f),Offset(w*.018f,h*(top-.015f)),Size(w*.964f,h*(1f-top+.015f)),CornerRadius(radius))
        drawRoundRect(Brush.verticalGradient(listOf(Color.White,pocket,depth),startY=h*top,endY=h),backOffset,backSize,CornerRadius(radius))
        drawRoundRect(Color.White.copy(alpha=.75f),backOffset,backSize,CornerRadius(radius),style=Stroke(h*.018f))
        val paperColors=listOf(Color(0xFFCCE5EB),Color(0xFFF9E5B8),Color(0xFFAED4C7))
        val n=count.coerceIn(0,3)
        for(i in 0 until n){
            val side=i-(n-1)/2f
            // Paper-specific lift and spread, settled by the end of the shared entry animation.
            val phase=paperEntryPhase(entrance(),i)
            val lift=paperEntryLift(phase)
            val spread=max(fan,lift*.48f)
            val paperW=w*(if(n==1).47f else .33f-.045f*spread)
            val paperCenter=w*(.5f+side*(if(n==2).25f+.075f*spread else .267f+.032f*spread))
            val x=paperCenter-paperW/2
            val y=h*(.14f-.085f*spread+.035f*(1f-phase)-.018f*lift+if(side==0f)0f else .018f)
            val ph=h*.74f
            rotate(side*(7f+6f*spread),Offset(x+paperW/2,y+ph/2)){
                val rad=h*.115f
                drawRoundRect(Color.Black.copy(alpha=.07f),Offset(x,y+h*.018f),Size(paperW,ph),CornerRadius(rad))
                drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(alpha=.95f),paperColors[i],paperColors[i]),startY=y,endY=y+ph*.8f),Offset(x,y),Size(paperW,ph),CornerRadius(rad))
                drawRoundRect(Color.White.copy(alpha=.85f),Offset(x,y),Size(paperW,ph),CornerRadius(rad),style=Stroke(h*.012f))
                val ink=Color(0xFF4D7377).copy(alpha=.78f);val a=x+paperW*.36f;val z=y+ph*.37f;val q=h*.20f
                val doc=Path().apply{moveTo(a,z);lineTo(a+q*.55f,z);lineTo(a+q,z+q*.43f);lineTo(a+q,z+q*1.18f);lineTo(a,z+q*1.18f);close();moveTo(a+q*.55f,z);lineTo(a+q*.55f,z+q*.43f);lineTo(a+q,z+q*.43f)}
                drawPath(doc,ink,style=Stroke(h*.022f,cap=StrokeCap.Round,join=StrokeJoin.Round))
                drawLine(ink,Offset(a+q*.2f,z+q*.72f),Offset(a+q*.8f,z+q*.72f),strokeWidth=h*.015f,cap=StrokeCap.Round)
            }
        }
        val frontY=if(count==0).28f else .46f
        val front=Offset(w*.045f,h*frontY);val frontSize=Size(w*.91f,h*(.93f-frontY))
        drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(alpha=.62f),pocket.copy(alpha=.94f),pocket,depth),startY=front.y,endY=h*.98f),front,frontSize,CornerRadius(h*.145f))
        drawRoundRect(Brush.radialGradient(listOf(Color.White.copy(alpha=.43f),Color.Transparent),center=Offset(w*.38f,h*.57f),radius=w*.55f),front,frontSize,CornerRadius(h*.145f))
        drawRoundRect(Color.White.copy(alpha=.72f),front,frontSize,CornerRadius(h*.145f),style=Stroke(h*.009f))
        if(selected)drawRoundRect(palette.accent,front,frontSize,CornerRadius(h*.145f),style=Stroke(2.dp.toPx()))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable private fun DocumentRow(d:SampleDocument,services:PlatformServices,choosing:Boolean,selected:Boolean,onClick:()->Unit,onLong:()->Unit){
    val p=LocalPalette.current
    val motion=LocalMotion.current
    val source=remember{MutableInteractionSource()};val pressed by source.collectIsPressedAsState();val focused by source.collectIsFocusedAsState()
    val tint=if(p==dark)Color(0xFF1C2D28)else Color(0xFFE5F0EB)
    val fill by animateColorAsState(if(selected)tint else if(pressed)p.secondary else p.bg,spatialSpring(motion,650f),label="document selection")
    Column(Modifier.background(fill)){
        Row(Modifier.fillMaxWidth().background(fill)
            .then(if(focused)Modifier.border(1.5.dp,p.accent)else Modifier)
            .combinedClickable(role=Role.Button,interactionSource=source,indication=null,onClick=onClick,onLongClick=onLong)
            .semantics{this.selected=selected}.testTag("document-${d.id}").padding(vertical=8.dp,horizontal=PageInset),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
            val asset=d.assets.firstOrNull()
            Box(Modifier.size(62.dp,64.dp).testTag("documentThumb-${d.id}")){
                if(d.isLocked)Box(Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)).background(p.secondary),contentAlignment=Alignment.Center){Glyph("lock",p.accent,Modifier.size(26.dp))}
                else if(asset==null)PaperPreview(Modifier.fillMaxSize())
                else LocalPage(asset,services,Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)).background(p.secondary),true)

            }
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
                Text(d.name,style=uiType(TypeRole.Headline),maxLines=if(LargeType)3 else 2,overflow=TextOverflow.Ellipsis)
                Text(listOf(if(d.isLocked)"Terkunci" else if(d.isSample)"Contoh" else if(d.baked||d.watermark.text().isNotBlank())"Watermark" else "Asli","${d.pages} halaman",d.created.takeIf{it.isNotEmpty()},if(d.favorite)"Favorit" else null,d.tag.takeIf{it.isNotEmpty()}).filterNotNull().joinToString(" · "),style=uiType(TypeRole.Metadata),color=p.muted,maxLines=2)
            }
            // In selection mode every row has the same trailing accessory slot.
            // The entire row toggles selection; the thumbnail remains unobstructed.
            if(choosing){
                val checkScale by animateFloatAsState(if(selected)1f else .92f,spatialSpring(motion,850f),label="trailing check")
                val checkFill by animateColorAsState(if(selected)p.primary else Color.Transparent,spatialSpring(motion,850f),label="check fill")
                Box(Modifier.size(24.dp).graphicsLayer{scaleX=checkScale;scaleY=checkScale}.clip(CircleShape)
                    .background(checkFill).border(1.5.dp,if(selected)p.primary else p.muted,CircleShape)
                    .testTag("documentCheck-${d.id}"),contentAlignment=Alignment.Center){
                    if(selected)Glyph("check",Color.White,Modifier.size(16.dp))
                }
            }
        }
        // Constant-height inset separators keep selected rows distinct.
        HorizontalDivider(Modifier.padding(start=90.dp,end=PageInset),color=p.line.copy(alpha=if(selected).38f else .52f))
    }
}
@Composable private fun LocalPage(asset:PageAsset,services:PlatformServices,modifier:Modifier,thumb:Boolean=false){
    val p=LocalPalette.current
    key(asset.key,thumb){
        val result by produceState<Pair<Boolean,ImageBitmap?>>(true to null,asset.key,thumb){
            val decoded=try{services.loadPage(asset,thumb)}catch(e:CancellationException){throw e}catch(_:Exception){null}
            value=false to decoded
        }
        Box(modifier,contentAlignment=Alignment.Center){
            val bitmap=result.second
            if(bitmap!=null)Image(bitmap,contentDescription="Halaman dokumen",modifier=Modifier.fillMaxSize(),contentScale=ContentScale.Fit)
            else if(result.first&&!thumb)RadialProgress(Modifier.size(24.dp),"Memuat pratinjau")
            else if(!thumb&&!result.first)Text("Pratinjau tidak dapat dimuat.",style=uiType(TypeRole.Error),color=p.muted,textAlign=TextAlign.Center)
            else Glyph("document",p.muted,Modifier.size(24.dp))
        }
    }
}
@Composable private fun PasswordField(value:String,onValue:(String)->Unit,tag:String,requester:FocusRequester?=null,nextFocus:FocusRequester?=null){
    val p=LocalPalette.current
    var focused by remember{mutableStateOf(false)}
    val ownFocus=remember{FocusRequester()}
    val focus=requester?:ownFocus
    val manager=LocalFocusManager.current
    val keyboard=LocalSoftwareKeyboardController.current
    val bring=remember{BringIntoViewRequester()}
    fun finish(){manager.clearFocus();keyboard?.hide()}
    fun advance(){if(nextFocus!=null)nextFocus.requestFocus()else finish()}
    val target=rememberInputTarget{finish()}
    LaunchedEffect(focused){if(focused){kotlinx.coroutines.delay(100);bring.bringIntoView()}}
    BasicTextField(value,onValue,Modifier.fillMaxWidth().heightIn(min=46.dp).onGloballyPositioned{target.bounds=it.boundsInRoot()}.bringIntoViewRequester(bring).focusRequester(focus).clip(RoundedCornerShape(12.dp)).background(p.secondary).border(if(focused)1.5.dp else 1.dp,if(focused)p.accent else p.line,RoundedCornerShape(12.dp)).padding(12.dp).onFocusChanged{focused=it.isFocused;target.focus(it.isFocused)}.onPreviewKeyEvent{if(it.type==KeyEventType.KeyDown&&(it.key==Key.Enter||it.key==Key.NumPadEnter)){advance();true}else false}.testTag(tag),
        textStyle=uiType(TypeRole.Body).copy(color=p.text),singleLine=true,cursorBrush=SolidColor(p.accent),visualTransformation=PasswordVisualTransformation(),
        keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password,imeAction=if(nextFocus!=null)ImeAction.Next else ImeAction.Done),keyboardActions=KeyboardActions(onDone={finish()},onNext={advance()}),
        decorationBox={inner->Box(contentAlignment=Alignment.CenterStart){if(value.isEmpty())Text("Masukkan kata sandi",color=p.muted,style=uiType(TypeRole.Body),maxLines=1,overflow=TextOverflow.Ellipsis);inner()}})
}
@Composable private fun SheetTitle(title:String,description:String?){
    val p=LocalPalette.current;Text(title,style=uiType(TypeRole.SheetTitle))
    if(description!=null)Text(description,color=p.muted,style=uiType(TypeRole.Description))
}
@Composable private fun SourceRow(icon:String,title:String,subtitle:String,enabled:Boolean=true,onClick:()->Unit){
    val p=LocalPalette.current
    val source=remember{MutableInteractionSource()};val pressed by source.collectIsPressedAsState()
    Column{
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if(pressed)p.secondary else Color.Transparent).clickable(enabled=enabled,role=Role.Button,interactionSource=source,indication=null,onClick=onClick).padding(horizontal=12.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)){
            Glyph(icon,if(enabled)p.accent else p.muted,Modifier.size(IconSize))
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){Text(title,style=uiType(TypeRole.Headline),color=if(enabled)p.text else p.muted);Text(if(enabled)subtitle else "Belum tersedia",style=uiType(TypeRole.Metadata),color=p.muted)}
        }
        HorizontalDivider(color=p.line.copy(alpha=.55f))
    }
}
@Composable private fun RadioOption(label:String,selected:Boolean,enabled:Boolean=true,onClick:()->Unit){
    val p=LocalPalette.current
    Row(Modifier.fillMaxWidth().heightIn(min=46.dp).clip(RoundedCornerShape(12.dp)).background(p.secondary).selectable(selected,enabled=enabled,role=Role.RadioButton,onClick=onClick).padding(horizontal=12.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically){
        Text(label,Modifier.weight(1f),style=uiType(TypeRole.Headline),color=if(enabled)p.text else p.muted)
        Box(Modifier.size(20.dp).border(1.5.dp,if(selected)p.accent else p.muted,CircleShape),contentAlignment=Alignment.Center){if(selected)Box(Modifier.size(13.dp).background(p.accent,CircleShape))}
    }
}
@Composable private fun SegmentButton(label:String,selected:Boolean,modifier:Modifier=Modifier,onClick:()->Unit){
    val p=LocalPalette.current
    Box(modifier.heightIn(min=44.dp).clip(RoundedCornerShape(14.dp)).background(if(selected)p.panel else p.secondary).selectable(selected,role=Role.Tab,onClick=onClick).padding(horizontal=6.dp),contentAlignment=Alignment.Center){Text(label,color=if(selected)p.accent else p.muted,style=uiType(TypeRole.Action),maxLines=if(LargeType)3 else 1,overflow=TextOverflow.Ellipsis,textAlign=TextAlign.Center)}
}
@Composable private fun SheetActions(action:String,enabled:Boolean,onCancel:()->Unit,cancelLabel:String="Batal",onConfirm:()->Unit){
    val p=LocalPalette.current
    val cancel:@Composable (Modifier)->Unit={m->Box(m.heightIn(min=48.dp).clip(CircleShape).background(p.secondary).clickable(role=Role.Button,onClick=onCancel).padding(12.dp),contentAlignment=Alignment.Center){Text(cancelLabel,style=uiType(TypeRole.Action),textAlign=TextAlign.Center)}}
    if(LargeType)Column(Modifier.fillMaxWidth().padding(top=8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        PrimaryButton(action,enabled,onClick=onConfirm)
        cancel(Modifier.fillMaxWidth())
    }else Row(Modifier.fillMaxWidth().padding(top=8.dp),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically){
        cancel(Modifier.weight(1f))
        Box(Modifier.weight(1f)){PrimaryButton(action,enabled,onClick=onConfirm)}
    }
}
@Composable private fun SaveControl(enabled:Boolean,text:String,busy:Boolean=false,onClick:()->Unit){
    val p=LocalPalette.current
    val source=remember{MutableInteractionSource()};val pressed by source.collectIsPressedAsState();val focused by source.collectIsFocusedAsState()
    val scale by animateFloatAsState(if(pressed&&enabled).96f else 1f,spatialSpring(LocalMotion.current,1000f),label="save press")
    Box(Modifier.width(SaveWidth).heightIn(min=maxOf(NavControl,with(LocalDensity.current){uiLeading(TypeRole.Action).toDp()+12.dp})).graphicsLayer{scaleX=scale;scaleY=scale}.clip(CircleShape).background(if(enabled)p.primary else p.secondary).then(if(focused)Modifier.border(2.dp,p.accent,CircleShape)else Modifier).clickable(enabled=enabled,role=Role.Button,interactionSource=source,indication=null,onClick=onClick).testTag("saveSample"),contentAlignment=Alignment.Center){
        if(busy)RadialProgress(Modifier.size(20.dp),"Menyimpan") else Text(text,style=uiType(TypeRole.Action),color=if(enabled)Color.White else p.muted,maxLines=1,overflow=TextOverflow.Ellipsis)
    }
}
@Composable private fun DockAction(icon:String,label:String,modifier:Modifier=Modifier,enabled:Boolean=true,selected:Boolean=false,color:Color=LocalPalette.current.text,tag:String?=null,primary:Boolean=false,twoLine:Boolean=false,onClick:()->Unit){
    val p=LocalPalette.current
    val source=remember{MutableInteractionSource()};val pressed by source.collectIsPressedAsState();val focused by source.collectIsFocusedAsState()
    val scale by animateFloatAsState(if(pressed&&enabled).95f else 1f,spatialSpring(LocalMotion.current,1000f),label="dock press")
    val tint=if(!enabled)p.muted.copy(alpha=.55f) else if(primary)Color.White else if(selected)p.accent else color
    val m=modifier.heightIn(min=48.dp).graphicsLayer{scaleX=scale;scaleY=scale}.clip(RoundedCornerShape(25.dp)).background(if(primary&&enabled)p.primary else if(selected||focused)p.secondary else Color.Transparent)
        .then(if(focused)Modifier.border(2.dp,p.accent,RoundedCornerShape(25.dp))else Modifier)
        .clickable(enabled=enabled,role=Role.Button,interactionSource=source,indication=null,onClick=onClick)
        .semantics{contentDescription=if(enabled)label else "$label (belum tersedia)";this.selected=selected}.padding(vertical=5.dp)
    Column(if(tag==null)m else m.testTag(tag),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
        Glyph(icon,tint,Modifier.size(IconSize))
        val wrap=twoLine&&!LargeType
        val visibleLabel=if(wrap)when(label){"Pindah/Salin"->"Pindah/\nSalin";"Gabung PDF"->"Gabung\nPDF";"Ubah nama"->"Ubah\nnama";else->label}else label
        val labelHeight=if(wrap)with(LocalDensity.current){uiLeading(TypeRole.Dock).toDp()*2}else 0.dp
        Box(Modifier.fillMaxWidth().heightIn(min=labelHeight).padding(horizontal=2.dp),contentAlignment=Alignment.TopCenter){
            Text(visibleLabel,color=tint,style=uiType(if(selected||primary)TypeRole.DockActive else TypeRole.Dock),maxLines=2,overflow=TextOverflow.Ellipsis,textAlign=TextAlign.Center)
        }
    }
}
@Composable private fun SamplePreview(d:SampleDocument,draft:SampleWatermark,onChange:(SampleWatermark)->Unit,services:PlatformServices,format:OutputFormat,onFormat:(OutputFormat)->Unit,onPage:(Int)->Unit,onExport:()->Unit,autoCrop:Boolean=false,allowPanelBack:Boolean=true,onCrop:(Int,FloatArray,Int)->Unit){
    val p=LocalPalette.current
    val scope=rememberCoroutineScope()
    val motion=LocalMotion.current
    var tab by remember(d.id){mutableIntStateOf(-1)}
    var lastTab by remember(d.id){mutableIntStateOf(0)}
    val keyboard=LocalSoftwareKeyboardController.current
    val focus=LocalFocusManager.current
    // One bounded, interruptible layout animation. No outgoing slide surface can linger
    // underneath the independently positioned dock or reserve invisible canvas space.
    val inspectorProgress=remember(d.id){Animatable(0f)}
    var inspectorMounted by remember(d.id){mutableStateOf(false)}
    var dragY by remember(d.id){mutableFloatStateOf(0f)}
    var settleJob by remember(d.id){mutableStateOf<Job?>(null)}
    val inspectorOpen=tab>=0
    LaunchedEffect(inspectorOpen,motion){
        if(inspectorOpen)inspectorMounted=true
        val target=if(inspectorOpen)1f else 0f
        if(motion)inspectorProgress.animateTo(target,tween(
            durationMillis=if(inspectorOpen)220 else 180,easing=FastOutSlowInEasing))
        else inspectorProgress.snapTo(target)
        if(!inspectorOpen){inspectorMounted=false;dragY=0f}
    }
    DisposableEffect(d.id){onDispose{settleJob?.cancel()}}
    fun dismissInspector(){tab=-1;settleJob?.cancel();focus.clearFocus();keyboard?.hide()}
    fun setTab(index:Int){
        if(tab==index)dismissInspector()
        else {
            settleJob?.cancel();dragY=0f
            lastTab=index;tab=index
            focus.clearFocus();keyboard?.hide()
        }
    }
    var full by remember(d.id){mutableStateOf(false)}
    var cropping by remember(d.id){mutableStateOf(autoCrop)}
    var before by remember(d.id){mutableStateOf(false)}
    val pager=rememberPagerState(pageCount={d.pages})
    LaunchedEffect(pager.currentPage){onPage(pager.currentPage)}
    fun go(page:Int){scope.launch{if(motion)pager.animateScrollToPage(page)else pager.scrollToPage(page)}}
    val canCrop=services.supportsFiles&&!d.isSample
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal=PageInset)){
        val panelHeight=if(LargeType)minOf(440.dp,maxHeight*(if(LocalDensity.current.fontScale*LocalUiTypography.current.scale>=1.7f).36f else .43f))else minOf(338.dp,maxHeight*.47f)
        Column(Modifier.fillMaxSize(),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)){
            Box(Modifier.weight(1f).fillMaxWidth().testTag("editorCanvas").pointerInput(tab){if(tab>=0)detectTapGestures(onTap={dismissInspector()})},contentAlignment=Alignment.Center){
                HorizontalPager(pager,Modifier.fillMaxSize(),pageSpacing=12.dp){page->
                    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal=4.dp,vertical=8.dp),contentAlignment=Alignment.Center){
                        val asset=d.assets.getOrNull(page)
                        val ratio=asset?.let{it.width.toFloat()/it.height}?:.72f
                        val w=minOf(maxWidth,maxHeight*ratio)
                        SamplePage(draft,before,page+1,Modifier.width(w).aspectRatio(ratio)
                            .pointerInput(d.id,tab){detectTapGestures(onTap={if(tab>=0)dismissInspector()},onLongPress={before=true},onPress={tryAwaitRelease();before=false})},asset,services)
                    }
                }
            }
            val hint=if(before)"Sebelum watermark" else if(draft.text().isNotBlank())"Tahan gambar untuk lihat sebelum watermark" else "Dokumen siap diedit ulang."
            Row(Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("canvasTools"),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                CircleControl("crop",if(canCrop)"Potong foto" else "Potong foto (contoh)",onClick={dismissInspector();cropping=true},enabled=canCrop)
                Box(Modifier.weight(1f),contentAlignment=Alignment.Center){
                    if(d.pages>1)Row(Modifier.clip(RoundedCornerShape(28.dp)).background(p.panel).border(1.dp,p.line,RoundedCornerShape(28.dp)).padding(horizontal=2.dp),verticalAlignment=Alignment.CenterVertically){
                        CircleControl("back","Sebelumnya",{go((pager.currentPage-1).coerceAtLeast(0))},enabled=pager.currentPage>0)
                        Text("${pager.currentPage+1} / ${d.pages}",style=uiType(TypeRole.Data),color=p.muted,modifier=Modifier.padding(horizontal=8.dp))
                        CircleControl("next","Berikutnya",{go((pager.currentPage+1).coerceAtMost(d.pages-1))},enabled=pager.currentPage<d.pages-1)
                    }else if(!LargeType)Text(hint,color=p.muted,style=uiType(TypeRole.Metadata),textAlign=TextAlign.Center)
                }
                CircleControl("expand","Pratinjau layar penuh",onClick={dismissInspector();full=true})
            }
            if(d.pages>1||LargeType)Text(hint,color=p.muted,style=uiType(TypeRole.Metadata),textAlign=TextAlign.Center)
            // Keep the slot boundary clipped and animate only its measured height.
            // The progress is read in layout, not by recomposing the photo or the dock each frame.
            Box(Modifier.fillMaxWidth().clipToBounds().layout{measurable,constraints->
                val fullHeight=panelHeight.roundToPx()
                val visibleHeight=(fullHeight*inspectorProgress.value.coerceIn(0f,1f)).roundToInt()
                    .coerceIn(constraints.minHeight,constraints.maxHeight)
                val child=measurable.measure(constraints.copy(minHeight=visibleHeight,maxHeight=visibleHeight))
                layout(child.width,visibleHeight){child.placeRelative(0,0)}
            }.testTag("editorInspectorSlot")){
              if(inspectorOpen||inspectorMounted){
                val scroll=rememberScrollState()
                LaunchedEffect(tab){if(tab>=0)scroll.scrollTo(0)}
                val threshold=with(LocalDensity.current){68.dp.toPx()}
                val flick=with(LocalDensity.current){850.dp.toPx()}
                val currentDismiss by rememberUpdatedState(::dismissInspector)
                fun finishDrag(velocity:Float){
                    settleJob?.cancel()
                    if(dragY>threshold||dragY>8f&&velocity>flick){currentDismiss()}
                    else settleJob=scope.launch{Animatable(dragY).animateTo(0f,if(motion)tween(140,easing=FastOutSlowInEasing)else snap()){dragY=value.coerceAtLeast(0f)}}
                }
                val dragState=rememberDraggableState{delta->dragY=(dragY+delta).coerceAtLeast(0f)}
                val nested=remember(scroll,threshold,flick,motion){object:NestedScrollConnection{
                    override fun onPostScroll(consumed:Offset,available:Offset,source:NestedScrollSource):Offset {
                        if(source!=NestedScrollSource.UserInput||available.y<=0f||scroll.value>0)return Offset.Zero
                        settleJob?.cancel();dragY=(dragY+available.y).coerceAtLeast(0f);return Offset(0f,available.y)
                    }
                    override fun onPreScroll(available:Offset,source:NestedScrollSource):Offset {
                        if(source!=NestedScrollSource.UserInput||dragY<=0f||available.y>=0f)return Offset.Zero
                        val consumed=max(-dragY,available.y);dragY+=consumed;return Offset(0f,consumed)
                    }
                    override suspend fun onPreFling(available:Velocity):Velocity{
                        if(dragY<=0f)return Velocity.Zero
                        finishDrag(available.y);return Velocity(0f,available.y)
                    }
                }}
                // Measure the content at its full inspector height even as the visible slot shrinks.
                Column(Modifier.fillMaxWidth().wrapContentHeight(Alignment.Top,unbounded=true).height(panelHeight).graphicsLayer{translationY=dragY}.clip(RoundedCornerShape(24.dp)).background(p.panel).border(1.dp,p.line,RoundedCornerShape(24.dp)).testTag("editorInspector")){
                    Box(Modifier.fillMaxWidth().height(34.dp).testTag("editorHandle").draggable(dragState,Orientation.Vertical,onDragStarted={settleJob?.cancel()},onDragStopped={finishDrag(it)}).clickable(role=Role.Button,onClick={dismissInspector()}).semantics{contentDescription="Tutup pengaturan"},contentAlignment=Alignment.Center){Box(Modifier.width(36.dp).height(4.dp).clip(CircleShape).background(p.line))}
                    Column(Modifier.weight(1f).nestedScroll(nested).verticalScroll(scroll).padding(horizontal=16.dp).padding(bottom=12.dp),verticalArrangement=Arrangement.spacedBy(if((if(tab>=0)tab else lastTab)==0)4.dp else 7.dp)){
                        when(if(tab>=0)tab else lastTab){
                            0->WatermarkContent(draft,onChange,services.today())
                            1->WatermarkStyle(draft,onChange)
                            2->{
                                Text("Format hasil",style=uiType(TypeRole.Label),color=p.muted)
                                val labels=listOf("Lossless","Ukuran kecil","Semua halaman","Paket PNG")
                                val cardMin=with(LocalDensity.current){maxOf(64.dp,uiLeading(TypeRole.Headline).toDp()+uiLeading(TypeRole.Metadata).toDp()*(if(fontScale*LocalUiTypography.current.scale>1.1f)2 else 1)+20.dp)}
                                OutputFormat.entries.chunked(2).forEach{pair->Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),horizontalArrangement=Arrangement.spacedBy(7.dp)){pair.forEach{f->
                                    Box(Modifier.weight(1f).fillMaxHeight().heightIn(min=cardMin).testTag("format-${f.name}").clip(RoundedCornerShape(13.dp)).background(if(format==f)p.selected else p.secondary).border(1.dp,if(format==f)p.accent else p.line,RoundedCornerShape(13.dp)).selectable(format==f,role=Role.RadioButton,onClick={onFormat(f)}).padding(10.dp)){
                                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){Column(Modifier.weight(1f)){Text(f.label,style=uiType(TypeRole.Headline));Text(labels[f.ordinal],style=uiType(TypeRole.Metadata),color=p.muted,maxLines=if(LargeType)3 else 2)}
                                            if(format==f)Glyph("check",p.accent,Modifier.size(18.dp))}
                                    }
                                }}}
                                Text(if(draft.text().isBlank())"Hasil tanpa watermark." else "Hasil dengan watermark.",style=uiType(TypeRole.Metadata),color=p.muted)
                                Text(if(format==OutputFormat.PDF||format==OutputFormat.ZIP)"Semua ${d.pages} halaman." else "Hanya halaman aktif.",color=p.muted,style=uiType(TypeRole.Metadata))
                            }
                        }
                    }
                }
              }
            }
            val dock=Modifier.fillMaxWidth().clip(RoundedCornerShape(31.dp)).background(p.panel).border(1.dp,p.line,RoundedCornerShape(31.dp)).padding(4.dp).testTag("editorDock")
            if(LargeType)Column(dock,verticalArrangement=Arrangement.spacedBy(4.dp)){
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                    DockAction("text","Isi",Modifier.weight(1f),selected=tab==0,tag="editorContent"){setTab(0)}
                    DockAction("sliders","Tampilan",Modifier.weight(1f),selected=tab==1,tag="editorStyle"){setTab(1)}
                }
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                    DockAction("document","Hasil",Modifier.weight(1f),selected=tab==2,tag="editorResult"){setTab(2)}
                    DockAction("export","Ekspor",Modifier.weight(1f),enabled=services.supportsFiles,primary=true){onExport()}
                }
            } else Row(dock,verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)){
                DockAction("text","Isi",Modifier.weight(1f),selected=tab==0,tag="editorContent"){setTab(0)}
                DockAction("sliders","Tampilan",Modifier.weight(1f),selected=tab==1,tag="editorStyle"){setTab(1)}
                DockAction("document","Hasil",Modifier.weight(1f),selected=tab==2,tag="editorResult"){setTab(2)}
                DockAction("export","Ekspor",Modifier.width(60.dp).heightIn(min=56.dp),enabled=services.supportsFiles,primary=true){onExport()}
            }
            Spacer(Modifier.height(DockInset-8.dp))
        }
    }
    PlatformBackHandler(allowPanelBack&&tab>=0&&!full&&!cropping){dismissInspector()}
    if(full)FullPage(d,draft,pager.currentPage,services,{go(it)},{full=false})
    if(cropping&&canCrop)CropPage(d.assets[pager.currentPage],services,{cropping=false},{rect,filter->cropping=false;onCrop(pager.currentPage,rect,filter)})
}
private val inkColors=listOf(Color(0xFFB52C34),Color(0xFF242729),Color.White,Color(0xFF176F58),Color(0xFF22599B))
private val inkCodes=listOf("#B52C34","#242729","#FFFFFF","#176F58","#22599B")
private fun SampleWatermark.ink():Color=if(color==5)Color(customHex.removePrefix("#").toLongOrNull(16)?.or(0xff000000L)?:0xffb52c34L)else inkColors[color]
@Composable private fun SamplePage(draft:SampleWatermark,before:Boolean,page:Int,modifier:Modifier,asset:PageAsset?=null,services:PlatformServices?=null){
    val font=when(draft.font){1->FontFamily.Serif;2->FontFamily.Monospace;else->FontFamily.SansSerif}
    val label=draft.text()
    val measurer=rememberTextMeasurer()
    Box(modifier.clip(RoundedCornerShape(8.dp)).background(Color.White)){
        if(asset!=null&&services!=null)LocalPage(asset,services,Modifier.matchParentSize())else PaperPreview(Modifier.matchParentSize())
        if(!before&&label.isNotBlank())Spacer(Modifier.matchParentSize().drawWithCache{
            val w=size.width;val h=size.height;val diag=hypot(w,h)
            val fontPx=min(w,h)*draft.size/400f
            val layout=measurer.measure(label,style=TextStyle(color=draft.ink().copy(alpha=draft.opacity),fontSize=fontPx.toSp(),fontFamily=font,fontWeight=if(draft.bold)FontWeight.Bold else FontWeight.Normal,fontStyle=if(draft.italic)FontStyle.Italic else FontStyle.Normal,textDecoration=if(draft.underline)TextDecoration.Underline else TextDecoration.None),maxLines=1,softWrap=false,constraints=Constraints(maxWidth=100000))
            val step=max(layout.size.width+fontPx*1.6f,w*.45f);val gap=diag/(draft.density+4)
            onDrawBehind { clipRect{rotate(draft.angle,center){
                var y=h/2-diag/2;var row=0
                while(y<h/2+diag/2){var x=w/2-diag/2-(if(row%2==0)0f else step/2);while(x<w/2+diag/2){drawText(layout,topLeft=Offset(x,y-layout.firstBaseline));x+=step};y+=gap;row++}
            }} }
        })
        if(asset==null)Text("Contoh · $page",Modifier.align(Alignment.BottomEnd).padding(8.dp),fontSize=10.sp,color=Color(0xFF657B73))
    }
}
@Composable private fun WatermarkContent(draft:SampleWatermark,onChange:(SampleWatermark)->Unit,today:String){
    val p=LocalPalette.current
    var preset by remember{mutableStateOf(false)}
    var dateOpen by remember{mutableStateOf(false)}
    val recipientFocus=remember{FocusRequester()}
    Text("Isi watermark",style=uiType(TypeRole.Label),color=p.muted)
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
        Text("Tujuan penggunaan",Modifier.weight(1f),style=uiType(TypeRole.Label))
        Box{TextAction("Preset",horizontalPadding=6.dp){preset=true}
            DropdownMenu(expanded=preset,onDismissRequest={preset=false}){
                listOf("Lamaran kerja","Verifikasi identitas","Pembukaan rekening","Administrasi","Pengajuan sewa","Pengajuan kredit").forEach{
                    DropdownMenuItem(text={Text(it,style=uiType(TypeRole.Headline))},onClick={onChange(draft.copy(purpose="Hanya untuk "+it.lowercase()));preset=false})
                }
            }
        }
    }
    CleanField(draft.purpose,{onChange(draft.copy(purpose=it.take(160)))},"Hanya untuk verifikasi pendaftaran",Modifier.fillMaxWidth(),"purpose","clearPurpose",nextFocus=recipientFocus)
    HorizontalDivider(color=p.line.copy(alpha=.5f))
    Text("Penerima (opsional)",style=uiType(TypeRole.Label))
    CleanField(draft.recipient,{onChange(draft.copy(recipient=it.take(80)))},"Nama perusahaan atau instansi",Modifier.fillMaxWidth(),"recipient","clearRecipient",requester=recipientFocus)
    HorizontalDivider(color=p.line.copy(alpha=.5f))
    Text("Tanggal",style=uiType(TypeRole.Label))
    val dateLabel=if(draft.date.isNotEmpty())displayDate(draft.date)else "Pilih tanggal"
    if(LargeType){
        SelectField(dateLabel,Modifier.fillMaxWidth(),"calendar"){dateOpen=true}
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Text("Kapital",Modifier.weight(1f),style=uiType(TypeRole.Label))
            Switch(draft.uppercase,{onChange(draft.copy(uppercase=it))},colors=SwitchDefaults.colors(checkedTrackColor=p.primary))
        }
    } else Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
        SelectField(dateLabel,Modifier.weight(1f),"calendar"){dateOpen=true}
        Text("Kapital",style=uiType(TypeRole.Label))
        Switch(draft.uppercase,{onChange(draft.copy(uppercase=it))},colors=SwitchDefaults.colors(checkedTrackColor=p.primary))
    }
    if(dateOpen)DatePickerDialog(draft.date,today,{dateOpen=false},{onChange(draft.copy(date=it));dateOpen=false})
}
private fun displayDate(date:String):String=if(date.isBlank())"" else date.split("-").let{(y,m,d)->"${d.toInt()} ${listOf("Jan","Feb","Mar","Apr","Mei","Jun","Jul","Agu","Sep","Okt","Nov","Des")[m.toInt()-1]} $y"}
@Composable private fun SelectField(value:String,modifier:Modifier=Modifier,icon:String="down",onClick:()->Unit){
    val p=LocalPalette.current
    Row(modifier.heightIn(min=46.dp).clip(RoundedCornerShape(12.dp)).background(p.secondary).border(1.dp,p.line,RoundedCornerShape(12.dp)).clickable(role=Role.Button,onClick=onClick).padding(horizontal=10.dp),verticalAlignment=Alignment.CenterVertically){
        Text(value,Modifier.weight(1f),style=uiType(TypeRole.Body),maxLines=1,overflow=TextOverflow.Ellipsis);Glyph(icon,p.muted,Modifier.size(18.dp))
    }
}
@Composable private fun DatePickerDialog(initial:String,today:String,onClose:()->Unit,onSelect:(String)->Unit){
    val p=LocalPalette.current
    val seed=initial.ifBlank{today.ifBlank{"2027-01-01"}}.split("-")
    var year by remember{mutableIntStateOf(seed[0].toInt())}
    var month by remember{mutableIntStateOf(seed[1].toInt())}
    val months=listOf("Januari","Februari","Maret","April","Mei","Juni","Juli","Agustus","September","Oktober","November","Desember")
    fun iso(day:Int)="${year.toString().padStart(4,'0')}-${month.toString().padStart(2,'0')}-${day.toString().padStart(2,'0')}"
    val length=(31 downTo 28).first{iso(it).validDate()}
    val offsets=listOf(0,3,2,5,0,3,5,1,4,6,2,4);val yy=if(month<3)year-1 else year;val start=(yy+yy/4-yy/100+yy/400+offsets[month-1]+1)%7
    Dialog(onDismissRequest=onClose){Surface(shape=RoundedCornerShape(24.dp),color=p.panel){
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Row(verticalAlignment=Alignment.CenterVertically){Text("Pilih tanggal",Modifier.weight(1f),style=uiType(TypeRole.SheetTitle));TextAction("Tutup",onClick=onClose)}
            Row(verticalAlignment=Alignment.CenterVertically){
                CircleControl("back","Bulan sebelumnya",{if(month==1){month=12;year--}else month--},enabled=year>1900||month>1)
                Text("${months[month-1]} $year",Modifier.weight(1f),textAlign=TextAlign.Center,style=uiType(TypeRole.Headline))
                CircleControl("next","Bulan berikutnya",{if(month==12){month=1;year++}else month++},enabled=year<2200||month<12)
            }
            Row{val days=listOf("Minggu","Senin","Selasa","Rabu","Kamis","Jumat","Sabtu");(if(LargeType)listOf("Mi","Se","Sl","Ra","Ka","Ju","Sa")else listOf("Min","Sen","Sel","Rab","Kam","Jum","Sab")).forEachIndexed{i,label->Text(label,Modifier.weight(1f).semantics{contentDescription=days[i]},style=uiType(TypeRole.Dock),color=p.muted,textAlign=TextAlign.Center)}}
            repeat(6){week->Row{repeat(7){day->val n=week*7+day-start+1
                Box(Modifier.weight(1f).aspectRatio(1f).clip(CircleShape).background(if(n in 1..length&&iso(n)==initial)p.primary else Color.Transparent).then(if(n in 1..length)Modifier.clickable(role=Role.Button){onSelect(iso(n))}else Modifier),contentAlignment=Alignment.Center){if(n in 1..length)Text("$n",style=uiType(TypeRole.Description),color=if(iso(n)==initial)Color.White else p.text)}
            }}}
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){TextAction("Hapus tanggal"){onSelect("")};TextAction("Hari ini",today.isNotBlank()){onSelect(today)}}
        }
    }}
}
@Composable private fun WatermarkStyle(draft:SampleWatermark,onChange:(SampleWatermark)->Unit){
    val p=LocalPalette.current
    var tool by remember{mutableIntStateOf(0)}
    var fontMenu by remember{mutableStateOf(false)}
    var densityMenu by remember{mutableStateOf(false)}
    var custom by remember{mutableStateOf(false)}
    Text("Tampilan watermark",style=uiType(TypeRole.Label),color=p.muted)
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(p.secondary).padding(3.dp),horizontalArrangement=Arrangement.spacedBy(2.dp)){
        listOf("Teks","Pola","Warna").forEachIndexed{i,label->SegmentButton(label,tool==i,Modifier.weight(1f)){tool=i}}
    }
    val fonts=listOf("Sans serif","Serif","Monospace");val density=listOf("Sangat renggang","Renggang","Sedang","Rapat","Sangat rapat")
    when(tool){
        0->{
            Text("Font watermark",style=uiType(TypeRole.Label))
            val fontSelector:@Composable (Modifier)->Unit={m->Box(m){SelectField(fonts[draft.font],Modifier.fillMaxWidth()){fontMenu=true}
                DropdownMenu(fontMenu,{fontMenu=false}){fonts.forEachIndexed{i,label->DropdownMenuItem(text={Text(label,style=uiType(TypeRole.Headline))},onClick={onChange(draft.copy(font=i));fontMenu=false})}}
            }}
            val formatOptions:@Composable (Modifier)->Unit={m->Row(m.clip(RoundedCornerShape(13.dp)).background(p.secondary).padding(3.dp),horizontalArrangement=Arrangement.spacedBy(2.dp)){
                    listOf(Triple("B",draft.bold,"Tebal"),Triple("I",draft.italic,"Miring"),Triple("U",draft.underline,"Garis bawah")).forEachIndexed{i,(label,active,desc)->Box(Modifier.weight(1f).heightIn(min=44.dp).clip(RoundedCornerShape(10.dp)).background(if(active)p.panel else p.secondary).selectable(active,role=Role.Checkbox,onClick={onChange(when(i){0->draft.copy(bold=!active);1->draft.copy(italic=!active);else->draft.copy(underline=!active)})}).semantics{contentDescription=desc},contentAlignment=Alignment.Center){Text(label,style=uiType(TypeRole.Body),fontWeight=if(i==0)FontWeight.Bold else FontWeight.Normal,fontStyle=if(i==1)FontStyle.Italic else FontStyle.Normal,textDecoration=if(i==2)TextDecoration.Underline else TextDecoration.None,color=if(active)p.accent else p.text)}}
            }}
            if(LargeType)Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(6.dp)){
                fontSelector(Modifier.fillMaxWidth())
                formatOptions(Modifier.fillMaxWidth())
            }else Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp),verticalAlignment=Alignment.CenterVertically){
                fontSelector(Modifier.weight(1.35f))
                formatOptions(Modifier.weight(1f))
            }
            StyleSlider("Ukuran teks","${((draft.size/4)*100).roundToInt()/100.0}%".replace('.',','),draft.size,10f..26f){onChange(draft.copy(size=it))}
        }
        1->{
            StyleSlider("Kemiringan","${draft.angle.roundToInt()}°",draft.angle,-60f..0f){onChange(draft.copy(angle=it))}
            Text("Kerapatan",style=uiType(TypeRole.Label))
            Box{SelectField(density[draft.density-1],Modifier.fillMaxWidth()){densityMenu=true};DropdownMenu(densityMenu,{densityMenu=false}){density.forEachIndexed{i,label->DropdownMenuItem(text={Text(label,style=uiType(TypeRole.Headline))},onClick={onChange(draft.copy(density=i+1));densityMenu=false})}}}
        }
        2->{
            Row(verticalAlignment=Alignment.CenterVertically){Text("Warna tinta",Modifier.weight(1f),style=uiType(TypeRole.Label));Text(if(draft.color==5)draft.customHex.uppercase()else inkCodes[draft.color],style=uiType(TypeRole.Metadata),color=p.muted,textAlign=TextAlign.End)}
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(3.dp),verticalAlignment=Alignment.CenterVertically){
                inkColors.forEachIndexed{i,c->Box(Modifier.weight(1f).aspectRatio(1f).border(if(i==draft.color)2.dp else 1.dp,if(i==draft.color)p.accent else p.line,CircleShape).clip(CircleShape).selectable(i==draft.color,role=Role.RadioButton,onClick={onChange(draft.copy(color=i))}).semantics{contentDescription=listOf("Merah","Hitam","Putih","Hijau","Biru")[i]}.padding(5.dp),contentAlignment=Alignment.Center){Box(Modifier.fillMaxSize().clip(CircleShape).background(c))}}
                if(!LargeType)TextAction("Kustom",horizontalPadding=4.dp){custom=true}
            }
            if(LargeType)TextAction("Kustom",horizontalPadding=4.dp){custom=true}
            StyleSlider("Opasitas","${(draft.opacity*100).roundToInt()}%",draft.opacity,.1f..1f){onChange(draft.copy(opacity=it))}
        }
    }
    TextAction("Reset tampilan",horizontalPadding=2.dp){onChange(SampleWatermark(purpose=draft.purpose,recipient=draft.recipient,uppercase=draft.uppercase,date=draft.date))}
    if(custom){
        var hex by remember{mutableStateOf(if(draft.color==5)draft.customHex else inkCodes[draft.color])}
        val valid=hex.matches(Regex("#[0-9A-Fa-f]{6}"))
        Dialog(onDismissRequest={custom=false}){Surface(shape=RoundedCornerShape(24.dp),color=p.panel){Column(Modifier.outsideInputTap().verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
            Text("Warna kustom",style=uiType(TypeRole.SheetTitle))
            Box(Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(12.dp)).background(if(valid)Color(hex.removePrefix("#").toLong(16) or 0xff000000L)else p.secondary))
            CleanField(hex,{hex=it.take(7)},"#B52C34",Modifier.fillMaxWidth(),"customHex","clearHex",invalid=!valid)
            SheetActions("Terapkan",valid,{custom=false}){onChange(draft.copy(color=5,customHex=hex.uppercase()));custom=false}
        }}}
    }
}
@Composable private fun TypographySettings(size:Int,weight:Int,systemAdjustment:Int,onSize:(Int)->Unit,onWeight:(Int)->Unit){
    val p=LocalPalette.current
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(p.secondary).padding(14.dp).testTag("typographyPreview"),verticalArrangement=Arrangement.spacedBy(6.dp)){
        CompositionLocalProvider(LocalUiTypography provides UiTypography(size,weight,systemAdjustment)){
            Text("Dokumen Saya",style=uiType(TypeRole.Navigation))
            Text("Scan dokumen",style=uiType(TypeRole.Headline))
            Text("Pilih file, foto, atau scan.",style=uiType(TypeRole.Description),color=p.muted)
        }
    }
    StyleSlider("Ukuran teks","$size%",size.toFloat(),85f..100f,tag="uiFontSizeSlider",steps=2){onSize(it.roundToInt().coerceIn(85,100))}
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("Kecil",style=uiType(TypeRole.Metadata),color=p.muted);Text("Maksimum",style=uiType(TypeRole.Metadata),color=p.muted)}
    StyleSlider("Ketebalan teks",when(weight){0->"Ringan";50->"Normal";100->"Ikuti sistem";else->"$weight%"},weight.toFloat(),0f..100f,tag="uiFontWeightSlider",steps=1){onWeight(it.roundToInt().coerceIn(0,100))}
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("Ringan",style=uiType(TypeRole.Metadata),color=p.muted);Text("Sistem",style=uiType(TypeRole.Metadata),color=p.muted)}
    Text("Ukuran mengikuti skala aksesibilitas Android. Ketebalan khusus berlaku hanya jika slider digeser.",style=uiType(TypeRole.Metadata),color=p.muted)
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun StyleSlider(label:String,display:String,value:Float,range:ClosedFloatingPointRange<Float>,tag:String?=null,steps:Int=0,onValue:(Float)->Unit){
    val p=LocalPalette.current
    Row(Modifier.fillMaxWidth()){Text(label,Modifier.weight(1f),style=uiType(TypeRole.Label));Text(display,color=p.accent,style=uiType(TypeRole.Label))}
    Slider(value,onValue,modifier=if(tag==null)Modifier else Modifier.testTag(tag),valueRange=range,steps=steps,colors=SliderDefaults.colors(thumbColor=Color.White,activeTrackColor=p.accent,inactiveTrackColor=p.line),
        thumb={Box(Modifier.size(26.dp).background(Color.White,CircleShape).border(1.dp,p.line,CircleShape))},
        track={SliderDefaults.Track(it,Modifier.height(5.dp),colors=SliderDefaults.colors(activeTrackColor=p.accent,inactiveTrackColor=p.line),thumbTrackGapSize=0.dp,trackInsideCornerSize=0.dp)})
}
@Composable private fun FullPage(d:SampleDocument,draft:SampleWatermark,page:Int,services:PlatformServices,onPage:(Int)->Unit,onClose:()->Unit){
    val p=LocalPalette.current
    var current by remember{mutableIntStateOf(page)}
    var zoom by remember{mutableFloatStateOf(1f)}
    var pan by remember{mutableStateOf(Offset.Zero)}
    Dialog(onDismissRequest=onClose,properties=DialogProperties(usePlatformDefaultWidth=false)){
        Column(Modifier.fillMaxSize().background(p.bg).safeDrawingPadding().padding(PageInset),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Row(Modifier.height(NavHeight).fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Text("Pratinjau penuh",Modifier.weight(1f),style=uiType(TypeRole.Navigation),maxLines=2,overflow=TextOverflow.Ellipsis)
                TextAction(if(zoom>1) "1×" else "2×"){zoom=if(zoom>1)1f else 2f;pan=Offset.Zero}
                TextAction("Tutup",onClick=onClose)
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(p.secondary).pointerInput(Unit){detectTransformGestures{_,delta,scale,_->zoom=(zoom*scale).coerceIn(1f,4f);pan=if(zoom>1)pan+delta else Offset.Zero}},contentAlignment=Alignment.Center){
                val asset=d.assets.getOrNull(current);val ratio=asset?.let{it.width.toFloat()/it.height}?:.72f
                SamplePage(draft,false,current+1,Modifier.width(minOf(maxWidth,maxHeight*ratio)).aspectRatio(ratio).graphicsLayer{scaleX=zoom;scaleY=zoom;translationX=pan.x;translationY=pan.y},asset,services)
            }
            if(d.pages>1)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically){
                CircleControl("back","Halaman sebelumnya",{current--;onPage(current);zoom=1f;pan=Offset.Zero},enabled=current>0)
                Text("${current+1} / ${d.pages}",Modifier.padding(horizontal=14.dp),color=p.muted,style=uiType(TypeRole.Data))
                CircleControl("next","Halaman berikutnya",{current++;onPage(current);zoom=1f;pan=Offset.Zero},enabled=current<d.pages-1)
            }
        }
    }
}
@Composable private fun CropPage(asset:PageAsset,services:PlatformServices,onClose:()->Unit,onApply:(FloatArray,Int)->Unit){
    val p=LocalPalette.current
    val scope=rememberCoroutineScope()
    val bitmap by produceState<ImageBitmap?>(null,asset.key){value=services.loadPage(asset)}
    val initial=listOf(Offset(.025f,.025f),Offset(.975f,.025f),Offset(.975f,.975f),Offset(.025f,.975f))
    var corners by remember(asset.key){mutableStateOf(initial)}
    var filter by remember{mutableIntStateOf(0)}
    var detecting by remember{mutableStateOf(false)}
    var drag by remember{mutableIntStateOf(-1)};var finger by remember{mutableStateOf(Offset.Zero)}
    fun detect(){scope.launch{detecting=true;try{val pts=services.detectPage(asset);if(pts.size==8)corners=(0..3).map{Offset(pts[it*2],pts[it*2+1])}}finally{detecting=false}}}
    LaunchedEffect(asset.key){detect()}
    fun valid()=(0..3).all{i->val a=corners[i];val b=corners[(i+1)%4];val c=corners[(i+2)%4];(b.x-a.x)*(c.y-b.y)-(b.y-a.y)*(c.x-b.x)>.002f}
    Dialog(onDismissRequest=onClose,properties=DialogProperties(usePlatformDefaultWidth=false)){
        Column(Modifier.fillMaxSize().background(p.bg).safeDrawingPadding().padding(PageInset),verticalArrangement=Arrangement.spacedBy(10.dp)){
            Row(Modifier.height(NavHeight).fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){CircleControl("close","Tutup potong",onClick=onClose);Text("Atur sudut",Modifier.weight(1f),textAlign=TextAlign.Center,style=uiType(TypeRole.Navigation),maxLines=2,overflow=TextOverflow.Ellipsis);Spacer(Modifier.size(44.dp))}
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center){
                val ratio=asset.width.toFloat()/asset.height;val w=minOf(maxWidth,maxHeight*ratio)
                Box(Modifier.width(w).aspectRatio(ratio)){
                    if(bitmap!=null)Image(bitmap!!,"Foto",Modifier.fillMaxSize(),contentScale=ContentScale.FillBounds,colorFilter=scanColor(filter))
                    Canvas(Modifier.matchParentSize().pointerInput(asset.key){
                        detectDragGestures(onDragStart={pos->val pts=corners.map{Offset(it.x*size.width,it.y*size.height)};drag=pts.indices.minBy{(pts[it]-pos).getDistance()};finger=pos},onDragEnd={drag=-1},onDragCancel={drag=-1}){change,_->
                            change.consume();finger=change.position
                            val pos=Offset((finger.x/size.width).coerceIn(0f,1f),(finger.y/size.height).coerceIn(0f,1f))
                            if(drag in 0..3)corners=corners.toMutableList().apply{set(drag,pos)}
                        }
                    }){
                        val pts=corners.map{Offset(it.x*size.width,it.y*size.height)}
                        val outline=Path().apply{moveTo(pts[0].x,pts[0].y);pts.drop(1).forEach{lineTo(it.x,it.y)};close()}
                        val shaded=Path().apply{fillType=PathFillType.EvenOdd;addRect(Rect(Offset.Zero,size));addPath(outline)}
                        drawPath(shaded,Color.Black.copy(alpha=.36f))
                        drawPath(outline,if(valid())Color.White else p.danger,style=Stroke(2.dp.toPx()))
                        pts.forEach{drawCircle(Color.White,10.dp.toPx(),it);drawCircle(p.primary,7.dp.toPx(),it)}
                        val img=bitmap
                        if(drag>=0&&img!=null){
                            val radius=min(48.dp.toPx(),min(size.width,size.height)*.24f);val cx=finger.x.coerceIn(radius,max(radius,size.width-radius));val cy=(finger.y-radius*1.3f).let{if(it<radius)finger.y+radius*1.3f else it}.coerceIn(radius,max(radius,size.height-radius))
                            val sx=(finger.x/size.width*img.width).roundToInt().coerceIn(0,img.width-1);val sy=(finger.y/size.height*img.height).roundToInt().coerceIn(0,img.height-1)
                            val sw=(img.width*radius/size.width*.8f).roundToInt().coerceIn(1,img.width);val sh=(img.height*radius/size.height*.8f).roundToInt().coerceIn(1,img.height)
                            val path=Path().apply{addOval(Rect(cx-radius,cy-radius,cx+radius,cy+radius))}
                            clipPath(path){drawImage(img,srcOffset=IntOffset((sx-sw/2).coerceIn(0,img.width-sw),(sy-sh/2).coerceIn(0,img.height-sh)),srcSize=IntSize(sw,sh),dstOffset=IntOffset((cx-radius).roundToInt(),(cy-radius).roundToInt()),dstSize=IntSize((radius*2).roundToInt(),(radius*2).roundToInt()))}
                            drawCircle(Color.White,radius,Offset(cx,cy),style=Stroke(2.dp.toPx()));drawLine(p.accent,Offset(cx-radius/2,cy),Offset(cx+radius/2,cy),2.dp.toPx());drawLine(p.accent,Offset(cx,cy-radius/2),Offset(cx,cy+radius/2),2.dp.toPx())
                        }
                    }
                }
            }
            Text(if(valid())"Geser empat sudut sesuai tepi dokumen." else "Sudut tidak boleh saling bersilangan.",color=if(valid())p.muted else p.danger,style=uiType(TypeRole.Metadata),textAlign=TextAlign.Center,modifier=Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){TextAction(if(detecting)"Mendeteksi…" else "Potong otomatis",enabled=!detecting){detect()};TextAction("Reset sudut"){corners=initial}}
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                listOf("Warna","Jelas","Abu-abu","B&W").forEachIndexed{i,label->
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(if(filter==i)p.selected else p.secondary).border(1.dp,if(filter==i)p.accent else p.line,RoundedCornerShape(10.dp)).selectable(filter==i,role=Role.RadioButton,onClick={filter=i}).padding(4.dp),horizontalAlignment=Alignment.CenterHorizontally){
                        if(bitmap!=null)Image(bitmap!!,label,Modifier.fillMaxWidth().height(45.dp).clip(RoundedCornerShape(5.dp)),contentScale=ContentScale.Crop,colorFilter=scanColor(i))
                        Text(label,style=uiType(if(filter==i)TypeRole.DockActive else TypeRole.Dock),color=if(filter==i)p.accent else p.text)
                    }
                }
            }
            PrimaryButton("Terapkan potongan",enabled=bitmap!=null&&valid()&&!detecting){onApply(corners.flatMap{listOf(it.x,it.y)}.toFloatArray(),filter)}
        }
    }
}
private fun scanColor(i:Int):ColorFilter?=when(i){
    1->ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(1.2f,0f,0f,0f,-18f,0f,1.2f,0f,0f,-18f,0f,0f,1.2f,0f,-18f,0f,0f,0f,1f,0f)))
    2->ColorFilter.colorMatrix(ColorMatrix().apply{setToSaturation(0f)})
    3->ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(.299f*5,.587f*5,.114f*5,0f,-510f,.299f*5,.587f*5,.114f*5,0f,-510f,.299f*5,.587f*5,.114f*5,0f,-510f,0f,0f,0f,1f,0f)))
    else->null
}

@Composable private fun PaperPreview(modifier:Modifier){
    Box(modifier.clip(RoundedCornerShape(8.dp)).background(Color.White).border(1.dp,Color(0xFFD7DFDA),RoundedCornerShape(8.dp)),contentAlignment=Alignment.Center){
        Canvas(Modifier.fillMaxSize().padding(8.dp)){
            val w=size.width;val h=size.height
            drawRoundRect(Color(0xFFD6E8DE),Offset(0f,h*.09f),Size(w*.65f,h*.10f),CornerRadius(3f))
            for(i in 0..6)drawRoundRect(Color(0xFFE0E5E2),Offset(0f,h*(.27f+i*.083f)),Size(w*(if(i%3==0).67f else 1f),h*.025f),CornerRadius(2f))
        }
        Text("CONTOH",color=Color(0xFF176F58),fontSize=9.sp,fontWeight=FontWeight.Bold,modifier=Modifier.rotate(-25f))
    }
}
