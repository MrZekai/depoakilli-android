package com.bangiapps.aicleaner.data

import com.bangiapps.aicleaner.model.CleanableItem
import com.bangiapps.aicleaner.model.CleanupGroup
import org.junit.Assert.assertEquals
import org.junit.Test

class UserChoiceFilterTest {
    private val engine = AiCleaningEngine { 0L }

    private fun item(id: String, group: CleanupGroup, path: String, root: String = "/v"): CleanableItem {
        val assessment = engine.assessment(group, 0)
        return CleanableItem(
            id = id,
            uri = "file://$root/$path/$id",
            name = id,
            sizeBytes = 10,
            mimeType = "video/mp4",
            modifiedAtMillis = 1,
            relativePath = path,
            assessment = assessment,
            selected = assessment.recommended,
            volumeRoot = root,
        )
    }

    @Test
    fun `kept files and excluded folders leave review groups only`() {
        val kept = item("kept", CleanupGroup.OLD_VIDEO, "Movies")
        val items = listOf(
            kept,
            item("other", CleanupGroup.OLD_VIDEO, "Movies"),
            item("archive", CleanupGroup.LARGE_VIDEO, "Pictures/Archive/2019"),
            item("sibling", CleanupGroup.LARGE_VIDEO, "Pictures/Archive2"),
            item("temp", CleanupGroup.TEMP_FILES, "Pictures/Archive"),
        )
        val result = UserChoiceFilter.apply(
            items,
            kept = setOf(KeptItemsStore.keyOf(kept)),
            excluded = listOf(ExcludedFolder("/v", "Pictures/Archive")),
        )
        assertEquals(listOf("other", "sibling", "temp"), result.items.map(CleanableItem::id))
        assertEquals(1, result.hiddenKept)
        assertEquals(1, result.hiddenExcluded)
    }

    @Test
    fun `video copies join only while still there and not decided on`() {
        fun copy(id: String) = item(id, CleanupGroup.VIDEO_COPY, "Movies").copy(
            protectedDuplicateUri = "file:///v/Movies/$id-original",
            protectedDuplicateSizeBytes = 20,
        )
        val kept = copy("kept")
        val gone = copy("gone")
        val orphan = copy("orphan")
        val fine = copy("fine")

        val result = UserChoiceFilter.stillJoinable(
            listOf(kept, gone, orphan, fine),
            kept = setOf(KeptItemsStore.keyOf(kept)),
            excluded = emptyList(),
        ) { uri, _ -> uri != gone.uri && uri != orphan.protectedDuplicateUri }

        assertEquals(listOf("fine"), result.map(CleanableItem::id))
    }
}
