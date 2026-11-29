package com.deenhustle.app.today

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.deenhustle.app.R
import com.deenhustle.app.core.Prayer
import com.deenhustle.app.core.alarm.AlertMode
import com.deenhustle.app.core.displayName
import com.deenhustle.app.ui.AppIcons
import com.deenhustle.app.ui.Format
import com.deenhustle.app.ui.HealthBanner
import com.deenhustle.app.ui.theme.LocalExtraColors
import kotlinx.datetime.toJavaLocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.time.Duration

@Composable
fun TodayScreen(viewModel: TodayViewModel, needsAttention: Boolean, onOpenHealth: () -> Unit) {
    val state by viewModel.state.collectAsState()
    TodayContent(state, needsAttention, onOpenHealth, onCycleMode = viewModel::cycleMode)
}

/** Stateless Today (FR-03), so it can be UI-tested without Hilt. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayContent(
    state: TodayState?,
    needsAttention: Boolean,
    onOpenHealth: () -> Unit,
    onCycleMode: (Prayer) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showSource by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        if (needsAttention) HealthBanner(onClick = onOpenHealth)
        if (state == null) {
            Text(stringResource(R.string.health_checking))
            return@Column
        }
        DateHeader(state, onSourceClick = { showSource = true })
        NextPrayerCard(state)
        DayList(state, onCycleMode)
    }
    if (showSource && state != null) {
        // Fully expanded: the explanation is short, and at 200% font a half sheet would hide most of it.
        ModalBottomSheet(onDismissRequest = { showSource = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            SourceSheet(state)
        }
    }
}

@Composable
private fun DateHeader(state: TodayState, onSourceClick: () -> Unit) {
    val gregorian = state.date.toJavaLocalDate().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL))
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(gregorian, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        Text(state.hijri.format(state.nameStyle), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val muis = state.dataset != null
        val extra = LocalExtraColors.current
        AssistChip(
            onClick = onSourceClick,
            label = { Text(stringResource(if (muis) R.string.chip_muis else R.string.chip_calculated)) },
            colors = if (muis) {
                AssistChipDefaults.assistChipColors(containerColor = MaterialTheme.colorScheme.primaryContainer, labelColor = MaterialTheme.colorScheme.onPrimaryContainer)
            } else {
                AssistChipDefaults.assistChipColors(containerColor = extra.calculated, labelColor = extra.onCalculated)
            },
            border = null,
            modifier = Modifier.semantics { onClick(label = null) { onSourceClick(); true } },
        )
    }
}

@Composable
private fun NextPrayerCard(state: TodayState) {
    val m = state.moment
    val nextName = m.nextPrayer.displayName(state.nameStyle)
    val countdown = countdownText(m.untilNext)
    val spoken = stringResource(R.string.today_next_spoken, nextName, durationText(m.untilNext), Format.time(m.nextAt, state.zone))
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // One stable, minute-level announcement instead of a label that changes every second.
            Column(Modifier.clearAndSetSemantics { contentDescription = spoken }) {
                Text(stringResource(R.string.today_next), style = MaterialTheme.typography.labelLarge)
                Text(nextName, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.SemiBold)
                Text(countdown, style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Light)
                Text(stringResource(R.string.today_at, Format.time(m.nextAt, state.zone)), style = MaterialTheme.typography.bodyLarge)
            }
            Spacer(Modifier.height(8.dp))
            val window = m.current
            if (window != null) {
                val ends = stringResource(R.string.today_ends_in, window.prayer.displayName(state.nameStyle), durationText(m.untilCurrentEnds!!))
                LinearProgressIndicator(
                    progress = { window.progress(m.now) },
                    modifier = Modifier.fillMaxWidth().height(6.dp).semantics { stateDescription = ends },
                    trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f),
                )
                Text(ends, style = MaterialTheme.typography.bodyLarge)
            } else {
                Text(stringResource(R.string.today_between), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
private fun DayList(state: TodayState, onCycleMode: (Prayer) -> Unit) {
    Column {
        Text(stringResource(R.string.today_list_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() }.padding(bottom = 8.dp))
        state.rows.forEach { row ->
            val name = row.prayer.displayName(state.nameStyle)
            val time = Format.time(row.time, state.zone)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (row.isCurrent) Modifier.background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp)) else Modifier)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
                    Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = if (row.isCurrent) FontWeight.SemiBold else FontWeight.Normal)
                    if (row.isCurrent) Text(stringResource(R.string.today_now), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
                Text(time, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.End, modifier = Modifier.padding(end = 4.dp))
                val mode = row.mode
                if (mode != null) {
                    val modeLabel = modeLabel(mode)
                    val description = stringResource(R.string.today_mode_cd, name, modeLabel)
                    val changeLabel = stringResource(R.string.today_mode_change)
                    IconButton(
                        onClick = { onCycleMode(row.prayer) },
                        modifier = Modifier.semantics {
                            contentDescription = description
                            onClick(label = changeLabel) { onCycleMode(row.prayer); true }
                        },
                    ) {
                        Icon(
                            when (mode) {
                                AlertMode.SOUND -> AppIcons.Sound
                                AlertMode.VIBRATE -> AppIcons.Vibrate
                                AlertMode.SILENT -> AppIcons.Silent
                            },
                            contentDescription = null,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                } else {
                    Spacer(Modifier.size(48.dp))
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
        }
    }
}

@Composable
private fun SourceSheet(state: TodayState) {
    val dataset = state.dataset
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.sheet_title), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
        if (dataset != null) {
            Text(stringResource(R.string.sheet_muis_body), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(R.string.sheet_source, dataset.name ?: dataset.datasetId), style = MaterialTheme.typography.bodyMedium)
            dataset.lastUpdatedAt?.let {
                val updated = java.time.LocalDate.parse(it.take(10)).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG))
                Text(stringResource(R.string.sheet_updated, updated), style = MaterialTheme.typography.bodyMedium)
            }
            Text(stringResource(R.string.sheet_method_muis), style = MaterialTheme.typography.bodyMedium)
        } else {
            Text(stringResource(R.string.sheet_calc_body), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(R.string.sheet_method_calc), style = MaterialTheme.typography.bodyMedium)
        }
        Text(stringResource(R.string.sheet_asr), style = MaterialTheme.typography.bodyMedium)
        Text(stringResource(R.string.sheet_hijri), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun modeLabel(mode: AlertMode) = stringResource(
    when (mode) {
        AlertMode.SOUND -> R.string.mode_sound
        AlertMode.VIBRATE -> R.string.mode_vibrate
        AlertMode.SILENT -> R.string.mode_silent
    },
)

/** "1:12:05" — the big countdown. */
fun countdownText(d: Duration): String {
    val total = d.inWholeSeconds.coerceAtLeast(0)
    return "%d:%02d:%02d".format(total / 3600, (total % 3600) / 60, total % 60)
}

/** "1h 12m" / "12m" / "under a minute", rounded up to the next minute so it never says 0m early. */
@Composable
fun durationText(d: Duration): String {
    val minutes = ((d.inWholeSeconds + 59) / 60).coerceAtLeast(0)
    return when {
        d.inWholeSeconds < 60 -> stringResource(R.string.duration_under_minute)
        minutes >= 60 -> stringResource(R.string.duration_hm, minutes / 60, minutes % 60)
        else -> stringResource(R.string.duration_m, minutes)
    }
}
