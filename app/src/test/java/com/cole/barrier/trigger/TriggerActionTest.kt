package com.cole.barrier.trigger

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Runs on your PC's JVM (no phone needed): `gradlew testDebugUnitTest`. */
class TriggerActionTest {

    @Test
    fun recognisesAllThreeUris() {
        for (action in TriggerAction.entries) {
            assertEquals(action, TriggerAction.fromPayload(action.uri))
        }
    }

    @Test
    fun toleratesCaseWhitespaceAndExtraQuery() {
        assertEquals(TriggerAction.LOCK, TriggerAction.fromPayload("  BARRIER://Lock\n"))
        assertEquals(TriggerAction.UNLOCK, TriggerAction.fromPayload("barrier://unlock?k=whatever"))
    }

    @Test
    fun rejectsEverythingElse() {
        assertNull(TriggerAction.fromPayload(null))
        assertNull(TriggerAction.fromPayload(""))
        assertNull(TriggerAction.fromPayload("https://example.com"))
        assertNull(TriggerAction.fromPayload("barrier://toggle/extra"))
        assertNull(TriggerAction.fromPayload("barrier://explode"))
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
