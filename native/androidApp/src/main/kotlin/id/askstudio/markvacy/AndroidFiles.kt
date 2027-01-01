package id.askstudio.markvacy

import android.app.Activity
import android.content.Intent
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.util.LruCache
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import markvacy.*
import java.io.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.*

/** Private immutable raster pages; platform pickers grant access only to user-selected files. */
internal class AndroidFiles(private val activity: MainActivity) {
    private val root=File(activity.filesDir,"markvacy-pages").apply{mkdirs()}
    private val exports=File(activity.cacheDir,"exports").apply{mkdirs();listFiles()?.filter{System.currentTimeMillis()-it.lastModified()>86_400_000L}?.forEach{it.delete()}}
    private val vault=File(activity.filesDir,"markvacy-vault").apply{mkdirs()}
    private val capture=File(activity.cacheDir,"capture").apply{mkdirs()}
    private val cr=activity.contentResolver
    // Only immutable local previews; no disk cache and no full-resolution export bitmaps.
    private val previewGuard=Any()
    private var cacheGeneration=0L
    private val previewCache=object:LruCache<String,Bitmap>(16*1024*1024){
        override fun sizeOf(key:String,value:Bitmap)=value.allocationByteCount
    }
    fun clearPreviews(){synchronized(previewGuard){cacheGeneration++;previewCache.evictAll()}}
    private fun evictAssets(assetKeys:Set<String>){
        synchronized(previewGuard){
            cacheGeneration++
            assetKeys.forEach{key->previewCache.remove("$key:thumb");previewCache.remove("$key:page")}
        }
    }
    private var picked:CompletableDeferred<List<Uri>>?=null
    private var created:CompletableDeferred<Uri?>?=null
    private var camera:CompletableDeferred<Boolean>?=null
    private val files=activity.registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()){picked?.complete(it)}
    private val photos=activity.registerForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(20)){picked?.complete(it)}
    private val take=activity.registerForActivityResult(ActivityResultContracts.TakePicture()){camera?.complete(it)}
    private val save=activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()){created?.complete(if(it.resultCode==Activity.RESULT_OK)it.data?.data else null)}
    fun date():String=SimpleDateFormat("yyyy-MM-dd",Locale.US).format(Date())
    private fun file(a:PageAsset):File { require(a.valid());return File(root,a.key+".png") }
    private fun key()=UUID.randomUUID().toString().replace("-","")
    private fun writePage(bitmap:Bitmap):PageAsset {
        val id=key();val dest=File(root,"$id.png");val tmp=File(root,"$id.tmp")
        try{FileOutputStream(tmp).use{out->check(bitmap.compress(Bitmap.CompressFormat.PNG,100,out));out.fd.sync()}
            check(tmp.renameTo(dest)){"Halaman gagal disimpan."}
            return PageAsset(id,bitmap.width,bitmap.height)
        }finally{tmp.delete()}
    }
    private fun name(uri:Uri):String=runCatching{cr.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use{if(it.moveToFirst())it.getString(0)else null}}.getOrNull()?.substringBeforeLast('.')?.take(180).orEmpty().ifBlank{"Dokumen"}
    private fun boundedCopy(uri:Uri,dest:File,maximum:Long):Long {
        var total=0L
        val input=cr.openInputStream(uri)?:error("File tidak dapat dibuka.")
        input.use{src->FileOutputStream(dest).use{out->val buffer=ByteArray(64*1024);while(true){val n=src.read(buffer);if(n<0)break;total+=n;require(total<=maximum){"Ukuran file melebihi batas."};out.write(buffer,0,n)}}}
        return total
    }
    private fun scaled(w:Int,h:Int,limit:Int=4096,pixels:Double=12_000_000.0):Pair<Int,Int>{
        require(w>0&&h>0){"Gambar rusak."}
        val factor=min(1.0,min(limit.toDouble()/max(w,h),sqrt(pixels/(w.toDouble()*h))))
        return max(1,(w*factor).roundToInt()) to max(1,(h*factor).roundToInt())
    }
    private fun decode(input:File,limit:Int=4096):Bitmap{
        if(Build.VERSION.SDK_INT>=28) return ImageDecoder.decodeBitmap(ImageDecoder.createSource(input)){decoder,info,_->
            val (w,h)=scaled(info.size.width,info.size.height,limit);decoder.setTargetSize(w,h);decoder.allocator=ImageDecoder.ALLOCATOR_SOFTWARE
        }
        val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true};BitmapFactory.decodeFile(input.path,bounds)
        val (w,h)=scaled(bounds.outWidth,bounds.outHeight,limit);var sample=1
        while(bounds.outWidth/sample>max(w,1)*2||bounds.outHeight/sample>max(h,1)*2)sample*=2
        val original=BitmapFactory.decodeFile(input.path,BitmapFactory.Options().apply{inSampleSize=sample;inPreferredConfig=Bitmap.Config.ARGB_8888})?:error("Gambar rusak.")
        if(original.width==w&&original.height==h)return original
        return Bitmap.createScaledBitmap(original,w,h,true).also{if(it!==original)original.recycle()}
    }
    suspend fun import(kind:ImportKind,progress:(String)->Unit):ImportedDocument? {
        val cameraFiles=mutableListOf<File>()
        val uris:List<Uri>
        try {
            if(kind.isCamera){
                val capturedUris=mutableListOf<Uri>()
                repeat(if(kind.isId)2 else 1){index->
                    if(kind.isId)progress(if(index==0)"Ambil sisi depan…" else "Ambil sisi belakang…")
                    val temp=File(capture,key()+".jpg");cameraFiles+=temp
                    val uri=FileProvider.getUriForFile(activity,activity.packageName+".files",temp)
                    val result=CompletableDeferred<Boolean>();camera=result
                    try{take.launch(uri);if(!result.await())return null;capturedUris+=uri}finally{camera=null}
                }
                uris=capturedUris
            } else {
                val result=CompletableDeferred<List<Uri>>();picked=result
                try{if(kind.isPhoto)photos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    else files.launch(if(kind==ImportKind.Pdf)arrayOf("application/pdf")else arrayOf("image/jpeg","image/png","image/webp","application/pdf"))
                    uris=result.await()
                }finally{picked=null}
            }
            if(uris.isEmpty())return null
            require(uris.size<=20){"Pilih maksimal 20 file."}
            require(!kind.isId||uris.size==2){"Pilih tepat dua foto: sisi depan dan belakang."}
        val made=mutableListOf<PageAsset>()
        try {
            withContext(Dispatchers.IO){
                var bytes=0L
                uris.forEachIndexed{idx,uri->
                    progress("Memuat file ${idx+1} dari ${uris.size}…")
                    val input=File(capture,key()+".input")
                    try{
                        bytes+=boundedCopy(uri,input,min(25_000_000L,100_000_000L-bytes))
                        val pdf=input.inputStream().use{src->val bytes=ByteArray(5);src.read(bytes)==5&&bytes.contentEquals("%PDF-".toByteArray())}
                        if(pdf){
                            PdfRenderer(ParcelFileDescriptor.open(input,ParcelFileDescriptor.MODE_READ_ONLY)).use{renderer->
                                require(renderer.pageCount in 1..20&&made.size+renderer.pageCount<=100){"PDF maksimal 20 halaman per file."}
                                for(i in 0 until renderer.pageCount){progress("Membuka halaman ${i+1} dari ${renderer.pageCount}…");renderer.openPage(i).use{page->
                                    val (w,h)=scaled(page.width*2,page.height*2,3000)
                                    val bitmap=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)
                                    try{bitmap.eraseColor(Color.WHITE);val matrix=Matrix().apply{setScale(w.toFloat()/page.width,h.toFloat()/page.height)};page.render(bitmap,null,matrix,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);made+=writePage(bitmap)}finally{bitmap.recycle()}
                                }}
                            }
                        } else {
                            require(made.size<100)
                            val bitmap=decode(input);try{made+=writePage(bitmap)}finally{bitmap.recycle()}
                        }
                    }finally{input.delete()}
                }
            }
            return ImportedDocument(if(kind.isId)"Kartu ID "+date() else if(kind.isScan)"Scan "+date() else if(uris.size==1)name(uris[0])else "Dokumen "+date(),made)
        }catch(e:Throwable){withContext(Dispatchers.IO){made.forEach{file(it).delete()}};throw e}
        }finally{cameraFiles.forEach{it.delete()}}
    }
    suspend fun load(a:PageAsset,thumbnail:Boolean):ImageBitmap?=withContext(Dispatchers.IO){
        val f=file(a);if(!f.isFile)return@withContext null
        val key=a.key+if(thumbnail)":thumb" else ":page"
        val generation=synchronized(previewGuard){
            previewCache.get(key)?.let{return@withContext it.asImageBitmap()}
            cacheGeneration
        }
        val bitmap=decode(f,if(thumbnail)160 else 1600)
        synchronized(previewGuard){
            if(generation==cacheGeneration&&f.isFile)previewCache.put(key,bitmap)
        }
        bitmap.asImageBitmap()
    }
    suspend fun crop(a:PageAsset,l:Float,t:Float,r:Float,b:Float):PageAsset=withContext(Dispatchers.IO){
        require(l in 0f..1f&&t in 0f..1f&&r in 0f..1f&&b in 0f..1f&&r-l>=.05f&&b-t>=.05f)
        val source=decode(file(a));try{
            val x=(l*source.width).toInt().coerceIn(0,source.width-1);val y=(t*source.height).toInt().coerceIn(0,source.height-1)
            val w=((r-l)*source.width).roundToInt().coerceIn(1,source.width-x);val h=((b-t)*source.height).roundToInt().coerceIn(1,source.height-y)
            val result=Bitmap.createBitmap(source,x,y,w,h);try{writePage(result)}finally{if(result!==source)result.recycle()}
        }finally{source.recycle()}
    }
    suspend fun detect(a:PageAsset):FloatArray=withContext(Dispatchers.IO){
        val fallback=floatArrayOf(.025f,.025f,.975f,.025f,.975f,.975f,.025f,.975f)
        val bm=decode(file(a),360)
        try{
            // Conservative luminance separation for white paper against a darker background.
            fun lum(x:Int,y:Int):Int{val c=bm.getPixel(x.coerceIn(0,bm.width-1),y.coerceIn(0,bm.height-1));return (Color.red(c)*77+Color.green(c)*150+Color.blue(c)*29)/256}
            val center=lum(bm.width/2,bm.height/2);val edge=listOf(lum(2,2),lum(bm.width-3,2),lum(bm.width-3,bm.height-3),lum(2,bm.height-3)).average()
            if(center-edge<35)return@withContext fallback
            val threshold=(center+edge)/2
            var l=bm.width;var t=bm.height;var r=0;var b=0;var count=0
            for(y in 1 until bm.height-1 step 2)for(x in 1 until bm.width-1 step 2)if(lum(x,y)>threshold){l=min(l,x);r=max(r,x);t=min(t,y);b=max(b,y);count++}
            if(r-l<bm.width*.35||b-t<bm.height*.35||count<bm.width*bm.height*.05)return@withContext fallback
            floatArrayOf(l.toFloat()/bm.width,t.toFloat()/bm.height,r.toFloat()/bm.width,t.toFloat()/bm.height,r.toFloat()/bm.width,b.toFloat()/bm.height,l.toFloat()/bm.width,b.toFloat()/bm.height)
        }finally{bm.recycle()}
    }
    suspend fun perspective(a:PageAsset,corners:FloatArray,filter:Int):PageAsset=withContext(Dispatchers.IO){
        require(corners.size==8&&corners.all{it in 0f..1f}&&filter in 0..3)
        fun cross(i:Int):Float{val j=(i+1)%4;val k=(i+2)%4;return (corners[j*2]-corners[i*2])*(corners[k*2+1]-corners[j*2+1])-(corners[j*2+1]-corners[i*2+1])*(corners[k*2]-corners[j*2])}
        require((0..3).all{cross(it)>.002f}){"Susunan sudut tidak valid."}
        val source=decode(file(a))
        try{
            val points=FloatArray(8){i->corners[i]*if(i%2==0)source.width else source.height}
            fun length(i:Int,j:Int)=hypot(points[i*2]-points[j*2],points[i*2+1]-points[j*2+1])
            val (w,h)=scaled(max(length(0,1),length(2,3)).roundToInt(),max(length(0,3),length(1,2)).roundToInt())
            val matrix=Matrix();check(matrix.setPolyToPoly(points,0,floatArrayOf(0f,0f,w.toFloat(),0f,w.toFloat(),h.toFloat(),0f,h.toFloat()),0,4)){"Koreksi perspektif gagal."}
            val result=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)
            try{
                val canvas=Canvas(result);canvas.drawColor(Color.WHITE)
                val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                if(filter==1)paint.colorFilter=ColorMatrixColorFilter(ColorMatrix(floatArrayOf(1.2f,0f,0f,0f,-18f,0f,1.2f,0f,0f,-18f,0f,0f,1.2f,0f,-18f,0f,0f,0f,1f,0f)))
                if(filter==2)paint.colorFilter=ColorMatrixColorFilter(ColorMatrix().apply{setSaturation(0f)})
                if(filter==3)paint.colorFilter=ColorMatrixColorFilter(ColorMatrix(floatArrayOf(.299f*5,.587f*5,.114f*5,0f,-510f,.299f*5,.587f*5,.114f*5,0f,-510f,.299f*5,.587f*5,.114f*5,0f,-510f,0f,0f,0f,1f,0f)))
                canvas.drawBitmap(source,matrix,paint);writePage(result)
            }finally{result.recycle()}
        }finally{source.recycle()}
    }
    private fun render(doc:SampleDocument,recipe:SampleWatermark,page:Int,limit:Int=4096):Bitmap{
        require(!doc.isLocked){"Buka kunci dokumen terlebih dahulu."}
        val bitmap=if(doc.isSample)Bitmap.createBitmap(900,1250,Bitmap.Config.ARGB_8888).apply{
            eraseColor(Color.WHITE);val c=Canvas(this);val p=Paint(Paint.ANTI_ALIAS_FLAG);p.color=Color.rgb(213,229,216);c.drawRect(45f,80f,680f,155f,p)
            p.color=Color.rgb(216,224,219);repeat(8){c.drawRoundRect(45f,230f+it*76,850f,249f+it*76,6f,6f,p)}
            p.color=Color.rgb(23,111,88);p.textSize=36f;c.drawText("CONTOH · ${page+1}",50f,1190f,p)
        }else decode(file(doc.assets[page]),limit)
        val output=if(bitmap.isMutable)bitmap else bitmap.copy(Bitmap.Config.ARGB_8888,true).also{bitmap.recycle()}
        val label=recipe.text()
        if(label.isNotBlank()){
            val c=Canvas(output);val p=Paint(Paint.ANTI_ALIAS_FLAG)
            val codes=listOf("#B52C34","#242729","#FFFFFF","#176F58","#22599B")
            p.color=Color.parseColor(if(recipe.color==5)recipe.customHex else codes[recipe.color]);p.alpha=(recipe.opacity*255).roundToInt()
            val style=(if(recipe.bold)Typeface.BOLD else Typeface.NORMAL) or (if(recipe.italic)Typeface.ITALIC else Typeface.NORMAL)
            p.typeface=Typeface.create(when(recipe.font){1->"serif";2->"monospace";else->"sans-serif"},style)
            p.isUnderlineText=recipe.underline;p.textSize=min(output.width,output.height)*recipe.size/400f
            val w=output.width.toFloat();val h=output.height.toFloat();val diag=hypot(w,h)
            val step=max(p.measureText(label)+p.textSize*1.6f,w*.45f);val gap=diag/(recipe.density+4)
            c.save();c.rotate(recipe.angle,w/2,h/2)
            var y=h/2-diag/2;var row=0
            while(y<h/2+diag/2){var x=w/2-diag/2-(if(row%2==0)0f else step/2);while(x<w/2+diag/2){c.drawText(label,x,y,p);x+=step};y+=gap;row++}
            c.restore()
        }
        return output
    }
    private fun outputFile(doc:SampleDocument,recipe:SampleWatermark,format:OutputFormat,page:Int,progress:(String)->Unit,limit:Int=4096):File{
        val f=File(exports,key()+"."+format.extension)
        try{
            when(format){
                OutputFormat.PNG,OutputFormat.JPG->{val bm=render(doc,recipe,page,limit);try{FileOutputStream(f).use{check(bm.compress(if(format==OutputFormat.PNG)Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG,92,it))}}finally{bm.recycle()}}
                OutputFormat.PDF->{val pdf=PdfDocument();try{for(i in 0 until doc.pages){progress("Menyiapkan halaman ${i+1} dari ${doc.pages}…");val bm=render(doc,recipe,i,limit);try{val pg=pdf.startPage(PdfDocument.PageInfo.Builder(bm.width,bm.height,i+1).create());pg.canvas.drawBitmap(bm,0f,0f,null);pdf.finishPage(pg)}finally{bm.recycle()}};FileOutputStream(f).use{pdf.writeTo(it)}}finally{pdf.close()}}
                OutputFormat.ZIP->{ZipOutputStream(BufferedOutputStream(FileOutputStream(f))).use{zip->for(i in 0 until doc.pages){progress("Menyiapkan halaman ${i+1} dari ${doc.pages}…");zip.putNextEntry(ZipEntry("halaman-${i+1}.png"));val bm=render(doc,recipe,i,limit);try{check(bm.compress(Bitmap.CompressFormat.PNG,100,zip))}finally{bm.recycle()};zip.closeEntry()}}}
            }
            require(f.length()>0){"Ekspor kosong."}
            return f
        }catch(e:Throwable){f.delete();throw e}
    }
    private suspend fun saveFile(f:File,name:String,mime:String):Boolean{
        val result=CompletableDeferred<Uri?>();created=result
        val uri=try{save.launch(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(mime).putExtra(Intent.EXTRA_TITLE,name));result.await()}finally{created=null}
        if(uri==null)return false
        withContext(Dispatchers.IO){(cr.openOutputStream(uri,"w")?:error("Lokasi tujuan tidak dapat ditulis.")).use{out->FileInputStream(f).use{it.copyTo(out)}}}
        return true
    }
    suspend fun export(doc:SampleDocument,recipe:SampleWatermark,format:OutputFormat,page:Int,progress:(String)->Unit):Boolean{
        val f=withContext(Dispatchers.IO){outputFile(doc,recipe,format,page,progress)}
        try{return saveFile(f,doc.name.replace(Regex("[^a-zA-Z0-9 _.-]"),"_").take(100)+"."+format.extension,format.mime)}finally{f.delete()}
    }
    suspend fun share(docs:List<SampleDocument>,progress:(String)->Unit):Boolean{
        require(docs.isNotEmpty())
        val all=withContext(Dispatchers.IO){val made=mutableListOf<File>();try{docs.forEach{made+=outputFile(it,it.watermark,OutputFormat.PDF,0,progress)};made}catch(e:Throwable){made.forEach{it.delete()};throw e}}
        val uris=ArrayList(all.map{FileProvider.getUriForFile(activity,activity.packageName+".files",it)})
        val intent=Intent(if(uris.size==1)Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE).setType("application/pdf").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        if(uris.size==1)intent.putExtra(Intent.EXTRA_STREAM,uris[0])else intent.putParcelableArrayListExtra(Intent.EXTRA_STREAM,uris)
        activity.startActivity(Intent.createChooser(intent,"Bagikan PDF"));return true
    }
    suspend fun ocr(doc:SampleDocument,progress:(String)->Unit):String{
        require(!doc.isLocked)
        val client=TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try{
            val results=mutableListOf<String>()
            for(i in 0 until doc.pages){
                progress("Mengenali halaman ${i+1} dari ${doc.pages}…")
                val bm=withContext(Dispatchers.IO){render(doc,SampleWatermark(purpose=""),i,2400)}
                try {
                    val result=CompletableDeferred<String>()
                    client.process(InputImage.fromBitmap(bm,0)).addOnSuccessListener{result.complete(it.text)}.addOnFailureListener{result.completeExceptionally(it)}
                    results+="Halaman ${i+1}\n"+result.await()
                }finally{bm.recycle()}
            }
            return results.joinToString("\n\n")
        }finally{client.close()}
    }
    suspend fun compress(doc:SampleDocument,target:Int,progress:(String)->Unit):Boolean{
        require(!doc.isLocked);require(target in listOf(200_000,500_000,1_000_000))
        var chosen:File?=null
        try{
            withContext(Dispatchers.IO){
                for(limit in listOf(1800,1400,1000,760,560,400,280)){
                    progress("Menyiapkan PDF ${limit}px…")
                    val f=outputFile(doc,doc.watermark,OutputFormat.PDF,0,progress,limit)
                    if(f.length()<=target){chosen=f;break};f.delete()
                }
            }
            val result=chosen?:error("Target ukuran tidak tercapai. Pilih ukuran lebih besar.")
            return saveFile(result,doc.name.take(80)+"-kompres.pdf","application/pdf")
        }finally{chosen?.delete()}
    }
    private val maxBackup=50*1024*1024
    private fun vaultFile(id:String):File{require(id.matches(Regex("[a-f0-9]{32}")));return File(vault,"$id.vault")}
    private fun pack(docs:List<SampleDocument>):ByteArray{
        require(docs.isNotEmpty()&&docs.size<=100)
        val normalized=docs.mapIndexed{i,d->d.copy(id=(i+2).toLong(),deletedFrom=null)}
        val snapshot=Workspace(nextId=(docs.size+2).toLong(),folders=listOf(Folder(1,"Cadangan",0,normalized))).validated()
        val manifest=WorkspaceCodec.encode(snapshot).toByteArray(Charsets.UTF_8)
        val refs=normalized.flatMap{it.assets+it.sourceAssets}.distinctBy{it.key}
        val locks=normalized.mapNotNull{it.lockedKey}.distinct()
        val files=refs.map{file(it)}+locks.map{vaultFile(it)}
        require(files.all{it.isFile}){"Halaman cadangan tidak lengkap."}
        require(files.sumOf{it.length()}+manifest.size+4L*files.size+4<=maxBackup){"Cadangan maksimal 50 MB."}
        val buffer=ByteArrayOutputStream();DataOutputStream(buffer).use{out->out.writeInt(manifest.size);out.write(manifest);for(f in files){out.writeInt(f.length().toInt());f.inputStream().use{it.copyTo(out)}}}
        return buffer.toByteArray()
    }
    private fun unpackNative(plain:ByteArray):List<SampleDocument>{
        val staged=mutableListOf<File>()
        try{
            val src=DataInputStream(ByteArrayInputStream(plain))
            val length=src.readInt();require(length in 2..1_000_000&&length<=src.available()){"Cadangan rusak."}
            val meta=ByteArray(length);src.readFully(meta)
            val docs=WorkspaceCodec.decode(meta.toString(Charsets.UTF_8)).folders.flatMap{it.documents}
            require(docs.isNotEmpty()&&docs.size<=100)
            val refs=docs.flatMap{it.assets+it.sourceAssets}.distinctBy{it.key}
            val assets=mutableMapOf<String,PageAsset>()
            val locked=mutableMapOf<String,String>()
            fun readChunk():ByteArray{val n=src.readInt();require(n>0&&n<=src.available());return ByteArray(n).also{src.readFully(it)}}
            for(a in refs){
                val bytes=readChunk()
                try{
                    val options=BitmapFactory.Options().apply{inJustDecodeBounds=true};BitmapFactory.decodeByteArray(bytes,0,bytes.size,options)
                    require(options.outWidth==a.width&&options.outHeight==a.height&&options.outMimeType=="image/png"){"Halaman cadangan tidak valid."}
                    val id=key();val target=File(root,"$id.png");staged+=target;FileOutputStream(target).use{it.write(bytes);it.fd.sync()};assets[a.key]=a.copy(key=id)
                }finally{bytes.fill(0)}
            }
            for(old in docs.mapNotNull{it.lockedKey}.distinct()){
                val bytes=readChunk();try{require(bytes.size>52&&bytes.copyOfRange(0,8).contentEquals(NativeCrypto.magic));val id=key();val target=vaultFile(id);staged+=target;FileOutputStream(target).use{it.write(bytes);it.fd.sync()};locked[old]=id}finally{bytes.fill(0)}
            }
            require(src.available()==0){"Cadangan rusak."}
            return docs.map{d->d.copy(assets=d.assets.map{assets.getValue(it.key)},sourceAssets=d.sourceAssets.map{assets.getValue(it.key)},lockedKey=d.lockedKey?.let{locked.getValue(it)},deletedFrom=null)}
        }catch(e:Throwable){staged.forEach{it.delete()};throw e}
    }
    private fun unpackLegacy(plain:ByteArray):List<SampleDocument>{
        val staged=mutableListOf<PageAsset>()
        try{
            val src=DataInputStream(ByteArrayInputStream(plain));val length=src.readInt();require(length in 2..1_000_000&&length<=src.available())
            val metadata=ByteArray(length);src.readFully(metadata)
            val entries=org.json.JSONArray(metadata.toString(Charsets.UTF_8))
            require(entries.length() in 1..100)
            // Reject locked legacy payloads before writing anything; user can unlock in the old app first.
            for(i in 0 until entries.length())require(!entries.getJSONObject(i).has("lock")){"Cadangan lama berisi dokumen terkunci. Buka kunci di aplikasi lama lalu buat cadangan ulang."}
            fun pages(arr:org.json.JSONArray):List<PageAsset>{
                require(arr.length()<=100)
                return (0 until arr.length()).map{i->val spec=arr.getJSONArray(i);val n=spec.getInt(0);require(n>0&&n<=src.available());require(spec.getString(1) in listOf("image/jpeg","image/png","image/webp"))
                    val raw=ByteArray(n);src.readFully(raw)
                    val tmp=File(capture,key()+".legacy");try{tmp.writeBytes(raw);val bm=decode(tmp);try{writePage(bm).also{staged+=it}}finally{bm.recycle()}}finally{raw.fill(0);tmp.delete()}
                }
            }
            val result=(0 until entries.length()).map{i->
                val m=entries.getJSONObject(i);val rendered=pages(m.getJSONArray("pages"));val originals=pages(m.optJSONArray("source")?:org.json.JSONArray())
                require(rendered.size==m.getInt("pageCount")&&rendered.isNotEmpty()&&(originals.isEmpty()||originals.size==rendered.size))
                SampleDocument((i+2).toLong(),m.getString("name").take(180),rendered.size,SampleWatermark(purpose=""),rendered,originals,m.optBoolean("favorite"),m.optString("tag").take(80),created=date(),baked=m.optBoolean("baked"))
            }
            require(src.available()==0&&result.all{it.valid()})
            return result
        }catch(e:Throwable){staged.forEach{file(it).delete()};throw e}
    }
    suspend fun backup(docs:List<SampleDocument>,password:String,progress:(String)->Unit):Boolean{
        val f=withContext(Dispatchers.IO){progress("Menyiapkan cadangan…");val plain=pack(docs);try{progress("Mengenkripsi cadangan…");val bytes=NativeCrypto.seal(plain,password);val out=File(exports,key()+".markvacy");out.writeBytes(bytes);out}finally{plain.fill(0)}}
        try{return saveFile(f,"Markvacy-"+date()+".markvacy","application/octet-stream")}finally{f.delete()}
    }
    suspend fun restore(password:String,progress:(String)->Unit):List<SampleDocument>?{
        val deferred=CompletableDeferred<List<Uri>>();picked=deferred
        val uri=try{files.launch(arrayOf("application/octet-stream","application/zip","*/*"));deferred.await().singleOrNull()}finally{picked=null}?:return null
        return withContext(Dispatchers.IO){
            val tmp=File(capture,key()+".backup")
            try{progress("Membaca cadangan…");boundedCopy(uri,tmp,(52*1024*1024).toLong());val bytes=tmp.readBytes()
                progress("Memeriksa kata sandi…");val (legacy,plain)=NativeCrypto.open(bytes,password)
                try{progress("Memulihkan halaman…");if(legacy)unpackLegacy(plain)else unpackNative(plain)}finally{plain.fill(0)}
            }finally{tmp.delete()}
        }
    }
    suspend fun lock(docs:List<SampleDocument>,password:String,progress:(String)->Unit):List<SampleDocument> = withContext(Dispatchers.IO){
        require(docs.isNotEmpty()&&docs.none{it.isLocked})
        evictAssets(docs.flatMap{it.assets+it.sourceAssets}.map{it.key}.toSet())
        val made=mutableListOf<File>()
        try{docs.mapIndexed{i,d->progress("Mengunci dokumen ${i+1} dari ${docs.size}…");val plain=pack(listOf(d));try{
            val encrypted=NativeCrypto.seal(plain,password);val id=key();val f=vaultFile(id);made+=f;FileOutputStream(f).use{it.write(encrypted);it.fd.sync()}
            d.copy(assets=emptyList(),sourceAssets=emptyList(),watermark=SampleWatermark(purpose=""),lockedKey=id)
        }finally{plain.fill(0)}}}catch(e:Throwable){made.forEach{it.delete()};throw e}
    }
    suspend fun unlock(doc:SampleDocument,password:String,progress:(String)->Unit):SampleDocument=withContext(Dispatchers.IO){
        require(doc.isLocked);progress("Membuka kunci…")
        val (legacy,plain)=NativeCrypto.open(vaultFile(doc.lockedKey!!).readBytes(),password)
        try{require(!legacy);val restored=unpackNative(plain).single();require(!restored.isLocked);restored.copy(id=doc.id,name=doc.name,tag=doc.tag,favorite=doc.favorite,deletedFrom=null)}finally{plain.fill(0)}
    }
    suspend fun prune(workspace:Workspace)=withContext(Dispatchers.IO){
        val liveKeys=workspace.folders.flatMap{it.documents}.flatMap{it.assets+it.sourceAssets}.map{it.key+".png"}.toSet()
        val keys=liveKeys+workspace.trash.flatMap{it.assets+it.sourceAssets}.map{it.key+".png"}
        synchronized(previewGuard){
            cacheGeneration++
            previewCache.snapshot().keys.filter{it.substringBefore(':')+".png" !in liveKeys}.forEach{previewCache.remove(it)}
        }
        root.listFiles()?.filter{it.isFile&&it.name.endsWith(".png")&&it.name !in keys}?.forEach{check(it.delete()||!it.exists()){ "Sebagian file sementara belum terhapus." }}
        val vaultKeys=(workspace.folders.flatMap{it.documents}+workspace.trash).mapNotNull{it.lockedKey}.map{it+".vault"}.toSet()
        vault.listFiles()?.filter{it.isFile&&it.name.endsWith(".vault")&&it.name !in vaultKeys}?.forEach{check(it.delete()||!it.exists()){ "Sebagian file cadangan sementara belum terhapus." }}
        Unit
    }
}
