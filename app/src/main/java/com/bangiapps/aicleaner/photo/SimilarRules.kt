package com.bangiapps.aicleaner.photo

import com.bangiapps.aicleaner.data.CleaningThresholds
import java.io.File

/** One photo as MediaStore and the file system describe it. */
data class PhotoItem(
    val id: Long,
    val path: String,
    /** Relative folder, e.g. "DCIM/Camera". */
    val folder: String,
    val name: String,
    val sizeBytes: Long,
    val modifiedMillis: Long,
    /** Capture time (EXIF/MediaStore DATE_TAKEN), else the modified time. */
    val takenMillis: Long,
    val width: Int,
    val height: Int,
    /** Audit 2.0 v64, item 3: the file's size and modified time at scan time (checked before a move). */
    val scannedBytes: Long = sizeBytes,
    val scannedModifiedMillis: Long = modifiedMillis,
) {
    val pixels: Long get() = width.toLong() * height.toLong()
    val camera: Boolean get() = SimilarRules.isCameraFolder(folder)
}

/**
 * What the app measured about a photo. [embedding] is the image embedder's
 * L2-normalised vector (null until measured: only photos in a candidate pair
 * are embedded). [sharpness] is the Laplacian variance of a small thumbnail
 * (classic image processing, not a model). [eyesOpen] comes from the face
 * model in Faz 3B-2 (null: unknown or no face).
 */
class PhotoFeatures(
    val dHash: Long,
    val embedding: FloatArray? = null,
    val sharpness: Double = 0.0,
    val eyesOpen: Float? = null,
)

/** A group of similar photos: the one that stays and the ones offered for the Trash. */
data class SimilarGroup(
    val keeper: PhotoItem,
    /** Offered for the Trash (preselected). */
    val others: List<PhotoItem>,
    /** Edited copies of the keeper: kept too, never offered (Faz 3B-1). */
    val alsoKept: List<PhotoItem> = emptyList(),
) {
    val members: List<PhotoItem> get() = listOf(keeper) + alsoKept + others
    val trashBytes: Long get() = others.sumOf(PhotoItem::sizeBytes)
    val spanMillis: Long get() = members.maxOf(PhotoItem::takenMillis) - members.minOf(PhotoItem::takenMillis)
    val takenMillis: Long get() = members.minOf(PhotoItem::takenMillis)

    /** Stable while the members stay the same ("not similar" remembers it). */
    val key: String get() = members.map(PhotoItem::id).sorted().joinToString(",")
}

/**
 * Faz 3B-1 similar photos. Pure, unit-tested; thresholds in [CleaningThresholds]
 * (measured on a synthetic set, see the PR report).
 */
object SimilarRules {
    /** Photos of the same folder taken this close together are a candidate pair. */
    const val BURST_WINDOW_MILLIS = 60_000L

    /** First run: the newest photos; the rest only when the user asks. */
    const val FIRST_RUN_PHOTOS = 3_000

    /** "Approve all groups" is enabled after this many groups were opened one by one. */
    const val VIEW_BEFORE_APPROVE_ALL = 3

    private val EDITED_NAME = Regex("""(?i)([_\- ](edit|edited|effects|bearbeitet|modifi[eé]|editado|modificat[oa]|изм)|~\d+)(\.[a-z0-9]+)?$""")

    fun isCameraFolder(folder: String): Boolean {
        val f = folder.trim('/').lowercase()
        return f == "dcim" || f.startsWith("dcim/") && !f.contains("screenshot")
    }

    /** Never part of a similar group. */
    fun excluded(item: PhotoItem, inTrash: Boolean, kept: Boolean, excludedFolder: Boolean): Boolean {
        if (inTrash || kept || excludedFolder) return true
        val ext = item.name.substringAfterLast('.', "").lowercase()
        // RAW files have their own rule (RawPairFinder); screenshots have theirs.
        if (ext == "dng" || ext == "gif") return true
        if (item.folder.lowercase().contains("screenshot") || item.name.lowercase().startsWith("screenshot")) return true
        return item.width <= 0 || item.height <= 0 || item.sizeBytes <= 0L
    }

    /**
     * 64-bit difference hash from a 9x8 grey thumbnail ([gray] row-major,
     * 9 values per row, 8 rows): bit = left pixel darker than its right neighbour.
     */
    fun dHash(gray: IntArray): Long {
        require(gray.size == 72) { "9x8 grey values expected" }
        var bits = 0L
        for (y in 0 until 8) {
            for (x in 0 until 8) {
                bits = (bits shl 1) or if (gray[y * 9 + x] < gray[y * 9 + x + 1]) 1L else 0L
            }
        }
        return bits
    }

    fun hamming(a: Long, b: Long): Int = java.lang.Long.bitCount(a xor b)

    /** Cosine of two vectors (the embedder's vectors are already L2-normalised). */
    fun cosine(a: FloatArray, b: FloatArray): Double {
        if (a.size != b.size || a.isEmpty()) return 0.0
        var dot = 0.0
        var na = 0.0
        var nb = 0.0
        for (i in a.indices) {
            dot += a[i] * b[i]
            na += a[i] * a[i]
            nb += b[i] * b[i]
        }
        return if (na == 0.0 || nb == 0.0) 0.0 else dot / Math.sqrt(na * nb)
    }

    /** Pairs per photo, each way (time and look). */
    const val MAX_NEIGHBOURS = 6

    /** Upper bound for one run (memory); 3,000 photos x 6 stays far below it. */
    const val MAX_PAIRS = 40_000

    /**
     * Look pass, near in time: each photo's hash is compared with the next
     * [HASH_WINDOW] photos in time order (audit 2.0 v64, item 6: linear, not
     * every pair).
     */
    const val HASH_WINDOW = 512

    /**
     * Look pass, far apart in time: near-copies (dHash distance at most
     * [FAR_MAX_DISTANCE], e.g. the same picture saved again) are found through
     * 16-bit hash buckets: two hashes that close share at least one of the four
     * 16-bit blocks exactly (pigeonhole).
     */
    const val FAR_MAX_DISTANCE = 3

    /** A far-pass bucket bigger than this (flat or dark frames sharing a block) is skipped. */
    const val MAX_BUCKET = 512

    /** How often (items) the long loops call `checkpoint` (cancel / pause). */
    private const val CHECK_EVERY = 256

    /**
     * Candidate pairs (indices into [items], smaller index first): same folder
     * and taken within a minute; or dHash distance at most [maxDistance]
     * among the [HASH_WINDOW] photos nearest in time; or, at any distance in
     * time, dHash distance at most [FAR_MAX_DISTANCE]. Only these are embedded.
     * [checkpoint] runs every [CHECK_EVERY] photos and may throw to stop
     * (cancelled coroutine, app in the background).
     */
    fun candidatePairs(
        items: List<PhotoItem>,
        hashes: List<Long>,
        maxDistance: Int = CleaningThresholds.DHASH_MAX_DISTANCE,
        checkpoint: () -> Unit = {},
    ): Set<Pair<Int, Int>> {
        val pairs = LinkedHashSet<Pair<Int, Int>>()
        val n = items.size
        val hash = LongArray(n) { hashes[it] }
        // Each photo is paired with its next few neighbours only: thousands of
        // photos with the same time (a restored backup) do not make millions of pairs.
        val byTime = items.indices.sortedBy { items[it].takenMillis }.toIntArray()
        for (p in byTime.indices) {
            if (p % CHECK_EVERY == 0) checkpoint()
            val i = byTime[p]
            var q = p + 1
            var added = 0
            while (q < n && added < MAX_NEIGHBOURS && items[byTime[q]].takenMillis - items[i].takenMillis <= BURST_WINDOW_MILLIS) {
                val j = byTime[q]
                if (items[i].folder.equals(items[j].folder, ignoreCase = true)) {
                    pairs += ordered(i, j)
                    added++
                }
                q++
            }
            if (pairs.size >= MAX_PAIRS) return pairs
        }
        val lookAdded = IntArray(n)
        // Near in time: a sliding window over the time order.
        for (p in byTime.indices) {
            if (p % CHECK_EVERY == 0) checkpoint()
            val i = byTime[p]
            val last = minOf(n - 1, p + HASH_WINDOW)
            for (q in p + 1..last) {
                if (lookAdded[i] >= MAX_NEIGHBOURS) break
                val j = byTime[q]
                if (hamming(hash[i], hash[j]) <= maxDistance && pairs.add(ordered(i, j))) {
                    lookAdded[i]++
                    if (pairs.size >= MAX_PAIRS) return pairs
                }
            }
        }
        // Far apart in time: near-copies through 16-bit buckets.
        val far = minOf(maxDistance, FAR_MAX_DISTANCE)
        val buckets = HashMap<Long, IntArrayList>()
        for (i in 0 until n) {
            for (b in 0 until 4) buckets.getOrPut((b.toLong() shl 16) or ((hash[i] ushr (16 * b)) and 0xFFFF)) { IntArrayList() }.add(i)
        }
        for ((n2, bucket) in buckets.values.withIndex()) {
            if (n2 % CHECK_EVERY == 0) checkpoint()
            if (bucket.size < 2 || bucket.size > MAX_BUCKET) continue
            for (x in 0 until bucket.size) {
                val i = bucket[x]
                for (y in x + 1 until bucket.size) {
                    val j = bucket[y]
                    if (lookAdded[i] >= MAX_NEIGHBOURS) break
                    if (hamming(hash[i], hash[j]) <= far && pairs.add(ordered(i, j))) {
                        lookAdded[i]++
                        if (pairs.size >= MAX_PAIRS) return pairs
                    }
                }
            }
        }
        return pairs
    }

    /** A small growable int list (no boxing in the bucket pass). */
    private class IntArrayList {
        private var data = IntArray(2)
        var size = 0
            private set

        fun add(v: Int) {
            if (size == data.size) data = data.copyOf(size * 2)
            data[size++] = v
        }

        operator fun get(index: Int): Int = data[index]
    }

    private fun ordered(i: Int, j: Int) = if (i < j) i to j else j to i

    /** Frames in one group at most; a longer run of look-alikes becomes several groups. */
    const val MAX_GROUP = 40

    /** How many open groups a frame is tried against (the most recent ones). */
    private const val OPEN_GROUPS = 8

    /**
     * Groups of two or more (index lists). Audit 2.0 v64, item 5: no chaining.
     * Pairs above [minCosine] only say which photos may meet (connected parts);
     * inside a part a frame joins a group only when its cosine to every frame
     * already in that group reaches [minCosine] (A~B and B~C with A not like C
     * never puts A and C together). Frames are taken in index order (newest
     * first), each into the first open group it fits.
     */
    fun cluster(
        size: Int,
        pairs: Collection<Pair<Int, Int>>,
        embeddings: List<FloatArray?>,
        minCosine: Double = CleaningThresholds.SIMILAR_COSINE_MIN,
        checkpoint: () -> Unit = {},
    ): List<List<Int>> {
        val parent = IntArray(size) { it }
        fun find(x: Int): Int {
            var r = x
            while (parent[r] != r) r = parent[r]
            var c = x
            while (parent[c] != r) {
                val n = parent[c]
                parent[c] = r
                c = n
            }
            return r
        }
        for ((n, pair) in pairs.withIndex()) {
            if (n % CHECK_EVERY == 0) checkpoint()
            val (i, j) = pair
            val a = embeddings[i] ?: continue
            val b = embeddings[j] ?: continue
            if (cosine(a, b) >= minCosine) parent[find(i)] = find(j)
        }
        val parts = (0 until size).groupBy(::find).values.filter { it.size >= 2 }
        val out = ArrayList<List<Int>>()
        for (part in parts) {
            val groups = ArrayList<MutableList<Int>>()
            for ((n, i) in part.sorted().withIndex()) {
                if (n % CHECK_EVERY == 0) checkpoint()
                val e = embeddings[i] ?: continue
                val home = groups.asReversed().take(OPEN_GROUPS).firstOrNull { g ->
                    g.size < MAX_GROUP && g.all { m -> cosine(e, embeddings[m]!!) >= minCosine }
                }
                if (home != null) home += i else groups += mutableListOf(i)
            }
            groups.filterTo(out) { it.size >= 2 }
        }
        return out
    }

    /**
     * The photo that stays: eyes open (when known) > sharpest > most pixels >
     * biggest file > newest. Ties are stable.
     */
    fun pickKeeper(members: List<Int>, items: List<PhotoItem>, features: List<PhotoFeatures>): Int =
        members.sortedWith(
            compareByDescending<Int> { eyesRank(features[it].eyesOpen) }
                .thenByDescending { features[it].sharpness }
                .thenByDescending { items[it].pixels }
                .thenByDescending { items[it].sizeBytes }
                .thenByDescending { items[it].takenMillis },
        ).first()

    private fun eyesRank(p: Float?): Int = when {
        p == null -> 1
        p >= CleaningThresholds.EYES_OPEN_MIN -> 2
        else -> 0
    }

    /**
     * An edited copy (name suffix such as "-edited" / "~2", or a different
     * shape) is kept alongside the keeper, never offered for the Trash.
     */
    fun isEditedCopy(item: PhotoItem, keeper: PhotoItem): Boolean {
        if (EDITED_NAME.containsMatchIn(item.name.substringBeforeLast('.') + "." + item.name.substringAfterLast('.', ""))) return true
        val a = ratio(item)
        val b = ratio(keeper)
        return Math.abs(a - b) / b > 0.02
    }

    private fun ratio(p: PhotoItem): Double {
        val long = maxOf(p.width, p.height).toDouble()
        val short = minOf(p.width, p.height).toDouble().coerceAtLeast(1.0)
        return long / short
    }

    /** Builds the groups: keeper, edited copies kept, the rest offered. Dismissed groups never come back. */
    fun groups(
        items: List<PhotoItem>,
        features: List<PhotoFeatures>,
        clusters: List<List<Int>>,
        dismissed: Set<String> = emptySet(),
    ): List<SimilarGroup> = clusters.mapNotNull { members ->
        val keeperIndex = pickKeeper(members, items, features)
        val keeper = items[keeperIndex]
        val rest = members.filter { it != keeperIndex }.map { items[it] }
        val (edited, offered) = rest.partition { isEditedCopy(it, keeper) }
        val group = SimilarGroup(keeper, offered.sortedBy(PhotoItem::takenMillis), edited)
        group.takeIf { it.others.isNotEmpty() && it.key !in dismissed }
    }.sortedByDescending(SimilarGroup::takenMillis)

    /**
     * Audit 2.0 v64, item 4: the user taps another frame to keep it instead.
     * The new keeper leaves the offered and edited lists; the old keeper is
     * offered for the Trash like the others (the user can still uncheck it).
     * An id that is not a member changes nothing.
     */
    fun withKeeper(group: SimilarGroup, keeperId: Long): SimilarGroup {
        if (keeperId == group.keeper.id) return group
        val next = group.members.firstOrNull { it.id == keeperId } ?: return group
        val others = (group.others.filter { it.id != keeperId } + group.keeper).sortedBy(PhotoItem::takenMillis)
        return SimilarGroup(next, others, group.alsoKept.filter { it.id != keeperId })
    }

    /** What goes to the Trash: offered frames the user did not uncheck; never the keeper. */
    fun chosenForTrash(group: SimilarGroup, keptToo: Collection<Long>): List<PhotoItem> =
        group.others.filter { it.id !in keptToo && it.id != group.keeper.id }

    /**
     * The photo that stays is still on the phone, unchanged. Checked right before
     * the others move: a keeper removed in the gallery since the scan would
     * otherwise leave no copy of the moment outside the Trash.
     */
    fun keeperStillThere(keeper: PhotoItem, file: File = File(keeper.path)): Boolean =
        file.isFile && file.length() == keeper.scannedBytes && file.lastModified() == keeper.scannedModifiedMillis

    /** "Approve all groups": after [VIEW_BEFORE_APPROVE_ALL] groups seen one by one. */
    fun approveAllEnabled(groupsViewed: Int): Boolean = groupsViewed >= VIEW_BEFORE_APPROVE_ALL
}
