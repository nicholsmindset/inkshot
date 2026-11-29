package com.deenhustle.app.calendar

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.deenhustle.app.R
import com.deenhustle.app.core.NameStyle
import com.deenhustle.app.core.Prayer
import com.deenhustle.app.core.SingaporeTimeZone
import com.deenhustle.app.core.calendar.BlockTitle
import com.deenhustle.app.core.calendar.CalendarGuardSettings
import com.deenhustle.app.core.calendar.Conflict
import com.deenhustle.app.core.displayName
import com.deenhustle.app.core.plus.PlusFeature
import com.deenhustle.app.plus.PlusLockedCard
import com.deenhustle.app.ui.Format
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

@Composable
fun CalendarGuardScreen(viewModel: CalendarGuardViewModel, onOpenPlus: () -> Unit) {
    val state by viewModel.state.collectAsState()
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.all { it }) viewModel.setEnabled(true) else viewModel.refresh()
    }
    CalendarGuardContent(
        state,
        onOpenPlus = onOpenPlus,
        onEnable = { on ->
            if (on && !state.hasPermission) permission.launch(arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR))
            else viewModel.setEnabled(on)
        },
        onPickCalendar = viewModel::pickCalendar,
        onTogglePrayer = viewModel::togglePrayer,
        onMinutes = viewModel::setMinutes,
        onWeekdaysOnly = viewModel::setWeekdaysOnly,
        onTitle = viewModel::setTitle,
        onRemoveAll = viewModel::removeAll,
    )
}

@Composable
fun CalendarGuardContent(
    state: GuardUi,
    zone: TimeZone = SingaporeTimeZone,
    onOpenPlus: () -> Unit = {},
    onEnable: (Boolean) -> Unit = {},
    onPickCalendar: (Long) -> Unit = {},
    onTogglePrayer: (Prayer) -> Unit = {},
    onMinutes: (Int) -> Unit = {},
    onWeekdaysOnly: (Boolean) -> Unit = {},
    onTitle: (BlockTitle) -> Unit = {},
    onRemoveAll: () -> Unit = {},
) {
    val s = state.settings
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.guard_title), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
        Text(stringResource(R.string.guard_intro), style = MaterialTheme.typography.bodyLarge)

        if (!state.plusActive) {
            PlusLockedCard(PlusFeature.CALENDAR_GUARD, onOpenPlus)
            // Blocks added while a member can always be removed.
            if (s.enabled) OutlinedButton(onClick = onRemoveAll) { Text(stringResource(R.string.guard_remove_all)) }
            Text(stringResource(R.string.guard_privacy), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@Column
        }

        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(value = s.enabled, role = Role.Switch, onValueChange = onEnable),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.guard_enable), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Switch(checked = s.enabled, onCheckedChange = null)
        }
        state.outcome?.let { StatusLine(it) }

        if (s.enabled && state.hasPermission) {
            HorizontalDivider()
            Text(stringResource(R.string.guard_calendar), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            if (state.calendars.isEmpty()) {
                Text(stringResource(R.string.guard_no_calendars), style = MaterialTheme.typography.bodyMedium)
            }
            Column(Modifier.selectableGroup()) {
                state.calendars.forEach { c ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected = s.calendarId == c.id, role = Role.RadioButton, onClick = { onPickCalendar(c.id) }),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = s.calendarId == c.id, onClick = null)
                        Column(Modifier.padding(start = 12.dp)) {
                            Text(c.name, style = MaterialTheme.typography.bodyLarge)
                            if (c.account.isNotBlank() && c.account != c.name) Text(c.account, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            HorizontalDivider()
            Text(stringResource(R.string.guard_prayers), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Prayer.entries.filter { it.isFard }.forEach { p ->
                    FilterChip(selected = p in s.prayers, onClick = { onTogglePrayer(p) }, label = { Text(p.displayName(state.nameStyle)) })
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                val shorter = stringResource(R.string.guard_shorter)
                val longer = stringResource(R.string.guard_longer)
                OutlinedButton(onClick = { onMinutes(s.blockMinutes - 5) }, enabled = s.blockMinutes - 5 >= CalendarGuardSettings.BLOCK_RANGE.first, modifier = Modifier.semantics { contentDescription = shorter }) { Text("−") }
                Text(pluralStringResource(R.plurals.guard_minutes, s.blockMinutes, s.blockMinutes), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                OutlinedButton(onClick = { onMinutes(s.blockMinutes + 5) }, enabled = s.blockMinutes + 5 <= CalendarGuardSettings.BLOCK_RANGE.last, modifier = Modifier.semantics { contentDescription = longer }) { Text("+") }
            }
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(value = s.weekdaysOnly, role = Role.Switch, onValueChange = onWeekdaysOnly),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.guard_weekdays), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Switch(checked = s.weekdaysOnly, onCheckedChange = null)
            }

            Text(stringResource(R.string.guard_event_name), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            Column(Modifier.selectableGroup()) {
                BlockTitle.entries.forEach { t ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected = s.title == t, role = Role.RadioButton, onClick = { onTitle(t) }),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = s.title == t, onClick = null)
                        Text(
                            when (t) {
                                BlockTitle.PRAYER -> stringResource(R.string.guard_title_prayer, Prayer.DHUHR.displayName(state.nameStyle))
                                BlockTitle.BREAK -> stringResource(R.string.guard_title_break)
                                BlockTitle.BUSY -> stringResource(R.string.guard_title_busy)
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(start = 12.dp),
                        )
                    }
                }
            }
            Text(stringResource(R.string.guard_event_name_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            HorizontalDivider()
            Conflicts(state.outcome?.conflicts.orEmpty(), zone, state.nameStyle)
            OutlinedButton(onClick = onRemoveAll) { Text(stringResource(R.string.guard_remove_all)) }
        }
        Text(stringResource(R.string.guard_privacy), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun StatusLine(o: GuardOutcome) {
    val text = when (o.status) {
        GuardStatus.OFF -> return
        GuardStatus.NEEDS_PLUS -> stringResource(R.string.guard_status_plus)
        GuardStatus.NEEDS_PERMISSION -> stringResource(R.string.guard_status_permission)
        GuardStatus.NEEDS_CALENDAR -> stringResource(R.string.guard_status_calendar)
        GuardStatus.ON -> pluralStringResource(R.plurals.guard_status_on, CalendarGuardSettings.DAYS_AHEAD, CalendarGuardSettings.DAYS_AHEAD)
    }
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Conflicts(conflicts: List<Conflict>, zone: TimeZone, style: NameStyle) {
    Text(stringResource(R.string.guard_conflicts), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
    if (conflicts.isEmpty()) {
        Text(stringResource(R.string.guard_conflicts_none), style = MaterialTheme.typography.bodyMedium)
        return
    }
    conflicts.forEach { c ->
        val day = Format.day(c.block.start.toLocalDateTime(zone).date.toString())
        Column(Modifier.semantics(mergeDescendants = true) {}) {
            Text(
                stringResource(R.string.guard_conflict_prayer, day, c.block.prayer.displayName(style), Format.time(c.block.start, zone)),
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                stringResource(R.string.guard_conflict_event, c.event.title.ifBlank { stringResource(R.string.guard_untitled) }, Format.time(c.event.start, zone), Format.time(c.event.end, zone)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
