package markvacy

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.zIndex
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlin.math.roundToInt

private data class Palette(val bg:Color,val panel:Color,val secondary:Color,val text:Color,val muted:Color,val line:Color,val accent:Color,val primary:Color,val selected:Color,val danger:Color)
private val light=Palette(Color(0xFFF2F5F6),Color.White,Color(0xFFF1F3F4),Color(0xFF1D1D1F),Color(0xFF6E6E73),Color(0xFFD8DDDD),Color(0xFF176F58),Color(0xFF146B53),Color(0xFFDDEDE7),Color(0xFFBA3030))
private val dark=Palette(Color(0xFF121516),Color(0xFF202424),Color(0xFF2A2F2F),Color(0xFFF5F5F7),Color(0xFFA1A1A6),Color(0xFF414747),Color(0xFF68D8B6),Color(0xFF146B53),Color(0xFF29443B),Color(0xFFFF918A))
private val LocalPalette=staticCompositionLocalOf { light }
private val LocalMotion=staticCompositionLocalOf { true }
private val PageInset=16.dp
private val NavTop=12.dp
private val NavHeight=54.dp
private val NavControl=44.dp
private val NavGap=8.dp
private val DockInset=12.dp

private enum class Overlay { None, Menu, Create, Rename, Appearance, Delete, Probe, Discard }
private data class Route(val folder:Long?=null,val document:Long?=null) {
    val depth get()=if(document!=null)2 else if(folder!=null)1 else 0
}
private fun Overlay.isPopover()=this==Overlay.Menu||this==Overlay.Appearance
private fun Overlay.isForm()=this==Overlay.Create||this==Overlay.Rename
private fun Overlay.isInline()=isPopover()||isForm()
private fun <T> spatialSpring(motion:Boolean,stiffness:Float=650f):FiniteAnimationSpec<T> =
    if(motion) spring(dampingRatio=1f,stiffness=stiffness) else snap()

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MarkvacyApp(store:WorkspaceStore, services:PlatformServices) {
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
    var measuring by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf("") }
    val selectedFolder=workspace.folders.find{it.id==route.folder}
    val selectedDoc=selectedFolder?.documents?.find{it.id==route.document}
    var editDraft by remember(route.document){mutableStateOf(selectedDoc?.watermark?:SampleWatermark())}
    val dirty=selectedDoc!=null&&editDraft!=selectedDoc.watermark
    val scope=rememberCoroutineScope()
    val keyboard=LocalSoftwareKeyboardController.current
    val focusManager=LocalFocusManager.current
    val isDark=when(workspace.theme){ThemeMode.System->isSystemInDarkTheme();ThemeMode.Light->false;ThemeMode.Dark->true}
    val p=if(isDark) dark else light
    val motion=services.motionEnabled
    val overlayMotion=updateTransition(overlay,label="overlay surface")
    val retainedOverlay=if(overlay!=Overlay.None)overlay else overlayMotion.currentState
    val blocksBackground=overlay!=Overlay.None || overlayMotion.currentState!=Overlay.None
    val scrimAlpha by overlayMotion.animateFloat({spatialSpring(motion,650f)},label="sheet scrim") {
        if(it.isForm()) .25f else 0f
    }
    val plusAngle by overlayMotion.animateFloat({spatialSpring(motion,850f)},label="add close rotation") {
        if(it==Overlay.Create)45f else 0f
    }
    LaunchedEffect(overlay,overlayMotion.currentState,pendingRoute) {
        // Selecting a newly created folder after the sheet has left prevents two competing page motions.
        if(overlay==Overlay.None&&overlayMotion.currentState==Overlay.None&&pendingRoute!=null){
            route=pendingRoute!!;pendingRoute=null
        }
    }
    SideEffect { services.setAppearance(isDark) }
    LaunchedEffect(attempt) {
        loaded=false; loadError=null
        try {
            val raw=store.read()
            workspace=if(raw==null) Workspace().addSamples().also { store.write(WorkspaceCodec.encode(it)) } else WorkspaceCodec.decode(raw)
            loaded=true
        } catch(e:Exception) { loadError=e.message ?: "Koleksi gagal dimuat." }
    }
    LaunchedEffect(notice) { if(notice!=null){ kotlinx.coroutines.delay(2300);notice=null } }
    fun close(){if(!busy){if(overlay.isForm()){focusManager.clearFocus();keyboard?.hide()};overlay=Overlay.None;error=null}}
    fun endSearch(){focusManager.clearFocus();keyboard?.hide();search=false;query=""}
    fun navigate(next:Route){endSearch();route=next}
    fun back(){
        if(busy)return
        when{
            overlay!=Overlay.None -> close()
            choosing -> {choosing=false;selection=emptySet()}
            search -> endSearch()
            route.document!=null -> if(dirty)overlay=Overlay.Discard else navigate(route.copy(document=null))
            route.folder!=null -> navigate(Route())
        }
    }
    fun change(update:(Workspace)->Workspace,done:(Workspace)->Unit={}){
        if(busy||!loaded)return
        busy=true; error=null
        scope.launch {
            try {
                val next=update(workspace).validated()
                store.write(WorkspaceCodec.encode(next))
                workspace=next; done(next)
            } catch(e:Exception) {
                error=e.message ?: "Perubahan tidak dapat disimpan."
                notice=error
            } finally { busy=false }
        }
    }
    fun openCreate(){input="";error=null;overlay=Overlay.Create}
    fun openRename(id:Long){selection=setOf(id);input=workspace.folders.find{it.id==id}?.name.orEmpty();error=null;overlay=Overlay.Rename}
    fun select(id:Long){
        selection=if(!choosing)setOf(id) else if(id in selection)selection-id else selection+id
        choosing=true;endSearch()
    }
    PlatformBackHandler(blocksBackground||choosing||search||route.folder!=null){if(overlay!=Overlay.None)back() else if(!blocksBackground)back()}
    CompositionLocalProvider(LocalPalette provides p, LocalMotion provides motion, LocalContentColor provides p.text) {
        MaterialTheme(typography=Typography(bodyLarge=TextStyle(fontSize=16.sp,letterSpacing=0.sp),bodyMedium=TextStyle(fontSize=14.sp,letterSpacing=0.sp),bodySmall=TextStyle(fontSize=12.sp,letterSpacing=0.sp)),colorScheme=if(isDark) darkColorScheme(primary=p.accent,onPrimary=Color.White,surface=p.panel,onSurface=p.text,background=p.bg,onBackground=p.text) else lightColorScheme(primary=p.accent,onPrimary=Color.White,surface=p.panel,onSurface=p.text,background=p.bg,onBackground=p.text)) {
            Box(Modifier.fillMaxSize().background(p.bg).safeDrawingPadding().onPreviewKeyEvent {
                if(it.type==KeyEventType.KeyDown&&it.key==Key.Escape&&(blocksBackground||choosing||search||route.folder!=null)){if(overlay!=Overlay.None||!blocksBackground)back();true}else false
            }) {
                val floatAdd=loaded&&!choosing&&route.folder==null
                val floatMore=loaded&&!choosing&&!search
                Column(Modifier.fillMaxSize().then(if(blocksBackground) Modifier.clearAndSetSemantics{} else Modifier)) {
                    Box(Modifier.fillMaxWidth().padding(start=PageInset,end=PageInset,top=NavTop).height(NavHeight).testTag("topBar"),contentAlignment=Alignment.Center){
                        if(search){
                            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(NavGap)){
                                CleanField(query,{query=it},if(route.folder==null)"Cari folder atau dokumen" else "Cari di folder ini",Modifier.weight(1f),tag="searchInput",clearTag="clearSearch",searchField=true,autoFocus=true,onDone={keyboard?.hide()})
                                TextAction("Batal",tag="cancelSearch",description="Tutup pencarian",horizontalPadding=6.dp){endSearch()}
                            }
                        } else Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(NavGap)){
                            Box(Modifier.size(NavControl).testTag("navLeading"),contentAlignment=Alignment.Center){
                                if(choosing||route.folder!=null)CircleControl(if(choosing)"close" else "back",if(choosing)"Batal memilih" else "Kembali",onClick={back()})
                                else BrandMark()
                            }
                            if(choosing) Text("${selection.size} dipilih",Modifier.weight(1f),fontSize=19.sp,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
                            else AnimatedContent(targetState=route,modifier=Modifier.weight(1f).height(NavHeight).clipToBounds().testTag("navTitle"),contentAlignment=Alignment.Center,transitionSpec={
                                val forward=targetState.depth>initialState.depth
                                (slideInHorizontally(spatialSpring(motion,650f)){if(forward)it else -it/4} togetherWith slideOutHorizontally(spatialSpring(motion,650f)){if(forward)-it/4 else it}).apply{targetContentZIndex=if(forward)1f else -1f}.using(SizeTransform(clip=true))
                            },label="navigation title"){r->
                                val f=workspace.folders.find{it.id==r.folder}
                                val d=f?.documents?.find{it.id==r.document}
                                Column(Modifier.fillMaxWidth().height(NavHeight).background(p.bg),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
                                    Text(d?.name?:f?.name?:"Dokumen Saya",fontSize=if(d!=null)17.sp else 19.sp,fontWeight=FontWeight.SemiBold,letterSpacing=(-.35).sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                                    if(d!=null&&f!=null)Text("Dokumen › ${f.name}",fontSize=12.sp,color=p.muted,maxLines=1,overflow=TextOverflow.Ellipsis)
                                }
                            }
                            if(choosing) TextAction(if(selection.size==workspace.folders.size)"Batal semua" else "Pilih semua",enabled=workspace.folders.isNotEmpty(),tag="selectAll",horizontalPadding=4.dp){selection=if(selection.size==workspace.folders.size) emptySet() else workspace.folders.map{it.id}.toSet()}
                            else if(selectedDoc==null) {
                                if(loaded)CircleControl("search",if(route.folder==null)"Cari folder atau dokumen" else "Cari di folder ini",onClick={search=true},tag="search")
                                else Spacer(Modifier.size(NavControl))
                                Spacer(Modifier.size(NavControl))
                            } else {
                                Spacer(Modifier.size(NavControl))
                                SaveControl(enabled=dirty&&!busy,text=if(busy)"Menyimpan" else "Simpan"){
                                    val doc=selectedDoc
                                    val folder=selectedFolder
                                    if(doc!=null&&folder!=null)change({it.updateSampleWatermark(folder.id,doc.id,editDraft)}){notice="Pengaturan contoh tersimpan."}
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    if(measuring) Row(Modifier.padding(horizontal=16.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(p.selected).padding(8.dp),verticalAlignment=Alignment.CenterVertically){
                        Text("Merekam durasi frame",Modifier.weight(1f),fontSize=13.sp,color=p.text)
                        TextAction("Selesai",tag="finishProbe"){report=services.finishFrameProbe();measuring=false;overlay=Overlay.Probe}
                    }
                    Box(Modifier.weight(1f).fillMaxWidth()){
                        when{
                            loadError!=null->StateView("Koleksi gagal dimuat",loadError!!,"Coba lagi"){attempt++}
                            !loaded->RadialProgress(Modifier.align(Alignment.Center).size(28.dp))
                            else -> AnimatedContent(targetState=route,modifier=Modifier.fillMaxSize(),transitionSpec={
                                val forward=targetState.depth>initialState.depth
                                val enter=slideInHorizontally(spatialSpring(motion,520f)){if(forward)it else -it/4}
                                val exit=slideOutHorizontally(spatialSpring(motion,520f)){if(forward)-it/4 else it}
                                (enter togetherWith exit).apply{targetContentZIndex=if(forward)1f else -1f}.using(SizeTransform(clip=true))
                            },label="navigation"){r->
                                Box(Modifier.fillMaxSize().background(p.bg)) {
                                val folder=workspace.folders.find{it.id==r.folder}
                                val doc=folder?.documents?.find{it.id==r.document}
                                when{
                                    doc!=null -> SamplePreview(doc,if(route.document==doc.id)editDraft else doc.watermark,{if(route.document==doc.id)editDraft=it})
                                    folder!=null -> Column(Modifier.fillMaxSize().padding(horizontal=16.dp)){
                                        Row(Modifier.fillMaxWidth().heightIn(min=44.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)){
                                            TextAction("Dokumen Saya",horizontalPadding=4.dp,tag="breadcrumbHome"){navigate(Route())}
                                            Glyph("next",p.muted,Modifier.size(14.dp))
                                            Text(folder.name,Modifier.weight(1f),color=p.muted,fontSize=13.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        if(folder.documents.isEmpty()) StateView("Folder kosong","Folder ini belum berisi dokumen.",null){}
                                        else {
                                            val docs=folder.documents.filter{it.name.contains(query.trim(),ignoreCase=true)}
                                            if(docs.isEmpty())StateView("Dokumen tidak ditemukan","Coba nama dokumen yang berbeda.",null){}
                                            else LazyColumn(verticalArrangement=Arrangement.spacedBy(0.dp),modifier=Modifier.fillMaxSize(),contentPadding=PaddingValues(bottom=12.dp)){
                                                items(docs,key={it.id}){d->DocumentRow(d){navigate(Route(folder.id,d.id))}}
                                            }
                                        }
                                    }
                                    else -> {
                                        val visible=remember(workspace.folders,query){workspace.folders.filter{f->f.name.contains(query.trim(),ignoreCase=true)||f.documents.any{it.name.contains(query.trim(),ignoreCase=true)}}.sortedWith(compareBy<Folder>{it.sample}.thenBy{if(it.sample) it.id else -it.id})}
                                        if(visible.isEmpty()) StateView(if(query.isNotBlank())"Folder tidak ditemukan" else "Belum ada folder",if(query.isNotBlank())"Coba nama yang berbeda." else "Buat folder untuk mengatur dokumen.",if(query.isBlank())"Buat folder" else null){openCreate()}
                                        else if(workspace.layout==CollectionLayout.Grid) LazyVerticalGrid(columns=GridCells.Fixed(2),contentPadding=PaddingValues(16.dp,8.dp,16.dp,20.dp),horizontalArrangement=Arrangement.spacedBy(14.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
                                            items(visible,key={it.id}){f->FolderCard(f,choosing,f.id in selection,{if(choosing)select(f.id)else navigate(Route(f.id))},{select(f.id)},true)}
                                        } else LazyColumn(contentPadding=PaddingValues(16.dp,8.dp,16.dp,20.dp),verticalArrangement=Arrangement.spacedBy(18.dp)){
                                            items(visible,key={it.id}){f->FolderCard(f,choosing,f.id in selection,{if(choosing)select(f.id)else navigate(Route(f.id))},{select(f.id)},false)}
                                        }
                                    }
                                }
                                }
                            }
                        }
                        if(notice!=null)Surface(Modifier.align(Alignment.TopCenter).padding(horizontal=PageInset,vertical=4.dp).fillMaxWidth(),shape=RoundedCornerShape(16.dp),color=p.panel,shadowElevation=3.dp){
                            Row(Modifier.border(1.dp,p.line,RoundedCornerShape(16.dp)).padding(12.dp).semantics{liveRegion=LiveRegionMode.Polite},verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                                Glyph(if(error!=null)"pulse" else "check",if(error!=null)p.danger else p.accent,Modifier.size(22.dp))
                                Text(notice!!,Modifier.weight(1f),color=p.text,fontSize=14.sp,fontWeight=FontWeight.Medium)
                            }
                        }
                    }
                    if(loaded&&selectedDoc==null) {
                        if(choosing) Row(Modifier.fillMaxWidth().padding(horizontal=PageInset,vertical=DockInset).clip(RoundedCornerShape(28.dp)).border(1.dp,p.line,RoundedCornerShape(28.dp)).background(p.panel).padding(4.dp),horizontalArrangement=Arrangement.SpaceEvenly){
                            DockAction("edit","Ubah nama",Modifier.weight(1f),selection.size==1,tag="rename"){openRename(selection.first())}
                            DockAction("trash","Hapus",Modifier.weight(1f),selection.isNotEmpty(),color=p.danger,tag="delete"){overlay=Overlay.Delete}
                        } else Column(Modifier.fillMaxWidth().padding(horizontal=PageInset,vertical=DockInset),verticalArrangement=Arrangement.spacedBy(12.dp)){
                            Text(if(selectedFolder==null)"Koleksi uji · Scan dan Alat PDF belum tersedia." else "Koleksi uji · Tersimpan lokal di perangkat ini.",fontSize=12.sp,color=p.muted)
                            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                                if(selectedFolder==null)Row(Modifier.clip(RoundedCornerShape(28.dp)).background(p.panel).border(1.dp,p.line,RoundedCornerShape(28.dp)).padding(4.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(3.dp)){
                                    DockAction("folder","Dokumen",Modifier.width(65.dp),selected=true){endSearch()}
                                    DockAction("scan","Scan",Modifier.width(58.dp),enabled=false){}
                                    DockAction("document","Alat PDF",Modifier.width(63.dp),enabled=false){}
                                }else Row(Modifier.heightIn(min=50.dp).clip(RoundedCornerShape(28.dp)).background(p.panel).border(1.dp,p.line,RoundedCornerShape(28.dp)).padding(horizontal=16.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)){
                                    Glyph("folder",p.accent,Modifier.size(18.dp));Text("${selectedFolder.documents.size} dokumen",fontSize=13.sp,color=p.accent,fontWeight=FontWeight.Medium)
                                }
                                Spacer(Modifier.weight(1f))
                                if(floatAdd) Spacer(Modifier.size(54.dp))
                            }
                        }
                    }
                }
                // Spatial motion happens in native Compose, with a single bounded overlay.
                if(overlay.isInline()||overlayMotion.currentState.isInline()) {
                    Box(Modifier.matchParentSize().graphicsLayer{alpha=scrimAlpha}.background(Color.Black))
                    Box(Modifier.matchParentSize().clickable(indication=null,interactionSource=remember{MutableInteractionSource()},onClick={close()}).semantics{contentDescription="Tutup menu atau formulir"})
                }
                overlayMotion.AnimatedVisibility(visible={it.isPopover()},modifier=Modifier.align(Alignment.TopEnd).padding(top=NavTop+NavHeight+4.dp,end=if(selectedDoc!=null)PageInset+80.dp else PageInset,start=PageInset),
                    enter=scaleIn(spatialSpring(motion,760f),initialScale=.84f,transformOrigin=TransformOrigin(.91f,0f)),
                    exit=scaleOut(spatialSpring(motion,900f),targetScale=.84f,transformOrigin=TransformOrigin(.91f,0f))){
                    Surface(shape=RoundedCornerShape(22.dp),color=p.panel,shadowElevation=7.dp,modifier=Modifier.widthIn(max=254.dp).fillMaxWidth(.85f).testTag("menu")){
                        Column(Modifier.animateContentSize(spatialSpring(motion,760f),Alignment.TopEnd).padding(6.dp)){
                            if(retainedOverlay==Overlay.Appearance){
                                Text("Tampilan",Modifier.padding(12.dp),fontWeight=FontWeight.SemiBold)
                                ThemeMode.entries.forEach{mode->
                                    MenuRow(when(mode){ThemeMode.System->"Sistem";ThemeMode.Light->"Terang";ThemeMode.Dark->"Gelap"},if(workspace.theme==mode)"check" else "theme",enabled=!busy){change({it.copy(theme=mode)}){overlay=Overlay.None}}
                                }
                            } else {
                            if(route.document!=null){
                                Text("Dokumen contoh",Modifier.padding(12.dp),fontSize=13.sp,color=p.muted)
                            }else if(route.folder==null){
                                MenuRow("Pilih folder", "check", workspace.folders.isNotEmpty()){close();choosing=true;selection=emptySet()}
                                MenuRow(if(workspace.layout==CollectionLayout.List)"Tampilkan grid" else "Tampilkan list","grid"){change({it.copy(layout=if(it.layout==CollectionLayout.List)CollectionLayout.Grid else CollectionLayout.List)}){overlay=Overlay.None}}
                                if(workspace.folders.none{it.sample})MenuRow("Tambahkan data contoh","folder"){change({it.addSamples()}){overlay=Overlay.None}}
                            } else {
                                MenuRow("Ubah nama folder","edit"){openRename(route.folder!!)}
                                MenuRow("Hapus folder","trash",color=p.danger){selection=setOf(route.folder!!);overlay=Overlay.Delete}
                            }
                            MenuRow("Tampilan","theme"){overlay=Overlay.Appearance}
                            if(services.frameProbeAvailable&&!measuring)MenuRow("Uji kelancaran","pulse"){services.startFrameProbe();measuring=true;overlay=Overlay.None}
                            }
                        }
                    }
                }
                val formMode=if(overlay.isForm())overlay else if(overlayMotion.currentState.isForm())overlayMotion.currentState else Overlay.Create
                val sheetGap=if(formMode==Overlay.Create)80.dp else 12.dp
                val sheetTravel=with(LocalDensity.current){sheetGap.toPx().roundToInt()}
                overlayMotion.AnimatedVisibility(visible={it.isForm()},modifier=Modifier.align(Alignment.BottomCenter).imePadding().padding(horizontal=16.dp).padding(bottom=sheetGap),
                    enter=slideInVertically(spatialSpring(motion,620f)){it+sheetTravel},
                    exit=slideOutVertically(spatialSpring(motion,760f)){it+sheetTravel}){
                    val rename=retainedOverlay==Overlay.Rename
                    var dragY by remember { mutableFloatStateOf(0f) }
                    var settleJob by remember { mutableStateOf<Job?>(null) }
                    val threshold=with(LocalDensity.current){80.dp.toPx()}
                    val flickThreshold=with(LocalDensity.current){900.dp.toPx()}
                    val dragState=rememberDraggableState{delta->dragY=(dragY+delta).coerceAtLeast(0f)}
                    DisposableEffect(Unit){onDispose{settleJob?.cancel()}}
                    Surface(color=p.panel,shape=RoundedCornerShape(28.dp),shadowElevation=7.dp,modifier=Modifier.fillMaxWidth().widthIn(max=500.dp).graphicsLayer{translationY=dragY}.testTag("folderForm")){
                        Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                            Box(Modifier.fillMaxWidth().height(20.dp).testTag("sheetHandle").draggable(dragState,Orientation.Vertical,enabled=!busy,onDragStarted={settleJob?.cancel()},onDragStopped={velocity->
                                if(dragY>threshold||velocity>flickThreshold)close() else {
                                    settleJob?.cancel();settleJob=scope.launch { Animatable(dragY).animateTo(0f,spatialSpring(motion,700f),initialVelocity=velocity){dragY=value.coerceAtLeast(0f)} }
                                }
                            }),contentAlignment=Alignment.Center){Box(Modifier.width(34.dp).height(4.dp).clip(CircleShape).background(p.line))}
                            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                                Text(if(rename)"Ubah nama folder" else "Folder baru",Modifier.weight(1f),fontSize=20.sp,fontWeight=FontWeight.SemiBold)
                                if(rename)CircleControl("close","Tutup formulir",onClick={close()},enabled=!busy)
                            }
                            Column(verticalArrangement=Arrangement.spacedBy(6.dp)){
                                Text("Nama folder",fontSize=13.sp,color=p.muted,fontWeight=FontWeight.Medium)
                                CleanField(input,{input=it.take(80);error=null},"Mis. Identitas",Modifier.fillMaxWidth(),tag="folderName",clearTag="clearFolderName",enabled=!busy,invalid=error!=null,onDone={keyboard?.hide()})
                            }
                            if(error!=null)Text(error!!,color=p.danger,fontSize=12.sp)
                            PrimaryButton(if(busy)"Menyimpan…" else if(rename)"Simpan" else "Buat folder",enabled=!busy&&input.isNotBlank(),tag="submitFolder"){
                                val old=selection.firstOrNull()
                                change({if(rename&&old!=null)it.renameFolder(old,input) else it.createFolder(input)}){next->
                                    focusManager.clearFocus();keyboard?.hide();overlay=Overlay.None;choosing=false;selection=emptySet()
                                    if(!rename)pendingRoute=Route(next.folders.last().id)
                                    notice=if(rename)"Nama folder diperbarui." else "Folder dibuat."
                                }
                            }
                        }
                    }
                }
                if(floatAdd) Box(Modifier.align(Alignment.BottomEnd).imePadding().padding(horizontal=16.dp,vertical=12.dp)){
                    CircleControl("plus",when{overlay==Overlay.Create->"Tutup formulir";overlay!=Overlay.None->"Tutup menu";else->"Buat folder"},onClick={if(overlay!=Overlay.None)close() else {pendingRoute=null;openCreate()}},primary=true,big=true,tag="add",rotation={plusAngle},enabled=!busy)
                }
                if(floatMore) Box(Modifier.align(Alignment.TopEnd).zIndex(if(retainedOverlay.isForm())-.1f else 1f).padding(end=if(selectedDoc!=null)PageInset+80.dp else PageInset,top=NavTop+(NavHeight-NavControl)/2)){
                    CircleControl("more",if(overlay.isPopover())"Tutup menu" else "Menu",onClick={if(overlay!=Overlay.None)close()else overlay=Overlay.Menu},tag="more",enabled=!busy)
                }
                if(overlay==Overlay.Discard) ConfirmPrompt("Buang perubahan?","Pengaturan contoh yang belum disimpan akan hilang.","Buang",onCancel={close()},onConfirm={close();navigate(route.copy(document=null))})
                if(overlay==Overlay.Delete) ConfirmPrompt("Hapus ${selection.size} folder?","Hanya folder dalam aplikasi uji ini yang akan dihapus.",if(busy)"Menghapus…" else "Hapus",busy=busy,error=error,tag="confirmDelete",onCancel={close()},onConfirm={
                    change({it.removeFolders(selection)}){overlay=Overlay.None;choosing=false;selection=emptySet();route=Route();notice="Folder dihapus."}
                })
                if(overlay==Overlay.Probe) Dialog(onDismissRequest={close()}){
                    Surface(shape=RoundedCornerShape(26.dp),color=p.panel){
                        Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                            Text("Hasil uji kelancaran",fontWeight=FontWeight.SemiBold,fontSize=20.sp)
                            Text(report,Modifier.heightIn(max=300.dp).verticalScroll(rememberScrollState()),fontSize=13.sp,color=p.muted)
                            PrimaryButton("Salin hasil",tag="copyReport"){services.copyText(report);close();notice="Hasil disalin."}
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
        Glyph(kind,if(primary)Color.White else if(enabled)p.text else p.muted,Modifier.size(if(big)26.dp else 22.dp).graphicsLayer{rotationZ=rotation()})
    }
}
@Composable private fun TextAction(text:String,enabled:Boolean=true,color:Color=LocalPalette.current.accent,tag:String?=null,description:String?=null,horizontalPadding:Dp=12.dp,onClick:()->Unit){
    val p=LocalPalette.current
    val source=remember{MutableInteractionSource()}
    val pressed by source.collectIsPressedAsState()
    val focused by source.collectIsFocusedAsState()
    val m=Modifier.heightIn(min=44.dp).clip(RoundedCornerShape(12.dp)).background(if(pressed||focused)p.secondary else Color.Transparent)
        .clickable(enabled=enabled,role=Role.Button,interactionSource=source,indication=null,onClick=onClick)
        .then(if(description!=null)Modifier.semantics{contentDescription=description}else Modifier)
        .padding(horizontal=horizontalPadding,vertical=8.dp)
    Box(if(tag==null)m else m.testTag(tag),contentAlignment=Alignment.Center){Text(text,color=if(enabled)color else p.muted.copy(alpha=.65f),fontSize=15.sp,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)}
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
    Box(if(tag==null)m else m.testTag(tag),contentAlignment=Alignment.Center){Text(text,color=if(enabled)Color.White else p.muted,fontSize=15.sp,fontWeight=FontWeight.SemiBold)}
}
@Composable private fun CleanField(value:String,onValue:(String)->Unit,placeholder:String,modifier:Modifier=Modifier,tag:String,clearTag:String,searchField:Boolean=false,autoFocus:Boolean=false,enabled:Boolean=true,invalid:Boolean=false,onDone:()->Unit={}){
    val p=LocalPalette.current
    val focus=remember{FocusRequester()}
    var focused by remember{mutableStateOf(false)}
    val keyboard=LocalSoftwareKeyboardController.current
    val shape=RoundedCornerShape(if(searchField)24.dp else 12.dp)
    val borderColor=if(invalid)p.danger else if(focused)p.accent else p.line
    LaunchedEffect(autoFocus){if(autoFocus){focus.requestFocus();keyboard?.show()}}
    Row(modifier.heightIn(min=46.dp).clip(shape).background(p.secondary).border(if(focused||invalid)1.5.dp else 1.dp,borderColor,shape).padding(start=12.dp),
        verticalAlignment=Alignment.CenterVertically){
        if(searchField){Glyph("search",p.muted,Modifier.size(20.dp));Spacer(Modifier.width(8.dp))}
        BasicTextField(value,onValue,Modifier.weight(1f).focusRequester(focus).onFocusChanged{focused=it.isFocused}.testTag(tag),enabled=enabled,singleLine=true,textStyle=TextStyle(color=p.text,fontSize=16.sp,lineHeight=20.sp),cursorBrush=SolidColor(p.accent),
            keyboardOptions=KeyboardOptions(imeAction=if(searchField)ImeAction.Search else ImeAction.Done),keyboardActions=KeyboardActions(onSearch={onDone()},onDone={onDone()}),
            decorationBox={inner->Box(Modifier.heightIn(min=44.dp),contentAlignment=Alignment.CenterStart){if(value.isEmpty())Text(placeholder,color=p.muted,fontSize=16.sp,maxLines=1,overflow=TextOverflow.Ellipsis);inner()}})
        if(value.isNotEmpty())Box(Modifier.size(44.dp).clip(CircleShape).clickable(enabled=enabled,role=Role.Button,onClick={onValue("");focus.requestFocus()}).semantics{contentDescription=when(clearTag){"clearSearch"->"Hapus teks pencarian";"clearPurpose"->"Hapus teks tujuan";"clearRecipient"->"Hapus teks penerima";else->"Hapus teks nama folder"}}.testTag(clearTag),contentAlignment=Alignment.Center){
            Glyph("clear",p.muted,Modifier.size(19.dp))
        }else Spacer(Modifier.width(12.dp))
    }
}
@Composable private fun MenuRow(text:String,icon:String,enabled:Boolean=true,color:Color=LocalPalette.current.text,onClick:()->Unit){
    val p=LocalPalette.current
    val source=remember{MutableInteractionSource()}
    val pressed by source.collectIsPressedAsState()
    val focused by source.collectIsFocusedAsState()
    Row(Modifier.fillMaxWidth().heightIn(min=48.dp).clip(RoundedCornerShape(12.dp)).background(if(pressed||focused)p.secondary else Color.Transparent).clickable(enabled=enabled,role=Role.Button,interactionSource=source,indication=null,onClick=onClick).padding(horizontal=12.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
        Glyph(icon,if(enabled)color else p.muted,Modifier.size(20.dp))
        Text(text,Modifier.weight(1f),color=if(enabled)color else p.muted,fontSize=15.sp,maxLines=2)
    }
}
@Composable private fun ConfirmPrompt(title:String,description:String,confirm:String,busy:Boolean=false,error:String?=null,tag:String?=null,onCancel:()->Unit,onConfirm:()->Unit){
    val p=LocalPalette.current
    Dialog(onDismissRequest={if(!busy)onCancel()}){
        Surface(shape=RoundedCornerShape(24.dp),color=p.panel,modifier=Modifier.widthIn(max=320.dp)){
            Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally){
                Column(Modifier.padding(horizontal=20.dp,vertical=18.dp),verticalArrangement=Arrangement.spacedBy(8.dp),horizontalAlignment=Alignment.CenterHorizontally){
                    Text(title,fontSize=19.sp,fontWeight=FontWeight.SemiBold,textAlign=TextAlign.Center)
                    Text(description,fontSize=14.sp,color=p.muted,textAlign=TextAlign.Center)
                    if(error!=null)Text(error,fontSize=13.sp,color=p.danger,textAlign=TextAlign.Center)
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
@Composable private fun RadialProgress(modifier:Modifier=Modifier){
    val p=LocalPalette.current
    val motion=LocalMotion.current
    val phase=if(motion){val animation=rememberInfiniteTransition(label="loading");val angle by animation.animateFloat(0f,12f,infiniteRepeatable(tween(900,easing=LinearEasing),RepeatMode.Restart),label="loading spokes");angle}else 0f
    Canvas(modifier.semantics{contentDescription="Memuat koleksi";progressBarRangeInfo=ProgressBarRangeInfo.Indeterminate}){
        val w=size.minDimension;val active=if(motion)phase.toInt()%12 else 0
        repeat(12){i->rotate(i*30f,center){drawLine(p.accent.copy(alpha=(1f-((active-i+12)%12)/12f).coerceAtLeast(.16f)),Offset(center.x,center.y-w*.42f),Offset(center.x,center.y-w*.25f),strokeWidth=w*.075f,cap=StrokeCap.Round)}}
    }
}
@Composable private fun StateView(title:String,description:String,action:String?,onAction:()->Unit){
    val p=LocalPalette.current
    Column(Modifier.fillMaxSize().padding(32.dp),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
        Glyph("folder",p.muted,Modifier.size(50.dp));Spacer(Modifier.height(18.dp));Text(title,fontSize=20.sp,fontWeight=FontWeight.SemiBold)
        Text(description,color=p.muted,fontSize=14.sp,textAlign=TextAlign.Center,modifier=Modifier.padding(vertical=10.dp))
        if(action!=null)PrimaryButton(action,onClick=onAction)
    }
}
@OptIn(ExperimentalFoundationApi::class)
@Composable private fun FolderCard(f:Folder,choosing:Boolean,selected:Boolean,click:()->Unit,longClick:()->Unit,compact:Boolean){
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
        Box(Modifier.padding(if(compact)3.dp else 8.dp).fillMaxWidth().aspectRatio(if(compact)1.22f else 2.0f)) {
            FolderArt(f.tone,f.documents.size,Modifier.matchParentSize(),selected)
            if(choosing)Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(28.dp).clip(CircleShape).background(if(selected)p.primary else p.panel).border(1.dp,p.line,CircleShape),contentAlignment=Alignment.Center){if(selected)Glyph("check",Color.White,Modifier.size(18.dp))}
            else Box(Modifier.align(Alignment.BottomEnd).padding(14.dp).size(if(compact)30.dp else 36.dp).clip(CircleShape).background(Color.White.copy(alpha=.94f)),contentAlignment=Alignment.Center){Glyph("next",Color(0xFF244039),Modifier.size(18.dp))}
        }
        Text(f.name,Modifier.padding(horizontal=4.dp),fontSize=if(compact)15.sp else 19.sp,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
        Text("${f.documents.size} dokumen",fontSize=12.sp,color=p.muted,modifier=Modifier.padding(top=3.dp,bottom=6.dp))
    }
}
@Composable private fun FolderArt(tone:Int,count:Int,modifier:Modifier,selected:Boolean){
    val palette=LocalPalette.current
    val pocket=when(tone){0->Color(0xFFF0B5B4);1->Color(0xFFA3B3E8);else->Color(0xFF9ECABB)}
    val motion=LocalMotion.current
    val lift by animateFloatAsState(if(selected).06f else 0f,spatialSpring(motion,650f),label="paper lift")
    Canvas(modifier){
        val w=size.width;val h=size.height
        val r=h*.14f
        drawRoundRect(pocket.copy(alpha=.72f),Offset(w*.025f,h*.15f),Size(w*.95f,h*.82f),CornerRadius(r))
        val paperColors=listOf(Color(0xFFD1E5EA),Color(0xFFF7E2B6),Color(0xFFA6CABF))
        val n=count.coerceIn(0,3)
        for(i in 0 until n){
            val paperW=w*(if(n==1).55f else .37f)
            val x=if(n==1)(w-paperW)/2 else if(n==2)w*(.17f+i*.28f) else w*(.075f+i*.265f)
            val y=h*(.035f-lift+if(i==1).035f else .015f)
            val ph=h*.64f
            rotate(if(n==1)0f else (i-(n-1)/2f)*7f,Offset(x+paperW/2,y+ph/2)){
                drawRoundRect(Color.White.copy(alpha=.74f),Offset(x-2,y-2),Size(paperW+4,ph+4),CornerRadius(h*.09f))
                drawRoundRect(paperColors[i],Offset(x,y),Size(paperW,ph),CornerRadius(h*.09f))
                for(j in 0..2)drawRoundRect(Color(0xFF48685E).copy(alpha=if(j==0).45f else .22f),Offset(x+paperW*.2f,y+ph*(.24f+j*.11f)),Size(paperW*(if(j==2).36f else .58f),h*.018f),CornerRadius(2f))
            }
        }
        val face=Brush.verticalGradient(listOf(pocket.copy(alpha=.72f),pocket.copy(alpha=.88f),pocket.copy(alpha=.97f)),startY=h*.45f,endY=h)
        drawRoundRect(face,Offset(w*.05f,h*.46f),Size(w*.9f,h*.48f),CornerRadius(r))
        drawRoundRect(Color.White.copy(alpha=.58f),Offset(w*.05f,h*.46f),Size(w*.9f,h*.48f),CornerRadius(r),style=Stroke(1.5.dp.toPx()))
        if(selected)drawRoundRect(palette.accent,Offset(w*.025f,h*.15f),Size(w*.95f,h*.82f),CornerRadius(r),style=Stroke(2.dp.toPx()))
    }
}
@Composable private fun DocumentRow(d:SampleDocument,onClick:()->Unit){
    val p=LocalPalette.current
    val source=remember{MutableInteractionSource()}
    val pressed by source.collectIsPressedAsState();val focused by source.collectIsFocusedAsState()
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if(pressed)p.secondary else Color.Transparent).then(if(focused)Modifier.border(1.5.dp,p.accent,RoundedCornerShape(12.dp))else Modifier).clickable(role=Role.Button,interactionSource=source,indication=null,onClick=onClick).padding(vertical=10.dp,horizontal=2.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
        PaperPreview(Modifier.size(60.dp,64.dp))
        Column(Modifier.weight(1f)){Text(d.name,fontSize=16.sp,fontWeight=FontWeight.SemiBold,maxLines=2,overflow=TextOverflow.Ellipsis);Text("Contoh · ${d.pages} halaman",fontSize=13.sp,color=p.muted)}
        
    }
}
@Composable private fun SaveControl(enabled:Boolean,text:String,onClick:()->Unit){
    val p=LocalPalette.current
    val source=remember{MutableInteractionSource()};val pressed by source.collectIsPressedAsState();val focused by source.collectIsFocusedAsState()
    val scale by animateFloatAsState(if(pressed&&enabled).96f else 1f,spatialSpring(LocalMotion.current,1000f),label="save press")
    Box(Modifier.width(72.dp).height(NavControl).graphicsLayer{scaleX=scale;scaleY=scale}.clip(CircleShape).background(if(enabled)p.primary else p.secondary).then(if(focused)Modifier.border(2.dp,p.accent,CircleShape)else Modifier).clickable(enabled=enabled,role=Role.Button,interactionSource=source,indication=null,onClick=onClick).testTag("saveSample"),contentAlignment=Alignment.Center){
        Text(text,fontSize=if(text.length>7)11.sp else 14.sp,color=if(enabled)Color.White else p.muted,fontWeight=FontWeight.SemiBold,maxLines=1)
    }
}
@Composable private fun DockAction(icon:String,label:String,modifier:Modifier=Modifier,enabled:Boolean=true,selected:Boolean=false,color:Color=LocalPalette.current.text,tag:String?=null,onClick:()->Unit){
    val p=LocalPalette.current
    val source=remember{MutableInteractionSource()};val pressed by source.collectIsPressedAsState();val focused by source.collectIsFocusedAsState()
    val scale by animateFloatAsState(if(pressed&&enabled).95f else 1f,spatialSpring(LocalMotion.current,1000f),label="dock press")
    val tint=if(!enabled)p.muted.copy(alpha=.55f) else if(selected)p.accent else color
    val m=modifier.heightIn(min=48.dp).graphicsLayer{scaleX=scale;scaleY=scale}.clip(RoundedCornerShape(25.dp)).background(if(selected||focused)p.secondary else Color.Transparent)
        .then(if(focused)Modifier.border(2.dp,p.accent,RoundedCornerShape(25.dp))else Modifier)
        .clickable(enabled=enabled,role=Role.Button,interactionSource=source,indication=null,onClick=onClick)
        .semantics{contentDescription=if(enabled)label else "$label (belum tersedia dalam pratinjau)";this.selected=selected}.padding(vertical=5.dp)
    Column(if(tag==null)m else m.testTag(tag),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
        Glyph(icon,tint,Modifier.size(21.dp));Text(label,color=tint,fontSize=11.sp,fontWeight=FontWeight.Medium,maxLines=1)
    }
}
@Composable private fun SamplePreview(d:SampleDocument,draft:SampleWatermark,onChange:(SampleWatermark)->Unit){
    val p=LocalPalette.current
    val scope=rememberCoroutineScope()
    val motion=LocalMotion.current
    var tab by remember(d.id){mutableIntStateOf(-1)}
    var lastTab by remember(d.id){mutableIntStateOf(0)}
    val keyboard=LocalSoftwareKeyboardController.current
    val focus=LocalFocusManager.current
    fun setTab(index:Int){focus.clearFocus();keyboard?.hide();if(tab==index)tab=-1 else {lastTab=index;tab=index}}
    var full by remember(d.id){mutableStateOf(false)}
    var before by remember(d.id){mutableStateOf(false)}
    val pager=rememberPagerState(pageCount={d.pages})
    fun go(page:Int){scope.launch{if(motion)pager.animateScrollToPage(page)else pager.scrollToPage(page)}}
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal=PageInset)){
        val panelHeight=minOf(268.dp,maxHeight*.40f)
        Column(Modifier.fillMaxSize(),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)){
            Box(Modifier.weight(1f).fillMaxWidth().testTag("editorCanvas"),contentAlignment=Alignment.Center){
                HorizontalPager(pager,Modifier.fillMaxSize(),pageSpacing=12.dp){page->
                    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal=4.dp,vertical=8.dp),contentAlignment=Alignment.Center){
                        val w=minOf(maxWidth,maxHeight*.72f)
                        SamplePage(draft, before, page+1,Modifier.width(w).aspectRatio(.72f)
                            .pointerInput(d.id){detectTapGestures(onLongPress={before=true},onPress={tryAwaitRelease();before=false})})
                    }
                }
            }
            val hint=if(before)"Sebelum watermark" else "Tahan gambar untuk lihat sebelum watermark"
            Row(Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("canvasTools"),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                CircleControl("crop","Potong foto (belum tersedia dalam pratinjau)",onClick={},enabled=false)
                Box(Modifier.weight(1f),contentAlignment=Alignment.Center){
                    if(d.pages>1)Row(Modifier.clip(RoundedCornerShape(28.dp)).background(p.panel).border(1.dp,p.line,RoundedCornerShape(28.dp)).padding(horizontal=2.dp),verticalAlignment=Alignment.CenterVertically){
                        CircleControl("back","Sebelumnya",{go((pager.currentPage-1).coerceAtLeast(0))},enabled=pager.currentPage>0)
                        Text("${pager.currentPage+1} / ${d.pages}",fontSize=13.sp,color=p.muted,modifier=Modifier.padding(horizontal=8.dp))
                        CircleControl("next","Berikutnya",{go((pager.currentPage+1).coerceAtMost(d.pages-1))},enabled=pager.currentPage<d.pages-1)
                    }else Text(hint,color=p.muted,fontSize=12.sp,textAlign=TextAlign.Center)
                }
                CircleControl("expand","Pratinjau layar penuh",onClick={full=true})
            }
            if(d.pages>1)Text(hint,color=p.muted,fontSize=12.sp,textAlign=TextAlign.Center)
            AnimatedVisibility(tab>=0,enter=slideInVertically(spatialSpring(motion,620f)){it},exit=slideOutVertically(spatialSpring(motion,760f)){it}){
                Column(Modifier.fillMaxWidth().height(panelHeight).clip(RoundedCornerShape(24.dp)).background(p.panel).border(1.dp,p.line,RoundedCornerShape(24.dp)).testTag("editorInspector")){
                    Box(Modifier.fillMaxWidth().height(22.dp),contentAlignment=Alignment.Center){Box(Modifier.width(36.dp).height(4.dp).clip(CircleShape).background(p.line))}
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal=16.dp).padding(bottom=12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                        when(if(tab>=0)tab else lastTab){
                            0->{
                                Text("Isi watermark",fontSize=14.sp,color=p.muted,fontWeight=FontWeight.SemiBold)
                                Text("Tujuan penggunaan",fontSize=13.sp,fontWeight=FontWeight.Medium)
                                CleanField(draft.purpose,{onChange(draft.copy(purpose=it.take(160)))},"Hanya untuk keperluan ini",Modifier.fillMaxWidth(),"purpose","clearPurpose")
                                Text("Penerima (opsional)",fontSize=13.sp,fontWeight=FontWeight.Medium)
                                CleanField(draft.recipient,{onChange(draft.copy(recipient=it.take(80)))},"Nama instansi",Modifier.fillMaxWidth(),"recipient","clearRecipient")
                                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text("Kapital",Modifier.weight(1f),fontSize=15.sp);Switch(draft.uppercase,{onChange(draft.copy(uppercase=it))},colors=SwitchDefaults.colors(checkedTrackColor=p.primary))}
                            }
                            1->WatermarkStyle(draft,onChange)
                            2->{
                                Text("Hasil",fontSize=14.sp,color=p.muted,fontWeight=FontWeight.SemiBold)
                                Text("${d.pages} halaman · Dokumen contoh",fontSize=16.sp,fontWeight=FontWeight.Medium)
                                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text("Watermark",fontSize=13.sp,color=p.muted,modifier=Modifier.weight(1f));Text(if(draft.purpose.isNotBlank()||draft.recipient.isNotBlank())"Aktif" else "Kosong",color=p.accent,fontSize=13.sp)}
                                HorizontalDivider(color=p.line)
                                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text("Opasitas",fontSize=13.sp,color=p.muted,modifier=Modifier.weight(1f));Text("${(draft.opacity*100).roundToInt()}%",fontSize=13.sp)}
                                HorizontalDivider(color=p.line)
                                Text("Simpan untuk mempertahankan pengaturan contoh. Ekspor dokumen asli belum tersedia.",fontSize=13.sp,color=p.muted,lineHeight=19.sp)
                            }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(31.dp)).background(p.panel).border(1.dp,p.line,RoundedCornerShape(31.dp)).padding(4.dp).testTag("editorDock"),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)){
                DockAction("text","Isi",Modifier.weight(1f),selected=tab==0,tag="editorContent"){setTab(0)}
                DockAction("sliders","Tampilan",Modifier.weight(1f),selected=tab==1,tag="editorStyle"){setTab(1)}
                DockAction("document","Hasil",Modifier.weight(1f),selected=tab==2,tag="editorResult"){setTab(2)}
                DockAction("export","Ekspor",Modifier.width(58.dp),enabled=false){}
            }
            Spacer(Modifier.height(DockInset-8.dp))
        }
    }
    if(full)Dialog(onDismissRequest={full=false}){
        Surface(shape=RoundedCornerShape(24.dp),color=p.panel){
            Column(Modifier.padding(12.dp),horizontalAlignment=Alignment.CenterHorizontally){
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text("Pratinjau contoh",Modifier.weight(1f),fontWeight=FontWeight.SemiBold);CircleControl("close","Tutup pratinjau",{full=false})}
                BoxWithConstraints(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center){SamplePage(draft,false,pager.currentPage+1,Modifier.width(minOf(maxWidth,374.dp)).aspectRatio(.72f))}
            }
        }
    }
}
private val inkColors=listOf(Color(0xFFB52C34),Color(0xFF242729),Color.White,Color(0xFF176F58),Color(0xFF22599B))
@Composable private fun SamplePage(draft:SampleWatermark,before:Boolean,page:Int,modifier:Modifier){
    val font=when(draft.font){1->FontFamily.Serif;2->FontFamily.Monospace;else->FontFamily.SansSerif}
    val label=listOf(draft.purpose,draft.recipient).filter{it.isNotBlank()}.joinToString(" · ").let{if(draft.uppercase)it.uppercase()else it}
    Box(modifier.clip(RoundedCornerShape(8.dp)).background(Color.White)){
        PaperPreview(Modifier.matchParentSize())
        if(!before&&label.isNotBlank())Column(Modifier.matchParentSize().clipToBounds().graphicsLayer{rotationZ=draft.angle;alpha=draft.opacity},verticalArrangement=Arrangement.SpaceEvenly){
            repeat(draft.density+2){
                Text(label,Modifier.fillMaxWidth(),fontSize=draft.size.sp,textAlign=TextAlign.Center,overflow=TextOverflow.Clip,maxLines=2,color=inkColors[draft.color],fontWeight=if(draft.bold)FontWeight.Bold else FontWeight.Normal,fontStyle=if(draft.italic)FontStyle.Italic else FontStyle.Normal,fontFamily=font,textDecoration=if(draft.underline)TextDecoration.Underline else TextDecoration.None)
            }
        }
        Text("Contoh · $page",Modifier.align(Alignment.BottomEnd).padding(8.dp),fontSize=10.sp,color=Color(0xFF657B73))
    }
}
@Composable private fun WatermarkStyle(draft:SampleWatermark,onChange:(SampleWatermark)->Unit){
    val p=LocalPalette.current
    var tool by remember{mutableIntStateOf(0)}
    Text("Tampilan watermark",fontSize=14.sp,color=p.muted,fontWeight=FontWeight.SemiBold)
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(4.dp)){
        listOf("Font","Opasitas","Ukuran","Miring","Kerapatan","Warna").forEachIndexed{i,label->
            Box(Modifier.heightIn(min=44.dp).clip(RoundedCornerShape(12.dp)).background(if(tool==i)p.selected else p.secondary).selectable(tool==i,role=Role.Tab,onClick={tool=i}).padding(horizontal=12.dp),contentAlignment=Alignment.Center){Text(label,fontSize=13.sp,color=if(tool==i)p.accent else p.muted)}
        }
    }
    when(tool){
        0->{
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                listOf("Sans","Serif","Mono").forEachIndexed{i,label->Box(Modifier.weight(1f).heightIn(min=44.dp).clip(RoundedCornerShape(12.dp)).background(if(draft.font==i)p.selected else p.secondary).selectable(draft.font==i,role=Role.RadioButton,onClick={onChange(draft.copy(font=i))}),contentAlignment=Alignment.Center){Text(label,fontFamily=when(i){1->FontFamily.Serif;2->FontFamily.Monospace;else->FontFamily.SansSerif},color=if(draft.font==i)p.accent else p.text)}}
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                listOf(Triple("B",draft.bold,"Tebal"),Triple("I",draft.italic,"Miring"),Triple("U",draft.underline,"Garis bawah")).forEachIndexed{i,(label,active,desc)->Box(Modifier.weight(1f).heightIn(min=44.dp).clip(RoundedCornerShape(12.dp)).background(if(active)p.selected else p.secondary).selectable(active,role=Role.Checkbox,onClick={onChange(when(i){0->draft.copy(bold=!active);1->draft.copy(italic=!active);else->draft.copy(underline=!active)})}).semantics{contentDescription=desc},contentAlignment=Alignment.Center){Text(label,fontWeight=if(i==0)FontWeight.Bold else FontWeight.Normal,fontStyle=if(i==1)FontStyle.Italic else FontStyle.Normal,textDecoration=if(i==2)TextDecoration.Underline else TextDecoration.None,color=if(active)p.accent else p.text)}}
            }
        }
        1->StyleSlider("Opasitas","${(draft.opacity*100).roundToInt()}%",draft.opacity,.1f..1f){onChange(draft.copy(opacity=it))}
        2->StyleSlider("Ukuran","${draft.size.roundToInt()}",draft.size,10f..26f){onChange(draft.copy(size=it))}
        3->StyleSlider("Sudut","${draft.angle.roundToInt()}°",draft.angle,-60f..0f){onChange(draft.copy(angle=it))}
        4->StyleSlider("Kerapatan","${draft.density}",draft.density.toFloat(),1f..5f){onChange(draft.copy(density=it.roundToInt()))}
        5->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){
            inkColors.forEachIndexed{i,c->Box(Modifier.size(44.dp).border(if(i==draft.color)2.dp else 1.dp,if(i==draft.color)p.accent else p.line,CircleShape).clip(CircleShape).selectable(i==draft.color,role=Role.RadioButton,onClick={onChange(draft.copy(color=i))}).semantics{contentDescription=listOf("Merah","Hitam","Putih","Hijau","Biru")[i]}.padding(5.dp),contentAlignment=Alignment.Center){Box(Modifier.fillMaxSize().clip(CircleShape).background(c))}}
        }
    }
    TextAction("Reset tampilan",horizontalPadding=2.dp){onChange(SampleWatermark(purpose=draft.purpose,recipient=draft.recipient,uppercase=draft.uppercase))}
}
@Composable private fun StyleSlider(label:String,display:String,value:Float,range:ClosedFloatingPointRange<Float>,onValue:(Float)->Unit){
    val p=LocalPalette.current
    Row(Modifier.fillMaxWidth()){Text(label,Modifier.weight(1f),fontSize=14.sp);Text(display,color=p.accent,fontSize=14.sp)}
    Slider(value,onValue,valueRange=range,colors=SliderDefaults.colors(thumbColor=p.primary,activeTrackColor=p.accent,inactiveTrackColor=p.secondary))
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
@Composable private fun Glyph(kind:String,color:Color,modifier:Modifier){
    val clearCut=LocalPalette.current.secondary
    Canvas(modifier){
        val w=size.width;val h=size.height;val unit=w/24f;val v=h/24f
        fun line(x1:Float,y1:Float,x2:Float,y2:Float)=drawLine(color,Offset(x1*unit,y1*v),Offset(x2*unit,y2*v),strokeWidth=1.9f*unit,cap=StrokeCap.Round)
        fun path(vararg coordinates:Float){val p=Path();p.moveTo(coordinates[0]*unit,coordinates[1]*v);for(i in 2 until coordinates.size step 2)p.lineTo(coordinates[i]*unit,coordinates[i+1]*v);drawPath(p,color,style=Stroke(1.9f*unit,cap=StrokeCap.Round,join=StrokeJoin.Round))}
        when(kind){
            "scan"->{path(3f,9f,3f,4f,8f,4f);path(16f,4f,21f,4f,21f,9f);path(21f,15f,21f,20f,16f,20f);path(8f,20f,3f,20f,3f,15f);line(5f,12f,19f,12f)}
            "crop"->{path(6f,3f,6f,18f,21f,18f);path(3f,6f,18f,6f,18f,21f)}
            "expand"->{path(3f,9f,3f,3f,9f,3f);path(15f,3f,21f,3f,21f,9f);path(21f,15f,21f,21f,15f,21f);path(9f,21f,3f,21f,3f,15f)}
            "document"->{path(6f,3f,14f,3f,19f,8f,19f,21f,6f,21f,6f,3f);path(14f,3f,14f,8f,19f,8f);line(9f,12f,16f,12f);line(9f,16f,16f,16f)}
            "text"->{line(5f,4f,19f,4f);line(12f,4f,12f,20f);line(8f,20f,16f,20f)}
            "sliders"->{line(4f,7f,20f,7f);line(4f,17f,20f,17f);drawCircle(clearCut,3f*unit,Offset(9f*unit,7f*v));drawCircle(color,3f*unit,Offset(9f*unit,7f*v),style=Stroke(1.5f*unit));drawCircle(clearCut,3f*unit,Offset(15f*unit,17f*v));drawCircle(color,3f*unit,Offset(15f*unit,17f*v),style=Stroke(1.5f*unit))}
            "export"->{line(12f,3f,12f,15f);path(7f,10f,12f,15f,17f,10f);path(4f,15f,4f,20f,20f,20f,20f,15f)}
            "plus"->{line(12f,4f,12f,20f);line(4f,12f,20f,12f)}
            "close"->{line(6f,6f,18f,18f);line(18f,6f,6f,18f)}
            "clear"->{drawCircle(color,10f*unit,Offset(12f*unit,12f*v));val cut=clearCut;drawLine(cut,Offset(8f*unit,8f*v),Offset(16f*unit,16f*v),strokeWidth=1.9f*unit,cap=StrokeCap.Round);drawLine(cut,Offset(16f*unit,8f*v),Offset(8f*unit,16f*v),strokeWidth=1.9f*unit,cap=StrokeCap.Round)}
            "back"->path(15f,4f,7f,12f,15f,20f)
            "next"->path(9f,5f,16f,12f,9f,19f)
            "more"->{for(i in 0..2)drawCircle(color,1.5f*unit,Offset((6f+i*6f)*unit,12f*v))}
            "search"->{drawCircle(color,6.5f*unit,Offset(10f*unit,10f*v),style=Stroke(1.9f*unit));line(15f,15f,21f,21f)}
            "check"->path(4f,12f,9f,17f,20f,6f)
            "grid"->{for(i in 0..1)for(j in 0..1)drawRoundRect(color,Offset((3+i*10)*unit,(3+j*10)*v),Size(8*unit,8*v),CornerRadius(unit),style=Stroke(1.5f*unit))}
            "theme"->{drawCircle(color,8f*unit,Offset(12f*unit,12f*v),style=Stroke(1.8f*unit));line(12f,4f,12f,20f)}
            "edit"->{path(4f,20f,5f,14f,16f,3f,21f,8f,10f,19f,4f,20f);line(14f,5f,19f,10f)}
            "trash"->{line(4f,6f,20f,6f);path(7f,6f,8f,21f,16f,21f,17f,6f);path(9f,6f,9f,3f,15f,3f,15f,6f)}
            "pulse"->path(2f,12f,7f,12f,10f,5f,14f,19f,17f,12f,22f,12f)
            else->path(3f,6f,9f,6f,11f,9f,21f,9f,21f,20f,3f,20f,3f,6f)
        }
    }
}
