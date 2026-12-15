/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima.ui.glass

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** The card look the user picked. Each one is drawn by the existing weather card, not a copy of it. */
enum class GlassCardStyle(val id: String) {
    LIQUID_GLASS("liquid_glass"),
    RAIN_GLASS("rain_glass"),
    DOT_MATRIX_OLED("dot_matrix_oled"),
    ;

    companion object {
        fun fromId(id: String?): GlassCardStyle = entries.firstOrNull { it.id == id } ?: LIQUID_GLASS
    }
}

/**
 * Everything the glass surfaces and their accessibility overrides read.
 *
 * The two stored values are the ones the spec names: the tint slider and the reduce-transparency
 * switch. The card style is stored beside them because the same screen chooses it, and the two
 * system overrides are read live in [GlassAccessibilityState] rather than stored, since the user can
 * change them from the system while the app is running.
 */
data class GlassSettings(
    val tint: Float = DEFAULT_TINT,
    val reduceTransparency: Boolean = false,
    val cardStyle: GlassCardStyle = GlassCardStyle.LIQUID_GLASS,
) {
    companion object {
        const val DEFAULT_TINT = 0.5f
    }
}

private val Context.glassDataStore: DataStore<Preferences> by preferencesDataStore(name = "glass_settings")

class GlassSettingsRepository(private val context: Context) {

    val settings: Flow<GlassSettings> = context.glassDataStore.data.map { prefs ->
        GlassSettings(
            tint = (prefs[KEY_TINT] ?: GlassSettings.DEFAULT_TINT).coerceIn(0f, 1f),
            reduceTransparency = prefs[KEY_REDUCE_TRANSPARENCY] ?: false,
            cardStyle = GlassCardStyle.fromId(prefs[KEY_CARD_STYLE]),
        )
    }

    suspend fun setTint(value: Float) {
        context.glassDataStore.edit { it[KEY_TINT] = value.coerceIn(0f, 1f) }
    }

    suspend fun setReduceTransparency(enabled: Boolean) {
        context.glassDataStore.edit { it[KEY_REDUCE_TRANSPARENCY] = enabled }
    }

    suspend fun setCardStyle(style: GlassCardStyle) {
        context.glassDataStore.edit { it[KEY_CARD_STYLE] = style.id }
    }

    private companion object {
        val KEY_TINT = floatPreferencesKey("glassTintSlider")
        val KEY_REDUCE_TRANSPARENCY = booleanPreferencesKey("reduceTransparency")
        val KEY_CARD_STYLE = stringPreferencesKey("glassCardStyle")
    }
}
