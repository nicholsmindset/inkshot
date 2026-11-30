package com.deenhustle.app.give

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.deenhustle.app.R
import com.deenhustle.app.core.give.GiveLink
import com.deenhustle.app.core.give.PayItForward

/** The partner's giving page, opened in the browser (v2 Prompt 15). Hidden while the link is empty. */
@Composable
fun GiveCard(link: GiveLink, onOpen: () -> Unit) {
    if (!link.enabled) return
    Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.give_title, link.name), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            Text(link.description, style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = onOpen) { Text(stringResource(R.string.give_open, link.name)) }
            Text(stringResource(R.string.give_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** "Pay it forward" for Plus members: share the app with someone. Free for them; nothing personal is sent. */
@Composable
fun PayItForwardCard(onShare: () -> Unit) {
    Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.forward_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            Text(stringResource(R.string.forward_body), style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = onShare) { Text(stringResource(R.string.forward_share)) }
        }
    }
}

object GiveIntents {
    /** Hands off to the browser; Deen Hustle itself has no internet. */
    fun open(context: Context, link: GiveLink) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, link.url.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    fun shareApp(context: Context, message: String) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, message)
        runCatching { context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    fun shareMessage(template: String, packageName: String) = template.format(PayItForward.playStoreUrl(packageName))
}
