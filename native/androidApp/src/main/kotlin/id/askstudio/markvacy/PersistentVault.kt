package id.askstudio.markvacy

import java.io.*
import java.security.SecureRandom
import java.util.UUID
import markvacy.WorkspaceCodec

/** The directory is the canonical store. Internal files are only a regenerable working cache. */
internal interface VaultDirectory {
    fun names(): Set<String>
    fun read(name: String): InputStream
    /** Publish a new name, never replace; verify staging bytes before renaming. */
    fun publish(name: String, write: (OutputStream) -> Unit, verify: (InputStream) -> Unit)
    fun delete(name: String)
}

internal class PersistentVault(
    private val dir: VaultDirectory,
    private val cacheFile: (String) -> File,
    private val scratch: File
) : AutoCloseable {
    companion object {
        const val HEADER = "markvacy-vault.key"
        private val openMagic = "MKVOPEN1".toByteArray(Charsets.US_ASCII)
        private fun headerBytes(dir: VaultDirectory): ByteArray = dir.read(HEADER).use { input ->
            val bytes = ByteArrayOutputStream()
            val buffer = ByteArray(85)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                require(n > 0 && bytes.size() + n <= 84) { "Kunci koleksi tidak valid." }
                bytes.write(buffer, 0, n)
            }
            bytes.toByteArray().also { b ->
                require((b.size == 84 && b.copyOfRange(0, 8).contentEquals(NativeCrypto.magic)) ||
                    (b.size == 40 && b.copyOfRange(0, 8).contentEquals(openMagic))) { "Kunci koleksi tidak valid." }
            }
        }
        fun requiresPassword(dir: VaultDirectory): Boolean = headerBytes(dir).size == 84
        private val indexPattern = Regex("index-[0-9]{19}\\.mkv")
        private val objectPattern = Regex("object-[a-f0-9]{32}\\.mkv")
        private val cachePattern = Regex("[a-f0-9]{32}\\.(png|vault)")
        private const val maxAsset = 110L * 1024 * 1024
        private const val maxIndex = 16L * 1024 * 1024
    }
    private data class Record(val name: String, val proof: FileProof)
    private data class Index(val generation: Long, val raw: String, val records: Map<String, Record>)
    private var cipher: VaultCipher? = null
    private var current: Index? = null
    private var blocked = false
    var passwordProtected: Boolean = true
        private set
    fun copyRecoveryKey(): ByteArray { check(isOpen && passwordProtected); return cipher!!.copyKey() }
    var identity: String? = null
        private set
    val isOpen get() = cipher != null && current != null && !blocked
    private fun name(generation: Long) = "index-" + generation.toString().padStart(19, '0') + ".mkv"
    private fun latest(names: Set<String>) = names.filter(indexPattern::matches).maxOrNull()
    private fun assets(raw: String): Set<String> {
        val w = WorkspaceCodec.decode(raw)
        val docs = w.folders.flatMap { it.documents } + w.trash
        return (docs.flatMap { it.assets + it.sourceAssets }.map { it.key + ".png" } +
            docs.mapNotNull { it.lockedKey?.plus(".vault") }).toSet().also {
            require(it.all(cachePattern::matches))
        }
    }
    private fun makeIndex(value: Index): ByteArray {
        val out = ByteArrayOutputStream()
        DataOutputStream(out).use { d ->
            d.writeInt(1); d.writeLong(value.generation)
            val raw = value.raw.toByteArray(Charsets.UTF_8)
            d.writeInt(raw.size); d.write(raw)
            d.writeInt(value.records.size)
            value.records.toSortedMap().forEach { (key, record) ->
                d.writeUTF(key); d.writeUTF(record.name); d.writeLong(record.proof.size); d.writeUTF(record.proof.sha256)
            }
        }
        return out.toByteArray().also { require(it.size.toLong() <= maxIndex) }
    }
    private fun parseIndex(bytes: ByteArray, generation: Long): Index {
        val d = DataInputStream(ByteArrayInputStream(bytes))
        require(d.readInt() == 1 && d.readLong() == generation)
        val len = d.readInt(); require(len in 2..4_000_000 && len <= d.available())
        val raw = ByteArray(len).also(d::readFully).toString(Charsets.UTF_8)
        val required = assets(raw)
        val count = d.readInt(); require(count == required.size)
        val records = linkedMapOf<String, Record>()
        repeat(count) {
            val key = d.readUTF(); val obj = d.readUTF(); val size = d.readLong(); val sha = d.readUTF()
            require(key in required && key !in records && objectPattern.matches(obj))
            require(size in 1..maxAsset && sha.matches(Regex("[a-f0-9]{64}")))
            records[key] = Record(obj, FileProof(size, sha))
        }
        require(records.keys == required && records.values.map { it.name }.toSet().size == count && d.read() == -1)
        return Index(generation, raw, records)
    }
    private fun encryptPublish(name: String, source: () -> InputStream, proof: FileProof) {
        dir.publish(name, write = { out -> source().use { cipher!!.encrypt(name, it, out) } }, verify = { input ->
            check(cipher!!.decrypt(name, input, NullOutput, proof.size) == proof) { "Verifikasi berkas gagal." }
        })
    }
    private fun readIndex(filename: String): Index {
        val gen = filename.removePrefix("index-").removeSuffix(".mkv").toLong()
        val output = ByteArrayOutputStream()
        dir.read(filename).use { cipher!!.decrypt(filename, it, output, maxIndex) }
        return parseIndex(output.toByteArray(), gen)
    }
    /**
     * Protected headers retain the 2.0.1 format. Open-mode headers keep the random
     * integrity key beside the archive: no independent confidentiality is promised.
     * Never change an existing archive's protection mode merely by opening it.
     */
    fun open(password: String?, legacy: String?, expectedIdentity: String?, initial: String, progress: (String) -> Unit, rememberedKey: ByteArray? = null): String {
        close(); blocked = false
        val names = dir.names()
        val wrapped: ByteArray
        val key: ByteArray
        if (HEADER in names) {
            wrapped = headerBytes(dir)
            passwordProtected = wrapped.size == 84
            val id = wrapped.inputStream().proof().sha256
            require(expectedIdentity == null || expectedIdentity == id) { "Folder ini bukan koleksi yang sebelumnya terhubung." }
            key = if (passwordProtected) {
                if (rememberedKey != null) {
                    require(expectedIdentity == id && password == null && rememberedKey.size == 32)
                    rememberedKey.copyOf()
                } else {
                    require(password != null && password.isNotEmpty()) { "Koleksi ini masih memerlukan kata sandi." }
                    val (legacyEnvelope, unpacked) = NativeCrypto.open(wrapped, password)
                    require(!legacyEnvelope && unpacked.size == 32) { "Kunci koleksi tidak valid." }
                    unpacked
                }
            } else {
                require(password == null && rememberedKey == null) { "Koleksi ini tidak menggunakan kata sandi." }
                wrapped.copyOfRange(8, 40)
            }
        } else {
            require(expectedIdentity == null && names.isEmpty() && rememberedKey == null) { "Pilih folder Markvacy yang benar atau folder kosong." }
            passwordProtected = password != null
            if (password != null) require(password.length >= 8) { "Gunakan minimal 8 karakter." }
            key = ByteArray(32).also(SecureRandom()::nextBytes)
            wrapped = if (password != null) NativeCrypto.seal(key, password, minimumPasswordLength = 8) else openMagic + key
            try {
                dir.publish(HEADER, { it.write(wrapped) }, { input ->
                    check(input.readBytes().contentEquals(wrapped)) { "Kunci gagal diverifikasi." }
                })
            } catch (e: Throwable) { key.fill(0); throw e }
        }
        try {
            val id = wrapped.inputStream().proof().sha256
            require(expectedIdentity == null || expectedIdentity == id) { "Folder ini bukan koleksi yang sebelumnya terhubung." }
            identity = id; cipher = VaultCipher(key)
            val filename = latest(dir.names())
            if (filename == null) {
                require(HEADER !in names && expectedIdentity == null) { "Indeks koleksi hilang. Jangan membuat koleksi baru di folder ini. Pilih folder baru untuk migrasi." }
                val raw = legacy ?: initial
                current = Index(0, raw, emptyMap())
                commit(raw, progress)
            } else {
                val index = readIndex(filename)
                require(expectedIdentity != null || legacy == null || legacy == index.raw) {
                    "Folder berisi koleksi lain. Pilih folder kosong untuk memigrasikan koleksi lama."
                }
                hydrate(index, progress)
                current = index
                collect(index)
            }
            return current!!.raw
        } catch (e: Throwable) { key.fill(0); close(); throw e }
        finally { wrapped.fill(0) }
    }
    private fun hydrate(index: Index, progress: (String) -> Unit) {
        val names = dir.names()
        require(index.records.values.all { it.name in names }) { "Berkas koleksi tidak lengkap." }
        val staged = mutableListOf<Pair<File, File>>()
        try {
            index.records.entries.forEachIndexed { i, (key, record) ->
                progress("Memeriksa berkas ${i + 1} dari ${index.records.size}…")
                val dest = cacheFile(key)
                val good = dest.isFile && dest.length() == record.proof.size &&
                    dest.inputStream().use { it.proof() } == record.proof
                if (good) {
                    // Authenticate the authoritative copy too. Never rely on a stale private cache.
                    dir.read(record.name).use { check(cipher!!.decrypt(record.name, it, NullOutput, record.proof.size) == record.proof) }
                } else {
                    val stage = File(scratch, UUID.randomUUID().toString() + ".restore")
                    staged += stage to dest
                    FileOutputStream(stage).use { out ->
                        dir.read(record.name).use { check(cipher!!.decrypt(record.name, it, out, record.proof.size) == record.proof) }
                        out.fd.sync()
                    }
                }
            }
            staged.forEach { (stage, dest) ->
                dest.parentFile?.mkdirs()
                // Same private volume; atomic replace. All staged bytes authenticated first.
                check(stage.renameTo(dest)) { "Cache koleksi gagal dipulihkan." }
            }
        } finally { staged.forEach { it.first.delete() } }
    }
    fun read(): String { check(isOpen) { "Koleksi belum terbuka." }; return current!!.raw }
    fun commit(raw: String, progress: (String) -> Unit = {}) {
        check(!blocked && cipher != null && current != null) { "Buka ulang koleksi untuk melanjutkan." }
        val previous = current!!
        val names = dir.names()
        require(latest(names) == if (previous.generation == 0L) null else name(previous.generation)) {
            "Koleksi berubah di luar aplikasi. Buka ulang sebelum menyimpan."
        }
        val required = assets(raw)
        val records = linkedMapOf<String, Record>()
        try {
            required.forEachIndexed { i, key ->
                val cached = cacheFile(key)
                val old = previous.records[key]
                if (old != null) {
                    check(old.name in names && cached.isFile && cached.length() == old.proof.size) { "Berkas koleksi hilang." }
                    records[key] = old
                } else {
                    require(cached.isFile && cached.length() in 1..maxAsset) { "Berkas dokumen belum lengkap." }
                    progress("Menyimpan berkas ${i + 1} dari ${required.size}…")
                    val proof = cached.inputStream().use { it.proof() }
                    val obj = "object-" + UUID.randomUUID().toString().replace("-", "") + ".mkv"
                    encryptPublish(obj, { cached.inputStream() }, proof)
                    records[key] = Record(obj, proof)
                }
            }
            val next = Index(Math.addExact(previous.generation, 1L), raw, records)
            val bytes = makeIndex(next)
            val filename = name(next.generation)
            progress("Memverifikasi koleksi…")
            encryptPublish(filename, { bytes.inputStream() }, bytes.inputStream().proof())
            // Publication has completed. Fail closed on ambiguous provider errors.
            check(latest(dir.names()) == filename && readIndex(filename) == next)
            current = next
            collect(next)
        } catch (e: Throwable) {
            // Never acknowledge a partial mutation. Reopen from authoritative manifest to reconcile.
            blocked = true
            throw e
        }
    }
    private fun collect(index: Index) {
        // Best effort only after a verified new commit. Never remove unrelated files.
        val keep = index.records.values.map { it.name }.toSet() + name(index.generation)
        runCatching {
            val names = dir.names()
            if(latest(names) != name(index.generation)) return@runCatching
            names.filter { (indexPattern.matches(it) || objectPattern.matches(it)) && it !in keep }
                .forEach { runCatching { dir.delete(it) } }
        }
    }
    override fun close() { cipher?.close(); cipher = null; current = null; identity = null }
    private object NullOutput : OutputStream() {
        override fun write(b: Int) {}
        override fun write(b: ByteArray, off: Int, len: Int) {}
    }
}
