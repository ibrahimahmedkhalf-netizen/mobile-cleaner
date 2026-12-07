package eg.nadeef.cleaner

import eg.nadeef.cleaner.domain.Candidate
import eg.nadeef.cleaner.domain.extraIds
import eg.nadeef.cleaner.domain.groupByHash
import eg.nadeef.cleaner.domain.sizeBuckets
import eg.nadeef.cleaner.domain.totalCopies
import eg.nadeef.cleaner.domain.totalWasted
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DuplicatesTest {

    private fun file(id: Long, size: Long, name: String = "f$id", modified: Long = id) =
        Candidate(id = id, name = name, size = size, modified = modified)

    @Test
    fun onlySizesSharedByTwoFilesBecomeBuckets() {
        val files = listOf(
            file(1, 1000), file(2, 1000),
            file(3, 500),
            file(4, 1000)
        )
        val buckets = sizeBuckets(files, minSize = 0)
        assertEquals(1, buckets.size)
        assertEquals(3, buckets.first().size)
    }

    @Test
    fun smallFilesAreSkippedWhenAMinimumIsSet() {
        val files = listOf(file(1, 100), file(2, 100), file(3, 5000), file(4, 5000))
        val buckets = sizeBuckets(files, minSize = 1000)
        assertEquals(1, buckets.size)
        assertTrue(buckets.first().all { it.size == 5000L })
    }

    @Test
    fun groupingByHashIgnoresSameSizeDifferentContent() {
        val files = listOf(file(1, 2048), file(2, 2048), file(3, 2048))
        val buckets = sizeBuckets(files)
        val groups = groupByHash(buckets) { candidate ->
            if (candidate.id == 2L) "hash-b" else "hash-a"
        }
        assertEquals(1, groups.size)
        assertEquals("hash-a", groups.first().hash)
        assertEquals(listOf(1L, 3L), groups.first().items.map { it.id })
    }

    @Test
    fun unreadableFilesAreSkippedNotGuessed() {
        val files = listOf(file(1, 4096), file(2, 4096))
        val groups = groupByHash(sizeBuckets(files)) { candidate ->
            if (candidate.id == 2L) null else "hash-a"
        }
        assertTrue(groups.isEmpty())
    }

    @Test
    fun wastedSpaceCountsEveryCopyButOne() {
        val files = listOf(file(1, 1000), file(2, 1000), file(3, 1000))
        val groups = groupByHash(sizeBuckets(files)) { "same" }
        assertEquals(2000L, groups.first().wasted)
        assertEquals(2000L, totalWasted(groups))
        assertEquals(3, totalCopies(groups))
    }

    @Test
    fun extrasKeepTheOldestCopy() {
        val files = listOf(
            file(1, 1000, modified = 300),
            file(2, 1000, modified = 100),
            file(3, 1000, modified = 200)
        )
        val groups = groupByHash(sizeBuckets(files)) { "same" }
        assertEquals(2L, groups.first().keep.id)
        assertEquals(setOf(1L, 3L), extraIds(groups))
    }

    @Test
    fun groupsAreSortedByWastedSpace() {
        val files = listOf(
            file(1, 100), file(2, 100),
            file(3, 9000), file(4, 9000)
        )
        val groups = groupByHash(sizeBuckets(files)) { c ->
            if (c.size == 100L) "small" else "big"
        }
        assertEquals(listOf("big", "small"), groups.map { it.hash })
    }
}
