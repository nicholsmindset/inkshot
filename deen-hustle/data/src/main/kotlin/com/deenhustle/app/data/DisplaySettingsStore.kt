package com.deenhustle.app.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.deenhustle.app.core.NameStyle
import com.deenhustle.app.data.alarm.DirectBootStorage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

data class DisplaySettings(
    /** Malay names (Subuh, Zohor…) are what MUIS and most Singapore users use, so they are the default. */
    val nameStyle: NameStyle = NameStyle.MALAY,
    /** Ongoing low-priority notification with the current prayer window (FR-03). Off by default. */
    val ongoingWindowNotification: Boolean = false,
)

/** Device-protected, because alarm notifications (which can fire before unlock) use the name style. */
@Singleton
class DisplaySettingsStore @Inject constructor(
    @DirectBootStorage private val dataStore: DataStore<Preferences>,
) {
    val settings: Flow<DisplaySettings> = dataStore.data.map { p ->
        DisplaySettings(
            nameStyle = p[NAME_STYLE]?.let { runCatching { NameStyle.valueOf(it) }.getOrNull() } ?: NameStyle.MALAY,
            ongoingWindowNotification = p[ONGOING] ?: false,
        )
    }

    suspend fun current(): DisplaySettings = settings.first()

    suspend fun setNameStyle(style: NameStyle) {
        dataStore.edit { it[NAME_STYLE] = style.name }
    }

    suspend fun setOngoingWindowNotification(enabled: Boolean) {
        dataStore.edit { it[ONGOING] = enabled }
    }

    private companion object {
        val NAME_STYLE = stringPreferencesKey("display_name_style")
        val ONGOING = booleanPreferencesKey("display_ongoing_window")
    }
}
