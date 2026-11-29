package com.deenhustle.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SettingsDataStoreTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun settingsStoreIsASingleInstancePerProcess() {
        assertSame(
            DataModule.provideSettingsDataStore(context),
            DataModule.provideSettingsDataStore(context),
        )
    }

    @Test
    fun settingsStorePersistsValues() = runBlocking {
        val store = DataModule.provideSettingsDataStore(context)
        val key = booleanPreferencesKey("test_flag")
        store.edit { it[key] = true }
        assertEquals(true, store.data.first()[key])
    }
}
