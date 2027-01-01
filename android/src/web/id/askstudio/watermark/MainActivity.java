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
import android.webkit.PermissionRequest;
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
    private static final int CAMERA_PERM = 1003;
    private static final int CAPTURE_CHOOSER_PERM = 1004;
    private static final int CAMERA_CHOOSER = 1005;
    private static final int MAX_PICKED = 20;
    private PermissionRequest pendingCameraPermission;
    private WebView web;
    private NativeContextMenu nativeContextMenu;
    private volatile NativeFrameProbe nativeFrameProbe;
    private ValueCallback<Uri[]> fileCallback;
    private String nextImportSource;
    private long nextImportSourceAt;
    private synchronized void markImportSource(String source){
        if(!("photo".equals(source)||"camera".equals(source)||"document".equals(source))){nextImportSource=null;return;}
        nextImportSource=source;nextImportSourceAt=android.os.SystemClock.elapsedRealtime();
    }
    private synchronized String consumeImportSource(){
        String source=nextImportSource;
        nextImportSource=null;
        return android.os.SystemClock.elapsedRealtime()-nextImportSourceAt<=3000?source:null;
    }
    private Uri captureUri;
    private File captureFile;
    private static final long CAPTURE_TTL = 60L*60L*1000;

    // Chunked download sessions: id -> open output
    private static class Session {
        String name; String mime; Uri uri; OutputStream out; File file; long bytes; long expected=-1; boolean tracked;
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

    // Camera capture gives the chosen camera app one temporary, writeable JPEG URI.
    public static class CaptureProvider extends ContentProvider {
        @Override public boolean onCreate(){return true;}
        private File resolve(Uri uri) throws FileNotFoundException {
            if(uri==null||!"content".equals(uri.getScheme())||!(getContext().getPackageName()+".capture").equals(uri.getAuthority())||uri.getQuery()!=null||uri.getFragment()!=null)
                throw new FileNotFoundException("Invalid capture URI");
            java.util.List<String> seg=uri.getPathSegments();
            if(seg.size()!=1||!seg.get(0).matches("[a-f0-9-]{36}\\.jpg"))throw new FileNotFoundException("Invalid capture name");
            File dir=new File(getContext().getCacheDir(),"markvacy-camera"),file=new File(dir,seg.get(0));
            try{if(!file.getCanonicalFile().getParentFile().equals(dir.getCanonicalFile())||!file.isFile()||System.currentTimeMillis()-file.lastModified()>CAPTURE_TTL)throw new FileNotFoundException("Capture unavailable");}
            catch(java.io.IOException e){throw new FileNotFoundException("Capture unavailable");}
            return file;
        }
        @Override public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException {
            return ParcelFileDescriptor.open(resolve(uri),ParcelFileDescriptor.parseMode(mode));
        }
        @Override public String getType(Uri uri){return "image/jpeg";}
        @Override public Cursor query(Uri uri,String[] projection,String selection,String[] args,String sort){
            try{File f=resolve(uri);String[] cols=projection==null?new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE}:projection;MatrixCursor c=new MatrixCursor(cols);Object[] row=new Object[cols.length];for(int i=0;i<cols.length;i++){if(OpenableColumns.DISPLAY_NAME.equals(cols[i]))row[i]=f.getName();else if(OpenableColumns.SIZE.equals(cols[i]))row[i]=f.length();}c.addRow(row);return c;}
            catch(FileNotFoundException e){return null;}
        }
        @Override public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
        @Override public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
        @Override public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
    }

    // Explicit user sharing uses private, expiring files and read-only URI grants.
    private static final long SHARE_LIMIT=100L*1024*1024, SHARE_TTL=6L*60*60*1000;
    private static final class SharePart { File file; OutputStream out; long expected,bytes; String mime; boolean ready; }
    private static final class ShareBatch { File dir; long expected; final java.util.ArrayList<SharePart> parts=new java.util.ArrayList<>(); }
    private final Map<String,ShareBatch> shareBatches=new ConcurrentHashMap<>();
    private File shareRoot(){return new File(getCacheDir(),"markvacy-share");}
    private static boolean batchId(String id){return id!=null&&id.matches("[0-9a-f-]{36}");}
    private static void clearShareDir(File dir){File[] files=dir.listFiles();if(files!=null)for(File f:files)if(f.isFile())f.delete();dir.delete();}
    private void cleanupShares(){File[] dirs=shareRoot().listFiles();if(dirs!=null)for(File d:dirs)if(d.isDirectory()&&batchId(d.getName())&&!shareBatches.containsKey(d.getName())&&System.currentTimeMillis()-d.lastModified()>SHARE_TTL)clearShareDir(d);}
    public static class ShareProvider extends ContentProvider {
        @Override public boolean onCreate(){return true;}
        private File resolve(Uri uri) throws FileNotFoundException {
            if(uri==null||!"content".equals(uri.getScheme())||!(getContext().getPackageName()+".share").equals(uri.getAuthority())||uri.getQuery()!=null||uri.getFragment()!=null)throw new FileNotFoundException("Invalid share URI");
            java.util.List<String> p=uri.getPathSegments();
            if(p.size()!=2||!batchId(p.get(0))||p.get(1).contains("/")||p.get(1).contains("\\")||p.get(1).equals(".")||p.get(1).equals(".."))throw new FileNotFoundException("Invalid share path");
            File dir=new File(new File(getContext().getCacheDir(),"markvacy-share"),p.get(0)),f=new File(dir,p.get(1));
            try{if(!f.getCanonicalFile().getParentFile().equals(dir.getCanonicalFile())||!f.isFile()||System.currentTimeMillis()-dir.lastModified()>SHARE_TTL)throw new FileNotFoundException("Share unavailable");}
            catch(java.io.IOException e){throw new FileNotFoundException("Share unavailable");}
            return f;
        }
        @Override public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{if(!"r".equals(mode))throw new FileNotFoundException("Read only");return ParcelFileDescriptor.open(resolve(uri),ParcelFileDescriptor.MODE_READ_ONLY);}
        @Override public String getType(Uri uri){try{String n=resolve(uri).getName();return n.endsWith(".pdf")?"application/pdf":n.endsWith(".jpg")?"image/jpeg":"application/octet-stream";}catch(FileNotFoundException e){return null;}}
        @Override public Cursor query(Uri uri,String[] projection,String selection,String[] args,String sort){try{File f=resolve(uri);String[] cols=projection==null?new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE}:projection;MatrixCursor c=new MatrixCursor(cols);Object[] row=new Object[cols.length];for(int i=0;i<cols.length;i++){if(OpenableColumns.DISPLAY_NAME.equals(cols[i]))row[i]=f.getName();else if(OpenableColumns.SIZE.equals(cols[i]))row[i]=f.length();}c.addRow(row);return c;}catch(FileNotFoundException e){return null;}}
        @Override public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
        @Override public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
        @Override public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
    }
    private void abortShare(String id){ShareBatch b=shareBatches.remove(id);if(b==null)return;synchronized(b){for(SharePart p:b.parts)try{if(p.out!=null)p.out.close();}catch(Exception ignored){}clearShareDir(b.dir);}}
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

    // Envelopes are device-local AES-GCM ciphertext. Only the auth-bound AndroidKeyStore key can unwrap them.
    // Isolated class keeps API 30+ biometric APIs off the startup path on older Android.
    private static final class DocBiometrics {
        private static final Object LOCK = new Object();
        private static android.os.CancellationSignal signal;
        private static String result;
        private static long resultAt;
        private static boolean running;
        private static long serial;
        private static byte[] pendingKey;
        private static final String PREFIX="markvacy-doc-auth-";
        static boolean valid(String id){return id!=null&&id.matches("[a-zA-Z0-9_-]{1,80}");}
        static boolean available(MainActivity a){
            try{return a.getSystemService(android.hardware.biometrics.BiometricManager.class).canAuthenticate(android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG)==android.hardware.biometrics.BiometricManager.BIOMETRIC_SUCCESS;}catch(Exception ignored){return false;}
        }
        static android.content.SharedPreferences prefs(MainActivity a){return a.getSharedPreferences("markvacy-biometric-envelopes",MODE_PRIVATE);}
        static java.security.KeyStore keys() throws Exception {java.security.KeyStore k=java.security.KeyStore.getInstance("AndroidKeyStore");k.load(null);return k;}
        static boolean has(MainActivity a,String id,String salt){
            if(!valid(id))return false;
            try{String stored=prefs(a).getString(id,null);if(stored==null)return false;String[] p=stored.split(":",-1);return p.length==3&&(salt.isEmpty()||salt.equals(p[0]))&&keys().containsAlias(PREFIX+id);}catch(Exception ignored){return false;}
        }
        static void remove(MainActivity a,String id){
            if(!valid(id))return;
            synchronized(LOCK){if(running)return;try{keys().deleteEntry(PREFIX+id);}catch(Exception ignored){}prefs(a).edit().remove(id).apply();}
        }
        static boolean begin(MainActivity a,String op,String id,String salt,String encoded){
            if(!valid(id)||!("enroll".equals(op)||"unlock".equals(op)))return false;
            byte[] raw=null;
            try{if(Base64.decode(salt,Base64.NO_WRAP).length!=16)return false;if("enroll".equals(op)){raw=Base64.decode(encoded,Base64.NO_WRAP);if(raw.length!=32){java.util.Arrays.fill(raw,(byte)0);return false;}}else if(!has(a,id,salt))return false;}catch(Exception ignored){if(raw!=null)java.util.Arrays.fill(raw,(byte)0);return false;}
            synchronized(LOCK){
                if(running){if(raw!=null)java.util.Arrays.fill(raw,(byte)0);return false;}
                result=null;pendingKey=raw;running=true;final long seq=++serial;
                a.runOnUiThread(()->prompt(a,op,id,salt,seq));
                new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(()->{synchronized(LOCK){if(serial==seq&&running){finish(seq,"error");if(signal!=null)signal.cancel();}}},60000);
                return true;
            }
        }
        static String take(){synchronized(LOCK){if(result!=null&&android.os.SystemClock.elapsedRealtime()-resultAt>30000)result=null;String r=result;result=null;return r==null?"":r;}}
        static void finish(long seq,String data){
            synchronized(LOCK){if(seq!=serial)return;running=false;result=data;resultAt=android.os.SystemClock.elapsedRealtime();
                final long deadline=resultAt;new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(()->{ synchronized(LOCK){if(resultAt==deadline&&seq==serial)result=null;} },30000);
                if(pendingKey!=null){java.util.Arrays.fill(pendingKey,(byte)0);pendingKey=null;}}
        }
        static void cancel(MainActivity a){
            synchronized(LOCK){serial++;running=false;result=null;if(pendingKey!=null){java.util.Arrays.fill(pendingKey,(byte)0);pendingKey=null;}final android.os.CancellationSignal old=signal;signal=null;if(old!=null)a.runOnUiThread(old::cancel);}
        }
        static void prompt(MainActivity a,String op,String id,String salt,long seq){
            synchronized(LOCK){
                if(!running||seq!=serial)return;
                try{
                    final java.security.KeyStore k=keys();final String alias=PREFIX+id;final boolean enroll="enroll".equals(op);
                    javax.crypto.Cipher cipher=javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");
                    if(enroll){
                        // Existing envelope is replaceable only after the user has verified the document password in the app.
                        k.deleteEntry(alias);prefs(a).edit().remove(id).commit();
                        javax.crypto.KeyGenerator generator=javax.crypto.KeyGenerator.getInstance("AES","AndroidKeyStore");
                        generator.init(new android.security.keystore.KeyGenParameterSpec.Builder(alias,android.security.keystore.KeyProperties.PURPOSE_ENCRYPT|android.security.keystore.KeyProperties.PURPOSE_DECRYPT)
                            .setKeySize(256).setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE)
                            .setUserAuthenticationRequired(true).setUserAuthenticationParameters(0,android.security.keystore.KeyProperties.AUTH_BIOMETRIC_STRONG).setInvalidatedByBiometricEnrollment(true).build());
                        cipher.init(javax.crypto.Cipher.ENCRYPT_MODE,generator.generateKey());
                    }else{
                        String[] envelope=prefs(a).getString(id,"").split(":",-1);if(envelope.length!=3||!salt.equals(envelope[0]))throw new SecurityException();
                        cipher.init(javax.crypto.Cipher.DECRYPT_MODE,(javax.crypto.SecretKey)k.getKey(alias,null),new javax.crypto.spec.GCMParameterSpec(128,Base64.decode(envelope[1],Base64.NO_WRAP)));
                    }
                    signal=new android.os.CancellationSignal();
                    android.hardware.biometrics.BiometricPrompt p=new android.hardware.biometrics.BiometricPrompt.Builder(a)
                        .setTitle(enroll?"Aktifkan biometrik":"Buka dokumen").setSubtitle("Markvacy • verifikasi di perangkat")
                        .setAllowedAuthenticators(android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG)
                        .setNegativeButton("Batal",a.getMainExecutor(),(d,w)->finish(seq,"error")).build();
                    p.authenticate(new android.hardware.biometrics.BiometricPrompt.CryptoObject(cipher),signal,a.getMainExecutor(),new android.hardware.biometrics.BiometricPrompt.AuthenticationCallback(){
                        @Override public void onAuthenticationError(int code,CharSequence msg){finish(seq,"error");}
                        @Override public void onAuthenticationSucceeded(android.hardware.biometrics.BiometricPrompt.AuthenticationResult auth){
                            synchronized(LOCK){
                                if(!running||seq!=serial)return;
                                try{
                                    javax.crypto.Cipher c=auth.getCryptoObject().getCipher();c.updateAAD((id+":"+salt).getBytes(java.nio.charset.StandardCharsets.UTF_8));
                                    if(enroll){
                                        byte[] encrypted=c.doFinal(pendingKey);
                                        if(!prefs(a).edit().putString(id,salt+":"+Base64.encodeToString(c.getIV(),Base64.NO_WRAP)+":"+Base64.encodeToString(encrypted,Base64.NO_WRAP)).commit())throw new SecurityException();
                                        finish(seq,"ok");
                                    }else{
                                        String[] envelope=prefs(a).getString(id,"").split(":",-1);byte[] raw=c.doFinal(Base64.decode(envelope[2],Base64.NO_WRAP));
                                        try{if(raw.length!=32)throw new SecurityException();finish(seq,"key:"+Base64.encodeToString(raw,Base64.NO_WRAP));}finally{java.util.Arrays.fill(raw,(byte)0);}
                                    }
                                }catch(Exception ignored){finish(seq,"error");}
                            }
                        }
                    });
                }catch(Exception ignored){finish(seq,"error");}
            }
        }
    }

    // Window frame timing is opt-in, bounded and kept only in memory.
    // No content, document identifiers, screenshots or unique device IDs.
    private static final class NativeFrameProbe {
        private static final int GROUPS=9, LIMIT=720;
        private static final String[] LABELS={"Semua","Diam","Transform","Translate/scale","Popover","Tambah","Scan","Folder","Panel"};
        private final MainActivity owner;
        private final long[][] total=new long[GROUPS][LIMIT],gpu=new long[GROUPS][LIMIT],draw=new long[GROUPS][LIMIT],sync=new long[GROUPS][LIMIT],delay=new long[GROUPS][LIMIT];
        private final int[] counts=new int[GROUPS],missed=new int[GROUPS],deadlineKnown=new int[GROUPS];
        private volatile boolean active;
        private volatile int phase;
        private volatile long phaseAt;
        private android.os.HandlerThread thread;
        private Window.OnFrameMetricsAvailableListener listener;
        private final android.os.Handler main=new android.os.Handler(android.os.Looper.getMainLooper());
        private final Runnable expiry=()->stopOnMain();
        private double refresh;
        private boolean accelerated,powerSave,registered;
        private int providerMajor=-1,dropped;
        private volatile String state="starting";

        NativeFrameProbe(MainActivity owner){this.owner=owner;}
        void startOnMain(){
            try{
                if(owner.isFinishing()||owner.isDestroyed()||owner.web==null||!owner.web.isAttachedToWindow()){state="unavailable";return;}
                accelerated=owner.web.isHardwareAccelerated();
                android.view.Display display=owner.web.getDisplay();
                refresh=display==null?0:display.getRefreshRate();
                android.os.PowerManager power=(android.os.PowerManager)owner.getSystemService(POWER_SERVICE);
                powerSave=power!=null&&power.isPowerSaveMode();
                if(Build.VERSION.SDK_INT>=26){
                    PackageInfo info=WebView.getCurrentWebViewPackage();
                    if(info!=null&&info.versionName!=null)try{providerMajor=Integer.parseInt(info.versionName.split("\\.")[0]);}catch(NumberFormatException ignored){}
                }
                thread=new android.os.HandlerThread("MarkvacyFrameProbe");thread.start();
                listener=(window,metrics,drop)->{
                    try{record(metrics,drop);}
                    catch(RuntimeException|LinkageError ignored){state="partial";active=false;main.post(()->stopOnMain());}
                };
                active=true;
                owner.getWindow().addOnFrameMetricsAvailableListener(listener,new android.os.Handler(thread.getLooper()));
                registered=true;state="recording";main.postDelayed(expiry,60000);
            }catch(RuntimeException|LinkageError e){state="unavailable";stopOnMain();}
        }
        void mark(int group){phaseAt=System.nanoTime();phase=group>0&&group<GROUPS?group:0;}
        private synchronized void record(android.view.FrameMetrics m,int drop){
            if(!active)return;
            dropped+=Math.max(0,drop);
            if(m.getMetric(android.view.FrameMetrics.FIRST_DRAW_FRAME)==1)return;
            long t=m.getMetric(android.view.FrameMetrics.TOTAL_DURATION);if(t<0)return;
            long g=-1,deadline=-1;
            if(Build.VERSION.SDK_INT>=31){g=m.getMetric(android.view.FrameMetrics.GPU_DURATION);deadline=m.getMetric(android.view.FrameMetrics.DEADLINE);}
            long d=m.getMetric(android.view.FrameMetrics.DRAW_DURATION),s=m.getMetric(android.view.FrameMetrics.SYNC_DURATION),u=m.getMetric(android.view.FrameMetrics.UNKNOWN_DELAY_DURATION);
            add(0,t,g,d,s,u,deadline);
            int group=phase;
            if(group!=0&&(Build.VERSION.SDK_INT<26||m.getMetric(android.view.FrameMetrics.INTENDED_VSYNC_TIMESTAMP)>=phaseAt))add(group,t,g,d,s,u,deadline);
        }
        private void add(int group,long t,long g,long d,long s,long u,long deadline){
            int n=counts[group];if(n>=LIMIT)return;
            total[group][n]=t;gpu[group][n]=g;draw[group][n]=d;sync[group][n]=s;delay[group][n]=u;counts[group]++;
            if(deadline>0){deadlineKnown[group]++;if(t>=deadline)missed[group]++;}
        }
        private static String percentile(long[] values,int n,boolean max){
            long[] sorted=new long[n];int count=0;for(int i=0;i<n;i++)if(values[i]>=0)sorted[count++]=values[i];
            if(count==0)return "-";
            java.util.Arrays.sort(sorted,0,count);
            return String.format(java.util.Locale.US,"%.1f",sorted[max?count-1:(int)Math.floor((count-1)*.95)]/1000000.0);
        }
        synchronized String finishReport(){
            active=false;
            if("recording".equals(state))state="stopped";
            StringBuilder out=new StringBuilder("Native Android Window (durasi frame, bukan FPS layar)\n");
            out.append("Status: ").append(state).append(" | HW acceleration: ").append(accelerated?"ya":"tidak");
            out.append(" | Refresh layar: ").append(String.format(java.util.Locale.US,"%.1f",refresh)).append("Hz");
            out.append(" | Hemat daya: ").append(powerSave?"ya":"tidak").append(" | WebView provider: ").append(providerMajor<0?"-":String.valueOf(providerMajor)).append("\n");
            out.append("Callback terlewat: ").append(dropped).append("\n");
            for(int i=0;i<GROUPS;i++){
                int n=counts[i];if(n==0&&i!=0)continue;
                out.append(LABELS[i]).append(": n=").append(n)
                  .append(" | total p95/max ").append(percentile(total[i],n,false)).append("/").append(percentile(total[i],n,true))
                  .append(" | GPU p95 ").append(percentile(gpu[i],n,false))
                  .append(" | draw/sync/delay p95 ").append(percentile(draw[i],n,false)).append("/").append(percentile(sync[i],n,false)).append("/").append(percentile(delay[i],n,false))
                  .append(" | deadline miss ").append(deadlineKnown[i]==0?"-":missed[i]+"/"+deadlineKnown[i]).append("\n");
            }
            main.post(()->stopOnMain());return out.toString();
        }
        void stopOnMain(){
            active=false;main.removeCallbacks(expiry);
            if("recording".equals(state))state="stopped";
            if(registered){try{owner.getWindow().removeOnFrameMetricsAvailableListener(listener);}catch(RuntimeException ignored){}registered=false;}
            listener=null;
            if(thread!=null){thread.quitSafely();thread=null;}
        }
    }

    public class Bridge {
        @JavascriptInterface public boolean showNativeContextMenu(String json){
            NativeContextMenu.Request request=NativeContextMenu.parse(json);if(request==null)return false;
            runOnUiThread(()->{
                if(!trustedWebPage()||isFinishing()||isDestroyed()){nativeMenuResult(request.token,"__fallback");return;}
                if(nativeContextMenu!=null)nativeContextMenu.closeNow();
                NativeContextMenu menu=new NativeContextMenu(MainActivity.this,web,request,(token,action)->{
                    if(nativeContextMenu!=null&&nativeContextMenu.token()==token)nativeContextMenu=null;
                    nativeMenuResult(token,action);
                });
                nativeContextMenu=menu;
                if(!menu.show()){nativeContextMenu=null;nativeMenuResult(request.token,"__fallback");}
                else nativeMenuResult(request.token,"__shown");
            });return true;
        }
        @JavascriptInterface public void dismissNativeContextMenu(int token){
            runOnUiThread(()->{if(nativeContextMenu!=null&&nativeContextMenu.token()==token)nativeContextMenu.dismiss("",true);});
        }
        @JavascriptInterface public void startNativeFrameProbe(){
            runOnUiThread(()->{
                NativeFrameProbe old=nativeFrameProbe;if(old!=null)old.stopOnMain();
                if(!trustedWebPage())return;
                NativeFrameProbe probe=new NativeFrameProbe(MainActivity.this);nativeFrameProbe=probe;probe.startOnMain();
            });
        }
        @JavascriptInterface public void markNativeFrameProbe(int group){NativeFrameProbe p=nativeFrameProbe;if(p!=null)p.mark(group);}
        @JavascriptInterface public String finishNativeFrameProbe(){NativeFrameProbe p=nativeFrameProbe;return p==null?"Native Android Window: belum tersedia":p.finishReport();}
        @JavascriptInterface public void setNextImportSource(String source){markImportSource(source);}
        @JavascriptInterface public boolean docBiometricAvailable(){return android.os.Build.VERSION.SDK_INT>=30 && DocBiometrics.available(MainActivity.this);}
        @JavascriptInterface public boolean hasDocBiometric(String id,String salt){return docBiometricAvailable() && DocBiometrics.has(MainActivity.this,id,salt);}
        @JavascriptInterface public boolean beginDocBiometric(String operation,String id,String salt,String key){if(!docBiometricAvailable())return false;return DocBiometrics.begin(MainActivity.this,operation,id,salt,key);}
        @JavascriptInterface public String takeDocBiometricResult(){return android.os.Build.VERSION.SDK_INT>=30?DocBiometrics.take():"error";}
        @JavascriptInterface public void cancelDocBiometric(){if(android.os.Build.VERSION.SDK_INT>=30)DocBiometrics.cancel(MainActivity.this);}
        @JavascriptInterface public void removeDocBiometric(String id){if(android.os.Build.VERSION.SDK_INT>=30)DocBiometrics.remove(MainActivity.this,id);}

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

        @JavascriptInterface public String beginShareBatch(){
            try{cleanupShares();if(shareBatches.size()>=2)return "";String id=java.util.UUID.randomUUID().toString();ShareBatch b=new ShareBatch();b.dir=new File(shareRoot(),id);if(!b.dir.mkdirs())return "";shareBatches.put(id,b);return id;}catch(Exception e){return "";}
        }
        @JavascriptInterface public boolean beginShareFile(String id,String name,String mime,long size){
            ShareBatch b=shareBatches.get(id);if(b==null||size<1||size>SHARE_LIMIT||!("application/pdf".equals(mime)||"image/jpeg".equals(mime)))return false;
            synchronized(b){if(b.parts.size()>=20||b.expected+size>SHARE_LIMIT||(!b.parts.isEmpty()&&!b.parts.get(b.parts.size()-1).ready))return false;try{SharePart p=new SharePart();String n=sanitize(name,mime);n=n.replaceAll("[\\p{Cntrl}]","_");if(n.length()>100)n=n.substring(0,100);String ext="application/pdf".equals(mime)?".pdf":".jpg";if(!n.toLowerCase(java.util.Locale.ROOT).endsWith(ext))n+=ext;p.file=uniqueFile(b.dir,n);p.out=new FileOutputStream(p.file);p.expected=size;p.mime=mime;b.parts.add(p);b.expected+=size;return true;}catch(Exception e){abortShare(id);return false;}}
        }
        @JavascriptInterface public boolean appendShareChunk(String id,String data){ShareBatch b=shareBatches.get(id);if(b==null||data==null||data.length()>150000)return false;synchronized(b){try{SharePart p=b.parts.get(b.parts.size()-1);if(p.ready)return false;byte[] bytes=Base64.decode(data,Base64.DEFAULT);if(p.bytes+bytes.length>p.expected)throw new IllegalStateException("limit");p.out.write(bytes);p.bytes+=bytes.length;return true;}catch(Exception e){abortShare(id);return false;}}}
        @JavascriptInterface public boolean finishShareFile(String id){ShareBatch b=shareBatches.get(id);if(b==null)return false;synchronized(b){try{SharePart p=b.parts.get(b.parts.size()-1);if(p.ready||p.bytes!=p.expected)throw new IllegalStateException("length");p.out.flush();p.out.close();p.out=null;p.ready=true;return true;}catch(Exception e){abortShare(id);return false;}}}
        @JavascriptInterface public void cancelShareBatch(String id){abortShare(id);}
        @JavascriptInterface public boolean launchShareBatch(String id){
            ShareBatch b=shareBatches.get(id);if(b==null)return false;java.util.ArrayList<Uri> uris=new java.util.ArrayList<>();String mime;
            synchronized(b){if(b.parts.isEmpty())return false;mime=b.parts.get(0).mime;for(SharePart p:b.parts){if(!p.ready||!mime.equals(p.mime))return false;uris.add(new Uri.Builder().scheme("content").authority(getPackageName()+".share").appendPath(id).appendPath(p.file.getName()).build());}b.dir.setLastModified(System.currentTimeMillis());shareBatches.remove(id);}
            final String kind=mime;runOnUiThread(()->{try{Intent send=new Intent(uris.size()==1?Intent.ACTION_SEND:Intent.ACTION_SEND_MULTIPLE);send.setType(kind);if(uris.size()==1)send.putExtra(Intent.EXTRA_STREAM,uris.get(0));else send.putParcelableArrayListExtra(Intent.EXTRA_STREAM,uris);android.content.ClipData clip=android.content.ClipData.newRawUri("Markvacy",uris.get(0));for(int i=1;i<uris.size();i++)clip.addItem(new android.content.ClipData.Item(uris.get(i)));send.setClipData(clip);send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(Intent.createChooser(send,"Bagikan dokumen"));}catch(Exception e){clearShareDir(b.dir);toast("Tidak dapat membagikan file");}});return true;
        }

        @JavascriptInterface
        public boolean beginDownload(String id, String name, String mime) {
            return beginDownloadV2(id,name,mime,-1);
        }

        @JavascriptInterface
        public boolean beginDownloadV2(String id,String name,String mime,long expected) {
            return beginDownloadImpl(id,name,mime,expected,false);
        }

        @JavascriptInterface
        public boolean beginDownloadV3(String id,String name,String mime,long expected) {
            return expected>0&&beginDownloadImpl(id,name,mime,expected,true);
        }

        private boolean beginDownloadImpl(String id,String name,String mime,long expected,boolean tracked) {
            if(id==null||id.length()>100||sessions.size()>=4||sessions.containsKey(id)||expected==0||expected>100L*1024*1024||expected< -1){
                if(!tracked)reportDownload(false,sanitize(name,mime),mime,"Tidak dapat menyiapkan unduhan");
                return false;
            }
            Session part=new Session();
            try {
                part.name=sanitize(name,mime);
                part.mime=(mime==null||mime.isEmpty())?mimeFromName(part.name):mime;
                part.expected=expected;part.tracked=tracked;
                if(Build.VERSION.SDK_INT>=29){
                    ContentValues values=new ContentValues();
                    values.put(MediaStore.Downloads.DISPLAY_NAME,part.name);
                    values.put(MediaStore.Downloads.MIME_TYPE,part.mime);
                    values.put(MediaStore.Downloads.RELATIVE_PATH,Environment.DIRECTORY_DOWNLOADS);
                    values.put(MediaStore.Downloads.IS_PENDING,1);
                    part.uri=getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values);
                    if(part.uri==null)throw new IllegalStateException("insert null");
                    part.out=getContentResolver().openOutputStream(part.uri);
                }else{
                    File dir=Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                    if(!dir.exists())dir.mkdirs();
                    part.file=uniqueFile(dir,part.name);
                    part.name=part.file.getName();
                    part.out=new FileOutputStream(part.file);
                }
                if(part.out==null)throw new IllegalStateException("stream null");
                sessions.put(id,part);
                return true;
            }catch(Exception e){
                cleanupDownload(part);
                if(!part.tracked)reportDownload(false,part.name,part.mime,"Gagal menyiapkan unduhan");
                return false;
            }
        }

        @JavascriptInterface
        public boolean downloadChunk(String id,String base64) {
            Session part=sessions.get(id);
            if(part==null)return false;
            try {
                if(base64==null||base64.length()>(id.startsWith("legacy")?140000000:360000))throw new IllegalArgumentException("chunk size");
                byte[] data=Base64.decode(base64,Base64.DEFAULT);
                synchronized(part){
                    if(part.bytes+data.length>100L*1024*1024||(part.expected>=0&&part.bytes+data.length>part.expected))throw new IllegalStateException("size");
                    part.out.write(data);part.bytes+=data.length;
                }
                return true;
            }catch(Exception e){
                if(sessions.remove(id,part)){cleanupDownload(part);if(!part.tracked)reportDownload(false,part.name,part.mime,"Gagal menulis unduhan");}
                return false;
            }
        }

        @JavascriptInterface
        public void finishDownload(String id) {
            finishDownloadImpl(id);
        }

        @JavascriptInterface
        public boolean finishDownloadV3(String id) {
            Session part=sessions.get(id);
            return part!=null&&part.tracked&&finishDownloadImpl(id);
        }

        private boolean finishDownloadImpl(String id) {
            Session part=sessions.remove(id);
            if(part==null)return false; // preparation/write failure has already been reported
            try{
                synchronized(part){
                    if(part.bytes<=0||(part.expected>=0&&part.bytes!=part.expected))throw new IllegalStateException("incomplete");
                    part.out.flush();part.out.close();part.out=null;
                }
                Uri viewUri=part.uri;
                if(Build.VERSION.SDK_INT>=29&&part.uri!=null){
                    ContentValues values=new ContentValues();values.put(MediaStore.Downloads.IS_PENDING,0);
                    if(getContentResolver().update(part.uri,values,null,null)!=1)throw new IllegalStateException("not published");
                    try(Cursor row=getContentResolver().query(part.uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(row!=null&&row.moveToFirst())part.name=row.getString(0);}
                    catch(Exception ignored){}
                }else if(part.file!=null)viewUri=Uri.fromFile(part.file);
                if(!part.tracked)reportDownload(true,part.name,part.mime,null);
                notifySaved(part.name,part.mime,viewUri);
                return true;
            }catch(Exception e){
                cleanupDownload(part);
                if(!part.tracked)reportDownload(false,part.name,part.mime,"Gagal menyimpan file");
                return false;
            }
        }

        @JavascriptInterface
        public void failDownload(String id,String message) {
            Session part=sessions.remove(id);
            if(part!=null){
                cleanupDownload(part);
                if(!part.tracked)reportDownload(false,part.name,part.mime,"Unduhan gagal");
            }else if("x".equals(id)){toast("File unduhan tidak dapat dibaca");}
        }

        @JavascriptInterface
        public void failDownloadBeforeStart(String name) {
            reportDownload(false,sanitize(name,""),mimeFromName(name==null?"":name),"File unduhan tidak dapat dibaca");
        }

        // Legacy single-shot compatibility.
        @JavascriptInterface
        public void saveBase64(String name,String mime,String base64) {
            String id="legacy"+System.nanoTime();
            if(beginDownload(id,name,mime)&&downloadChunk(id,base64))finishDownload(id);
        }
    }

    private void cleanupDownload(Session part){
        synchronized(part){try{if(part.out!=null)part.out.close();}catch(Exception ignored){}part.out=null;}
        try{if(part.uri!=null)getContentResolver().delete(part.uri,null,null);if(part.file!=null)part.file.delete();}catch(Exception ignored){}
    }

    private static boolean documentMime(String mime){
        return "image/png".equals(mime)||"image/jpeg".equals(mime)||"image/webp".equals(mime)||"application/pdf".equals(mime)||"application/zip".equals(mime);
    }

    private boolean trustedWebPage(){
        if(web==null||web.getUrl()==null)return false;
        Uri uri=Uri.parse(web.getUrl());
        return "https".equals(uri.getScheme())&&"watermark.askstudio.web.id".equals(uri.getHost());
    }

    private void reportDownload(boolean success,String name,String mime,String error){
        final String safeName=name==null?"":name;
        final String fallback=success?"Tersimpan di Downloads: "+safeName:(error==null?"Unduhan gagal":error);
        runOnUiThread(()->{
            if(!documentMime(mime)||!trustedWebPage()){toast(fallback);return;}
            try{
                org.json.JSONObject payload=new org.json.JSONObject();
                payload.put("success",success);payload.put("name",safeName);payload.put("error",error==null?org.json.JSONObject.NULL:error);
                String js="(function(result){try{if(typeof window.markvacyNativeDownloadResult==='function'){window.markvacyNativeDownloadResult(result);return true;}}catch(e){}return false;})("+payload.toString()+")";
                web.evaluateJavascript(js,result->{if(!"true".equals(result))toast(fallback);});
            }catch(Exception e){toast(fallback);}
        });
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
            boolean quiet=documentMime(mime);String channel=quiet?"document-downloads":"downloads";
            if (Build.VERSION.SDK_INT >= 26) {
                nm.createNotificationChannel(new NotificationChannel(
                    channel, quiet?"Ekspor dokumen":"Unduhan", quiet?NotificationManager.IMPORTANCE_LOW:NotificationManager.IMPORTANCE_DEFAULT));
            }
            Intent view = new Intent(Intent.ACTION_VIEW);
            view.setDataAndType(uri, mime);
            view.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            PendingIntent pi = PendingIntent.getActivity(this, 0, view,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            android.app.Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new android.app.Notification.Builder(this, channel)
                : new android.app.Notification.Builder(this);
            if(quiet&&Build.VERSION.SDK_INT<26)b.setPriority(android.app.Notification.PRIORITY_LOW).setDefaults(0).setSound(null).setVibrate(null);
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
        "if(!AndroidBridge.beginDownloadV2(id,name||'watermark-dokumen',blob.type||'',blob.size))return;" +
        "blob.arrayBuffer().then(function(buf){var bytes=new Uint8Array(buf);var CH=262144;" +
        "function step(off){if(off>=bytes.length){AndroidBridge.finishDownload(id);return;}" +
        "var slice=bytes.subarray(off,Math.min(off+CH,bytes.length));var bin='';" +
        "for(var i=0;i<slice.length;i+=8192){bin+=String.fromCharCode.apply(null,slice.subarray(i,i+8192));}" +
        "if(!AndroidBridge.downloadChunk(id,btoa(bin)))return;setTimeout(function(){step(off+CH);},0);}" +
        "step(0);}).catch(function(err){AndroidBridge.failDownload(id,String(err&&err.message||err));});}" +
        "window.__wmSendBlob=send;" +
        "window.__wmSendBlobWithProgress=async function(blob,name,progress){var id='tracked'+Date.now()+Math.floor(Math.random()*1e6),total=blob.size,bytes=0,started=false,CH=262144;" +
        "function update(phase){try{if(typeof progress==='function')progress({bytes:bytes,total:total,phase:phase});}catch(e){}};" +
        "function pause(){return new Promise(function(resolve){setTimeout(resolve,0);});};" +
        "try{update('preparing');await pause();if(!AndroidBridge.beginDownloadV3(id,name||'watermark-dokumen',blob.type||'',total))throw new Error('Tidak dapat menyiapkan unduhan');started=true;" +
        "while(bytes<total){var slice=new Uint8Array(await blob.slice(bytes,Math.min(bytes+CH,total)).arrayBuffer()),bin='';" +
        "if(!slice.length)throw new Error('File unduhan tidak dapat dibaca');for(var i=0;i<slice.length;i+=8192)bin+=String.fromCharCode.apply(null,slice.subarray(i,i+8192));" +
        "if(!AndroidBridge.downloadChunk(id,btoa(bin)))throw new Error('Gagal menulis unduhan');bytes+=slice.length;update('writing');await pause();}" +
        "update('finalizing');await pause();if(!AndroidBridge.finishDownloadV3(id))throw new Error('Gagal menyimpan file');started=false;return {success:true,bytes:bytes,total:total};" +
        "}catch(e){if(started)AndroidBridge.failDownload(id,String(e&&e.message||e));throw e;}};" +
        "document.addEventListener('click',function(e){var t=e.target;var a=t&&t.closest?t.closest('a[download]'):null;if(!a)return;" +
        "var href=a.href||'';if(href.indexOf('blob:')===0){e.preventDefault();e.stopPropagation();" +
        "var b=blobs[href];if(b){send(b,a.download);}else{fetch(href).then(function(r){return r.blob();})" +
        ".then(function(bb){send(bb,a.download);}).catch(function(err){AndroidBridge.failDownloadBeforeStart(a.download);});}}" +
        "else if(href.indexOf('data:')===0){e.preventDefault();e.stopPropagation();" +
        "fetch(href).then(function(r){return r.blob();}).then(function(bb){send(bb,a.download);})" +
        ".catch(function(err){AndroidBridge.failDownloadBeforeStart(a.download);});}},true);})();";

    static boolean imageOnly(String[] acceptTypes){
        boolean any=false;
        if(acceptTypes==null)return false;
        for(String group:acceptTypes){if(group==null)continue;for(String raw:group.split(",")){
            String type=raw.trim().toLowerCase(java.util.Locale.ROOT);if(type.isEmpty())continue;
            if(!(type.startsWith("image/")||type.matches("\\.(jpg|jpeg|png|webp|gif|bmp|heic|heif|avif)")))return false;
            any=true;
        }}
        return any;
    }

    private boolean startChooser(Intent intent,int request){
        try{startActivityForResult(intent,request);return true;}catch(RuntimeException e){return false;}
    }

    private Intent documentChooser(boolean image,boolean backup,boolean multiple){
        Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType(image?"image/*":"*/*");
        if(!image&&!backup)intent.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"image/jpeg","image/png","image/webp","application/pdf"});
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,multiple);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        return intent;
    }

    private boolean launchImagePicker(boolean multiple){
        // The framework picker is also backported to supported older Android versions.
        try{
            Intent picker=new Intent(MediaStore.ACTION_PICK_IMAGES);picker.setType("image/*");
            picker.putExtra(Intent.EXTRA_LOCAL_ONLY,true);
            picker.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            if(multiple){
                int max=MAX_PICKED;
                if(Build.VERSION.SDK_INT>=33)max=Math.min(MAX_PICKED,MediaStore.getPickImagesMaxLimit());
                if(max<2)throw new IllegalStateException("photo picker limit");
                picker.putExtra(MediaStore.EXTRA_PICK_IMAGES_MAX,max);
            }
            if(startChooser(picker,FILE_CHOOSER))return true;
        }catch(RuntimeException|LinkageError ignored){}
        // Prefer a true gallery/media activity, not DocumentsUI (GET_CONTENT/OPEN_DOCUMENT).
        Intent gallery=new Intent(Intent.ACTION_PICK);
        gallery.setDataAndType(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,"image/*");
        gallery.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,multiple);
        gallery.putExtra(Intent.EXTRA_LOCAL_ONLY,true);
        gallery.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        if(startChooser(gallery,FILE_CHOOSER))return true;
        Intent galleryByType=new Intent(Intent.ACTION_PICK);
        galleryByType.setType("image/*");
        galleryByType.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,multiple);
        galleryByType.putExtra(Intent.EXTRA_LOCAL_ONLY,true);
        galleryByType.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        return startChooser(galleryByType,FILE_CHOOSER);
    }

    private File captureDirectory(){return new File(getCacheDir(),"markvacy-camera");}
    private void cleanupCaptures(){
        File[] files=captureDirectory().listFiles();
        if(files!=null)for(File f:files)if(f.isFile()&&f.getName().matches("[a-f0-9-]{36}\\.jpg")&&System.currentTimeMillis()-f.lastModified()>CAPTURE_TTL)f.delete();
    }
    private void resetCapture(boolean delete){
        if(captureUri!=null){try{revokeUriPermission(captureUri,Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);}catch(RuntimeException ignored){}}
        if(delete&&captureFile!=null)captureFile.delete();captureUri=null;captureFile=null;
    }
    private boolean launchCapture(){
        try{
            cleanupCaptures();File dir=captureDirectory();if(!dir.isDirectory()&&!dir.mkdirs())return false;
            File named=new File(dir,java.util.UUID.randomUUID()+".jpg");
            if(!named.createNewFile())return false;captureFile=named;
            captureUri=new Uri.Builder().scheme("content").authority(getPackageName()+".capture").appendPath(named.getName()).build();
            Intent intent=new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            intent.putExtra(MediaStore.EXTRA_OUTPUT,captureUri);intent.setClipData(android.content.ClipData.newRawUri("Markvacy",captureUri));
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            if(startChooser(intent,CAMERA_CHOOSER))return true;
        }catch(Exception ignored){}
        resetCapture(true);return false;
    }
    private void cancelChooser(String message){
        ValueCallback<Uri[]> callback=fileCallback;fileCallback=null;resetCapture(true);
        if(callback!=null)callback.onReceiveValue(null);
        if(message!=null)toast(message);
    }

    private void deliverChooser(Uri[] result){
        ValueCallback<Uri[]> callback=fileCallback;fileCallback=null;
        if(callback==null)return;
        if(result==null||result.length==0){callback.onReceiveValue(null);return;}
        // A renderer-side loading affordance can start before WebView reads URI contents.
        // Deliver once even if the renderer is busy or the old web version lacks the hook.
        java.util.concurrent.atomic.AtomicBoolean delivered=new java.util.concurrent.atomic.AtomicBoolean(false);
        Runnable deliver=()->{if(delivered.compareAndSet(false,true))callback.onReceiveValue(result);};
        if(!trustedWebPage()){deliver.run();return;}
        try{
            web.postDelayed(deliver,100);
            web.evaluateJavascript("if(typeof window.markvacyNativePickerReturned==='function')window.markvacyNativePickerReturned()",response->deliver.run());
        }catch(RuntimeException ignored){deliver.run();}
    }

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
                if(nativeContextMenu!=null)nativeContextMenu.closeNow();
                view.evaluateJavascript(HOOK, null);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                view.evaluateJavascript(HOOK, null);
                refreshSystemTheme();
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public void onPermissionRequest(PermissionRequest request) {
                runOnUiThread(()->{try{
                    if(!isAllowedCameraRequest(request)){request.deny();return;}
                    if(checkSelfPermission(Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED){
                        request.grant(new String[]{PermissionRequest.RESOURCE_VIDEO_CAPTURE});return;
                    }
                    if(pendingCameraPermission!=null){request.deny();return;}
                    pendingCameraPermission=request;
                    requestPermissions(new String[]{Manifest.permission.CAMERA},CAMERA_PERM);
                }catch(RuntimeException e){if(pendingCameraPermission==request)pendingCameraPermission=null;try{request.deny();}catch(RuntimeException ignored){}}});
            }
            @Override public void onPermissionRequestCanceled(PermissionRequest request) {
                if(pendingCameraPermission==request)pendingCameraPermission=null;
            }
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if(fileCallback!=null)cancelChooser(null);
                fileCallback=callback;
                boolean multiple=params.getMode()==FileChooserParams.MODE_OPEN_MULTIPLE;
                String[] types=params.getAcceptTypes();
                String source=consumeImportSource();
                boolean image="photo".equals(source)||"camera".equals(source)||(source==null&&imageOnly(types)),backup=false;
                boolean capture="camera".equals(source)||(source==null&&image&&params.isCaptureEnabled());
                if(types!=null)for(String type:types)if(type!=null&&(type.contains("markvacy")||type.contains("octet-stream")))backup=true;
                if(image&&capture){
                    if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED){
                        try{requestPermissions(new String[]{Manifest.permission.CAMERA},CAPTURE_CHOOSER_PERM);}catch(RuntimeException e){cancelChooser("Izin kamera tidak dapat diminta");}
                    }else if(!launchCapture())cancelChooser("Kamera tidak tersedia");
                }else if(image){
                    if(!launchImagePicker(multiple))cancelChooser("Galeri tidak tersedia. Gunakan Pilih File untuk mengimpor foto.");
                }else if(!startChooser(documentChooser(false,backup,multiple),FILE_CHOOSER)){
                    cancelChooser("Tidak ada aplikasi pemilih file");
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
        if(nativeContextMenu!=null)nativeContextMenu.closeNow();
        applySystemBars();
        refreshSystemTheme();
    }

    @Override
    protected void onResume() {
        super.onResume();
        try{cleanupShares();}catch(RuntimeException ignored){}
        applySystemBars();
        refreshSystemTheme();
        if("permission".equals(updateStatus)&&Build.VERSION.SDK_INT>=26&&getPackageManager().canRequestPackageInstalls())updateStatus="ready";
    }

    @Override protected void onPause(){
        if(nativeContextMenu!=null)nativeContextMenu.closeNow();
        NativeFrameProbe p=nativeFrameProbe;if(p!=null)p.stopOnMain();
        super.onPause();
    }

    private boolean isAllowedCameraRequest(PermissionRequest request){
        if(request==null)return false;Uri origin=request.getOrigin();
        if(origin==null||!"https".equals(origin.getScheme())||!"watermark.askstudio.web.id".equals(origin.getHost())||(origin.getPort()!=-1&&origin.getPort()!=443))return false;
        String[] resources=request.getResources();
        return resources!=null&&resources.length==1&&PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(resources[0]);
    }
    @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] grantResults){
        super.onRequestPermissionsResult(requestCode,permissions,grantResults);
        if(requestCode==CAPTURE_CHOOSER_PERM){
            if(fileCallback==null)return;
            if(grantResults.length==0||grantResults[0]!=PackageManager.PERMISSION_GRANTED)cancelChooser("Izin kamera tidak diberikan");
            else if(!launchCapture())cancelChooser("Kamera tidak tersedia");
            return;
        }
        if(requestCode!=CAMERA_PERM)return;PermissionRequest request=pendingCameraPermission;pendingCameraPermission=null;
        if(request==null)return;
        try{if(isAllowedCameraRequest(request)&&grantResults.length>0&&grantResults[0]==PackageManager.PERMISSION_GRANTED&&checkSelfPermission(Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED)request.grant(new String[]{PermissionRequest.RESOURCE_VIDEO_CAPTURE});else request.deny();}catch(RuntimeException ignored){}
    }
    @Override
    protected void onDestroy(){
        if(nativeContextMenu!=null)nativeContextMenu.closeNow();
        NativeFrameProbe p=nativeFrameProbe;if(p!=null)p.stopOnMain();nativeFrameProbe=null;
        if(android.os.Build.VERSION.SDK_INT>=30)DocBiometrics.cancel(this);
        if(pendingCameraPermission!=null){try{pendingCameraPermission.deny();}catch(RuntimeException ignored){}pendingCameraPermission=null;}
        if(fileCallback!=null)cancelChooser(null);
        super.onDestroy();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if(requestCode==CAMERA_CHOOSER){
            if(resultCode==RESULT_OK&&captureUri!=null&&captureFile!=null&&captureFile.length()>0){
                Uri result=captureUri;resetCapture(false);deliverChooser(new Uri[]{result});
            }else{resetCapture(true);deliverChooser(null);}
            return;
        }
        if(requestCode==FILE_CHOOSER&&fileCallback!=null){
            java.util.ArrayList<Uri> selected=new java.util.ArrayList<>();
            if(resultCode==RESULT_OK&&data!=null){
                if(data.getClipData()!=null){
                    int count=data.getClipData().getItemCount();
                    if(count>MAX_PICKED){cancelChooser("Maksimal 20 file sekali pilih");return;}
                    for(int i=0;i<count;i++){Uri uri=data.getClipData().getItemAt(i).getUri();if(uri==null||!"content".equals(uri.getScheme())){cancelChooser("File yang dipilih tidak dapat dibaca");return;}selected.add(uri);}
                }else if(data.getData()!=null){if(!"content".equals(data.getData().getScheme())){cancelChooser("File yang dipilih tidak dapat dibaca");return;}selected.add(data.getData());}
            }
            deliverChooser(selected.isEmpty()?null:selected.toArray(new Uri[0]));
        }
    }

    @Override
    public void onBackPressed() {
        if(nativeContextMenu!=null){nativeContextMenu.dismiss("",true);return;}
        if(web==null){super.onBackPressed();return;}
        web.evaluateJavascript("(typeof window.__tandaCloseTop==='function' && window.__tandaCloseTop())", result->{
            if("true".equals(result))return;
            if(web.canGoBack())web.goBack();else MainActivity.super.onBackPressed();
        });
    }

    private void nativeMenuResult(int token,String action){
        if(web!=null&&trustedWebPage()&&!isDestroyed())web.evaluateJavascript("window.markvacyNativeMenuResult&&window.markvacyNativeMenuResult("+token+","+org.json.JSONObject.quote(action)+")",null);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (web != null) web.saveState(outState);
    }
}

