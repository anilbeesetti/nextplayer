package dev.anilbeesetti.nextplayer.core.datastore.di

import android.content.Context
import androidx.datastore.core.DataMigration
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import kotlinx.coroutines.flow.first

private const val COMPLETE = "complete"

private val onboardingCompleteKey = booleanPreferencesKey(COMPLETE)

private val Context.legacyOnboardingDataStore by preferencesDataStore(
    name = "onboarding",
    produceMigrations = { context ->
        listOf(
            SharedPreferencesMigration(
                context = context,
                sharedPreferencesName = "onboarding",
                keysToMigrate = setOf(COMPLETE),
            ),
        )
    },
)

internal class OnboardingMigration(context: Context) : DataMigration<ApplicationPreferences> {
    private val legacyDataStore = context.legacyOnboardingDataStore

    override suspend fun shouldMigrate(currentData: ApplicationPreferences): Boolean =
        currentData.onboardingComplete == null &&
            legacyDataStore.data.first()[onboardingCompleteKey] != null

    override suspend fun migrate(currentData: ApplicationPreferences): ApplicationPreferences =
        currentData.copy(onboardingComplete = legacyDataStore.data.first()[onboardingCompleteKey])

    override suspend fun cleanUp() {
        legacyDataStore.edit { it.remove(onboardingCompleteKey) }
    }
}
