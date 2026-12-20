package io.github.sleeplessindex.tomato.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class FileGatewayTest {
    @get:Rule
    val temp = TemporaryFolder()

    private lateinit var normal: File
    private lateinit var guarded: File
    private lateinit var remote: RecordingOps
    private lateinit var gateway: FileGateway

    private class RecordingOps(private val delegate: FileOps) : FileOps by delegate {
        val calls = mutableListOf<String>()

        override fun rename(from: String, to: String): Boolean {
            calls += "rename"
            return delegate.rename(from, to)
        }

        override fun delete(path: String): Boolean {
            calls += "delete"
            return delegate.delete(path)
        }
    }

    @Before
    fun setUp() {
        normal = temp.newFolder("normal")
        guarded = temp.newFolder("guarded")
        remote = RecordingOps(LocalOps)
        gateway = FileGateway(remote, { it.absoluteFile.normalize().path.startsWith(guarded.path) })
    }

    private fun file(directory: File, name: String, text: String = name): File =
        File(directory, name).also { it.writeText(text) }

    @Test
    fun listsGuardedFolderHidingDotFilesAndSorting() {
        file(guarded, "b.txt")
        file(guarded, "a.png")
        file(guarded, ".secret")
        File(guarded, "dir").mkdir()
        val shown = gateway.list(guarded, showHidden = false, order = SortOrder.Name)
        assertEquals(listOf("dir", "a.png", "b.txt"), shown.map { it.name })
        assertEquals(FileKind.Image, shown[1].kind)
        assertEquals(FileKind.Folder, shown[0].kind)
        val all = gateway.list(guarded, showHidden = true, order = SortOrder.Name)
        assertTrue(all.any { it.name == ".secret" })
    }

    @Test
    fun listFailureSurfacesAsIoException() {
        val missing = File(guarded, "missing")
        val failure = runCatching { gateway.list(missing, false, SortOrder.Name) }.exceptionOrNull()
        assertTrue(failure is IOException)
    }

    @Test
    fun copiesFileIntoGuardedFolder() {
        val source = file(normal, "note.txt", "hello")
        val result = gateway.copy(source, guarded)
        assertEquals(File(guarded, "note.txt"), result)
        assertEquals("hello", result.readText())
        assertTrue(source.exists())
    }

    @Test
    fun copiesFolderTreeOutOfGuardedFolder() {
        val tree = File(guarded, "tree").also { it.mkdir() }
        file(tree, "one.txt", "1")
        File(tree, "sub").mkdir()
        file(File(tree, "sub"), "two.txt", "2")
        val result = gateway.copy(tree, normal)
        assertEquals("1", File(result, "one.txt").readText())
        assertEquals("2", File(result, "sub/two.txt").readText())
    }

    @Test
    fun copyPicksUniqueNameInGuardedFolder() {
        file(guarded, "a.txt", "old")
        val result = gateway.copy(file(normal, "a.txt", "new"), guarded)
        assertEquals("a (1).txt", result.name)
        assertEquals("old", File(guarded, "a.txt").readText())
    }

    @Test
    fun refusesToCopyFolderIntoItself() {
        val folder = File(guarded, "folder").also { it.mkdir() }
        val failure = runCatching { gateway.copy(folder, File(folder, "inner").also { it.mkdir() }) }
        assertTrue(failure.exceptionOrNull() is IllegalArgumentException)
    }

    @Test
    fun moveWithinGuardedAreaUsesRename() {
        val source = file(guarded, "a.txt")
        val target = File(guarded, "dest").also { it.mkdir() }
        val result = gateway.move(source, target)
        assertEquals(File(target, "a.txt"), result)
        assertFalse(source.exists())
        assertTrue("rename" in remote.calls)
    }

    @Test
    fun moveAcrossBoundaryCopiesThenDeletes() {
        val source = file(guarded, "a.txt", "data")
        val result = gateway.move(source, normal)
        assertEquals("data", result.readText())
        assertFalse(source.exists())
        assertTrue("delete" in remote.calls)
    }

    @Test
    fun moveIntoSameFolderIsNoOp() {
        val source = file(guarded, "a.txt")
        assertEquals(source, gateway.move(source, guarded))
        assertTrue(source.exists())
    }

    @Test
    fun deletesGuardedFolderRecursively() {
        val folder = File(guarded, "folder").also { it.mkdir() }
        file(folder, "x.txt")
        assertTrue(gateway.delete(folder))
        assertFalse(folder.exists())
    }

    @Test
    fun renamesGuardedFile() {
        val result = gateway.rename(file(guarded, "old.txt"), "new.txt")
        assertEquals("new.txt", result.name)
        assertTrue(result.exists())
    }

    @Test
    fun renameRejectsExistingAndInvalidNames() {
        val a = file(guarded, "a.txt")
        file(guarded, "b.txt")
        assertTrue(runCatching { gateway.rename(a, "b.txt") }.exceptionOrNull() is IllegalArgumentException)
        assertTrue(runCatching { gateway.rename(a, "x/y") }.exceptionOrNull() is IllegalArgumentException)
    }

    @Test
    fun createsFolderInGuardedArea() {
        val result = gateway.createFolder(guarded, "fresh")
        assertTrue(result.isDirectory)
        assertTrue(runCatching { gateway.createFolder(guarded, "fresh") }.exceptionOrNull() is IllegalArgumentException)
    }

    @Test
    fun stagesGuardedFileAndLeavesOthersAlone() {
        val staging = File(temp.root, "staging")
        val guardedFile = file(guarded, "doc.txt", "body")
        val staged = gateway.stage(guardedFile, staging)
        assertEquals("body", staged.readText())
        assertEquals(staging, staged.parentFile)
        val plain = file(normal, "plain.txt")
        assertEquals(plain, gateway.stage(plain, staging))
        val folder = File(guarded, "dir").also { it.mkdir() }
        assertEquals(folder, gateway.stage(folder, staging))
    }

    @Test
    fun protectedPathsMatchOnlyAndroidDataAndObb() {
        val sdk = 33
        assertTrue(ProtectedPaths.isProtected(File("/storage/emulated/0/Android/data"), sdk))
        assertTrue(ProtectedPaths.isProtected(File("/storage/emulated/0/Android/data/com.app/files"), sdk))
        assertTrue(ProtectedPaths.isProtected(File("/storage/emulated/0/Android/obb/com.app"), sdk))
        assertTrue(ProtectedPaths.isProtected(File("/storage/1234-ABCD/Android/data/com.app"), sdk))
        assertTrue(ProtectedPaths.isProtected(File("/sdcard/Android/data"), sdk))
        assertFalse(ProtectedPaths.isProtected(File("/storage/emulated/0/Android"), sdk))
        assertFalse(ProtectedPaths.isProtected(File("/storage/emulated/0/Android/database"), sdk))
        assertFalse(ProtectedPaths.isProtected(File("/storage/emulated/0/Android/data/../Download"), sdk))
        assertFalse(ProtectedPaths.isProtected(File("/storage/emulated/0/Download"), sdk))
    }

    @Test
    fun protectedPathsAreIgnoredBeforeAndroid11() {
        assertFalse(ProtectedPaths.isProtected(File("/storage/emulated/0/Android/data"), 29))
    }
}
