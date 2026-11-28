package com.itayvak.iknowwhy.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.itayvak.iknowwhy.R
import com.itayvak.iknowwhy.data.OpenEvent
import com.itayvak.iknowwhy.data.StatsPeriod
import com.itayvak.iknowwhy.data.UsageBucket
import com.itayvak.iknowwhy.data.usageBuckets
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

@Composable
fun StatsTab(events: List<OpenEvent>, contentPadding: PaddingValues, modifier: Modifier = Modifier) {
    var period by rememberSaveable { mutableStateOf(StatsPeriod.DAY) }
    var selectedIndex by rememberSaveable(period) { mutableIntStateOf(period.bucketCount - 1) }
    val resources = LocalContext.current.resources

    val locale = Locale.getDefault()
    val buckets = remember(events, period) {
        usageBuckets(
            events = events,
            period = period,
            today = LocalDate.now(),
            zone = ZoneId.systemDefault(),
            firstDayOfWeek = WeekFields.of(locale).firstDayOfWeek
        )
    }
    val axisLabels = remember(buckets, period) { buckets.map { axisLabel(it.start, period, locale) } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(horizontal = 16.dp, vertical = 16.dp)
    ) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            StatsPeriod.entries.forEachIndexed { index, option ->
                SegmentedButton(
                    selected = period == option,
                    onClick = { period = option },
                    shape = SegmentedButtonDefaults.itemShape(index, StatsPeriod.entries.size)
                ) {
                    Text(stringResource(periodName(option)))
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        val total = buckets.sumOf { it.actualMillis }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile(stringResource(R.string.stats_total), formatDuration(total), Modifier.weight(1f))
            StatTile(stringResource(averageName(period)), formatDuration(total / buckets.size), Modifier.weight(1f))
            StatTile(stringResource(R.string.stats_opens), buckets.sumOf { it.opens }.toString(), Modifier.weight(1f))
        }
        Spacer(Modifier.height(24.dp))

        val selected = buckets.getOrNull(selectedIndex) ?: buckets.last()
        Text(selectedTitle(selected.start, period, locale), style = MaterialTheme.typography.titleMedium)
        Text(
            text = stringResource(
                R.string.stats_bucket_summary,
                formatDuration(selected.actualMillis),
                formatDuration(selected.plannedMillis),
                resources.getQuantityString(R.plurals.stats_opens_count, selected.opens, selected.opens)
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))

        if (buckets.all { it.actualMillis == 0L && it.plannedMillis == 0L }) {
            Text(
                text = stringResource(R.string.stats_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 64.dp)
            )
        } else {
            UsageChart(
                buckets = buckets,
                labels = axisLabels,
                selectedIndex = selectedIndex,
                onSelect = { selectedIndex = it },
                description = buckets.zip(axisLabels).joinToString { (b, label) ->
                    "$label: ${formatDuration(resources, b.actualMillis)}"
                }
            )
            Spacer(Modifier.height(12.dp))
            Legend()
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.stats_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleLarge, maxLines = 1)
        }
    }
}

/** Two series (actual bars, planned ticks), so a legend is always shown. */
@Composable
private fun Legend() {
    val colors = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp))) { drawRect(colors.primary) }
        Spacer(Modifier.width(6.dp))
        Text(stringResource(R.string.stats_legend_actual), style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.width(20.dp))
        Canvas(Modifier.size(width = 16.dp, height = 12.dp)) {
            drawLine(
                colors.onSurface,
                Offset(0f, size.height / 2),
                Offset(size.width, size.height / 2),
                strokeWidth = 2.5.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
        Spacer(Modifier.width(6.dp))
        Text(stringResource(R.string.stats_legend_planned), style = MaterialTheme.typography.labelMedium)
    }
}

private fun periodName(period: StatsPeriod) = when (period) {
    StatsPeriod.DAY -> R.string.stats_day
    StatsPeriod.WEEK -> R.string.stats_week
    StatsPeriod.MONTH -> R.string.stats_month
}

private fun averageName(period: StatsPeriod) = when (period) {
    StatsPeriod.DAY -> R.string.stats_avg_day
    StatsPeriod.WEEK -> R.string.stats_avg_week
    StatsPeriod.MONTH -> R.string.stats_avg_month
}

private fun axisLabel(start: LocalDate, period: StatsPeriod, locale: Locale): String = when (period) {
    StatsPeriod.DAY -> start.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
    StatsPeriod.WEEK -> start.format(DateTimeFormatter.ofPattern("MMM d", locale))
    StatsPeriod.MONTH -> start.month.getDisplayName(TextStyle.SHORT, locale)
}

@Composable
private fun selectedTitle(start: LocalDate, period: StatsPeriod, locale: Locale): String = when (period) {
    StatsPeriod.DAY -> start.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale))
    StatsPeriod.WEEK -> stringResource(
        R.string.stats_week_of,
        start.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
    )
    StatsPeriod.MONTH -> start.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale))
}
