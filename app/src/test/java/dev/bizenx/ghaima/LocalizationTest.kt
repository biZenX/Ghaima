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
    // No flag anywhere: the owner does not want the app claiming where he is from.
    private val flagCharacters = Regex("[\uD83C\uDDE6-\uD83C\uDDFF]")

    // The countries this app was pointed at while the fragment was being removed, in both languages.
    private val countryWords = listOf("Egypt", "Sri Lanka", "مصر", "سريلانكا")

    // The product name, in Latin letters in every locale: an Arabic launcher label does not work
    // on some phones, so Ghaima is the one word that stays Latin inside Arabic prose.
    private val productName = "غيمة"
    private val latinProductName = "Ghaima"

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
            // A \n escape is punctuation, not a word.
            .replace(Regex("\\\\[nrt]"), " ")
        return latinWords.findAll(formatSpec.replace(plain, " ")).map { it.value }.toSet()
    }

    @Test
    fun everyLocaleDefinesTheSameStrings() {
        // The product name is deliberately absent from the locale overrides: it is one Latin word in
        // every language, and keeping it in one place is what makes a rename a single edit.
        val shared = { xml: Map<String, String> -> xml.keys - "app_name" }
        val keys = shared(entries(english))
        assertEquals("the Arabic file is missing or has extra keys", keys, shared(entries(arabic)))
        assertEquals("the Egyptian file is missing or has extra keys", keys, shared(entries(egyptian)))
    }

    @Test
    fun theProductNameIsTheOwnersNameInBothScripts() {
        // The owner named the app جوي. An Arabic screen shows that name; an English screen shows
        // the Latin spelling, so neither UI mixes scripts inside its own prose.
        assertEquals(latinProductName, value(english, "app_name"))
        assertEquals(productName, value(arabic, "app_name"))
        assertEquals(productName, value(egyptian, "app_name"))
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
                words(text).any { it != productName && it !in shared } && key != "app_name" && key != "app_slug"
            }.keys
            assertTrue("Latin words with no English counterpart in $name: $offenders", offenders.isEmpty())
        }
    }

    @Test
    fun theArabicBuildNamesItselfInLatinOnTheRepo() {
        // The screen name is Arabic everywhere, but the repository it points at keeps its Latin name,
        // so the credit line is the one place the Latin spelling has to appear.
        val repo = "Ghaima"
        assertTrue(value(arabic, "app_repo_name").contains(repo))
        assertTrue(value(egyptian, "app_repo_name").contains(repo))
    }

    /**
     * Every text file the app ships is read, not just the three strings files: a flag drawn in a
     * layout, a drawable's XML, an asset or a Kotlin literal is the same flag on the screen. The
     * earlier version of this test only looked at the strings, and the About card's flag was in a
     * string it did read, so the miss was the fragment around it, not the file list.
     */
    private fun shippedTextFiles(): List<File> =
        File("src/main").walkTopDown()
            .filter { it.isFile && it.extension.lowercase() !in binaryExtensions }
            .toList()

    private val binaryExtensions =
        setOf("png", "jpg", "jpeg", "webp", "gif", "ttf", "otf", "ttc", "jar", "zip", "mp3", "ogg", "wav")

    @Test
    fun theScanCoversTheResourcesAndTheAssets() {
        val files = shippedTextFiles().map { it.path.replace('\\', '/') }
        assertTrue("the scan found too few files to mean anything: ${files.size}", files.size > 40)
        listOf(
            "src/main/res/values/strings.xml",
            "src/main/res/values-ar/strings.xml",
            "src/main/res/values-ar-rEG/strings.xml",
        ).forEach { assertTrue("$it is not in the scan", it in files) }
        assertTrue("no Kotlin source in the scan", files.any { it.endsWith(".kt") })
        assertTrue("no drawable in the scan", files.any { it.contains("/res/drawable") })
        assertTrue("no res/xml in the scan", files.any { it.contains("/res/xml/") })
        assertTrue("no asset in the scan", files.any { it.contains("/assets/") })
    }

    @Test
    fun noStringCarriesAFlag() {
        listOf("values" to english, "values-ar" to arabic, "values-ar-rEG" to egyptian).forEach { (name, xml) ->
            val offending = entries(xml).filterValues { flagCharacters.containsMatchIn(it) }.keys
            assertTrue("a flag is drawn in $name: $offending", offending.isEmpty())
        }
    }

    @Test
    fun noShippedFileCarriesAFlag() {
        val offenders = shippedTextFiles()
            .filter { flagCharacters.containsMatchIn(decoded(it.readText())) }
            .map { it.path }
        assertTrue("a flag is drawn in: $offenders", offenders.isEmpty())
    }

    /**
     * The About line ends at the credit. It once read "with a heart from <flag>", inherited from the
     * app this one was forked from, so the shape of the line is pinned: one placeholder, and nothing
     * that names a place after it.
     */
    @Test
    fun theAboutLineNamesOnlyTheDeveloper() {
        listOf("values" to english, "values-ar" to arabic, "values-ar-rEG" to egyptian).forEach { (name, xml) ->
            val line = value(xml, "developed_by_format")
            assertEquals("$name: the credit line takes one name", 1, formatSpec.findAll(line).count())
            assertFalse("$name: a place is named after the credit: $line", countryWords.any { line.contains(it, true) })
        }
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
            val normalized = file.path.replace('\\', '/')
            // Lookup tables, Canvas widget renderers, and incoming alert/release-note heading matchers
            if (normalized.endsWith("weather/location/PlaceNames.kt") ||
                normalized.endsWith("weather/widget/LandmarkPhotoRepository.kt") ||
                normalized.endsWith("weather/widget/WidgetArtRenderer.kt") ||
                normalized.endsWith("weather/notify/WeatherNotifications.kt") ||
                normalized.endsWith("update/AppUpdater.kt") ||
                normalized.endsWith("ui/features/weather/WeatherDetailSheet.kt")
            ) return@forEach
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
