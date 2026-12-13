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
 * The English build once shipped the Arabic app name and the About card carried a Sri Lankan flag,
 * so the strings themselves are checked here rather than spot by spot.
 *
 * The rule for mixed scripts needs no hand-kept list of every brand name: a Latin word in an Arabic
 * string is allowed only when the same word is in that key's English string, which is what a proper
 * noun or a unit shared by both languages looks like. A word that exists only on the Arabic side is
 * a translation that was missed. The one deliberate exception is the product name, which stays
 * Latin everywhere by the owner's decision, so it is named here explicitly.
 */
class LocalizationTest {
    private val english = File("src/main/res/values/strings.xml").readText()
    private val arabic = File("src/main/res/values-ar/strings.xml").readText()
    private val egyptian = File("src/main/res/values-ar-rEG/strings.xml").readText()

    private val arabicLetters = Regex("[\\u0600-\\u06FF]")
    private val latinWords = Regex("[A-Za-z]+")
    private val formatSpec = Regex("%[0-9]+\\$[-+ 0#]*[0-9]*[a-zA-Z]|%[-+ 0#]*[0-9]*[a-zA-Z]")
    private val egyptFlag = "\uD83C\uDDEA\uD83C\uDDEC"
    private val sriLankaFlag = "\uD83C\uDDF1\uD83C\uDDF0"

    // The product name, in Latin letters in every locale: an Arabic launcher label does not work
    // on some phones, so Ghaima is the one word that stays Latin inside Arabic prose.
    private val productName = "Atmo"

    private fun entries(xml: String): Map<String, String> =
        Regex("<string name=\"([^\"]+)\"[^>]*>(.*?)</string>", RegexOption.DOT_MATCHES_ALL)
            .findAll(xml)
            .associate { it.groupValues[1] to it.groupValues[2] }

    // Android decodes \uXXXX escapes in string resources, so the file text has to be decoded the
    // same way before a flag can be compared to the character it renders as.
    private fun decoded(text: String): String =
        Regex("\\\\u([0-9A-Fa-f]{4})").replace(text) { it.groupValues[1].toInt(16).toChar().toString() }

    private fun value(xml: String, name: String): String = decoded(entries(xml)[name] ?: error("no string named $name"))

    private fun words(text: String): Set<String> {
        val plain = decoded(text).replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")
        return latinWords.findAll(formatSpec.replace(plain, " ")).map { it.value }.toSet()
    }

    @Test
    fun everyLocaleDefinesTheSameStrings() {
        val keys = entries(english).keys
        assertEquals("the Arabic file is missing or has extra keys", keys, entries(arabic).keys)
        assertEquals("the Egyptian file is missing or has extra keys", keys, entries(egyptian).keys)
    }

    @Test
    fun theProductNameIsLatinEverywhere() {
        listOf(english, arabic, egyptian).forEach { xml ->
            assertEquals(productName, value(xml, "app_name"))
        }
    }

    @Test
    fun theEnglishStringsCarryNoArabic() {
        val offending = entries(english).filterValues { arabicLetters.containsMatchIn(it) }.keys
        assertTrue("Arabic in the English strings: $offending", offending.isEmpty())
    }

    @Test
    fun theArabicStringsCarryNoEnglishProse() {
        val source = entries(english)
        listOf("values-ar" to arabic, "values-ar-rEG" to egyptian).forEach { (name, xml) ->
            val offenders = entries(xml).filter { (key, text) ->
                val shared = words(source[key].orEmpty())
                words(text).any { it != productName && it !in shared }
            }.keys
            assertTrue("Latin words with no English counterpart in $name: $offenders", offenders.isEmpty())
        }
    }

    @Test
    fun theArabicBuildNamesItselfInLatin() {
        assertTrue(value(arabic, "app_repo_name").contains(productName))
        assertTrue(value(egyptian, "app_repo_name").contains(productName))
    }

    @Test
    fun theAboutCardSaysEgyptAndNotAnotherCountry() {
        val line = value(english, "developed_by_format")
        assertTrue("the About card does not carry the Egyptian flag", line.contains(egyptFlag))
        assertFalse("the About card carries the Sri Lankan flag", line.contains(sriLankaFlag))
        assertTrue("the Arabic About card does not carry the Egyptian flag", value(arabic, "developed_by_format").contains(egyptFlag))
        assertTrue("the Egyptian About card does not carry the Egyptian flag", value(egyptian, "developed_by_format").contains(egyptFlag))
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

    @Test
    fun noUserFacingTextIsHardcodedInCode() {
        val sources = File("src/main/java").walkTopDown().filter { it.isFile && it.extension == "kt" }
        val offenders = mutableListOf<String>()
        sources.forEach { file ->
            val text = file.readText()
                .replace(Regex("/\\*.*?\\*/", RegexOption.DOT_MATCHES_ALL), " ")
                .replace(Regex("//[^\n]*"), " ")
            Regex("\"([^\"\\\\\\n]*)\"").findAll(text).forEach { match ->
                val literal = match.groupValues[1]
                if (arabicLetters.containsMatchIn(literal) && literal.length > 1) {
                    offenders += "${file.path}: $literal"
                }
            }
        }
        assertTrue("Arabic text hardcoded in code: $offenders", offenders.isEmpty())
    }
}
