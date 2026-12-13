/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The app name leaked into the English build and the About card shipped a Sri Lankan flag, so the
 * strings themselves are checked here: an English string file with Arabic in it, or a flag that is
 * not the developer's own, fails the build instead of reaching a phone.
 */
class LocalizationTest {
    private val english = File("src/main/res/values/strings.xml").readText()
    private val arabic = File("src/main/res/values-ar/strings.xml").readText()
    private val egyptian = File("src/main/res/values-ar-rEG/strings.xml").readText()

    private val arabicLetters = Regex("[\\u0600-\\u06FF]")
    private val egyptFlag = "\uD83C\uDDEA\uD83C\uDDE6"
    private val sriLankaFlag = "\uD83C\uDDF1\uD83C\uDDF0"

    private fun value(xml: String, name: String): String =
        Regex("<string name=\"$name\">(.*?)</string>", RegexOption.DOT_MATCHES_ALL)
            .find(xml)?.groupValues?.get(1)
            ?: error("no string named $name")

    @Test
    fun theEnglishStringsCarryNoArabic() {
        val offending = english.lines().filter { arabicLetters.containsMatchIn(it) }
        assertTrue("Arabic in the English strings: $offending", offending.isEmpty())
        assertEquals("Ghaima", value(english, "app_name"))
    }

    @Test
    fun theArabicStringsKeepTheArabicName() {
        assertEquals("غيمة", value(arabic, "app_name"))
        assertEquals("غيمة", value(egyptian, "app_name"))
        assertFalse("the Arabic repo label still says Ghaima", value(egyptian, "app_repo_name").contains("Ghaima"))
    }

    @Test
    fun theAboutCardSaysEgyptAndNotAnotherCountry() {
        val line = value(english, "developed_by_format")
        assertTrue("the About card does not carry the Egyptian flag", line.contains(egyptFlag))
        assertFalse("the About card carries the Sri Lankan flag", line.contains(sriLankaFlag))
        assertFalse("the Arabic About card carries a foreign flag", value(arabic, "developed_by_format").contains(sriLankaFlag))
        assertFalse("the Egyptian About card carries a foreign flag", value(egyptian, "developed_by_format").contains(sriLankaFlag))
    }

    @Test
    fun theVersionLineHasNoLatinWordInArabic() {
        assertTrue(value(english, "about_version_format").contains("v%2\$s"))
        assertFalse(
            "the Arabic version line still prints the Latin v",
            value(egyptian, "about_version_format").contains("v%2\$s"),
        )
    }
}
