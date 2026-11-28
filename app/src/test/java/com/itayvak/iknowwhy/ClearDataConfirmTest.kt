package com.itayvak.iknowwhy

import com.itayvak.iknowwhy.ui.isClearDataConfirmed
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClearDataConfirmTest {

    @Test
    fun exactWordConfirms() {
        assertTrue(isClearDataConfirmed("DELETE"))
    }

    @Test
    fun caseAndSurroundingSpacesDoNotMatter() {
        assertTrue(isClearDataConfirmed("  delete "))
    }

    @Test
    fun anythingElseDoesNotConfirm() {
        assertFalse(isClearDataConfirmed(""))
        assertFalse(isClearDataConfirmed("DELET"))
        assertFalse(isClearDataConfirmed("DELETE ALL"))
        assertFalse(isClearDataConfirmed("yes"))
    }
}
