package com.deenhustle.app.health

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.deenhustle.app.R
import com.deenhustle.app.alarms.AlarmHealth
import com.deenhustle.app.alarms.HealthDetail
import com.deenhustle.app.alarms.HealthItem
import com.deenhustle.app.alarms.HealthRow
import com.deenhustle.app.alarms.HealthStatus
import com.deenhustle.app.core.NameStyle
import com.deenhustle.app.ui.Format
import com.deenhustle.app.ui.StatusRow
import kotlin.time.Instant

@Composable
fun AlarmHealthScreen(viewModel: HealthViewModel, onOpenOemGuide: () -> Unit, oemName: String, nameStyle: NameStyle) {
    val context = LocalContext.current
    val health by viewModel.health.collectAsState()
    val testAt by viewModel.testScheduledAt.collectAsState()
    var notificationAsked by rememberSaveable { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notificationAsked = true
        viewModel.refresh()
    }
    AlarmHealthContent(
        health = health,
        testScheduledAt = testAt,
        oemName = oemName,
        nameStyle = nameStyle,
        onFix = { row ->
            when (val fix = HealthFixes.fixFor(context, row, notificationAsked)) {
                is Fix.RequestPermission -> permissionLauncher.launch(fix.permission)
                is Fix.OpenSettings -> HealthFixes.launch(context, fix.intent)
                Fix.OemGuide -> onOpenOemGuide()
                null -> Unit
            }
        },
        canFix = { row -> HealthFixes.fixFor(context, row, notificationAsked) != null },
        onTestAdhan = viewModel::testAdhan,
        onOpenOemGuide = onOpenOemGuide,
    )
}

/** Stateless so it can be UI-tested without Hilt. */
@Composable
fun AlarmHealthContent(
    health: AlarmHealth?,
    testScheduledAt: Instant?,
    oemName: String,
    nameStyle: NameStyle,
    onFix: (HealthRow) -> Unit,
    canFix: (HealthRow) -> Boolean,
    onTestAdhan: () -> Unit,
    onOpenOemGuide: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(R.string.health_title), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
        if (health == null) {
            Text(stringResource(R.string.health_checking))
            return@Column
        }
        health.rows.forEach { row ->
            StatusRow(
                title = itemTitle(row.item),
                status = row.status,
                detail = rowDetail(row, health, nameStyle),
                onFix = if (row.status != HealthStatus.OK && row.item != HealthItem.LAST_ADHAN && canFix(row)) ({ onFix(row) }) else null,
            )
            HorizontalDivider()
        }

        OutlinedButton(onClick = onOpenOemGuide, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Text(stringResource(R.string.health_oem, oemName))
        }

        Button(onClick = onTestAdhan, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.health_test)) }
        if (testScheduledAt != null) {
            Text(stringResource(R.string.health_test_scheduled, Format.time(testScheduledAt, health.timeZone)), style = MaterialTheme.typography.bodyMedium)
        }

        Text(stringResource(R.string.health_upcoming), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 16.dp).semantics { heading() })
        val days = health.upcomingAdhans.groupBy { it.date }
        if (days.isEmpty()) Text(stringResource(R.string.health_upcoming_none))
        days.forEach { (date, rows) ->
            Column(Modifier.padding(vertical = 4.dp).semantics(mergeDescendants = true) {}) {
                Text(Format.day(date), style = MaterialTheme.typography.titleSmall)
                Text(
                    rows.joinToString("  ·  ") { "${Format.prayerName(it.prayer, nameStyle)} ${Format.time(it.triggerAtMillis, health.timeZone)}" },
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun itemTitle(item: HealthItem): String = stringResource(
    when (item) {
        HealthItem.NOTIFICATIONS -> R.string.health_item_notifications
        HealthItem.EXACT_ALARMS -> R.string.health_item_exact
        HealthItem.FULL_SCREEN -> R.string.health_item_fullscreen
        HealthItem.BATTERY_OPTIMIZATION -> R.string.health_item_battery
        HealthItem.DND_ACCESS -> R.string.health_item_dnd
        HealthItem.SCHEDULE -> R.string.health_item_schedule
        HealthItem.LAST_ADHAN -> R.string.health_item_last
    },
)

@Composable
private fun rowDetail(row: HealthRow, health: AlarmHealth, nameStyle: NameStyle): String? {
    return when (row.item) {
        HealthItem.SCHEDULE -> when (row.detail) {
            HealthDetail.NOTHING_SCHEDULED -> stringResource(R.string.detail_nothing_scheduled)
            HealthDetail.INEXACT -> stringResource(R.string.detail_inexact)
            HealthDetail.SYSTEM_HAS_NO_ALARM -> stringResource(R.string.detail_system_none)
            else -> {
                val next = health.systemNextAlarm
                val count = pluralStringResource(R.plurals.health_schedule_count, health.upcomingAdhans.size, health.upcomingAdhans.size)
                when {
                    next == null -> count
                    health.systemNextAlarmIsOurs -> "$count ${stringResource(R.string.health_next_alarm, Format.dayAndTime(next, health.timeZone))}"
                    else -> "$count ${stringResource(R.string.health_next_alarm_other, Format.dayAndTime(next, health.timeZone))}"
                }
            }
        }
        HealthItem.LAST_ADHAN -> health.lastAdhan?.let {
            stringResource(R.string.health_last_fired, Format.prayerName(it.prayer, nameStyle), Format.dayAndTime(Instant.fromEpochMilliseconds(it.loggedAtMillis), health.timeZone))
        } ?: stringResource(R.string.detail_none_yet)
        HealthItem.NOTIFICATIONS -> if (row.detail == HealthDetail.CHANNEL_BLOCKED) stringResource(R.string.detail_channel_blocked) else stringResource(R.string.why_notifications)
        HealthItem.EXACT_ALARMS -> stringResource(R.string.why_exact)
        HealthItem.FULL_SCREEN -> stringResource(R.string.why_fullscreen)
        HealthItem.BATTERY_OPTIMIZATION -> stringResource(R.string.why_battery)
        HealthItem.DND_ACCESS -> stringResource(R.string.why_dnd)
    }
}
