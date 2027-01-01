package id.askstudio.markvacy

import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import markvacy.UpdateInfo
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** This is the only application-controlled network path; no document identifiers or bytes are sent. */
internal class NativeUpdate(private val activity:MainActivity){
    companion object {
        private const val HOST="downloads.askstudio.web.id"
        private const val FEED="https://downloads.askstudio.web.id/markvacy/native-preview/update.json"
        private const val MAX_APK=60*1024*1024
    }
    private val cache=File(activity.cacheDir,"updates").apply{mkdirs()}
    private fun safeUrl(value:String):URL{
        val url=URL(value)
        require(url.protocol=="https"&&url.host==HOST&&url.port in listOf(-1,443)&&url.userInfo==null&&url.query==null&&url.ref==null&&url.path.startsWith("/markvacy/native-preview/")){"Alamat pembaruan tidak valid."}
        return url
    }
    private fun connection(url:String):HttpURLConnection=(safeUrl(url).openConnection() as HttpURLConnection).apply{
        instanceFollowRedirects=false;connectTimeout=15000;readTimeout=30000;requestMethod="GET";setRequestProperty("Cache-Control","no-cache")
    }
    @Suppress("DEPRECATION") private fun version(info:PackageInfo)=if(Build.VERSION.SDK_INT>=28)info.longVersionCode else info.versionCode.toLong()
    @Suppress("DEPRECATION") private fun certs(info:PackageInfo)=if(Build.VERSION.SDK_INT>=28)info.signingInfo?.apkContentsSigners?.map{it.toByteArray()}.orEmpty()else info.signatures?.map{it.toByteArray()}.orEmpty()
    @Suppress("DEPRECATION") private fun flags()=if(Build.VERSION.SDK_INT>=28)PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
    private fun hex(b:ByteArray)=b.joinToString(""){"%02x".format(it)}
    @Suppress("DEPRECATION") private fun current()=activity.packageManager.getPackageInfo(activity.packageName,flags())
    fun installedVersion()=current().versionName?:""
    suspend fun check():UpdateInfo?=withContext(Dispatchers.IO){
        val conn=connection(FEED)
        try{
            check(conn.responseCode==200){"Pembaruan belum dapat diperiksa."}
            val raw=conn.inputStream.use{src->val out=java.io.ByteArrayOutputStream();val buf=ByteArray(4096);while(true){val n=src.read(buf);if(n<0)break;require(out.size()+n<=32768);out.write(buf,0,n)};out.toString("UTF-8")}
            val json=JSONObject(raw)
            require(json.getString("packageName")==activity.packageName){"Pembaruan bukan untuk aplikasi ini."}
            val code=json.getLong("versionCode")
            if(code<=version(current()))return@withContext null
            val info=UpdateInfo(json.getString("version"),code,json.getString("url"),json.getString("sha256"),json.getLong("size"))
            safeUrl(info.url);require(info.size in 1..MAX_APK.toLong()&&info.sha256.matches(Regex("[a-fA-F0-9]{64}")))
            info
        }finally{conn.disconnect()}
    }
    @Suppress("DEPRECATION")
    suspend fun download(info:UpdateInfo,progress:(String)->Unit):Boolean{
        if(Build.VERSION.SDK_INT>=26&&!activity.packageManager.canRequestPackageInstalls()){
            activity.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+activity.packageName)))
            return false
        }
        val apk=File(cache,"Markvacy-Native-Preview.apk")
        val partial=File(cache,"download.part.apk")
        val ready=withContext(Dispatchers.IO){
            val conn=connection(info.url)
            try{
                check(conn.responseCode==200){"Unduhan gagal."}
                val digest=MessageDigest.getInstance("SHA-256")
                var count=0L;var last=-1
                conn.inputStream.use{src->FileOutputStream(partial).use{out->val buffer=ByteArray(64*1024)
                    while(true){val n=src.read(buffer);if(n<0)break;count+=n;require(count<=info.size);digest.update(buffer,0,n);out.write(buffer,0,n)
                        val percent=(count*100/info.size).toInt();if(percent!=last){last=percent;progress("Mengunduh pembaruan $percent%…")}}
                    out.fd.sync()
                }}
                require(count==info.size&&hex(digest.digest()).equals(info.sha256,true)){"Unduhan rusak atau tidak cocok."}
                val incoming=activity.packageManager.getPackageArchiveInfo(partial.absolutePath,flags())?:error("APK tidak valid.")
                val installed=current()
                require(incoming.packageName==activity.packageName&&version(incoming)==info.versionCode&&version(incoming)>version(installed)){"Versi APK tidak cocok."}
                val have=certs(installed).map{hex(MessageDigest.getInstance("SHA-256").digest(it))}.toSet()
                val arriving=certs(incoming).map{hex(MessageDigest.getInstance("SHA-256").digest(it))}.toSet()
                require(have.isNotEmpty()&&have==arriving){"Tanda tangan APK tidak cocok."}
                if(apk.exists())check(apk.delete())
                check(partial.renameTo(apk));true
            }finally{conn.disconnect();partial.delete()}
        }
        if(ready){
            val uri=FileProvider.getUriForFile(activity,activity.packageName+".files",apk)
            activity.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        }
        return ready
    }
}
