package com.benchmon.productivity.gate

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BypassSessionTest {
    @Test
    fun bypassHoldsUntilExpiry() {
        val session = BypassSession()
        session.mark("com.x", 2_000L)

        assertTrue(session.isBypassed("com.x", 1_999L))
        assertEquals(2_000L, session.expiryAt("com.x", 1_999L))
        assertFalse(session.isBypassed("com.other", 1_000L))
        assertNull(session.expiryAt("com.other", 1_000L))
    }

    @Test
    fun bypassExpires() {
        val session = BypassSession()
        session.mark("com.x", 2_000L)

        assertFalse(session.isBypassed("com.x", 2_000L))
        assertNull(session.expiryAt("com.x", 2_001L))
    }

    @Test
    fun markReplacesPreviousBypass() {
        val session = BypassSession()
        session.mark("com.x", 2_000L)
        session.mark("com.y", 3_000L)

        assertFalse(session.isBypassed("com.x", 1_000L))
        assertTrue(session.isBypassed("com.y", 1_000L))
    }

    @Test
    fun clearDropsBypass() {
        val session = BypassSession()
        session.mark("com.x", 2_000L)
        session.clear()

        assertFalse(session.isBypassed("com.x", 1_000L))
    }
}
