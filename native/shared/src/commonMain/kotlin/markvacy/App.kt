package markvacy

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.zIndex
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlin.math.roundToInt

private data class Palette(val bg:Color,val panel:Color,val secondary:Color,val text:Color,val muted:Color,val line:Color,val accent:Color,val primary:Color,val selected:Color,val danger:Color)
private val light=Palette(Color(0xFFEFF3F3),Color.White,Color(0xFFE4E8E8),Color(0xFF1D2424),Color(0xFF626B6B),Color(0xFFD5DDDB),Color(0xFF176F58),Color(0xFF14654F),Color(0xFFD9ECE6),Color(0xFFBA3030))
private val dark=Palette(Color(0xFF121616),Color(0xFF202525),Color(0xFF2C3232),Color(0xFFF5F6F4),Color(0xFFB5BDBB),Color(0xFF394240),Color(0xFF75D8BA),Color(0xFF14654F),Color(0xFF29443B),Color(0xFFFF918A))
private val LocalPalette=staticCompositionLocalOf { light }
private val LocalMotion=staticCompositionLocalOf { true }
private enum class Overlay { None, Menu, Create, Rename, Appearance, Delete, Probe }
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
    val scope=rememberCoroutineScope()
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
    fun close(){if(!busy){overlay=Overlay.None;error=null}}
    fun back(){
        when{
            overlay!=Overlay.None -> close()
            choosing -> {choosing=false;selection=emptySet()}
            search -> {search=false;query=""}
            route.document!=null -> route=route.copy(document=null)
            route.folder!=null -> route=Route()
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
        choosing=true;search=false;query=""
    }
    PlatformBackHandler(blocksBackground||choosing||search||route.folder!=null){if(overlay!=Overlay.None)back() else if(!blocksBackground)back()}
    CompositionLocalProvider(LocalPalette provides p, LocalMotion provides motion, LocalContentColor provides p.text) {
        MaterialTheme(typography=Typography(bodyLarge=TextStyle(fontSize=16.sp,letterSpacing=0.sp),bodyMedium=TextStyle(fontSize=14.sp,letterSpacing=0.sp),bodySmall=TextStyle(fontSize=12.sp,letterSpacing=0.sp)),colorScheme=if(isDark) darkColorScheme(primary=p.accent,onPrimary=Color.White,surface=p.panel,onSurface=p.text,background=p.bg,onBackground=p.text) else lightColorScheme(primary=p.accent,onPrimary=Color.White,surface=p.panel,onSurface=p.text,background=p.bg,onBackground=p.text)) {
            Box(Modifier.fillMaxSize().background(p.bg).safeDrawingPadding().onPreviewKeyEvent {
                if(it.type==KeyEventType.KeyDown&&it.key==Key.Escape&&(blocksBackground||choosing||search||route.folder!=null)){if(overlay!=Overlay.None||!blocksBackground)back();true}else false
            }) {
                val selectedFolder=workspace.folders.find{it.id==route.folder}
                val selectedDoc=selectedFolder?.documents?.find{it.id==route.document}
                val floatAdd=loaded&&!choosing&&route.folder==null
                val floatMore=loaded&&!choosing&&!search&&selectedDoc==null
                Column(Modifier.fillMaxSize().then(if(blocksBackground) Modifier.clearAndSetSemantics{} else Modifier)) {
                    Box(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=8.dp).heightIn(min=52.dp)){
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                            when {
                                choosing||search||route.folder!=null -> CircleControl(if(choosing||search)"close" else "back",if(choosing)"Batal memilih" else if(search)"Tutup pencarian" else "Kembali",onClick={back()})
                                else -> BrandMark()
                            }
                            if(search){
                                OutlinedTextField(query,{query=it},Modifier.weight(1f).testTag("searchInput"),singleLine=true,placeholder={Text("Cari folder")},shape=RoundedCornerShape(14.dp))
                            } else {
                                if(choosing) Text("${selection.size} dipilih",Modifier.weight(1f),fontSize=20.sp,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
                                else AnimatedContent(targetState=route,modifier=Modifier.weight(1f).heightIn(min=48.dp).clipToBounds(),contentAlignment=Alignment.Center,transitionSpec={
                                    val forward=targetState.depth>initialState.depth
                                    (slideInHorizontally(spatialSpring(motion,650f)){if(forward)it else -it/4} togetherWith slideOutHorizontally(spatialSpring(motion,650f)){if(forward)-it/4 else it}).apply{targetContentZIndex=if(forward)1f else -1f}.using(SizeTransform(clip=true))
                                },label="navigation title"){r->
                                    val f=workspace.folders.find{it.id==r.folder}
                                    val d=f?.documents?.find{it.id==r.document}
                                    Column(Modifier.fillMaxWidth().heightIn(min=48.dp).background(p.bg),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
                                        Text(d?.name?:f?.name?:"Dokumen Saya",fontSize=20.sp,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
                                        if(f!=null)Text(if(d!=null)"Dokumen › ${f.name}" else "Dokumen Saya",fontSize=12.sp,color=p.muted,maxLines=1,overflow=TextOverflow.Ellipsis)
                                    }
                                }
                                if(choosing) TextAction(if(selection.size==workspace.folders.size)"Batal semua" else "Pilih semua",enabled=workspace.folders.isNotEmpty(),tag="selectAll"){selection=if(selection.size==workspace.folders.size) emptySet() else workspace.folders.map{it.id}.toSet()}
                                else if(selectedDoc==null) {
                                    if(route.folder==null) CircleControl("search","Cari folder", onClick={search=true},tag="search")
                                    Spacer(Modifier.size(48.dp))
                                }
                            }
                        }
                    }
                    if(measuring) Row(Modifier.padding(horizontal=16.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(p.selected).padding(8.dp),verticalAlignment=Alignment.CenterVertically){
                        Text("Merekam durasi frame",Modifier.weight(1f),fontSize=13.sp,color=p.text)
                        TextAction("Selesai",tag="finishProbe"){report=services.finishFrameProbe();measuring=false;overlay=Overlay.Probe}
                    }
                    Box(Modifier.weight(1f).fillMaxWidth()){
                        when{
                            loadError!=null->StateView("Koleksi gagal dimuat",loadError!!,"Coba lagi"){attempt++}
                            !loaded->CircularProgressIndicator(Modifier.align(Alignment.Center).size(28.dp),color=p.accent,strokeWidth=2.dp)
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
                                    doc!=null -> SamplePreview(doc)
                                    folder!=null -> Column(Modifier.fillMaxSize().padding(horizontal=16.dp)){
                                        Text("Dokumen Saya › ${folder.name}",color=p.accent,fontSize=13.sp,modifier=Modifier.padding(vertical=9.dp))
                                        if(folder.documents.isEmpty()) StateView("Folder kosong","Folder ini belum berisi dokumen.",null){}
                                        else LazyColumn(verticalArrangement=Arrangement.spacedBy(1.dp),modifier=Modifier.fillMaxSize()){
                                            items(folder.documents,key={it.id}){d->DocumentRow(d){route=Route(folder.id,d.id)}}
                                        }
                                    }
                                    else -> {
                                        val visible=remember(workspace.folders,query){workspace.folders.filter{it.name.contains(query,ignoreCase=true)}.sortedWith(compareBy<Folder>{it.sample}.thenBy{if(it.sample) it.id else -it.id})}
                                        if(visible.isEmpty()) StateView(if(query.isNotBlank())"Folder tidak ditemukan" else "Belum ada folder",if(query.isNotBlank())"Coba nama yang berbeda." else "Buat folder untuk mengatur dokumen.",if(query.isBlank())"Buat folder" else null){openCreate()}
                                        else if(workspace.layout==CollectionLayout.Grid) LazyVerticalGrid(columns=GridCells.Fixed(2),contentPadding=PaddingValues(16.dp,8.dp,16.dp,20.dp),horizontalArrangement=Arrangement.spacedBy(14.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
                                            items(visible,key={it.id}){f->FolderCard(f,choosing,f.id in selection,{if(choosing)select(f.id)else {query="";search=false;route=Route(f.id)}},{select(f.id)},true)}
                                        } else LazyColumn(contentPadding=PaddingValues(16.dp,8.dp,16.dp,20.dp),verticalArrangement=Arrangement.spacedBy(18.dp)){
                                            items(visible,key={it.id}){f->FolderCard(f,choosing,f.id in selection,{if(choosing)select(f.id)else {query="";search=false;route=Route(f.id)}},{select(f.id)},false)}
                                        }
                                    }
                                }
                                }
                            }
                        }
                        if(notice!=null)Surface(Modifier.align(Alignment.TopCenter).padding(12.dp),shape=RoundedCornerShape(14.dp),color=p.panel,shadowElevation=3.dp){Text(notice!!,Modifier.padding(12.dp),color=p.text,fontSize=13.sp)}
                    }
                    if(loaded&&selectedDoc==null) {
                        if(choosing) Row(Modifier.fillMaxWidth().padding(16.dp).clip(RoundedCornerShape(24.dp)).background(p.panel).padding(8.dp),horizontalArrangement=Arrangement.SpaceEvenly){
                            TextAction("Ubah nama",selection.size==1,tag="rename"){openRename(selection.first())}
                            TextAction("Hapus",selection.isNotEmpty(),color=p.danger,tag="delete"){overlay=Overlay.Delete}
                        } else Row(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
                            Column(Modifier.weight(1f)) {
                                Text(if(selectedFolder==null)"${workspace.folders.size} folder" else "${selectedFolder.documents.size} dokumen",fontSize=15.sp,fontWeight=FontWeight.Medium,color=p.accent)
                                Text("Koleksi uji • tersimpan di perangkat",fontSize=11.sp,color=p.muted)
                            }
                            if(floatAdd) Spacer(Modifier.size(54.dp))
                        }
                    }
                }
                // Spatial motion happens in native Compose, with a single bounded overlay.
                if(overlay.isInline()||overlayMotion.currentState.isInline()) {
                    Box(Modifier.matchParentSize().graphicsLayer{alpha=scrimAlpha}.background(Color.Black))
                    Box(Modifier.matchParentSize().clickable(indication=null,interactionSource=remember{MutableInteractionSource()},onClick={close()}).semantics{contentDescription="Tutup menu atau formulir"})
                }
                overlayMotion.AnimatedVisibility(visible={it.isPopover()},modifier=Modifier.align(Alignment.TopEnd).padding(top=64.dp,end=16.dp,start=16.dp),
                    enter=scaleIn(spatialSpring(motion,760f),initialScale=.84f,transformOrigin=TransformOrigin(.91f,0f)),
                    exit=scaleOut(spatialSpring(motion,900f),targetScale=.84f,transformOrigin=TransformOrigin(.91f,0f))){
                    Surface(shape=RoundedCornerShape(22.dp),color=p.panel,shadowElevation=7.dp,modifier=Modifier.widthIn(max=280.dp).fillMaxWidth(.8f).testTag("menu")){
                        Column(Modifier.animateContentSize(spatialSpring(motion,760f),Alignment.TopEnd).padding(6.dp)){
                            if(retainedOverlay==Overlay.Appearance){
                                Text("Tampilan",Modifier.padding(12.dp),fontWeight=FontWeight.SemiBold)
                                ThemeMode.entries.forEach{mode->
                                    MenuRow(when(mode){ThemeMode.System->"Sistem";ThemeMode.Light->"Terang";ThemeMode.Dark->"Gelap"},if(workspace.theme==mode)"check" else "theme",enabled=!busy){change({it.copy(theme=mode)}){overlay=Overlay.None}}
                                }
                            } else {
                            if(route.folder==null){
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
                            OutlinedTextField(input,{input=it;error=null},Modifier.fillMaxWidth().testTag("folderName"),label={Text("Nama folder")},singleLine=true,shape=RoundedCornerShape(14.dp),isError=error!=null,enabled=!busy,colors=OutlinedTextFieldDefaults.colors(focusedBorderColor=p.accent,unfocusedBorderColor=p.line))
                            if(error!=null)Text(error!!,color=p.danger,fontSize=12.sp)
                            PrimaryButton(if(busy)"Menyimpan…" else if(rename)"Simpan" else "Buat folder",enabled=!busy&&input.isNotBlank(),tag="submitFolder"){
                                val old=selection.firstOrNull()
                                change({if(rename&&old!=null)it.renameFolder(old,input) else it.createFolder(input)}){next->
                                    overlay=Overlay.None;choosing=false;selection=emptySet()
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
                if(floatMore) Box(Modifier.align(Alignment.TopEnd).zIndex(if(retainedOverlay.isForm())-.1f else 1f).padding(end=16.dp,top=8.dp)){
                    CircleControl("more",if(overlay.isPopover())"Tutup menu" else "Menu",onClick={if(overlay!=Overlay.None)close()else overlay=Overlay.Menu},tag="more",enabled=!busy)
                }
                if(overlay==Overlay.Delete) Dialog(onDismissRequest={close()}){
                    Surface(shape=RoundedCornerShape(26.dp),color=p.panel){
                        Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                            Text("Hapus ${selection.size} folder?",fontSize=20.sp,fontWeight=FontWeight.SemiBold)
                            Text("Hanya folder dalam aplikasi uji ini yang akan dihapus.",color=p.muted,fontSize=14.sp)
                            if(error!=null)Text(error!!,color=p.danger)
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End){
                                TextAction("Batal",!busy){close()}
                                TextAction(if(busy)"Menghapus…" else "Hapus",!busy,color=p.danger,tag="confirmDelete"){
                                    change({it.removeFolders(selection)}){overlay=Overlay.None;choosing=false;selection=emptySet();route=Route();notice="Folder dihapus."}
                                }
                            }
                        }
                    }
                }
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
    Canvas(Modifier.size(46.dp).clip(RoundedCornerShape(12.dp))) {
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
    val pressedModifier=Modifier.size(if(big)54.dp else 48.dp).graphicsLayer{scaleX=scale;scaleY=scale}.clip(CircleShape).background(if(primary)p.primary else if(pressed)p.secondary else p.panel)
        .then(if(focused)Modifier.border(2.dp,p.accent,CircleShape)else Modifier)
        .clickable(enabled=enabled,role=Role.Button,interactionSource=source,indication=null,onClick=onClick).semantics{contentDescription=label}
    Box(if(tag==null)pressedModifier else pressedModifier.testTag(tag),contentAlignment=Alignment.Center){
        Glyph(kind,if(primary)Color.White else if(enabled)p.text else p.muted,Modifier.size(if(big)26.dp else 22.dp).graphicsLayer{rotationZ=rotation()})
    }
}
@Composable private fun TextAction(text:String,enabled:Boolean=true,color:Color=LocalPalette.current.accent,tag:String?=null,onClick:()->Unit){
    val m=Modifier.heightIn(min=44.dp).clip(RoundedCornerShape(12.dp)).clickable(enabled=enabled,role=Role.Button,onClick=onClick).padding(horizontal=12.dp,vertical=10.dp)
    Box(if(tag==null)m else m.testTag(tag),contentAlignment=Alignment.Center){Text(text,color=if(enabled)color else LocalPalette.current.muted,fontSize=14.sp,fontWeight=FontWeight.SemiBold)}
}
@Composable private fun PrimaryButton(text:String,enabled:Boolean=true,tag:String?=null,onClick:()->Unit){
    val p=LocalPalette.current
    val m=Modifier.fillMaxWidth().heightIn(min=48.dp).clip(RoundedCornerShape(24.dp)).background(if(enabled)p.primary else p.secondary)
      .clickable(enabled=enabled,role=Role.Button,onClick=onClick).padding(12.dp)
    Box(if(tag==null)m else m.testTag(tag),contentAlignment=Alignment.Center){Text(text,color=if(enabled)Color.White else p.muted,fontSize=15.sp,fontWeight=FontWeight.SemiBold)}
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
@Composable private fun StateView(title:String,description:String,action:String?,onAction:()->Unit){
    val p=LocalPalette.current
    Column(Modifier.fillMaxSize().padding(32.dp),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
        Glyph("folder",p.muted,Modifier.size(50.dp));Spacer(Modifier.height(18.dp));Text(title,fontSize=20.sp,fontWeight=FontWeight.SemiBold)
        Text(description,color=p.muted,fontSize=14.sp,modifier=Modifier.padding(vertical=10.dp))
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
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(p.panel).clickable(role=Role.Button,onClick=onClick).padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
        PaperPreview(Modifier.size(54.dp,64.dp))
        Column(Modifier.weight(1f)){Text(d.name,fontSize=16.sp,fontWeight=FontWeight.Medium,maxLines=1,overflow=TextOverflow.Ellipsis);Text("Contoh • ${d.pages} halaman",fontSize=12.sp,color=p.muted)}
        Glyph("next",p.muted,Modifier.size(18.dp))
    }
}
@Composable private fun SamplePreview(d:SampleDocument){
    val p=LocalPalette.current
    var page by remember(d.id){mutableIntStateOf(1)}
    Column(Modifier.fillMaxSize().padding(20.dp),horizontalAlignment=Alignment.CenterHorizontally){
        Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center){PaperPreview(Modifier.fillMaxWidth(.83f).aspectRatio(.72f))}
        Text("Pratinjau sintetis • bukan dokumen pribadi",color=p.muted,fontSize=12.sp)
        if(d.pages>1)Row(verticalAlignment=Alignment.CenterVertically){TextAction("Sebelumnya",page>1){page--};Text("$page / " +d.pages,color=p.muted);TextAction("Berikutnya",page<d.pages){page++}}
    }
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
    Canvas(modifier){
        val w=size.width;val h=size.height;val unit=w/24f;val v=h/24f
        fun line(x1:Float,y1:Float,x2:Float,y2:Float)=drawLine(color,Offset(x1*unit,y1*v),Offset(x2*unit,y2*v),strokeWidth=1.9f*unit,cap=StrokeCap.Round)
        fun path(vararg coordinates:Float){val p=Path();p.moveTo(coordinates[0]*unit,coordinates[1]*v);for(i in 2 until coordinates.size step 2)p.lineTo(coordinates[i]*unit,coordinates[i+1]*v);drawPath(p,color,style=Stroke(1.9f*unit,cap=StrokeCap.Round,join=StrokeJoin.Round))}
        when(kind){
            "plus"->{line(12f,4f,12f,20f);line(4f,12f,20f,12f)}
            "close"->{line(6f,6f,18f,18f);line(18f,6f,6f,18f)}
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
