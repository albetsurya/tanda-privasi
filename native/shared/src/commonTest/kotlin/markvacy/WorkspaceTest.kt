package markvacy
import kotlin.test.*

class WorkspaceTest {
    @Test fun createRenameRemoveAndRoundTrip() {
        val a = Workspace().createFolder("  Identitas  ").createFolder("Pekerjaan")
        assertEquals(listOf("Identitas","Pekerjaan"),a.folders.map { it.name })
        val b = a.renameFolder(1,"Keluarga").removeFolders(setOf(2))
        assertEquals(b, WorkspaceCodec.decode(WorkspaceCodec.encode(b)))
        assertEquals(3,b.nextId)
        assertEquals("Keluarga",b.folders.single().name)
    }
    @Test fun rejectsBlankDuplicateAndCorruptData() {
        assertFails { Workspace().createFolder(" ") }
        val workspace = Workspace().createFolder("Identitas")
        assertFails { workspace.createFolder("identitas") }
        assertFails { WorkspaceCodec.decode("{\"schema\":2}") }
        assertFails { WorkspaceCodec.encode(Workspace(nextId=2,folders=listOf(Folder(1,"A",0),Folder(1,"B",0)))) }
    }
    @Test fun sampleCountsAndIdsAreStable() {
        val sample = Workspace().createFolder("Contoh identitas").addSamples()
        assertEquals(listOf(0,3,1,0),sample.folders.map { it.documents.size })
        assertEquals(7,sample.folders.filter { it.sample }.flatMap { listOf(it.id) + it.documents.map { d -> d.id } }.size)
        assertEquals(sample,sample.addSamples())
        assertEquals(sample,WorkspaceCodec.decode(WorkspaceCodec.encode(sample)))
        assertEquals("Contoh identitas (2)",sample.folders[1].name)
    }
    @Test fun selectionOnlyRemovesExplicitIds() {
        val a = Workspace().addSamples()
        assertEquals(2,a.removeFolders(setOf(a.folders[0].id,99)).folders.size)
        assertEquals(a,a.removeFolders(setOf(99)))
    }
    @Test fun appearanceRoundTrip() {
        val a = Workspace().copy(theme=ThemeMode.Dark, layout=CollectionLayout.Grid)
        assertEquals(a,WorkspaceCodec.decode(WorkspaceCodec.encode(a)))
    }
    @Test fun typographyRoundTripAndBounds(){
        val original=Workspace().addSamples()
        val changed=original.copy(uiFontSize=85,uiFontWeight=50)
        assertEquals(changed,WorkspaceCodec.decode(WorkspaceCodec.encode(changed)))
        assertEquals(original.folders,changed.folders)
        assertEquals(90,WorkspaceCodec.decode("{}").uiFontSize)
        assertEquals(100,WorkspaceCodec.decode("{}").uiFontWeight)
        assertFails { WorkspaceCodec.encode(original.copy(uiFontSize=101)) }
        assertFails { WorkspaceCodec.encode(original.copy(uiFontWeight=-1)) }
    }
    @Test fun oldPreviewSnapshotAndRecipeUpdate() {
        val old="""{"schema":1,"nextId":3,"folders":[{"id":1,"name":"Identitas","tone":0,"documents":[{"id":2,"name":"Contoh","pages":1}],"sample":true}],"theme":"System","layout":"List"}"""
        val initial=WorkspaceCodec.decode(old)
        assertEquals(SampleWatermark(),initial.folders.single().documents.single().watermark)
        val changed=SampleWatermark(purpose="UJI",italic=true,color=3)
        val saved=initial.updateSampleWatermark(1,2,changed)
        assertEquals(changed,WorkspaceCodec.decode(WorkspaceCodec.encode(saved)).folders.single().documents.single().watermark)
        assertEquals(3,saved.nextId)
        assertEquals(initial.folders.single().documents.single().id,saved.folders.single().documents.single().id)
        assertFails { saved.updateSampleWatermark(1,2,changed.copy(opacity=2f)) }
        assertFails { saved.updateSampleWatermark(1,99,changed) }
    }
    @Test fun realAssetsSelectionAndTrash() {
        val asset=PageAsset("a".repeat(32),1200,800)
        val w=Workspace().createFolder("Identitas").createFolder("Pekerjaan").addDocument(1,ImportedDocument("Kartu",listOf(asset)),"2027-01-01")
        val id=w.folders.first().documents.first().id
        val copied=w.moveDocuments(setOf(id),2,true)
        assertEquals(asset,copied.folders[1].documents.first().assets.first())
        val trashed=copied.trashDocuments(1,setOf(id))
        assertTrue(trashed.folders.first().documents.isEmpty())
        assertEquals(id,trashed.trash.single().id)
        val restored=trashed.restoreDocuments(setOf(id),1)
        assertEquals(id,restored.folders.first().documents.first().id)
        assertEquals(restored,WorkspaceCodec.decode(WorkspaceCodec.encode(restored)))
        assertTrue("2024-02-29".validDate());assertFalse("2027-02-29".validDate())
    }
    @Test fun vaultMetadataAndBackupRestoreKeepOriginalIds() {
        val original=SampleDocument(1,"Dokumen",2,lockedKey="b".repeat(32))
        assertTrue(original.isLocked);assertFalse(original.isSample);assertTrue(original.valid())
        assertFalse(original.copy(assets=listOf(PageAsset("a".repeat(32),100,100))).valid())
        val next=Workspace().createFolder("Asli").restoreBackup("Pulihan",listOf(original))
        assertEquals("Asli",next.folders.first().name)
        assertTrue(next.folders.last().documents.first().isLocked)
        assertEquals(next,WorkspaceCodec.decode(WorkspaceCodec.encode(next)))
    }
}
