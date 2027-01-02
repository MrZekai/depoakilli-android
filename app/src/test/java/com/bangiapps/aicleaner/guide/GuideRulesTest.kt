package com.bangiapps.aicleaner.guide

import com.bangiapps.aicleaner.data.AiCleaningEngine
import com.bangiapps.aicleaner.model.ByteFormatter
import com.bangiapps.aicleaner.model.CleanableItem
import com.bangiapps.aicleaner.model.CleanupGroup
import com.bangiapps.aicleaner.model.buildPlan
import com.bangiapps.aicleaner.shield.ShieldMark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The order in which the robot leads, and what it says about one file. */
class GuideRulesTest {
    private val mb = 1_000_000L
    private val engine = AiCleaningEngine()

    private fun item(id: String, group: CleanupGroup, size: Long, path: String = "Download", selected: Boolean = group.auto) =
        CleanableItem(
            id = id,
            uri = "file:///$path/$id",
            name = id,
            sizeBytes = size,
            mimeType = if (group == CleanupGroup.OLD_VIDEO) "video/mp4" else "application/octet-stream",
            modifiedAtMillis = 1L,
            relativePath = path,
            assessment = engine.assessment(group, 0),
            selected = selected,
        )

    private val plan = buildPlan(
        listOf(
            item("apk", CleanupGroup.APK_INSTALLED, 300 * mb),
            item("old-download", CleanupGroup.DOWNLOAD_FILE, 900 * mb),
            item("old-video", CleanupGroup.OLD_VIDEO, 2_000 * mb, "DCIM/Camera"),
            item("recording", CleanupGroup.SCREEN_RECORDING, 500 * mb, "Movies"),
        ),
    )

    @Test
    fun `sure files come first, what only the user can judge comes last`() {
        val kinds = GuideRules.steps(
            plan,
            similar = GuideExtra(200 * mb, 20),
            shrink = GuideExtra(800 * mb, 4),
            unusedApps = GuideExtra(600 * mb, 2),
            trash = GuideExtra(300 * mb, 3),
            usedPercent = 80,
        )
        assertEquals(
            listOf(
                GuideStep.Kind.SAFE, GuideStep.Kind.PICKS, GuideStep.Kind.SIMILAR, GuideStep.Kind.SHRINK,
                GuideStep.Kind.REVIEW, GuideStep.Kind.REVIEW, GuideStep.Kind.APPS, GuideStep.Kind.TRASH,
            ),
            kinds.map(GuideStep::kind),
        )
        assertEquals(listOf(CleanupGroup.OLD_VIDEO, CleanupGroup.SCREEN_RECORDING), kinds.mapNotNull(GuideStep::group))
    }

    @Test
    fun `on a nearly full phone emptying the trash comes first`() {
        val steps = GuideRules.steps(plan, trash = GuideExtra(300 * mb, 3), usedPercent = GuideRules.TIGHT_PERCENT)
        assertEquals(GuideStep.Kind.TRASH, steps.first().kind)
        assertEquals(1, steps.count { it.kind == GuideStep.Kind.TRASH })
    }

    @Test
    fun `the first step never takes files ticked on another page`() {
        val ticked = buildPlan(listOf(item("apk", CleanupGroup.APK_INSTALLED, 300 * mb), item("mine", CleanupGroup.OLD_VIDEO, 900 * mb, selected = true)))
        assertEquals(listOf("apk"), GuideRules.safeItems(ticked).map(CleanableItem::id))
        assertEquals(300 * mb, GuideRules.steps(ticked).first { it.kind == GuideStep.Kind.SAFE }.bytes)
    }

    @Test
    fun `kinds the user always keeps are not asked about again`() {
        val kept = buildPlan(listOf(item("v", CleanupGroup.OLD_VIDEO, 900 * mb).copy(usuallyKept = true)))
        assertTrue(GuideRules.steps(kept).isEmpty())
    }

    @Test
    fun `a skipped step gives way to the next one`() {
        val steps = GuideRules.steps(plan)
        val open = GuideRules.open(steps, setOf(steps.first().key))
        assertEquals(steps.drop(1), open)
        assertFalse(open.any { it.kind == GuideStep.Kind.SAFE })
    }

    @Test
    fun `advice on one file follows facts and never says delete about an unread one`() {
        val now = 800L * 86_400_000L
        val file = item("f", CleanupGroup.SCREEN_RECORDING, mb)
        assertEquals(FileAdvice.DELETE_OLD, FileAdvice.of(file, now))
        assertEquals(FileAdvice.UNSURE, FileAdvice.of(file.copy(shield = ShieldMark.WAITING), now))
        assertEquals(FileAdvice.UNSURE, FileAdvice.of(file.copy(modifiedAtMillis = now - 86_400_000L), now))
        assertEquals(FileAdvice.YOUR_SHOT, FileAdvice.of(file.copy(relativePath = "DCIM/Camera"), now))
        assertEquals(FileAdvice.KEEP_HABIT, FileAdvice.of(file.copy(usuallyKept = true, relativePath = "DCIM/Camera"), now))
    }

    @Test
    fun `whole sizes lose their empty decimal`() {
        assertEquals("2 GB", ByteFormatter.withoutEmptyDecimal("2,0 GB"))
        assertEquals("2 GB", ByteFormatter.withoutEmptyDecimal("2.0 GB"))
        assertEquals("2,5 GB", ByteFormatter.withoutEmptyDecimal("2,5 GB"))
        assertEquals("1.000 MB", ByteFormatter.withoutEmptyDecimal("1.000 MB"))
        assertEquals("0,05 GB", ByteFormatter.withoutEmptyDecimal("0,05 GB"))
    }
}
