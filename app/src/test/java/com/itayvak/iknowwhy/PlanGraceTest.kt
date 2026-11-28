package com.itayvak.iknowwhy

import com.itayvak.iknowwhy.data.isOverPlanInHistory
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanGraceTest {

    private val tenMinutes = 10 * 60_000L

    @Test
    fun withinPlanIsNotOver() {
        assertFalse(isOverPlanInHistory(actualMillis = 9 * 60_000L, plannedMillis = tenMinutes))
    }

    @Test
    fun upToOneMinuteOverIsStillWithinPlan() {
        assertFalse(isOverPlanInHistory(actualMillis = tenMinutes + 1, plannedMillis = tenMinutes))
        assertFalse(isOverPlanInHistory(actualMillis = tenMinutes + 60_000L, plannedMillis = tenMinutes))
    }

    @Test
    fun moreThanOneMinuteOverIsOver() {
        assertTrue(isOverPlanInHistory(actualMillis = tenMinutes + 60_001L, plannedMillis = tenMinutes))
    }

    @Test
    fun untrackedSessionIsNeverOver() {
        assertFalse(isOverPlanInHistory(actualMillis = null, plannedMillis = tenMinutes))
    }
}
