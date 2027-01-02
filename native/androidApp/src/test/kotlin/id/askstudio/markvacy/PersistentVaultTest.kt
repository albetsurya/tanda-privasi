package id.askstudio.markvacy

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.*
import markvacy.*

class PersistentVaultTest {
    @get:Rule val temp = TemporaryFolder()
    private val password = "kata sandi koleksi aman"
    private class Directory(private val root: File) : VaultDirectory {
        var failIndex = false
        var failAfterPublish = false
        var publications = 0
        override fun names() = root.list()!!.toSet()
        override fun read(name: String) = File(root, name).inputStream()
        override fun publish(name: String, write: (OutputStream) -> Unit, verify: (InputStream) -> Unit) {
            check(name !in names())
            val stage = File.createTempFile("stage", ".tmp", root)
            try {
                stage.outputStream().use(write)
                stage.inputStream().use(verify)
                if (failIndex && name.startsWith("index-")) error("simulated interruption")
                check(stage.renameTo(File(root, name)))
                publications++
                if (failAfterPublish && name.startsWith("index-")) error("simulated lost acknowledgement")
            } finally { stage.delete() }
        }
        override fun delete(name: String) { check(File(root,name).delete()) }
    }
    private val asset = PageAsset("a".repeat(32), 10, 10)
    private val original = PageAsset("b".repeat(32), 10, 10)
    private val locked = "c".repeat(32)
    private fun raw(): String {
        val w = Workspace(nextId=6, folders=listOf(Folder(1,"Identitas privat",0,listOf(
            SampleDocument(2,"KTP synthetic",1,SampleWatermark(purpose="Verifikasi",recipient="PT Contoh"),listOf(asset),listOf(original),favorite=true),
            SampleDocument(3,"Terkunci",1,lockedKey=locked)
        )),Folder(4,"Kosong",2)),trash=listOf(SampleDocument(5,"Terhapus",1,assets=listOf(asset),deletedFrom=1)),theme=ThemeMode.Dark,layout=CollectionLayout.Grid,uiFontSize=85,uiFontWeight=50)
        return WorkspaceCodec.encode(w)
    }
    private fun seed(cache: File) {
        File(cache,asset.key+".png").writeBytes(ByteArray(2_500_001){(it%251).toByte()})
        File(cache,original.key+".png").writeText("ORIGINAL SYNTHETIC")
        File(cache,locked+".vault").writeText("LOCKED SYNTHETIC")
    }
    private fun vault(dir: Directory, cache: File, scratch: File) =
        PersistentVault(dir,{File(cache,it)},scratch)

    @Test fun migrationReinstallAndFullFolderMetadataRoundTrip() {
        val shared=temp.newFolder();val cache=temp.newFolder();val scratch=temp.newFolder()
        val d=Directory(shared);seed(cache)
        val originalFiles=cache.listFiles()!!.associate { it.name to it.readBytes() }
        val legacy=raw()
        val v=vault(d,cache,scratch)
        assertEquals(legacy,v.open(password,legacy,null,legacy,{ }))
        val identity=v.identity
        assertEquals(legacy,v.read())
        assertEquals(5,d.publications) // wrapped key + 3 objects + index
        assertTrue(shared.listFiles()!!.none { it.readBytes().toString(Charsets.ISO_8859_1).contains("Identitas privat") })
        val next=WorkspaceCodec.encode(WorkspaceCodec.decode(legacy).renameFolder(1,"Identitas baru"))
        v.commit(next)
        assertEquals(6,d.publications) // Only index on metadata changes
        v.close()
        val clean=temp.newFolder()
        val reopened=vault(d,clean,scratch)
        assertEquals(next,reopened.open(password,null,null,legacy,{ }))
        assertEquals(identity,reopened.identity)
        originalFiles.forEach { (name,bytes) -> assertArrayEquals(bytes,File(clean,name).readBytes()) }
        val w=WorkspaceCodec.decode(reopened.read())
        assertEquals("Identitas baru",w.folders.first().name)
        assertEquals("Kosong",w.folders.last().name)
        assertEquals(1,w.trash.size); assertEquals(85,w.uiFontSize); assertEquals(50,w.uiFontWeight)
        assertEquals("PT Contoh",w.folders.first().documents.first().watermark.recipient)
        reopened.close()
    }
    @Test fun wrongPasswordTamperAndMissingIndexFailClosed() {
        val shared=temp.newFolder();val cache=temp.newFolder();val scratch=temp.newFolder()
        val d=Directory(shared);seed(cache);val raw=raw()
        vault(d,cache,scratch).use { it.open(password,raw,null,raw,{ }) }
        val before=d.names()
        val clean=temp.newFolder()
        assertTrue(runCatching { vault(d,clean,scratch).open("kata sandi salah!",null,null,raw,{}) }.isFailure)
        assertTrue(clean.list()!!.isEmpty());assertEquals(before,d.names())
        val blob=shared.listFiles()!!.first{it.name.startsWith("object-")}
        val bytes=blob.readBytes();blob.writeBytes(bytes.copyOf(bytes.size-1))
        assertTrue(runCatching { vault(d,clean,scratch).open(password,null,null,raw,{}) }.isFailure)
        assertTrue(clean.list()!!.isEmpty())
        blob.writeBytes(bytes)
        shared.listFiles()!!.first{it.name.startsWith("index-")}.delete()
        assertTrue(runCatching { vault(d,clean,scratch).open(password,null,null,raw,{}) }.isFailure)
        assertFalse(d.names().any{it.startsWith("index-")})
    }
    @Test fun interruptedWriteAndLostAcknowledgementReconcileWithoutDiscardingLastCommit() {
        val shared=temp.newFolder();val cache=temp.newFolder();val scratch=temp.newFolder()
        val d=Directory(shared);seed(cache);val legacy=raw()
        var v=vault(d,cache,scratch)
        v.open(password,legacy,null,legacy,{})
        val id=v.identity
        val edited=WorkspaceCodec.encode(WorkspaceCodec.decode(legacy).renameFolder(1,"Edited"))
        d.failIndex=true
        assertTrue(runCatching{v.commit(edited)}.isFailure)
        assertTrue(runCatching{v.read()}.isFailure)
        v.close();d.failIndex=false
        v=vault(d,cache,scratch)
        assertEquals(legacy,v.open(password,null,id,legacy,{}))
        d.failAfterPublish=true
        assertTrue(runCatching{v.commit(edited)}.isFailure)
        v.close();d.failAfterPublish=false
        v=vault(d,cache,scratch)
        assertEquals(edited,v.open(password,null,id,legacy,{}))
        assertEquals(1,d.names().count{it.startsWith("index-")})
        v.close()
    }
    @Test fun migrationNeverOverwritesOtherCollectionOrForeignFolder() {
        val shared=temp.newFolder();val cache=temp.newFolder();val scratch=temp.newFolder()
        val d=Directory(shared);seed(cache);val legacy=raw()
        val foreign=File(shared,"unrelated.txt");foreign.writeText("keep")
        assertTrue(runCatching{vault(d,cache,scratch).open(password,legacy,null,legacy,{})}.isFailure)
        assertEquals("keep",foreign.readText());foreign.delete()
        vault(d,cache,scratch).use{it.open(password,legacy,null,legacy,{})}
        val new=WorkspaceCodec.encode(Workspace().createFolder("Lain"))
        assertTrue(runCatching{vault(d,cache,scratch).open(password,new,null,new,{})}.isFailure)
        assertTrue(runCatching{vault(d,cache,scratch).open(password,null,"wrong vault",new,{})}.isFailure)
        vault(d,cache,scratch).use{assertEquals(legacy,it.open(password,null,null,new,{}))}
    }
    @Test fun eightCharactersAcceptedAndShortPasswordRejectedWithoutChangingFolder() {
        val shared=temp.newFolder();val cache=temp.newFolder();val scratch=temp.newFolder();val d=Directory(shared)
        seed(cache);val raw=raw()
        assertTrue(runCatching{vault(d,cache,scratch).open("1234567",raw,null,raw,{})}.isFailure)
        assertTrue(d.names().isEmpty())
        vault(d,cache,scratch).use{assertEquals(raw,it.open("8charPwd",raw,null,raw,{}));assertTrue(it.passwordProtected)}
        assertTrue(PersistentVault.requiresPassword(d))
        val contents=shared.listFiles()!!.associate{it.name to it.readBytes().toList()}
        assertTrue(runCatching{vault(d,cache,scratch).open(null,null,null,raw,{})}.isFailure)
        assertEquals(contents,shared.listFiles()!!.associate{it.name to it.readBytes().toList()})
        vault(d,temp.newFolder(),scratch).use{assertEquals(raw,it.open("8charPwd",null,null,raw,{}))}
    }
    @Test fun passwordlessMigrationAndReinstallPreserveAllFoldersWithoutSecret() {
        val shared=temp.newFolder(); val cache=temp.newFolder();val scratch=temp.newFolder();val d=Directory(shared)
        seed(cache);val raw=raw()
        val bytes=cache.listFiles()!!.associate{it.name to it.readBytes().toList()}
        vault(d,cache,scratch).use{assertEquals(raw,it.open(null,raw,null,raw,{}));assertFalse(it.passwordProtected)}
        assertFalse(PersistentVault.requiresPassword(d))
        val contents=shared.listFiles()!!.associate{it.name to it.readBytes().toList()}
        val restored=temp.newFolder()
        vault(d,restored,scratch).use{assertEquals(raw,it.open(null,null,null,raw,{}));assertFalse(it.passwordProtected)}
        assertEquals(bytes,restored.listFiles()!!.associate{it.name to it.readBytes().toList()})
        assertTrue(runCatching{vault(d,restored,scratch).open(password,null,null,raw,{})}.isFailure)
        assertEquals(contents,shared.listFiles()!!.associate{it.name to it.readBytes().toList()})
    }
    @Test fun rememberedKeyOnlyOpensMatchingProtectedVaultAndDoesNotChangeProtection() {
        val shared=temp.newFolder();val cache=temp.newFolder();val scratch=temp.newFolder();val d=Directory(shared)
        seed(cache);val raw=raw()
        val v=vault(d,cache,scratch)
        v.open(password,raw,null,raw,{})
        val id=v.identity!!;val key=v.copyRecoveryKey();v.close()
        try {
            assertTrue(runCatching{vault(d,cache,scratch).open(null,null,null,raw,{},key)}.isFailure)
            assertTrue(runCatching{vault(d,cache,scratch).open(null,null,id,raw,{},ByteArray(32))}.isFailure)
            vault(d,temp.newFolder(),scratch).use{assertEquals(raw,it.open(null,null,id,raw,{},key));assertTrue(it.passwordProtected)}
            assertTrue(PersistentVault.requiresPassword(d))
            vault(d,cache,scratch).use{assertEquals(raw,it.open(password,null,id,raw,{}))}
        } finally { key.fill(0) }
    }
    @Test fun authenticatedRecordsRejectTruncatedSwappedOrAppendedCiphertext() {
        VaultCipher(ByteArray(32){7}).use{ c ->
            val plain=ByteArray(1_048_577){(it%251).toByte()}
            val sealed=ByteArrayOutputStream().also{c.encrypt("object-a",plain.inputStream(),it)}.toByteArray()
            val open=ByteArrayOutputStream()
            assertEquals(plain.inputStream().proof(),c.decrypt("object-a",sealed.inputStream(),open,plain.size.toLong()))
            assertArrayEquals(plain,open.toByteArray())
            assertTrue(runCatching{c.decrypt("object-b",sealed.inputStream(),ByteArrayOutputStream(),plain.size.toLong())}.isFailure)
            for(bad in listOf(sealed.copyOf(sealed.size-1),sealed+byteArrayOf(1),sealed.clone().apply{this[70]=(this[70].toInt() xor 1).toByte()})){
                assertTrue(runCatching{c.decrypt("object-a",bad.inputStream(),ByteArrayOutputStream(),plain.size.toLong())}.isFailure)
            }
        }
    }
}
