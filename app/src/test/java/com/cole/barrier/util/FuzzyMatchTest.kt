package com.cole.barrier.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FuzzyMatchTest {

    private fun score(q: String, t: String) = FuzzyMatch.score(q, t)

    @Test
    fun emptyQueryMatchesEverything() {
        assertEquals(0, score("", "Instagram"))
        assertEquals(0, score("   ", "Instagram"))
    }

    @Test
    fun matchesInOrderSubsequences() {
        assertNotNull(score("insta", "Instagram"))
        assertNotNull(score("ig", "Instagram"))
        assertNotNull(score("yt", "YouTube"))
        assertNotNull(score("you tube", "YouTube")) // spaces ignored
        assertNotNull(score("INSTA", "instagram")) // case-insensitive
    }

    @Test
    fun rejectsWhenLettersAreMissingOrOutOfOrder() {
        assertNull(score("xyz", "Instagram"))
        assertNull(score("ig", "Gmail")) // both letters exist, but there's no 'g' after the 'i'
    }

    @Test
    fun prefixBeatsMidWordMatch() {
        // "ins" is a prefix of Instagram but scattered inside Pinterest.
        assertTrue(score("ins", "Instagram")!! > score("ins", "Pinterest")!!)
    }

    @Test
    fun camelCaseWordStartsCount() {
        // Y and T both start "words" in YouTube; in Mystery they don't.
        assertTrue(score("yt", "YouTube")!! > score("yt", "Mystery")!!)
    }

    @Test
    fun consecutiveRunBeatsScattered() {
        assertTrue(score("red", "Reddit")!! > score("red", "Remote Desktop")!!)
    }
}
