package dev.anilbeesetti.nextplayer.onboarding

import android.content.Context
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.preferencesDataStore

private const val COMPLETE = "complete"

internal val onboardingCompleteKey = booleanPreferencesKey(COMPLETE)

internal val Context.onboardingDataStore by preferencesDataStore(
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
