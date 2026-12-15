/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima.ui.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.bizenx.ghaima.R
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.launch

/**
 * The glass settings, with the live preview above the controls so a change is seen before it is
 * believed. The preview is a real [liquidGlass] surface over a stand-in sky: it is the same modifier
 * the cards use, so what it shows is what the weather card will look like.
 */
@Composable
fun LiquidGlassSettingsScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val repository = remember(context) { GlassSettingsRepository(context) }
    val stored by repository.settings.collectAsStateWithLifecycle(initialValue = GlassSettings())
    val glass = rememberGlassState(context)
    val scope = rememberCoroutineScope()
    val hazeState = rememberHazeState()

    CompositionLocalProvider(LocalGlassState provides glass) {
        Box(modifier.fillMaxSize()) {
            // The stand-in sky, and the source the preview's glass samples.
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0xFF14609F), Color(0xFF0C3C66))))
                    .hazeSource(hazeState),
            )
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Text(
                    text = stringResource(R.string.glass_settings_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                )
                Text(
                    text = stringResource(R.string.glass_settings_preview),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.8f),
                )
                GlassPreviewCard(
                    glass = glass,
                    hazeState = hazeState,
                )
                Text(
                    text = stringResource(R.string.glass_settings_tint),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                )
                Slider(
                    value = stored.tint,
                    onValueChange = { value -> scope.launch { repository.setTint(value) } },
                    valueRange = 0f..1f,
                )
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.glass_settings_reduce_transparency),
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White,
                    )
                    Switch(
                        checked = stored.reduceTransparency,
                        onCheckedChange = { enabled -> scope.launch { repository.setReduceTransparency(enabled) } },
                    )
                }
                Text(
                    text = stringResource(R.string.glass_settings_card_style),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassCardStyle.entries.forEach { style ->
                        FilterChip(
                            selected = stored.cardStyle == style,
                            onClick = { scope.launch { repository.setCardStyle(style) } },
                            label = { Text(stringResource(style.labelRes())) },
                        )
                    }
                }
                if (!glass.transparencyAllowed) {
                    Text(
                        text = stringResource(R.string.glass_settings_override_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.8f),
                    )
                }
            }
        }
    }
}

private fun GlassCardStyle.labelRes(): Int = when (this) {
    GlassCardStyle.LIQUID_GLASS -> R.string.glass_card_liquid
    GlassCardStyle.RAIN_GLASS -> R.string.glass_card_rain
    GlassCardStyle.DOT_MATRIX_OLED -> R.string.glass_card_oled
}

/** The preview card: the same modifier the weather card uses, over the stand-in sky. */
@Composable
private fun GlassPreviewCard(glass: GlassAccessibilityState, hazeState: dev.chrisbanes.haze.HazeState) {
    val variant = if (glass.tint > 0.66f) GlassVariant.Clear else GlassVariant.Regular
    Box(
        Modifier
            .fillMaxWidth()
            .size(width = 0.dp, height = 180.dp)
            .liquidGlass(hazeState = hazeState, variant = variant, state = glass, shape = RoundedCornerShape(28.dp)),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("القاهرة", style = MaterialTheme.typography.titleMedium, color = previewTextColor(glass))
            Text("19°", style = MaterialTheme.typography.displaySmall, color = previewTextColor(glass))
            Text("صافٍ", style = MaterialTheme.typography.bodyMedium, color = previewTextColor(glass))
        }
    }
}

private fun previewTextColor(glass: GlassAccessibilityState): Color =
    if (glass.transparencyAllowed) Color.White else GlassContrast.OpaqueText
