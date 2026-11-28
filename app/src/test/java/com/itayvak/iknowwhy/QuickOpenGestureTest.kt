package com.itayvak.iknowwhy

import com.itayvak.iknowwhy.service.QuickOpenGesture
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickOpenGestureTest {

    @Test
    fun twoFingersWhileFadingInQuickOpens() {
        assertTrue(QuickOpenGesture.matches(pointerCount = 2, millisSinceShown = 0))
        assertTrue(QuickOpenGesture.matches(pointerCount = 2, millisSinceShown = QuickOpenGesture.WINDOW_MILLIS))
        assertTrue(QuickOpenGesture.matches(pointerCount = 3, millisSinceShown = 200))
    }

    @Test
    fun oneFingerNeverQuickOpens() {
        assertFalse(QuickOpenGesture.matches(pointerCount = 1, millisSinceShown = 100))
    }

    @Test
    fun twoFingersAfterTheFadeDoNothing() {
        assertFalse(QuickOpenGesture.matches(pointerCount = 2, millisSinceShown = QuickOpenGesture.WINDOW_MILLIS + 1))
    }

    @Test
    fun touchesBeforeTheGateAppearedDoNotCount() {
        assertFalse(QuickOpenGesture.matches(pointerCount = 2, millisSinceShown = -50))
    }
}
