package com.deenhustle.app.data

import com.deenhustle.app.core.PrayerLocation
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The location times are computed for. Singapore until onboarding (Prompt 4) lets the user choose
 * manual SG or a one-time GPS fix; this is the single seam to replace then.
 */
@Singleton
class LocationSettings @Inject constructor() {
    suspend fun current(): PrayerLocation = PrayerLocation.Singapore
}
