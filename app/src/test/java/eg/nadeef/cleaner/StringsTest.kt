package eg.nadeef.cleaner

import eg.nadeef.cleaner.text.Lang
import eg.nadeef.cleaner.text.T
import eg.nadeef.cleaner.text.Text
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StringsTest {

    @Test
    fun bothLanguagesHaveExactlyTheSameKeys() {
        assertEquals(Text.ar.keys, Text.en.keys)
    }

    @Test
    fun noStringIsBlank() {
        for ((key, value) in Text.ar) assertTrue("Arabic string $key is blank", value.isNotBlank())
        for ((key, value) in Text.en) assertTrue("English string $key is blank", value.isNotBlank())
    }

    @Test
    fun placeholdersMatchBetweenLanguages() {
        for (key in Text.ar.keys) {
            val arCount = Regex("\\{\\d}").findAll(Text.ar.getValue(key)).count()
            val enCount = Regex("\\{\\d}").findAll(Text.en.getValue(key)).count()
            assertEquals("placeholders differ for $key", arCount, enCount)
        }
    }

    @Test
    fun tFormatsPlaceholdersAndFallsBackToTheKey() {
        val ar = T(Lang.AR)
        val en = T(Lang.EN)
        assertTrue(ar.f("dupes_groups_found", 3).contains("3"))
        assertTrue(en.f("dupes_wasted", "12 MB").contains("12 MB"))
        assertEquals("missing_key", ar["missing_key"])
    }

    @Test
    fun arabicIsTheDefaultLanguage() {
        assertEquals(Lang.AR, Lang.from(null))
        assertEquals(Lang.AR, Lang.from("ar"))
        assertEquals(Lang.EN, Lang.from("en"))
    }
}
