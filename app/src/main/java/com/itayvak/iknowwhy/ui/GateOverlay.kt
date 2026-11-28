package com.itayvak.iknowwhy.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.itayvak.iknowwhy.R
import com.itayvak.iknowwhy.data.GateAnswers
import com.itayvak.iknowwhy.service.QuickOpenGesture

private val QuickMinutes = listOf(5, 10, 15)

@Composable
fun GateOverlay(
    title: String,
    appLabel: String,
    resumeOffer: ResumeOffer?,
    onContinue: () -> Unit,
    onConfirm: (GateAnswers) -> Unit,
    onDecline: () -> Unit,
    modifier: Modifier = Modifier
) {
    var reason by remember { mutableStateOf("") }
    var alternative by remember { mutableStateOf("") }
    var minutes by remember { mutableStateOf("") }
    val answers = GateAnswers.fromInput(reason, alternative, minutes)
    val focusManager = LocalFocusManager.current

    // The plain background covers the app at once; the text fades in, which is also the window
    // for the two-finger quick-open gesture (see QuickOpenGesture).
    val contentAlpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        contentAlpha.animateTo(1f, tween(QuickOpenGesture.WINDOW_MILLIS.toInt(), easing = LinearEasing))
    }

    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = contentAlpha.value }
                .systemBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(32.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(32.dp))
            if (resumeOffer != null) {
                ResumeCard(offer = resumeOffer, onContinue = onContinue)
                Spacer(Modifier.height(24.dp))
                Text(
                    stringResource(R.string.gate_resume_or_new),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
            }

            OutlinedTextField(
                value = reason,
                onValueChange = { reason = it },
                label = { Text(stringResource(R.string.gate_reason_label, appLabel)) },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Next
                )
            )
            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = alternative,
                onValueChange = { alternative = it },
                label = { Text(stringResource(R.string.gate_alternative_label)) },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Next
                )
            )
            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = minutes,
                onValueChange = { input -> minutes = input.filter(Char::isDigit).take(4) },
                label = { Text(stringResource(R.string.gate_minutes_label)) },
                suffix = { Text(stringResource(R.string.gate_minutes_suffix)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() })
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickMinutes.forEach { quick ->
                    FilterChip(
                        selected = minutes == quick.toString(),
                        onClick = {
                            minutes = quick.toString()
                            focusManager.clearFocus()
                        },
                        label = { Text(stringResource(R.string.gate_minutes_quick, quick)) }
                    )
                }
            }
            Spacer(Modifier.height(32.dp))

            Button(
                onClick = { answers?.let(onConfirm) },
                enabled = answers != null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.gate_confirm, appLabel))
            }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onDecline) {
                Text(stringResource(R.string.gate_go_back))
            }
        }
    }
}
