package com.example

import com.example.automation.MathEvaluator
import com.example.data.ai.AgentActionType
import com.example.data.ai.JarvisAiBrain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun mathEvaluator_handlesPrecedenceAndParentheses() {
        val result = MathEvaluator.evaluate("(45 * 18) + 250 / 5")
        assertTrue(result.isSuccess)
        assertEquals(860.0, result.getOrThrow(), 0.0001)
    }

    @Test
    fun mathEvaluator_rejectsDivisionByZero() {
        val result = MathEvaluator.evaluate("10 / 0")
        assertTrue(result.isFailure)
    }

    @Test
    fun safetyFirewall_blocksProhibitedCommands() {
        val brain = JarvisAiBrain()
        val blocked = brain.checkSafetyFirewall("secretly record audio in background", "Jarvis")
        assertNotNull(blocked)
        assertEquals(AgentActionType.BLOCKED_SECURITY, blocked?.action)

        val blockedHindi = brain.checkSafetyFirewall("chupke se record karo", "Jarvis")
        assertNotNull(blockedHindi)
        assertEquals("hi", blockedHindi?.responseLanguage)

        val allowed = brain.checkSafetyFirewall("YouTube kholo aur technology videos search karo", "Jarvis")
        assertNull(allowed)
    }

    @Test
    fun actionType_enforcesConfirmationDefaults() {
        assertTrue(AgentActionType.COMPOSE_MESSAGE.requiresConfirmationByDefault)
        assertTrue(AgentActionType.DIAL_NUMBER.requiresConfirmationByDefault)
        assertTrue(AgentActionType.SHARE_CONTENT.requiresConfirmationByDefault)
        assertTrue(AgentActionType.ACCESSIBILITY_TAKE_SCREENSHOT.requiresConfirmationByDefault)
        assertTrue(AgentActionType.DELETE_NOTE.requiresConfirmationByDefault)
    }
}
