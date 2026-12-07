package eg.nadeef.cleaner.domain

import eg.nadeef.cleaner.text.Lang

/** Human-readable byte sizes. Pure, so it is unit-tested without Android. */
object SizeFormat {

    private const val KB = 1024.0
    private const val MB = KB * 1024
    private const val GB = MB * 1024
    private const val TB = GB * 1024

    private fun units(lang: Lang): Array<String> = if (lang == Lang.EN) {
        arrayOf("B", "KB", "MB", "GB", "TB")
    } else {
        arrayOf("بايت", "ك.ب", "م.ب", "ج.ب", "ت.ب")
    }

    fun bytes(value: Long, lang: Lang = Lang.AR): String {
        val v = if (value < 0) 0L else value
        val u = units(lang)
        if (v < 1024L) return "$v ${u[0]}"
        val (scaled, index) = when {
            v < 1024L * 1024 -> v / KB to 1
            v < 1024L * 1024 * 1024 -> v / MB to 2
            v < 1024L * 1024 * 1024 * 1024 -> v / GB to 3
            else -> v / TB to 4
        }
        val text = if (scaled >= 100) String.format(java.util.Locale.US, "%.0f", scaled)
        else String.format(java.util.Locale.US, "%.1f", scaled)
        return "$text ${u[index]}"
    }

    fun percent(part: Long, whole: Long): Int {
        if (whole <= 0L) return 0
        return ((part.toDouble() / whole.toDouble()) * 100.0).toInt().coerceIn(0, 100)
    }

    fun fraction(part: Long, whole: Long): Float {
        if (whole <= 0L) return 0f
        return (part.toDouble() / whole.toDouble()).toFloat().coerceIn(0f, 1f)
    }
}
