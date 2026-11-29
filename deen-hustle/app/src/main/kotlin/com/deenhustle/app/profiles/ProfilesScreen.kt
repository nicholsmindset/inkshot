package com.deenhustle.app.profiles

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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.deenhustle.app.R
import com.deenhustle.app.core.profiles.ProfileSettings
import com.deenhustle.app.core.profiles.SoundProfile
import com.deenhustle.app.core.profiles.WorkSchedule
import kotlinx.datetime.DayOfWeek
import java.time.format.TextStyle

@Composable
fun ProfilesScreen(viewModel: ProfilesViewModel) {
    val settings by viewModel.settings.collectAsState()
    val wifi by viewModel.wifi.collectAsState()
    LaunchedEffect(Unit) { viewModel.refresh() }
    val locationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { viewModel.refresh() }
    ProfilesContent(
        settings = settings,
        wifi = wifi,
        onEnabled = viewModel::setEnabled,
        onRequestPermission = { locationLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)) },
        onTag = viewModel::tag,
        onForget = viewModel::forget,
        onSchedule = viewModel::updateSchedule,
    )
}

/** Stateless Sound profiles screen (FR-09). */
@Composable
fun ProfilesContent(
    settings: ProfileSettings,
    wifi: WifiStatus,
    onEnabled: (Boolean) -> Unit,
    onRequestPermission: () -> Unit,
    onTag: (SoundProfile) -> Unit,
    onForget: () -> Unit,
    onSchedule: ((WorkSchedule) -> WorkSchedule) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.profiles_title), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
        Text(stringResource(R.string.profiles_body), style = MaterialTheme.typography.bodyLarge)
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(settings.enabled, role = Role.Switch, onValueChange = onEnabled), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.profiles_enable), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Switch(checked = settings.enabled, onCheckedChange = null)
        }
        if (!settings.enabled) return@Column
        HorizontalDivider()

        Text(stringResource(R.string.profiles_wifi_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        Text(
            stringResource(
                when (wifi) {
                    WifiStatus.NEEDS_PERMISSION -> R.string.wifi_needs_permission
                    WifiStatus.NOT_ON_WIFI -> R.string.wifi_not_connected
                    WifiStatus.NAME_HIDDEN -> R.string.wifi_name_hidden
                    WifiStatus.HOME -> R.string.wifi_home
                    WifiStatus.WORK -> R.string.wifi_work
                    WifiStatus.UNTAGGED -> R.string.wifi_untagged
                },
            ),
            style = MaterialTheme.typography.bodyLarge,
        )
        when (wifi) {
            WifiStatus.NEEDS_PERMISSION -> {
                Text(stringResource(R.string.profiles_permission_why), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(onClick = onRequestPermission, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.profiles_allow_location)) }
            }
            WifiStatus.HOME, WifiStatus.WORK, WifiStatus.UNTAGGED -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onTag(SoundProfile.HOME) }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.profiles_tag_home)) }
                OutlinedButton(onClick = { onTag(SoundProfile.WORK) }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.profiles_tag_work)) }
            }
            else -> Unit
        }
        Text(stringResource(R.string.profiles_effect), style = MaterialTheme.typography.bodyMedium)
        Text(stringResource(R.string.profiles_privacy), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(R.string.profiles_limit), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (settings.homeHashes.isNotEmpty() || settings.workHashes.isNotEmpty()) {
            TextButton(onClick = onForget) { Text(stringResource(R.string.profiles_forget, settings.homeHashes.size + settings.workHashes.size)) }
        }
        HorizontalDivider()

        val schedule = settings.schedule
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(schedule.enabled, role = Role.Switch) { on -> onSchedule { it.copy(enabled = on) } }, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.schedule_title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.schedule_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = schedule.enabled, onCheckedChange = null)
        }
        if (schedule.enabled) {
            val locale = LocalConfiguration.current.locales[0]
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DayOfWeek.entries.forEach { day ->
                    val name = java.time.DayOfWeek.valueOf(day.name).getDisplayName(TextStyle.SHORT, locale)
                    FilterChip(
                        selected = day in schedule.days,
                        onClick = { onSchedule { s -> s.copy(days = if (day in s.days) s.days - day else s.days + day) } },
                        label = { Text(name) },
                    )
                }
            }
            HourStepper(stringResource(R.string.schedule_start), schedule.startMinute / 60, onChange = { h -> onSchedule { s -> if (h * 60 < s.endMinute) s.copy(startMinute = h * 60) else s } })
            HourStepper(stringResource(R.string.schedule_end), schedule.endMinute / 60, onChange = { h -> onSchedule { s -> if (h * 60 > s.startMinute && h <= 24) s.copy(endMinute = h * 60) else s } })
        }
    }
}

@Composable
private fun HourStepper(label: String, hour: Int, onChange: (Int) -> Unit) {
    val value = "%02d:00".format(hour)
    val earlier = stringResource(R.string.schedule_earlier, label)
    val later = stringResource(R.string.schedule_later, label)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("$label: $value", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        OutlinedButton(onClick = { onChange(hour - 1) }, enabled = hour > 0, modifier = Modifier.semantics { contentDescription = earlier }) { Text("−") }
        OutlinedButton(onClick = { onChange(hour + 1) }, enabled = hour < 24, modifier = Modifier.semantics { contentDescription = later }) { Text("+") }
    }
}
