package com.deenhustle.app.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** Whether the 4-screen onboarding has been completed. UI-only, so ordinary (credential) storage. */
@Singleton
class OnboardingStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    val completed: Flow<Boolean> = dataStore.data.map { it[KEY] ?: false }

    suspend fun markCompleted() {
        dataStore.edit { it[KEY] = true }
    }

    private companion object {
        val KEY = booleanPreferencesKey("onboarding_completed")
    }
}
