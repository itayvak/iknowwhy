package com.itayvak.iknowwhy.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.itayvak.iknowwhy.R

/** The phrase the user must type before the delete button enables. */
private const val CONFIRM_WORD = "DELETE"

fun isClearDataConfirmed(input: String): Boolean = input.trim().equals(CONFIRM_WORD, ignoreCase = true)

/**
 * "Danger zone": deletes everything the app has saved. Guarded by a dialog that only enables
 * its delete button once the user types [CONFIRM_WORD], so a stray tap can't wipe the history.
 */
@Composable
fun ClearDataSection(onClearAllData: () -> Unit, modifier: Modifier = Modifier) {
    var dialogOpen by rememberSaveable { mutableStateOf(false) }
    var confirmInput by rememberSaveable { mutableStateOf("") }
    var cleared by rememberSaveable { mutableStateOf(false) }
    val error = MaterialTheme.colorScheme.error

    Column(modifier) {
        Text(
            stringResource(R.string.settings_section_danger),
            style = MaterialTheme.typography.titleSmall,
            color = error
        )
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.settings_clear_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = {
                confirmInput = ""
                dialogOpen = true
            },
            colors = ButtonDefaults.outlinedButtonColors(contentColor = error),
            border = BorderStroke(1.dp, error)
        ) {
            Text(stringResource(R.string.settings_clear_button))
        }
        if (cleared) {
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.settings_clear_done),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (dialogOpen) {
        AlertDialog(
            onDismissRequest = { dialogOpen = false },
            title = { Text(stringResource(R.string.settings_clear_dialog_title)) },
            text = {
                Column {
                    Text(stringResource(R.string.settings_clear_dialog_body))
                    Spacer(Modifier.height(16.dp))
                    OutlinedTextField(
                        value = confirmInput,
                        onValueChange = { confirmInput = it.take(20) },
                        label = { Text(stringResource(R.string.settings_clear_dialog_field, CONFIRM_WORD)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        dialogOpen = false
                        cleared = true
                        onClearAllData()
                    },
                    enabled = isClearDataConfirmed(confirmInput),
                    colors = ButtonDefaults.textButtonColors(contentColor = error)
                ) {
                    Text(stringResource(R.string.settings_clear_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { dialogOpen = false }) {
                    Text(stringResource(R.string.settings_clear_cancel))
                }
            }
        )
    }
}
