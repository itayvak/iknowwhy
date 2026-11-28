package com.itayvak.iknowwhy

import com.itayvak.iknowwhy.data.GateAnswers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GateAnswersTest {

    @Test
    fun allFieldsFilledProducesTrimmedAnswers() {
        assertEquals(
            GateAnswers("Reply to Dana", "Go for a walk", 10),
            GateAnswers.fromInput("  Reply to Dana ", "Go for a walk\n", " 10 ")
        )
    }

    @Test
    fun blankReasonIsRejected() {
        assertNull(GateAnswers.fromInput("   ", "Read", "5"))
    }

    @Test
    fun blankAlternativeIsRejected() {
        assertNull(GateAnswers.fromInput("Check messages", "", "5"))
    }

    @Test
    fun missingOrInvalidMinutesAreRejected() {
        assertNull(GateAnswers.fromInput("Check messages", "Read", ""))
        assertNull(GateAnswers.fromInput("Check messages", "Read", "0"))
        assertNull(GateAnswers.fromInput("Check messages", "Read", "abc"))
        assertNull(GateAnswers.fromInput("Check messages", "Read", "${GateAnswers.MAX_MINUTES + 1}"))
    }
}
