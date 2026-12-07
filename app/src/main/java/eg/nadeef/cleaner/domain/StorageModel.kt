package eg.nadeef.cleaner.domain

/** Storage numbers as the system reports them. */
data class StorageSummary(
    val totalBytes: Long,
    val freeBytes: Long,
    val imagesBytes: Long,
    val videoBytes: Long,
    val audioBytes: Long,
    val docsBytes: Long
) {
    val usedBytes: Long get() = (totalBytes - freeBytes).coerceAtLeast(0)

    /** Used space the media categories do not explain (system, apps, everything else). */
    val otherBytes: Long
        get() = (usedBytes - imagesBytes - videoBytes - audioBytes - docsBytes).coerceAtLeast(0)
}

data class CategorySlice(val labelKey: String, val bytes: Long, val colorArgb: Long)

fun StorageSummary.slices(): List<CategorySlice> = listOf(
    CategorySlice("home_cat_images", imagesBytes, 0xFF2E7D6F),
    CategorySlice("home_cat_video", videoBytes, 0xFF3C6E9E),
    CategorySlice("home_cat_audio", audioBytes, 0xFF8C6BB1),
    CategorySlice("home_cat_docs", docsBytes, 0xFFB58A3C),
    CategorySlice("home_cat_other", otherBytes, 0xFF5A6B6B),
    CategorySlice("home_cat_free", freeBytes, 0xFFCBD8D6)
)
