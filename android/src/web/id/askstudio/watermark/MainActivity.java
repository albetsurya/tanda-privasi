package web.id.askstudio.watermark;

import android.Manifest;
import android.app.Activity;
import android.app.DownloadManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ContentValues;
import android.content.ContentProvider;
import android.content.pm.PackageInfo;
import android.content.pm.Signature;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import android.provider.Settings;
import java.io.FileNotFoundException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.util.HashSet;
import javax.net.ssl.HttpsURLConnection;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.view.View;
import android.view.Window;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;

public class MainActivity extends Activity {
    private static final String URL = "https://watermark.askstudio.web.id/app";
    private static final int FILE_CHOOSER = 1001;
    private static final int STORAGE_PERM = 1002;
    private WebView web;
    private ValueCallback<Uri[]> fileCallback;

    // Chunked download sessions: id -> open output
    private static class Session {
        String name; String mime; Uri uri; OutputStream out; File file; long bytes;
    }
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();

    private final Object updateLock = new Object();
    private volatile String updateStatus = "idle", updateVersion = "";
    private volatile long updateBytes = 0, updateTotal = 0;
    private volatile boolean updateCancelled = false;
    private volatile String updateError = "";
    private File updateFile() { return new File(new File(getCacheDir(), "markvacy-update"), "Markvacy.apk"); }

    // Only this fixed, app-private verified update file is addressable by the OS installer.
    public static class UpdateProvider extends ContentProvider {
        @Override public boolean onCreate() { return true; }
        private File resolve(Uri uri) throws FileNotFoundException {
            if (!"content".equals(uri.getScheme()) || !(getContext().getPackageName()+".updates").equals(uri.getAuthority())
                || !"/Markvacy.apk".equals(uri.getPath()) || uri.getQuery()!=null || uri.getFragment()!=null)
                throw new FileNotFoundException("Invalid update URI");
            File f = new File(new File(getContext().getCacheDir(),"markvacy-update"),"Markvacy.apk");
            if (!f.isFile()) throw new FileNotFoundException("Update unavailable");
            return f;
        }
        @Override public ParcelFileDescriptor openFile(Uri uri,String mode) throws FileNotFoundException {
            if (!"r".equals(mode)) throw new FileNotFoundException("Read only");
            return ParcelFileDescriptor.open(resolve(uri),ParcelFileDescriptor.MODE_READ_ONLY);
        }
        @Override public String getType(Uri uri) { return "application/vnd.android.package-archive"; }
        @Override public Cursor query(Uri uri,String[] projection,String selection,String[] args,String sort) {
            try {
                File f=resolve(uri);
                String[] cols=projection==null?new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE}:projection;
                MatrixCursor c=new MatrixCursor(cols);Object[] row=new Object[cols.length];
                for(int i=0;i<cols.length;i++) {
                    if(OpenableColumns.DISPLAY_NAME.equals(cols[i]))row[i]="Markvacy.apk";
                    else if(OpenableColumns.SIZE.equals(cols[i]))row[i]=f.length();
                }
                c.addRow(row);return c;
            } catch(FileNotFoundException e) { return null; }
        }
        @Override public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
        @Override public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
        @Override public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
    }

    private static long versionCode(PackageInfo p) {
        return Build.VERSION.SDK_INT>=28?p.getLongVersionCode():p.versionCode;
    }
    private static Signature[] signatures(PackageInfo p) {
        if(Build.VERSION.SDK_INT>=28)return p.signingInfo==null?null:p.signingInfo.getApkContentsSigners();
        return p.signatures;
    }
    private boolean verifyUpdate(File f,String version,long code) throws Exception {
        int flags=Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES;
        PackageInfo installed=getPackageManager().getPackageInfo(getPackageName(),flags);
        PackageInfo apk=getPackageManager().getPackageArchiveInfo(f.getAbsolutePath(),flags);
        if(apk==null||!getPackageName().equals(apk.packageName)||!version.equals(apk.versionName)
           ||versionCode(apk)!=code||code<=versionCode(installed))return false;
        Signature[] a=signatures(installed),b=signatures(apk);
        if(a==null||b==null||a.length==0||a.length!=b.length)return false;
        return new HashSet<Signature>(java.util.Arrays.asList(a)).equals(new HashSet<Signature>(java.util.Arrays.asList(b)));
    }
    private boolean beginUpdate(String url,String hash,long size,long code) {
        if(url==null||url.length()>200||hash==null||!hash.matches("[0-9a-fA-F]{64}")||size<1||size>100L*1024*1024||code<1)return false;
        Uri uri=Uri.parse(url);String path=uri.getPath();
        if(!"https".equals(uri.getScheme())||!"downloads.askstudio.web.id".equals(uri.getAuthority())
           ||uri.getQuery()!=null||uri.getFragment()!=null||path==null
           ||!path.matches("/markvacy/[0-9]{1,5}\\.[0-9]{1,5}\\.[0-9]{1,5}/Markvacy\\.apk"))return false;
        try{if(code<=versionCode(getPackageManager().getPackageInfo(getPackageName(),0)))return false;}catch(Exception e){return false;}
        String version=path.split("/")[2];
        synchronized(updateLock){
            if("downloading".equals(updateStatus)||"verifying".equals(updateStatus))return false;
            updateCancelled=false;updateBytes=0;updateTotal=size;updateError="";updateVersion=version;updateStatus="downloading";
        }
        new Thread(()->{
            File target=updateFile(),part=new File(target.getParentFile(),"download.apk");
            HttpsURLConnection conn=null;
            try{
                if(!target.getParentFile().isDirectory()&&!target.getParentFile().mkdirs())throw new Exception("storage");
                target.delete();part.delete();
                conn=(HttpsURLConnection)new java.net.URL(url).openConnection();
                conn.setInstanceFollowRedirects(false);conn.setConnectTimeout(15000);conn.setReadTimeout(15000);
                conn.setRequestProperty("Accept-Encoding","identity");
                if(conn.getResponseCode()!=200)throw new Exception("http");
                long length=conn.getContentLengthLong();if(length>=0&&length!=size)throw new Exception("size");
                MessageDigest digest=MessageDigest.getInstance("SHA-256");
                try(InputStream in=conn.getInputStream();FileOutputStream out=new FileOutputStream(part)){
                    byte[] buffer=new byte[32768];int n;long count=0;
                    while((n=in.read(buffer))!=-1){
                        if(updateCancelled)throw new InterruptedException();
                        count+=n;if(count>size)throw new Exception("size");
                        digest.update(buffer,0,n);out.write(buffer,0,n);updateBytes=count;
                    }
                    out.getFD().sync();
                }
                synchronized(updateLock){if(updateCancelled)throw new InterruptedException();updateStatus="verifying";}
                StringBuilder actual=new StringBuilder();for(byte value:digest.digest())actual.append(String.format(java.util.Locale.US,"%02x",value&255));
                if(updateBytes!=size||!actual.toString().equalsIgnoreCase(hash)||!verifyUpdate(part,version,code))throw new Exception("verification");
                if(!part.renameTo(target))throw new Exception("storage");
                updateStatus="ready";
            }catch(Exception e){
                part.delete();target.delete();updateError=updateCancelled?"Unduhan dibatalkan.":"Pembaruan gagal diunduh atau tidak lolos verifikasi.";updateStatus=updateCancelled?"cancelled":"error";
            }finally{if(conn!=null)conn.disconnect();}
        },"MarkvacyUpdate").start();
        return true;
    }
    private void installUpdate() {
        if(!"ready".equals(updateStatus)&&!"permission".equals(updateStatus))return;
        if(!updateFile().isFile()){updateError="File pembaruan tidak tersedia. Unduh ulang.";updateStatus="error";return;}
        try{
            if(Build.VERSION.SDK_INT>=26&&!getPackageManager().canRequestPackageInstalls()){
                updateStatus="permission";
                startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName())));
                return;
            }
            Intent intent=new Intent(Intent.ACTION_INSTALL_PACKAGE);
            intent.setDataAndType(Uri.parse("content://"+getPackageName()+".updates/Markvacy.apk"),"application/vnd.android.package-archive");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(intent);
            updateStatus="ready";
        }catch(Exception e){updateError="Tidak dapat membuka pemasang Android. Coba lagi.";updateStatus="error";}
    }

    private String barChoice="system", barSurface="collection";
    private String systemTheme() {
        int night=getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return night==Configuration.UI_MODE_NIGHT_YES?"dark":"light";
    }
    private String effectiveBarTheme() { return "system".equals(barChoice)?systemTheme():barChoice; }
    private int themeBackground() {
        boolean dark="dark".equals(effectiveBarTheme());
        boolean collection="collection".equals(barSurface);
        return Color.parseColor(dark?(collection?"#121516":"#101313"):(collection?"#f2f5f6":"#f2f5f5"));
    }
    private void applySystemBars() {
        // A theme enhancement must never block Activity creation or crash the editor.
        // Use the attached WebView as the scheduling boundary; no window/insets access before attachment.
        final WebView view=web;
        if(view==null||isFinishing())return;
        try {
            view.setBackgroundColor(themeBackground());
            view.post(()->{
                if(web!=view||!view.isAttachedToWindow()||isFinishing()||isDestroyed())return;
                try {
                    boolean dark="dark".equals(effectiveBarTheme());
                    int color=themeBackground();Window window=getWindow();
                    window.setStatusBarColor(color);
                    window.setNavigationBarColor(!dark&&Build.VERSION.SDK_INT<26?Color.parseColor("#101313"):color);
                    if(Build.VERSION.SDK_INT>=28)window.setNavigationBarDividerColor(color);
                    View decor=window.getDecorView();
                    int mask=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                    if(Build.VERSION.SDK_INT>=26)mask|=View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                    int flags=decor.getSystemUiVisibility();
                    decor.setSystemUiVisibility(dark?(flags&~mask):(flags|mask));
                } catch(RuntimeException|LinkageError e) {
                    android.util.Log.w("Markvacy","System bar styling skipped",e);
                }
            });
        } catch(RuntimeException|LinkageError e) {
            android.util.Log.w("Markvacy","Theme styling skipped",e);
        }
    }

    public class Bridge {
        @JavascriptInterface
        public void setSystemBarsTheme(String choice,String surface) {
            if(!("light".equals(choice)||"dark".equals(choice)||"system".equals(choice))||
                !("collection".equals(surface)||"workspace".equals(surface)))return;
            runOnUiThread(()->{
                try{
                    if(!choice.equals(barChoice)){
                        barChoice=choice;
                        getSharedPreferences("markvacy-ui",MODE_PRIVATE).edit().putString("theme",choice).apply();
                    }
                    barSurface=surface;
                    applySystemBars();
                }catch(RuntimeException|LinkageError e){android.util.Log.w("Markvacy","Theme preference skipped",e);}
            });
        }


        // Read-only device theme, independent of the Activity's fixed visual theme.
        @JavascriptInterface
        public String getSystemTheme() {
            return systemTheme();
        }

        // Version-only bridge: no document or device identifiers leave the app.
        @JavascriptInterface
        public String getAppVersion() {
            try {
                return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            } catch (Exception e) { return ""; }
        }

        @JavascriptInterface public boolean downloadAppUpdate(String url,String hash,long size,long versionCode) {
            return beginUpdate(url,hash,size,versionCode);
        }
        @JavascriptInterface public String getAppUpdateState() {
            try{return new org.json.JSONObject().put("status",updateStatus).put("version",updateVersion)
                .put("received",updateBytes).put("total",updateTotal).put("message",updateError).toString();}
            catch(Exception e){return "{}";}
        }
        @JavascriptInterface public void cancelAppUpdate() { synchronized(updateLock){if("downloading".equals(updateStatus))updateCancelled=true;} }
        @JavascriptInterface public void installAppUpdate() { runOnUiThread(()->installUpdate()); }

        // The explicit update action hands the verified official HTTPS URL to Android's browser.
        // No installation permission is requested and the OS owns the install confirmation.
        @JavascriptInterface
        public boolean openAppUpdate(String url) {
            if (url == null || url.length() > 200) return false;
            Uri uri = Uri.parse(url);
            String path = uri.getPath();
            if (!"https".equals(uri.getScheme()) ||
                !"downloads.askstudio.web.id".equals(uri.getAuthority()) ||
                uri.getQuery() != null || uri.getFragment() != null ||
                path == null || !path.matches("/markvacy/[0-9]{1,5}\\.[0-9]{1,5}\\.[0-9]{1,5}/Markvacy\\.apk")) return false;
            try {
                String[] newer = path.split("/")[2].split("\\.");
                String[] current = getAppVersion().split("\\.");
                if (current.length != 3) return false;
                int comparison = 0;
                for (int i=0;i<3;i++) {
                    comparison = Integer.compare(Integer.parseInt(newer[i]), Integer.parseInt(current[i]));
                    if (comparison != 0) break;
                }
                if (comparison <= 0) return false;
            } catch (Exception e) { return false; }
            runOnUiThread(() -> {
                try { startActivity(new Intent(Intent.ACTION_VIEW, uri)); }
                catch (Exception e) { toast("Tidak dapat membuka unduhan pembaruan"); }
            });
            return true;
        }

        @JavascriptInterface
        public void beginDownload(String id, String name, String mime) {
            if (id == null || id.length() > 100 || sessions.size() >= 4 || sessions.containsKey(id)) return;
            Session s = new Session();
            try {
                    s.name = sanitize(name, mime);
                    s.mime = (mime == null || mime.isEmpty()) ? mimeFromName(s.name) : mime;
                    if (Build.VERSION.SDK_INT >= 29) {
                        ContentValues v = new ContentValues();
                        v.put(MediaStore.Downloads.DISPLAY_NAME, s.name);
                        v.put(MediaStore.Downloads.MIME_TYPE, s.mime);
                        v.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                        v.put(MediaStore.Downloads.IS_PENDING, 1);
                        s.uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
                        if (s.uri == null) throw new IllegalStateException("insert null");
                        s.out = getContentResolver().openOutputStream(s.uri);
                    } else {
                        File dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                        if (!dir.exists()) dir.mkdirs();
                        s.file = uniqueFile(dir, s.name);
                        s.name = s.file.getName();
                        s.out = new FileOutputStream(s.file);
                    }
                    if (s.out == null) throw new IllegalStateException("stream null");
                    sessions.put(id, s);
            } catch (Exception e) {
                try { if(s.out!=null) s.out.close(); if(s.uri!=null) getContentResolver().delete(s.uri,null,null); if(s.file!=null)s.file.delete(); }catch(Exception ignored){}
                toast("Gagal menyiapkan unduhan");
            }
        }

        @JavascriptInterface
        public void downloadChunk(String id, String base64) {
            Session s = sessions.get(id);
            if (s == null) return;
            try {
                byte[] data = Base64.decode(base64, Base64.DEFAULT);
                synchronized (s) { if(s.bytes+data.length>100L*1024*1024)throw new IllegalStateException("limit"); s.out.write(data); s.bytes += data.length; }
            } catch (Exception e) {
                abort(id);
                toast("Gagal menulis unduhan");
            }
        }

        @JavascriptInterface
        public void finishDownload(String id) {
            runOnUiThread(() -> {
                Session s = sessions.remove(id);
                if (s == null) { toast("Unduhan gagal, coba lagi"); return; }
                try {
                    s.out.flush(); s.out.close();
                    Uri viewUri = s.uri;
                    if (Build.VERSION.SDK_INT >= 29 && s.uri != null) {
                        ContentValues v = new ContentValues();
                        v.put(MediaStore.Downloads.IS_PENDING, 0);
                        getContentResolver().update(s.uri, v, null, null);
                    } else if (s.file != null) {
                        viewUri = Uri.fromFile(s.file);
                    }
                    toast("Tersimpan di Downloads: " + s.name);
                    notifySaved(s.name, s.mime, viewUri);
                } catch (Exception e) {
                    toast("Gagal menyimpan file: " + e.getMessage());
                }
            });
        }

        @JavascriptInterface
        public void failDownload(String id, String message) {
            abort(id);
            toast("Unduhan gagal: " + message);
        }

        // Legacy single-shot, kept for safety
        @JavascriptInterface
        public void saveBase64(String name, String mime, String base64) {
            String id = "legacy" + System.nanoTime();
            beginDownload(id, name, mime);
            downloadChunk(id, base64);
            finishDownload(id);
        }
    }

    private void abort(String id) {
        Session s = sessions.remove(id);
        if (s == null) return;
        try { s.out.close(); } catch (Exception ignored) {}
        try {
            if (s.uri != null) getContentResolver().delete(s.uri, null, null);
            if (s.file != null) s.file.delete();
        } catch (Exception ignored) {}
    }

    private void toast(String msg) {
        runOnUiThread(() -> Toast.makeText(this, msg, Toast.LENGTH_LONG).show());
    }

    private String sanitize(String name, String mime) {
        if (name == null) name = "";
        name = name.replaceAll("[\\\\/:*?\"<>|]", "_").trim();
        if (name.isEmpty()) name = "watermark-dokumen";
        if (!name.contains(".")) {
            if ("image/png".equals(mime)) name += ".png";
            else if ("image/jpeg".equals(mime)) name += ".jpg";
            else if ("image/webp".equals(mime)) name += ".webp";
            else if ("application/pdf".equals(mime)) name += ".pdf";
            else if ("application/zip".equals(mime)) name += ".zip";
        }
        return name;
    }

    private String mimeFromName(String name) {
        String n = name.toLowerCase();
        if (n.endsWith(".png")) return "image/png";
        if (n.endsWith(".jpg") || n.endsWith(".jpeg")) return "image/jpeg";
        if (n.endsWith(".webp")) return "image/webp";
        if (n.endsWith(".pdf")) return "application/pdf";
        if (n.endsWith(".zip")) return "application/zip";
        return "application/octet-stream";
    }

    private File uniqueFile(File dir, String name) {
        File f = new File(dir, name);
        int i = 1;
        String base = name, ext = "";
        int dot = name.lastIndexOf('.');
        if (dot > 0) { base = name.substring(0, dot); ext = name.substring(dot); }
        while (f.exists()) f = new File(dir, base + " (" + (i++) + ")" + ext);
        return f;
    }

    private void notifySaved(String name, String mime, Uri uri) {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (Build.VERSION.SDK_INT >= 26) {
                nm.createNotificationChannel(new NotificationChannel(
                    "downloads", "Unduhan", NotificationManager.IMPORTANCE_DEFAULT));
            }
            Intent view = new Intent(Intent.ACTION_VIEW);
            view.setDataAndType(uri, mime);
            view.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            PendingIntent pi = PendingIntent.getActivity(this, 0, view,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            android.app.Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new android.app.Notification.Builder(this, "downloads")
                : new android.app.Notification.Builder(this);
            b.setSmallIcon(android.R.drawable.stat_sys_download_done)
             .setContentTitle("Unduhan selesai")
             .setContentText(name)
             .setContentIntent(pi)
             .setAutoCancel(true);
            nm.notify((int) (System.currentTimeMillis() % 100000), b.build());
        } catch (Exception ignored) {}
    }

    private static final String HOOK =
        "(function(){if(window.__wmHookV2)return;window.__wmHookV2=true;" +
        "var blobs={};var origCreate=URL.createObjectURL.bind(URL);var origRevoke=URL.revokeObjectURL.bind(URL);" +
        "URL.createObjectURL=function(o){var u=origCreate(o);try{if(o instanceof Blob)blobs[u]=o;}catch(e){}return u;};" +
        "URL.revokeObjectURL=function(u){setTimeout(function(){delete blobs[u];},60000);return origRevoke(u);};" +
        "function send(blob,name){var id='dl'+Date.now()+Math.floor(Math.random()*1e6);" +
        "AndroidBridge.beginDownload(id,name||'watermark-dokumen',blob.type||'');" +
        "blob.arrayBuffer().then(function(buf){var bytes=new Uint8Array(buf);var CH=262144;" +
        "function step(off){if(off>=bytes.length){AndroidBridge.finishDownload(id);return;}" +
        "var slice=bytes.subarray(off,Math.min(off+CH,bytes.length));var bin='';" +
        "for(var i=0;i<slice.length;i+=8192){bin+=String.fromCharCode.apply(null,slice.subarray(i,i+8192));}" +
        "AndroidBridge.downloadChunk(id,btoa(bin));setTimeout(function(){step(off+CH);},0);}" +
        "step(0);}).catch(function(err){AndroidBridge.failDownload(id,String(err&&err.message||err));});}" +
        "window.__wmSendBlob=send;" +
        "document.addEventListener('click',function(e){var t=e.target;var a=t&&t.closest?t.closest('a[download]'):null;if(!a)return;" +
        "var href=a.href||'';if(href.indexOf('blob:')===0){e.preventDefault();e.stopPropagation();" +
        "var b=blobs[href];if(b){send(b,a.download);}else{fetch(href).then(function(r){return r.blob();})" +
        ".then(function(bb){send(bb,a.download);}).catch(function(err){AndroidBridge.failDownload('x','blob tidak terbaca');});}}" +
        "else if(href.indexOf('data:')===0){e.preventDefault();e.stopPropagation();" +
        "fetch(href).then(function(r){return r.blob();}).then(function(bb){send(bb,a.download);})" +
        ".catch(function(err){AndroidBridge.failDownload('x','data tidak terbaca');});}},true);})();";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try{
            String savedTheme=getSharedPreferences("markvacy-ui",MODE_PRIVATE).getString("theme","system");
            barChoice="light".equals(savedTheme)||"dark".equals(savedTheme)?savedTheme:"system";
        }catch(RuntimeException e){barChoice="system";}
        if (Build.VERSION.SDK_INT < 29 &&
            checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, STORAGE_PERM);
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, STORAGE_PERM);
        }
        web = new WebView(this);
        try{web.setBackgroundColor(themeBackground());}catch(RuntimeException|LinkageError ignored){}
        setContentView(web);
        applySystemBars();
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setAllowContentAccess(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setSupportZoom(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        web.addJavascriptInterface(new Bridge(), "AndroidBridge");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String url = request.getUrl().toString();
                if (url.startsWith("blob:") || url.startsWith("data:")) return true;
                String host = request.getUrl().getHost();
                if ("https".equals(request.getUrl().getScheme()) && "watermark.askstudio.web.id".equals(host)) {
                    return false;
                }
                try { startActivity(new Intent(Intent.ACTION_VIEW, request.getUrl())); }
                catch (Exception ignored) {}
                return true;
            }

            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                view.evaluateJavascript(HOOK, null);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                view.evaluateJavascript(HOOK, null);
                refreshSystemTheme();
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = callback;
                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("*/*");
                intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"image/jpeg", "image/png", "image/webp", "application/pdf"});
                intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, params.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE);
                try {
                    startActivityForResult(intent, FILE_CHOOSER);
                } catch (Exception e) {
                    fileCallback = null;
                    Toast.makeText(MainActivity.this, "Tidak ada aplikasi pemilih file", Toast.LENGTH_LONG).show();
                    return false;
                }
                return true;
            }
        });
        web.setDownloadListener((url, userAgent, contentDisposition, mimeType, contentLength) -> {
            if (url.startsWith("blob:") || url.startsWith("data:")) {
                // Route through the page hook which holds the Blob object.
                web.evaluateJavascript(
                    "(function(){var u=" + org.json.JSONObject.quote(url) + ";" +
                    "fetch(u).then(function(r){return r.blob();}).then(function(b){" +
                    "if(window.__wmSendBlob)window.__wmSendBlob(b,'watermark-dokumen');" +
                    "else AndroidBridge.failDownload('x','hook belum siap');})" +
                    ".catch(function(e){AndroidBridge.failDownload('x','blob tidak terbaca');});})();", null);
            } else {
                try {
                    DownloadManager.Request req = new DownloadManager.Request(Uri.parse(url));
                    req.setMimeType(mimeType);
                    req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                    req.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "watermark-dokumen");
                    ((DownloadManager) getSystemService(DOWNLOAD_SERVICE)).enqueue(req);
                    Toast.makeText(this, "Mengunduh hasil watermark", Toast.LENGTH_SHORT).show();
                } catch (Exception e) {
                    Toast.makeText(this, "Gagal memulai unduhan", Toast.LENGTH_LONG).show();
                }
            }
        });
        if (savedInstanceState == null) {
            web.loadUrl(URL);
        } else {
            web.restoreState(savedInstanceState);
            web.evaluateJavascript(HOOK, null);
        }
    }

    private void refreshSystemTheme() {
        if (web != null) web.evaluateJavascript(
            "if(typeof window.__markvacyRefreshSystemTheme==='function')window.__markvacyRefreshSystemTheme()", null);
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        applySystemBars();
        refreshSystemTheme();
    }

    @Override
    protected void onResume() {
        super.onResume();
        applySystemBars();
        refreshSystemTheme();
        if("permission".equals(updateStatus)&&Build.VERSION.SDK_INT>=26&&getPackageManager().canRequestPackageInstalls())updateStatus="ready";
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == FILE_CHOOSER && fileCallback != null) {
            Uri[] result = null;
            if (resultCode == RESULT_OK && data != null) {
                if(data.getClipData()!=null) {
                    int count=Math.min(20,data.getClipData().getItemCount());
                    result=new Uri[count];
                    for(int i=0;i<count;i++)result[i]=data.getClipData().getItemAt(i).getUri();
                } else if(data.getData()!=null)result=new Uri[]{data.getData()};
            }
            fileCallback.onReceiveValue(result);
            fileCallback = null;
        }
    }

    @Override
    public void onBackPressed() {
        if(web==null){super.onBackPressed();return;}
        web.evaluateJavascript("(typeof window.__tandaCloseTop==='function' && window.__tandaCloseTop())", result->{
            if("true".equals(result))return;
            if(web.canGoBack())web.goBack();else MainActivity.super.onBackPressed();
        });
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (web != null) web.saveState(outState);
    }
}
