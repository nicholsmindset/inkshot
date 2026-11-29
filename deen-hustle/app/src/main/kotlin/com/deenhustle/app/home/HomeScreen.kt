package com.deenhustle.app.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.deenhustle.app.R
import com.deenhustle.app.ui.HealthBanner

/** Placeholder home until the Today screen and bottom navigation (Prompt 5). */
@Composable
fun HomeScreen(needsAttention: Boolean, onOpenHealth: () -> Unit, onOpenOemGuide: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            stringResource(R.string.app_name),
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.semantics { heading() },
        )
        if (needsAttention) HealthBanner(onClick = onOpenHealth)
        Text(stringResource(R.string.home_placeholder), style = MaterialTheme.typography.bodyLarge)
        OutlinedButton(onClick = onOpenHealth, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.health_title)) }
        OutlinedButton(onClick = onOpenOemGuide, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.home_oem)) }
    }
}
