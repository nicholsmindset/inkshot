package com.deenhustle.app.ramadan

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
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.deenhustle.app.core.HijriCalendar
import com.deenhustle.app.core.ramadan.RamadanDates
import com.deenhustle.app.core.ramadan.RamadanMode
import com.deenhustle.app.core.ramadan.RamadanSource
import com.deenhustle.app.ui.Format
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

@Composable
fun RamadanScreen(viewModel: RamadanViewModel) {
    val state by viewModel.state.collectAsState()
    RamadanContent(
        state,
        onMode = viewModel::setMode,
        onTarawih = viewModel::setTarawih,
        onTarawihMinutes = viewModel::setTarawihMinutes,
        onDates = viewModel::setDates,
        onMakeup = viewModel::adjustMakeup,
    )
}

@Composable
fun RamadanContent(
    state: RamadanScreenState,
    onMode: (RamadanMode) -> Unit = {},
    onTarawih: (Boolean) -> Unit = {},
    onTarawihMinutes: (Int) -> Unit = {},
    onDates: (RamadanDates?) -> Unit = {},
    onMakeup: (Int) -> Unit = {},
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.ramadan_title), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })

        // Mode
        Text(stringResource(R.string.ramadan_mode), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        Column(Modifier.selectableGroup()) {
            RamadanMode.entries.forEach { mode ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .selectable(selected = state.settings.mode == mode, role = Role.RadioButton, onClick = { onMode(mode) }),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = state.settings.mode == mode, onClick = null)
                    Text(
                        stringResource(when (mode) {
                            RamadanMode.AUTO -> R.string.ramadan_mode_auto
                            RamadanMode.ON -> R.string.ramadan_mode_on
                            RamadanMode.OFF -> R.string.ramadan_mode_off
                        }),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(start = 12.dp),
                    )
                }
            }
        }
        HorizontalDivider()

        // Dates
        Text(stringResource(R.string.ramadan_dates), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        val dates = state.dates
        if (dates != null) {
            Text(
                stringResource(R.string.ramadan_dates_value, Format.day(dates.firstDay.toString()), Format.day(dates.lastDay.toString()), pluralStringResource(R.plurals.ramadan_days, dates.days, dates.days)),
                style = MaterialTheme.typography.bodyLarge,
            )
            state.source?.let { Text(stringResource(sourceLabel(it)), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            Text(stringResource(R.string.ramadan_dates_unknown), style = MaterialTheme.typography.bodyMedium)
        }
        DatesEditor(state, onDates)
        HorizontalDivider()

        // Tarawih
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(value = state.settings.tarawihReminder, role = Role.Switch, onValueChange = onTarawih),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.ramadan_tarawih), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.ramadan_tarawih_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = state.settings.tarawihReminder, onCheckedChange = null)
        }
        if (state.settings.tarawihReminder) {
            val m = state.settings.tarawihMinutesAfterIsha
            Stepper(
                text = pluralStringResource(R.plurals.ramadan_tarawih_minutes, m, m),
                minusLabel = stringResource(R.string.ramadan_tarawih_earlier),
                plusLabel = stringResource(R.string.ramadan_tarawih_later),
                canMinus = m >= 5, canPlus = m <= 85,
                onMinus = { onTarawihMinutes(m - 5) }, onPlus = { onTarawihMinutes(m + 5) },
            )
        }
        HorizontalDivider()

        // Fasting record
        Text(stringResource(R.string.ramadan_fasts), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        Text(stringResource(R.string.ramadan_fasts_summary, state.fasted, state.notFasted), style = MaterialTheme.typography.bodyLarge)
        Text(stringResource(R.string.ramadan_makeup), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        Stepper(
            text = pluralStringResource(R.plurals.ramadan_makeup_count, state.makeup, state.makeup),
            minusLabel = stringResource(R.string.ramadan_makeup_subtract),
            plusLabel = stringResource(R.string.ramadan_makeup_add),
            canMinus = state.makeup > 0, canPlus = true,
            onMinus = { onMakeup(-1) }, onPlus = { onMakeup(+1) },
        )
        Text(stringResource(R.string.ramadan_private), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(pluralStringResource(R.plurals.ramadan_imsak_note, state.imsakMinutes, state.imsakMinutes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Set the dates MUIS announced: first day (± a day at a time) and 29/30 days. Never guessed by the app. */
@Composable
private fun DatesEditor(state: RamadanScreenState, onDates: (RamadanDates?) -> Unit) {
    var editing by rememberSaveable { mutableStateOf(false) }
    val user = state.settings.userDates
    if (!editing) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { editing = true }) { Text(stringResource(R.string.ramadan_set_dates)) }
            if (user != null) TextButton(onClick = { onDates(null) }) { Text(stringResource(R.string.ramadan_clear_dates)) }
        }
        return
    }
    val start0 = user?.firstDay ?: state.dates?.firstDay ?: state.suggestedStart ?: return
    var offset by rememberSaveable { mutableIntStateOf(0) }
    var days by rememberSaveable { mutableIntStateOf(user?.days ?: state.dates?.days ?: 30) }
    val first: LocalDate = start0.plus(DatePeriod(days = offset))
    Text(stringResource(R.string.ramadan_set_dates_body), style = MaterialTheme.typography.bodyMedium)
    Stepper(
        text = stringResource(R.string.ramadan_first_day, Format.day(first.toString())),
        minusLabel = stringResource(R.string.ramadan_day_earlier),
        plusLabel = stringResource(R.string.ramadan_day_later),
        canMinus = offset > -3, canPlus = offset < 3,
        onMinus = { offset-- }, onPlus = { offset++ },
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(29, 30).forEach { n ->
            FilterChip(selected = days == n, onClick = { days = n }, label = { Text(pluralStringResource(R.plurals.ramadan_days, n, n)) })
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = {
            // The Hijri year of the chosen Ramadan: the 15th is always well inside the month.
            val year = HijriCalendar.from(first.plus(DatePeriod(days = 14))).year
            onDates(RamadanDates(year, first, days))
            editing = false
        }) { Text(stringResource(R.string.ramadan_save_dates)) }
        TextButton(onClick = { editing = false }) { Text(stringResource(R.string.ramadan_cancel)) }
    }
}

@Composable
private fun Stepper(text: String, minusLabel: String, plusLabel: String, canMinus: Boolean, canPlus: Boolean, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        OutlinedButton(onClick = onMinus, enabled = canMinus, modifier = Modifier.semantics { contentDescription = minusLabel }) { Text("−") }
        Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
        OutlinedButton(onClick = onPlus, enabled = canPlus, modifier = Modifier.semantics { contentDescription = plusLabel }) { Text("+") }
    }
}

fun sourceLabel(source: RamadanSource): Int = when (source) {
    RamadanSource.USER -> R.string.ramadan_source_user
    RamadanSource.MUIS_ANNOUNCED -> R.string.ramadan_source_muis
    RamadanSource.UMM_AL_QURA -> R.string.ramadan_source_uq
}
