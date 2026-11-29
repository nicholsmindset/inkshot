package com.deenhustle.app.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.deenhustle.app.core.profiles.SoundProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ProfileStoreTest {
    @get:Rule val tmp = TemporaryFolder()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val store by lazy { ProfileStore(PreferenceDataStoreFactory.create(scope = scope) { tmp.root.resolve("p.preferences_pb") }) }
    private val file get() = tmp.root.resolve("p.preferences_pb")

    @After fun tearDown() = scope.cancel()

    @Test
    fun taggingStoresOnlyASaltedHashAndRemembersTheConnection() = runBlocking {
        store.update { it.copy(enabled = true) }
        store.tag("MyHomeWiFi", SoundProfile.HOME, networkHandle = 77, nowMillis = 1)
        val s = store.current()
        assertEquals(32, s.salt.length)
        assertEquals(1, s.homeHashes.size)
        assertTrue(s.workHashes.isEmpty())
        assertEquals(SoundProfile.HOME, s.lastSeen!!.profile)
        assertEquals(77L, s.lastSeen!!.networkHandle)
        assertFalse("SSID must never be stored in plain text", file.readBytes().toString(Charsets.UTF_8).contains("MyHomeWiFi"))
    }

    @Test
    fun retaggingMovesANetworkBetweenProfiles() = runBlocking {
        store.tag("Office", SoundProfile.HOME, 1, 1)
        store.tag("Office", SoundProfile.WORK, 1, 2)
        val s = store.current()
        assertTrue(s.homeHashes.isEmpty())
        assertEquals(1, s.workHashes.size)
    }

    @Test
    fun observingAnUntaggedWifiRecordsUnknownAndForgetClearsEverything() = runBlocking {
        store.tag("Home", SoundProfile.HOME, 1, 1)
        store.observe("Cafe", networkHandle = 9, nowMillis = 5)
        assertEquals(SoundProfile.UNKNOWN, store.current().lastSeen!!.profile)
        store.observe("Home", networkHandle = 10, nowMillis = 6)
        assertEquals(SoundProfile.HOME, store.current().lastSeen!!.profile)
        store.forgetNetworks()
        assertTrue(store.current().homeHashes.isEmpty())
        assertNull(store.current().lastSeen)
    }
}
