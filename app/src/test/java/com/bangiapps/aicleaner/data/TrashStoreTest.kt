package com.bangiapps.aicleaner.data

import com.bangiapps.aicleaner.model.CleanupGroup
import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class TrashStoreTest {
    private val base: File = Files.createTempDirectory("trash").toFile()
    private val volume = File(base, "volume").apply { mkdirs() }
    private val indexFile = File(base, "files/trash_index.json")
    private var now = 10_000_000_000L
    private val rescanned = ArrayList<String>()
    private val removed = ArrayList<String>()
    private fun store(allowed: (File) -> Boolean = { true }) = TrashStore(
        indexFile = indexFile,
        trashRoots = { listOf(volume) },
        isAllowed = allowed,
        removeFromMediaStore = { removed += it },
        rescan = { rescanned += it },
        nowMillis = { now },
    )

    @After
    fun cleanUp() {
        base.setWritableRecursively()
        base.deleteRecursively()
    }

    @Test
    fun `a blocked trash folder is reported and the file stays in place`() {
        val file = write("Movies/clip.mp4", "video-bytes")
        // A plain file where the Trash folder should be: mkdirs cannot succeed.
        File(volume, ".CleanerRobotTrash").writeText("blocked")
        val trash = store()
        assertFalse(trash.canUseTrash(volume))
        assertNull(trash.moveToTrash(file, volume, CleanupGroup.LARGE_VIDEO))
        assertTrue(file.isFile)
    }

    @Test
    fun `move then restore keeps path and bytes`() {
        val file = write("Movies/clip.mp4", "video-bytes")
        val trash = store()
        val entry = assertNotNull(trash.moveToTrash(file, volume, CleanupGroup.LARGE_VIDEO)).let { trash.entries().single() }
        assertFalse(file.exists())
        assertTrue(File(entry.trashPath).isFile)
        assertTrue(File(volume, ".CleanerRobotTrash/.nomedia").exists())
        assertTrue(File(volume, ".CleanerRobotTrash/README.txt").readText().contains("removes them for good"))
        assertEquals(listOf(file.absolutePath), removed)
        assertEquals(11L, trash.trashBytes())

        val result = trash.restore(listOf(entry.id))
        assertEquals(setOf(entry.id), result.restoredIds)
        assertEquals("video-bytes", file.readText())
        assertEquals(listOf(file.absolutePath), rescanned)
        assertTrue(trash.entries().isEmpty())
    }

    @Test
    fun `restore into an occupied name and a missing folder`() {
        val file = write("Download/a/report.pdf", "old")
        val trash = store()
        trash.moveToTrash(file, volume, CleanupGroup.DOWNLOAD_DOCUMENT)
        val id = trash.entries().single().id
        write("Download/a/report.pdf", "new")
        trash.restore(listOf(id))
        assertEquals("new", file.readText())
        assertEquals("old", File(volume, "Download/a/report (restored).pdf").readText())

        val other = write("Pictures/gone/x.jpg", "x")
        trash.moveToTrash(other, volume, CleanupGroup.LARGE_OTHER)
        File(volume, "Pictures/gone").deleteRecursively()
        trash.restore(listOf(trash.entries().single().id))
        assertEquals("x", other.readText())
    }

    @Test
    fun `expired entries and old orphans are purged`() {
        val trash = store()
        trash.moveToTrash(write("a.bin", "12345"), volume, CleanupGroup.LARGE_OTHER)
        now += TimeUnit.DAYS.toMillis(6)
        trash.moveToTrash(write("b.bin", "123"), volume, CleanupGroup.LARGE_OTHER)
        now += TimeUnit.DAYS.toMillis(1)
        assertEquals(5L, trash.purgeExpired())
        assertEquals(1, trash.entries().size)

        val orphan = File(volume, ".CleanerRobotTrash/orphan").apply { writeText("zz") }
        orphan.setLastModified(now - TimeUnit.DAYS.toMillis(8))
        val fresh = File(volume, ".CleanerRobotTrash/fresh").apply { writeText("zz") }
        fresh.setLastModified(now)
        // First pass adopts unknown files into the index; nothing is deleted blindly.
        trash.purgeExpired()
        assertTrue(orphan.exists())
        assertTrue(trash.entries().any { it.trashPath == orphan.absolutePath })
        trash.purgeExpired()
        assertTrue(orphan.exists())
        // Converted: the daily job looks at the clock every day (a jump of 8 days is held back, see below).
        repeat(8) {
            now += TimeUnit.DAYS.toMillis(1)
            trash.purgeExpired()
        }
        assertFalse(orphan.exists())
        assertTrue(File(volume, ".CleanerRobotTrash/README.txt").exists())
    }

    @Test
    fun `a clock that jumps ahead removes nothing, and setting it right cancels the alarm`() {
        val real = now
        val trash = store()
        trash.moveToTrash(write("a.bin", "12345"), volume, CleanupGroup.LARGE_OTHER)
        now = real + TimeUnit.DAYS.toMillis(900)
        assertEquals(0L, trash.purgeExpired())
        now += TimeUnit.HOURS.toMillis(2)
        assertEquals(0L, trash.purgeExpired())
        // Corrected: the usual 7 days go on.
        now = real + TimeUnit.DAYS.toMillis(1)
        assertEquals(0L, trash.purgeExpired())
        repeat(5) {
            now += TimeUnit.DAYS.toMillis(1)
            assertEquals(0L, trash.purgeExpired())
        }
        now += TimeUnit.DAYS.toMillis(1)
        assertEquals(5L, trash.purgeExpired())
    }

    @Test
    fun `after a long pause expired files go one day later`() {
        val trash = store()
        trash.moveToTrash(write("a.bin", "12345"), volume, CleanupGroup.LARGE_OTHER)
        now += TimeUnit.DAYS.toMillis(30)
        assertEquals(0L, trash.purgeExpired())
        now += TimeUnit.DAYS.toMillis(4)
        assertEquals(5L, trash.purgeExpired())
    }

    @Test
    fun `a file trashed while the clock was ahead still expires`() {
        val real = now
        val trash = store()
        now = real + TimeUnit.DAYS.toMillis(900)
        trash.moveToTrash(write("a.bin", "12345"), volume, CleanupGroup.LARGE_OTHER)
        now = real
        var freed = 0L
        repeat(9) {
            now += TimeUnit.DAYS.toMillis(1)
            freed += trash.purgeExpired()
        }
        assertEquals(5L, freed)
    }

    @Test
    fun `the volume of a path is its longest root`() {
        val roots = VolumeRoots(listOf("/storage/emulated/0", "/storage/1234-ABCD/"), fallback = "/storage/emulated/0")
        assertEquals("/storage/1234-ABCD", roots.of(File("/storage/1234-ABCD/DCIM/a.jpg")))
        assertEquals("/storage/emulated/0", roots.of(File("/storage/emulated/0/DCIM/a.jpg")))
        assertEquals("/storage/emulated/0", roots.of(File("/storage/emulated/01/a.jpg")))
    }

    @Test
    fun `empty now returns removed bytes`() {
        val trash = store()
        trash.moveToTrash(write("a.bin", "12345"), volume, CleanupGroup.LARGE_OTHER)
        trash.moveToTrash(write("b.bin", "123"), volume, CleanupGroup.LARGE_OTHER)
        val first = trash.entries().first { it.originalPath.endsWith("a.bin") }
        assertEquals(5L, trash.emptyNow(listOf(first.id)))
        assertEquals(3L, trash.emptyNow())
        assertEquals(0L, trash.trashBytes())
    }

    @Test
    fun `corrupt index is kept and rebuilt from sidecars`() {
        val trash = store()
        val file = write("Movies/keep.mp4", "data")
        trash.moveToTrash(file, volume, CleanupGroup.LARGE_VIDEO)
        indexFile.writeText("{not json")
        val rebuilt = trash.entries().single()
        assertEquals(file.absolutePath, rebuilt.originalPath)
        assertTrue(File(indexFile.parentFile, indexFile.name + ".bak").exists())
        trash.restore(listOf(rebuilt.id))
        assertEquals("data", file.readText())
    }

    @Test
    fun `a missing index is rebuilt from the sidecars at once`() {
        // Audit 2.0 v64 item 2: like a damaged index, a deleted one is rebuilt.
        val trash = store()
        val clip = write("Movies/clip.mp4", "abc")
        val photo = write("DCIM/Camera/IMG_1.jpg", "jpeg")
        trash.moveToTrash(clip, volume, CleanupGroup.LARGE_VIDEO)
        trash.moveToTrash(photo, volume, CleanupGroup.SIMILAR_PHOTO)
        indexFile.delete()
        val rebuilt = trash.entries()
        assertEquals(setOf(clip.absolutePath, photo.absolutePath), rebuilt.map { it.originalPath }.toSet())
        assertTrue(indexFile.isFile)
        // A new store over the same files (app restarted) sees the same entries and can restore.
        val result = store().restore(rebuilt.map(TrashEntry::id))
        assertEquals(2, result.restoredIds.size)
        assertEquals("abc", clip.readText())
        assertEquals("jpeg", photo.readText())
    }

    @Test
    fun `a missing index with an empty trash stays empty`() {
        assertTrue(store().entries().isEmpty())
    }

    @Test
    fun `two stores on one index never lose an entry under concurrent move, purge and restore`() {
        // Audit 2.0 v64 item 1: each DeviceRepository builds its own TrashStore on
        // the same index file; the lock is per index file, for the whole process.
        val a = store()
        val b = store()
        val files = (0 until 120).map { write("DCIM/Camera/IMG_$it.jpg", "photo-$it") }
        val restoredIds = java.util.Collections.synchronizedSet(HashSet<String>())
        val movedIds = java.util.Collections.synchronizedSet(HashSet<String>())
        val pool = java.util.concurrent.Executors.newFixedThreadPool(6)
        val start = java.util.concurrent.CountDownLatch(1)
        val jobs = ArrayList<java.util.concurrent.Future<*>>()
        files.chunked(20).forEachIndexed { n, chunk ->
            val trash = if (n % 2 == 0) a else b
            jobs += pool.submit {
                start.await()
                chunk.forEach { file -> trash.moveToTrash(file, volume, CleanupGroup.SIMILAR_PHOTO)?.let { movedIds += it.id } }
            }
        }
        jobs += pool.submit {
            start.await()
            repeat(40) { a.purgeExpired() }
        }
        jobs += pool.submit {
            start.await()
            repeat(40) {
                val some = b.entries().take(2).map(TrashEntry::id)
                restoredIds += b.restore(some).restoredIds
            }
        }
        start.countDown()
        jobs.forEach { it.get(60, TimeUnit.SECONDS) }
        pool.shutdown()
        val fresh = store().entries()
        // No file lost: everything moved is either restored or listed exactly once.
        assertEquals(movedIds.size, files.size)
        assertEquals(movedIds - restoredIds, fresh.map(TrashEntry::id).toSet())
        assertEquals(fresh.size, fresh.map(TrashEntry::id).toSet().size)
        assertTrue(fresh.all { it.originalPath.isNotBlank() && File(it.trashPath).isFile })
        val trashFiles = File(volume, ".CleanerRobotTrash").listFiles()!!.filter { it.isFile && !it.name.endsWith(".entry") && it.name !in setOf(".nomedia", "README.txt") }
        assertEquals(fresh.size, trashFiles.size)
        files.forEachIndexed { i, file ->
            val inTrash = fresh.any { it.originalPath == file.absolutePath }
            assertTrue("file $i is neither in place nor in the trash", inTrash xor file.isFile)
        }
    }

    @Test
    fun `a file changed since the scan is not moved`() {
        // Audit 2.0 v64 item 3.
        val file = write("DCIM/Camera/IMG_9.jpg", "original")
        file.setLastModified(1_700_000_000_000L)
        val trash = store()
        val scannedBytes = file.length()
        val scannedModified = file.lastModified()
        file.writeText("edited, longer")
        file.setLastModified(1_700_000_000_000L)
        assertEquals(TrashMove.Changed, trash.moveToTrashIfUnchanged(file, volume, CleanupGroup.SIMILAR_PHOTO, scannedBytes, scannedModified))
        file.writeText("original")
        file.setLastModified(1_700_000_500_000L)
        assertEquals(TrashMove.Changed, trash.moveToTrashIfUnchanged(file, volume, CleanupGroup.SIMILAR_PHOTO, scannedBytes, scannedModified))
        assertTrue(file.isFile)
        assertTrue(trash.entries().isEmpty())
        file.setLastModified(scannedModified)
        val moved = trash.moveToTrashIfUnchanged(file, volume, CleanupGroup.SIMILAR_PHOTO, scannedBytes, scannedModified)
        assertTrue(moved is TrashMove.Moved)
        assertFalse(file.exists())
    }

    @Test
    fun `failed index write leaves the file in place`() {
        val file = write("Movies/keep.mp4", "data")
        val indexDir = indexFile.parentFile!!.apply { mkdirs() }
        assumeTrue(indexDir.setWritable(false))
        assumeTrue(!indexDir.canWrite())
        assertNull(store().moveToTrash(file, volume, CleanupGroup.LARGE_VIDEO))
        assertEquals("data", file.readText())
    }

    @Test
    fun `index survives special characters`() {
        val trash = store()
        val file = write("Download/\"quoted\" \\ name ü.txt", "q")
        trash.moveToTrash(file, volume, CleanupGroup.DOWNLOAD_FILE)
        assertEquals(file.absolutePath, trash.entries().single().originalPath)
    }

    @Test
    fun `failed rename leaves the file in place`() {
        val file = write("Movies/keep.mp4", "data")
        val trashDir = File(volume, ".CleanerRobotTrash").apply { mkdirs() }
        assumeTrue(trashDir.setWritable(false))
        assumeTrue(!trashDir.canWrite())
        assertNull(store().moveToTrash(file, volume, CleanupGroup.LARGE_VIDEO))
        assertEquals("data", file.readText())
    }

    @Test
    fun `blocked files are not moved`() {
        val file = write("WhatsApp/Databases/msgstore.db.crypt14", "secret")
        assertNull(store(allowed = { false }).moveToTrash(file, volume, CleanupGroup.LARGE_OTHER))
        assertTrue(file.exists())
    }

    @Test
    fun `trash folder is a hidden folder the indexer skips`() {
        assertFalse(StoragePathRules.isHiddenDirectoryAllowed(TrashStore.TRASH_DIRECTORY))
        assertTrue(TrashStore.TRASH_DIRECTORY.startsWith("."))
    }

    private fun write(relative: String, text: String): File =
        File(volume, relative).apply {
            parentFile?.mkdirs()
            writeText(text)
        }

    private fun File.setWritableRecursively() {
        walkTopDown().forEach { it.setWritable(true) }
    }
}
