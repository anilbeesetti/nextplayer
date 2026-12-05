package dev.anilbeesetti.nextplayer.settings.composables

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.settings.utils.LocalesHelper

@Composable
internal fun LanguagePreferenceSheet(
    selectedLanguage: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
) {
    val noneLabel = stringResource(R.string.none)
    val languages = remember(noneLabel) {
        listOf(noneLabel to "") +
            LocalesHelper.getAvailableLocales().filter { it.second.isNotEmpty() }
    }

    SearchablePreferenceSheet(
        title = stringResource(R.string.preferred_language),
        searchPlaceholder = stringResource(R.string.search_languages),
        options = languages,
        selectedValue = selectedLanguage,
        onDismiss = onDismiss,
        onSelect = onSelect,
    )
}
