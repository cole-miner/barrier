package com.cole.barrier.trigger

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Runs on your PC's JVM (no phone needed): `gradlew testDebugUnitTest`. */
class TriggerHandlerTest {

    @Test
    fun recognisesAllThreeUris() {
        for (action in TriggerAction.entries) {
            assertEquals(ParseResult.Valid(action), TriggerParser.parse(action.uri))
        }
    }

    @Test
    fun toleratesCaseWhitespaceAndExtraQuery() {
        assertEquals(ParseResult.Valid(TriggerAction.LOCK), TriggerParser.parse("  BARRIER://Lock\n"))
        assertEquals(ParseResult.Valid(TriggerAction.UNLOCK), TriggerParser.parse("barrier://unlock?k=whatever"))
    }

    @Test
    fun rejectsEverythingElse() {
        assertEquals(ParseResult.NotBarrier, TriggerParser.parse(null))
        assertEquals(ParseResult.NotBarrier, TriggerParser.parse(""))
        assertEquals(ParseResult.NotBarrier, TriggerParser.parse("https://example.com"))
        assertEquals(ParseResult.NotBarrier, TriggerParser.parse("barrier://toggle/extra"))
        assertEquals(ParseResult.NotBarrier, TriggerParser.parse("barrier://explode"))
    }

    @Test
    fun toggleFlips() {
        assertTrue(TriggerAction.TOGGLE.nextState(currentlyBlocking = false))
        assertFalse(TriggerAction.TOGGLE.nextState(currentlyBlocking = true))
    }

    @Test
    fun lockAndUnlockAreOneWay() {
        assertTrue(TriggerAction.LOCK.nextState(currentlyBlocking = false))
        assertTrue(TriggerAction.LOCK.nextState(currentlyBlocking = true))
        assertFalse(TriggerAction.UNLOCK.nextState(currentlyBlocking = false))
        assertFalse(TriggerAction.UNLOCK.nextState(currentlyBlocking = true))
    }
}
