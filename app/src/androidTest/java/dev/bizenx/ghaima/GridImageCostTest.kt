/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima

import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.bizenx.ghaima.ui.features.weather.buildTemperatureOverlayForTest
import dev.bizenx.ghaima.weather.radar.ForecastGrid
import org.junit.Test
import org.junit.runner.RunWith

/**
 * What the overlay actually costs when it runs off the main thread. This is the number that decides
 * whether the work is cheap enough to keep in Kotlin or heavy enough to be worth moving further; an
 * opinion about how the app feels is not.
 */
@RunWith(AndroidJUnit4::class)
class GridImageCostTest {
    @Test
    fun theOverlayCostsWhatItCosts() {
        val nodes = 9
        val hours = 24
        val times = LongArray(hours) { System.currentTimeMillis() + it * 3_600_000L }
        val series = FloatArray(nodes * nodes) { (it % 100).toFloat() }
        val grid = ForecastGrid(
            cols = nodes,
            rows = nodes,
            step = 0.375f,
            times = times.toList(),
            temperatureC = List(hours) { series },
            cloudCover = List(hours) { series },
            rainMm = List(hours) { series },
        )
        // Warm up, then time twenty builds of the same layer the map draws most often.
        repeat(3) { buildTemperatureOverlayForTest(grid, 0) }
        val started = SystemClock.uptimeMillis()
        val builds = 20
        repeat(builds) { buildTemperatureOverlayForTest(grid, it % hours) }
        val each = (SystemClock.uptimeMillis() - started).toDouble() / builds
        // println goes to logcat, not to the instrumentation stream a capture reads, so the number is
        // also sent as a status bundle where `am instrument -r` prints it.
        val line = "GhaimaGridCost msPerImage=%.2f builds=%d".format(each, builds)
        println(line)
        InstrumentationRegistry.getInstrumentation().sendStatus(
            2,
            android.os.Bundle().apply { putString("ghaima_grid_cost", line) },
        )
    }
}
