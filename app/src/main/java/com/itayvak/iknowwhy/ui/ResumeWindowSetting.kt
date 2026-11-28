package com.itayvak.iknowwhy.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.itayvak.iknowwhy.R

/** Choices for how long a session can be continued after leaving its app; 0 turns it off. */
private val ResumeWindowChoices = listOf(0, 1, 3, 5, 10, 15)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ResumeWindowSetting(minutes: Int, onMinutesChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(stringResource(R.string.settings_resume_label), style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(2.dp))
        Text(
            stringResource(R.string.settings_resume_help),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ResumeWindowChoices.forEach { choice ->
                FilterChip(
                    selected = minutes == choice,
                    onClick = { onMinutesChange(choice) },
                    label = {
                        Text(
                            if (choice == 0) stringResource(R.string.settings_resume_off)
                            else stringResource(R.string.duration_minutes, choice)
                        )
                    }
                )
            }
        }
    }
}
