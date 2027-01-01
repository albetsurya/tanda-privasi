package markvacy

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable enum class ThemeMode { System, Light, Dark }
@Serializable enum class CollectionLayout { List, Grid }
@Serializable data class SampleDocument(val id: Long, val name: String, val pages: Int)
@Serializable data class Folder(val id: Long, val name: String, val tone: Int, val documents: List<SampleDocument> = emptyList(), val sample: Boolean = false)
@Serializable data class Workspace(
    val schema: Int = 1,
    val nextId: Long = 1,
    val folders: List<Folder> = emptyList(),
    val theme: ThemeMode = ThemeMode.System,
    val layout: CollectionLayout = CollectionLayout.List
) {
    fun validated(): Workspace {
        require(schema == 1) { "Format koleksi belum didukung." }
        val ids = folders.flatMap { listOf(it.id) + it.documents.map(SampleDocument::id) }
        require(ids.all { it > 0 && it < nextId } && ids.toSet().size == ids.size && nextId > 0) { "Data koleksi tidak valid." }
        require(folders.map { it.name.lowercase() }.distinct().size == folders.size) { "Nama folder duplikat." }
        require(folders.size <= 1000 && folders.all { it.name.isNotBlank() && it.name.length <= 80 && it.tone in 0..2 && it.documents.all { d -> d.pages > 0 && d.name.isNotBlank() } }) { "Data koleksi tidak valid." }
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
    fun removeFolders(ids: Set<Long>): Workspace = copy(folders = folders.filterNot { it.id in ids })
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
interface PlatformServices {
    val motionEnabled: Boolean
    val frameProbeAvailable: Boolean
    fun setAppearance(dark: Boolean) {}
    fun startFrameProbe()
    fun finishFrameProbe(): String
    fun copyText(text: String)
}
