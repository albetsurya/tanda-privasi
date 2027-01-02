package id.askstudio.markvacy

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import markvacy.*
import java.io.*
import java.util.UUID

/** Selects only a local Android DocumentsProvider tree; no network/cloud folder or broad storage permission. */
internal class SafDirectory(private val context: Context, private val tree: Uri) : VaultDirectory {
    private val resolver = context.contentResolver
    private val root = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
    private val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
    private var snapshot: MutableMap<String, Uri>? = null
    private fun refresh(): MutableMap<String, Uri> {
        val result = linkedMapOf<String, Uri>()
        val cursor = resolver.query(children, arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME), null, null, null)
            ?: error("Folder penyimpanan tidak dapat dibaca.")
        cursor.use {
            while (it.moveToNext()) {
                val id = it.getString(0); val name = it.getString(1)
                check(result.put(name, DocumentsContract.buildDocumentUriUsingTree(tree, id)) == null) { "Nama berkas duplikat di folder penyimpanan." }
            }
        }
        snapshot = result
        return result
    }
    private fun entries() = snapshot ?: refresh()
    override fun names() = refresh().keys.toSet()
    override fun read(name: String): InputStream = resolver.openInputStream(entries()[name] ?: error("Berkas koleksi tidak ditemukan.")) ?: error("Berkas koleksi tidak dapat dibuka.")
    private fun readUri(uri: Uri): InputStream = resolver.openInputStream(uri) ?: error("Berkas tidak dapat diverifikasi.")
    override fun publish(name: String, write: (OutputStream) -> Unit, verify: (InputStream) -> Unit) {
        check(name !in entries()) { "Berkas sudah ada; buka ulang koleksi." }
        var temp: Uri? = DocumentsContract.createDocument(resolver, root, "application/octet-stream", "pending-" + UUID.randomUUID() + ".mkv")
            ?: error("Ruang penyimpanan tidak dapat ditulis.")
        try {
            val uri = temp!!
            val fd = resolver.openFileDescriptor(uri, "w") ?: error("Berkas tidak dapat ditulis.")
            android.os.ParcelFileDescriptor.AutoCloseOutputStream(fd).use { out -> write(out); out.flush(); out.fd.sync() }
            readUri(uri).use(verify)
            check(name !in entries()) { "Koleksi berubah saat menyimpan." }
            val published = DocumentsContract.renameDocument(resolver, uri, name)
                ?: error("Folder tidak mendukung penyimpanan atomik.")
            temp = null
            val actualName = resolver.query(published, arrayOf(Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { if(it.moveToFirst()) it.getString(0) else null }
            check(actualName == name) { "Nama berkas yang disimpan tidak sesuai." }
            entries()[name] = published
            readUri(published).use(verify)
        } finally { temp?.let { runCatching { DocumentsContract.deleteDocument(resolver, it) } } }
    }
    override fun delete(name: String) {
        entries()[name]?.let { check(DocumentsContract.deleteDocument(resolver, it)); entries().remove(name) }
    }
    companion object {
        fun validate(uri: Uri) {
            require(uri.authority == "com.android.externalstorage.documents" && DocumentsContract.isTreeUri(uri)) {
                "Pilih folder lokal di penyimpanan HP atau kartu SD, bukan cloud."
            }
            val path = DocumentsContract.getTreeDocumentId(uri).substringAfter(':', "")
            require(path.isNotBlank() && !path.equals("Download", true) && !path.equals("Android", true) && !path.startsWith("Android/", true)) {
                "Buat folder khusus, misalnya Documents/Markvacy."
            }
        }
    }
}

internal class AndroidPermanentStore(private val activity: MainActivity) : PermanentWorkspaceStore, AutoCloseable {
    private val preferences = activity.getSharedPreferences("markvacy_native_preview", Context.MODE_PRIVATE)
    private val mutex = Mutex()
    private var pending: CompletableDeferred<Uri?>? = null
    private var selected: Uri? = null
    private var vault: PersistentVault? = null
    private val scratch = File(activity.filesDir, "markvacy-vault-tmp").apply { mkdirs() }
    private val picker = activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        pending?.complete(if (result.resultCode == android.app.Activity.RESULT_OK) result.data?.data else null)
    }
    private fun inspect(uri: Uri): PermanentLocation {
        SafDirectory.validate(uri)
        val names = SafDirectory(activity, uri).names()
        val existing = PersistentVault.HEADER in names
        require(existing || names.isEmpty()) { "Folder harus kosong atau berisi koleksi Markvacy." }
        require(preferences.getString("permanent_id", null) == null || existing) { "Pilih kembali folder koleksi yang sama." }
        return PermanentLocation(DocumentsContract.getTreeDocumentId(uri).substringAfter(':').substringAfterLast('/'), existing)
    }
    override suspend fun knownLocation(): PermanentLocation? = withContext(Dispatchers.IO) {
        val uri = preferences.getString("permanent_uri", null)?.let(Uri::parse) ?: return@withContext null
        inspect(uri).also { selected = uri }
    }
    override suspend fun chooseLocation(): PermanentLocation? {
        val wait = CompletableDeferred<Uri?>(); pending = wait
        val uri = try {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            if (android.os.Build.VERSION.SDK_INT >= 26) intent.putExtra(DocumentsContract.EXTRA_INITIAL_URI,
                DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:Documents"))
            picker.launch(intent)
            wait.await()
        } finally { pending = null } ?: return null
        return withContext(Dispatchers.IO) {
            SafDirectory.validate(uri)
            val resolver = activity.contentResolver
            resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            try { inspect(uri).also { selected = uri } }
            catch (e: Throwable) {
                if (uri.toString() != preferences.getString("permanent_uri", null)) runCatching {
                    resolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                }
                throw e
            }
        }
    }
    override suspend fun unlockLocation(password: String, progress: (String) -> Unit): Unit = mutex.withLock {
        withContext(Dispatchers.IO) {
            val uri = selected ?: error("Pilih folder penyimpanan terlebih dahulu.")
            val legacy = preferences.getString("workspace_v1", null)
            val expected = preferences.getString("permanent_id", null)
            scratch.listFiles()?.filter { it.name.endsWith(".restore") }?.forEach { it.delete() }
            val v = PersistentVault(SafDirectory(activity, uri), { key ->
                val folder = if (key.endsWith(".vault")) "markvacy-vault" else "markvacy-pages"
                File(File(activity.filesDir, folder), key)
            }, scratch)
            try {
                // Old metadata/assets remain untouched until canonical storage is authenticated and complete.
                v.open(password, legacy, expected, WorkspaceCodec.encode(Workspace().addSamples()), progress)
                check(preferences.edit().putString("permanent_uri", uri.toString())
                    .putString("permanent_id", v.identity!!).remove("workspace_v1").commit()) { "Lokasi penyimpanan gagal disimpan. Coba lagi." }
                vault?.close(); vault = v
            } catch (e: Throwable) { v.close(); throw e }
        }
    }
    override suspend fun read(): String = mutex.withLock { withContext(Dispatchers.IO) { vault?.read() ?: error("Koleksi belum terbuka.") } }
    override suspend fun write(value: String): Unit = mutex.withLock { withContext(Dispatchers.IO) {
        try { (vault ?: error("Koleksi belum terbuka.")).commit(value) } catch (e: Exception) {
            throw IllegalStateException("Perubahan belum dapat dipastikan tersimpan. Tutup dan buka kembali Markvacy.", e)
        }
    } }
    override fun close() { vault?.close(); vault = null }
}
