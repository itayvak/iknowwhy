package com.itayvak.iknowwhy.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.itayvak.iknowwhy.data.UsageBucket
import kotlin.math.max
import kotlin.math.min

/** Nice gridline steps, in minutes; the chart uses the first one that fits the data in 4 steps. */
private val StepMinutes = longArrayOf(1, 2, 5, 10, 15, 30, 60, 120, 180, 240, 360, 480, 720, 1440)
private const val GRID_STEPS = 4

/**
 * Bar chart of actual usage per period, with a short line on each bar marking the planned time.
 * Tapping a bar selects it.
 */
@Composable
fun UsageChart(
    buckets: List<UsageBucket>,
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    description: String,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val axisStyle = MaterialTheme.typography.labelSmall
    val textMeasurer = rememberTextMeasurer()
    val resources = LocalContext.current.resources
    val density = LocalDensity.current
    val currentOnSelect by rememberUpdatedState(onSelect)

    val maxMillis = buckets.maxOfOrNull { max(it.actualMillis, it.plannedMillis) } ?: 0L
    val maxMinutes = (maxMillis + 59_999) / 60_000
    val stepMinutes = StepMinutes.firstOrNull { it * GRID_STEPS >= maxMinutes } ?: StepMinutes.last()
    val yMaxMillis = stepMinutes * GRID_STEPS * 60_000f

    val tickLabels = remember(stepMinutes, resources) {
        (0..GRID_STEPS).map { if (it == 0) "0" else formatDuration(resources, it * stepMinutes * 60_000) }
    }
    val tickLayouts = tickLabels.map { textMeasurer.measure(it, axisStyle.copy(color = colors.onSurfaceVariant)) }
    val gutterPx = (tickLayouts.maxOf { it.size.width }) + with(density) { 8.dp.toPx() }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(220.dp)
            .semantics { contentDescription = description }
            .pointerInput(buckets.size, gutterPx) {
                detectTapGestures { pos ->
                    val slot = (size.width - gutterPx) / buckets.size
                    val index = ((pos.x - gutterPx) / slot).toInt()
                    if (index in buckets.indices) currentOnSelect(index)
                }
            }
    ) {
        val bottomGutter = 24.dp.toPx()
        val top = 8.dp.toPx()
        val plotBottom = size.height - bottomGutter
        val plotHeight = plotBottom - top
        val slot = (size.width - gutterPx) / buckets.size
        val barWidth = min(slot * 0.6f, 40.dp.toPx())
        fun yFor(millis: Long) = plotBottom - (millis / yMaxMillis) * plotHeight

        // Selected column highlight, behind everything.
        if (selectedIndex in buckets.indices) {
            drawRoundRect(
                color = colors.surfaceContainerHigh,
                topLeft = Offset(gutterPx + slot * selectedIndex + 2.dp.toPx(), 0f),
                size = Size(slot - 4.dp.toPx(), size.height),
                cornerRadius = CornerRadius(8.dp.toPx())
            )
        }

        // Recessive gridlines with labels in the left gutter; the baseline is a little stronger.
        tickLayouts.forEachIndexed { i, layout ->
            val y = plotBottom - plotHeight * i / GRID_STEPS
            drawLine(
                color = if (i == 0) colors.outline else colors.outlineVariant,
                start = Offset(gutterPx, y),
                end = Offset(size.width, y),
                strokeWidth = 1.dp.toPx()
            )
            drawText(layout, topLeft = Offset(gutterPx - 8.dp.toPx() - layout.size.width, y - layout.size.height / 2f))
        }

        // Thin out x labels when they would collide, always keeping the selected and latest ones.
        val labelLayouts = labels.mapIndexed { i, label ->
            val color = if (i == selectedIndex) colors.onSurface else colors.onSurfaceVariant
            textMeasurer.measure(label, axisStyle.copy(color = color))
        }
        val crowded = labelLayouts.any { it.size.width > slot - 4.dp.toPx() }

        buckets.forEachIndexed { i, bucket ->
            val centerX = gutterPx + slot * (i + 0.5f)
            if (bucket.actualMillis > 0) drawBar(centerX, barWidth, yFor(bucket.actualMillis), plotBottom, colors.primary)
            if (bucket.plannedMillis > 0) {
                drawPlannedMarker(centerX, barWidth, yFor(bucket.plannedMillis), colors.onSurface, colors.surface)
            }
            val showLabel = !crowded || i == selectedIndex || (buckets.lastIndex - i) % 2 == 0
            if (showLabel) {
                val layout = labelLayouts[i]
                drawText(layout, topLeft = Offset(centerX - layout.size.width / 2f, plotBottom + 6.dp.toPx()))
            }
        }
    }
}

/** Bar anchored to the baseline with a 4dp rounded data end. */
private fun DrawScope.drawBar(centerX: Float, width: Float, top: Float, bottom: Float, color: androidx.compose.ui.graphics.Color) {
    val radius = min(4.dp.toPx(), bottom - top)
    val rect = RoundRect(
        left = centerX - width / 2,
        top = top,
        right = centerX + width / 2,
        bottom = bottom,
        topLeftCornerRadius = CornerRadius(radius),
        topRightCornerRadius = CornerRadius(radius),
        bottomLeftCornerRadius = CornerRadius.Zero,
        bottomRightCornerRadius = CornerRadius.Zero
    )
    drawPath(Path().apply { addRoundRect(rect) }, color)
}

/** Planned-time tick across the bar, with a surface-colored ring so it reads on top of the fill. */
private fun DrawScope.drawPlannedMarker(
    centerX: Float,
    barWidth: Float,
    y: Float,
    color: androidx.compose.ui.graphics.Color,
    ring: androidx.compose.ui.graphics.Color
) {
    val half = barWidth / 2 + 4.dp.toPx()
    val start = Offset(centerX - half, y)
    val end = Offset(centerX + half, y)
    drawLine(ring, start, end, strokeWidth = 5.dp.toPx(), cap = StrokeCap.Round)
    drawLine(color, start, end, strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
}
