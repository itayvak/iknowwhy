package com.itayvak.iknowwhy.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.itayvak.iknowwhy.R

/** A recently ended session of the app being gated, offered for continuing. */
data class ResumeOffer(
    val elapsedMillis: Long,
    /** Null for a quick open, which had no plan. */
    val plannedMillis: Long?,
    val endedAgoMillis: Long
)

@Composable
fun ResumeCard(offer: ResumeOffer, onContinue: () -> Unit, modifier: Modifier = Modifier) {
    val resources = LocalContext.current.resources
    val used = formatDuration(offer.elapsedMillis)
    val agoMinutes = (offer.endedAgoMillis / 60_000).toInt()
    val ago = if (agoMinutes == 0) {
        stringResource(R.string.gate_resume_just_now)
    } else {
        resources.getQuantityString(R.plurals.gate_resume_minutes_ago, agoMinutes, agoMinutes)
    }
    val planned = offer.plannedMillis
    val over = planned != null && offer.elapsedMillis > planned
    val body = when {
        planned == null -> stringResource(R.string.gate_resume_body_quick, used)
        over -> stringResource(R.string.gate_resume_body_over, used, formatDuration(planned))
        else -> stringResource(R.string.gate_resume_body_planned, used, formatDuration(planned))
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                stringResource(R.string.gate_resume_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Spacer(Modifier.height(4.dp))
            Text(
                body,
                style = MaterialTheme.typography.bodyMedium,
                color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                stringResource(R.string.gate_resume_left, ago),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Spacer(Modifier.height(12.dp))
            Button(onClick = onContinue, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.gate_resume_button))
            }
        }
    }
}
