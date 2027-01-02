package com.bangiapps.aicleaner.guide

import com.bangiapps.aicleaner.data.CleaningThresholds
import com.bangiapps.aicleaner.model.CleanupGroup
import com.bangiapps.aicleaner.model.CleanupPlan

/** What the robot tells the user to do with a step. */
enum class GuideAdvice { DELETE, CHOOSE, SHRINK, EMPTY }

/** One thing to decide, in the order the robot puts them. */
data class GuideStep(
    val kind: Kind,
    val bytes: Long,
    val count: Int,
    /** Only for [Kind.REVIEW]. */
    val group: CleanupGroup? = null,
) {
    enum class Kind(val advice: GuideAdvice) {
        /** Exact copies, leftover installers, temporary files. */
        SAFE(GuideAdvice.DELETE),

        /** "My pick": very likely not needed. */
        PICKS(GuideAdvice.DELETE),
        SIMILAR(GuideAdvice.CHOOSE),
        REVIEW(GuideAdvice.CHOOSE),
        SHRINK(GuideAdvice.SHRINK),
        APPS(GuideAdvice.CHOOSE),

        /** Files in the Trash still take space until it is emptied. */
        TRASH(GuideAdvice.EMPTY),
    }

    /** Remembers a skipped step while the app is open. */
    val key: String get() = kind.name + (group?.let { ":" + it.name } ?: "")
}

/** Files found by something other than the scan (similar photos, videos, apps). */
data class GuideExtra(val bytes: Long, val count: Int)

/**
 * The order in which the robot leads the user: what is surely not needed
 * first, then its own picks, then what only the user can judge, biggest
 * first. One step is shown at a time, and nothing is ever deleted by a step
 * on its own. Pure, unit-tested.
 */
object GuideRules {
    /** More than this many kinds of files at once is a list, not guidance; the rest is on the full list. */
    const val MAX_REVIEW_STEPS = 3

    /** With less room than this the Trash goes first: only emptying it frees space right now. */
    const val TIGHT_PERCENT = 95

    fun steps(
        plan: CleanupPlan,
        similar: GuideExtra? = null,
        shrink: GuideExtra? = null,
        unusedApps: GuideExtra? = null,
        trash: GuideExtra? = null,
        usedPercent: Int? = null,
    ): List<GuideStep> {
        val min = CleaningThresholds.PLAN_MIN_BYTES
        val out = mutableListOf<GuideStep>()
        fun add(kind: GuideStep.Kind, extra: GuideExtra?) {
            if (extra != null && extra.count > 0 && extra.bytes >= min) out += GuideStep(kind, extra.bytes, extra.count)
        }
        // The same files the button cleans. Files ticked on another page are not part of this step.
        val safe = safeItems(plan)
        add(GuideStep.Kind.SAFE, GuideExtra(safe.sumOf { it.sizeBytes }, safe.size))
        add(GuideStep.Kind.PICKS, GuideExtra(plan.suggestedBytes, plan.suggestedItems.size))
        add(GuideStep.Kind.SIMILAR, similar)
        // Making a video smaller loses nothing, so it comes before choosing which ones to delete.
        add(GuideStep.Kind.SHRINK, shrink)
        plan.askRows
            .filter { row -> row.group != null && row.bytes >= min && !row.items.all { it.usuallyKept } }
            .sortedByDescending { it.bytes }
            .take(MAX_REVIEW_STEPS)
            .forEach { out += GuideStep(GuideStep.Kind.REVIEW, it.bytes, it.items.size, it.group) }
        add(GuideStep.Kind.APPS, unusedApps)
        val before = out.size
        add(GuideStep.Kind.TRASH, trash)
        if (out.size > before && usedPercent != null && usedPercent >= TIGHT_PERCENT) out.add(0, out.removeAt(out.lastIndex))
        return out
    }

    /** The files of [GuideStep.Kind.SAFE], without the ones the user unticked. */
    fun safeItems(plan: CleanupPlan): List<com.bangiapps.aicleaner.model.CleanableItem> = plan.autoItems.filter { it.selected }

    /** What is left after the steps the user put off. */
    fun open(steps: List<GuideStep>, skipped: Set<String>): List<GuideStep> = steps.filter { it.key !in skipped }
}
