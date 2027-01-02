package com.bangiapps.aicleaner.data

import android.os.Environment
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bangiapps.aicleaner.model.CleanupGroup
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Audit 2.0 v64 item 1, on a device: two separate DeviceRepository objects
 * (as SimilarRepository and the main screen create them) move, purge and
 * restore at the same time on the one trash index. Nothing may be lost.
 */
@RunWith(AndroidJUnit4::class)
class DeviceRepositoryTrashTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val folder = File(Environment.getExternalStorageDirectory(), "Download/SCTrashTest")

    @Before
    fun grantAllFilesAccess() {
        instrumentation.uiAutomation
            .executeShellCommand("appops set ${context.packageName} MANAGE_EXTERNAL_STORAGE allow")
            .close()
        Thread.sleep(500)
        assertTrue("all files access", Environment.isExternalStorageManager())
        folder.deleteRecursively()
        folder.mkdirs()
        runBlocking { DeviceRepository(context).emptyTrash() }
    }

    @After
    fun cleanUp() {
        runBlocking { DeviceRepository(context).emptyTrash() }
        folder.deleteRecursively()
    }

    @Test
    fun twoRepositoriesMovePurgeAndRestoreTogetherWithoutLosingAFile() = runBlocking {
        val files = (0 until 60).map { i -> File(folder, "file_$i.bin").apply { writeText("bytes-$i".repeat(50)) } }
        val first = DeviceRepository(context)
        val second = DeviceRepository(context)
        val restored = java.util.Collections.synchronizedSet(HashSet<String>())
        val jobs = files.chunked(10).mapIndexed { n, chunk ->
            async(Dispatchers.IO) {
                val repo = if (n % 2 == 0) first else second
                chunk.forEach { repo.moveToTrash(listOf(it.absolutePath), CleanupGroup.SIMILAR_PHOTO) }
            }
        } + async(Dispatchers.IO) {
            repeat(30) { first.purgeExpiredTrash() }
        } + async(Dispatchers.IO) {
            repeat(30) {
                val some = second.trashEntries().filter { it.originalPath.startsWith(folder.absolutePath) }.take(2)
                restored += second.restoreFromTrash(some.map(TrashEntry::id)).restoredIds
            }
        }
        jobs.awaitAll()
        val entries = DeviceRepository(context).trashEntries().filter { it.originalPath.startsWith(folder.absolutePath) }
        assertEquals(entries.size, entries.map(TrashEntry::id).toSet().size)
        files.forEach { file ->
            val listed = entries.count { it.originalPath == file.absolutePath }
            assertTrue("${file.name}: in place xor listed once", (file.isFile && listed == 0) || (!file.isFile && listed == 1))
        }
        entries.forEach { assertTrue(File(it.trashPath).isFile) }
        // Everything listed can still be restored by a third, new repository.
        val back = DeviceRepository(context).restoreFromTrash(entries.map(TrashEntry::id))
        assertEquals(entries.size, back.restoredIds.size)
        assertTrue(files.all(File::isFile))
    }
}
