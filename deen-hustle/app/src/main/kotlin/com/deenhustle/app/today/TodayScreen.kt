package com.deenhustle.app.today

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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
import com.deenhustle.app.core.track.PrayerStatus
import com.deenhustle.app.core.ramadan.FastStatus
import com.deenhustle.app.core.ramadan.RamadanSource
import com.deenhustle.app.core.ramadan.RamadanTarget
import com.deenhustle.app.core.displayName
import com.deenhustle.app.ui.AppIcons
import com.deenhustle.app.ui.Format
import com.deenhustle.app.ui.HealthBanner
import com.deenhustle.app.ui.theme.LocalExtraColors
import com.deenhustle.app.ui.theme.PrayerSkies
import com.deenhustle.app.ui.theme.heroColors
import com.deenhustle.app.ui.theme.PrayerSky
import com.deenhustle.app.ui.theme.TabularNumbers
import kotlinx.datetime.toJavaLocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.time.Duration

@Composable
fun TodayScreen(
    viewModel: TodayViewModel,
    needsAttention: Boolean,
    onOpenHealth: () -> Unit,
    logNow: Boolean = false,
    onLogNowHandled: () -> Unit = {},
    supporter: com.deenhustle.app.plus.SupporterViewModel? = null,
    onOpenPlus: () -> Unit = {},
) {
    val state by viewModel.state.collectAsState()
    val showSupporter = supporter?.visible?.collectAsState()?.value == true
    TodayContent(
        state, needsAttention, onOpenHealth, onCycleMode = viewModel::cycleMode, onLog = viewModel::log,
        logNow = logNow, onLogNowHandled = onLogNowHandled, onLogFast = viewModel::logFast,
        footer = {
            // Never alongside an alarm problem: fixing adhans comes first.
            if (showSupporter && !needsAttention && supporter != null) {
                com.deenhustle.app.plus.SupporterCard(
                    onOpenPlus = { supporter.dismiss(); onOpenPlus() },
                    onDismiss = supporter::dismiss,
                    onOptOut = supporter::optOut,
                )
            }
        },
    )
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
    onLog: (Prayer, PrayerStatus?) -> Unit = { _, _ -> },
    logNow: Boolean = false,
    onLogNowHandled: () -> Unit = {},
    onLogFast: (FastStatus?) -> Unit = {},
    /** The supporter card (v2 Prompt 12), shown under the day list when the rules allow. */
    footer: @Composable () -> Unit = {},
) {
    var showSource by rememberSaveable { mutableStateOf(false) }
    var logging by rememberSaveable { mutableStateOf<Prayer?>(null) }
    // "Log prayer" shortcut: open the picker for the prayer whose window is open now.
    LaunchedEffect(logNow, state != null) {
        if (logNow && state != null) {
            logging = state.moment.current?.prayer
            onLogNowHandled()
        }
    }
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
        state.ramadan?.let { RamadanCard(it, state, onLogFast) }
        NextPrayerCard(state)
        DayList(state, onCycleMode, onOpenLog = { logging = it })
        footer()
    }
    val loggingPrayer = logging
    if (loggingPrayer != null && state != null) {
        ModalBottomSheet(onDismissRequest = { logging = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            StatusPicker(
                name = loggingPrayer.displayName(state.nameStyle),
                current = state.rows.first { it.prayer == loggingPrayer }.status,
                onPick = { status ->
                    onLog(loggingPrayer, status)
                    logging = null
                },
            )
        }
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

/** Ramadan mode (v2 Prompt 11): Imsak/Iftar countdown and today's fast. */
@Composable
private fun RamadanCard(r: RamadanUi, state: TodayState, onLogFast: (FastStatus?) -> Unit) {
    val title = r.day?.let { stringResource(R.string.ramadan_day, it.dayNumber) } ?: stringResource(R.string.ramadan_title)
    val sourceNote = r.day?.let {
        stringResource(when (it.source) {
            RamadanSource.USER -> R.string.ramadan_source_user
            RamadanSource.MUIS_ANNOUNCED -> R.string.ramadan_source_muis
            RamadanSource.UMM_AL_QURA -> R.string.ramadan_source_uq
        })
    }
    val countdown = stringResource(
        if (r.target == RamadanTarget.IFTAR) R.string.ramadan_iftar_in else R.string.ramadan_imsak_in,
        durationText(r.targetAt - state.moment.now),
        Format.time(r.targetAt, state.zone),
    )
    val times = stringResource(R.string.ramadan_times, Format.time(r.times.imsak, state.zone), Format.time(r.times.subuh, state.zone), Format.time(r.times.iftar, state.zone))
    Card(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.semantics(mergeDescendants = true) {}) {
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
                if (sourceNote != null) Text(sourceNote, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(countdown, style = MaterialTheme.typography.headlineSmall)
                Text(times, style = MaterialTheme.typography.bodyMedium)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = r.fast == FastStatus.FASTED,
                    onClick = { onLogFast(if (r.fast == FastStatus.FASTED) null else FastStatus.FASTED) },
                    label = { Text(stringResource(R.string.fast_fasted)) },
                )
                FilterChip(
                    selected = r.fast == FastStatus.NOT_FASTED,
                    onClick = { onLogFast(if (r.fast == FastStatus.NOT_FASTED) null else FastStatus.NOT_FASTED) },
                    label = { Text(stringResource(R.string.fast_not_fasted)) },
                )
            }
        }
    }
}

@Composable
private fun NextPrayerCard(state: TodayState) {
    val m = state.moment
    val nextName = m.nextPrayer.displayName(state.nameStyle)
    val countdown = countdownText(m.untilNext)
    val spoken = stringResource(R.string.today_next_spoken, nextName, durationText(m.untilNext), Format.time(m.nextAt, state.zone))
    // The hero is lit by the sky of the period we're in (design §1): light at Zohor/Asar, dark otherwise,
    // in both app themes. Its text colours come with the sky (contrast verified in ThemeContrastTest).
    val skyPrayer = skyPrayer(state)
    val hero = PrayerSkies.all.getValue(skyPrayer).heroColors()
    Card(
        colors = CardDefaults.cardColors(containerColor = hero.scrim, contentColor = hero.text),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(Modifier.fillMaxWidth()) {
            PrayerSky(skyPrayer, Modifier.matchParentSize().clearAndSetSemantics { })
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // One stable, minute-level announcement instead of a label that changes every second.
                Column(Modifier.clearAndSetSemantics { contentDescription = spoken }) {
                    Text(stringResource(R.string.today_next), style = MaterialTheme.typography.labelLarge, color = hero.secondary)
                    Text(nextName, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.SemiBold)
                    Text(countdown, style = MaterialTheme.typography.displayMedium.merge(TabularNumbers), fontWeight = FontWeight.Light, color = hero.accent)
                    Text(stringResource(R.string.today_at, Format.time(m.nextAt, state.zone)), style = MaterialTheme.typography.bodyLarge)
                }
                Spacer(Modifier.height(8.dp))
                val window = m.current
                if (window != null) {
                    val ends = stringResource(R.string.today_ends_in, window.prayer.displayName(state.nameStyle), durationText(m.untilCurrentEnds!!))
                    LinearProgressIndicator(
                        progress = { window.progress(m.now) },
                        modifier = Modifier.fillMaxWidth().height(6.dp).semantics { stateDescription = ends },
                        color = hero.accent,
                        trackColor = hero.text.copy(alpha = 0.2f),
                    )
                    Text(ends, style = MaterialTheme.typography.bodyLarge, color = hero.secondary)
                } else {
                    Text(stringResource(R.string.today_between), style = MaterialTheme.typography.bodyLarge, color = hero.secondary)
                }
            }
        }
    }
}

/** The sky to show: the last prayer time (Syuruk included) that has passed today; before Subuh, the night (Isyak). */
internal fun skyPrayer(state: TodayState): Prayer =
    state.rows.lastOrNull { it.time <= state.moment.now }?.prayer ?: Prayer.ISHA

@Composable
private fun DayList(state: TodayState, onCycleMode: (Prayer) -> Unit, onOpenLog: (Prayer) -> Unit) {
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
                val logLabel = stringResource(R.string.today_log_action, name)
                Column(
                    Modifier.weight(1f).then(
                        if (row.prayer.isFard) Modifier.clickable(onClickLabel = logLabel, role = Role.Button) { onOpenLog(row.prayer) } else Modifier,
                    ).semantics(mergeDescendants = true) {},
                ) {
                    Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = if (row.isCurrent) FontWeight.SemiBold else FontWeight.Normal)
                    if (row.isCurrent) Text(stringResource(R.string.today_now), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    when {
                        row.status != null -> Text(statusLabel(row.status), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        row.prayer.isFard -> Text(stringResource(R.string.today_tap_to_log), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                    }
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
private fun StatusPicker(name: String, current: PrayerStatus?, onPick: (PrayerStatus?) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.log_title, name), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() }.padding(bottom = 8.dp))
        PrayerStatus.entries.forEach { status ->
            Row(
                Modifier.fillMaxWidth().selectable(selected = current == status, role = Role.RadioButton) { onPick(status) }.padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = current == status, onClick = null)
                Text(statusLabel(status), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 12.dp))
            }
        }
        if (current != null) {
            TextButton(onClick = { onPick(null) }) { Text(stringResource(R.string.log_clear)) }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun statusLabel(status: PrayerStatus): String = stringResource(
    when (status) {
        PrayerStatus.ON_TIME -> R.string.status_on_time
        PrayerStatus.LATE -> R.string.status_late
        PrayerStatus.MOSQUE -> R.string.status_mosque
        PrayerStatus.QADA -> R.string.status_qada
        PrayerStatus.MISSED -> R.string.status_missed
    },
)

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
