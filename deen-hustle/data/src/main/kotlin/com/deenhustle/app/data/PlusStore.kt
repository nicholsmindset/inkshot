package com.deenhustle.app.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.deenhustle.app.core.plus.Entitlement
import com.deenhustle.app.core.plus.SupporterPromptState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Clock

/**
 * Deen Hustle Plus cache and supporter-prompt history (v2 Prompt 12). Ordinary (credential) storage:
 * nothing alarm-critical depends on Plus. Never leaves the device.
 */
@Singleton
class PlusStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val clock: Clock,
) {
    private val json = Json { ignoreUnknownKeys = true }

    val entitlement: Flow<Entitlement> = dataStore.data.map { p ->
        p[ENTITLEMENT]?.let { runCatching { json.decodeFromString<Entitlement>(it) }.getOrNull() } ?: Entitlement.NONE
    }

    suspend fun setEntitlement(e: Entitlement) {
        dataStore.edit { it[ENTITLEMENT] = json.encodeToString(e) }
    }

    val prompts: Flow<SupporterPromptState> = dataStore.data.map { p ->
        p[PROMPTS]?.let { runCatching { json.decodeFromString<SupporterPromptState>(it) }.getOrNull() } ?: SupporterPromptState()
    }

    suspend fun updatePrompts(transform: (SupporterPromptState) -> SupporterPromptState) {
        dataStore.edit { p ->
            val old = p[PROMPTS]?.let { runCatching { json.decodeFromString<SupporterPromptState>(it) }.getOrNull() } ?: SupporterPromptState()
            p[PROMPTS] = json.encodeToString(transform(old))
        }
    }

    /** Called on app start: remembers the first day the app was used (the prompts stay quiet for two weeks). */
    suspend fun markFirstSeen() = updatePrompts { s ->
        if (s.firstSeenMillis == 0L) s.copy(firstSeenMillis = clock.now().toEpochMilliseconds()) else s
    }

    private companion object {
        val ENTITLEMENT = stringPreferencesKey("plus_entitlement")
        val PROMPTS = stringPreferencesKey("plus_supporter_prompts")
    }
}
