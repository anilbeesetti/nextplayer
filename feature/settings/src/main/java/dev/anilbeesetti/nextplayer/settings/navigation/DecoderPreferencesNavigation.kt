package dev.anilbeesetti.nextplayer.settings.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import dev.anilbeesetti.nextplayer.settings.screens.decoder.DecoderPreferencesScreen
import kotlinx.serialization.Serializable
import org.koin.compose.viewmodel.koinViewModel

@Serializable
object DecoderPreferencesRoute : NavKey

fun NavBackStack<NavKey>.navigateToDecoderPreferences() {
    add(element = DecoderPreferencesRoute)
}

fun EntryProviderScope<NavKey>.decoderPreferencesEntry(onNavigateUp: () -> Unit) {
    entry<DecoderPreferencesRoute> {
        DecoderPreferencesScreen(
            viewModel = koinViewModel(),
            onNavigateUp = onNavigateUp,
        )
    }
}
