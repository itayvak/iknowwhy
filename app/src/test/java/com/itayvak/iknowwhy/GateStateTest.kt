package com.itayvak.iknowwhy

import com.itayvak.iknowwhy.service.GateState
import com.itayvak.iknowwhy.service.GateState.Decision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GateStateTest {

    private val tracked = setOf("insta")
    private fun newGate() = GateState { it == "ime" }

    @Test
    fun trackedAppShowsOverlay() {
        assertEquals(Decision.Show("insta"), newGate().onForeground("insta", tracked))
    }

    @Test
    fun untrackedAppHidesOverlay() {
        assertEquals(Decision.Hide, newGate().onForeground("maps", tracked))
    }

    @Test
    fun confirmedAppIsNotPromptedAgainUntilLeft() {
        val gate = newGate()
        gate.onForeground("insta", tracked)
        assertEquals("insta", gate.confirm())
        assertEquals(Decision.Keep, gate.onForeground("insta", tracked))
        assertEquals(Decision.Keep, gate.onForeground("ime", tracked))
        assertEquals(Decision.Keep, gate.onForeground("insta", tracked))

        assertEquals(Decision.Hide, gate.onForeground("maps", tracked))
        assertEquals(Decision.Show("insta"), gate.onForeground("insta", tracked))
    }

    @Test
    fun repeatedEventsWhileOverlayShownDontReshow() {
        val gate = newGate()
        gate.onForeground("insta", tracked)
        assertEquals(Decision.Keep, gate.onForeground("insta", tracked))
    }

    @Test
    fun declineClearsPendingSoNextOpenPromptsAgain() {
        val gate = newGate()
        gate.onForeground("insta", tracked)
        gate.dismiss()
        assertNull(gate.confirm())
        assertEquals(Decision.Show("insta"), gate.onForeground("insta", tracked))
    }
}
