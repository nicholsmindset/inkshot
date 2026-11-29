package com.deenhustle.app.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.deenhustle.app.core.Prayer
import com.deenhustle.app.core.track.PrayerStatus
import com.deenhustle.app.data.track.TrackerDatabase
import com.deenhustle.app.data.track.TrackerRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.time.Clock
import kotlin.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TrackerRepositoryTest {

    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), TrackerDatabase::class.java).allowMainThreadQueries().build()
    private val repo = TrackerRepository(db.dao(), object : Clock { override fun now() = Instant.parse("2026-11-29T10:00:00Z") })
    private val d = LocalDate(2026, 11, 29)

    @After fun tearDown() = db.close()

    @Test
    fun logReplacesAndClears() = runBlocking {
        repo.log(d, Prayer.ASR, PrayerStatus.LATE)
        repo.log(d, Prayer.ASR, PrayerStatus.MOSQUE)
        val logs = repo.logsBetween(d, d).first()
        assertEquals(1, logs.size)
        assertEquals(PrayerStatus.MOSQUE, logs.single().status)
        repo.clear(d, Prayer.ASR)
        assertTrue(repo.logsBetween(d, d).first().isEmpty())
    }

    @Test
    fun notificationLogNeverOverwritesAUserChoice() = runBlocking {
        repo.log(d, Prayer.ISHA, PrayerStatus.MOSQUE)
        assertFalse(repo.logIfAbsent(d, Prayer.ISHA, PrayerStatus.ON_TIME))
        assertEquals(PrayerStatus.MOSQUE, repo.snapshot().single().status)
        assertTrue(repo.logIfAbsent(d, Prayer.FAJR, PrayerStatus.ON_TIME))
    }

    @Test
    fun qadaCounterAddsSubtractsAndNeverGoesNegative() = runBlocking {
        assertEquals(0, repo.qada.first())
        repo.adjustQada(+3)
        repo.adjustQada(-1)
        assertEquals(2, repo.qada.first())
        repo.adjustQada(-10)
        assertEquals(0, repo.qadaNow())
    }

    @Test
    fun rangeQueryIsInclusive() = runBlocking {
        listOf(LocalDate(2026, 11, 27), LocalDate(2026, 11, 28), LocalDate(2026, 11, 30)).forEach { repo.log(it, Prayer.FAJR, PrayerStatus.ON_TIME) }
        assertEquals(2, repo.logsBetween(LocalDate(2026, 11, 28), LocalDate(2026, 11, 30)).first().size)
    }
}
