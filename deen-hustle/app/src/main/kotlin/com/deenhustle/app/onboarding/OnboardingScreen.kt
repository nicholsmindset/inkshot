package com.deenhustle.app.onboarding

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.deenhustle.app.R
import com.deenhustle.app.alarms.AlarmHealth
import com.deenhustle.app.alarms.HealthItem
import com.deenhustle.app.core.PrayerLocation
import com.deenhustle.app.health.Fix
import com.deenhustle.app.health.HealthFixes
import com.deenhustle.app.health.HealthViewModel
import com.deenhustle.app.ui.StatusRow

private const val PAGES = 4

/** Four screens, no account, well under a minute (FR-07/FR-14 onboarding). */
@Composable
fun OnboardingScreen(
    onboarding: OnboardingViewModel,
    health: HealthViewModel,
    onOpenOemGuide: () -> Unit,
    onFinished: () -> Unit,
) {
    val context = LocalContext.current
    var page by rememberSaveable { mutableIntStateOf(0) }
    val healthState by health.health.collectAsState()
    val location by onboarding.location.collectAsState()
    val locate by onboarding.locate.collectAsState()
    var notificationAsked by rememberSaveable { mutableStateOf(false) }

    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notificationAsked = true
        health.refresh()
    }
    val locationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) onboarding.useOneTimeFix { OneTimeLocation.get(context) } else onboarding.locationDenied()
    }
    val runFix: (HealthItem) -> Unit = { item ->
        healthState?.let { h ->
            when (val fix = HealthFixes.fixFor(context, h[item], notificationAsked)) {
                is Fix.RequestPermission -> notificationLauncher.launch(fix.permission)
                is Fix.OpenSettings -> HealthFixes.launch(context, fix.intent)
                Fix.OemGuide -> onOpenOemGuide()
                null -> Unit
            }
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp)) {
        val stepText = stringResource(R.string.onb_step, page + 1, PAGES)
        LinearProgressIndicator(
            progress = { (page + 1) / PAGES.toFloat() },
            modifier = Modifier.fillMaxWidth().semantics { stateDescription = stepText },
        )
        Text(stepText, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))

        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (page) {
                0 -> LocationPage(
                    location = location,
                    locate = locate,
                    onSingapore = onboarding::useSingapore,
                    onUseGps = { locationLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION) },
                )
                1 -> PermissionPage(
                    title = stringResource(R.string.onb_notif_title),
                    body = stringResource(R.string.onb_notif_body),
                    health = healthState,
                    items = listOf(HealthItem.NOTIFICATIONS),
                    onFix = runFix,
                )
                2 -> {
                    PermissionPage(
                        title = stringResource(R.string.onb_alarm_title),
                        body = stringResource(R.string.onb_alarm_body),
                        health = healthState,
                        items = listOf(HealthItem.EXACT_ALARMS, HealthItem.FULL_SCREEN, HealthItem.BATTERY_OPTIMIZATION),
                        onFix = runFix,
                    )
                    OutlinedButton(onClick = onOpenOemGuide, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.onb_oem_link))
                    }
                }
                else -> DonePage(healthState)
            }
        }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (page > 0) TextButton(onClick = { page-- }) { Text(stringResource(R.string.onb_back)) }
            Column(Modifier.weight(1f)) {}
            if (page < PAGES - 1) {
                if (page > 0) TextButton(onClick = { page++ }) { Text(stringResource(R.string.onb_skip)) }
                Button(onClick = { page++ }) { Text(stringResource(R.string.onb_next)) }
            } else {
                Button(onClick = {
                    onboarding.finish()
                    onFinished()
                }) { Text(stringResource(R.string.onb_start)) }
            }
        }
    }
}

@Composable
private fun LocationPage(location: PrayerLocation, locate: LocateState, onSingapore: () -> Unit, onUseGps: () -> Unit) {
    Text(stringResource(R.string.onb_loc_title), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
    Text(stringResource(R.string.onb_loc_body), style = MaterialTheme.typography.bodyLarge)
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Choice(stringResource(R.string.onb_loc_sg), null, selected = location is PrayerLocation.Singapore, onClick = onSingapore)
        Choice(stringResource(R.string.onb_loc_gps), stringResource(R.string.onb_loc_gps_note), selected = location is PrayerLocation.Elsewhere, onClick = onUseGps)
    }
    when (locate) {
        LocateState.LOCATING -> Text(stringResource(R.string.onb_loc_locating))
        LocateState.FAILED -> Text(stringResource(R.string.onb_loc_failed), color = MaterialTheme.colorScheme.error)
        LocateState.IDLE -> Text(
            stringResource(if (location is PrayerLocation.Singapore) R.string.onb_loc_result_sg else R.string.onb_loc_result_elsewhere),
            style = MaterialTheme.typography.titleSmall,
        )
    }
}

@Composable
private fun Choice(title: String, note: String?, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectable(selected = selected, onClick = onClick, role = Role.RadioButton).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(Modifier.padding(start = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (note != null) Text(note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PermissionPage(title: String, body: String, health: AlarmHealth?, items: List<HealthItem>, onFix: (HealthItem) -> Unit) {
    Text(title, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
    Text(body, style = MaterialTheme.typography.bodyLarge)
    health ?: return
    items.forEach { item ->
        val row = health[item]
        StatusRow(
            title = stringResource(
                when (item) {
                    HealthItem.NOTIFICATIONS -> R.string.health_item_notifications
                    HealthItem.EXACT_ALARMS -> R.string.health_item_exact
                    HealthItem.FULL_SCREEN -> R.string.health_item_fullscreen
                    else -> R.string.health_item_battery
                },
            ),
            status = row.status,
            detail = null,
            onFix = if (row.status == com.deenhustle.app.alarms.HealthStatus.NEEDS_FIX) ({ onFix(item) }) else null,
            fixLabel = stringResource(R.string.action_allow),
        )
    }
}

@Composable
private fun DonePage(health: AlarmHealth?) {
    Text(stringResource(R.string.onb_done_title), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
    Text(
        stringResource(if (health?.needsAttention == false) R.string.onb_done_ok else R.string.onb_done_warn),
        style = MaterialTheme.typography.bodyLarge,
    )
}
