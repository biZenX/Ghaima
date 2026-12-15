/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima.utils

import android.util.Log
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.layout
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Times the parts of the page inside the frame's traverse, where a sampled CPU profile cannot easily
 * reach because the work is ART-managed Compose code. Each named section reports the milliseconds it
 * spent measuring/laying out and drawing, accumulated over frames and logged periodically, so the
 * question "what is the 95 ms made of" has an answer with names in it.
 */
object PerfSections {
    private class Totals {
        val measure = AtomicLong()
        val draw = AtomicLong()
        val frames = AtomicLong()
    }

    private val totals = ConcurrentHashMap<String, Totals>()

    fun add(name: String, measureNanos: Long, drawNanos: Long) {
        val t = totals.getOrPut(name) { Totals() }
        t.measure.addAndGet(measureNanos)
        t.draw.addAndGet(drawNanos)
        t.frames.incrementAndGet()
    }

    fun dumpAndReset() {
        if (totals.isEmpty()) return
        val lines = totals.entries.sortedByDescending { (it.value.measure.get() + it.value.draw.get()) / 1_000_000.0 }
        for ((name, t) in lines) {
            val n = t.frames.get().coerceAtLeast(1)
            Log.d(
                "GhaimaSections",
                "$name frames=$n measure=%.2fms draw=%.2fms".format(t.measure.get() / 1e6 / n, t.draw.get() / 1e6 / n),
            )
        }
        totals.clear()
    }
}

/**
 * Times this element's own measure/layout and draw recording. Debug only: a release build never pays
 * for the clocks.
 */
fun Modifier.perfSection(name: String): Modifier =
    if (!dev.bizenx.ghaima.BuildConfig.DEBUG) this
    else this
        .layout { measurable, constraints ->
            val started = System.nanoTime()
            val placeable = measurable.measure(constraints)
            val measured = System.nanoTime() - started
            PerfSections.add(name, measured, 0L)
            layout(placeable.width, placeable.height) { placeable.place(0, 0) }
        }
        .drawWithContent {
            val started = System.nanoTime()
            drawContent()
            PerfSections.add(name, 0L, System.nanoTime() - started)
        }

/**
 * Wraps one card so its own measure and draw are timed. The box measures its child, so the child's
 * cost lands in this section's number; outside a debug build the wrapper is not there at all.
 */
@Composable
fun TimedSection(name: String, content: @Composable () -> Unit) {
    if (!dev.bizenx.ghaima.BuildConfig.DEBUG) {
        content()
        return
    }
    Box(Modifier.perfSection(name)) { content() }
}
