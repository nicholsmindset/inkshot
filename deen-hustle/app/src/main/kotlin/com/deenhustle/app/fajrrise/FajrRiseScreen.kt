package com.deenhustle.app.fajrrise

import android.Manifest
import android.graphics.Bitmap
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.deenhustle.app.R
import com.deenhustle.app.core.fajrrise.DismissMission
import com.deenhustle.app.core.fajrrise.FajrRiseQr
import com.deenhustle.app.core.fajrrise.FajrRiseSettings
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlin.math.roundToInt

@Composable
fun FajrRiseScreen(viewModel: FajrRiseViewModel) {
    val settings by viewModel.settings.collectAsState()
    val testAt by viewModel.testAt.collectAsState()
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.setMission(DismissMission.QR)
    }
    val stepsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.setMission(DismissMission.STEPS)
    }
    FajrRiseContent(
        settings = settings,
        testScheduled = testAt != null,
        onUpdate = viewModel::update,
        onMission = { m ->
            when {
                m == DismissMission.QR -> cameraLauncher.launch(Manifest.permission.CAMERA)
                m == DismissMission.STEPS && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> stepsLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                else -> viewModel.setMission(m)
            }
        },
        onTest = viewModel::test,
    )
}

/** Stateless Fajr Rise settings (FR-08). */
@Composable
fun FajrRiseContent(
    settings: FajrRiseSettings,
    testScheduled: Boolean,
    onUpdate: ((FajrRiseSettings) -> FajrRiseSettings) -> Unit,
    onMission: (DismissMission) -> Unit,
    onTest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.rise_screen_title), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
        Text(stringResource(R.string.rise_screen_body), style = MaterialTheme.typography.bodyLarge)
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(settings.enabled, role = Role.Switch) { on -> onUpdate { it.copy(enabled = on) } },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.rise_enable), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Switch(checked = settings.enabled, onCheckedChange = null)
        }
        HorizontalDivider()

        val offsetText = when {
            settings.offsetMinutes < 0 -> stringResource(R.string.rise_offset_before, -settings.offsetMinutes)
            settings.offsetMinutes > 0 -> stringResource(R.string.rise_offset_after, settings.offsetMinutes)
            else -> stringResource(R.string.rise_offset_at)
        }
        Text(stringResource(R.string.rise_offset_title), style = MaterialTheme.typography.titleMedium)
        Text(offsetText, style = MaterialTheme.typography.bodyLarge)
        Slider(
            value = settings.offsetMinutes.toFloat(),
            onValueChange = { v -> onUpdate { it.copy(offsetMinutes = v.roundToInt()) } },
            valueRange = FajrRiseSettings.OFFSET_RANGE.first.toFloat()..FajrRiseSettings.OFFSET_RANGE.last.toFloat(),
            steps = FajrRiseSettings.OFFSET_RANGE.last - FajrRiseSettings.OFFSET_RANGE.first - 1,
            modifier = Modifier.semantics { stateDescription = offsetText },
        )

        Text(stringResource(R.string.rise_snooze_title), style = MaterialTheme.typography.titleMedium)
        Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FajrRiseSettings.SNOOZE_RANGE.forEach { n ->
                FilterChip(
                    selected = settings.snoozeLimit == n,
                    onClick = { onUpdate { it.copy(snoozeLimit = n) } },
                    label = { Text(if (n == 0) stringResource(R.string.rise_snooze_none) else n.toString()) },
                )
            }
        }

        Text(stringResource(R.string.rise_mission_title), style = MaterialTheme.typography.titleMedium)
        FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DismissMission.entries.forEach { m ->
                FilterChip(
                    selected = settings.mission == m,
                    onClick = { onMission(m) },
                    label = {
                        Text(stringResource(when (m) { DismissMission.NONE -> R.string.rise_mission_none; DismissMission.STEPS -> R.string.rise_mission_steps; DismissMission.QR -> R.string.rise_mission_qr }))
                    },
                )
            }
        }
        when (settings.mission) {
            DismissMission.STEPS -> {
                Text(stringResource(R.string.rise_steps_body), style = MaterialTheme.typography.bodyMedium)
                Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(20, 30, 50, 100).forEach { n ->
                        FilterChip(selected = settings.steps == n, onClick = { onUpdate { it.copy(steps = n) } }, label = { Text(n.toString()) })
                    }
                }
            }
            DismissMission.QR -> settings.qrToken?.let { QrCard(it) }
            DismissMission.NONE -> Unit
        }
        Text(stringResource(R.string.rise_mission_fallback), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = onTest, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.rise_test)) }
        if (testScheduled) Text(stringResource(R.string.rise_test_scheduled), style = MaterialTheme.typography.bodyMedium)
    }
}

/** The printable QR, generated on this phone (ZXing). */
@Composable
private fun QrCard(token: String) {
    val bitmap = remember(token) { qrBitmap(FajrRiseQr.payload(token), 512) }
    val description = stringResource(R.string.rise_qr_cd)
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.rise_qr_body), style = MaterialTheme.typography.bodyMedium)
        Image(
            bitmap.asImageBitmap(),
            contentDescription = description,
            modifier = Modifier.size(220.dp).background(Color.White).padding(8.dp),
        )
        Text(stringResource(R.string.rise_qr_print), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun qrBitmap(text: String, size: Int): Bitmap {
    val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size)
    val pixels = IntArray(size * size) { i -> if (matrix.get(i % size, i / size)) android.graphics.Color.BLACK else android.graphics.Color.WHITE }
    return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
}
