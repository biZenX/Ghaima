/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima.weather

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.util.zip.ZipInputStream

/**
 * Imports user-supplied weather icon packs from a ZIP archive into app-private storage
 * (`filesDir/custom_icons/`). Supported filenames match [WeatherIconSlot] lowercase names
 * (`clear_day.png`, `rain.webp`, `thunderstorm.png`, etc.).
 */
object CustomIconPackManager {
    private const val DIR_NAME = "custom_icons"
    private val ALLOWED_NAMES = WeatherIconSlot.entries.map { it.name.lowercase() }.toSet()
    private val cache = HashMap<WeatherIconSlot, Bitmap>()

    fun directory(context: Context): File = File(context.applicationContext.filesDir, DIR_NAME)

    fun hasCustomPack(context: Context): Boolean {
        val dir = directory(context)
        return dir.isDirectory && (dir.listFiles()?.isNotEmpty() == true)
    }

    fun importZip(context: Context, uri: Uri): Int {
        val dir = directory(context)
        if (dir.exists()) dir.deleteRecursively()
        dir.mkdirs()
        cache.clear()
        var imported = 0
        context.contentResolver.openInputStream(uri)?.use { input ->
            ZipInputStream(input).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val baseName = File(entry.name).nameWithoutExtension.lowercase()
                        val ext = File(entry.name).extension.lowercase()
                        if (baseName in ALLOWED_NAMES && ext in setOf("png", "webp", "jpg", "jpeg")) {
                            val outFile = File(dir, "$baseName.$ext")
                            outFile.outputStream().use { out -> zip.copyTo(out) }
                            imported++
                        }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        }
        return imported
    }

    fun clear(context: Context) {
        directory(context).deleteRecursively()
        cache.clear()
    }

    fun bitmapFor(context: Context, slot: WeatherIconSlot): Bitmap? {
        cache[slot]?.let { return it }
        val dir = directory(context)
        if (!dir.isDirectory) return null
        val key = slot.name.lowercase()
        val file = listOf("webp", "png", "jpg", "jpeg")
            .map { File(dir, "$key.$it") }
            .firstOrNull { it.isFile } ?: return null
        return runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()?.also {
            cache[slot] = it
        }
    }
}
