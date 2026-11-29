package com.mrzekai.depoakilli.photo

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SimilarRulesTest {
    private fun photo(
        id: Long,
        taken: Long = id * 1000L,
        folder: String = "DCIM/Camera",
        name: String = "IMG_$id.jpg",
        w: Int = 4000,
        h: Int = 3000,
        size: Long = 3_000_000L,
    ) = PhotoItem(id, "/storage/emulated/0/$folder/$name", folder, name, size, taken, taken, w, h)

    private fun vec(vararg v: Float): FloatArray {
        val n = Math.sqrt(v.sumOf { (it * it).toDouble() }).toFloat()
        return FloatArray(v.size) { v[it] / n }
    }

    @Test
    fun `dHash sets a bit when the left pixel is darker`() {
        val rising = IntArray(72) { it % 9 }
        assertEquals(-1L, SimilarRules.dHash(rising))
        val falling = IntArray(72) { 9 - it % 9 }
        assertEquals(0L, SimilarRules.dHash(falling))
        assertEquals(64, SimilarRules.hamming(-1L, 0L))
    }

    @Test
    fun `burst frames of one folder are candidates, other folders are not`() {
        val items = listOf(photo(1, 0), photo(2, 30_000), photo(3, 59_000, folder = "Pictures/Other"), photo(4, 200_000))
        val hashes = listOf(0L, -1L, 0x0F0F0F0FL, 0x7777L)
        val pairs = SimilarRules.candidatePairs(items, hashes, maxDistance = 10)
        assertTrue(0 to 1 in pairs)
        assertFalse(0 to 2 in pairs)
        assertFalse(0 to 3 in pairs)
    }

    @Test
    fun `close hashes are candidates even far apart in time`() {
        val items = listOf(photo(1, 0), photo(2, 10_000_000, folder = "Pictures"))
        val pairs = SimilarRules.candidatePairs(items, listOf(0b1011L, 0b0011L), maxDistance = 10)
        assertEquals(setOf(0 to 1), pairs)
    }

    @Test
    fun `clusters need the cosine with every member`() {
        val e = listOf(vec(1f, 0f), vec(0.995f, 0.1f), vec(0.98f, 0.12f), vec(0f, 1f))
        val pairs = listOf(0 to 1, 1 to 2, 2 to 3)
        val groups = SimilarRules.cluster(4, pairs, e, minCosine = 0.98)
        assertEquals(listOf(listOf(0, 1, 2)), groups)
    }

    @Test
    fun `a chain A~B, B~C with A not like C never puts A and C together`() {
        // Audit 2.0 v64 item 5. cos(A,B) and cos(B,C) above 0.98, cos(A,C) below.
        val a = vec(1f, 0f)
        val b = vec(0.99f, 0.14f)
        val c = vec(0.96f, 0.28f)
        assertTrue(SimilarRules.cosine(a, b) >= 0.98 && SimilarRules.cosine(b, c) >= 0.98)
        assertTrue(SimilarRules.cosine(a, c) < 0.98)
        val groups = SimilarRules.cluster(3, listOf(0 to 1, 1 to 2), listOf(a, b, c), minCosine = 0.98)
        assertEquals(listOf(listOf(0, 1)), groups)
        groups.forEach { g -> assertFalse(0 in g && 2 in g) }
    }

    @Test
    fun `synthetic scenes - no group holds two unrelated photos`() {
        // Audit 2.0 v64 item 5: 60 scenes of 2-8 frames, plus "bridge" frames
        // halfway between two scenes (similar to both, which used to chain them).
        val rnd = java.util.Random(42)
        val dim = 32
        fun unit(v: DoubleArray): FloatArray {
            val n = Math.sqrt(v.sumOf { it * it })
            return FloatArray(v.size) { (v[it] / n).toFloat() }
        }
        // Scenes come in pairs: the two centres of a pair are related (cosine
        // about 0.7) but their frames are not similar (below 0.82); a bridge
        // frame halfway is similar to both, which used to chain the two scenes.
        val centres = ArrayList<FloatArray>()
        repeat(30) {
            val a = unit(DoubleArray(dim) { rnd.nextGaussian() })
            val r = unit(DoubleArray(dim) { rnd.nextGaussian() })
            centres += a
            centres += unit(DoubleArray(dim) { 0.7 * a[it] + 0.714 * r[it] })
        }
        val embeddings = ArrayList<FloatArray>()
        val scene = ArrayList<Int?>()
        centres.forEachIndexed { s, c ->
            repeat(2 + rnd.nextInt(7)) {
                embeddings += unit(DoubleArray(dim) { c[it] + rnd.nextGaussian() * 0.04 })
                scene += s
            }
        }
        for (s in 0 until 60 step 2) {
            embeddings += unit(DoubleArray(dim) { centres[s][it].toDouble() + centres[s + 1][it] })
            scene += null
        }
        val n = embeddings.size
        val all = (0 until n).flatMap { i -> (i + 1 until n).map { j -> i to j } }
        val min = 0.82
        val groups = SimilarRules.cluster(n, all, embeddings, minCosine = min)
        var mixed = 0
        groups.forEach { g ->
            g.forEach { i -> g.forEach { j -> assertTrue(SimilarRules.cosine(embeddings[i], embeddings[j]) >= min - 1e-9) } }
            if (g.mapNotNull { scene[it] }.toSet().size > 1) mixed++
        }
        // The old transitive grouping would have chained the scene pairs here.
        val chained = SimilarRules.cosine(embeddings[scene.indexOf(0)], embeddings[scene.indexOf(1)]) < min
        assertTrue(chained)
        assertEquals("unrelated photos in one group", 0, mixed)
        assertTrue("scenes are still grouped", groups.size >= 50)
    }

    @Test
    fun `tapping another frame makes it the keeper and it never goes to the Trash`() {
        // Audit 2.0 v64 item 4.
        val items = listOf(photo(1), photo(2), photo(3), photo(4, name = "IMG_1-edited.jpg"))
        val f = listOf(PhotoFeatures(0, sharpness = 99.0), PhotoFeatures(0, sharpness = 1.0), PhotoFeatures(0, sharpness = 1.0), PhotoFeatures(0, sharpness = 1.0))
        val found = SimilarRules.groups(items, f, listOf(listOf(0, 1, 2, 3))).single()
        assertEquals(items[0], found.keeper)
        for (member in found.members) {
            val g = SimilarRules.withKeeper(found, member.id)
            assertEquals(member, g.keeper)
            assertEquals(found.key, g.key)
            assertEquals(found.members.toSet(), g.members.toSet())
            for (keptToo in listOf(emptyList(), listOf(items[1].id), found.members.map { it.id })) {
                val chosen = SimilarRules.chosenForTrash(g, keptToo)
                assertFalse("keeper ${member.id} offered", chosen.any { it.id == g.keeper.id })
            }
        }
        val second = SimilarRules.withKeeper(found, items[2].id)
        assertEquals(listOf(items[0], items[1]), second.others.sortedBy { it.id })
        assertEquals(listOf(items[0], items[1]), SimilarRules.chosenForTrash(second, emptyList()).sortedBy { it.id })
        // An edited copy chosen as keeper leaves the kept-too list.
        val edited = SimilarRules.withKeeper(found, items[3].id)
        assertTrue(edited.alsoKept.isEmpty())
        assertEquals(found, SimilarRules.withKeeper(found, 999L))
    }

    @Test
    fun `candidate pairs on 30,000 photos are not quadratic and match the exact pairs`() {
        // Audit 2.0 v64 item 6: hash buckets instead of comparing every pair.
        val rnd = java.util.Random(7)
        val items = (0L until 30_000L).map { photo(it, taken = it * 120_000L, folder = if (it % 3 == 0L) "DCIM/Camera" else "Pictures/App$it") }
        val hashes = items.map { i ->
            // Every 10th photo is a near-copy of the one before it (3 bits flipped).
            if (i.id % 10 == 9L) 0L else rnd.nextLong()
        }.toMutableList()
        for (i in hashes.indices) if (i % 10 == 9) hashes[i] = hashes[i - 1] xor 0b10101L
        SimilarRules.candidatePairs(items.take(2_000), hashes.take(2_000)) // warm-up
        val started = System.nanoTime()
        val pairs = SimilarRules.candidatePairs(items, hashes, maxDistance = 10)
        val ms = (System.nanoTime() - started) / 1_000_000
        // Two more shapes, and the old quadratic hash pass, for the PR report.
        fun timed(block: () -> Set<Pair<Int, Int>>): Pair<Long, Int> {
            val t = System.nanoTime()
            val p = block()
            return (System.nanoTime() - t) / 1_000_000 to p.size
        }
        val bursts = (0L until 30_000L).map { photo(it, taken = (it / 20) * 3_600_000L + (it % 20) * 1_000L) }
        val burstHashes = (0 until 30_000).map { i -> java.util.Random((i / 20).toLong()).nextLong() xor (1L shl (i % 20)) }
        val (burstMs, burstPairs) = timed { SimilarRules.candidatePairs(bursts, burstHashes, maxDistance = 10) }
        val flat = hashes.mapIndexed { i, h -> if (i % 2 == 0) 0L else h }
        val (flatMs, flatPairs) = timed { SimilarRules.candidatePairs(items, flat, maxDistance = 10) }
        val oldStart = System.nanoTime()
        var oldPairs = 0
        for (i in hashes.indices) for (j in i + 1 until hashes.size) if (SimilarRules.hamming(hashes[i], hashes[j]) <= 10) oldPairs++
        val oldMs = (System.nanoTime() - oldStart) / 1_000_000
        val report = buildString {
            appendLine("candidatePairs, 30000 photos (JVM unit test):")
            appendLine("  random hashes, 2 min apart: $ms ms, ${pairs.size} pairs")
            appendLine("  bursts of 20 in one folder: $burstMs ms, $burstPairs pairs")
            appendLine("  half flat frames (hash 0): $flatMs ms, $flatPairs pairs")
            appendLine("  old quadratic hash pass, same random set: $oldMs ms ($oldPairs pairs)")
        }
        print(report)
        runCatching { File("build/reports/perf").apply { mkdirs() }.resolve("candidate-pairs-30k.txt").writeText(report) }
        assertTrue("bursts took $burstMs ms", burstMs < 5_000)
        assertTrue("flat frames took $flatMs ms", flatMs < 5_000)
        for (i in hashes.indices) if (i % 10 == 9) assertTrue(i - 1 to i in pairs)
        assertTrue("took $ms ms", ms < 5_000)
        // Same answer as the exact check for what the passes promise: distance <= 10
        // within the time window, distance <= 3 at any distance in time.
        val small = items.take(3_000)
        val smallHashes = hashes.toMutableList().take(3_000).toMutableList()
        // Far-apart near-copies: photo 5 again as photo 2_900 (2 bits off).
        smallHashes[2_900] = smallHashes[5] xor 0b11L
        val expected = HashSet<Pair<Int, Int>>()
        for (i in small.indices) for (j in i + 1 until small.size) {
            val d = SimilarRules.hamming(smallHashes[i], smallHashes[j])
            if ((j - i <= SimilarRules.HASH_WINDOW && d <= 10) || d <= SimilarRules.FAR_MAX_DISTANCE) expected += i to j
        }
        val fast = SimilarRules.candidatePairs(small, smallHashes, maxDistance = 10)
        assertTrue(5 to 2_900 in fast)
        assertTrue(fast.containsAll(expected))
    }

    @Test
    fun `the checkpoint stops a long pass`() {
        val items = (0L until 5_000L).map { photo(it) }
        var calls = 0
        val stop = RuntimeException("stop")
        val thrown = runCatching {
            SimilarRules.candidatePairs(items, items.map { it.id }, checkpoint = { if (++calls > 3) throw stop })
        }.exceptionOrNull()
        assertEquals(stop, thrown)
    }

    @Test
    fun `unembedded photos never join`() {
        val groups = SimilarRules.cluster(2, listOf(0 to 1), listOf(vec(1f, 0f), null), minCosine = 0.5)
        assertTrue(groups.isEmpty())
    }

    @Test
    fun `keeper - eyes open, then sharpest, then most pixels, then biggest`() {
        val items = listOf(photo(1), photo(2), photo(3, w = 2000, h = 1500), photo(4, size = 9_000_000))
        val f = listOf(PhotoFeatures(0, sharpness = 50.0), PhotoFeatures(0, sharpness = 90.0, eyesOpen = 0.1f), PhotoFeatures(0, sharpness = 90.0), PhotoFeatures(0, sharpness = 50.0))
        // 2 is sharpest but eyes closed; 3 is as sharp with unknown eyes -> 3
        assertEquals(2, SimilarRules.pickKeeper(listOf(0, 1, 2, 3), items, f))
        val g = listOf(PhotoFeatures(0, sharpness = 10.0), PhotoFeatures(0, sharpness = 10.0))
        assertEquals(1, SimilarRules.pickKeeper(listOf(0, 1), listOf(photo(1), photo(2, size = 5_000_000)), g))
    }

    @Test
    fun `edited copies are kept, not offered`() {
        val keeper = photo(1)
        assertTrue(SimilarRules.isEditedCopy(photo(2, name = "IMG_1-edited.jpg"), keeper))
        assertTrue(SimilarRules.isEditedCopy(photo(3, name = "IMG_1~2.jpg"), keeper))
        assertTrue(SimilarRules.isEditedCopy(photo(4, w = 3000, h = 3000), keeper))
        assertFalse(SimilarRules.isEditedCopy(photo(5), keeper))
        val items = listOf(keeper, photo(2, name = "IMG_1-edited.jpg"), photo(5))
        val f = listOf(PhotoFeatures(0, sharpness = 99.0), PhotoFeatures(0, sharpness = 1.0), PhotoFeatures(0, sharpness = 1.0))
        val group = SimilarRules.groups(items, f, listOf(listOf(0, 1, 2))).single()
        assertEquals(keeper, group.keeper)
        assertEquals(listOf(items[1]), group.alsoKept)
        assertEquals(listOf(items[2]), group.others)
        assertEquals(3_000_000L, group.trashBytes)
    }

    @Test
    fun `a group whose only others are edited copies is not offered, nor a dismissed one`() {
        val items = listOf(photo(1), photo(2, name = "IMG_1-edited.jpg"))
        val f = listOf(PhotoFeatures(0, sharpness = 9.0), PhotoFeatures(0))
        assertTrue(SimilarRules.groups(items, f, listOf(listOf(0, 1))).isEmpty())
        val items2 = listOf(photo(1), photo(2))
        val g = SimilarRules.groups(items2, f, listOf(listOf(0, 1))).single()
        assertTrue(SimilarRules.groups(items2, f, listOf(listOf(0, 1)), dismissed = setOf(g.key)).isEmpty())
    }

    @Test
    fun `exclusions - trash, kept, excluded folders, RAW, screenshots`() {
        val p = photo(1)
        assertFalse(SimilarRules.excluded(p, inTrash = false, kept = false, excludedFolder = false))
        assertTrue(SimilarRules.excluded(p, inTrash = true, kept = false, excludedFolder = false))
        assertTrue(SimilarRules.excluded(p, inTrash = false, kept = true, excludedFolder = false))
        assertTrue(SimilarRules.excluded(p, inTrash = false, kept = false, excludedFolder = true))
        assertTrue(SimilarRules.excluded(photo(2, name = "IMG_2.dng"), false, false, false))
        assertTrue(SimilarRules.excluded(photo(3, folder = "Pictures/Screenshots"), false, false, false))
    }

    @Test
    fun `free - three groups for life, Pro - all, approve all after three seen`() {
        assertTrue(SimilarRules.canClean(isPro = false, groupsCleaned = 2))
        assertFalse(SimilarRules.canClean(isPro = false, groupsCleaned = 3))
        assertTrue(SimilarRules.canClean(isPro = true, groupsCleaned = 99))
        assertFalse(SimilarRules.approveAllEnabled(2))
        assertTrue(SimilarRules.approveAllEnabled(3))
    }

    @Test
    fun `camera folder`() {
        assertTrue(SimilarRules.isCameraFolder("DCIM/Camera"))
        assertFalse(SimilarRules.isCameraFolder("DCIM/Screenshots"))
        assertFalse(SimilarRules.isCameraFolder("Pictures/WhatsApp"))
    }

    @Test
    fun `thousands of photos with the same time stay a bounded number of pairs`() {
        val items = (0L until 3000L).map { photo(it, taken = 1_000_000L, folder = "Pictures/Restored") }
        val hashes = items.map { 0L }
        val pairs = SimilarRules.candidatePairs(items, hashes, maxDistance = 10)
        assertTrue(pairs.size <= SimilarRules.MAX_PAIRS)
    }

    @Test
    fun `a long burst still chains into one group`() {
        val items = (0L until 30L).map { photo(it, taken = 1_000L + it * 100L) }
        val pairs = SimilarRules.candidatePairs(items, items.map { it.id * 0x0F0F0F0F0FL }, maxDistance = 0)
        val same = items.map { vec(1f, 0f) }
        assertEquals(listOf(items.indices.toList()), SimilarRules.cluster(items.size, pairs, same).map { it.sorted() })
    }
}

class PhotoMathTest {
    @Test
    fun `flat image has no sharpness, a checkerboard has a lot`() {
        val flat = IntArray(16 * 16) { 128 }
        assertEquals(0.0, PhotoMath.laplacianVariance(flat, 16, 16), 1e-9)
        val board = IntArray(16 * 16) { if ((it % 16 + it / 16) % 2 == 0) 0 else 255 }
        assertTrue(PhotoMath.laplacianVariance(board, 16, 16) > 10_000.0)
    }

    @Test
    fun `quantized embeddings keep the cosine`() {
        val a = floatArrayOf(0.6f, 0.8f, 0f)
        val b = floatArrayOf(0.8f, 0.6f, 0f)
        val exact = SimilarRules.cosine(a, b)
        val q = SimilarRules.cosine(PhotoMath.dequantize(PhotoMath.quantize(a)), PhotoMath.dequantize(PhotoMath.quantize(b)))
        assertEquals(exact, q, 0.01)
    }

    @Test
    fun `luma and mean`() {
        assertEquals(255, PhotoMath.luma(0xFFFFFFFF.toInt()))
        assertEquals(0, PhotoMath.luma(0xFF000000.toInt()))
        assertEquals(50.0, PhotoMath.meanLuma(intArrayOf(0, 100)), 1e-9)
    }
}

class SimilarGainTest {
    @Test
    fun `similar frames are a measured Pro-only row, biggest first`() {
        val e = com.mrzekai.depoakilli.pro.ProGainEstimator.estimate(
            suggestedBytes = 500_000_000L,
            suggestedCount = 10,
            firstCleanupUsed = true,
            similarBytes = 1_800_000_000L,
            similarCount = 312,
        )
        assertEquals(com.mrzekai.depoakilli.pro.ProGainEstimator.Kind.SIMILAR_PHOTOS, e.rows.first().kind)
        assertTrue(e.rows.first().measured)
        assertEquals(1_800_000_000L, e.proOnlyBytes)
        assertTrue(e.qualifies)
    }

    @Test
    fun `switch off - no similar row`() {
        val e = com.mrzekai.depoakilli.pro.ProGainEstimator.estimate(0L, 0, false, similarBytes = 9_000_000_000L, similarCount = 9, similarAvailable = false)
        assertTrue(e.rows.isEmpty())
    }
}
