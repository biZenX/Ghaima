package dev.bizenx.ghaima.weather

import androidx.compose.runtime.mutableIntStateOf
import dev.bizenx.ghaima.GhaimaApp
import dev.bizenx.ghaima.R
import dev.bizenx.ghaima.data.repository.SettingsRepository
import dev.bizenx.ghaima.weather.localized

// Masks names only where they're shown; lookups and caches keep using the real ones.
object DemoMode {
    private val changes = mutableIntStateOf(0)
    private val numbers = mutableMapOf<String, Int>()

    val enabled: Boolean
        get() {
            changes.intValue
            return SettingsRepository(GhaimaApp.context).isDemoModeEnabled()
        }

    fun changed() {
        changes.intValue++
    }

    fun name(real: String): String {
        if (!enabled || real.isBlank()) return real
        val number = synchronized(numbers) { numbers.getOrPut(real.trim().lowercase()) { numbers.size + 1 } }
        return GhaimaApp.context.getString(R.string.demo_location_name, number).localized()
    }

    fun region(real: String): String = if (enabled) "" else real
}
