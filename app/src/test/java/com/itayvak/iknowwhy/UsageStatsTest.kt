package com.itayvak.iknowwhy

import com.itayvak.iknowwhy.data.OpenEvent
import com.itayvak.iknowwhy.data.StatsPeriod
import com.itayvak.iknowwhy.data.usageBuckets
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

class UsageStatsTest {

    private val zone = ZoneOffset.UTC
    private val today = LocalDate.of(2026, 11, 27) // a Friday

    private fun event(at: LocalDateTime, plannedMin: Int?, actualMin: Long?, id: Long = 0) = OpenEvent(
        id = id,
        packageName = "insta",
        timestampMillis = at.toInstant(zone).toEpochMilli(),
        reason = "r",
        alternative = "a",
        intendedMinutes = plannedMin,
        actualMillis = actualMin?.let { it * 60_000 }
    )

    private fun buckets(events: List<OpenEvent>, period: StatsPeriod) =
        usageBuckets(events, period, today, zone, DayOfWeek.SUNDAY)

    @Test
    fun dayBucketsCoverLastSevenDaysOldestFirstWithZeros() {
        val result = buckets(emptyList(), StatsPeriod.DAY)
        assertEquals(7, result.size)
        assertEquals(LocalDate.of(2026, 11, 21), result.first().start)
        assertEquals(today, result.last().start)
        assertEquals(0L, result.sumOf { it.actualMillis })
    }

    @Test
    fun sessionsOnTheSameDayAreSummed() {
        val result = buckets(
            listOf(
                event(today.atTime(9, 0), plannedMin = 10, actualMin = 12),
                event(today.atTime(21, 30), plannedMin = 5, actualMin = 3)
            ),
            StatsPeriod.DAY
        ).last()
        assertEquals(15 * 60_000L, result.actualMillis)
        assertEquals(15 * 60_000L, result.plannedMillis)
        assertEquals(2, result.opens)
    }

    @Test
    fun untrackedSessionsCountAsOpensButNotTowardPlanned() {
        val result = buckets(listOf(event(today.atTime(9, 0), plannedMin = 30, actualMin = null)), StatsPeriod.DAY).last()
        assertEquals(1, result.opens)
        assertEquals(0L, result.actualMillis)
        assertEquals(0L, result.plannedMillis)
    }

    @Test
    fun weeksStartOnTheGivenFirstDay() {
        // Sunday Nov 22 is in the current week; Saturday Nov 21 is in the previous one.
        val result = buckets(
            listOf(
                event(LocalDate.of(2026, 11, 22).atTime(8, 0), plannedMin = 5, actualMin = 4),
                event(LocalDate.of(2026, 11, 21).atTime(8, 0), plannedMin = 5, actualMin = 7)
            ),
            StatsPeriod.WEEK
        )
        assertEquals(8, result.size)
        assertEquals(LocalDate.of(2026, 11, 22), result.last().start)
        assertEquals(4 * 60_000L, result.last().actualMillis)
        assertEquals(7 * 60_000L, result[result.size - 2].actualMillis)
    }

    @Test
    fun monthBucketsStartOnTheFirstAndIgnoreOlderEvents() {
        val result = buckets(
            listOf(
                event(LocalDate.of(2026, 6, 15).atTime(8, 0), plannedMin = 5, actualMin = 9),
                event(LocalDate.of(2026, 1, 15).atTime(8, 0), plannedMin = 5, actualMin = 99)
            ),
            StatsPeriod.MONTH
        )
        assertEquals(6, result.size)
        assertEquals(LocalDate.of(2026, 6, 1), result.first().start)
        assertEquals(9 * 60_000L, result.sumOf { it.actualMillis })
    }
}
