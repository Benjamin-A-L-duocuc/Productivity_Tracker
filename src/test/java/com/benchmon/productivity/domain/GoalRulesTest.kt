package com.benchmon.productivity.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GoalRulesTest {

    @Test
    fun actionsRequireMediumOrSmallParent() {
        assertTrue(GoalRules.isValidParent("action", "medium"))
        assertTrue(GoalRules.isValidParent("action", "small"))
        assertFalse(GoalRules.isValidParent("action", null))
        assertFalse(GoalRules.isValidParent("action", "big"))
    }

    @Test
    fun smallMayBeRootOrUnderMedium() {
        assertTrue(GoalRules.isValidParent("small", null))
        assertTrue(GoalRules.isValidParent("small", "medium"))
        assertFalse(GoalRules.isValidParent("small", "big"))
    }

    @Test
    fun mediumMayBeRootOrUnderBig() {
        assertTrue(GoalRules.isValidParent("medium", null))
        assertTrue(GoalRules.isValidParent("medium", "big"))
        assertFalse(GoalRules.isValidParent("medium", "small"))
    }

    @Test
    fun bigMustBeRoot() {
        assertTrue(GoalRules.isValidParent("big", null))
        assertFalse(GoalRules.isValidParent("big", "medium"))
    }

    @Test
    fun prioritiesMustSumToTenAndStayInRange() {
        assertTrue(GoalRules.prioritiesValid(listOf(6, 4)))
        assertFalse(GoalRules.prioritiesValid(listOf(6, 3)))
        assertFalse(GoalRules.prioritiesValid(listOf(11, -1)))
    }
}
