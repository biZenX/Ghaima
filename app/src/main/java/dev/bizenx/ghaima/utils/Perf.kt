/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima.utils

import android.os.SystemClock
import android.util.Log

/**
 * Marks on the launch clock. Every mark is logged with its offset from the process start, so a
 * capture can print real durations for cold start, the splash handing over, and the map arriving,
 * instead of an opinion about whether the app feels fast.
 */
object Perf {
    private val start = SystemClock.uptimeMillis()
    private val marks = mutableMapOf<String, Long>()

    fun mark(name: String) {
        val now = SystemClock.uptimeMillis()
        val first = marks.putIfAbsent(name, now) == null
        if (first) Log.d(TAG, "$name t=${now - start}ms")
    }

    fun sinceStart(): Long = SystemClock.uptimeMillis() - start

    /** How long a piece of work took, wherever it ran. This is the number that says whether the heavy
     *  work is cheap once it is off the main thread, or still too heavy and worth moving further. */
    fun duration(name: String, millis: Long) {
        Log.d(TAG, "$name took=${millis}ms")
    }

    private const val TAG = "GhaimaPerf"
}
