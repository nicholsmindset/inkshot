package com.deenhustle.app.alarmtest

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.deenhustle.app.R
import com.deenhustle.app.core.Prayer
import com.deenhustle.app.core.SingaporeTimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant
import com.deenhustle.app.alarms.R as AlarmsR

/**
 * TEMPORARY (Prompt 3 gate): grant permissions, fire a test adhan, see the schedule.
 * Replaced by the Alarm Health screen in Prompt 4 (FR-07).
 */
@Composable
fun AlarmTestPanel(viewModel: AlarmTestViewModel, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        refresh++ // re-check permissions when returning from Settings
        onPauseOrDispose { }
    }
    val upcoming by viewModel.upcomingAdhans.collectAsState()
    val lastFired by viewModel.lastFired.collectAsState()
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh++ }

    // Read refresh so the statuses recompute after a resume or permission result.
    val notificationsOk = refresh >= 0 && notificationsAllowed(context)
    val exactOk = refresh >= 0 && viewModel.canScheduleExactAlarms()
    val fullScreenOk = refresh >= 0 && fullScreenAllowed(context)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.alarm_test_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })

        StatusRow(stringResource(R.string.alarm_test_notifications), notificationsOk) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
            }
        }
        StatusRow(stringResource(R.string.alarm_test_exact), exactOk) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, "package:${context.packageName}".toUri()))
            }
        }
        StatusRow(stringResource(R.string.alarm_test_fullscreen), fullScreenOk) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                context.startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, "package:${context.packageName}".toUri()))
            }
        }

        Button(onClick = { viewModel.testAdhan() }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.alarm_test_fire))
        }
        OutlinedButton(onClick = { viewModel.reschedule() }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.alarm_test_reschedule))
        }

        Text(stringResource(R.string.alarm_test_upcoming), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        if (upcoming.isEmpty()) {
            Text(stringResource(R.string.alarm_test_none))
        }
        upcoming.forEach { row ->
            Text(stringResource(R.string.alarm_test_row, prayerName(context, row.prayer), formatTime(row.triggerAtMillis), if (row.exact) "" else stringResource(R.string.alarm_test_inexact)))
        }
        Text(
            stringResource(
                R.string.alarm_test_last_fired,
                lastFired?.let { "${it.prayer?.let { p -> prayerName(context, p) } ?: it.kind} ${formatTime(it.loggedAtMillis)}" } ?: stringResource(R.string.alarm_test_never),
            ),
        )
    }
}

@Composable
private fun StatusRow(label: String, ok: Boolean, onFix: () -> Unit) {
    val status = stringResource(if (ok) R.string.alarm_test_ok else R.string.alarm_test_needed)
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        // Status is text ("Allowed" / "Needed"), not colour alone.
        Text(
            "$label: $status",
            color = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
        )
        if (!ok) {
            OutlinedButton(onClick = onFix) { Text(stringResource(R.string.alarm_test_fix)) }
        }
    }
}

private fun notificationsAllowed(context: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    } else {
        NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

private fun fullScreenAllowed(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE ||
        context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()

private fun prayerName(context: Context, name: String): String = context.getString(
    when (runCatching { Prayer.valueOf(name) }.getOrNull()) {
        Prayer.FAJR -> AlarmsR.string.prayer_fajr
        Prayer.SUNRISE -> AlarmsR.string.prayer_sunrise
        Prayer.DHUHR -> AlarmsR.string.prayer_dhuhr
        Prayer.ASR -> AlarmsR.string.prayer_asr
        Prayer.MAGHRIB -> AlarmsR.string.prayer_maghrib
        Prayer.ISHA -> AlarmsR.string.prayer_isha
        null -> return name
    },
)

private fun formatTime(millis: Long): String {
    val t = Instant.fromEpochMilliseconds(millis).toLocalDateTime(SingaporeTimeZone)
    return "%s %02d:%02d".format(t.date, t.hour, t.minute)
}
