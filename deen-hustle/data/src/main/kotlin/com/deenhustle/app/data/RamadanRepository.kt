package com.deenhustle.app.data

import android.content.Context
import android.util.Log
import com.deenhustle.app.core.ramadan.RamadanCalendar
import com.deenhustle.app.core.ramadan.RamadanContent
import com.deenhustle.app.core.ramadan.RamadanSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.datetime.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** `content/ramadan.json` (bundled as an asset; readable before first unlock). */
@Singleton
class RamadanRepository @Inject constructor(@param:ApplicationContext private val context: Context) {

    val content: RamadanContent by lazy {
        try {
            RamadanContent.parse(context.assets.open("ramadan.json").bufferedReader().use { it.readText() })
        } catch (e: Exception) {
            // Tests and a broken asset fall back to the documented defaults rather than crash alarms.
            Log.w("RamadanRepository", "Using default Ramadan content", e)
            RamadanContent.DEFAULT
        }
    }

    /** Which of [dates] are Ramadan days (calendar only; mode ON/OFF affects the UI, not the Tarawih days). */
    fun ramadanDays(dates: List<LocalDate>, settings: RamadanSettings): Set<LocalDate> =
        dates.filter { RamadanCalendar.dayOf(it, settings, content) != null }.toSet()
}
