package com.bangiapps.aicleaner.shield

import com.bangiapps.aicleaner.model.CleanableItem
import com.bangiapps.aicleaner.model.CleanupGroup

/** What the document shield knows about one listed file. */
enum class ShieldMark {
    /** Nothing to read: a video, an installer, an exact copy… */
    NOT_NEEDED,

    /** Not read yet; asked about, never suggested. */
    WAITING,

    /** Read, and no document text found. */
    CLEAR,

    /** Could not be read, or the user took the shield off: asked about, never suggested. */
    ASK,

    /** Looks like a document: in no cleaning list at all. */
    PROTECTED,
    ;

    /** Only these may be suggested for cleaning. */
    val allowsSuggestion: Boolean get() = this == NOT_NEEDED || this == CLEAR
}

/** The stored answer for one file. */
enum class ShieldVerdict { CLEAR, UNREADABLE, RELEASED, DOCUMENT }

data class ShieldAnswer(val verdict: ShieldVerdict, val kind: DocumentKind? = null)

/** How a file can be read. */
enum class ReadWay { PICTURE, PDF, OFFICE, TEXT, NONE }

/** Pure rules between the scan and the shield; unit-tested. */
object ShieldRules {
    private val PICTURES = setOf("png", "jpg", "jpeg", "webp", "heic", "heif", "bmp")
    private val OFFICE = setOf("docx", "xlsx", "pptx", "odt", "ods")
    private val TEXT = setOf("txt", "csv", "md", "rtf", "html", "htm", "eml")
    private val OTHER_DOCUMENTS = setOf("doc", "xls", "ppt", "epub", "pages", "numbers", "key", "p7m", "asc", "kdbx", "pem")

    /**
     * Groups whose files are never personal papers, where the file is an exact
     * copy of one that stays, or that Android already has in its trash.
     */
    private val NOT_READ = setOf(
        CleanupGroup.DUPLICATE_PERSONAL,
        CleanupGroup.SYSTEM_TRASH,
        CleanupGroup.APK_OTHER,
        CleanupGroup.APK_OLD_VERSION,
        CleanupGroup.RAW_COPY,
    )

    fun key(uri: String, sizeBytes: Long, modifiedAtMillis: Long): String =
        "$uri|$sizeBytes|$modifiedAtMillis".replace('\t', ' ').replace('\n', ' ')

    fun key(item: CleanableItem): String = key(item.uri, item.sizeBytes, item.modifiedAtMillis)

    fun readWay(name: String, mimeType: String): ReadWay {
        val extension = name.substringAfterLast('.', "").lowercase()
        return when {
            extension == "pdf" || mimeType == "application/pdf" -> ReadWay.PDF
            extension in OFFICE -> ReadWay.OFFICE
            extension in TEXT || mimeType == "text/plain" -> ReadWay.TEXT
            extension in PICTURES || mimeType.startsWith("image/") -> ReadWay.PICTURE
            else -> ReadWay.NONE
        }
    }

    /** Whether this listed file may be a paper the shield has to look at. */
    fun concerns(item: CleanableItem): Boolean {
        val group = item.assessment.group
        if (group.auto || group in NOT_READ) return false
        if (readWay(item.name, item.mimeType) != ReadWay.NONE) return true
        return item.name.substringAfterLast('.', "").lowercase() in OTHER_DOCUMENTS
    }

    /** [nothingFoundCounts] is false on a phone set to another alphabet ([DocumentRules.trustsNothingFound]). */
    fun markOf(item: CleanableItem, answer: ShieldAnswer?, nothingFoundCounts: Boolean): ShieldMark = when {
        !concerns(item) -> ShieldMark.NOT_NEEDED
        answer?.verdict == ShieldVerdict.RELEASED -> ShieldMark.ASK
        answer?.verdict == ShieldVerdict.DOCUMENT || DocumentRules.fromName(item.name) != null -> ShieldMark.PROTECTED
        readWay(item.name, item.mimeType) == ReadWay.NONE -> ShieldMark.ASK
        answer == null -> ShieldMark.WAITING
        answer.verdict == ShieldVerdict.CLEAR && nothingFoundCounts -> ShieldMark.CLEAR
        else -> ShieldMark.ASK
    }

    data class Split(val items: List<CleanableItem>, val protectedItems: List<CleanableItem>)

    /**
     * Marks every file and takes the protected ones out of [items]. A file that
     * lost its clearance is unselected as well.
     */
    fun apply(items: List<CleanableItem>, nothingFoundCounts: Boolean, answerOf: (String) -> ShieldAnswer?): Split {
        val open = ArrayList<CleanableItem>(items.size)
        val kept = ArrayList<CleanableItem>()
        items.forEach { item ->
            val answer = if (concerns(item)) answerOf(key(item)) else null
            val mark = markOf(item, answer, nothingFoundCounts)
            when {
                mark == ShieldMark.PROTECTED -> kept += item.copy(
                    shield = mark,
                    documentKind = answer?.kind ?: DocumentRules.fromName(item.name),
                    selected = false,
                )
                mark != item.shield || item.documentKind != null -> open += item.copy(shield = mark, documentKind = null)
                else -> open += item
            }
        }
        return Split(open, kept)
    }

    /** Files still to read: what the app would like to suggest first, then the biggest. */
    fun readingOrder(items: List<CleanableItem>): List<CleanableItem> = items
        .filter { it.shield == ShieldMark.WAITING }
        .sortedWith(compareByDescending<CleanableItem> { it.assessment.group.suggested }.thenByDescending(CleanableItem::sizeBytes))
}
