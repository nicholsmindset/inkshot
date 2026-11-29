package com.deenhustle.app.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.deenhustle.app.core.GeoPoint
import com.deenhustle.app.core.PrayerLocation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.TimeZone
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LocationSettingsTest {

    @get:Rule val tmp = TemporaryFolder()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val settings by lazy {
        LocationSettings(PreferenceDataStoreFactory.create(scope = scope) { tmp.root.resolve("loc.preferences_pb") })
    }

    @After fun tearDown() = scope.cancel()

    @Test
    fun defaultsToSingapore() = runBlocking {
        assertEquals(PrayerLocation.Singapore, settings.current())
    }

    @Test
    fun fixInsideSingaporeUsesMuis() = runBlocking {
        val result = settings.setFromFix(GeoPoint(1.4360, 103.7860), TimeZone.of("Asia/Singapore")) // Woodlands
        assertEquals(PrayerLocation.Singapore, result)
        assertEquals(PrayerLocation.Singapore, settings.current())
    }

    @Test
    fun fixOutsideSingaporeIsStoredWithItsZone() = runBlocking {
        val jb = GeoPoint(1.4655, 103.7578)
        val zone = TimeZone.of("Asia/Kuala_Lumpur")
        settings.setFromFix(jb, zone)
        assertEquals(PrayerLocation.Elsewhere(jb, zone), settings.current())
        settings.setSingapore()
        assertEquals(PrayerLocation.Singapore, settings.current())
    }
}
