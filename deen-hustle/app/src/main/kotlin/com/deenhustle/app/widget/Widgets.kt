package com.deenhustle.app.widget

import android.content.Context
import android.os.SystemClock
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalContext
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.CheckBox
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.deenhustle.app.MainActivity
import com.deenhustle.app.R
import com.deenhustle.app.core.Prayer
import com.deenhustle.app.core.displayName
import com.deenhustle.app.core.track.PrayerStatus
import com.deenhustle.app.ui.Format
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

/** Widget A (FR-12): next prayer name, time and a live countdown (Chronometer — no polling). */
class NextPrayerWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snap = WidgetData.load(context)
        provideContent { GlanceTheme { NextPrayerContent(snap) } }
    }
}

@Composable
private fun NextPrayerContent(s: WidgetSnapshot) {
    val context = LocalContext.current
    val name = s.moment.nextPrayer.displayName(s.style)
    val time = Format.time(s.moment.nextAt, s.zone)
    // Chronometer counts down on its own between updates; the base is in elapsed-realtime.
    val chrono = RemoteViews(context.packageName, R.layout.widget_countdown).apply {
        setChronometer(R.id.countdown, SystemClock.elapsedRealtime() + (s.moment.nextAt - s.now).inWholeMilliseconds, null, true)
        setChronometerCountDown(R.id.countdown, true)
        setContentDescription(R.id.countdown, context.getString(R.string.widget_next_cd, name, time))
    }
    Column(
        modifier = GlanceModifier.fillMaxSize().background(GlanceTheme.colors.widgetBackground).cornerRadius(20.dp).padding(16.dp)
            .clickable(actionStartActivity<MainActivity>()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(context.getString(R.string.today_next), style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 12.sp))
        Text(name, style = TextStyle(color = GlanceTheme.colors.primary, fontSize = 24.sp, fontWeight = FontWeight.Bold))
        Text(context.getString(R.string.today_at, time), style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 14.sp))
        AndroidRemoteViews(chrono)
    }
}

/** Widget B (FR-12): today's five prayers with tap-to-log checkboxes. */
class TodayLogWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snap = WidgetData.load(context)
        provideContent { GlanceTheme { TodayLogContent(snap) } }
    }
}

@Composable
private fun TodayLogContent(s: WidgetSnapshot) {
    val context = LocalContext.current
    Column(modifier = GlanceModifier.fillMaxSize().background(GlanceTheme.colors.widgetBackground).cornerRadius(20.dp).padding(12.dp)) {
        Text(
            Format.day(s.date.toString()),
            style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium),
            modifier = GlanceModifier.clickable(actionStartActivity<MainActivity>()).padding(bottom = 4.dp),
        )
        Prayer.entries.filter { it.isFard }.forEach { prayer ->
            val name = prayer.displayName(s.style)
            val time = Format.time(s.today.instantOf(prayer), s.zone)
            val logged = s.logged[prayer] != null
            val state = context.getString(if (logged) R.string.widget_logged else R.string.status_not_logged)
            Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                CheckBox(
                    checked = logged,
                    onCheckedChange = actionRunCallback<ToggleLogAction>(actionParametersOf(KEY_PRAYER to prayer.name, KEY_DATE to s.date.toString())),
                    text = "$name  $time",
                    modifier = GlanceModifier.defaultWeight().semantics { contentDescription = "$name $time, $state" },
                )
            }
        }
    }
}

private val KEY_PRAYER = ActionParameters.Key<String>("prayer")
private val KEY_DATE = ActionParameters.Key<String>("date")

/** Checkbox tap: log On time, or clear if already logged (it's the user's own record). */
class ToggleLogAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val prayer = parameters[KEY_PRAYER]?.let { runCatching { Prayer.valueOf(it) }.getOrNull() } ?: return
        val date = parameters[KEY_DATE]?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return
        val tracker = context.widgetEntryPoint().tracker()
        val existing = tracker.logsBetween(date, date).first().any { it.prayer == prayer }
        if (existing) tracker.clear(date, prayer) else tracker.log(date, prayer, PrayerStatus.ON_TIME)
        WidgetUpdates.refreshAll(context)
    }
}

class NextPrayerWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NextPrayerWidget()
    override fun onUpdate(context: Context, appWidgetManager: android.appwidget.AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        refreshSoon(context)
    }
}

class TodayLogWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayLogWidget()
    override fun onUpdate(context: Context, appWidgetManager: android.appwidget.AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        refreshSoon(context)
    }
}

/** onUpdate (widget added, boot) also (re)arms the boundary alarm. */
private fun refreshSoon(context: Context) {
    widgetScope.launch { runCatching { WidgetUpdates.refreshAll(context.applicationContext) } }
}

private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
