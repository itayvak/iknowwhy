package com.itayvak.iknowwhy.ui

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.itayvak.iknowwhy.R
import com.itayvak.iknowwhy.data.OpenEvent
import com.itayvak.iknowwhy.data.isOverPlanInHistory
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** A tracked app's page: its open history and its usage stats, as two tabs. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppDetailScreen(
    app: InstalledApp,
    icons: AppIconLoader,
    history: Flow<List<OpenEvent>>,
    onEditTime: (eventId: Long, actualMillis: Long) -> Unit,
    onDeleteOpen: (eventId: Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val events by history.collectAsState(initial = null)
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var tab by rememberSaveable { mutableIntStateOf(0) }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            Column(Modifier.background(MaterialTheme.colorScheme.surface)) {
                LargeTopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AppIcon(app.packageName, icons, size = 32.dp)
                            Spacer(Modifier.width(12.dp))
                            Text(app.label, maxLines = 1)
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                painterResource(R.drawable.ic_arrow_back),
                                contentDescription = stringResource(R.string.navigate_back)
                            )
                        }
                    },
                    scrollBehavior = scrollBehavior,
                    colors = TopAppBarDefaults.topAppBarColors(
                        scrolledContainerColor = MaterialTheme.colorScheme.surface
                    )
                )
                PrimaryTabRow(selectedTabIndex = tab) {
                    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text(stringResource(R.string.tab_history)) })
                    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text(stringResource(R.string.tab_stats)) })
                }
            }
        }
    ) { innerPadding ->
        val list = events
        when {
            list == null -> Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }

            tab == 1 -> StatsTab(events = list, contentPadding = innerPadding)

            else -> HistoryTab(events = list, innerPadding = innerPadding, onEditTime = onEditTime, onDeleteOpen = onDeleteOpen)
        }
    }
}

@Composable
private fun HistoryTab(
    events: List<OpenEvent>,
    innerPadding: PaddingValues,
    onEditTime: (eventId: Long, actualMillis: Long) -> Unit,
    onDeleteOpen: (eventId: Long) -> Unit
) {
    if (events.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(R.string.history_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(32.dp)
            )
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = innerPadding.calculateTopPadding() + 8.dp,
            bottom = innerPadding.calculateBottomPadding() + 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(events, key = { it.id }) { event ->
            OpenEventCard(
                event = event,
                onEditTime = { onEditTime(event.id, it) },
                onDelete = { onDeleteOpen(event.id) }
            )
        }
    }
}

private val dateTimeFormatter: DateTimeFormatter =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)

@Composable
private fun OpenEventCard(event: OpenEvent, onEditTime: (Long) -> Unit, onDelete: () -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    var dialog by rememberSaveable { mutableStateOf(CardDialog.NONE) }
    val dateTime = remember(event.timestampMillis) {
        Instant.ofEpochMilli(event.timestampMillis).atZone(ZoneId.systemDefault()).format(dateTimeFormatter)
    }
    val relative = DateUtils.getRelativeTimeSpanString(
        event.timestampMillis, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS
    ).toString()

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(dateTime, style = MaterialTheme.typography.titleMedium)
                    Text(
                        relative,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (event.quickOpen) {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.tertiaryContainer) {
                        Text(
                            stringResource(R.string.history_quick_open_badge),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(painterResource(R.drawable.ic_more_vert), contentDescription = stringResource(R.string.history_more))
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.history_menu_edit_time)) },
                            onClick = { menuOpen = false; dialog = CardDialog.EDIT_TIME }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.history_menu_delete), color = MaterialTheme.colorScheme.error) },
                            onClick = { menuOpen = false; dialog = CardDialog.DELETE }
                        )
                    }
                }
            }

            if (event.intendedMinutes != null) {
                Spacer(Modifier.height(16.dp))
                TimeComparison(plannedMillis = event.intendedMinutes * 60_000L, actualMillis = event.actualMillis)
            } else if (event.quickOpen && event.actualMillis != null) {
                Spacer(Modifier.height(16.dp))
                TimeStat(stringResource(R.string.history_actual), formatDuration(event.actualMillis))
            }
            if (event.timeEdited) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = event.recordedActualMillis?.let {
                        stringResource(R.string.history_edited_from, formatDuration(it))
                    } ?: stringResource(R.string.history_edited_untimed),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (event.quickOpen) {
                Spacer(Modifier.height(12.dp))
                Text(
                    stringResource(R.string.history_quick_open_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (event.reason == null && event.alternative == null) {
                Spacer(Modifier.height(12.dp))
                Text(
                    stringResource(R.string.history_no_answers),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                event.reason?.let { AnswerSection(stringResource(R.string.history_reason_label), it) }
                event.alternative?.let { AnswerSection(stringResource(R.string.history_alternative_label), it) }
            }
        }
    }

    when (dialog) {
        CardDialog.NONE -> Unit
        CardDialog.EDIT_TIME -> EditTimeDialog(
            currentMillis = event.actualMillis,
            onDismiss = { dialog = CardDialog.NONE },
            onSave = { dialog = CardDialog.NONE; onEditTime(it) }
        )
        CardDialog.DELETE -> DeleteOpenDialog(
            onDismiss = { dialog = CardDialog.NONE },
            onDelete = { dialog = CardDialog.NONE; onDelete() }
        )
    }
}

private enum class CardDialog { NONE, EDIT_TIME, DELETE }

/** Planned vs. actual session time, with a bar that turns to the error color once over plan. */
@Composable
private fun TimeComparison(plannedMillis: Long, actualMillis: Long?) {
    val over = isOverPlanInHistory(actualMillis, plannedMillis)
    val actualColor = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface

    Row(verticalAlignment = Alignment.Bottom) {
        TimeStat(stringResource(R.string.history_planned), formatDuration(plannedMillis))
        Spacer(Modifier.width(32.dp))
        TimeStat(
            label = stringResource(R.string.history_actual),
            value = actualMillis?.let { formatDuration(it) } ?: stringResource(R.string.history_not_tracked),
            valueColor = if (actualMillis == null) MaterialTheme.colorScheme.onSurfaceVariant else actualColor
        )
        Spacer(Modifier.weight(1f))
        if (actualMillis != null) {
            Text(
                text = if (over) {
                    stringResource(R.string.history_over, formatDuration(actualMillis - plannedMillis))
                } else {
                    stringResource(R.string.history_within_plan)
                },
                style = MaterialTheme.typography.labelLarge,
                color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
        }
    }
    if (actualMillis != null) {
        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { (actualMillis.toFloat() / plannedMillis).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth(),
            color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
    }
}

@Composable
private fun TimeStat(label: String, value: String, valueColor: Color = MaterialTheme.colorScheme.onSurface) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Text(value, style = MaterialTheme.typography.titleLarge, color = valueColor)
    }
}

@Composable
private fun AnswerSection(label: String, answer: String) {
    Spacer(Modifier.height(12.dp))
    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
    Spacer(Modifier.height(2.dp))
    Text(answer, style = MaterialTheme.typography.bodyLarge)
}
