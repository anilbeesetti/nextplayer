package dev.anilbeesetti.nextplayer.settings.composables

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.core.os.ConfigurationCompat
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.PreferenceOptionsSheet
import dev.anilbeesetti.nextplayer.settings.utils.LocalesHelper
import java.util.Locale

@Composable
internal fun LanguagePreferenceSheet(
    selectedLanguage: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
) {
    val noneLabel = stringResource(R.string.none)
    val languages by rememberLanguages()

    PreferenceOptionsSheet(
        title = stringResource(R.string.preferred_language),
        searchLabel = stringResource(R.string.search_languages),
        options = listOf(noneLabel to "") + languages,
        selectedValue = selectedLanguage,
        onDismiss = onDismiss,
        onSelect = onSelect,
    )
}

@Composable
internal fun languagePreferenceLabel(code: String): String {
    if (code.isEmpty()) return stringResource(R.string.none)
    val languages by rememberLanguages()
    return languages.firstOrNull { it.second == code }?.first ?: code
}

@Composable
private fun rememberLanguages(): State<List<Pair<String, String>>> {
    val displayLocale = ConfigurationCompat.getLocales(LocalConfiguration.current)[0]
        ?: Locale.getDefault()
    return produceState(
        initialValue = emptyList(),
        displayLocale,
    ) {
        value = LocalesHelper.getAvailableLocales(displayLocale)
    }
}
