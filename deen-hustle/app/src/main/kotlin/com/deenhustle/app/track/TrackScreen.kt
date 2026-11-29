package com.deenhustle.app.track

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.deenhustle.app.R
import com.deenhustle.app.core.Prayer
import com.deenhustle.app.core.displayName
import com.deenhustle.app.core.track.PrayerStatus
import com.deenhustle.app.today.statusLabel
import com.deenhustle.app.ui.Format
import kotlinx.coroutines.launch
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.toJavaLocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle

@Composable
fun TrackScreen(viewModel: TrackViewModel) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    TrackContent(
        state = state,
        onMonth = viewModel::showMonth,
        onQada = viewModel::adjustQada,
        onDuha = viewModel::setDuha,
        onTahajjud = viewModel::setTahajjud,
        onExport = {
            scope.launch { CsvShare.share(context, viewModel.exportCsv(), "deen-hustle-tracker-${state?.today}.csv") }
        },
    )
}

/** Stateless Track tab (FR-10). Copy is encouraging, never guilt. */
@Composable
fun TrackContent(
    state: TrackState?,
    onMonth: (YearMonth) -> Unit,
    onQada: (Int) -> Unit,
    onDuha: (Boolean) -> Unit,
    onTahajjud: (Boolean) -> Unit,
    onExport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Text(stringResource(R.string.tab_track), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
        if (state == null) return@Column
        StreakCard(state)
        WeekGrid(state)
        MonthHeatmap(state, onMonth)
        QadaCounter(state.qada, onQada)
        SunnahReminders(state, onDuha, onTahajjud)
        OutlinedButton(onClick = onExport, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.track_export)) }
        Text(stringResource(R.string.track_export_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun StreakCard(state: TrackState) {
    val s = state.streak
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp).semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (s.current > 0) {
                Text(pluralStringResource(R.plurals.streak_current, s.current, s.current), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.streak_keep_going), style = MaterialTheme.typography.bodyLarge)
            } else {
                Text(stringResource(R.string.streak_fresh_start), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.streak_how), style = MaterialTheme.typography.bodyLarge)
            }
            if (s.best > 0) Text(pluralStringResource(R.plurals.streak_best, s.best, s.best), style = MaterialTheme.typography.bodyMedium)
            val grace = s.graceUsedOn
            Text(
                when {
                    grace != null -> stringResource(R.string.grace_used, Format.day(grace.toString()))
                    s.graceAvailable -> stringResource(R.string.grace_available)
                    else -> stringResource(R.string.grace_resting)
                },
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

private fun glyph(status: PrayerStatus?) = when (status) {
    PrayerStatus.ON_TIME -> "✓"
    PrayerStatus.LATE -> "◷"
    PrayerStatus.MOSQUE -> "⌂"
    PrayerStatus.QADA -> "↺"
    PrayerStatus.MISSED -> "–"
    null -> "·"
}

@Composable
private fun WeekGrid(state: TrackState) {
    val fard = Prayer.entries.filter { it.isFard }
    val locale = LocalConfiguration.current.locales[0]
    val notLogged = stringResource(R.string.status_not_logged)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.track_week), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        Row(Modifier.fillMaxWidth()) {
            Box(Modifier.weight(1.6f))
            state.week.forEach { d ->
                Text(
                    d.toJavaLocalDate().dayOfWeek.getDisplayName(TextStyle.NARROW, locale),
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).clearAndSetSemantics { },
                )
            }
        }
        fard.forEach { prayer ->
            val name = prayer.displayName(state.nameStyle)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1.6f).clearAndSetSemantics { })
                state.week.forEach { d ->
                    val status = state.statuses[d to prayer]
                    val label = status?.let { statusLabel(it) } ?: notLogged
                    val day = Format.day(d.toString())
                    Box(
                        Modifier.weight(1f).aspectRatio(1f).padding(2.dp)
                            .background(cellColor(status), RoundedCornerShape(8.dp))
                            .semantics { contentDescription = "$name, $day: $label" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(glyph(status), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
        Text(stringResource(R.string.track_legend), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun cellColor(status: PrayerStatus?) = when (status) {
    PrayerStatus.ON_TIME, PrayerStatus.MOSQUE -> MaterialTheme.colorScheme.primaryContainer
    PrayerStatus.LATE, PrayerStatus.QADA -> MaterialTheme.colorScheme.surfaceVariant
    PrayerStatus.MISSED, null -> MaterialTheme.colorScheme.surface
}

@Composable
private fun MonthHeatmap(state: TrackState, onMonth: (YearMonth) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val month = state.month
    val title = month.first.toJavaLocalDate().format(DateTimeFormatter.ofPattern("LLLL yyyy", locale))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).semantics { heading() })
            TextButton(onClick = { onMonth(month.previous()) }) { Text(stringResource(R.string.track_prev_month)) }
            if (month != YearMonth.of(state.today)) TextButton(onClick = { onMonth(month.next()) }) { Text(stringResource(R.string.track_next_month)) }
        }
        val days = month.days
        val lead = (days.first().dayOfWeek.ordinal - DayOfWeek.MONDAY.ordinal + 7) % 7 // Monday-first weeks
        val cells: List<kotlinx.datetime.LocalDate?> = List(lead) { null } + days
        val primary = MaterialTheme.colorScheme.primary
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth().widthIn(max = 480.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                (0 until 7).forEach { i ->
                    val d = week.getOrNull(i)
                    if (d == null || d > state.today) {
                        Box(Modifier.weight(1f).aspectRatio(1f))
                    } else {
                        val n = state.monthCounts[d] ?: 0
                        val description = pluralStringResource(R.plurals.heatmap_day, n, d.toJavaLocalDate().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale)), n)
                        Box(
                            Modifier.weight(1f).aspectRatio(1f)
                                .background(if (n == 0) MaterialTheme.colorScheme.surfaceVariant else primary.copy(alpha = 0.15f + 0.17f * n), RoundedCornerShape(6.dp))
                                .semantics { contentDescription = description },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                d.day.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (n >= 4) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QadaCounter(qada: Int, onQada: (Int) -> Unit) {
    val add = stringResource(R.string.qada_add)
    val subtract = stringResource(R.string.qada_subtract)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.qada_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            OutlinedButton(onClick = { onQada(-1) }, enabled = qada > 0, modifier = Modifier.semantics { contentDescription = subtract }) { Text("−") }
            Text(
                pluralStringResource(R.plurals.qada_count, qada, qada),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
            )
            OutlinedButton(onClick = { onQada(+1) }, modifier = Modifier.semantics { contentDescription = add }) { Text("+") }
        }
        Text(stringResource(R.string.qada_body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SunnahReminders(state: TrackState, onDuha: (Boolean) -> Unit, onTahajjud: (Boolean) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.sunnah_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        ToggleRow(stringResource(R.string.sunnah_duha), stringResource(R.string.sunnah_duha_body), state.duhaReminder, onDuha)
        HorizontalDivider()
        ToggleRow(stringResource(R.string.sunnah_tahajjud), stringResource(R.string.sunnah_tahajjud_body), state.tahajjudReminder, onTahajjud)
    }
}

@Composable
private fun ToggleRow(title: String, body: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(value = checked, role = Role.Switch, onValueChange = onChange).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}
