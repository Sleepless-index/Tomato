package io.github.sleeplessindex.tomato.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.time.ZoneId
import java.time.ZonedDateTime

class LocalFilesTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val zone: ZoneId = ZoneId.of("UTC")
    private val now: Long = ZonedDateTime.of(2026, 12, 19, 12, 0, 0, 0, zone).toInstant().toEpochMilli()
    private val hour = 60L * 60L * 1000L
    private val day = 24L * hour

    private fun item(name: String, modified: Long, directory: Boolean = false, size: Long = 0L): FileItem =
        FileItem(
            file = File(name),
            name = name,
            isDirectory = directory,
            size = size,
            modified = modified,
            childCount = 0,
            kind = if (directory) FileKind.Folder else FileKind.Other,
        )

    @Test
    fun kindsAreDetectedFromExtensions() {
        assertEquals(FileKind.Folder, LocalFiles.kindOf(temp.newFolder("pictures")))
        assertEquals(FileKind.Image, LocalFiles.kindOf(File("photo.JPG")))
        assertEquals(FileKind.Video, LocalFiles.kindOf(File("clip.mp4")))
        assertEquals(FileKind.Audio, LocalFiles.kindOf(File("song.flac")))
        assertEquals(FileKind.Document, LocalFiles.kindOf(File("notes.md")))
        assertEquals(FileKind.Archive, LocalFiles.kindOf(File("backup.zip")))
        assertEquals(FileKind.Code, LocalFiles.kindOf(File("route.gpx")))
        assertEquals(FileKind.Other, LocalFiles.kindOf(File("blob.bin")))
    }

    @Test
    fun hiddenFilesAreOnlyListedWhenRequested() {
        temp.newFile(".hidden")
        temp.newFile("visible.txt")
        temp.newFolder("docs")

        val visible = LocalFiles.list(temp.root, showHidden = false, order = SortOrder.Name).map { it.name }
        val everything = LocalFiles.list(temp.root, showHidden = true, order = SortOrder.Name).map { it.name }

        assertEquals(listOf("docs", "visible.txt"), visible)
        assertEquals(listOf("docs", ".hidden", "visible.txt"), everything)
    }

    @Test
    fun listingAMissingFolderFails() {
        assertThrows(IOException::class.java) {
            LocalFiles.list(File(temp.root, "missing"), showHidden = false, order = SortOrder.Date)
        }
    }

    @Test
    fun dateOrderPutsNewestFirst() {
        val older = temp.newFile("older.txt").apply { setLastModified(1_000_000L) }
        val newer = temp.newFile("newer.txt").apply { setLastModified(2_000_000L) }

        val names = LocalFiles.list(temp.root, showHidden = false, order = SortOrder.Date).map { it.name }

        assertEquals(listOf(newer.name, older.name), names)
    }

    @Test
    fun sizeOrderKeepsFoldersFirst() {
        temp.newFolder("folder")
        temp.newFile("small.txt").writeText("a")
        temp.newFile("large.txt").writeText("abcdefgh")

        val names = LocalFiles.list(temp.root, showHidden = false, order = SortOrder.Size).map { it.name }

        assertEquals(listOf("folder", "large.txt", "small.txt"), names)
    }

    @Test
    fun itemsAreGroupedIntoDateBuckets() {
        val items = listOf(
            item("a", now - hour),
            item("b", now - day),
            item("c", now - 3 * day),
            item("d", now - 20 * day),
            item("e", now - 60 * day),
        )

        val groups = LocalFiles.group(items, SortOrder.Date, now, zone)

        assertEquals(
            listOf("Today", "Yesterday", "This week", "This month", "Earlier"),
            groups.map { it.title },
        )
        assertEquals(listOf("a"), groups[0].items.map { it.name })
    }

    @Test
    fun nonDateOrdersProduceASingleUntitledGroup() {
        val items = listOf(item("a", now), item("b", now - 5 * day))

        val groups = LocalFiles.group(items, SortOrder.Name, now, zone)

        assertEquals(1, groups.size)
        assertEquals("", groups[0].title)
        assertEquals(2, groups[0].items.size)
    }

    @Test
    fun emptyListsProduceNoGroups() {
        assertTrue(LocalFiles.group(emptyList(), SortOrder.Date, now, zone).isEmpty())
    }

    @Test
    fun sizesAreFormattedWithUnits() {
        assertEquals("0 B", LocalFiles.formatSize(0))
        assertEquals("1023 B", LocalFiles.formatSize(1023))
        assertEquals("1.5 KB", LocalFiles.formatSize(1536))
        assertEquals("1.0 MB", LocalFiles.formatSize(1024L * 1024L))
        assertEquals("150 MB", LocalFiles.formatSize(150L * 1024L * 1024L))
        assertEquals("2.0 GB", LocalFiles.formatSize(2L * 1024L * 1024L * 1024L))
    }

    @Test
    fun uniqueTargetAppendsACounterBeforeTheExtension() {
        temp.newFile("a.txt")
        assertEquals("a (1).txt", LocalFiles.uniqueTarget(temp.root, "a.txt").name)
        temp.newFile("a (1).txt")
        assertEquals("a (2).txt", LocalFiles.uniqueTarget(temp.root, "a.txt").name)
        assertEquals("fresh.txt", LocalFiles.uniqueTarget(temp.root, "fresh.txt").name)
    }

    @Test
    fun uniqueTargetHandlesDotFilesAndFoldersWithoutExtensions() {
        temp.newFile(".env")
        temp.newFolder("docs")
        assertEquals(".env (1)", LocalFiles.uniqueTarget(temp.root, ".env").name)
        assertEquals("docs (1)", LocalFiles.uniqueTarget(temp.root, "docs").name)
    }

    @Test
    fun copyKeepsTheOriginalAndNeverOverwrites() {
        val source = temp.newFile("a.txt").apply { writeText("hello") }
        val destination = temp.newFolder("dest")

        val first = LocalFiles.copy(source, destination)
        val second = LocalFiles.copy(source, destination)

        assertEquals("a.txt", first.name)
        assertEquals("a (1).txt", second.name)
        assertEquals("hello", second.readText())
        assertTrue(source.exists())
    }

    @Test
    fun copyDuplicatesWholeFolders() {
        val source = temp.newFolder("src")
        File(source, "inner").mkdir()
        File(source, "inner/file.txt").writeText("deep")
        val destination = temp.newFolder("dest")

        val copied = LocalFiles.copy(source, destination)

        assertEquals("deep", File(copied, "inner/file.txt").readText())
        assertTrue(File(source, "inner/file.txt").exists())
    }

    @Test
    fun copyingAFolderIntoItselfIsRejected() {
        val folder = temp.newFolder("src")
        val inner = File(folder, "inner").apply { mkdir() }

        assertThrows(IllegalArgumentException::class.java) { LocalFiles.copy(folder, inner) }
        assertThrows(IllegalArgumentException::class.java) { LocalFiles.copy(folder, folder) }
    }

    @Test
    fun moveRelocatesTheFile() {
        val source = temp.newFile("a.txt").apply { writeText("payload") }
        val destination = temp.newFolder("dest")

        val moved = LocalFiles.move(source, destination)

        assertFalse(source.exists())
        assertEquals(destination.canonicalFile, moved.canonicalFile.parentFile)
        assertEquals("payload", moved.readText())
    }

    @Test
    fun movingIntoTheSameFolderChangesNothing() {
        val source = temp.newFile("a.txt")

        val result = LocalFiles.move(source, temp.root)

        assertEquals(source, result)
        assertTrue(source.exists())
    }

    @Test
    fun movingAFolderIntoItselfIsRejected() {
        val folder = temp.newFolder("src")
        val inner = File(folder, "inner").apply { mkdir() }

        assertThrows(IllegalArgumentException::class.java) { LocalFiles.move(folder, inner) }
    }

    @Test
    fun deleteRemovesFoldersRecursively() {
        val folder = temp.newFolder("tree")
        File(folder, "leaf.txt").writeText("x")

        assertTrue(LocalFiles.delete(folder))
        assertFalse(folder.exists())
    }

    @Test
    fun renameChangesTheNameInPlace() {
        val file = temp.newFile("old.txt")

        val renamed = LocalFiles.rename(file, "  new.txt ")

        assertEquals("new.txt", renamed.name)
        assertTrue(renamed.exists())
        assertFalse(file.exists())
    }

    @Test
    fun renameRejectsExistingAndInvalidNames() {
        val file = temp.newFile("a.txt")
        temp.newFile("b.txt")

        assertThrows(IllegalArgumentException::class.java) { LocalFiles.rename(file, "b.txt") }
        assertThrows(IllegalArgumentException::class.java) { LocalFiles.rename(file, "x/y") }
        assertThrows(IllegalArgumentException::class.java) { LocalFiles.rename(file, "  ") }
        assertThrows(IllegalArgumentException::class.java) { LocalFiles.rename(file, "..") }
    }

    @Test
    fun createFolderMakesADirectoryAndRejectsDuplicates() {
        val created = LocalFiles.createFolder(temp.root, "Photos")

        assertTrue(created.isDirectory)
        assertThrows(IllegalArgumentException::class.java) { LocalFiles.createFolder(temp.root, "Photos") }
    }
}
