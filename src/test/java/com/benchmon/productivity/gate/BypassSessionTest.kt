package com.benchmon.productivity.gate

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BypassSessionTest {
    @Test
    fun bypassHoldsOnlyForTheCurrentEntry() {
        val session = BypassSession()
        session.mark("com.x")

        assertTrue(session.isBypassed("com.x"))

        session.onForeground("com.x")
        assertTrue(session.isBypassed("com.x"))
    }

    @Test
    fun leavingAppClearsBypassSoNextEntryLocksAgain() {
        val session = BypassSession()
        session.mark("com.x")

        session.onForeground("com.other")
        assertFalse(session.isBypassed("com.x"))

        session.onForeground("com.x")
        assertFalse(session.isBypassed("com.x"))
    }

    @Test
    fun clearDropsBypass() {
        val session = BypassSession()
        session.mark("com.x")
        session.clear()

        assertFalse(session.isBypassed("com.x"))
    }
}
