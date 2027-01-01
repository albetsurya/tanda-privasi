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
}
