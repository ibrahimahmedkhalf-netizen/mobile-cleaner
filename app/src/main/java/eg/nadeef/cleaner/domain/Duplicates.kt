package eg.nadeef.cleaner.domain

/**
 * Duplicate detection, split into pure steps so the logic is unit-tested:
 *  1. bucket candidates by size (only sizes shared by 2+ files can be duplicates)
 *  2. hash the members of each bucket and group by hash
 *
 * Nothing here touches Android; the caller supplies the hasher.
 */

data class Candidate(
    val id: Long,
    val name: String,
    val size: Long,
    val modified: Long = 0L,
    /** Only used for display (thumbnail); the grouping logic never reads it. */
    val uriString: String = "",
    val mime: String? = null
)

data class DuplicateGroup(
    val hash: String,
    val size: Long,
    val items: List<Candidate>
) {
    /** Space that would be freed if every copy but one is removed. */
    val wasted: Long get() = size * (items.size - 1).coerceAtLeast(0)

    /** The copy kept by default: the oldest one, so the original usually survives. */
    val keep: Candidate get() = items.minByOrNull { it.modified } ?: items.first()
}

/** Sizes shared by more than one candidate, biggest first. */
fun sizeBuckets(files: List<Candidate>, minSize: Long = 0L): List<List<Candidate>> =
    files.asSequence()
        .filter { it.size >= minSize && it.size > 0 }
        .groupBy { it.size }
        .filterValues { it.size > 1 }
        .toList()
        .sortedByDescending { (size, list) -> size * (list.size - 1) }
        .map { it.second }

/**
 * Groups buckets by content hash. [hasher] returns null when a file cannot be read;
 * those files are skipped rather than guessed at.
 */
fun groupByHash(
    buckets: List<List<Candidate>>,
    hasher: (Candidate) -> String?
): List<DuplicateGroup> {
    val out = ArrayList<DuplicateGroup>()
    for (bucket in buckets) {
        val byHash = LinkedHashMap<String, MutableList<Candidate>>()
        for (file in bucket) {
            val hash = hasher(file) ?: continue
            byHash.getOrPut(hash) { ArrayList() }.add(file)
        }
        for ((hash, items) in byHash) {
            if (items.size > 1) {
                out.add(DuplicateGroup(hash = hash, size = items.first().size, items = items))
            }
        }
    }
    return out.sortedByDescending { it.wasted }
}

fun totalWasted(groups: List<DuplicateGroup>): Long = groups.sumOf { it.wasted }

fun totalCopies(groups: List<DuplicateGroup>): Int = groups.sumOf { it.items.size }

/**
 * For every group, select every copy except the one to keep.
 * Returns the ids of the extras.
 */
fun extraIds(groups: List<DuplicateGroup>): Set<Long> {
    val out = LinkedHashSet<Long>()
    for (g in groups) {
        val keep = g.keep.id
        for (item in g.items) if (item.id != keep) out.add(item.id)
    }
    return out
}
