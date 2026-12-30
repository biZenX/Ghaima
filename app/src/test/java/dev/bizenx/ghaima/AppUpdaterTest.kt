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

    @Test
    fun autoPromptHandles12HourReminderAlreadyUpdatedClockSkewAndNewerRelease() {
        val hour = 60 * 60_000L
        val t0 = 1_700_000_000_000L

        // Already on latest or newer -> never prompt
        assertFalse(AppUpdater.shouldAutoPrompt("1.1.0", "1.1.0", null, 0L, t0))
        assertFalse(AppUpdater.shouldAutoPrompt("1.1.0", "1.2.0", "1.1.0", t0 - 24 * hour, t0))

        // Dismissed same version < 12h ago -> suppress
        assertFalse(AppUpdater.shouldAutoPrompt("1.1.0", "1.0.0", "1.1.0", t0, t0 + 11 * hour))

        // Dismissed same version >= 12h ago -> remind again
        assertTrue(AppUpdater.shouldAutoPrompt("1.1.0", "1.0.0", "1.1.0", t0, t0 + 12 * hour))

        // Newer version released after dismissing older update -> prompt immediately
        assertTrue(AppUpdater.shouldAutoPrompt("1.2.0", "1.0.0", "1.1.0", t0, t0 + 1 * hour))

        // Phone clock jumped backwards (now < dismissedAt) -> never stay stuck suppressed
        assertTrue(AppUpdater.shouldAutoPrompt("1.1.0", "1.0.0", "1.1.0", t0, t0 - 2 * hour))
    }

    @Test
    fun autoPromptTriggersImmediatelyForNewPatchReleaseAndRespects12HourSnooze() {
        val hour = 60 * 60_000L
        val t0 = 1_700_000_000_000L

        assertTrue(AppUpdater.shouldAutoPrompt("2.0.2", "2.0.1", null, 0L, t0))
        assertTrue(AppUpdater.shouldAutoPrompt("2.0.2", "2.0.1", "2.0.1", t0 - 1 * hour, t0))
        assertFalse(AppUpdater.shouldAutoPrompt("2.0.2", "2.0.1", "2.0.2", t0, t0 + 11 * hour))
        assertTrue(AppUpdater.shouldAutoPrompt("2.0.2", "2.0.1", "2.0.2", t0, t0 + 12 * hour))
    }

    @Test
    fun trustedApkUrlAllowsOnlyHttpsGitHubHosts() {
        assertTrue(AppUpdater.isTrustedApkUrl("https://github.com/biZenX/Ghaima/releases/download/v2.0.2/app.apk"))
        assertTrue(AppUpdater.isTrustedApkUrl("https://objects.githubusercontent.com/github-production-release-asset/123"))
        assertTrue(AppUpdater.isTrustedApkUrl("https://release-assets.githubusercontent.com/abc.apk"))
        assertFalse(AppUpdater.isTrustedApkUrl("http://github.com/biZenX/Ghaima/releases/download/v2.0.2/app.apk"))
        assertFalse(AppUpdater.isTrustedApkUrl("https://evil.example.com/app.apk"))
        assertFalse(AppUpdater.isTrustedApkUrl("https://github.com.evil.example/app.apk"))
        assertFalse(AppUpdater.isTrustedApkUrl("https://notgithubusercontent.com/app.apk"))
    }

    @Test
    fun sanitizeVersionForFileRemovesTraversalCharacters() {
        assertEquals("2.0.2", AppUpdater.sanitizeVersionForFile("2.0.2"))
        assertEquals("_.._evil", AppUpdater.sanitizeVersionForFile("../../evil"))
        assertEquals("update", AppUpdater.sanitizeVersionForFile("..."))
        assertFalse(AppUpdater.sanitizeVersionForFile("../../evil/app").contains("/"))
        assertFalse(AppUpdater.sanitizeVersionForFile("..\\..\\evil").contains("\\"))
    }
}
