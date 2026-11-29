package com.deenhustle.app.places

import android.Manifest
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.deenhustle.app.R
import com.deenhustle.app.core.places.Facility
import com.deenhustle.app.core.places.Place
import com.deenhustle.app.core.places.PlaceHit
import com.deenhustle.app.core.places.PlaceKind
import java.util.Locale

/** What the user typed into "Suggest a place". Sent by the user themselves (email or share sheet). */
data class Suggestion(val name: String, val kind: PlaceKind, val address: String, val directions: String)

@Composable
fun PlacesScreen(viewModel: PlacesViewModel) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val res = androidx.compose.ui.platform.LocalResources.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.locate()
    }
    PlacesContent(
        state,
        onQuery = viewModel::setQuery,
        onToggleKind = viewModel::toggleKind,
        onLocate = { permission.launch(Manifest.permission.ACCESS_COARSE_LOCATION) },
        onDirections = { openDirections(context, it) },
        onReport = { place -> send(context, state.submitEmail, res.getString(R.string.places_report_subject, place.name), reportText(res, place)) },
        onSuggest = { s -> send(context, state.submitEmail, res.getString(R.string.places_suggest_subject), suggestionText(res, s)) },
    )
}

@Composable
fun PlacesContent(
    state: PlacesUi,
    onQuery: (String) -> Unit = {},
    onToggleKind: (PlaceKind) -> Unit = {},
    onLocate: () -> Unit = {},
    onDirections: (Place) -> Unit = {},
    onReport: (Place) -> Unit = {},
    onSuggest: (Suggestion) -> Unit = {},
) {
    var suggesting by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.places_title), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
        OutlinedTextField(
            value = state.query,
            onValueChange = onQuery,
            label = { Text(stringResource(R.string.places_search)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = PlaceKind.MOSQUE in state.kinds, onClick = { onToggleKind(PlaceKind.MOSQUE) }, label = { Text(stringResource(R.string.places_kind_mosque)) })
            FilterChip(selected = PlaceKind.MUSOLLAH in state.kinds, onClick = { onToggleKind(PlaceKind.MUSOLLAH) }, label = { Text(stringResource(R.string.places_kind_musollah)) })
        }
        OutlinedButton(onClick = onLocate, enabled = state.locate != LocateState.LOCATING) {
            Text(stringResource(when {
                state.locate == LocateState.LOCATING -> R.string.places_locating
                state.from != null -> R.string.places_locate_again
                else -> R.string.places_locate
            }))
        }
        when {
            state.locate == LocateState.FAILED -> Text(stringResource(R.string.places_locate_failed), style = MaterialTheme.typography.bodyMedium)
            state.from == null && state.total > 0 -> Text(stringResource(R.string.places_sorted_by_name), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        when {
            state.total == 0 -> Text(stringResource(R.string.places_empty), style = MaterialTheme.typography.bodyLarge)
            state.hits.isEmpty() -> Text(stringResource(R.string.places_no_match), style = MaterialTheme.typography.bodyLarge)
            else -> state.hits.forEach { PlaceCard(it, onDirections, onReport) }
        }

        OutlinedButton(onClick = { suggesting = true }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.places_suggest)) }
        Text(stringResource(R.string.places_privacy), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (suggesting) SuggestDialog(onDismiss = { suggesting = false }, onSend = { suggesting = false; onSuggest(it) })
}

@Composable
private fun PlaceCard(hit: PlaceHit, onDirections: (Place) -> Unit, onReport: (Place) -> Unit) {
    val p = hit.place
    Card(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Column(Modifier.semantics(mergeDescendants = true) {}) {
                Text(p.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                val kind = stringResource(if (p.kind == PlaceKind.MOSQUE) R.string.places_kind_mosque_one else R.string.places_kind_musollah_one)
                Text(hit.distanceKm?.let { stringResource(R.string.places_kind_distance, kind, km(it)) } ?: kind, style = MaterialTheme.typography.labelLarge)
                Text(p.address, style = MaterialTheme.typography.bodyMedium)
                if (p.directions.isNotBlank()) Text(p.directions, style = MaterialTheme.typography.bodyMedium)
                if (p.access.isNotBlank()) Text(p.access, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (p.facilities.isNotEmpty()) {
                    val labels = p.facilities.sorted().map { facilityLabel(it) }
                    Text(labels.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                }
                Text(stringResource(R.string.places_verified, p.source, p.verifiedOn), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onDirections(p) }) { Text(stringResource(R.string.places_directions)) }
                TextButton(onClick = { onReport(p) }) { Text(stringResource(R.string.places_report)) }
            }
        }
    }
}

@Composable
private fun facilityLabel(f: Facility) = stringResource(when (f) {
    Facility.WUDU -> R.string.places_facility_wudu
    Facility.WOMEN -> R.string.places_facility_women
    Facility.WHEELCHAIR -> R.string.places_facility_wheelchair
})

@Composable
private fun SuggestDialog(onDismiss: () -> Unit, onSend: (Suggestion) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var address by rememberSaveable { mutableStateOf("") }
    var directions by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf(PlaceKind.MUSOLLAH) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.places_suggest)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.places_suggest_body), style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.places_field_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Column(Modifier.selectableGroup()) {
                    PlaceKind.entries.forEach { k ->
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected = kind == k, role = Role.RadioButton, onClick = { kind = k }),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = kind == k, onClick = null)
                            Text(stringResource(if (k == PlaceKind.MOSQUE) R.string.places_kind_mosque_one else R.string.places_kind_musollah_one), modifier = Modifier.padding(start = 12.dp))
                        }
                    }
                }
                OutlinedTextField(address, { address = it }, label = { Text(stringResource(R.string.places_field_address)) }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(directions, { directions = it }, label = { Text(stringResource(R.string.places_field_directions)) }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onClick = { onSend(Suggestion(name.trim(), kind, address.trim(), directions.trim())) }, enabled = name.isNotBlank() && address.isNotBlank()) {
                Text(stringResource(R.string.places_send))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ramadan_cancel)) } },
    )
}

private fun km(d: Double): String = if (d < 1) "${(d * 1000).toInt() / 10 * 10} m" else String.format(Locale.ROOT, "%.1f km", d)

/** Hands off to the user's maps app; Deen Hustle itself has no map and no internet. */
private fun openDirections(context: Context, p: Place) {
    val uri = "geo:${p.lat},${p.lon}?q=${p.lat},${p.lon}(${android.net.Uri.encode(p.name)})".toUri()
    runCatching { context.startActivity(Intent.createChooser(Intent(Intent.ACTION_VIEW, uri), context.getString(R.string.places_directions)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/** The user sends it themselves: email if the owner set an address, else any app via the share sheet. */
private fun send(context: Context, email: String, subject: String, body: String) {
    val intent = if (email.isNotBlank()) {
        Intent(Intent.ACTION_SENDTO, "mailto:".toUri()).putExtra(Intent.EXTRA_EMAIL, arrayOf(email))
    } else {
        Intent(Intent.ACTION_SEND).setType("text/plain")
    }.putExtra(Intent.EXTRA_SUBJECT, subject).putExtra(Intent.EXTRA_TEXT, body)
    runCatching { context.startActivity(Intent.createChooser(intent, subject).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

private fun suggestionText(context: android.content.res.Resources, s: Suggestion) = buildString {
    appendLine(context.getString(R.string.places_field_name) + ": " + s.name)
    appendLine(context.getString(if (s.kind == PlaceKind.MOSQUE) R.string.places_kind_mosque_one else R.string.places_kind_musollah_one))
    appendLine(context.getString(R.string.places_field_address) + ": " + s.address)
    if (s.directions.isNotBlank()) appendLine(context.getString(R.string.places_field_directions) + ": " + s.directions)
}

private fun reportText(context: android.content.res.Resources, p: Place) = context.getString(R.string.places_report_body, p.name, p.id)

