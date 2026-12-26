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
    private const val MAX_ENTRY_BYTES = 2 * 1024 * 1024L // 2 MB cap per icon
    private const val MAX_ICONS = 32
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
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                ZipInputStream(input).use { zip ->
                    var entry = zip.nextEntry
                    while (entry != null && imported < MAX_ICONS) {
                        if (!entry.isDirectory) {
                            val baseName = File(entry.name).nameWithoutExtension.lowercase()
                            val ext = File(entry.name).extension.lowercase()
                            if (baseName in ALLOWED_NAMES && ext in setOf("png", "webp", "jpg", "jpeg")) {
                                val outFile = File(dir, "$baseName.$ext")
                                var written = 0L
                                val buf = ByteArray(8 * 1024)
                                var overflow = false
                                outFile.outputStream().use { out ->
                                    while (true) {
                                        val read = zip.read(buf)
                                        if (read == -1) break
                                        written += read
                                        if (written > MAX_ENTRY_BYTES) {
                                            overflow = true
                                            break
                                        }
                                        out.write(buf, 0, read)
                                    }
                                }
                                if (overflow || written == 0L) {
                                    outFile.delete()
                                } else {
                                    imported++
                                }
                            }
                        }
                        zip.closeEntry()
                        entry = zip.nextEntry
                    }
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
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
            var sample = 1
            while (maxDim / sample > 256) sample *= 2
            BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
        }.getOrNull()?.also {
            cache[slot] = it
        }
    }
}
