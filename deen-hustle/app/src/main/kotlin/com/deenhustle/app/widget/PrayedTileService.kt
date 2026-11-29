package com.deenhustle.app.widget

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.util.Log
import com.deenhustle.app.R
import com.deenhustle.app.core.displayName
import com.deenhustle.app.core.track.PrayerStatus
import com.deenhustle.app.ui.Format
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Quick Settings tile "Prayed" (FR-12): one tap logs the current prayer (On time). Active once the
 * current prayer is logged; unavailable between Syuruk and Zohor. Subtitle shows the next prayer.
 */
class PrayedTileService : TileService() {

    private var scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onStartListening() {
        super.onStartListening()
        scope.launch { render() }
    }

    override fun onClick() {
        super.onClick()
        scope.launch {
            try {
                val snap = withContext(Dispatchers.IO) { WidgetData.load(this@PrayedTileService) }
                val (prayer, date) = snap.loggable ?: return@launch
                if (!snap.loggableDone) {
                    withContext(Dispatchers.IO) {
                        widgetEntryPoint().tracker().logIfAbsent(date, prayer, PrayerStatus.ON_TIME)
                        WidgetUpdates.refreshAll(applicationContext)
                    }
                }
                render()
            } catch (e: Exception) {
                Log.e("PrayedTile", "Logging from tile failed", e)
            }
        }
    }

    private suspend fun render() {
        val tile = qsTile ?: return
        val snap = runCatching { withContext(Dispatchers.IO) { WidgetData.load(this@PrayedTileService) } }.getOrNull() ?: return
        val next = getString(R.string.tile_next, snap.moment.nextPrayer.displayName(snap.style), Format.time(snap.moment.nextAt, snap.zone))
        val loggable = snap.loggable
        tile.label = getString(R.string.tile_label)
        tile.state = when {
            loggable == null -> Tile.STATE_UNAVAILABLE
            snap.loggableDone -> Tile.STATE_ACTIVE
            else -> Tile.STATE_INACTIVE
        }
        val sub = when {
            loggable == null -> next
            snap.loggableDone -> getString(R.string.tile_logged, loggable.first.displayName(snap.style))
            else -> next
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) tile.subtitle = sub
        tile.contentDescription = listOfNotNull(
            getString(R.string.tile_label),
            loggable?.let { if (snap.loggableDone) getString(R.string.tile_logged, it.first.displayName(snap.style)) else getString(R.string.tile_log_cd, it.first.displayName(snap.style)) },
            next,
        ).joinToString(". ")
        tile.updateTile()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
