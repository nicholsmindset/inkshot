package com.deenhustle.app.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.deenhustle.app.AppLanguage
import com.deenhustle.app.BuildConfig
import com.deenhustle.app.R
import com.deenhustle.app.core.NameStyle
import com.deenhustle.app.core.Prayer
import com.deenhustle.app.core.alarm.AlertMode
import com.deenhustle.app.core.displayName

@Composable
private fun TabColumn(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
        content()
    }
}

/** Alarms tab: per-prayer on/off and alert mode, plus Alarm Health. */
@Composable
fun AlarmsTab(
    viewModel: AlarmsViewModel,
    onOpenHealth: () -> Unit,
    onOpenOemGuide: () -> Unit,
    onOpenFajrRise: () -> Unit = {},
    onOpenProfiles: () -> Unit = {},
    onOpenCalendarGuard: () -> Unit = {},
) {
    val settings by viewModel.settings.collectAsState()
    val display by viewModel.display.collectAsState()
    TabColumn(stringResource(R.string.tab_alarms)) {
        Prayer.entries.filter { it.isFard }.forEach { prayer ->
            val alarm = settings[prayer]
            val name = prayer.displayName(display.nameStyle)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(value = alarm.enabled, role = Role.Switch, onValueChange = { viewModel.setEnabled(prayer, it) }),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.alarms_adhan_for, name), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Switch(checked = alarm.enabled, onCheckedChange = null)
                }
                if (alarm.enabled) {
                    Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AlertMode.entries.forEach { mode ->
                            FilterChip(
                                selected = alarm.mode == mode,
                                onClick = { viewModel.setMode(prayer, mode) },
                                label = {
                                    Text(stringResource(when (mode) { AlertMode.SOUND -> R.string.mode_sound; AlertMode.VIBRATE -> R.string.mode_vibrate; AlertMode.SILENT -> R.string.mode_silent }))
                                },
                            )
                        }
                    }
                }
                HorizontalDivider()
            }
        }
        OutlinedButton(onClick = onOpenFajrRise, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.rise_screen_title)) }
        OutlinedButton(onClick = onOpenProfiles, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.profiles_title)) }
        OutlinedButton(onClick = onOpenCalendarGuard, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.guard_title)) }
        OutlinedButton(onClick = onOpenHealth, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.health_title)) }
        OutlinedButton(onClick = onOpenOemGuide, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.home_oem)) }
    }
}

/** More tab: settings and about. */
@Composable
fun MoreTab(viewModel: MoreViewModel, onOpenHealth: () -> Unit, onOpenOemGuide: () -> Unit, onOpenRamadan: () -> Unit = {}, onOpenPlus: () -> Unit = {}, onOpenPlaces: () -> Unit = {}) {
    val settings by viewModel.settings.collectAsState()
    TabColumn(stringResource(R.string.tab_more)) {
        Text(stringResource(R.string.more_names), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        Column(Modifier.selectableGroup()) {
            NameStyle.entries.forEach { style ->
                Row(
                    Modifier.fillMaxWidth().selectable(selected = settings.nameStyle == style, role = Role.RadioButton, onClick = { viewModel.setNameStyle(style) }).padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = settings.nameStyle == style, onClick = null)
                    Text(
                        stringResource(if (style == NameStyle.MALAY) R.string.more_names_malay else R.string.more_names_english),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(start = 12.dp),
                    )
                }
            }
        }
        HorizontalDivider()
        LanguageSection()
        HorizontalDivider()
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(value = settings.ongoingWindowNotification, role = Role.Switch, onValueChange = viewModel::setOngoing),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.more_ongoing), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.more_ongoing_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = settings.ongoingWindowNotification, onCheckedChange = null)
        }
        HorizontalDivider()
        OutlinedButton(onClick = onOpenPlaces, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.places_title)) }
        val context = androidx.compose.ui.platform.LocalContext.current
        com.deenhustle.app.give.GiveCard(viewModel.giveLink) { com.deenhustle.app.give.GiveIntents.open(context, viewModel.giveLink) }
        OutlinedButton(onClick = onOpenPlus, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.plus_title)) }
        OutlinedButton(onClick = onOpenRamadan, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.ramadan_title)) }
        OutlinedButton(onClick = onOpenHealth, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.health_title)) }
        OutlinedButton(onClick = onOpenOemGuide, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.home_oem)) }
        Text(stringResource(R.string.more_about), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        // Singapore Open Data Licence v1.0 attribution + non-affiliation (release requirement).
        Text(stringResource(R.string.more_attribution), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(R.string.more_not_affiliated), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(R.string.more_licences), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(R.string.more_publisher), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(R.string.more_version, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** App language (FR-13): Android 13+ per-app language; older Android uses the phone's language. */
@Composable
private fun LanguageSection() {
    val context = androidx.compose.ui.platform.LocalContext.current
    Text(stringResource(R.string.language_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
    if (!AppLanguage.isSupported()) {
        Text(stringResource(R.string.language_old_android), style = MaterialTheme.typography.bodyMedium)
        OutlinedButton(onClick = {
            context.startActivity(android.content.Intent(android.provider.Settings.ACTION_LOCALE_SETTINGS).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        }) { Text(stringResource(R.string.language_open_settings)) }
        return
    }
    val current = androidx.compose.runtime.remember { AppLanguage.current(context) }
    Column(Modifier.selectableGroup()) {
        AppLanguage.supported.forEach { tag ->
            val selected = current == tag || (tag == AppLanguage.SYSTEM && current !in AppLanguage.supported)
            Row(
                Modifier.fillMaxWidth().selectable(selected = selected, role = Role.RadioButton, onClick = { AppLanguage.set(context, tag) }).padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = selected, onClick = null)
                Text(
                    stringResource(when (tag) { "en" -> R.string.language_en; "ms" -> R.string.language_ms; else -> R.string.language_system }),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(start = 12.dp),
                )
            }
        }
    }
}
