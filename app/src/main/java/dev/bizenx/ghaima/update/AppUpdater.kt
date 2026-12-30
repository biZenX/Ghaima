/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.core.content.FileProvider
import dev.bizenx.ghaima.BuildConfig
import dev.bizenx.ghaima.R
import dev.bizenx.ghaima.data.repository.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class ReleaseInfo(
    val versionName: String,
    val tagName: String,
    val apkUrl: String,
    val apkSizeBytes: Long,
    val notesAr: String?,
    val notesEn: String?,
    val fallbackNotes: String,
    val htmlUrl: String,
) {
    fun notesForLanguage(langTag: String): String =
        if (langTag == "ar") {
            notesAr?.takeIf { it.isNotBlank() } ?: fallbackNotes
        } else {
            notesEn?.takeIf { it.isNotBlank() } ?: fallbackNotes
        }
}

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: ReleaseInfo) : UpdateState
    data class Downloading(
        val release: ReleaseInfo,
        val progress: Float,
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) : UpdateState
    data class ReadyToInstall(val release: ReleaseInfo, val apkFile: File, val needsPermission: Boolean = false) : UpdateState
    data class Error(@StringRes val messageRes: Int, val release: ReleaseInfo? = null) : UpdateState
}

object AppUpdater {
    private const val RELEASES_API = "https://api.github.com/repos/biZenX/Ghaima/releases/latest"
    private const val AUTO_CHECK_COOLDOWN_MS = 90_000L
    private const val REMIND_INTERVAL_MS = 12 * 60 * 60_000L
    private const val CONNECT_TIMEOUT_MS = 12_000
    private const val READ_TIMEOUT_MS = 20_000
    private const val MAX_RELEASE_JSON_BYTES = 1024 * 1024
    private const val UPDATES_DIR = "updates"
    private val SAFE_VERSION_CHARS = Regex("[^A-Za-z0-9._-]")

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    @Volatile
    private var lastAutoCheckElapsedMs = 0L

    private val downloadInFlight = java.util.concurrent.atomic.AtomicBoolean(false)

    /**
     * Pure decision helper for whether an automatic update prompt should be shown.
     * Handles:
     * - Already on latest (or newer) version -> never prompt
     * - Dismissed same version within 12h -> suppress
     * - Dismissed same version >= 12h ago -> re-remind
     * - Phone clock jumped backwards (now < dismissedAtMs) -> do not stay stuck suppressed
     * - A newer version released after dismissal -> prompt immediately
     */
    internal fun shouldAutoPrompt(
        remoteVersion: String,
        localVersion: String,
        skippedVersion: String?,
        dismissedAtMs: Long,
        nowMs: Long,
    ): Boolean {
        if (!isNewerVersion(remoteVersion, localVersion)) return false
        if (skippedVersion.isNullOrBlank() || remoteVersion != skippedVersion) return true
        if (dismissedAtMs <= 0L || nowMs < dismissedAtMs) return true
        return (nowMs - dismissedAtMs) >= REMIND_INTERVAL_MS
    }

    internal fun isTrustedApkUrl(rawUrl: String): Boolean {
        val parsed = runCatching { URL(rawUrl) }.getOrNull() ?: return false
        if (!parsed.protocol.equals("https", ignoreCase = true)) return false
        val host = parsed.host.lowercase(Locale.ROOT)
        return host == "github.com" || host.endsWith(".githubusercontent.com")
    }

    internal fun sanitizeVersionForFile(version: String): String =
        version.trim().replace(SAFE_VERSION_CHARS, "_").trim('.').ifBlank { "update" }.take(64)

    internal fun isNewerVersion(remote: String, local: String): Boolean {
        val remoteParts = parseVersionParts(remote)
        val localParts = parseVersionParts(local)
        val maxLen = maxOf(remoteParts.size, localParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val l = localParts.getOrElse(i) { 0 }
            if (r > l) return true
            if (r < l) return false
        }
        return false
    }

    private fun parseVersionParts(raw: String): List<Int> =
        raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
            .split('.')
            .map { it.toIntOrNull() ?: 0 }

    /**
     * Parses bilingual GitHub release notes into (arabicNotes, englishNotes, fallbackNotes).
     * Supports:
     * 1. HTML comment markers: `<!-- lang:ar --> ... <!-- /lang:ar -->` and `<!-- lang:en --> ... <!-- /lang:en -->`
     * 2. Markdown headings: `## العربية` / `### العربية` / `## التغييرات` and `## English` / `### English` / `## What's Changed`
     */
    internal fun parseBilingualNotes(body: String): Triple<String?, String?, String> {
        val normalized = body.replace("\r\n", "\n").trim()
        if (normalized.isBlank()) return Triple(null, null, "")

        val commentAr = Regex("<!--\\s*lang:ar\\s*-->(.*?)<!--\\s*/lang:ar\\s*-->", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
            .find(normalized)?.groupValues?.get(1)?.trim()
        val commentEn = Regex("<!--\\s*lang:en\\s*-->(.*?)<!--\\s*/lang:en\\s*-->", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
            .find(normalized)?.groupValues?.get(1)?.trim()

        if (!commentAr.isNullOrBlank() || !commentEn.isNullOrBlank()) {
            val cleaned = normalized
                .replace(Regex("<!--\\s*/?lang:(ar|en)\\s*-->", RegexOption.IGNORE_CASE), "")
                .trim()
            return Triple(commentAr?.ifBlank { null }, commentEn?.ifBlank { null }, cleaned)
        }

        // Split by level-2 or level-3 headings
        val headingRegex = Regex("(?m)^#{2,3}\\s+(.+?)\\s*$")
        val matches = headingRegex.findAll(normalized).toList()
        var arText: String? = null
        var enText: String? = null
        for (i in matches.indices) {
            val title = matches[i].groupValues[1].trim().lowercase()
            val start = matches[i].range.last + 1
            val end = if (i + 1 < matches.size) matches[i + 1].range.first else normalized.length
            val sectionBody = normalized.substring(start, end).trim()
            if (sectionBody.isBlank()) continue
            when {
                title.contains("العربية") || title.contains("عربي") || title.contains("التغييرات") || title == "ar" ->
                    arText = sectionBody
                title.contains("english") || title.contains("what's changed") || title.contains("changes") || title == "en" ->
                    enText = sectionBody
            }
        }
        return Triple(arText, enText, normalized)
    }

    suspend fun checkForUpdate(context: Context, manual: Boolean = false): UpdateState {
        if (BuildConfig.PLAY_BUILD) return UpdateState.UpToDate
        // Never clobber an active download or a ready-to-install APK.
        val current = _state.value
        if (current is UpdateState.Downloading || current is UpdateState.ReadyToInstall) {
            return current
        }
        val appContext = context.applicationContext
        val settings = SettingsRepository(appContext)
        val now = System.currentTimeMillis()
        val elapsedNow = SystemClock.elapsedRealtime()

        // If the user already updated to (or past) a previously dismissed version, clear stale reminder state.
        val skipped = settings.getSkippedUpdateVersion()
        if (skipped != null && !isNewerVersion(skipped, BuildConfig.VERSION_NAME)) {
            settings.setSkippedUpdateVersion(null)
            settings.setUpdateDismissedAtMs(0L)
        }

        if (!manual) {
            val dismissedAt = settings.getUpdateDismissedAtMs()
            val reminderDue = dismissedAt > 0L && (now < dismissedAt || now - dismissedAt >= REMIND_INTERVAL_MS)
            val checkedRecently = lastAutoCheckElapsedMs > 0L &&
                elapsedNow >= lastAutoCheckElapsedMs &&
                (elapsedNow - lastAutoCheckElapsedMs) < AUTO_CHECK_COOLDOWN_MS
            if (!reminderDue && checkedRecently) return _state.value
        }

        _state.value = UpdateState.Checking
        val result = withContext(Dispatchers.IO) {
            runCatching { fetchLatestRelease() }
        }

        val next = result.fold(
            onSuccess = { release ->
                settings.setLastUpdateCheckMs(now)
                lastAutoCheckElapsedMs = elapsedNow
                if (release != null && isNewerVersion(release.versionName, BuildConfig.VERSION_NAME)) {
                    val prompt = manual || shouldAutoPrompt(
                        remoteVersion = release.versionName,
                        localVersion = BuildConfig.VERSION_NAME,
                        skippedVersion = settings.getSkippedUpdateVersion(),
                        dismissedAtMs = settings.getUpdateDismissedAtMs(),
                        nowMs = now,
                    )
                    if (prompt) UpdateState.Available(release) else UpdateState.Idle
                } else {
                    settings.setSkippedUpdateVersion(null)
                    settings.setUpdateDismissedAtMs(0L)
                    UpdateState.UpToDate
                }
            },
            onFailure = {
                if (manual) UpdateState.Error(R.string.update_check_failed) else UpdateState.Idle
            },
        )
        _state.value = next
        return next
    }

    fun dismiss(context: Context, versionToSkip: String? = null) {
        if (!versionToSkip.isNullOrBlank()) {
            val settings = SettingsRepository(context)
            settings.setSkippedUpdateVersion(versionToSkip)
            settings.setUpdateDismissedAtMs(System.currentTimeMillis())
        }
        _state.value = UpdateState.Idle
    }

    fun clearTransientState() {
        val current = _state.value
        if (current is UpdateState.UpToDate || current is UpdateState.Error) {
            _state.value = UpdateState.Idle
        }
    }

    private fun fetchLatestRelease(): ReleaseInfo? {
        val conn = (URL(RELEASES_API).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "Ghaima-Android/${BuildConfig.VERSION_NAME}")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("GitHub API HTTP $code")
            }
            val text = readLimited(conn.inputStream, MAX_RELEASE_JSON_BYTES)
            val json = JSONObject(text)
            val tagName = json.optString("tag_name").trim()
            if (tagName.isBlank()) return null
            val versionName = tagName.removePrefix("v").removePrefix("V")
            val body = json.optString("body").orEmpty()
            val htmlUrl = json.optString("html_url").orEmpty()
            val assets = json.optJSONArray("assets") ?: return null
            var apkUrl: String? = null
            var apkSize = 0L
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name")
                if (name.endsWith(".apk", ignoreCase = true)) {
                    apkUrl = asset.optString("browser_download_url")
                    apkSize = asset.optLong("size", 0L)
                    break
                }
            }
            val finalUrl = apkUrl?.takeIf { isTrustedApkUrl(it) } ?: return null
            val (notesAr, notesEn, fallback) = parseBilingualNotes(body)
            return ReleaseInfo(
                versionName = versionName,
                tagName = tagName,
                apkUrl = finalUrl,
                apkSizeBytes = apkSize,
                notesAr = notesAr,
                notesEn = notesEn,
                fallbackNotes = fallback,
                htmlUrl = htmlUrl,
            )
        } finally {
            conn.disconnect()
        }
    }

    suspend fun downloadUpdate(context: Context, release: ReleaseInfo) {
        if (!downloadInFlight.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        _state.value = UpdateState.Downloading(release, 0f, 0L, release.apkSizeBytes)

        try {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = File(appContext.cacheDir, UPDATES_DIR).apply { mkdirs() }
                    val safeVersion = sanitizeVersionForFile(release.versionName)
                    val targetFile = File(dir, "Ghaima-$safeVersion.apk")
                    // Reuse already-downloaded intact APK instead of re-downloading
                    if (targetFile.isFile && targetFile.length() > 0L &&
                        (release.apkSizeBytes <= 0L || targetFile.length() == release.apkSizeBytes)
                    ) {
                        return@runCatching targetFile
                    }
                    // Clean old files and download atomically into a .part file
                    dir.listFiles()?.forEach { it.delete() }
                    val partFile = File(dir, "Ghaima-$safeVersion.apk.part")
                    try {
                        downloadWithRedirects(release.apkUrl, partFile, release.apkSizeBytes) { progress, downloaded, total ->
                            _state.value = UpdateState.Downloading(release, progress, downloaded, total)
                        }
                        if (!partFile.isFile || partFile.length() <= 0L ||
                            (release.apkSizeBytes > 0L && partFile.length() != release.apkSizeBytes)
                        ) {
                            partFile.delete()
                            throw IllegalStateException("Incomplete APK download")
                        }
                        if (!partFile.renameTo(targetFile)) {
                            partFile.copyTo(targetFile, overwrite = true)
                            partFile.delete()
                        }
                        targetFile
                    } catch (e: Exception) {
                        partFile.delete()
                        throw e
                    }
                }
            }

            result.fold(
                onSuccess = { apkFile ->
                    val launched = installApk(appContext, apkFile)
                    _state.value = UpdateState.ReadyToInstall(release, apkFile, needsPermission = !launched)
                },
                onFailure = {
                    _state.value = UpdateState.Error(R.string.update_download_failed, release = release)
                },
            )
        } finally {
            downloadInFlight.set(false)
        }
    }

    private fun downloadWithRedirects(
        startUrl: String,
        target: File,
        expectedBytes: Long,
        onProgress: (Float, Long, Long) -> Unit,
    ) {
        var currentUrl = startUrl
        var redirects = 0
        while (redirects < 5) {
            if (!isTrustedApkUrl(currentUrl)) {
                throw IllegalStateException("Untrusted APK download URL")
            }
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", "Ghaima-Android/${BuildConfig.VERSION_NAME}")
            }
            val code = conn.responseCode
            if (code in 300..399) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) throw IllegalStateException("Redirect missing Location")
                val resolved = URL(URL(currentUrl), location).toString()
                if (!isTrustedApkUrl(resolved)) throw IllegalStateException("Untrusted redirect URL")
                currentUrl = resolved
                redirects++
                continue
            }
            if (code !in 200..299) {
                conn.disconnect()
                throw IllegalStateException("Download HTTP $code")
            }
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: expectedBytes
            try {
                conn.inputStream.use { input ->
                    FileOutputStream(target).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var downloaded = 0L
                        var lastEmit = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastEmit >= 120L || (total > 0 && downloaded >= total)) {
                                lastEmit = now
                                val progress = if (total > 0) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                                onProgress(progress, downloaded, total)
                            }
                        }
                    }
                }
            } finally {
                conn.disconnect()
            }
            return
        }
        throw IllegalStateException("Too many redirects")
    }

    private fun readLimited(input: java.io.InputStream, maxBytes: Int): String {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0
        input.use { stream ->
            while (true) {
                val read = stream.read(buffer)
                if (read < 0) break
                total += read
                if (total > maxBytes) throw IllegalStateException("Release metadata exceeds limit")
                output.write(buffer, 0, read)
            }
        }
        return output.toString(Charsets.UTF_8.name())
    }

    /**
     * Launches the Android package installer for [apkFile].
     * Returns `true` if the installer intent was launched, or `false` if unknown-app-install permission
     * is missing (in which case the system settings screen is opened so the user can grant it).
     */
    fun installApk(context: Context, apkFile: File): Boolean {
        if (!apkFile.exists()) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }
            return false
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.share", apkFile)
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return runCatching {
            context.startActivity(installIntent)
            true
        }.getOrDefault(false)
    }

    fun cleanupOldApks(context: Context) {
        runCatching {
            val dir = File(context.applicationContext.cacheDir, UPDATES_DIR)
            if (dir.exists()) {
                dir.listFiles()?.forEach { it.delete() }
            }
        }
    }
}
