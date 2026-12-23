/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima

import dev.bizenx.ghaima.update.AppUpdater
import dev.bizenx.ghaima.update.ReleaseInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdaterTest {

    @Test
    fun versionComparisonHandlesPrefixesAndMultiDigitSegments() {
        assertTrue(AppUpdater.isNewerVersion("v1.1.0", "1.0.0"))
        assertTrue(AppUpdater.isNewerVersion("1.0.10", "1.0.2"))
        assertTrue(AppUpdater.isNewerVersion("2.0", "1.9.9"))
        assertTrue(AppUpdater.isNewerVersion("v1.0.1-beta", "1.0.0"))
        assertFalse(AppUpdater.isNewerVersion("v1.0.0", "1.0.0"))
        assertFalse(AppUpdater.isNewerVersion("1.0.0", "1.0.1"))
        assertFalse(AppUpdater.isNewerVersion("0.9.9", "1.0.0"))
    }

    @Test
    fun parseBilingualNotesSplitsMarkdownHeadings() {
        val body = """
            ## العربية
            - أيقونة متغيرة حسب الطقس والوقت
            - نظام التحديث الداخلي

            ## English
            - Dynamic glassmorphic app icon
            - In-app update checker
        """.trimIndent()

        val (ar, en, _) = AppUpdater.parseBilingualNotes(body)
        assertEquals("- أيقونة متغيرة حسب الطقس والوقت\n- نظام التحديث الداخلي", ar)
        assertEquals("- Dynamic glassmorphic app icon\n- In-app update checker", en)

        val release = ReleaseInfo(
            versionName = "1.1.0",
            tagName = "v1.1.0",
            apkUrl = "https://example.com/app.apk",
            apkSizeBytes = 1024L,
            notesAr = ar,
            notesEn = en,
            fallbackNotes = body,
            htmlUrl = "https://example.com",
        )
        assertTrue(release.notesForLanguage("ar").contains("أيقونة متغيرة"))
        assertTrue(release.notesForLanguage("en").contains("Dynamic glassmorphic"))
    }

    @Test
    fun parseBilingualNotesSplitsHtmlCommentMarkers() {
        val body = """
            <!-- lang:ar -->
            - إصلاح الترجمة العربية
            <!-- /lang:ar -->
            <!-- lang:en -->
            - Fixed Arabic localization
            <!-- /lang:en -->
        """.trimIndent()

        val (ar, en, _) = AppUpdater.parseBilingualNotes(body)
        assertEquals("- إصلاح الترجمة العربية", ar)
        assertEquals("- Fixed Arabic localization", en)
    }

    @Test
    fun parseBilingualNotesFallsBackToFullTextWhenSingleLanguage() {
        val body = "General bug fixes and stability improvements."
        val (ar, en, fallback) = AppUpdater.parseBilingualNotes(body)
        assertNull(ar)
        assertNull(en)
        assertEquals(body, fallback)

        val release = ReleaseInfo(
            versionName = "1.0.1",
            tagName = "v1.0.1",
            apkUrl = "https://example.com/app.apk",
            apkSizeBytes = 0L,
            notesAr = ar,
            notesEn = en,
            fallbackNotes = fallback,
            htmlUrl = "https://example.com",
        )
        assertEquals(body, release.notesForLanguage("ar"))
        assertEquals(body, release.notesForLanguage("en"))
    }
}
