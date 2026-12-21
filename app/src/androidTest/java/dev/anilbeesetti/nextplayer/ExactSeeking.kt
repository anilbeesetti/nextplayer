package dev.anilbeesetti.nextplayer

import dev.anilbeesetti.nextplayer.core.data.repository.PreferencesRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.koin.core.context.GlobalContext

internal fun <T> withExactSeeking(block: () -> T): T {
    val preferences = GlobalContext.get().get<PreferencesRepository>()
    val original = preferences.playerPreferences.value.enableFastSeeking
    try {
        runBlocking {
            preferences.updatePlayerPreferences { it.copy(enableFastSeeking = false) }
            withTimeout(5_000) { preferences.playerPreferences.first { !it.enableFastSeeking } }
        }
        return block()
    } finally {
        runBlocking {
            preferences.updatePlayerPreferences { it.copy(enableFastSeeking = original) }
            withTimeout(5_000) {
                preferences.playerPreferences.first { it.enableFastSeeking == original }
            }
        }
    }
}
