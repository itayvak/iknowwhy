package com.itayvak.iknowwhy.data

/** How far past the plan a session can run before history marks it as over. */
const val OVER_PLAN_GRACE_MILLIS = 60_000L

/**
 * Whether a finished session counts as over plan in history: only when it ran more than
 * [OVER_PLAN_GRACE_MILLIS] past the planned time, so wrapping up for a few seconds isn't flagged.
 */
fun isOverPlanInHistory(actualMillis: Long?, plannedMillis: Long): Boolean =
    actualMillis != null && actualMillis > plannedMillis + OVER_PLAN_GRACE_MILLIS
