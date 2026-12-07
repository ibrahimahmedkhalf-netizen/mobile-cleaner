package eg.nadeef.cleaner

import eg.nadeef.cleaner.domain.SizeFormat
import eg.nadeef.cleaner.text.Lang
import org.junit.Assert.assertEquals
import org.junit.Test

class SizeFormatTest {

    @Test
    fun bytesUnderOneKiloArePlain() {
        assertEquals("0 بايت", SizeFormat.bytes(0, Lang.AR))
        assertEquals("512 بايت", SizeFormat.bytes(512, Lang.AR))
        assertEquals("512 B", SizeFormat.bytes(512, Lang.EN))
    }

    @Test
    fun kilobytesAndMegabytesKeepOneDecimal() {
        assertEquals("1.0 ك.ب", SizeFormat.bytes(1024, Lang.AR))
        assertEquals("1.5 م.ب", SizeFormat.bytes((1.5 * 1024 * 1024).toLong(), Lang.AR))
        assertEquals("2.5 MB", SizeFormat.bytes((2.5 * 1024 * 1024).toLong(), Lang.EN))
    }

    @Test
    fun largeValuesDropTheDecimal() {
        val bytes = 250L * 1024 * 1024 * 1024
        assertEquals("250 ج.ب", SizeFormat.bytes(bytes, Lang.AR))
        assertEquals("250 GB", SizeFormat.bytes(bytes, Lang.EN))
    }

    @Test
    fun negativeValuesAreTreatedAsZero() {
        assertEquals("0 بايت", SizeFormat.bytes(-5, Lang.AR))
    }

    @Test
    fun percentAndFractionAreClamped() {
        assertEquals(50, SizeFormat.percent(50, 100))
        assertEquals(0, SizeFormat.percent(50, 0))
        assertEquals(100, SizeFormat.percent(200, 100))
        assertEquals(0.25f, SizeFormat.fraction(1, 4), 0.0001f)
        assertEquals(0f, SizeFormat.fraction(1, 0), 0.0001f)
    }
}
