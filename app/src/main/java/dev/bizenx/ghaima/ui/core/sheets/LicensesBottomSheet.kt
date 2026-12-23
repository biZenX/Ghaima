/*
 * Copyright (c) 2026 biZenX
 * License: MIT License
 *
 * Feature Module: UI Core Components
 * File: LicensesBottomSheet.kt
 * Description: Bottom sheet displaying open source licenses and credits, replicating Help & Guides sheet layout.
 */

package dev.bizenx.ghaima.ui.core.sheets

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import dev.bizenx.ghaima.ui.theme.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.mikepenz.aboutlibraries.ui.compose.produceLibraries
import dev.bizenx.ghaima.R
import dev.bizenx.ghaima.data.repository.AppLanguage
import dev.bizenx.ghaima.ui.core.containers.RoundedCardContainer
import dev.bizenx.ghaima.utils.ColorUtil
import dev.bizenx.ghaima.utils.HapticUtil

data class LicenseSection(
    val title: String,
    val iconRes: Int = R.drawable.rounded_code_24,
    val description: String? = null,
    val licenseType: String,
    val licenseColor: Color = Color.Unspecified,
    val links: List<Pair<String, String>> = emptyList(), // Pair(label, url)
)

private fun getLicenseColor(licenseName: String): Color {
    val clean = licenseName.lowercase()
    return when {
        clean.contains("apache") -> Color(0xFF4CAF50)
        clean.contains("mit") -> Color(0xFF2196F3)
        clean.contains("bsd") -> Color(0xFFFF9800)
        clean.contains("gpl") -> Color(0xFFE91E63)
        clean.contains("mpl") || clean.contains("mozilla") -> Color(0xFF9C27B0)
        clean.contains("eclipse") || clean.contains("epl") -> Color(0xFF009688)
        clean.contains("creative commons") || clean.contains("cc-") -> Color(0xFF8D6E63)
        clean.contains("isc") -> Color(0xFF00ACC1)
        clean.contains("unlicense") -> Color(0xFF78909C)
        else -> ColorUtil.getVibrantColorFor(licenseName)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LicensesBottomSheet(onDismissRequest: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val context = LocalContext.current
    val language by AppLanguage.state.collectAsState()
    val libraries by produceLibraries {
        context.resources.openRawResource(R.raw.aboutlibraries).bufferedReader().use { it.readText() }
    }

    val openSourceLabel = stringResource(R.string.license_open_source)
    val websiteLabel = stringResource(R.string.action_website)
    val sourceCodeLabel = stringResource(R.string.action_source_code)
    val licenseLabel = stringResource(R.string.action_license)

    val titleGhaimaGlass = stringResource(R.string.license_title_ghaima_glass)
    val descGhaimaGlass = stringResource(R.string.license_desc_ghaima_glass)
    val descOpenMeteo = stringResource(R.string.license_desc_open_meteo)
    val descMeteocons = stringResource(R.string.license_desc_meteocons)
    val descWeatherIcons = stringResource(R.string.license_desc_weather_icons)
    val descFluent3d = stringResource(R.string.license_desc_fluent_3d)
    val descNoto3d = stringResource(R.string.license_desc_noto_3d)
    val descPhosphor = stringResource(R.string.license_desc_phosphor)
    val descTabler = stringResource(R.string.license_desc_tabler)

    val customSections = remember(language, websiteLabel, sourceCodeLabel, titleGhaimaGlass, descGhaimaGlass, descOpenMeteo, descMeteocons, descWeatherIcons, descFluent3d, descNoto3d, descPhosphor, descTabler) {
        listOf(
            LicenseSection(
                title = titleGhaimaGlass,
                iconRes = R.drawable.rounded_partly_cloudy_day_24,
                description = descGhaimaGlass,
                licenseType = "MIT",
                licenseColor = getLicenseColor("mit"),
                links = listOf(
                    sourceCodeLabel to "https://github.com/biZenX/ghaima-glass-icons",
                ),
            ),
            LicenseSection(
                title = "Open-Meteo",
                iconRes = R.drawable.rounded_cloud_24,
                description = descOpenMeteo,
                licenseType = "CC BY 4.0",
                licenseColor = getLicenseColor("creative commons"),
                links = listOf(websiteLabel to "https://open-meteo.com"),
            ),
            LicenseSection(
                title = "Meteocons",
                iconRes = R.drawable.rounded_partly_cloudy_day_24,
                description = descMeteocons,
                licenseType = "MIT",
                licenseColor = getLicenseColor("mit"),
                links = listOf(
                    websiteLabel to "https://meteocons.com",
                    sourceCodeLabel to "https://github.com/basmilius/weather-icons",
                ),
            ),
            LicenseSection(
                title = "Weather Icons",
                iconRes = R.drawable.rounded_thunderstorm_24,
                description = descWeatherIcons,
                licenseType = "SIL OFL 1.1",
                licenseColor = getLicenseColor("creative commons"),
                links = listOf(
                    websiteLabel to "https://erikflowers.github.io/weather-icons/",
                    sourceCodeLabel to "https://github.com/erikflowers/weather-icons",
                ),
            ),
            LicenseSection(
                title = "Fluent Emoji 3D",
                iconRes = R.drawable.rounded_partly_cloudy_day_24,
                description = descFluent3d,
                licenseType = "MIT",
                licenseColor = getLicenseColor("mit"),
                links = listOf(
                    sourceCodeLabel to "https://github.com/microsoft/fluentui-emoji",
                ),
            ),
            LicenseSection(
                title = "Noto Emoji 3D",
                iconRes = R.drawable.rounded_partly_cloudy_day_24,
                description = descNoto3d,
                licenseType = "Apache 2.0",
                licenseColor = getLicenseColor("apache"),
                links = listOf(
                    sourceCodeLabel to "https://github.com/googlefonts/noto-emoji",
                ),
            ),
            LicenseSection(
                title = "Phosphor Icons",
                iconRes = R.drawable.rounded_partly_cloudy_day_24,
                description = descPhosphor,
                licenseType = "MIT",
                licenseColor = getLicenseColor("mit"),
                links = listOf(
                    websiteLabel to "https://phosphoricons.com",
                    sourceCodeLabel to "https://github.com/phosphor-icons/core",
                ),
            ),
            LicenseSection(
                title = "Tabler Icons",
                iconRes = R.drawable.rounded_partly_cloudy_day_24,
                description = descTabler,
                licenseType = "MIT",
                licenseColor = getLicenseColor("mit"),
                links = listOf(
                    websiteLabel to "https://tabler.io/icons",
                    sourceCodeLabel to "https://github.com/tabler/tabler-icons",
                ),
            ),
        )
    }

    val allSections = remember(libraries, customSections, openSourceLabel, licenseLabel, websiteLabel, sourceCodeLabel) {
        val libList = libraries?.libraries?.map { lib ->
            val license = lib.licenses.firstOrNull()
            val licenseName = license?.name ?: openSourceLabel

            val links = mutableListOf<Pair<String, String>>()
            license?.url?.takeIf { it.isNotBlank() }?.let { links.add(licenseLabel to it) }
            lib.website?.takeIf { it.isNotBlank() }?.let { links.add(websiteLabel to it) }
            lib.scm?.url?.takeIf { it.isNotBlank() && it != lib.website }?.let { links.add(sourceCodeLabel to it) }

            LicenseSection(
                title = lib.name.ifBlank { lib.uniqueId },
                iconRes = R.drawable.rounded_code_24,
                description = lib.description?.takeIf { it.isNotBlank() },
                licenseType = licenseName + (lib.artifactVersion?.let { " • v$it" } ?: ""),
                licenseColor = getLicenseColor(licenseName),
                links = links,
            )
        } ?: emptyList()

        customSections + libList
    }

    GhaimaBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
    ) {
        LazyColumn(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(R.string.licenses_credits_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(bottom = 4.dp, top = 8.dp),
                    )
                    Text(
                        text = stringResource(R.string.licenses_credits_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
            }

            item {
                RoundedCardContainer {
                    allSections.forEach { section ->
                        ExpandableLicenseSection(section)
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExpandableLicenseSection(section: LicenseSection) {
    var expanded by remember { mutableStateOf(false) }
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "arrow_rotation",
    )
    val context = LocalContext.current
    val view = LocalView.current

    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .clickable {
                    HapticUtil.performUIHaptic(view)
                    expanded = !expanded
                },
        shape = RoundedCornerShape(4.dp),
        colors =
            CardDefaults.cardColors(
                containerColor = if (expanded) MaterialTheme.colorScheme.surfaceBright else MaterialTheme.colorScheme.surfaceContainerLow,
            ),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(id = section.iconRes),
                            contentDescription = null,
                            tint = if (expanded) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.background,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = section.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = section.licenseType,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (section.licenseColor != Color.Unspecified) section.licenseColor else MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium,
                    )
                }

                Icon(
                    painter = painterResource(id = R.drawable.rounded_keyboard_arrow_down_24),
                    contentDescription =
                        if (expanded) {
                            stringResource(R.string.action_collapse)
                        } else {
                            stringResource(R.string.action_expand)
                        },
                    modifier = Modifier.rotate(rotation),
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier =
                        Modifier
                            .padding(top = 16.dp)
                            .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (section.description != null) {
                        Text(
                            text = section.description,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth(fraction = 0.95f),
                        )
                    }

                    if (section.links.isNotEmpty()) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(fraction = 0.95f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            section.links.forEach { (label, url) ->
                                val iconRes = when {
                                    url.contains("github.com", ignoreCase = true) -> R.drawable.brand_github
                                    label == stringResource(R.string.action_license) -> R.drawable.rounded_description_24
                                    label == stringResource(R.string.action_website) -> R.drawable.rounded_web_24
                                    else -> R.drawable.rounded_code_24
                                }
                                OutlinedButton(
                                    onClick = {
                                        HapticUtil.performUIHaptic(view)
                                        val intent = Intent(Intent.ACTION_VIEW, url.toUri())
                                        context.startActivity(intent)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Icon(
                                        painter = painterResource(id = iconRes),
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(label)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
