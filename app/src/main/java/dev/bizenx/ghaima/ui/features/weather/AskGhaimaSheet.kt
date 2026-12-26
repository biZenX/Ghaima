/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 */

package dev.bizenx.ghaima.ui.features.weather

import android.content.Context
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.bizenx.ghaima.R
import dev.bizenx.ghaima.ui.core.sheets.GhaimaBottomSheet
import dev.bizenx.ghaima.ui.theme.Text
import dev.bizenx.ghaima.utils.HapticUtil
import dev.bizenx.ghaima.weather.WeatherFormat
import dev.bizenx.ghaima.weather.WeatherUnits
import dev.bizenx.ghaima.weather.model.WeatherSnapshot

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AskGhaimaSheet(
    snapshot: WeatherSnapshot,
    units: WeatherUnits,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    var query by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf<String?>(null) }

    val quickPrompts = listOf(
        stringResource(R.string.ask_prompt_wear),
        stringResource(R.string.ask_prompt_rain),
        stringResource(R.string.ask_prompt_tomorrow),
        stringResource(R.string.ask_prompt_uv),
    )

    GhaimaBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.rounded_auto_awesome_24),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp),
                )
                Text(
                    text = stringResource(R.string.ask_ghaima_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                quickPrompts.forEach { prompt ->
                    SuggestionChip(
                        onClick = {
                            HapticUtil.performVirtualKeyHaptic(view)
                            query = prompt
                            answer = answerWeatherQuestion(context, prompt, snapshot, units)
                        },
                        label = { Text(prompt) },
                    )
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.ask_ghaima_hint)) },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            Button(
                onClick = {
                    HapticUtil.performVirtualKeyHaptic(view)
                    if (query.isNotBlank()) {
                        answer = answerWeatherQuestion(context, query, snapshot, units)
                    }
                },
                enabled = query.isNotBlank(),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.ask_ghaima_send))
            }

            answer?.let { text ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        }
    }
}

private fun answerWeatherQuestion(
    context: Context,
    question: String,
    snapshot: WeatherSnapshot,
    units: WeatherUnits,
): String {
    val q = question.lowercase()
    val temp = WeatherFormat.temperature(snapshot.tempC, units.temperature)
    val feels = WeatherFormat.temperature(snapshot.feelsLikeC, units.temperature)
    val wind = WeatherFormat.wind(snapshot.windKph, units.wind)
    val tomorrow = snapshot.daily.orEmpty().getOrNull(1)
    val maxRainToday = snapshot.upcomingHours().take(12).maxOfOrNull { it.chanceOfRain } ?: (snapshot.chanceOfRain ?: 0)
    val uv = snapshot.extras?.uvIndex?.toInt()

    fun matches(resId: Int): Boolean =
        context.getString(resId).split(",").any { kw -> kw.isNotBlank() && q.contains(kw.trim().lowercase()) }

    return when {
        matches(R.string.ask_keywords_rain) -> {
            if (maxRainToday >= 30) {
                context.getString(R.string.ask_answer_rain_yes, maxRainToday)
            } else {
                context.getString(R.string.ask_answer_rain_no, maxRainToday)
            }
        }
        matches(R.string.ask_keywords_tomorrow) -> {
            if (tomorrow != null) {
                val hi = WeatherFormat.temperature(tomorrow.highC, units.temperature)
                val lo = WeatherFormat.temperature(tomorrow.lowC, units.temperature)
                val cond = displayCondition(context, tomorrow.condition, "")
                context.getString(R.string.ask_answer_tomorrow, cond, hi, lo)
            } else {
                context.getString(R.string.ask_answer_summary, snapshot.locationName, temp, feels, wind)
            }
        }
        matches(R.string.ask_keywords_uv) -> {
            if (uv != null && uv >= 6) {
                context.getString(R.string.ask_answer_uv_high, uv)
            } else {
                context.getString(R.string.ask_answer_uv_low, uv ?: 0)
            }
        }
        matches(R.string.ask_keywords_wear) -> {
            when {
                snapshot.feelsLikeC <= 12.0 -> context.getString(R.string.ask_answer_wear_cold, feels)
                snapshot.feelsLikeC <= 20.0 -> context.getString(R.string.ask_answer_wear_mild, feels)
                else -> context.getString(R.string.ask_answer_wear_warm, feels)
            }
        }
        else -> context.getString(R.string.ask_answer_summary, snapshot.locationName, temp, feels, wind)
    }
}
