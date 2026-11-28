package com.itayvak.iknowwhy.data

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** How usage is grouped on the stats chart, and how many of the most recent periods are shown. */
enum class StatsPeriod(val bucketCount: Int) {
    DAY(7),
    WEEK(8),
    MONTH(6)
}

/** Usage within one day / week / month, starting at [start]. */
data class UsageBucket(
    val start: LocalDate,
    /** Session time actually spent in the app. */
    val actualMillis: Long,
    /** Time planned in the gate form, counted only for sessions whose actual time was tracked. */
    val plannedMillis: Long,
    val opens: Int
)

/**
 * Groups [events] into the last [StatsPeriod.bucketCount] periods up to and including [today],
 * oldest first. Periods with no opens are included as zeros so the chart has no gaps.
 * A session counts toward the period in which it was opened.
 */
fun usageBuckets(
    events: List<OpenEvent>,
    period: StatsPeriod,
    today: LocalDate,
    zone: ZoneId,
    firstDayOfWeek: DayOfWeek
): List<UsageBucket> {
    fun bucketStart(date: LocalDate): LocalDate = when (period) {
        StatsPeriod.DAY -> date
        StatsPeriod.WEEK -> date.with(TemporalAdjusters.previousOrSame(firstDayOfWeek))
        StatsPeriod.MONTH -> date.withDayOfMonth(1)
    }

    fun stepBack(date: LocalDate, steps: Long): LocalDate = when (period) {
        StatsPeriod.DAY -> date.minusDays(steps)
        StatsPeriod.WEEK -> date.minusWeeks(steps)
        StatsPeriod.MONTH -> date.minusMonths(steps)
    }

    val current = bucketStart(today)
    val byBucket = events.groupBy {
        bucketStart(Instant.ofEpochMilli(it.timestampMillis).atZone(zone).toLocalDate())
    }

    return (period.bucketCount - 1 downTo 0).map { back ->
        val start = stepBack(current, back.toLong())
        val inBucket = byBucket[start].orEmpty()
        val tracked = inBucket.filter { it.actualMillis != null }
        UsageBucket(
            start = start,
            actualMillis = tracked.sumOf { it.actualMillis ?: 0L },
            plannedMillis = tracked.sumOf { (it.intendedMinutes ?: 0) * 60_000L },
            opens = inBucket.size
        )
    }
}
