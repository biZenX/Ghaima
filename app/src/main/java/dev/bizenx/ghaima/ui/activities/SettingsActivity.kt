package dev.bizenx.ghaima.ui.activities

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.bizenx.ghaima.BuildConfig
import dev.bizenx.ghaima.R
import dev.bizenx.ghaima.data.repository.SettingsRepository
import dev.bizenx.ghaima.ui.components.SettingsScaffold
import dev.bizenx.ghaima.ui.components.dialogs.AboutSection
import dev.bizenx.ghaima.ui.core.containers.RoundedCardContainer
import dev.bizenx.ghaima.ui.features.globe.SceneGlobeScreen
import dev.bizenx.ghaima.ui.features.weather.SettingsPage
import dev.bizenx.ghaima.ui.features.weather.SettingsPageList
import dev.bizenx.ghaima.ui.features.weather.SettingsPageScreen
import dev.bizenx.ghaima.ui.theme.LocalizedTheme

class SettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val openDeveloperOptions = intent.getBooleanExtra(EXTRA_DEVELOPER_OPTIONS, false) &&
            SettingsRepository(this).isDeveloperModeEnabled()
        setContent {
            LocalizedTheme {
            var page by rememberSaveable { mutableStateOf(SettingsPage.DEVELOPER.takeIf { openDeveloperOptions }) }
            var showGlobe by rememberSaveable { mutableStateOf(false) }
            val screens = rememberSaveableStateHolder()
            fun goBack() {
                when {
                    showGlobe -> showGlobe = false
                    openDeveloperOptions -> finish()
                    else -> page = null
                }
            }
            BackHandler(enabled = showGlobe || page != null) { goBack() }
            val shownPage = page
            screens.SaveableStateProvider(if (showGlobe) "globe" else shownPage?.name ?: "settings") {
                when {
                    showGlobe -> SceneGlobeScreen(onBack = ::goBack)
                    shownPage != null -> SettingsPageScreen(shownPage, onBack = ::goBack)
                    else -> SettingsScreen(
                        onBack = { finish() },
                        onOpenPage = { page = it },
                        onOpenSceneGlobe = { showGlobe = true },
                    )
                }
            }
            }
        }
    }

    companion object {
        private const val EXTRA_DEVELOPER_OPTIONS = "developer_options"

        fun developerOptionsIntent(context: Context): Intent =
            Intent(context, SettingsActivity::class.java).putExtra(EXTRA_DEVELOPER_OPTIONS, true)
    }
}

@Composable
fun SettingsScreen(onBack: () -> Unit, onOpenPage: (SettingsPage) -> Unit, onOpenSceneGlobe: () -> Unit) {
    val context = LocalContext.current
    val settings = remember { SettingsRepository(context) }
    var developerMode by remember { mutableStateOf(settings.isDeveloperModeEnabled()) }
    val scrollState = rememberScrollState()

    SettingsScaffold(title = R.string.settings_activity_label, onBack = onBack, scrollState = scrollState) {
        val itemModifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp)
        SettingsPageList(developerMode, onOpenPage, itemModifier)
        Spacer(Modifier.height(32.dp))
        RoundedCardContainer(modifier = Modifier.padding(horizontal = 16.dp)) {
            AboutSection(
                onAvatarLongClick = {
                    developerMode = !developerMode
                    settings.setDeveloperModeEnabled(developerMode)
                    Toast.makeText(
                        context,
                        if (developerMode) R.string.developer_options_enabled else R.string.developer_options_disabled,
                        Toast.LENGTH_SHORT,
                    ).show()
                },
            )
        }
    }
}
