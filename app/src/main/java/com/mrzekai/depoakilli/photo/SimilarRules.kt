package com.mrzekai.depoakilli.photo

import com.mrzekai.depoakilli.data.CleaningThresholds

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

    /** Free users may clean this many groups in the app's lifetime on this device. */
    const val FREE_GROUPS = 3

    /** "Approve all groups" (Pro) is enabled after this many groups were opened one by one. */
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
     * A hash bucket bigger than this is skipped in the look pass: thousands of
     * photos sharing one hash block are flat or dark frames, not a signal, and
     * comparing them all is what made the pass slow (audit 2.0 v64, item 6).
     */
    const val MAX_BUCKET = 512

    /** How often (items) the long loops call `checkpoint` (cancel / pause). */
    private const val CHECK_EVERY = 256

    /**
     * Candidate pairs (indices into [items], smaller index first): same folder
     * and taken within a minute, or dHash distance at most [maxDistance].
     * Only these are embedded.
     *
     * The look pass is not quadratic: the 64 bits are cut into
     * [maxDistance] + 1 blocks, and two hashes within [maxDistance] share at
     * least one block exactly (pigeonhole), so only photos in the same block
     * bucket are compared. [checkpoint] runs every [CHECK_EVERY] photos and may
     * throw to stop (cancelled coroutine, app in the background).
     */
    fun candidatePairs(
        items: List<PhotoItem>,
        hashes: List<Long>,
        maxDistance: Int = CleaningThresholds.DHASH_MAX_DISTANCE,
        checkpoint: () -> Unit = {},
    ): Set<Pair<Int, Int>> {
        val pairs = LinkedHashSet<Pair<Int, Int>>()
        // Each photo is paired with its next few neighbours only: thousands of
        // photos with the same time (a restored backup) do not make millions of pairs.
        val byTime = items.indices.sortedBy { items[it].takenMillis }
        for ((p, i) in byTime.withIndex()) {
            if (p % CHECK_EVERY == 0) checkpoint()
            var q = p + 1
            var added = 0
            while (q < byTime.size && added < MAX_NEIGHBOURS && items[byTime[q]].takenMillis - items[i].takenMillis <= BURST_WINDOW_MILLIS) {
                val j = byTime[q]
                if (items[i].folder.equals(items[j].folder, ignoreCase = true)) {
                    pairs += ordered(i, j)
                    added++
                }
                q++
            }
            if (pairs.size >= MAX_PAIRS) return pairs
        }
        val blocks = hashBlocks(maxDistance)
        val buckets = HashMap<Long, MutableList<Int>>()
        for (i in items.indices) {
            for ((b, block) in blocks.withIndex()) {
                buckets.getOrPut(bucketKey(b, hashes[i], block)) { ArrayList() } += i
            }
        }
        val seen = IntArray(items.size) { -1 }
        val near = ArrayList<Int>()
        for (i in items.indices) {
            if (i % CHECK_EVERY == 0) checkpoint()
            near.clear()
            for ((b, block) in blocks.withIndex()) {
                val bucket = buckets[bucketKey(b, hashes[i], block)] ?: continue
                if (bucket.size > MAX_BUCKET) continue
                for (j in bucket) {
                    if (j > i && seen[j] != i) {
                        seen[j] = i
                        near += j
                    }
                }
            }
            near.sort()
            var added = 0
            for (j in near) {
                if (hamming(hashes[i], hashes[j]) <= maxDistance && pairs.add(ordered(i, j))) {
                    if (++added >= MAX_NEIGHBOURS || pairs.size >= MAX_PAIRS) break
                }
            }
            if (pairs.size >= MAX_PAIRS) return pairs
        }
        return pairs
    }

    /** [distance] + 1 bit ranges covering all 64 bits, as (shift, width). */
    private fun hashBlocks(distance: Int): List<Pair<Int, Int>> {
        val count = (distance + 1).coerceIn(1, 64)
        val base = 64 / count
        val extra = 64 % count
        var shift = 0
        return List(count) { b ->
            val width = base + if (b < extra) 1 else 0
            (shift to width).also { shift += width }
        }
    }

    private fun bucketKey(block: Int, hash: Long, range: Pair<Int, Int>): Long {
        val (shift, width) = range
        val mask = if (width >= 64) -1L else (1L shl width) - 1
        return (block.toLong() shl 56) or ((hash ushr shift) and mask)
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

    /** Free: the first [FREE_GROUPS] groups (lifetime); Pro: all. */
    fun canClean(isPro: Boolean, groupsCleaned: Int): Boolean = isPro || groupsCleaned < FREE_GROUPS

    /** "Approve all groups": Pro, after [VIEW_BEFORE_APPROVE_ALL] groups seen one by one. */
    fun approveAllEnabled(groupsViewed: Int): Boolean = groupsViewed >= VIEW_BEFORE_APPROVE_ALL
}
