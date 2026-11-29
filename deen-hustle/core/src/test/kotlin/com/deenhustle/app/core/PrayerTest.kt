package com.deenhustle.app.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PrayerTest {

    @Test
    fun `there are five fard prayers`() {
        assertEquals(5, Prayer.entries.count { it.isFard })
    }

    @Test
    fun `malay names match MUIS column names`() {
        assertEquals(
            listOf("Subuh", "Syuruk", "Zohor", "Asar", "Maghrib", "Isyak"),
            Prayer.entries.map { it.malay },
        )
    }

    @Test
    fun `singapore zone resolves`() {
        assertEquals("Asia/Singapore", SingaporeTimeZone.id)
    }
}
