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
import java.security.KeyStore
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Selects only a local Android DocumentsProvider tree; no network/cloud folder or broad storage permission. */
internal class SafDirectory(private val context: Context, private val tree: Uri) : VaultDirectory {
    private val resolver = context.contentResolver
    private val root = DocumentsContract.buildDocumentUriUsingTree(tree, documentId(tree))
    private val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, documentId(tree))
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
        fun documentId(uri: Uri): String = if (uri.pathSegments.size >= 4) DocumentsContract.getDocumentId(uri) else DocumentsContract.getTreeDocumentId(uri)
        fun grantUri(uri: Uri): Uri = DocumentsContract.buildTreeDocumentUri(uri.authority!!, DocumentsContract.getTreeDocumentId(uri))
        fun validate(uri: Uri) {
            require(uri.authority == "com.android.externalstorage.documents" && DocumentsContract.isTreeUri(uri)) {
                "Pilih folder lokal di penyimpanan HP atau kartu SD, bukan cloud."
            }
            val path = documentId(uri).substringAfter(':', "")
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
    override val passwordProtected get() = vault?.passwordProtected ?: true
    override val remembersDevice get() = preferences.contains("permanent_remembered")
    private val rememberAlias = "markvacy_permanent_remember_v1"
    private fun keyStore() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    private fun forgetLocal() {
        preferences.edit().remove("permanent_remembered").commit()
        runCatching { keyStore().deleteEntry(rememberAlias) }
    }
    private fun remember(v: PersistentVault) {
        val keyStore = keyStore()
        val localKey = (keyStore.getKey(rememberAlias, null) as? SecretKey) ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(rememberAlias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build())
        }.generateKey()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.ENCRYPT_MODE, localKey)
            updateAAD(v.identity!!.toByteArray(Charsets.UTF_8))
        }
        val raw = v.copyRecoveryKey()
        try {
            val wrapped = cipher.iv + cipher.doFinal(raw)
            check(preferences.edit().putString("permanent_remembered", Base64.encodeToString(wrapped, Base64.NO_WRAP)).commit())
        } finally { raw.fill(0) }
    }
    private fun remembered(identity: String): ByteArray? {
        val stored = preferences.getString("permanent_remembered", null) ?: return null
        return runCatching {
            val wrapped = Base64.decode(stored, Base64.NO_WRAP)
            require(wrapped.size == 60)
            val localKey = keyStore().getKey(rememberAlias, null) as SecretKey
            Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.DECRYPT_MODE, localKey, GCMParameterSpec(128, wrapped, 0, 12))
                updateAAD(identity.toByteArray(Charsets.UTF_8))
            }.doFinal(wrapped, 12, wrapped.size - 12)
        }.getOrElse { forgetLocal(); null }
    }
    override suspend fun forgetRememberedDevice() = withContext(Dispatchers.IO) { forgetLocal() }
    /** Accept Documents once, then access only the dedicated child directory. */
    private fun dedicated(uri: Uri): Uri {
        if (!SafDirectory.documentId(uri).substringAfter(':').equals("Documents", true)) return uri
        if (PersistentVault.HEADER in SafDirectory(activity, uri).names()) return uri // existing 2.0.1 location
        val resolver = activity.contentResolver
        val id = SafDirectory.documentId(uri)
        val childId = resolver.query(DocumentsContract.buildChildDocumentsUriUsingTree(uri, id),
            arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE), null, null, null)?.use { c ->
            var found: String? = null
            while (c.moveToNext()) if (c.getString(1).equals("Markvacy", true)) {
                require(found == null && c.getString(2) == Document.MIME_TYPE_DIR) { "Nama Markvacy sudah digunakan." }
                found = c.getString(0)
            }
            found
        } ?: run {
            require(preferences.getString("permanent_id", null) == null) { "Pilih kembali folder koleksi yang sama." }
            val child = DocumentsContract.createDocument(resolver, DocumentsContract.buildDocumentUriUsingTree(uri, id),
                Document.MIME_TYPE_DIR, "Markvacy") ?: error("Folder Markvacy gagal dibuat.")
            require(resolver.query(child, arrayOf(Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { it.moveToFirst() && it.getString(0) == "Markvacy" } == true)
            DocumentsContract.getDocumentId(child)
        }
        return DocumentsContract.buildDocumentUriUsingTree(uri, childId)
    }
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
        return PermanentLocation(SafDirectory.documentId(uri).substringAfter(':').substringAfterLast('/'), existing, !existing || PersistentVault.requiresPassword(SafDirectory(activity, uri)))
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
                DocumentsContract.buildDocumentUri("com.android.externalstorage.documents",
                    preferences.getString("permanent_uri", null)?.let { runCatching { SafDirectory.documentId(Uri.parse(it)) }.getOrNull() } ?: "primary:Documents"))
            picker.launch(intent)
            wait.await()
        } finally { pending = null } ?: return null
        return withContext(Dispatchers.IO) {
            SafDirectory.validate(uri)
            val resolver = activity.contentResolver
            resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            try { val target = dedicated(uri); inspect(target).also { selected = target } }
            catch (e: Throwable) {
                if (uri != preferences.getString("permanent_uri", null)?.let { SafDirectory.grantUri(Uri.parse(it)) }) runCatching {
                    resolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                }
                throw e
            }
        }
    }
    override suspend fun autoUnlockLocation(progress: (String) -> Unit): Boolean = mutex.withLock {
        withContext(Dispatchers.IO) {
            val uri = selected ?: return@withContext false
            val loc = inspect(uri)
            if (!loc.existing) return@withContext false
            if (!loc.requiresPassword) { openSelected(null, false, null, progress); return@withContext true }
            val id = preferences.getString("permanent_id", null) ?: return@withContext false
            val key = remembered(id) ?: return@withContext false
            try {
                openSelected(null, true, key, progress)
                true
            } catch (e: Exception) {
                forgetLocal()
                false // prompt for recovery password; never downgrade or initialize
            } finally { key.fill(0) }
        }
    }
    override suspend fun unlockLocation(password: String?, rememberDevice: Boolean, progress: (String) -> Unit): Unit = mutex.withLock {
        withContext(Dispatchers.IO) { openSelected(password, rememberDevice, null, progress) }
    }
    private fun openSelected(password: String?, rememberDevice: Boolean, key: ByteArray?, progress: (String) -> Unit) {
        val uri = selected ?: error("Pilih folder penyimpanan terlebih dahulu.")
        val legacy = preferences.getString("workspace_v1", null)
        val expected = preferences.getString("permanent_id", null)
        scratch.listFiles()?.filter { it.name.endsWith(".restore") }?.forEach { it.delete() }
        val v = PersistentVault(SafDirectory(activity, uri), { asset ->
            val folder = if (asset.endsWith(".vault")) "markvacy-vault" else "markvacy-pages"
            File(File(activity.filesDir, folder), asset)
        }, scratch)
        try {
            v.open(password, legacy, expected, WorkspaceCodec.encode(Workspace().addSamples()), progress, key)
            check(preferences.edit().putString("permanent_uri", uri.toString())
                .putString("permanent_id", v.identity!!).remove("workspace_v1").commit()) { "Lokasi penyimpanan gagal disimpan. Coba lagi." }
            if (v.passwordProtected && rememberDevice) {
                if (key == null) runCatching { remember(v) }.onFailure { forgetLocal() }
            } else forgetLocal()
            vault?.close(); vault = v
        } catch (e: Throwable) { v.close(); throw e }
    }
    override suspend fun read(): String = mutex.withLock { withContext(Dispatchers.IO) { vault?.read() ?: error("Koleksi belum terbuka.") } }
    override suspend fun write(value: String): Unit = mutex.withLock { withContext(Dispatchers.IO) {
        try { (vault ?: error("Koleksi belum terbuka.")).commit(value) } catch (e: Exception) {
            throw IllegalStateException("Perubahan belum dapat dipastikan tersimpan. Tutup dan buka kembali Markvacy.", e)
        }
    } }
    override fun close() { vault?.close(); vault = null }
}
