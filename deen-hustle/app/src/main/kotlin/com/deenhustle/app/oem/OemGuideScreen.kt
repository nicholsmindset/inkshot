package com.deenhustle.app.oem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.deenhustle.app.R
import com.deenhustle.app.core.device.Oem
import com.deenhustle.app.core.device.OemGuide
import com.deenhustle.app.health.HealthFixes

@Composable
fun oemDisplayName(oem: Oem): String = stringResource(
    when (oem) {
        Oem.SAMSUNG -> R.string.oem_samsung
        Oem.XIAOMI -> R.string.oem_xiaomi
        Oem.OPPO -> R.string.oem_oppo
        Oem.VIVO -> R.string.oem_vivo
        Oem.HUAWEI -> R.string.oem_huawei
        Oem.OTHER -> R.string.oem_other
    },
)

/** Step-by-step cards for this phone's battery manager (FR-14). Card text: content/oem_guides.json. */
@Composable
fun OemGuideScreen(guide: OemGuide, reviewedOn: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val malay = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language == "ms"
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(guide.title(malay), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
        Text(stringResource(R.string.oem_applies, guide.appliesTo(malay)), style = MaterialTheme.typography.bodyMedium)
        guide.steps.forEachIndexed { i, step ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.oem_step, i + 1, guide.steps.size), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(step.title(malay), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                    Text(step.body(malay), style = MaterialTheme.typography.bodyLarge)
                    step.settingName?.let {
                        Text(stringResource(R.string.oem_setting, it), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                    }
                    val intent = HealthFixes.forGuideTarget(context, step.target, step.component)
                    if (intent != null) {
                        val label = stringResource(R.string.oem_open)
                        OutlinedButton(
                            onClick = { HealthFixes.launch(context, intent) },
                            modifier = Modifier.semantics { contentDescription = "$label: ${step.title(malay)}" },
                        ) { Text(label) }
                    }
                }
            }
        }
        Text(stringResource(R.string.oem_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(R.string.oem_reviewed, reviewedOn), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
