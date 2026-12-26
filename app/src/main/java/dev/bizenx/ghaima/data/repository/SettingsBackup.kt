/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima.data.repository

import android.content.Context
import android.net.Uri
import org.json.JSONObject

/**
 * Exports and imports non-sensitive Ghaima preferences to/from a JSON file.
 * API keys stored in `ghaima_secrets` (and any legacy *_api_key* keys) are never exported.
 */
object SettingsBackup {
    private fun isSecretKey(key: String): Boolean =
        key.contains("api_key", ignoreCase = true) || key.contains("secret", ignoreCase = true)

    fun exportToUri(context: Context, uri: Uri): Boolean = runCatching {
        val prefs = context.getSharedPreferences(SettingsRepository.PREFS_NAME, Context.MODE_PRIVATE)
        val root = JSONObject()
        prefs.all.forEach { (key, value) ->
            if (isSecretKey(key) || value == null) return@forEach
            when (value) {
                is Boolean, is Int, is Long, is Float, is String -> root.put(key, value)
            }
        }
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(root.toString(2).toByteArray(Charsets.UTF_8))
        } ?: return false
        true
    }.getOrDefault(false)

    fun importFromUri(context: Context, uri: Uri): Int = runCatching {
        val text = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            ?: return 0
        val root = JSONObject(text)
        val prefs = context.getSharedPreferences(SettingsRepository.PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        var restored = 0
        val keys = root.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            if (isSecretKey(key)) continue
            when (val value = root.opt(key)) {
                is Boolean -> { editor.putBoolean(key, value); restored++ }
                is Int -> { editor.putInt(key, value); restored++ }
                is Long -> { editor.putLong(key, value); restored++ }
                is String -> { editor.putString(key, value); restored++ }
            }
        }
        editor.apply()
        restored
    }.getOrDefault(0)
}
