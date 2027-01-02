package markvacy

import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable enum class ThemeMode { System, Light, Dark }
@Serializable enum class CollectionLayout { List, Grid }
@Serializable data class SampleWatermark(
    val purpose:String="HANYA UNTUK KEPERLUAN INI", val recipient:String="", val uppercase:Boolean=true,
    val font:Int=0, val bold:Boolean=true, val italic:Boolean=false, val underline:Boolean=false,
    val opacity:Float=.32f, val size:Float=13f, val angle:Float=-32f, val density:Int=3, val color:Int=0,
    val date:String="",val customHex:String=""
) {
    fun valid()=purpose.length<=160&&recipient.length<=80&&font in 0..2&&opacity in .1f..1f&&size in 10f..26f&&angle in -60f..0f&&density in 1..5&&color in 0..5&&date.validDate()&&(customHex.isEmpty()||customHex.matches(Regex("#[0-9A-Fa-f]{6}")))&&(color!=5||customHex.isNotEmpty())
}
fun SampleWatermark.text():String {
    if(purpose.isBlank())return ""
    val dateLabel=if(date.isEmpty())"" else {val (y,m,d)=date.split("-"); "${d.toInt()} ${listOf("Jan","Feb","Mar","Apr","Mei","Jun","Jul","Agu","Sep","Okt","Nov","Des")[m.toInt()-1]} $y"}
    return listOf(purpose.trim(),recipient.trim(),dateLabel).filter{it.isNotBlank()}.joinToString(" · ").let{if(uppercase)it.uppercase()else it}
}
fun String.validDate():Boolean {
    if(isEmpty())return true
    val match=Regex("(\\d{4})-(\\d{2})-(\\d{2})").matchEntire(this)?:return false
    val (y,m,d)=match.destructured
    val year=y.toInt();val month=m.toInt();val day=d.toInt()
    val max=when(month){2->if(year%4==0&&(year%100!=0||year%400==0))29 else 28;4,6,9,11->30;in 1..12->31;else->0}
    return year in 1900..2200&&day in 1..max
}
@Serializable data class PageAsset(val key:String,val width:Int,val height:Int) {
    fun valid()=key.matches(Regex("[a-f0-9]{32}"))&&width in 1..12000&&height in 1..12000&&width.toLong()*height<=24_000_000L
}
@Serializable data class SampleDocument(val id: Long, val name: String, val pages: Int,val watermark:SampleWatermark=SampleWatermark(),
    val assets:List<PageAsset> = emptyList(),val sourceAssets:List<PageAsset> = emptyList(),val favorite:Boolean=false,val tag:String="",val created:String="",val deletedFrom:Long?=null,val lockedKey:String?=null,val baked:Boolean=false) {
    val isLocked get()=lockedKey!=null
    val isSample get()=assets.isEmpty()&&!isLocked
    fun valid()=pages in 1..100&&name.isNotBlank()&&name.length<=180&&watermark.valid()&&tag.length<=80&&created.validDate()&&(assets.isEmpty()||assets.size==pages&&assets.all{it.valid()})&&(sourceAssets.isEmpty()||sourceAssets.size==pages&&sourceAssets.all{it.valid()})&&(lockedKey==null||lockedKey.matches(Regex("[a-f0-9]{32}"))&&assets.isEmpty()&&sourceAssets.isEmpty())
}
data class UpdateInfo(val version:String,val versionCode:Long,val url:String,val sha256:String,val size:Long)
enum class ImportKind { File, Photo, Scan, Pdf, ScanPhoto, ScanId, ScanIdPhoto;
    val isScan get()=this in setOf(Scan,ScanPhoto,ScanId,ScanIdPhoto)
    val isId get()=this==ScanId||this==ScanIdPhoto
    val isCamera get()=this==Scan||this==ScanId
    val isPhoto get()=this==Photo||this==ScanPhoto||this==ScanIdPhoto
}
enum class OutputFormat(val label:String,val mime:String,val extension:String) { PNG("PNG","image/png","png"), JPG("JPG","image/jpeg","jpg"), PDF("PDF","application/pdf","pdf"), ZIP("ZIP","application/zip","zip") }
data class ImportedDocument(val name:String,val assets:List<PageAsset>)

@Serializable data class Folder(val id: Long, val name: String, val tone: Int, val documents: List<SampleDocument> = emptyList(), val sample: Boolean = false)
@Serializable data class Workspace(
    val schema: Int = 1,
    val nextId: Long = 1,
    val folders: List<Folder> = emptyList(),
    val theme: ThemeMode = ThemeMode.System,
    val layout: CollectionLayout = CollectionLayout.List,
    val trash:List<SampleDocument> = emptyList(),
    val uiFontSize:Int = 90,
    val uiFontWeight:Int = 100
) {
    fun validated(): Workspace {
        require(schema == 1) { "Format koleksi belum didukung." }
        require(uiFontSize in 85..100 && uiFontWeight in 0..100) { "Pengaturan tipografi tidak valid." }
        val ids = folders.flatMap { listOf(it.id) + it.documents.map(SampleDocument::id) } + trash.map{it.id}
        require(ids.all { it > 0 && it < nextId } && ids.toSet().size == ids.size && nextId > 0) { "Data koleksi tidak valid." }
        require(folders.map { it.name.lowercase() }.distinct().size == folders.size) { "Nama folder duplikat." }
        require(folders.size <= 1000 && folders.all { it.name.isNotBlank() && it.name.length <= 80 && it.tone in 0..2 && it.documents.all { d -> d.valid() && d.deletedFrom==null } }) { "Data koleksi tidak valid." }
        require(trash.all{it.valid()&&it.deletedFrom!=null}&&trash.size<=5000){"Data sampah tidak valid."}
        return this
    }
    fun createFolder(raw: String): Workspace {
        val name = raw.trim()
        require(name.isNotEmpty() && name.length <= 80) { "Masukkan nama folder 1–80 karakter." }
        require(folders.none { it.name.equals(name, ignoreCase = true) }) { "Nama folder sudah digunakan." }
        require(folders.size < 1000 && nextId < Long.MAX_VALUE) { "Batas koleksi tercapai." }
        return copy(nextId = nextId + 1, folders = folders + Folder(nextId, name, (nextId % 3).toInt()))
    }
    fun renameFolder(id: Long, raw: String): Workspace {
        val name = raw.trim()
        require(name.isNotEmpty() && name.length <= 80) { "Masukkan nama folder 1–80 karakter." }
        require(folders.any { it.id == id }) { "Folder tidak ditemukan." }
        require(folders.none { it.id != id && it.name.equals(name, ignoreCase = true) }) { "Nama folder sudah digunakan." }
        return copy(folders = folders.map { if (it.id == id) it.copy(name = name) else it })
    }
    fun updateSampleWatermark(folderId:Long,documentId:Long,value:SampleWatermark):Workspace {
        require(value.valid()) {"Pengaturan watermark tidak valid."}
        require(folders.any{it.id==folderId&&it.documents.any{d->d.id==documentId}}){"Dokumen contoh tidak ditemukan."}
        return copy(folders=folders.map{f->if(f.id==folderId)f.copy(documents=f.documents.map{d->if(d.id==documentId)d.copy(watermark=value)else d})else f})
    }
    fun addDocument(folderId:Long,imported:ImportedDocument,date:String):Workspace {
        require(folders.any{it.id==folderId}){"Pilih folder terlebih dahulu."}
        require(imported.assets.size in 1..100&&imported.assets.all{it.valid()}){"Halaman tidak valid."}
        val doc=SampleDocument(nextId,imported.name.trim().take(180).ifBlank{"Dokumen baru"},imported.assets.size,SampleWatermark(purpose="",date=date),imported.assets,created=date)
        return copy(nextId=nextId+1,folders=folders.map{if(it.id==folderId)it.copy(documents=listOf(doc)+it.documents)else it})
    }
    fun changeDocuments(ids:Set<Long>,transform:(SampleDocument)->SampleDocument):Workspace=copy(folders=folders.map{f->f.copy(documents=f.documents.map{if(it.id in ids)transform(it)else it})})
    fun trashDocuments(folderId:Long,ids:Set<Long>):Workspace {
        val folder=folders.first{it.id==folderId}
        return copy(folders=folders.map{if(it.id==folderId)it.copy(documents=it.documents.filterNot{d->d.id in ids})else it},trash=trash+folder.documents.filter{it.id in ids}.map{it.copy(deletedFrom=folderId)})
    }
    fun restoreDocuments(ids:Set<Long>,folderId:Long):Workspace {
        require(folders.any{it.id==folderId}){"Folder tujuan tidak ditemukan."}
        return copy(folders=folders.map{if(it.id==folderId)it.copy(documents=trash.filter{d->d.id in ids}.map{d->d.copy(deletedFrom=null)}+it.documents)else it},trash=trash.filterNot{it.id in ids})
    }
    fun moveDocuments(ids:Set<Long>,folderId:Long,copyFiles:Boolean):Workspace {
        require(folders.any{it.id==folderId}){"Folder tujuan tidak ditemukan."}
        val docs=folders.flatMap{it.documents}.filter{it.id in ids}
        require(docs.isNotEmpty()){"Pilih dokumen."}
        var next=nextId
        val added=if(copyFiles)docs.map{it.copy(id=next++)}else docs
        return copy(nextId=next,folders=folders.map{f->val rest=if(copyFiles)f.documents else f.documents.filterNot{it.id in ids};f.copy(documents=if(f.id==folderId)added+rest else rest)})
    }
    fun mergeDocuments(folderId:Long,ids:Set<Long>,date:String):Workspace {
        val folder=folders.first{it.id==folderId}
        val docs=folder.documents.filter{it.id in ids}
        require(docs.size>=2&&docs.none{it.isLocked}&&docs.map{it.isSample}.distinct().size==1){"Pilih minimal dua dokumen sejenis."}
        val count=docs.sumOf{it.pages};require(count<=100){"Maksimal 100 halaman."}
        val new=SampleDocument(nextId,"Dokumen gabungan",count,SampleWatermark(purpose="",date=date),docs.flatMap{it.assets},created=date)
        return copy(nextId=nextId+1,folders=folders.map{if(it.id==folderId)it.copy(documents=listOf(new)+it.documents)else it})
    }
    fun restoreBackup(folderName:String,docs:List<SampleDocument>):Workspace {
        require(docs.isNotEmpty()&&docs.size<=100&&docs.all{it.valid()}){"Cadangan tidak valid."}
        val created=createFolder(folderName)
        val folder=created.folders.last()
        var id=created.nextId
        val restored=docs.map{it.copy(id=id++,deletedFrom=null)}
        return created.copy(nextId=id,folders=created.folders.dropLast(1)+folder.copy(documents=restored))
    }
    fun reorderPages(folderId:Long,id:Long,order:List<Int>):Workspace {
        val doc=folders.first{it.id==folderId}.documents.first{it.id==id}
        require(!doc.isLocked&&order.isNotEmpty()&&order.distinct().size==order.size&&order.all{it in 0 until doc.pages}){"Urutan halaman tidak valid."}
        return changeDocuments(setOf(id)){it.copy(pages=order.size,assets=if(it.isSample)emptyList()else order.map{n->it.assets[n]},sourceAssets=if(it.sourceAssets.isEmpty())emptyList()else order.map{n->it.sourceAssets[n]})}
    }
    fun replacePage(folderId:Long,id:Long,page:Int,asset:PageAsset):Workspace {
        val doc=folders.first{it.id==folderId}.documents.first{it.id==id}
        require(!doc.isSample&&page in doc.assets.indices&&asset.valid())
        return changeDocuments(setOf(id)){it.copy(assets=it.assets.mapIndexed{i,a->if(i==page)asset else a})}
    }
    fun removeFolders(ids: Set<Long>): Workspace = copy(folders = folders.filterNot { it.id in ids },trash=trash+folders.filter{it.id in ids}.flatMap{f->f.documents.map{it.copy(deletedFrom=f.id)}})
    fun addSamples(): Workspace {
        if (folders.any(Folder::sample)) return this
        require(nextId <= Long.MAX_VALUE - 8 && folders.size <= 997)
        val a = nextId
        return copy(nextId = a + 7, folders = folders + listOf(
            Folder(a, sampleName("Contoh identitas"), 0, listOf(SampleDocument(a+1,"Contoh kartu",1), SampleDocument(a+2,"Contoh surat",2), SampleDocument(a+3,"Contoh formulir",1)), true),
            Folder(a+4, sampleName("Contoh pekerjaan"), 1, listOf(SampleDocument(a+5,"Contoh CV",2)), true),
            Folder(a+6, sampleName("Contoh kosong"), 2, sample = true)
        ))
    }
    private fun sampleName(base: String): String {
        var name = base
        var i = 2
        while (folders.any { it.name.equals(name, ignoreCase = true) }) { name = base + " (" + i++ + ")" }
        return name
    }
}
private val workspaceJson = Json { ignoreUnknownKeys = false; encodeDefaults = true }
object WorkspaceCodec {
    fun encode(value: Workspace): String = workspaceJson.encodeToString(Workspace.serializer(), value.validated())
    fun decode(value: String): Workspace {
        require(value.length <= 1_000_000) { "Koleksi terlalu besar." }
        return workspaceJson.decodeFromString(Workspace.serializer(), value).validated()
    }
}
interface WorkspaceStore {
    /** null means first run, not a read error. */
    suspend fun read(): String?
    /** Must atomically replace the prior snapshot, or throw without reporting success. */
    suspend fun write(value: String)
}
data class PermanentLocation(val label:String,val existing:Boolean,val requiresPassword:Boolean=true)
interface PermanentWorkspaceStore : WorkspaceStore {
    suspend fun knownLocation():PermanentLocation?
    suspend fun chooseLocation():PermanentLocation?
    val passwordProtected:Boolean
    val remembersDevice:Boolean
    suspend fun autoUnlockLocation(progress:(String)->Unit):Boolean
    suspend fun unlockLocation(password:String?,rememberDevice:Boolean,progress:(String)->Unit)
    suspend fun forgetRememberedDevice()
}
interface PlatformServices {
    val motionEnabled: Boolean
    val systemFontWeightAdjustment:Int get()=0
    val frameProbeAvailable: Boolean
    fun setAppearance(dark: Boolean) {}
    fun startFrameProbe()
    fun finishFrameProbe(): String
    fun copyText(text: String)
    val supportsUpdates:Boolean get()=false
    fun installedVersion():String=""
    /** Emits on launch and foreground entry; platforms can throttle network checks. */
    val updateForegroundEvents:Flow<Long> get()=flowOf(0L)
    suspend fun checkAutomaticUpdate():UpdateInfo?=checkUpdate()
    suspend fun checkUpdate():UpdateInfo?=null
    suspend fun downloadUpdate(info:UpdateInfo,onProgress:(String)->Unit):Boolean=false
    val supportsFiles:Boolean get()=false
    fun today():String=""
    suspend fun importDocument(kind:ImportKind,onProgress:(String)->Unit):ImportedDocument?=null
    suspend fun loadPage(asset:PageAsset,thumbnail:Boolean=false):ImageBitmap?=null
    suspend fun exportDocument(doc:SampleDocument,recipe:SampleWatermark,format:OutputFormat,page:Int,onProgress:(String)->Unit):Boolean=false
    suspend fun shareDocuments(docs:List<SampleDocument>,onProgress:(String)->Unit):Boolean=false
    suspend fun cropPage(asset:PageAsset,left:Float,top:Float,right:Float,bottom:Float):PageAsset?=null
    suspend fun perspectivePage(asset:PageAsset,corners:FloatArray,filter:Int):PageAsset?=null
    suspend fun detectPage(asset:PageAsset):FloatArray=floatArrayOf(.02f,.02f,.98f,.02f,.98f,.98f,.02f,.98f)
    suspend fun cleanupUnreferenced(workspace:Workspace){}
    suspend fun compressPdf(doc:SampleDocument,target:Int,onProgress:(String)->Unit):Boolean=false
    val supportsOcr:Boolean get()=false
    suspend fun recognizeText(doc:SampleDocument,onProgress:(String)->Unit):String=""
    val supportsVault:Boolean get()=false
    suspend fun backupDocuments(docs:List<SampleDocument>,password:String,onProgress:(String)->Unit):Boolean=false
    suspend fun restoreDocuments(password:String,onProgress:(String)->Unit):List<SampleDocument>?=null
    suspend fun lockDocuments(docs:List<SampleDocument>,password:String,onProgress:(String)->Unit):List<SampleDocument> = emptyList()
    suspend fun unlockDocument(doc:SampleDocument,password:String,onProgress:(String)->Unit):SampleDocument?=null
}

