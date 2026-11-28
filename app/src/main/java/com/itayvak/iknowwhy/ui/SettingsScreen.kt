package com.itayvak.iknowwhy.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.Switch
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.itayvak.iknowwhy.R
import com.itayvak.iknowwhy.data.AppRepository
import kotlinx.coroutines.flow.StateFlow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    gateTitle: StateFlow<String>,
    onGateTitleChange: (String) -> Unit,
    resumeWindowMinutes: StateFlow<Int>,
    onResumeWindowMinutesChange: (Int) -> Unit,
    overPlanAlert: StateFlow<Boolean>,
    onOverPlanAlertChange: (Boolean) -> Unit,
    onClearAllData: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val title by gateTitle.collectAsState()
    val resumeMinutes by resumeWindowMinutes.collectAsState()
    val alertEnabled by overPlanAlert.collectAsState()
    val defaultTitle = stringResource(R.string.gate_title)
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val focusManager = LocalFocusManager.current

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.navigate_back)
                        )
                    }
                },
                scrollBehavior = scrollBehavior
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(innerPadding)
                .padding(16.dp)
        ) {
            Text(
                stringResource(R.string.settings_section_gate),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = title,
                onValueChange = { onGateTitleChange(it.take(AppRepository.MAX_GATE_TITLE_LENGTH)) },
                label = { Text(stringResource(R.string.settings_gate_title_label)) },
                placeholder = { Text(defaultTitle) },
                supportingText = {
                    Text(stringResource(R.string.settings_gate_title_help, title.length, AppRepository.MAX_GATE_TITLE_LENGTH))
                },
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() })
            )
            if (title.isNotEmpty()) {
                TextButton(onClick = { onGateTitleChange("") }) {
                    Text(stringResource(R.string.settings_reset_default))
                }
            }
            Spacer(Modifier.height(16.dp))

            // Preview of how the top of the gate will read.
            Text(
                stringResource(R.string.settings_preview),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                Text(
                    text = title.trim().ifEmpty { defaultTitle },
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 32.dp)
                        .align(Alignment.CenterHorizontally)
                )
            }

            Spacer(Modifier.height(32.dp))
            Text(
                stringResource(R.string.settings_section_sessions),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(12.dp))
            ResumeWindowSetting(minutes = resumeMinutes, onMinutesChange = onResumeWindowMinutesChange)
            Spacer(Modifier.height(20.dp))
            SwitchSetting(
                label = stringResource(R.string.settings_over_alert_label),
                help = stringResource(R.string.settings_over_alert_help),
                checked = alertEnabled,
                onCheckedChange = onOverPlanAlertChange
            )

            // Kept far from the everyday settings, at the very bottom.
            Spacer(Modifier.height(48.dp))
            HorizontalDivider()
            Spacer(Modifier.height(24.dp))
            ClearDataSection(onClearAllData = onClearAllData)
        }
    }
}

/** A settings row: label and explanation on the left, a switch on the right. Whole row toggles. */
@Composable
private fun SwitchSetting(label: String, help: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(2.dp))
            Text(help, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(16.dp))
        Switch(checked = checked, onCheckedChange = null)
    }
}
