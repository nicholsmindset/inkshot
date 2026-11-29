package com.deenhustle.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.deenhustle.app.R
import com.deenhustle.app.alarms.HealthStatus

@Composable
fun statusColor(status: HealthStatus): Color = when (status) {
    HealthStatus.OK -> MaterialTheme.colorScheme.primary
    HealthStatus.NEEDS_FIX -> MaterialTheme.colorScheme.error
    HealthStatus.OPTIONAL, HealthStatus.INFO -> MaterialTheme.colorScheme.outline
}

@Composable
fun statusLabel(status: HealthStatus): String = stringResource(
    when (status) {
        HealthStatus.OK -> R.string.status_ok
        HealthStatus.NEEDS_FIX -> R.string.status_needs_fix
        HealthStatus.OPTIONAL -> R.string.status_optional
        HealthStatus.INFO -> R.string.status_info
    },
)

/**
 * A green/red row. Status is conveyed by text as well as colour (CLAUDE.md #5), and the row reads
 * as one sentence to TalkBack: "<title>, <status>. <detail>".
 */
@Composable
fun StatusRow(
    title: String,
    status: HealthStatus,
    detail: String?,
    modifier: Modifier = Modifier,
    onFix: (() -> Unit)? = null,
    fixLabel: String = stringResource(R.string.action_fix),
) {
    val label = statusLabel(status)
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(12.dp).background(statusColor(status), CircleShape))
        Column(
            modifier = Modifier.weight(1f).semantics(mergeDescendants = true) {
                contentDescription = listOfNotNull("$title, $label", detail).joinToString(". ")
            },
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(label, style = MaterialTheme.typography.labelLarge, color = statusColor(status))
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (onFix != null) {
            OutlinedButton(
                onClick = onFix,
                modifier = Modifier.semantics { contentDescription = "$fixLabel: $title" },
            ) { Text(fixLabel) }
        }
    }
}

/** Shown on Home/Today when any required row is red (FR-07). */
@Composable
fun HealthBanner(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.banner_action), onClick = onClick),
    ) {
        Text(stringResource(R.string.banner_attention), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(16.dp))
    }
}
