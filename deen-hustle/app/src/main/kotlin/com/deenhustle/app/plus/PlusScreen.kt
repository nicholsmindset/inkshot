package com.deenhustle.app.plus

import android.content.Intent
import androidx.core.net.toUri
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.deenhustle.app.R
import com.deenhustle.app.core.plus.PlusFeature
import com.deenhustle.app.core.plus.PlusKind
import com.deenhustle.app.core.plus.PlusOption
import com.deenhustle.app.core.plus.PlusProducts

@Composable
fun PlusScreen(viewModel: PlusViewModel) {
    val state by viewModel.state.collectAsState()
    val activity = LocalActivity.current
    val context = LocalContext.current
    val res = androidx.compose.ui.platform.LocalResources.current
    PlusContent(
        state,
        onBuy = { option -> activity?.let { viewModel.buy(it, option) } },
        onRestore = viewModel::restore,
        onShare = {
            com.deenhustle.app.give.GiveIntents.shareApp(
                context, com.deenhustle.app.give.GiveIntents.shareMessage(res.getString(R.string.forward_message), context.packageName),
            )
        },
        onManage = {
            // Play's own subscription page; the app itself makes no network call.
            val uri = "https://play.google.com/store/account/subscriptions?sku=${PlusProducts.SUBSCRIPTION}&package=${context.packageName}".toUri()
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        },
    )
}

@Composable
fun PlusContent(
    state: PlusUi,
    onBuy: (PlusOption) -> Unit = {},
    onRestore: () -> Unit = {},
    onManage: () -> Unit = {},
    onShare: () -> Unit = {},
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.plus_title), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
        Text(stringResource(R.string.plus_free_promise), style = MaterialTheme.typography.bodyLarge)
        if (state.testUnlock) Text(stringResource(R.string.plus_test_unlock), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)

        if (state.active) {
            Card(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.plus_active), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                    Text(
                        stringResource(if (state.kind == PlusKind.LIFETIME) R.string.plus_active_lifetime else R.string.plus_active_subscription),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }

        if (state.active) com.deenhustle.app.give.PayItForwardCard(onShare)

        Text(stringResource(R.string.plus_includes), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        PlusFeature.entries.forEach { f ->
            Column {
                Text(stringResource(featureTitle(f)), style = MaterialTheme.typography.bodyLarge)
                if (!f.available) Text(stringResource(R.string.plus_coming_soon), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(stringResource(R.string.plus_early_supporters), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

        if (!state.active) {
            when {
                state.loading -> Text(stringResource(R.string.plus_loading), style = MaterialTheme.typography.bodyMedium)
                state.offers.isEmpty() -> Text(stringResource(R.string.plus_unavailable), style = MaterialTheme.typography.bodyMedium)
                else -> state.offers.forEach { offer ->
                    Button(onClick = { onBuy(offer.option) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(stringResource(optionLabel(offer.option), offer.formattedPrice))
                    }
                }
            }
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onRestore) { Text(stringResource(R.string.plus_restore)) }
            if (state.kind == PlusKind.SUBSCRIPTION) OutlinedButton(onClick = onManage) { Text(stringResource(R.string.plus_manage)) }
        }
        state.message?.let { m ->
            Text(
                stringResource(when (m) {
                    PlusMessage.RESTORED -> R.string.plus_msg_restored
                    PlusMessage.NOTHING_TO_RESTORE -> R.string.plus_msg_nothing
                    PlusMessage.PLAY_UNAVAILABLE -> R.string.plus_unavailable
                    PlusMessage.LAUNCH_FAILED -> R.string.plus_msg_launch_failed
                }),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        Text(stringResource(R.string.plus_small_print), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Shown in place of a Plus feature for non-members. The only paywall in the app. */
@Composable
fun PlusLockedCard(feature: PlusFeature, onOpenPlus: () -> Unit) {
    Card(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(featureTitle(feature)), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            Text(stringResource(R.string.plus_locked_body), style = MaterialTheme.typography.bodyMedium)
            Button(onClick = onOpenPlus) { Text(stringResource(R.string.plus_see)) }
        }
    }
}

/** At most 3 a year (see SupporterPrompts). Gentle, and never blocks anything. */
@Composable
fun SupporterCard(onOpenPlus: () -> Unit, onDismiss: () -> Unit, onOptOut: () -> Unit) {
    Card(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.supporter_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            Text(stringResource(R.string.supporter_body), style = MaterialTheme.typography.bodyMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onOpenPlus) { Text(stringResource(R.string.plus_see)) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.supporter_not_now)) }
                TextButton(onClick = onOptOut) { Text(stringResource(R.string.supporter_dont_ask)) }
            }
        }
    }
}

fun featureTitle(f: PlusFeature): Int = when (f) {
    PlusFeature.CALENDAR_GUARD -> R.string.plus_feature_calendar
    PlusFeature.HUSTLE_BLOCKS -> R.string.plus_feature_hustle
    PlusFeature.WEAR_OS -> R.string.plus_feature_wear
}

private fun optionLabel(o: PlusOption): Int = when (o) {
    PlusOption.MONTHLY -> R.string.plus_buy_monthly
    PlusOption.YEARLY -> R.string.plus_buy_yearly
    PlusOption.LIFETIME -> R.string.plus_buy_lifetime
}
